package com.example.spotmate

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val SpotGreen = Color(0xFF3F6B12)
private val SpotGreenLight = Color(0xFFEAF2DC)
private val SpotYellow = Color(0xFFF7C910)
private val SpotMap = Color(0xFFCBD5C0)
private val SpotGray = Color(0xFF8A8A8A)

const val SPOT_LIFETIME_MILLIS = 6 * 60 * 60 * 1000L // 6시간
const val VIDEO_MAX_MILLIS = 3_000 // 3초

data class SpotDetail(
    val spotId: String,
    val authorUid: String,
    val authorName: String,
    val placeName: String,
    val latitude: Double,
    val longitude: Double,
    val createdAtMillis: Long,
    val mediaType: MediaType,
    val mediaUrl: String = "", // Storage 주소 (없으면 빈 칸)
    val comment: String, // 150자 이내
    val mood: Mood,
    val tags: List<String>,
) {
    val expiresAtMillis: Long get() = createdAtMillis + SPOT_LIFETIME_MILLIS
}

enum class MediaType { PHOTO, VIDEO }

enum class Mood(val emoji: String, val label: String) {
    GREAT("😆", "최고야"),
    GOOD("☺", "기분 좋음"),
    SOSO("😐", "그저 그래"),
    BAD("😣", "별로야"),
    TIRED("😪", "피곤해"),
}

enum class ReactionType(
    val emoji: String,
    val label: String,
    val firestoreValue: String,
    val sentMessage: String,
) {
    GO("🏃", "나도 갈래!", "go", "님에게 나도 갈래!를 보냈어요"),
    POKE("👉", "찌르기", "poke", "님을 찔렀어요"),
    CURIOUS("❓", "여기 궁금해", "curious", "님에게 여기 궁금해를 보냈어요"),
}

// TODO 현재 위치 받아오기 전까지 임시값 (숭실대 정문)
const val DUMMY_MY_LAT = 37.4963
const val DUMMY_MY_LNG = 126.9572

// 테스트용
fun dummySpot(
    authorUid: String = "uid_seeun",
    minutesAgo: Int = 48,
) = SpotDetail(
    spotId = "dummy_spot_1",
    authorUid = authorUid,
    authorName = "seeun",
    placeName = "숭실대학교",
    latitude = 37.4991,
    longitude = 126.9583,
    createdAtMillis = System.currentTimeMillis() - minutesAgo * 60 * 1000L,
    mediaType = MediaType.VIDEO,
    comment = "공강 시간에 카공 중. 콘센트 자리 아직 남아 있어요!",
    mood = Mood.GOOD,
    tags = listOf("카공하기좋은"),
)

