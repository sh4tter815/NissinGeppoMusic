package com.example.nissingeppomusic

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import com.example.nissingeppomusic.ui.MainLauncherScreen
import com.example.nissingeppomusic.ui.components.DownloadedFontStore
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    companion object {
        /** エクスプローラー等から「このアプリで開く」された音声ファイルの受け渡し */
        val externalOpenUri = MutableStateFlow<Uri?>(null)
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
            MainLauncherScreen()
        }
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
    }
}
