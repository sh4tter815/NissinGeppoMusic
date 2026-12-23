package com.example.nissingeppomusic.ui.components

// アイコンは Lucide（ISC License: https://lucide.dev）のパスデータを Canvas で描画する。
// Lucide is licensed under the ISC License. Copyright (c) 2022-present, Lucide Contributors.

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lucideアイコンの描画データ（24x24座標系のパスと円） */
data class LucideDraw(val paths: List<String>, val circles: List<Triple<Float, Float, Float>> = emptyList())

val LucideHome = LucideDraw(listOf("M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8", "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"))
val LucideWifi = LucideDraw(listOf("M2 8.82a15 15 0 0 1 4.17-2.65 17 17 0 0 1 11.64 0 15 15 0 0 1 4.18 2.65", "M5 12.859a10 10 0 0 1 14 0", "M8.5 16.429a5 5 0 0 1 7 0"), listOf(Triple(12f, 20f, 0.5f)))
val LucideSignal = LucideDraw(listOf("M2 20h.01", "M7 20v-4", "M12 20v-8", "M17 20V8", "M22 4v16"))
val LucideSearch = LucideDraw(listOf("m21 21-4.34-4.34"), listOf(Triple(11f, 11f, 8f)))
val LucideTag = LucideDraw(listOf("M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z"), listOf(Triple(7.5f, 7.5f, 0.5f)))
val LucideEqual = LucideDraw(listOf("M5 9h14", "M5 15h14"))
val LucideChevronsDownUp = LucideDraw(listOf("m7 20 5-5 5 5", "m7 4 5 5 5-5"))
val LucideExpand = LucideDraw(listOf("m15 15 6 6", "m15 9 6-6", "M21 16v5h-5", "M21 8V3h-5", "M3 16v5h5", "m3 21 6-6", "M3 8V3h5", "M9 9 3 3"))
val LucideVolume2 = LucideDraw(listOf("M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z", "M16 9a5 5 0 0 1 0 6", "M19.364 18.364a9 9 0 0 0 0-12.728"))
val LucideFlame = LucideDraw(listOf("M8.5 14.5A2.5 2.5 0 0 0 11 12c0-1.38-.5-2-1-3-1.072-2.143-.224-4.054 2-6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5a7 7 0 1 1-14 0c0-1.153.433-2.294 1-3a2.5 2.5 0 0 0 2.5 2.5z"))
val LucideCassetteTape = LucideDraw(listOf("M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M8 12h8", "m6 20 .7-2.9A1.4 1.4 0 0 1 8.1 16h7.8a1.4 1.4 0 0 1 1.4 1l.7 3"), listOf(Triple(8f, 10f, 2f), Triple(16f, 10f, 2f)))
val LucideMoon = LucideDraw(listOf("M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401"))
val LucideMicOff = LucideDraw(listOf("M12 19v3", "M15 9.34V5a3 3 0 0 0-5.68-1.33", "M16.95 16.95A7 7 0 0 1 5 12v-2", "M18.89 13.23A7 7 0 0 0 19 12v-2", "m2 2 20 20", "M9 9v3a3 3 0 0 0 5.12 2.12"))
val LucideBinary = LucideDraw(listOf("M6 6a2 2 0 0 1 4 0v2a2 2 0 0 1-4 0z", "M14 16a2 2 0 0 1 4 0v2a2 2 0 0 1-4 0z", "M6 20h4", "M14 10h4", "M6 14h2v6", "M14 4h2v6"))
val LucideSettings = LucideDraw(listOf("M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915"), listOf(Triple(12f, 12f, 3f)))
val LucideMenu = LucideDraw(listOf("M4 6h16", "M4 12h16", "M4 18h16"))
val LucideRotateCcw = LucideDraw(listOf("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5"))
val LucideHeart = LucideDraw(listOf("M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"))
val LucideCrown = LucideDraw(listOf("M11.562 3.266a.5.5 0 0 1 .876 0L15.39 8.87a1 1 0 0 0 1.516.294L21.183 5.5a.5.5 0 0 1 .798.519l-2.834 10.246a1 1 0 0 1-.956.734H5.81a1 1 0 0 1-.957-.734L2.02 6.02a.5.5 0 0 1 .798-.519l4.276 3.664a1 1 0 0 0 1.516-.294z", "M5 21h14"))
val LucideExternalLink = LucideDraw(listOf("M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"))
val LucideFolder = LucideDraw(listOf("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"))
val LucidePlus = LucideDraw(listOf("M5 12h14", "M12 5v14"))
val LucidePencil = LucideDraw(listOf("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4"))
val LucideTrash = LucideDraw(listOf("M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"))
val LucideCheck = LucideDraw(listOf("M20 6 9 17l-5-5"))
val LucideArrowUp = LucideDraw(listOf("m5 12 7-7 7 7", "M12 19V5"))
val LucideArrowDown = LucideDraw(listOf("M12 5v14", "m19 12-7 7-7-7"))
val LucideX = LucideDraw(listOf("M18 6 6 18", "m6 6 12 12"))
val LucideRepeat = LucideDraw(listOf("m17 2 4 4-4 4", "M3 11v-1a4 4 0 0 1 4-4h14", "m7 22-4-4 4-4", "M21 13v1a4 4 0 0 1-4 4H3"))
val LucideRepeatOne = LucideDraw(listOf("m17 2 4 4-4 4", "M3 11v-1a4 4 0 0 1 4-4h14", "m7 22-4-4 4-4", "M21 13v1a4 4 0 0 1-4 4H3", "M11 10h1v4"))
val LucideShuffle = LucideDraw(listOf("m18 14 4 4-4 4", "m18 2 4 4-4 4", "M2 18h1.973a4 4 0 0 0 3.3-1.7l5.454-8.6a4 4 0 0 1 3.3-1.7H22", "M2 6h1.972a4 4 0 0 1 3.6 2.2", "M22 18h-6.041a4 4 0 0 1-3.3-1.8l-.359-.45"))
val LucideMusic = LucideDraw(listOf("M21 16V3a1 1 0 0 0-1.28-.96l-10 2.917a1 1 0 0 0-.72.96V19"), listOf(Triple(18f, 16f, 3f), Triple(6f, 19f, 3f)))
val LucideUser = LucideDraw(listOf("M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"), listOf(Triple(12f, 7f, 4f)))
val LucideDisc = LucideDraw(emptyList(), listOf(Triple(12f, 12f, 10f), Triple(12f, 12f, 2f)))
val LucideImage = LucideDraw(listOf("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21"), listOf(Triple(9f, 9f, 2f)))
val LucidePlay = LucideDraw(listOf("M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z"))
val LucidePause = LucideDraw(listOf("M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z"))
val LucideSkipForward = LucideDraw(listOf("M21 4v16", "M6.029 4.285A2 2 0 0 0 3 6v12a2 2 0 0 0 3.029 1.715l9.997-5.998a2 2 0 0 0 .003-3.432z"))
val LucideSkipBack = LucideDraw(listOf("M3 4v16", "M17.971 4.285A2 2 0 0 1 21 6v12a2 2 0 0 1-3.029 1.715l-9.997-5.998a2 2 0 0 1-.003-3.432z"))
val LucideRefreshCcw = LucideDraw(listOf("M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", "M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16", "M16 16h5v5"))
val LucideTimer = LucideDraw(listOf("M10 2h4", "M12 14l3-3"), listOf(Triple(12f, 14f, 8f)))
val LucideCalendar = LucideDraw(listOf("M8 2v4", "M16 2v4", "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M3 10h18"))
val LucideGauge = LucideDraw(listOf("m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0"))
val LucideFileText = LucideDraw(listOf("M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v4a2 2 0 0 0 2 2h4", "M10 9H8", "M16 13H8", "M16 17H8"))
val LucideLanguages = LucideDraw(listOf("m5 8 6 6", "m4 14 6-6 2-3", "M2 5h12", "M7 2h1", "m22 22-5-10-5 10", "M14 18h6"))
val LucideSparkles = LucideDraw(listOf("M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z", "M20 2v4", "M22 4h-4"), listOf(Triple(4f, 20f, 2f)))
val LucideMaximize = LucideDraw(listOf("M8 3H5a2 2 0 0 0-2 2v3", "M21 8V5a2 2 0 0 0-2-2h-3", "M3 16v3a2 2 0 0 0 2 2h3", "M16 21h3a2 2 0 0 0 2-2v-3"))
val LucideMinimize = LucideDraw(listOf("M8 3v3a2 2 0 0 1-2 2H3", "M21 8h-3a2 2 0 0 1-2-2V3", "M3 16h3a2 2 0 0 1 2 2v3", "M16 21v-3a2 2 0 0 1 2-2h3"))
val LucideListMusic = LucideDraw(listOf("M16 5H3", "M11 12H3", "M11 19H3", "M21 16V5"), listOf(Triple(18f, 16f, 3f)))
val LucideTrendingUp = LucideDraw(listOf("M16 7h6v6", "m22 7-8.5 8.5-5-5L2 17"))
val LucideTrendingDown = LucideDraw(listOf("M16 17h6v-6", "m22 17-8.5-8.5-5 5L2 7"))

