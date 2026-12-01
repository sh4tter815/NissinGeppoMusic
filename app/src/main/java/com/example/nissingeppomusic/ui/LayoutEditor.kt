package com.example.nissingeppomusic.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.nissingeppomusic.data.AppInfo
import com.example.nissingeppomusic.data.AppRepository
import com.example.nissingeppomusic.data.CurrentArtworkHolder
import com.example.nissingeppomusic.data.LyricLine
import com.example.nissingeppomusic.MainActivity
import com.example.nissingeppomusic.data.LyricsManager
import com.example.nissingeppomusic.data.MusicPlayerManager
import com.example.nissingeppomusic.data.UpdateChecker
import com.example.nissingeppomusic.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

// レイアウト編集モードのUI（PV位置・円盤オフセットのドラッグ調整）。
// MainLauncherScreen から切り出し（Method too large 対策）。
@androidx.compose.runtime.Composable
fun BoxScope.LayoutEditOverlay(
    currentLauncherPage: Int,
    accentColor: androidx.compose.ui.graphics.Color,
    animatedDisc1CenterX: Float,
    animatedDisc2CenterX: Float,
    disc1CenterY: Float,
    disc1RadiusDp: Float,
    disc2CenterY: Float,
    disc2RadiusDp: Float,
    repo: com.example.nissingeppomusic.data.AppRepository,
    layoutEditModeState: androidx.compose.runtime.MutableState<Boolean>,
    pvTopOffsetState: androidx.compose.runtime.MutableFloatState,
    pvOffsetXState: androidx.compose.runtime.MutableFloatState,
    discOffsetYState: androidx.compose.runtime.MutableFloatState
) {
    var layoutEditMode by layoutEditModeState
    var pvTopOffset by pvTopOffsetState
    var pvOffsetX by pvOffsetXState
    var discOffsetY by discOffsetYState
    // --- レイアウト編集モードのUI ---
    if (layoutEditMode && currentLauncherPage == 1) {
        BackHandler(enabled = true) { layoutEditMode = false }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = (195f + pvTopOffset).dp)
                .offset(x = pvOffsetX.dp)
                .zIndex(95f)
                .size(width = 104.dp, height = 44.dp)
                .background(accentColor.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            repo.prefManager.setPvOffsetX(pvOffsetX)
                            repo.prefManager.setPvTopOffsetDp(pvTopOffset)
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        pvOffsetX += dragAmount.x / density
                        pvTopOffset = (pvTopOffset + dragAmount.y / density).coerceIn(-120f, 300f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text("PV", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        // 円盤の位置ハンドル（左右どちらの円盤を掴んでも、上下にだけ一緒に動く）
        for ((discCx, discCy, discR) in listOf(
            Triple(animatedDisc1CenterX, disc1CenterY, disc1RadiusDp),
            Triple(animatedDisc2CenterX, disc2CenterY, disc2RadiusDp)
        )) {
            Box(
                modifier = Modifier
                    .offset(x = (discCx - discR).dp, y = (discCy - discR).dp)
                    .size((discR * 2).dp)
                    .zIndex(93f)
                    .border(2.dp, accentColor.copy(alpha = 0.9f), CircleShape)
                    .background(Color.Black.copy(alpha = 0.15f), CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { repo.prefManager.setDiscOffset(0f, discOffsetY) }
                        ) { change, dragAmount ->
                            change.consume()
                            discOffsetY = (discOffsetY + dragAmount.y / density).coerceIn(-250f, 250f)
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .offset(x = (animatedDisc1CenterX - 30f).dp, y = (disc1CenterY - disc1RadiusDp - 20f).dp)
                .zIndex(94f)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(text = "円盤", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 40.dp)
                .zIndex(96f)
                .background(accentColor, RoundedCornerShape(999.dp))
                .clickable { layoutEditMode = false }
                .padding(horizontal = 22.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("完了", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            text = "PVと円盤をドラッグで移動できます",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 110.dp)
                .zIndex(96f)
        )
    }
}
