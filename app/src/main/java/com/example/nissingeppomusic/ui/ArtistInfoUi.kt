package com.example.nissingeppomusic.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.ArtistInfoManager
import com.example.nissingeppomusic.ui.components.BlurDialog
import com.example.nissingeppomusic.ui.components.LucideIcon
import com.example.nissingeppomusic.ui.components.LucideX
import com.example.nissingeppomusic.ui.components.pressScale

/**
 * アーティスト画像の先行取得（M289）: ライブラリ読み込み後に一度だけ、
 * 全アーティスト分の画像を裏で取得してディスクキャッシュへ貯める。
 */
@Composable
fun ArtistInfoPrefetchEffect(allApps: List<AppInfo>, context: Context, onPrefetchDone: () -> Unit = {}) {
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(allApps) {
        if (allApps.isEmpty() || done) return@LaunchedEffect
        done = true
        // M333: 分割後のアーティスト名で先行取得する（Feat. の相手側の画像も貯まる）
        ArtistInfoManager.prefetchArtistImages(
            context,
            allApps.flatMap { splitArtists(it.artist) },
            onBatchDone = onPrefetchDone
        )
    }
}

/**
 * アーティスト／アルバム情報のポップアップ（M289）:
 * 画像・名前・説明全文（スクロール可）をぼかしダイアログで出す。
 */
@Composable
fun ArtistInfoPopup(
    image: Bitmap?,
    title: String,
    subtitle: String,
    description: String?,
    onDismiss: () -> Unit
) {
    BlurDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            LucideIcon(
                icon = LucideX,
                size = 20.dp,
                color = Color.White,
                modifier = Modifier
                    .pressScale()
                    .clickable { onDismiss() }
            )
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp
            )
        }
        if (image != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        val scrollState = rememberScrollState()
        Text(
            text = if (description.isNullOrBlank()) "情報を取得できませんでした" else description,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            lineHeight = 22.sp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(scrollState)
        )
    }
}
