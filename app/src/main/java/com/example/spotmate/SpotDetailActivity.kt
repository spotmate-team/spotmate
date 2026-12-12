package com.example.spotmate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import kotlin.coroutines.cancellation.CancellationException

// 스팟 상세 화면을 여는 Activity
// Java에서 열 때: SpotDetailActivity.start(context, spotId);
class SpotDetailActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val spotId = intent.getStringExtra(EXTRA_SPOT_ID)
        if (spotId.isNullOrBlank()) {
            finish()
            return
        }
        val myUid = FirebaseAuth.getInstance().currentUser?.uid // 로그아웃이면 null

        setContent {
            MaterialTheme {
                SpotDetailRoute(
                    spotId = spotId,
                    myUid = myUid,
                    myLocation = rememberMyLocation(),
                    spotRepository = remember { FirestoreSpotRepository() },
                    reactionRepository = remember { FirestoreReactionRepository() },
                    onBack = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_SPOT_ID = "spotId"

        @JvmStatic
        fun start(context: Context, spotId: String) {
            val intent = Intent(context, SpotDetailActivity::class.java)
                .putExtra(EXTRA_SPOT_ID, spotId)
            context.startActivity(intent)
        }
    }
}

private sealed interface SpotLoadState {
    object Loading : SpotLoadState
    class Loaded(val spot: SpotDetail) : SpotLoadState
    object NotFound : SpotLoadState
    object Failed : SpotLoadState
}

// spotId로 스팟 불러와서 상세 화면 보여주기 (로딩 / 없음 / 실패 처리)
@Composable
fun SpotDetailRoute(
    spotId: String,
    myUid: String?,
    myLocation: MyLocationState,
    spotRepository: SpotRepository,
    reactionRepository: ReactionRepository,
    onBack: () -> Unit,
) {
    var state by remember(spotId) { mutableStateOf<SpotLoadState>(SpotLoadState.Loading) }
    var retryCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(spotId, retryCount) {
        state = SpotLoadState.Loading
        state = try {
            spotRepository.getSpot(spotId)?.let { SpotLoadState.Loaded(it) } ?: SpotLoadState.NotFound
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpotLoadState.Failed
        }
    }

    when (val s = state) {
        is SpotLoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF3F6B12))
        }
        is SpotLoadState.Loaded -> SpotDetailScreen(
            spot = s.spot,
            myUid = myUid,
            myLat = (myLocation as? MyLocationState.Ready)?.latitude,
            myLng = (myLocation as? MyLocationState.Ready)?.longitude,
            distanceFallback = myLocation.message(),
            repository = reactionRepository,
            onBack = onBack,
        )
        is SpotLoadState.NotFound -> MessageScreen(
            title = "스팟을 찾을 수 없어요",
            message = "6시간이 지나 사라졌거나 삭제된 스팟이에요",
            onBack = onBack,
        )
        is SpotLoadState.Failed -> MessageScreen(
            title = "스팟을 불러오지 못했어요",
            message = "네트워크를 확인하고 다시 시도해 주세요",
            onBack = onBack,
            onRetry = { retryCount++ },
        )
    }
}

@Composable
private fun MessageScreen(
    title: String,
    message: String,
    onBack: () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(message, fontSize = 14.sp, color = Color(0xFF8A8A8A), modifier = Modifier.padding(top = 8.dp))
            Row(
                modifier = Modifier.padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onBack, shape = RoundedCornerShape(50)) { Text("돌아가기") }
                if (onRetry != null) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3F6B12))
                    ) { Text("다시 시도") }
                }
            }
        }
    }
}

@Preview(name = "불러오기 성공", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailRouteLoadedPreview() {
    SpotDetailRoute(
        spotId = "dummy_spot_1",
        myUid = "uid_me",
        myLocation = MyLocationState.Ready(DUMMY_MY_LAT, DUMMY_MY_LNG),
        spotRepository = remember { FakeSpotRepository() },
        reactionRepository = remember { FakeReactionRepository(delayMillis = 300) },
        onBack = {},
    )
}

@Preview(name = "스팟 없음", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
fun SpotDetailRouteNotFoundPreview() {
    SpotDetailRoute(
        spotId = "no_such_spot",
        myUid = "uid_me",
        myLocation = MyLocationState.Loading,
        spotRepository = remember { FakeSpotRepository(emptyMap()) },
        reactionRepository = remember { FakeReactionRepository() },
        onBack = {},
    )
}