@Composable
fun SpotDetailScreen(
    spot: SpotDetail = dummySpot(),
    myUid: String? = "uid_me", // TODO 로그인 붙으면 FirebaseAuth uid로 (로그아웃이면 null)
    myLat: Double? = DUMMY_MY_LAT, // 위치 모르면 null
    myLng: Double? = DUMMY_MY_LNG,
    distanceFallback: String = "위치 확인 중", // 위치 모를 때 거리 대신 보여줄 말
    repository: ReactionRepository = remember { FakeReactionRepository(delayMillis = 300) },
    onBack: () -> Unit = {},
    onReactionChanged: (type: ReactionType, selected: Boolean) -> Unit = { _, _ -> },
) {
    // 남은 시간 갱신용
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }

    val remainingMillis = (spot.expiresAtMillis - now).coerceAtLeast(0)
    val isExpired = remainingMillis == 0L
    val isMine = myUid != null && spot.authorUid == myUid
    val distance = if (myLat != null && myLng != null) {
        distanceMeters(myLat, myLng, spot.latitude, spot.longitude)
    } else {
        null
    }

    var myReactions by remember { mutableStateOf(emptySet<ReactionType>()) }
    var isSaving by remember { mutableStateOf(false) } // 저장 중이면 버튼 막기
    var toastMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // 들어오면 내가 누른 반응 불러오기
    LaunchedEffect(spot.spotId, myUid) {
        myReactions = repository.myReactions(spot.spotId, myUid)
    }

    // 시트 드래그
    var sheetDragY by remember { mutableFloatStateOf(0f) }

    fun toggle(type: ReactionType) {
        if (isSaving) return // 연타 방지
        scope.launch {
            isSaving = true
            try {
                val result = repository.toggle(spot.spotId, myUid, spot.authorUid, type, spot.expiresAtMillis)
                myReactions = repository.myReactions(spot.spotId, myUid)
                toastMessage = when (result) {
                    ToggleResult.ADDED -> "${spot.authorName}${type.sentMessage}"
                    ToggleResult.REMOVED -> "${type.label} 반응을 취소했어요"
                    ToggleResult.EXPIRED -> "만료된 스팟에는 반응할 수 없어요"
                    ToggleResult.MY_SPOT -> "내 스팟에는 반응할 수 없어요"
                    ToggleResult.NOT_LOGGED_IN -> "로그인 후 반응할 수 있어요"
                }
                when (result) {
                    ToggleResult.ADDED -> onReactionChanged(type, true)
                    ToggleResult.REMOVED -> onReactionChanged(type, false)
                    else -> {}
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toastMessage = "저장에 실패했어요. 다시 시도해 주세요"
            } finally {
                isSaving = false
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2_000)
            toastMessage = null
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {

        // TODO 지도 붙이기
        MapHeader(mood = spot.mood, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 220.dp)
                .offset { IntOffset(0, sheetDragY.roundToInt()) }
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color.White)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                // 손잡이 내리면 닫힘
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (sheetDragY > 250f) onBack()
                                    sheetDragY = 0f
                                },
                                onDragCancel = { sheetDragY = 0f },
                            ) { _, dragAmount ->
                                sheetDragY = (sheetDragY + dragAmount).coerceAtLeast(0f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(SpotGreenLight)
                    )
                }
                Spacer(Modifier.height(4.dp))

                AuthorRow(
                    spot = spot,
                    distanceMeters = distance,
                    distanceFallback = distanceFallback,
                    remainingMillis = remainingMillis,
                    now = now,
                )
                Spacer(Modifier.height(16.dp))

                MediaBox(mediaType = spot.mediaType, mediaUrl = spot.mediaUrl, autoPlay = !isExpired)
                Spacer(Modifier.height(16.dp))

                // 한마디 없으면 안 보이게
                if (spot.comment.isNotBlank()) {
                    Text(spot.comment, fontSize = 15.sp, color = Color(0xFF222222))
                    Spacer(Modifier.height(12.dp))
                }

                // 기분 먼저, 태그 많으면 옆으로 스크롤
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GreenChip("${spot.mood.emoji} ${spot.mood.label}")
                    spot.tags.forEach { GreenChip("#$it") }
                }
                Spacer(Modifier.height(24.dp))
            }

            when {
                isExpired -> NoticeBar("6시간이 지나 지도에서 사라진 스팟이에요")
                isMine -> NoticeBar("내 스팟에는 반응할 수 없어요")
                else -> ReactionButtons(
                    selected = myReactions,
                    enabled = !isSaving,
                    onClick = { toggle(it) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        }

        toastMessage?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 140.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xDD222222))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(msg, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MapHeader(mood: Mood, onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .background(SpotMap)
    ) {
        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Text("‹", fontSize = 26.sp, color = Color.Black)
        }
        // 핀 + 기분
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-10).dp)
                .size(64.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .border(3.dp, SpotGreen, CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFFF5D35A), Color(0xFFD9A520))))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, SpotGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(mood.emoji, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun AuthorRow(
    spot: SpotDetail,
    distanceMeters: Int?,
    distanceFallback: String,
    remainingMillis: Long,
    now: Long,
) {
    val isExpired = remainingMillis == 0L
    Row(verticalAlignment = Alignment.CenterVertically) {
        // 프로필 (임시)
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFF5D35A), Color(0xFFD9A520))))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(spot.authorName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                "${spot.placeName} · ${distanceMeters?.let { formatDistance(it) } ?: distanceFallback} · ${formatElapsed(now - spot.createdAtMillis)}",
                fontSize = 13.sp,
                color = SpotGray
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (isExpired) Color(0xFFE0E0E0) else SpotYellow)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                if (isExpired) "만료됨" else "⏱ ${formatRemaining(remainingMillis)} 남음",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isExpired) SpotGray else Color(0xFF3A2E00)
            )
        }
    }
}

// 사진 / 3초 영상
// mediaUrl 있으면 실제 파일(Coil, ExoPlayer), 없으면 임시 화면
@Composable
private fun MediaBox(mediaType: MediaType, mediaUrl: String, autoPlay: Boolean = true) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF6B5B4B)),
        contentAlignment = Alignment.Center
    ) {
        when {
            mediaUrl.isBlank() -> PlaceholderMedia(mediaType, autoPlay)
            mediaType == MediaType.PHOTO -> PhotoMedia(mediaUrl)
            else -> VideoMedia(mediaUrl, autoPlay)
        }
    }
}

@Composable
private fun PhotoMedia(url: String) {
    SubcomposeAsyncImage(
        model = url,
        contentDescription = "스팟 사진",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
        loading = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        },
        error = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("사진을 불러오지 못했어요", color = Color.White, fontSize = 14.sp)
            }
        },
    )
}

// 들어오면 한 번 자동재생, 3초에서 멈춤, 누르면 처음부터 다시
@Composable
private fun VideoMedia(url: String, autoPlay: Boolean) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            volume = 0f
            prepare()
            playWhenReady = autoPlay
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    // 화면 나가면 플레이어 정리
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isLoading = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // 진행바 갱신 + 3초 넘으면 멈추기
    LaunchedEffect(player) {
        while (true) {
            val duration = player.duration.takeIf { it > 0 } ?: VIDEO_MAX_MILLIS.toLong()
            val limit = minOf(duration, VIDEO_MAX_MILLIS.toLong())
            val position = player.currentPosition
            progress = (position.toFloat() / limit).coerceIn(0f, 1f)
            if (player.isPlaying && position >= VIDEO_MAX_MILLIS) player.pause()
            delay(50)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = !failed) {
                player.seekTo(0)
                player.play()
            }
    ) {
        if (failed) {
            Text(
                "영상을 불러오지 못했어요",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        VideoBadge(Modifier.align(Alignment.TopStart))

        when {
            failed -> {}
            isLoading && !isPlaying -> CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.align(Alignment.Center).size(28.dp)
            )
            !isPlaying -> PlayButton(Modifier.align(Alignment.Center))
        }

        ProgressBar(progress, Modifier.align(Alignment.BottomCenter))
    }
}

