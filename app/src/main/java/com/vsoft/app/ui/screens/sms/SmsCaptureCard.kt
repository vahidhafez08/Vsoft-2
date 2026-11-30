package com.vsoft.app.ui.screens.sms

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.vsoft.app.sms.SmsSettings
import com.vsoft.app.ui.components.SegmentedTabs
import com.vsoft.app.ui.components.VCard
import com.vsoft.app.ui.theme.BrandBlue
import com.vsoft.app.ui.theme.Vsoft
import com.vsoft.app.util.UiEvents

/**
 * Switch + permission flow + unit choice for SMS capture.
 * With [showWhenActive] = false the card disappears once capture is working (used inside the inbox screen).
 */
@Composable
fun SmsCaptureCard(showWhenActive: Boolean = true) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SmsSettings.isEnabled(context)) }
    var granted by remember { mutableStateOf(SmsSettings.hasPermission(context)) }
    var inRial by remember { mutableStateOf(SmsSettings.amountsInRial(context)) }
    var showHelp by remember { mutableStateOf(false) }
    var awaitingSettings by remember { mutableStateOf(false) }

    // Re-check when the user comes back from the system settings screen.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = SmsSettings.hasPermission(context)
                granted = nowGranted
                if (awaitingSettings && nowGranted) {
                    awaitingSettings = false
                    SmsSettings.setEnabled(context, true)
                    UiEvents.show("ثبت خودکار از پیامک فعال شد ✅")
                }
                enabled = SmsSettings.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val nowGranted = ok || SmsSettings.hasPermission(context)
        granted = nowGranted
        SmsSettings.setEnabled(context, nowGranted)
        enabled = nowGranted
        if (nowGranted) UiEvents.show("ثبت خودکار از پیامک فعال شد ✅") else showHelp = true
    }

    val active = enabled && granted
    if (active && !showWhenActive) return

    VCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(BrandBlue.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Sms, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ثبت خودکار از پیامک بانکی", color = Vsoft.colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    when {
                        active -> "فعاله؛ پیامک‌های تراکنش به صندوق پیامک‌ها می‌رن"
                        enabled && !granted -> "دسترسی پیامک داده نشده"
                        else -> "خاموشه"
                    },
                    color = Vsoft.colors.textSecondary, fontSize = 12.sp
                )
            }
            Switch(
                checked = active,
                onCheckedChange = { on ->
                    if (!on) {
                        SmsSettings.setEnabled(context, false)
                        enabled = false
                    } else if (SmsSettings.hasPermission(context)) {
                        SmsSettings.setEnabled(context, true)
                        enabled = true
                        granted = true
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                    }
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "فقط پیامک‌هایی که شبیه تراکنش بانکی‌اند نگه داشته می‌شن؛ بقیه‌ی پیامک‌ها ذخیره نمی‌شن و هیچ‌چیز از گوشی خارج نمی‌شه. هیچ تراکنشی بدون تأیید خودت ثبت نمی‌شه.",
            color = Vsoft.colors.textSecondary, fontSize = 11.sp
        )
        Spacer(Modifier.height(12.dp))
        Text("واحد مبلغ در پیامک بانک", color = Vsoft.colors.textPrimary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        SegmentedTabs(
            items = listOf("ریال (معمول)", "تومان"),
            selected = if (inRial) 0 else 1,
            onSelect = { index ->
                inRial = index == 0
                SmsSettings.setAmountsInRial(context, inRial)
            }
        )
        TextButton(onClick = { showHelp = true }) { Text("راهنمای فعال‌سازی دسترسی پیامک") }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = Vsoft.colors.surface,
            title = { Text("دسترسی پیامک", color = Vsoft.colors.textPrimary) },
            text = {
                Text(
                    "برای خواندن پیامک‌های بانکی، اجازه‌ی «پیامک» لازمه.\n\n" +
                        "اگه پنجره‌ی درخواست نیومد یا گزینه خاکستریه (معمولاً در برنامه‌هایی که از بیرون فروشگاه نصب شدن):\n" +
                        "۱) «باز کردن تنظیمات برنامه» رو بزن\n" +
                        "۲) از منوی سه‌نقطه‌ی بالا «Allow restricted settings / اجازه‌ی تنظیمات محدودشده» رو بزن\n" +
                        "۳) بخش «مجوزها» ← «پیامک» ← اجازه بده\n" +
                        "۴) برگرد؛ خودکار فعال می‌شه.",
                    color = Vsoft.colors.textPrimary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showHelp = false
                    awaitingSettings = true
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                        awaitingSettings = false
                        UiEvents.show("تنظیمات برنامه باز نشد؛ دستی از تنظیمات گوشی برو")
                    }
                }) { Text("باز کردن تنظیمات برنامه") }
            },
            dismissButton = { TextButton(onClick = { showHelp = false }) { Text("بستن") } }
        )
    }
}
