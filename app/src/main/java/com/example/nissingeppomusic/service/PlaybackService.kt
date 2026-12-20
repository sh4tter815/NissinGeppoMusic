package com.example.nissingeppomusic.service

import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.nissingeppomusic.data.PlaybackCore

/**
 * 再生をフォアグラウンドサービスとして維持し、メディア通知を出すためのサービス。
 * プレイヤー本体は PlaybackCore が所有し、画面側と共有する。
 */
class PlaybackService : MediaSessionService() {

    override fun onCreate() {
        super.onCreate()
        // コントローラ接続を待たずにセッションをサービスへ登録する。
        // これをしないと通知（フォアグラウンド化）が始まらず、
        // startForegroundService の制限時間切れでアプリごと落とされてしまう。
        addSession(PlaybackCore.session(this))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession =
        PlaybackCore.session(this)

    override fun onTaskRemoved(rootIntent: Intent?) {
        // M620: タスクキルしたら再生も止める（残ると再生/停止を繰り返すことがある）
        PlaybackCore.sessionOrNull()?.player?.pause()
        stopSelf()
    }
}