/** フォルダ階層の疑似エントリ用アイコン（M231）。対象外（実フォルダ等）は null を返し、呼び出し側の既定アイコンを使う */
fun folderPseudoIcon(id: String): LucideDraw? = when (id) {
    "NEW_FOLDER" -> LucidePlus
    "smart::favorites" -> LucideHeart
    "cat::ranking" -> LucideCrown
    "cat::recommend" -> LucideSparkles
    "cat::meaning", "cat::color", "cat::quiz" -> LucideExternalLink
    "rank::title" -> LucideMusic
    "rank::artist" -> LucideUser
    "smart::unplayed" -> LucideSparkles
    "smart::frequent" -> LucideTrendingUp
    "smart::stale" -> LucideTrendingDown
    "smart::nolyrics" -> LucideListMusic
    "smart::noruby" -> LucideLanguages
    else -> null
}
val LucideListVideo = LucideDraw(listOf("M21 5H3", "M10 12H3", "M10 19H3", "M15 12.003a1 1 0 0 1 1.517-.859l4.997 2.997a1 1 0 0 1 0 1.718l-4.997 2.997a1 1 0 0 1-1.517-.86z"))
val LucideAudioWaveform = LucideDraw(listOf("M2 13a2 2 0 0 0 2-2V7a2 2 0 0 1 4 0v13a2 2 0 0 0 4 0V4a2 2 0 0 1 4 0v13a2 2 0 0 0 4 0v-4a2 2 0 0 1 2-2"))
val LucideSlidersHorizontal = LucideDraw(listOf("M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3"))
val LucideListOrdered = LucideDraw(listOf("M11 5h10", "M11 12h10", "M11 19h10", "M4 4h1v5", "M4 9h2", "M6.5 20H3.4c0-1 2.6-1.925 2.6-3.5a1.5 1.5 0 0 0-2.6-1.02"))
val LucideClapperboard = LucideDraw(listOf("m12.296 3.464 3.02 3.956", "M20.2 6 3 11l-.9-2.4c-.3-1.1.3-2.2 1.3-2.5l13.5-4c1.1-.3 2.2.3 2.5 1.3z", "M3 11h18v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "m6.18 5.276 3.1 3.899"))
val LucideCaptions = LucideDraw(listOf("M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M7 15h4M15 15h2M7 11h2M13 11h4"))

@Composable
fun LucideIcon(icon: LucideDraw, size: Dp = 24.dp, color: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val sc = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * sc, cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (d in icon.paths) drawPath(lucidePath(d, sc), color = color, style = stroke)
        for ((cx, cy, r) in icon.circles) {
            drawCircle(color = color, radius = r * sc, center = Offset(cx * sc, cy * sc), style = stroke)
        }
    }
}

@Composable
fun WhiteHomeIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideHome, size, color)
}

