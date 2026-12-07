package com.example.nissingeppomusic.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 回線切り替わりの中央通知（M390）の状態ホルダー。
 * kind: "wifi" / "mobile"。trigger が増えるたびに1回アニメーションする。
 */
object NetworkSwitchState {
    var kind by mutableStateOf<String?>(null)
    var trigger by mutableIntStateOf(0)
}

/** 現在のデフォルト回線の種別（wifi / mobile / その他は null） */
private fun currentNetworkKind(context: Context): String? {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return null) ?: return null
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
        else -> null
    }
}

/**
 * 回線が Wi-Fi ⇔ モバイルに切り替わったら、画面中央にアイコン＋ラベルを
 * 弾ませて知らせるオーバーレイ（M390）。起動直後の初期状態では出さない。
 * MainActivity には呼び出し1行だけを置く。
 */
@Composable
fun NetworkSwitchOverlay() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        var prev: String? = null
        var initialized = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val kind = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
                    else -> null
                }
                if (!initialized) {
                    // 起動直後の初期状態は通知しない
                    prev = kind
                    initialized = true
                    return
                }
                if (kind != null && kind != prev) {
                    NetworkSwitchState.kind = kind
                    NetworkSwitchState.trigger++
                }
                if (kind != null) prev = kind
            }
        }
        if (cm != null) {
            prev = currentNetworkKind(context)
            initialized = prev != null
            try {
                cm.registerDefaultNetworkCallback(callback)
            } catch (e: Exception) {
                // 登録できない環境では通知なし（表示だけの機能なので握りつぶす）
            }
        }
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
                // 登録されていなければ例外になる。握りつぶす
            }
        }
    }

    val trigger = NetworkSwitchState.trigger
    if (trigger <= 0) return
    val kind = NetworkSwitchState.kind ?: return
    var visible by remember { mutableStateOf(false) }
    val scaleAnim = remember { Animatable(0.4f) }
    val alphaAnim = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        visible = true
        launch {
            scaleAnim.snapTo(0.4f)
            scaleAnim.animateTo(1.15f, animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
            scaleAnim.animateTo(1f, animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing))
        }
        launch {
            alphaAnim.snapTo(0f)
            alphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 120))
            delay(900)
            alphaAnim.animateTo(0f, animationSpec = tween(durationMillis = 300))
        }
        delay(1400)
        visible = false
    }
    if (!visible) return
    Box(modifier = Modifier.fillMaxSize().zIndex(600f), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(scaleAnim.value).alpha(alphaAnim.value)
        ) {
            LucideIcon(
                icon = if (kind == "wifi") LucideWifi else LucideSignal,
                size = 72.dp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (kind == "wifi") "Wi-Fiに接続しました" else "モバイル回線に切り替わりました",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFontHolder.uiFamily
            )
        }
    }
}
