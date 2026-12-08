package com.example.nissingeppomusic.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * ポップアップ共通部品。
 * 背景はぼかしのみ（パネルの塗りは無し）、文字は白が前提。
 * アプリ長押しポップアップと同じ見た目に全ポップアップを統一するための土台。
 */

/** ダイアログの背後をぼかす（API 31+）。Dialog の中身の先頭で1回呼ぶ。 */
@Composable
fun DialogBlurBehind() {
    val dialogView = LocalView.current
    DisposableEffect(dialogView) {
        val window = (dialogView.parent as? DialogWindowProvider)?.window
        var blurApplied = false
        if (window != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            blurApplied = runCatching {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 48 }
                true
            }.getOrDefault(false)
        }
        onDispose {
            if (blurApplied && window != null) {
                runCatching {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply { blurBehindRadius = 0 }
                }
            }
        }
    }
}

/** ぼかし背景のダイアログ。中身は縦並び（Column）で受ける。 */
@Composable
fun BlurDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DialogBlurBehind()
        Column(
            modifier = modifier
                .fillMaxWidth(0.94f)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            content = content
        )
    }
}

/** BlurDialog 用のタイトル（白・太字）。 */
@Composable
fun BlurDialogTitle(
    text: String,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    // M326: アイコン＋文字＋右上✕の見出し（タグ検索ポップアップが手本）。両方 null なら従来どおり文字だけ
    icon: LucideDraw? = null,
    onClose: (() -> Unit)? = null
) {
    if (icon == null && onClose == null) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = fontWeight ?: FontWeight.Bold,
            fontFamily = fontFamily
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                LucideIcon(icon, size = 20.dp, color = Color.White)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = fontWeight ?: FontWeight.Bold,
                fontFamily = fontFamily,
                modifier = Modifier.weight(1f)
            )
            if (onClose != null) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.size(32.dp).pressScale().clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    LucideIcon(LucideX, size = 20.dp, color = Color.White)
                }
            }
        }
    }
}

/** BlurDialog 用のボタン行（右寄せ。キャンセル→確定の順）。 */
@Composable
fun BlurDialogButtonRow(
    confirmText: String,
    onConfirm: () -> Unit,
    confirmColor: Color = Color(0xFF88C0FF),
    confirmEnabled: Boolean = true,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    dismissColor: Color = Color.White.copy(alpha = 0.65f),
    dismissEnabled: Boolean = true,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    // M326: ボタンにもアイコンを添える（文字は残す）
    confirmIcon: LucideDraw = LucideCheck,
    dismissIcon: LucideDraw = LucideX,
    // M434: 任意の中間ボタン（読み仮名の連続登録の「スキップ」など）
    middleText: String? = null,
    onMiddle: (() -> Unit)? = null,
    middleIcon: LucideDraw = LucideSkipForward
) {
    // フォント未指定なら、アプリで指定されたフォント（CompositionLocal）を使う
    val effectiveFontFamily = fontFamily ?: LocalLauncherFontFamily.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dismissText != null && onDismiss != null) {
            TextButton(onClick = onDismiss, enabled = dismissEnabled) {
                LucideIcon(dismissIcon, size = 16.dp, color = dismissColor)
                Spacer(Modifier.width(4.dp))
                Text(dismissText, color = dismissColor, fontSize = 15.sp, fontFamily = effectiveFontFamily, fontWeight = fontWeight)
            }
        }
        if (middleText != null && onMiddle != null) {
            TextButton(onClick = onMiddle) {
                LucideIcon(middleIcon, size = 16.dp, color = dismissColor)
                Spacer(Modifier.width(4.dp))
                Text(middleText, color = dismissColor, fontSize = 15.sp, fontFamily = effectiveFontFamily, fontWeight = fontWeight)
            }
        }
        TextButton(onClick = onConfirm, enabled = confirmEnabled) {
            LucideIcon(confirmIcon, size = 16.dp, color = confirmColor)
            Spacer(Modifier.width(4.dp))
            Text(confirmText, color = confirmColor, fontSize = 15.sp, fontWeight = fontWeight ?: FontWeight.Bold, fontFamily = effectiveFontFamily)
        }
    }
}
