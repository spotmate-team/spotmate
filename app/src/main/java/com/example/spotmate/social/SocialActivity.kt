package com.example.spotmate.social

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.spotmate.FirestoreReactionRepository
import com.example.spotmate.MainActivity
import com.example.spotmate.R
import com.example.spotmate.Reaction
import com.example.spotmate.ReactionType
import com.example.spotmate.SPOTS_COLLECTION
import com.example.spotmate.SpotDetail
import com.example.spotmate.SpotDetailActivity
import com.example.spotmate.SpotFields
import com.example.spotmate.spotFromMap
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.spotmate.spotmap.SpotMapActivity
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

private const val TAG = "Social"
private const val MAX_REACTIONS = 3

private val AVATARS = intArrayOf(
    R.drawable.bg_avatar_green,
    R.drawable.bg_avatar_yellow,
    R.drawable.bg_avatar_orange,
    R.drawable.bg_avatar_blue,
)

private class ReactionRow(val reaction: Reaction, val nickname: String?)

private class FriendRow(val uid: String, val nickname: String?, val latestSpot: SpotDetail?)

/** 소셜 탭: 받은 반응 (#22), 친구 목록, 친구 추가와 마이페이지로 가는 입구. */
class SocialActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private var loading: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        setContentView(R.layout.activity_social)
        WindowCompat.enableEdgeToEdge(window)
        window.navigationBarColor = android.graphics.Color.WHITE
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightNavigationBars = true
        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightNavigationBars = true
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)

            insets

        }

        findViewById<View>(R.id.add_friend_button).setOnClickListener {
            startActivity(Intent(this, FriendSearchActivity::class.java))
        }

        // 마이페이지로 이동
        findViewById<View>(R.id.my_page_button).setOnClickListener {
            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("show_mypage", true)
            startActivity(intent)
        }
        // 홈 버튼을 누르면 지도 화면으로 이동
        findViewById<View>(R.id.tab_home).setOnClickListener {
            val intent = Intent(this, SpotMapActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(intent)
            finish()
        }

        // 추가(+) 버튼을 누르면 지도 화면으로 이동하면서 추가 패널 열기
        findViewById<View>(R.id.tab_add).setOnClickListener {
            val intent = Intent(this, SpotMapActivity::class.java).apply {
                putExtra("openAddPanel", true)
                addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            startActivity(intent)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        loading?.cancel()
        loading = lifecycleScope.launch {
            // Each section loads and fails on its own.
            launch { loadReactions(myUid) }
            launch { loadFriends(myUid) }
        }
    }

    private suspend fun loadReactions(myUid: String) {
        try {
            val latest = FirestoreReactionRepository(db).receivedReactions(myUid).take(MAX_REACTIONS)
            val rows = coroutineScope {
                latest.map { async { ReactionRow(it, nicknameOf(it.fromUid)) } }.awaitAll()
            }
            show(R.id.reaction_list, R.id.reaction_status, rows, R.string.social_reactions_empty,
                R.layout.item_received_reaction, ::bindReaction)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A missing index shows up here: the message has a link that creates it.
            Log.w(TAG, "Could not load received reactions", e)
            showStatus(R.id.reaction_list, R.id.reaction_status, R.string.social_reactions_failed)
        }
    }

    private suspend fun loadFriends(myUid: String) {
        try {
            val friends = FriendRepository.list(db, myUid).await()
            val now = System.currentTimeMillis()
            val rows = coroutineScope {
                friends.map { friend ->
                    async {
                        FriendRow(friend.uid, nicknameOf(friend.uid) ?: friend.nickname, latestSpotOf(friend.uid))
                    }
                }.awaitAll()
            }.sortedByDescending { row ->
                // Friends on the map first, newest spot on top.
                row.latestSpot?.takeIf { it.expiresAtMillis > now }?.createdAtMillis ?: 0L
            }
            show(R.id.friend_list, R.id.friend_status, rows, R.string.social_friends_empty,
                R.layout.item_friend, ::bindFriend)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not load friends", e)
            showStatus(R.id.friend_list, R.id.friend_status, R.string.social_friends_failed)
        }
    }

    /** Null when it cannot be read: a missing name must not hide the row. */
    private suspend fun nicknameOf(uid: String): String? = try {
        db.collection(UserProfile.COLLECTION).document(uid).get().await()
            .getString(UserProfile.FIELD_NICKNAME)?.takeIf { it.isNotBlank() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun latestSpotOf(uid: String): SpotDetail? = try {
        db.collection(SPOTS_COLLECTION).whereEqualTo(SpotFields.AUTHOR_UID, uid).get().await()
            .documents
            .mapNotNull { doc ->
                val data = doc.data?.mapValues { (_, v) -> if (v is Timestamp) v.toDate() else v }
                spotFromMap(doc.id, data)
            }
            .maxByOrNull { it.createdAtMillis }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Could not load a friend's spot", e)
        null
    }

    private fun <T> show(
        listId: Int,
        statusId: Int,
        rows: List<T>,
        emptyMessage: Int,
        itemLayout: Int,
        bind: (View, T) -> Unit,
    ) {
        if (rows.isEmpty()) {
            showStatus(listId, statusId, emptyMessage)
            return
        }
        val list = findViewById<ViewGroup>(listId)
        list.removeAllViews()
        rows.forEach { row ->
            val view = LayoutInflater.from(this).inflate(itemLayout, list, false)
            bind(view, row)
            list.addView(view)
        }
        list.visibility = View.VISIBLE
        findViewById<View>(statusId).visibility = View.GONE
    }

    private fun showStatus(listId: Int, statusId: Int, message: Int) {
        findViewById<View>(listId).visibility = View.GONE
        findViewById<TextView>(statusId).apply {
            setText(message)
            visibility = View.VISIBLE
        }
    }

    private fun bindReaction(view: View, row: ReactionRow) {
        val reaction = row.reaction
        view.findViewById<View>(R.id.avatar).setBackgroundResource(avatarFor(reaction.fromUid))
        view.findViewById<TextView>(R.id.title).text =
            reactionText(this, row.nickname ?: getString(R.string.social_unknown_user), reaction.type)
        view.findViewById<TextView>(R.id.time).text =
            timeAgo(System.currentTimeMillis() - reaction.createdAt)
        view.setOnClickListener { SpotDetailActivity.start(this, reaction.spotId) }
    }

    private fun bindFriend(view: View, row: FriendRow) {
        val now = System.currentTimeMillis()
        val spot = row.latestSpot
        val active = spot?.takeIf { it.expiresAtMillis > now }

        view.findViewById<View>(R.id.avatar).apply {
            setBackgroundResource(avatarFor(row.uid))
            if (active == null) setBackgroundResource(R.drawable.bg_avatar_inactive)
        }
        if (active != null) view.findViewById<View>(R.id.ring).setBackgroundResource(R.drawable.bg_friend_ring)

        view.findViewById<TextView>(R.id.nickname).apply {
            text = row.nickname ?: getString(R.string.social_unknown_user)
            if (active == null) setTextColor(getColor(R.color.ink_sub))
        }
        view.findViewById<TextView>(R.id.status).text = when {
            active == null -> getString(R.string.social_friend_no_spot)
            active.comment.isNotBlank() -> active.comment
            active.placeName.isNotBlank() -> getString(R.string.social_friend_at_place, active.placeName)
            else -> getString(R.string.social_friend_has_spot)
        }
        view.findViewById<TextView>(R.id.time).text = spot?.let { timeAgo(now - it.createdAtMillis) }.orEmpty()
        view.findViewById<TextView>(R.id.badge).apply {
            visibility = if (active != null) View.VISIBLE else View.GONE
            if (active != null) text = remainingText(this@SocialActivity, active.expiresAtMillis - now)
        }
        if (active != null) view.setOnClickListener { SpotDetailActivity.start(this, active.spotId) }
    }

    private fun avatarFor(uid: String) = AVATARS[Math.floorMod(uid.hashCode(), AVATARS.size)]
}

/** "daeun님이 나도 갈래!를 눌렀어요", with the reaction's name highlighted. */
private fun reactionText(context: Context, nickname: String, type: ReactionType): CharSequence {
    val verb = if (type == ReactionType.GO) "눌렀어요" else "보냈어요"
    val text = SpannableStringBuilder(nickname)
    text.setSpan(StyleSpan(Typeface.BOLD), 0, nickname.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    text.append("님이 ")
    val start = text.length
    text.append(type.label)
    text.setSpan(
        ForegroundColorSpan(context.getColor(R.color.olive)),
        start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
    )
    text.setSpan(StyleSpan(Typeface.BOLD), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    return text.append("를 $verb")
}

/** How much longer a spot stays on the map, in the largest whole unit (rounded up). */
private fun remainingText(context: Context, remainingMillis: Long): String {
    val minutes = ((remainingMillis + 59_999) / 60_000).toInt()
    return if (minutes >= 60) context.getString(R.string.social_badge_hours, (minutes + 59) / 60)
    else context.getString(R.string.social_badge_minutes, minutes)
}

/** "방금", "12분 전", "3시간 전", "어제", "2일 전". */
internal fun timeAgo(elapsedMillis: Long): String {
    val minutes = elapsedMillis / 60_000
    val days = minutes / (60 * 24)
    return when {
        minutes < 1 -> "방금"
        minutes < 60 -> "${minutes}분 전"
        days < 1 -> "${minutes / 60}시간 전"
        days < 2 -> "어제"
        else -> "${days}일 전"
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}
