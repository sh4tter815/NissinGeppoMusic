package com.example.nissingeppomusic.ui

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.MusicPlayerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 背景まわり（M386: MergeScreen から切り出し）。
 * アートワーク／壁紙からのパレット抽出と、ランチャーへの色・画像の共有を担当する。
 * MergeScreen 側は PaletteState の保持と PaletteEffects の呼び出しだけ。
 */
class PaletteState {
    var artworkAccent by mutableStateOf<Color?>(null)
    var artworkSub by mutableStateOf<Color?>(null)
    var artworkThird by mutableStateOf<Color?>(null)
    var artworkBackground by mutableStateOf<Color?>(null)
    var wallpaperAccent by mutableStateOf<Color?>(null)
    var wallpaperSub by mutableStateOf<Color?>(null)
    var wallpaperThird by mutableStateOf<Color?>(null)
    var wallpaperBackground by mutableStateOf<Color?>(null)
}

@Composable
fun PaletteEffects(
    state: PaletteState,
    context: Context,
    prefManager: AppPreferenceManager,
    currentPage: Int,
    backgroundUpdateKey: Long,
    matchArtwork: Boolean,
    matchWallpaper: Boolean,
    localInCharge: Boolean,
    music: MusicController,
    musicPlayerManager: MusicPlayerManager
) {
    LaunchedEffect(musicPlayerManager.currentAlbumArt, music.art, matchArtwork) {
        // 抽出対象は「いま再生している側」のアートワーク（ローカル再生中はローカル、それ以外は外部セッション）
        val art = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
        if (art != null) {
            val palette = withContext(Dispatchers.Default) { extractArtworkColors(art) }
            state.artworkAccent = palette.primary
            state.artworkSub = palette.secondary
            state.artworkThird = palette.third
            state.artworkBackground = palette.background
        } else {
            state.artworkAccent = null
            state.artworkSub = null
            state.artworkThird = null
            state.artworkBackground = null
        }
    }
    // 壁紙からのパレット抽出（配色を壁紙に合わせるONのとき）
    LaunchedEffect(matchWallpaper, currentPage, backgroundUpdateKey) {
        if (matchWallpaper) {
            val path = prefManager.getPageWallpaperPath(currentPage) ?: prefManager.getCustomBackgroundPath()
            val palette = withContext(Dispatchers.Default) {
                try {
                    val bmp = android.graphics.BitmapFactory.decodeFile(path)
                    if (bmp != null) {
                        val small = android.graphics.Bitmap.createScaledBitmap(bmp, 48, 48, true)
                        extractArtworkColors(small)
                    } else null
                } catch (e: Exception) {
                    null
                }
            }
            state.wallpaperAccent = palette?.primary
            state.wallpaperSub = palette?.secondary
            state.wallpaperThird = palette?.third
            state.wallpaperBackground = palette?.background
        } else {
            state.wallpaperAccent = null
            state.wallpaperSub = null
            state.wallpaperThird = null
            state.wallpaperBackground = null
        }
    }
    // 抽出したパレットをランチャーへ共有する（段階①: 色の共有）
    // 自分の「アートワークに合わせる」がOFFで accent が無くても、ランチャーの背景（単色など）が
    // 色を使うので、アートワークがあれば色を抽出して送る。accent が無いときに送ると
    // cleared 扱いでランチャー側のパレットが消えてしまうため、アートが無いときは何も送らない
    LaunchedEffect(state.artworkAccent, state.artworkSub, state.artworkThird, state.artworkBackground, localInCharge, music.trackTitle, music.trackArtist, musicPlayerManager.currentAlbumArt, music.art) {
        val trackKey = if (localInCharge) {
            musicPlayerManager.currentTitle + "|" + musicPlayerManager.currentArtist
        } else {
            music.trackTitle + "|" + music.trackArtist
        }
        if (state.artworkAccent != null) {
            sendPaletteToLauncher(context, state.artworkAccent, state.artworkSub, state.artworkThird, state.artworkBackground, trackKey)
        } else {
            val art = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
            if (art != null && trackKey.isNotBlank() && trackKey != "|") {
                val palette = withContext(Dispatchers.Default) { extractArtworkColors(art) }
                sendPaletteToLauncher(context, palette.primary, palette.secondary, palette.third, palette.background, trackKey)
            }
        }
    }
    // ランチャーへ渡すアートワーク（段階②: 画像の共有）。受け口を最新に保ち、読み取り許可も付ける
    LaunchedEffect(musicPlayerManager.currentAlbumArt, music.art, localInCharge) {
        val art = if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
        CurrentArtworkHolder.bitmap = art
        if (art != null) {
            try {
                context.grantUriPermission(
                    "com.example.nissingeppolauncher",
                    android.net.Uri.parse("content://com.example.nissingeppomusic.artwork/current"),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // ランチャーが入っていない環境では何もしない
            }
        }
    }
}
