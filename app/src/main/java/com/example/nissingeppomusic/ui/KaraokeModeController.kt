package com.example.nissingeppomusic.ui

import androidx.compose.runtime.MutableState
import com.example.nissingeppomusic.data.AppPreferenceManager

/**
 * カラオケモードの出入り（M386: MergeScreen から切り出し）。
 * モードの出入りではボーカルキャンセルのオンオフを自動で切り替えない（M332）。
 * 入る時は、カラオケ系の値を設定から読み直して状態へ反映する。
 */
fun exitKaraokeModeState(karaokeMode: MutableState<Boolean>) {
    if (karaokeMode.value) karaokeMode.value = false
}

fun enterKaraokeModeStates(
    prefManager: AppPreferenceManager,
    karaokeMode: MutableState<Boolean>,
    browsePvMode: MutableState<Boolean>,
    vcEnabled: MutableState<Boolean>,
    guideMelody: MutableState<Boolean>,
    vcLevel: MutableState<Float>,
    key: MutableState<Int>,
    speed: MutableState<Float>
) {
    vcEnabled.value = prefManager.isVocalCancelEnabled()
    guideMelody.value = prefManager.isGuideMelodyEnabled()
    vcLevel.value = prefManager.getVocalCancelLevel()
    key.value = prefManager.getKeySemitones()
    speed.value = prefManager.getPlaybackSpeed()
    // 外部アプリ再生中はトーストを出さない（テロップ側のグレーアウト＋注意書きで伝える）
    browsePvMode.value = false
    karaokeMode.value = true
}
