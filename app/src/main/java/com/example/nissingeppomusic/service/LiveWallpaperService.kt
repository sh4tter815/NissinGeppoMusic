package com.example.nissingeppomusic.service

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.wallpaper.WallpaperService
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.nissingeppomusic.data.AppPreferenceManager
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.ui.ArtworkPalette
import com.example.nissingeppomusic.ui.components.WallpaperBackground
import com.example.nissingeppomusic.ui.extractArtworkColors

/**
 * ライブ壁紙（W0: 検証版）。
 * 今の背景コンポーザブル（WallpaperBackground）をそのまま壁紙として出せるかを確かめるための最小実装。
 * ComposeView を画面外の見えないオーバーレイ窓に載せて合成し、その描画を壁紙の Surface へ写す。
 * 液体は staticMode で止め、描画は「見えている間だけ2秒ごと＋状態が変わったとき」だけ行う。
 */
class LiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = LiveEngine()

    inner class LiveEngine : Engine() {
        private var windowManager: WindowManager? = null
        private var hostOwner: WallpaperLifecycleOwner? = null
        private var composeView: ComposeView? = null
        private var hostParams: WindowManager.LayoutParams? = null
        private var surfaceW = 0
        private var surfaceH = 0
        private var engineVisible = false
        private var lastTrackKey = ""
        private val handler = Handler(Looper.getMainLooper())

        private val artState = mutableStateOf<Bitmap?>(null)
        private val paletteState = mutableStateOf<ArtworkPalette?>(null)
        private val settingsVersionState = mutableStateOf(0)

        private val ticker = object : Runnable {
            override fun run() {
                refreshState()
                drawFrame()
                if (engineVisible) handler.postDelayed(this, 2000L)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceW = width
            surfaceH = height
            ensureHostView()
            refreshState()
            drawFrame()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            engineVisible = visible
            handler.removeCallbacks(ticker)
            if (visible) {
                ensureHostView()
                handler.post(ticker)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            handler.removeCallbacks(ticker)
            removeHostView()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            handler.removeCallbacks(ticker)
            removeHostView()
            super.onDestroy()
        }

        private fun activeController(): MediaController? {
            return try {
                val msm = getSystemService(MediaSessionManager::class.java) ?: return null
                val comp = ComponentName(this@LiveWallpaperService, LauncherMediaListenerService::class.java)
                val controllers = msm.getActiveSessions(comp)
                controllers.firstOrNull {
                    it.playbackState?.state == PlaybackState.STATE_PLAYING
                } ?: controllers.firstOrNull()
            } catch (e: Exception) {
                null
            }
        }

        private fun refreshState() {
            val controller = activeController()
            val md = controller?.metadata
            val key = if (md != null) {
                (md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "") + "|" +
                    (md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "")
            } else {
                ""
            }
            if (key != lastTrackKey) {
                lastTrackKey = key
                val newArt = md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                    ?: CurrentArtworkHolder.bitmap
                artState.value = newArt
                paletteState.value = null
                if (newArt != null) {
                    Thread {
                        val palette = try { extractArtworkColors(newArt) } catch (e: Exception) { null }
                        if (lastTrackKey == key) paletteState.value = palette
                    }.start()
                }
            }
            settingsVersionState.value += 1
        }

        private fun ensureHostView() {
            if (surfaceW <= 0 || surfaceH <= 0) return
            val existing = composeView
            if (existing != null) {
                val params = hostParams
                if (params != null && (params.width != surfaceW || params.height != surfaceH)) {
                    params.width = surfaceW
                    params.height = surfaceH
                    params.x = -surfaceW - 100
                    try { windowManager?.updateViewLayout(existing, params) } catch (e: Exception) { }
                }
                return
            }
            if (!Settings.canDrawOverlays(this@LiveWallpaperService)) return
            val wm = getSystemService(WindowManager::class.java) ?: return
            try {
                val owner = WallpaperLifecycleOwner()
                owner.performCreate()
                hostOwner = owner
                val apm = AppPreferenceManager(this@LiveWallpaperService)
                val view = ComposeView(this@LiveWallpaperService).apply {
                    setViewTreeLifecycleOwner(owner)
                    setViewTreeViewModelStoreOwner(owner)
                    setViewTreeSavedStateRegistryOwner(owner)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setContent {
                        val version = settingsVersionState.value
                        val art = artState.value
                        val palette = paletteState.value
                        val bgMode = apm.getBackgroundMode()
                        val bgOverlay = apm.getBackgroundOverlay()
                        val useArt = bgMode != "wallpaper" || bgOverlay == "artwork" || bgOverlay == "blur"
                        val accentHex = apm.getAccentColorHex()
                        val fixedAccent = accentHex.takeIf { it.isNotEmpty() }?.let { hex ->
                            try { Color(android.graphics.Color.parseColor(hex)) } catch (e: Exception) { null }
                        }
                        val effectiveAccent = palette?.primary ?: fixedAccent
                        WallpaperBackground(
                            customPath = apm.getCustomBackgroundPath(),
                            updateKey = version.toLong(),
                            isHome = true,
                            currentAlbumArt = if (useArt) art else null,
                            dynamicBackground = palette?.background,
                            artworkBackgroundStyle = when (bgMode) {
                                "artwork_blur" -> "blur"
                                "artwork" -> "raw"
                                else -> "solid"
                            },
                            overlayMode = bgOverlay,
                            liquidEnabled = apm.isLiquidBackgroundEnabled(),
                            liquidAccent = effectiveAccent,
                            liquidSub = palette?.secondary ?: effectiveAccent,
                            liquidThird = palette?.third ?: effectiveAccent,
                            liquidSpeed = apm.getLiquidSpeed(),
                            liquidAlphaMul = apm.getLiquidAlpha(),
                            wallpaperBlurDp = apm.getWallpaperBlurDp(),
                            staticMode = true
                        )
                    }
                }
                val params = WindowManager.LayoutParams(
                    surfaceW,
                    surfaceH,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = -surfaceW - 100
                    y = 0
                    alpha = 0f
                }
                wm.addView(view, params)
                windowManager = wm
                composeView = view
                hostParams = params
                owner.performResume()
            } catch (e: Exception) {
                composeView = null
            }
        }

        private fun removeHostView() {
            val view = composeView
            if (view != null) {
                try { windowManager?.removeView(view) } catch (e: Exception) { }
            }
            composeView = null
            hostParams = null
            hostOwner?.performDestroy()
            hostOwner = null
        }

        private fun drawFrame() {
            val view = composeView ?: return
            if (surfaceW <= 0 || surfaceH <= 0) return
            val holder = surfaceHolder ?: return
            val canvas = try { holder.lockCanvas() } catch (e: Exception) { null } ?: return
            try {
                view.draw(canvas)
            } catch (e: Exception) {
                // 描画に失敗しても壁紙サービスは落とさない
            } finally {
                try { holder.unlockCanvasAndPost(canvas) } catch (e: Exception) { }
            }
        }
    }
}

private class WallpaperLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    fun performCreate() {
        controller.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }
    fun performResume() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }
    fun performDestroy() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}
