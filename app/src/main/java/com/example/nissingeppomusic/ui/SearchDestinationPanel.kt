package com.example.nissingeppomusic.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideListMusic
import com.example.nissingeppomusic.ui.components.LucideSettings
import com.example.nissingeppomusic.ui.components.pressScale

/** 検索の行き先1件（M304: ライブラリと設定で共通化）。kind は "local" / "library" / "settings" / 外部サービスのキー */
data class SearchDestination(val kind: String, val label: String)

/** 外部サービスの行き先一覧（表示順） */
val SEARCH_EXTERNAL_DESTINATIONS: List<SearchDestination> = listOf(
    SearchDestination("spotify", "Spotifyで検索"),
    SearchDestination("ytmusic", "YouTube Musicで検索"),
    SearchDestination("youtube", "YouTubeで検索"),
    SearchDestination("apple", "Apple Musicで検索"),
    SearchDestination("soundcloud", "SoundCloudで検索"),
    SearchDestination("niconico", "ニコニコ動画で検索"),
    SearchDestination("amazon", "Amazon Musicで検索"),
    SearchDestination("linemusic", "LINE MUSICで検索"),
    SearchDestination("awa", "AWAで検索")
)

/** 設定で選択中の外部サービスだけに絞った行き先一覧（未選択なら全部） */
fun searchExternalDestinations(sel: Set<String>): List<SearchDestination> =
    if (sel.isEmpty()) SEARCH_EXTERNAL_DESTINATIONS else SEARCH_EXTERNAL_DESTINATIONS.filter { it.kind in sel }

/**
 * 検索の行き先パネル（共通部品、M304）。
 * 配置（画面上の位置）は呼び出し側の Box が決め、ここは中身だけを描く。
 * 歯車（onOpenDestSettings）は「検索に表示するサービス」の設定への導線。
 */
@Composable
fun SearchDestinationPanel(
    accentColor: Color,
    destinations: List<SearchDestination>,
    onSelect: (String) -> Unit,
    onOpenDestSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // パネルの背景は、アクセントカラーを暗くした色にする
    val panelBg = accentColor.copy(
        red = accentColor.red * 0.22f,
        green = accentColor.green * 0.22f,
        blue = accentColor.blue * 0.22f,
        alpha = 0.92f
    )
    Column(
        modifier = modifier
            .width(320.dp)
            .background(panelBg, RoundedCornerShape(16.dp))
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "検索の行き先",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.weight(1f))
            if (onOpenDestSettings != null) {
                LucideIcon(
                    LucideSettings, 16.dp, Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.pressScale().clickable { onOpenDestSettings() }.padding(4.dp)
                )
            }
        }
        destinations.forEach { dest ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(dest.kind) }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (dest.kind) {
                    "settings" -> LucideIcon(LucideSettings, 20.dp, Color.White.copy(alpha = 0.9f))
                    "library" -> LucideIcon(LucideListMusic, 20.dp, Color.White.copy(alpha = 0.9f))
                    else -> SearchDestinationIcon(dest.kind)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = dest.label,
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }
    }
}

/** 外部サービスの検索結果をブラウザ／アプリで開く（M386: MergeScreen から切り出し） */
fun openExternalSearchForQuery(context: Context, kind: String, rawQuery: String) {
    val enc = Uri.encode(rawQuery.trim())
    if (kind == "spotify") {
        // spotify:search: スキームは現行の Spotify アプリが受け付けず無反応になるため、
        // open.spotify.com のアプリリンクを Spotify 指名で開く（指名で開けなければ通常リンクで開く）
        val url = "https://open.spotify.com/search/$enc"
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.spotify.music"))
        } catch (e: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e2: Exception) { }
        }
        return
    }
    val uri = when (kind) {
        "ytmusic" -> "https://music.youtube.com/search?q=$enc"
        "youtube" -> "https://www.youtube.com/results?search_query=$enc"
        "apple" -> "https://music.apple.com/jp/search?term=$enc"
        "soundcloud" -> "https://soundcloud.com/search?q=$enc"
        "niconico" -> "https://www.nicovideo.jp/search/$enc"
        "amazon" -> "https://music.amazon.co.jp/search/$enc"
        "linemusic" -> "https://music.line.me/webapp/search?query=$enc"
        "awa" -> "https://s.awa.fm/search?q=$enc"
        else -> null
    } ?: return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
    } catch (e: Exception) { }
}
