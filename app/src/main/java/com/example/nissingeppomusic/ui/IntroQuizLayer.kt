package com.example.nissingeppomusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nissingeppomusic.data.AppInfo
import kotlinx.coroutines.delay

/**
 * イントロクイズ（M606）: ランダムな曲の頭8秒だけ流して、4択で当てる。
 */
@Composable
fun IntroQuizLayer(
    tracks: List<AppInfo>,
    onPlaySong: (String, List<AppInfo>) -> Unit,
    onPause: () -> Unit
) {
    var round by remember { mutableStateOf(0) }
    var answer by remember { mutableStateOf<AppInfo?>(null) }
    var choices by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var picked by remember { mutableStateOf<String?>(null) }
    var score by remember { mutableStateOf(0) }
    var played by remember { mutableStateOf(0) }

    fun nextRound() {
        val pool = tracks.filter { !it.packageName.startsWith("ext|") }
        if (pool.size < 4) return
        val a = pool.random()
        answer = a
        choices = (listOf(a) + pool.filter { it.packageName != a.packageName }.shuffled().take(3)).shuffled()
        picked = null
        round++
        onPlaySong(a.packageName, listOf(a))
    }

    // M623: 閉じたら再生も止める
    DisposableEffect(Unit) { onDispose { onPause() } }

    LaunchedEffect(round) {
        if (round > 0 && picked == null) {
            delay(8000)
            if (picked == null) onPause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)) // M645: ぼかしポップアップ風に画面いっぱい
            .padding(start = 16.dp, end = 16.dp, top = 80.dp, bottom = 40.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("イントロクイズ", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (played > 0) {
                Text("スコア $score / $played", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            }
            if (answer == null) {
                QuizButton("スタート（頭8秒だけ流れるよ）") { nextRound() }
            } else {
                Text(
                    if (picked == null) "この曲はどれ？" else if (picked == answer?.packageName) "正解！ ${answer?.label} / ${answer?.artist}" else "ざんねん… ${answer?.label} / ${answer?.artist}",
                    color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
                for (choice in choices) {
                    val isAnswer = choice.packageName == answer?.packageName
                    val bg = when {
                        picked == null -> Color.White.copy(alpha = 0.08f)
                        isAnswer -> Color(0xFF51CF66).copy(alpha = 0.35f)
                        choice.packageName == picked -> Color(0xFFFF6B6B).copy(alpha = 0.35f)
                        else -> Color.White.copy(alpha = 0.05f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg, RoundedCornerShape(12.dp))
                            .clickable {
                                if (picked == null) {
                                    picked = choice.packageName
                                    played++
                                    if (isAnswer) score++
                                    onPause()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Text(choice.label, color = Color.White, fontSize = 15.sp)
                            Text(choice.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        }
                    }
                }
                if (picked != null) {
                    QuizButton("次の曲") { nextRound() }
                } else {
                    QuizButton("もう一度聴く") {
                        answer?.let { onPlaySong(it.packageName, listOf(it)); round++ }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