// mediaUrl 없을 때 (테스트/미리보기용)
@Composable
private fun PlaceholderMedia(mediaType: MediaType, autoPlay: Boolean) {
    val progress = remember { Animatable(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun play() {
        if (isPlaying) return
        scope.launch {
            isPlaying = true
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(VIDEO_MAX_MILLIS, easing = LinearEasing))
            isPlaying = false
        }
    }

    // 들어오면 한 번 자동재생
    LaunchedEffect(Unit) {
        if (autoPlay && mediaType == MediaType.VIDEO) play()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = mediaType == MediaType.VIDEO) { play() },
        contentAlignment = Alignment.Center
    ) {
        when (mediaType) {
            MediaType.VIDEO -> {
                VideoBadge(Modifier.align(Alignment.TopStart))
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000)),
                    contentAlignment = Alignment.Center
                ) {
                    val secLeft = ((1f - progress.value) * VIDEO_MAX_MILLIS / 1000f)
                    Text(
                        if (isPlaying) String.format("%.1f", secLeft) else "▶",
                        color = Color.White,
                        fontSize = if (isPlaying) 15.sp else 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                ProgressBar(progress.value, Modifier.align(Alignment.BottomCenter))
            }
            MediaType.PHOTO -> {
                Text("📷 사진", color = Color.White, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun VideoBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(12.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0x99000000))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text("3초 영상", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PlayButton(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(Color(0x66000000)),
        contentAlignment = Alignment.Center
    ) {
        Text("▶", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// 진행바
@Composable
private fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(12.dp)
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x55FFFFFF))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress)
                .height(3.dp)
                .background(Color.White)
        )
    }
}

@Composable
private fun GreenChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(SpotGreenLight)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SpotGreen)
    }
}

@Composable
private fun NoticeBar(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFF2F2F2))
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = SpotGray, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ReactionButtons(
    selected: Set<ReactionType>,
    enabled: Boolean,
    onClick: (ReactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val goSelected = ReactionType.GO in selected
        Button(
            onClick = { onClick(ReactionType.GO) },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (goSelected) SpotGreenLight else SpotGreen,
                contentColor = if (goSelected) SpotGreen else Color.White
            ),
            border = if (goSelected) BorderStroke(1.5.dp, SpotGreen) else null
        ) {
            Text(
                if (goSelected) "✓ 나도 갈래! 보냈어요" else "${ReactionType.GO.emoji} ${ReactionType.GO.label}",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(ReactionType.POKE, ReactionType.CURIOUS).forEach { type ->
                val isOn = type in selected
                OutlinedButton(
                    onClick = { onClick(type) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, SpotGreen),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isOn) SpotGreen else Color.White,
                        contentColor = if (isOn) Color.White else SpotGreen
                    )
                ) {
                    Text(
                        if (isOn) "✓ ${type.label}" else "${type.emoji} ${type.label}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

// 하버사인
fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Int {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
    return (r * 2 * atan2(sqrt(a), sqrt(1 - a))).toInt()
}

private fun formatDistance(meters: Int): String =
    if (meters < 1000) "${meters}m" else String.format("%.1fkm", meters / 1000.0)

private fun formatElapsed(elapsedMillis: Long): String {
    val min = elapsedMillis / 60_000
    return when {
        min < 1 -> "방금 전"
        min < 60 -> "${min}분 전"
        else -> "${min / 60}시간 전"
    }
}

private fun formatRemaining(remainingMillis: Long): String {
    val totalMin = remainingMillis / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 -> "${h}시간 ${m}분"
        m > 0 -> "${m}분"
        else -> "1분 미만"
    }
}

@Preview(name = "친구 스팟", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailScreenPreview() {
    SpotDetailScreen()
}

@Preview(name = "내 스팟", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailMinePreview() {
    SpotDetailScreen(spot = dummySpot(authorUid = "uid_me"))
}

@Preview(name = "만료된 스팟", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailExpiredPreview() {
    SpotDetailScreen(spot = dummySpot(minutesAgo = 400))
}

@Preview(name = "한마디 없음 + 태그 많음", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailNoCommentPreview() {
    SpotDetailScreen(
        spot = dummySpot().copy(
            comment = normalizeComment("   "),
            mood = moodFromValue("TIRED"),
            tags = normalizeTags(listOf("#카공하기좋은", "혼밥", "#혼밥", "산책로", "카페", "분위기좋은", "야경")),
        )
    )
}

@Preview(name = "위치 권한 없음", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailNoLocationPreview() {
    SpotDetailScreen(myLat = null, myLng = null, distanceFallback = "위치 권한이 필요해요")
}