@Composable
fun WhiteSearchIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideSearch, size, color)
}

@Composable
fun WhiteGearIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideSettings, size, color)
}

@Composable
fun WhiteHamburgerIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideMenu, size, color)
}

@Composable
fun WhiteFolderIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideFolder, size, color)
}

/** フォルダの形そのものを塗りつぶす版（単色アイコンの背景色でフォルダの形の背景を作る用） */
@Composable
fun FilledFolderIcon(size: Dp = 22.dp, color: Color = Color.White) {
    Canvas(modifier = Modifier.size(size)) {
        val sc = this.size.minDimension / 24f
        for (d in LucideFolder.paths) drawPath(lucidePath(d, sc), color = color, style = Fill)
    }
}

@Composable
fun WhitePlusIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucidePlus, size, color)
}

@Composable
fun WhiteEditIcon(size: Dp = 16.dp, color: Color = Color(0xFF88C0FF)) {
    LucideIcon(LucidePencil, size, color)
}

@Composable
fun WhiteDeleteIcon(size: Dp = 16.dp, color: Color = Color(0xFFFF5252)) {
    LucideIcon(LucideTrash, size, color)
}

@Composable
fun WhiteCheckIcon(size: Dp = 16.dp, color: Color = Color(0xFF4CAF50)) {
    LucideIcon(LucideCheck, size, color)
}

