package com.vsoft.app.sms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.vsoft.app.MainActivity
import com.vsoft.app.R
import com.vsoft.app.data.model.SmsInboxEntity
import com.vsoft.app.notify.NotificationHelper
import com.vsoft.app.ui.navigation.Routes
import com.vsoft.app.util.toMoney
import com.vsoft.app.util.toPersianDigits

object SmsNotifier {
    const val CHANNEL_ID = "sms_transactions"
    const val EXTRA_OPEN_ROUTE = "vsoft_open_route"
    private const val NOTIFICATION_ID = 3001
    private const val REQUEST_CODE = 3002

    private fun ensureChannel(context: Context) {
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(CHANNEL_ID, "تراکنش‌های پیامکی", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "اطلاع از تراکنش‌های بانکی که از پیامک تشخیص داده می‌شن"
            }
            manager.createNotificationChannel(channel)
        } catch (_: Exception) {
            // best effort
        }
    }

    /** One rolling notification; the amount is hidden on the lock screen. */
    fun notifyPending(context: Context, pendingCount: Int, latest: SmsInboxEntity) {
        if (pendingCount <= 0 || !NotificationHelper.canPost(context)) return
        try {
            ensureChannel(context)
            val launch = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_ROUTE, Routes.SMS_INBOX)
            }
            val contentIntent = PendingIntent.getActivity(
                context, REQUEST_CODE, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val kind = if (latest.isIncome) "درآمد" else "هزینه"
            val text = if (pendingCount == 1) {
                "$kind ${latest.amount.toMoney()} تومان — برای مشخص‌کردن لمس کن"
            } else {
                "${pendingCount.toString().toPersianDigits()} تراکنش پیامکی منتظر بررسی توئه"
            }
            val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_vesta)
                .setContentTitle("تراکنش جدید از پیامک")
                .setContentText("برای مشاهده برنامه را باز کن")
                .build()
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_vesta)
                .setContentTitle("تراکنش جدید از پیامک")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // permission revoked between check and notify
        } catch (_: Exception) {
            // best effort
        }
    }
}
