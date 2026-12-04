package com.example.nissingeppomusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.nissingeppomusic.ui.components.LucideHeart
import com.example.nissingeppomusic.ui.components.LucideIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * お気に入りの登録/解除のたびに画面中央へハートを弾ませて出す（M171）。
 * ポインタインプットを持たないのでタッチは透過する。
 * favorited=true は登録（ピンク）、false は解除（白）の表示。
 */
@Composable
fun FavoriteBurstOverlay(trigger: Int, favorited: Boolean) {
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
        LucideIcon(
            icon = LucideHeart,
            size = 96.dp,
            color = if (favorited) Color(0xFFFF5C8A) else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.scale(scaleAnim.value).alpha(alphaAnim.value)
        )
    }
}
