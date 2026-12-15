package com.example.nissingeppomusic

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.nissingeppomusic.data.CacheWarmupManager
import com.example.nissingeppomusic.ui.MergeScreen
import com.example.nissingeppomusic.ui.NetworkConfirmHost
import com.example.nissingeppomusic.ui.components.NetworkSwitchOverlay
import com.example.nissingeppomusic.ui.components.WarmupIndicator
import com.example.nissingeppomusic.ui.components.BlackNavigationBarScrim
import com.example.nissingeppomusic.ui.components.DownloadedFontStore
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    companion object {
        /** エクスプローラー等から「このアプリで開く」された音声ファイルの受け渡し */
        val externalOpenUri = MutableStateFlow<Uri?>(null)

        /** 「再生中画面で開く」要求を運ぶインテントextraのキー（ランチャー側から渡される） */
        const val EXTRA_OPEN_NOW_PLAYING = "com.example.nissingeppomusic.OPEN_NOW_PLAYING"

        /** 「再生中画面で開く」要求の受け渡し（繰り返し開いても再発火させるためカウンタ） */
        val openNowPlayingRequests = MutableStateFlow(0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ダウンロード式フォントの置き場を初期化する（M178）
        DownloadedFontStore.init(this)

        // ステータスバー・ナビゲーションバーを透過させて全画面表示にする（ナビゲーションバー等もダーク表示に設定）
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).let { controller ->
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }

        handleViewIntent(intent)

        setContent {
            Box(Modifier.fillMaxSize()) {
                MergeScreen()
                // モバイルデータ取得の確認ポップアップ（M348）
                NetworkConfirmHost()
                // 起動時・復帰時の差分更新の進行表示（M369）
                WarmupIndicator()
                // 回線切り替わり（Wi-Fi⇔モバイル）の中央通知（M390）
                NetworkSwitchOverlay()
                // ナビゲーションバーの下地を黒に固定する（M542。明るいアートワークでも白くならないように）
                BlackNavigationBarScrim()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Wi-Fi 先行キャッシュ（M349）: 起動・復帰のたびに裏で差分取得する
        CacheWarmupManager.onAppForeground(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { externalOpenUri.value = it }
        }
        // ランチャーのアートワークタップ等から開かれたら、再生中画面に戻す（M298）
        if (intent?.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) == true) {
            openNowPlayingRequests.value++
        }
    }
}
