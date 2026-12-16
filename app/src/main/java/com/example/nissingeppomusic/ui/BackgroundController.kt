package com.example.nissingeppomusic.ui

import android.content.Context
import android.graphics.Bitmap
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
import com.example.nissingeppomusic.data.NetworkGate
import com.example.nissingeppomusic.data.ThumbnailManager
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
    // YouTube サムネ背景（M359）: 再生中の曲のサムネイル
    var currentThumbnail by mutableStateOf<Bitmap?>(null)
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
    musicPlayerManager: MusicPlayerManager,
    bgMode: String
) {
    LaunchedEffect(musicPlayerManager.currentAlbumArt, music.art, matchArtwork, bgMode, state.currentThumbnail) {
        // 抽出対象は「いま再生している側」のアートワーク（ローカル再生中はローカル、それ以外は外部セッション）
        // YouTube サムネ背景（M359）のときは、サムネがあればそちらからパレットを作る
        val art = if (bgMode == "youtube" && state.currentThumbnail != null) state.currentThumbnail else if (localInCharge) musicPlayerManager.currentAlbumArt else music.art ?: musicPlayerManager.currentAlbumArt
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
    // YouTube サムネ背景（M359）: 再生中の曲のサムネイルをキャッシュから用意する。
    // 無い場合は Wi-Fi 時（自動取得が許される回線）のときだけその場で取得する。通常は起動時の
    // 先行キャッシュ（CacheWarmupManager）が用意する
    LaunchedEffect(bgMode, localInCharge, musicPlayerManager.currentTitle, musicPlayerManager.currentArtist, music.trackTitle, music.trackArtist, ThumbnailManager.thumbRevision) {
        if (bgMode != "youtube") {
            state.currentThumbnail = null
            return@LaunchedEffect
        }
        val title = if (localInCharge) musicPlayerManager.currentTitle else music.trackTitle
        val artist = if (localInCharge) musicPlayerManager.currentArtist else music.trackArtist
        if (title.isBlank()) {
            state.currentThumbnail = null
            return@LaunchedEffect
        }
        // M550: 曲が変わったら前の曲のサムネをすぐ外す（取得が終わるまで前の背景が残らないように。
        // 見つからない曲では検索に時間がかかるため、その間はアートワーク背景に切り替わる）
        state.currentThumbnail = null
        var thumb = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(context, title, artist) }
        if (thumb == null && NetworkGate.allowAuto(context)) {
            withContext(Dispatchers.IO) { ThumbnailManager.fetchThumbnail(context, title, artist) }
            thumb = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(context, title, artist) }
        }
        if (thumb != null && thumb.width in 1..400 && NetworkGate.allowAuto(context)) {
            // 低画質キャッシュ（ニコニコ由来など）は、選曲のついでに格上げを試す（M420。セッション中1曲1回まで）
            val upgraded = withContext(Dispatchers.IO) { ThumbnailManager.upgradeThumbOnFocus(context, title, artist) }
            if (upgraded) {
                thumb = withContext(Dispatchers.IO) { ThumbnailManager.loadCached(context, title, artist) }
            }
        }
        state.currentThumbnail = thumb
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
