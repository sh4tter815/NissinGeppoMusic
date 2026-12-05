package com.example.nissingeppomusic.ui.components

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.nissingeppomusic.R
import java.io.File

val LocalLauncherFontFamily = compositionLocalOf<FontFamily> { FontFamily.Default }

val LocalLauncherFontWeight = compositionLocalOf { FontWeight.Light }

fun loadCustomFontFamily(path: String?): FontFamily? {
    if (path.isNullOrBlank()) return null
    return try {
        val file = File(path)
        if (file.exists()) {
            val typeface = Typeface.createFromFile(file)
            FontFamily(typeface)
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}

val DenkiChipFontFamily = FontFamily(Font(R.font.denkichip_font))

val TsukuhouFontFamily = FontFamily(Font(R.font.tsukuhou_font))

// レシート／Free License／Montserrat はダウンロード式化（M178）で res/font から外した。
// 選択時は FontDownloader が filesDir/downloaded_fonts へ取得し、ここではそのファイルを引く

// ドパガキ用フォント（音楽側にはまだ dopagaki_font.ttf が無いため暫定で Default。
// 本物のフォントファイルを res/font に追加したら Font(R.font.dopagaki_font) に差し替える）
val DopagakiFontFamily: FontFamily = FontFamily.Default

fun parseFontFamily(fontChoice: String, customPath: String?): FontFamily {
    return when (fontChoice) {
        "denkichip" -> DenkiChipFontFamily
        "tsukuhou" -> TsukuhouFontFamily
        "receipt", "freelicense", "montserratbi", "f56", "f18", "lubrifont" ->
            DownloadedFontStore.pathFor(fontChoice)?.let { loadCustomFontFamily(it) } ?: FontFamily.Default
        "custom" -> loadCustomFontFamily(customPath) ?: FontFamily.Default
        else -> {
            if (!customPath.isNullOrBlank()) {
                loadCustomFontFamily(customPath) ?: FontFamily.Default
            } else {
                FontFamily.Default
            }
        }
    }
}

fun parseNativeTypeface(context: Context, fontChoice: String, customPath: String?): Typeface {
    return when (fontChoice) {
        "receipt", "freelicense", "montserratbi", "f56", "f18", "lubrifont" -> {
            val name = FontDownloadSpec.fileNameFor(fontChoice)
            val f = if (name != null) File(context.filesDir, "downloaded_fonts/$name") else null
            if (f != null && f.exists()) {
                try {
                    Typeface.createFromFile(f)
                } catch (_: Exception) {
                    Typeface.DEFAULT
                }
            } else Typeface.DEFAULT
        }
        "denkichip" -> {
            try {
                ResourcesCompat.getFont(context, R.font.denkichip_font) ?: Typeface.DEFAULT
            } catch (_: Exception) {
                Typeface.DEFAULT
            }
        }
        "tsukuhou" -> {
            try {
                ResourcesCompat.getFont(context, R.font.tsukuhou_font) ?: Typeface.DEFAULT
            } catch (_: Exception) {
                Typeface.DEFAULT
            }
        }
        "custom" -> {
            if (!customPath.isNullOrBlank()) {
                try {
                    val file = File(customPath)
                    if (file.exists()) Typeface.createFromFile(file) else Typeface.DEFAULT
                } catch (_: Exception) {
                    Typeface.DEFAULT
                }
            } else Typeface.DEFAULT
        }
        else -> {
            if (!customPath.isNullOrBlank()) {
                try {
                    val file = File(customPath)
                    if (file.exists()) Typeface.createFromFile(file) else Typeface.DEFAULT
                } catch (_: Exception) {
                    Typeface.DEFAULT
                }
            } else Typeface.DEFAULT
        }
    }
}

fun parseFontWeight(index: Int): FontWeight {
    return when (index) {
        0 -> FontWeight.Light
        1 -> FontWeight.Normal
        2 -> FontWeight.Medium
        3 -> FontWeight.Bold
        else -> FontWeight.Light
    }
}

/** フォント選択肢を Compose の Font エントリにする（システムフォント等、ファイル実体が無いものは null） */
fun fontFileEntry(choice: String, customPath: String?): Font? {
    return when (choice) {
        "denkichip" -> Font(R.font.denkichip_font)
        "tsukuhou" -> Font(R.font.tsukuhou_font)
        "receipt", "freelicense", "montserratbi", "f56", "f18", "lubrifont" ->
            DownloadedFontStore.pathFor(choice)?.let { Font(File(it)) }
        "custom" -> customPath?.takeIf { File(it).exists() }?.let { Font(File(it)) }
        else -> null
    }
}

/**
 * UI用の合成フォント（M259）: 英語・数字用フォントを先、日本語用フォントを後に並べた FontFamily。
 * 文字ごとにカバー範囲で自動選択されるため、英数字は英語用、日本語は日本語用で描かれる。
 * 英語用が「日本語と同じ」または実体が無い場合は日本語用だけを返す
 */
fun combinedFontFamily(
    jpChoice: String,
    jpCustomPath: String?,
    enChoice: String,
    enCustomPath: String?,
    jpFallback: FontFamily
): FontFamily {
    if (enChoice == "same") return jpFallback
    val enFont = fontFileEntry(enChoice, enCustomPath) ?: return jpFallback
    val jpFont = fontFileEntry(jpChoice, jpCustomPath)
    return if (jpFont != null) FontFamily(listOf(enFont, jpFont)) else FontFamily(listOf(enFont))
}
