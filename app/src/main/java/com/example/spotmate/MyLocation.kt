package com.example.spotmate

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// 내 현재 위치 상태
sealed interface MyLocationState {
    object Loading : MyLocationState      // 찾는 중
    object Denied : MyLocationState       // 권한 거절
    object Unavailable : MyLocationState  // 위치를 못 찾음 (GPS 꺼짐 등)
    class Ready(val latitude: Double, val longitude: Double) : MyLocationState
}

// 위치 모를 때 거리 자리에 보여줄 말
fun MyLocationState.message(): String = when (this) {
    MyLocationState.Loading -> "위치 확인 중"
    MyLocationState.Denied -> "위치 권한이 필요해요"
    MyLocationState.Unavailable -> "위치를 찾을 수 없어요"
    is MyLocationState.Ready -> ""
}

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

// 권한 요청 → 현재 위치 가져오기
@Composable
fun rememberMyLocation(): MyLocationState {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    var state by remember { mutableStateOf<MyLocationState>(MyLocationState.Loading) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        granted = result.values.any { it }
        if (!granted) state = MyLocationState.Denied
    }

    // 처음 들어왔을 때 권한 없으면 요청
    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(LOCATION_PERMISSIONS)
    }

    // 권한 있으면 위치 가져오기
    LaunchedEffect(granted) {
        if (granted) {
            state = MyLocationState.Loading
            state = loadCurrentLocation(context)
                ?.let { MyLocationState.Ready(it.latitude, it.longitude) }
                ?: MyLocationState.Unavailable
        }
    }
    return state
}

private fun hasLocationPermission(context: Context): Boolean =
    LOCATION_PERMISSIONS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

@SuppressLint("MissingPermission") // 권한 확인 후에만 호출
private suspend fun loadCurrentLocation(context: Context): Location? = try {
    val client = LocationServices.getFusedLocationProviderClient(context)
    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
        ?: client.lastLocation.await()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}