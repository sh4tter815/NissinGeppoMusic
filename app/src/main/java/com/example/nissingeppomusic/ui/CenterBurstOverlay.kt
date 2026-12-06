package com.example.nissingeppomusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import com.example.nissingeppomusic.ui.components.LocalLauncherFontFamily
import com.example.nissingeppomusic.ui.components.LucideDraw
import com.example.nissingeppomusic.ui.components.LucideIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 中央バーストの状態ホルダー（M215）。
 * お気に入りと再生操作のバースト状態を1オブジェクトに集約する。
 * MergeScreen の最大ラムダが捕捉する状態の数を減らすためのもので、
 * 状態を個別に持つと起動時 VerifyError の上限に当たる。
 */
class CenterBurstState {
    var favTrigger by mutableIntStateOf(0)
    var favorited by mutableStateOf(true)
    /** 再生操作フィードバック: (種類, 回数) */
    var playback by mutableStateOf<Pair<String, Int>>("" to 0)

    /** ソート変更フィードバック: (種類, 回数)（M375） */
    var sort by mutableStateOf<Pair<String, Int>>("" to 0)
    // ソート変更の検出用: 前回値と初回フラグ（M375）
    var sortInit = false
    var sortPrevMode = ""
    var sortPrevDesc = false
    var sortPrevAlbumByTitle = false
}

/**
 * 画面中央にアイコンを弾ませて出す共通オーバーレイ（M208）。
 * お気に入りのハート（M171）と再生操作のフィードバック（再生/一時停止/次曲/前曲）で共用する。
 * ポインタインプットを持たないのでタッチは透過する。
 * trigger が増えるたびに1回再生する。
 */
@Composable
fun CenterBurstOverlay(trigger: Int, icon: LucideDraw, color: Color, size: Dp = 96.dp, label: String? = null) {
    if (trigger <= 0) return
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
            delay(430)
            alphaAnim.animateTo(0f, animationSpec = tween(durationMillis = 220))
        }
        delay(800)
        visible = false
    }
    if (!visible) return
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (label == null) {
            LucideIcon(
                icon = icon,
                size = size,
                color = color,
                modifier = Modifier.scale(scaleAnim.value).alpha(alphaAnim.value)
            )
        } else {
            // ラベル付き（M375）: アイコンの下に文字を添えて、まとめて弾ませる
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.scale(scaleAnim.value).alpha(alphaAnim.value)
            ) {
                LucideIcon(icon = icon, size = 72.dp, color = color)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = label,
                    color = color,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = LocalLauncherFontFamily.current
                )
            }
        }
    }
}
