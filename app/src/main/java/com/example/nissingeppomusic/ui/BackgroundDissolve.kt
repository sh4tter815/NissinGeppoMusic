package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color

/**
 * 背景のディゾルブ（クロスフェード）用の状態ホルダー（M224）。
 * 表示中の背景（アートワーク＋色）と、フェード元の背景を保持する。
 * 状態は BrowseFocusState の中に1つだけ持ち、MergeScreen のラムダ捕捉を増やさない。
 */
class BackgroundDissolveState {
    var displayedArt: Bitmap? = null
    var displayedBg: Color? = null
    var displayedAccent: Color? = null
    var displayedSub: Color? = null
    var displayedThird: Color? = null
    var prevArt: Bitmap? = null
    var prevBg: Color? = null
    var prevAccent: Color? = null
    var prevSub: Color? = null
    var prevThird: Color? = null
    var hasPrev: Boolean = false
    var initialized: Boolean = false
    val fade = Animatable(1f)
}

/**
 * 背景の対象（アートワーク＋色）が変わったら、前の背景を保持して
 * 新しい背景を 450ms でディゾルブ表示する。
 */
@Composable
fun BackgroundDissolveEffect(
    state: BackgroundDissolveState,
    art: Bitmap?,
    bg: Color?,
    accent: Color?,
    sub: Color?,
    third: Color?
) {
    LaunchedEffect(art, bg, accent, sub, third) {
        if (!state.initialized) {
            state.displayedArt = art
            state.displayedBg = bg
            state.displayedAccent = accent
            state.displayedSub = sub
            state.displayedThird = third
            state.initialized = true
            state.fade.snapTo(1f)
        } else if (artContentChanged(state.displayedArt, art) || state.displayedBg != bg ||
            state.displayedAccent != accent || state.displayedSub != sub || state.displayedThird != third
        ) {
            state.prevArt = state.displayedArt
            state.prevBg = state.displayedBg
            state.prevAccent = state.displayedAccent
            state.prevSub = state.displayedSub
            state.prevThird = state.displayedThird
            state.hasPrev = true
            state.displayedArt = art
            state.displayedBg = bg
            state.displayedAccent = accent
            state.displayedSub = sub
            state.displayedThird = third
            state.fade.snapTo(0f)
            state.fade.animateTo(1f, tween(450))
        }
    }
}

/** アートワークの「内容」が変わったか（M233）。同じ画像の別インスタンスでは変わったことにしない */
private fun artContentChanged(a: Bitmap?, b: Bitmap?): Boolean = when {
    a == null && b == null -> false
    a == null || b == null -> true
    else -> !runCatching { a.sameAs(b) }.getOrDefault(a === b)
}
