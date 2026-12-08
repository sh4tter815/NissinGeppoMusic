package com.example.nissingeppomusic.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * モバイルデータでの取得制限（M348）。
 *
 * 設定「モバイルデータでの取得を制限」がオンで、現在の回線が従量制（モバイル回線など）のとき:
 * - 自動取得（歌詞・アーティスト情報・翻訳）は [allowAuto] が false を返し、呼び出し側は
 *   ネットワークへ出ずにキャッシュだけで返す。
 * - 手動操作（歌詞の再検索、アーティスト画像の候補取得、フォントのダウンロード等）は
 *   [confirmIfNeeded] で確認ポップアップ（ui/NetworkConfirmHost）の承認を待ってから実行する。
 *   承認は60秒間だけ効き、連続した一連の操作（検索→候補の適用など）で何度も聞かない。
 */
object NetworkGate {

    /** 確認ポップアップを表示すべきか（UI 側のホストが観測する） */
    var pendingVisible by mutableStateOf(false)
        private set

    private var pendingDeferred: CompletableDeferred<Boolean>? = null
    private var lastApprovedAtMs = 0L

    /** 現在の回線が従量制かどうか（Wi-Fi 等の非従量回線なら false） */
    fun isMetered(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /** 制限が効いている状態（設定オン＋従量制回線）かどうか */
    fun isRestrictedNow(context: Context): Boolean =
        AppPreferenceManager(context).isMobileDataRestricted() && isMetered(context)

    /** 自動取得を進めてよいか */
    fun allowAuto(context: Context): Boolean = !isRestrictedNow(context)

    /**
     * 手動操作の直前に呼ぶ。制限が効いていなければ即 true。
     * 効いていれば確認ポップアップを出し、ユーザーの判断を待つ。
     */
    suspend fun confirmIfNeeded(context: Context): Boolean {
        if (!isRestrictedNow(context)) return true
        if (System.currentTimeMillis() - lastApprovedAtMs < 60_000L) return true
        val existing = pendingDeferred
        if (existing != null) {
            // 既に表示中の確認に相乗りする。待ち続けで固まらないよう60秒で諦める（M432）
            return withTimeoutOrNull(60_000L) { existing.await() } ?: false
        }
        val deferred = CompletableDeferred<Boolean>()
        pendingDeferred = deferred
        pendingVisible = true
        // 確認ポップアップに届かない状況でも永久に待たない（M432）
        val result = withTimeoutOrNull(60_000L) { deferred.await() }
        if (result == null) {
            if (pendingDeferred === deferred) {
                pendingDeferred = null
                pendingVisible = false
            }
            return false
        }
        return result
    }

    /** 確認ポップアップのボタン・閉じる操作から呼ばれる */
    fun resolve(approved: Boolean) {
        if (approved) lastApprovedAtMs = System.currentTimeMillis()
        pendingVisible = false
        pendingDeferred?.complete(approved)
        pendingDeferred = null
    }
}