val LucideMic = LucideDraw(listOf("M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z", "M19 10v2a7 7 0 0 1-14 0v-2", "M12 19v3"))
val LucideSquare = LucideDraw(listOf("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z"))

@Composable
fun WhiteCloseIcon(size: Dp = 16.dp, color: Color = Color.Gray) {
    LucideIcon(LucideX, size, color)
}

// ===== 音楽アプリ専用（アルバム/アーティスト表示用に残す） =====
@Composable
fun WhiteMusicNoteIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideMusic, size, color)
}

@Composable
fun WhitePersonIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideUser, size, color)
}

@Composable
fun WhiteAlbumIcon(size: Dp = 22.dp, color: Color = Color.White) {
    LucideIcon(LucideDisc, size, color)
}

// M663: 歌詞タイミング作成画面のアイコンボタン用
val LucideChevronUp = LucideDraw(listOf("m18 15-6-6-6 6"))
val LucideChevronDown = LucideDraw(listOf("m6 9 6 6 6-6"))
val LucideChevronLeft = LucideDraw(listOf("m15 18-6-6 6-6"))
val LucideChevronRight = LucideDraw(listOf("m9 18 6-6-6-6"))
val LucideUndo2 = LucideDraw(listOf("M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11"))
val LucideBan = LucideDraw(listOf("m4.9 4.9 14.2 14.2"), listOf(Triple(12f, 12f, 10f)))
val LucideScissors = LucideDraw(listOf("M20 4 8.12 15.88", "M14.47 14.48 20 20", "M8.12 8.12 12 12"), listOf(Triple(6f, 6f, 3f), Triple(6f, 18f, 3f)))
val LucideMinus = LucideDraw(listOf("M5 12h14"))
// M664: 同期ボタン用の磁石
// M669: 本家Lucideの Magnet（斜めのU字磁石）に差し替え
val LucideMagnet = LucideDraw(listOf("m6 15-4-4 6.75-6.77a7.79 7.79 0 0 1 11 11L13 22l-4-4 6.39-6.36a2.14 2.14 0 0 0-3-3L6 15", "m5 8 4 4", "m12 15 4 4"))
val LucideRedo2 = LucideDraw(listOf("m15 14 5-5-5-5", "M20 9H9.5A5.5 5.5 0 0 0 4 14.5 5.5 5.5 0 0 0 9.5 20H13"))
