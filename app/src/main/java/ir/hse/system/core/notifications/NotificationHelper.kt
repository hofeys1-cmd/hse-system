package ir.hse.system.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ir.hse.system.MainActivity
import ir.hse.system.R

/** اعلان‌های محلی سامانه */
object NotificationHelper {
    const val CHANNEL_GENERAL = "hse_general"
    const val CHANNEL_ALERTS = "hse_alerts"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val general = NotificationChannel(
            CHANNEL_GENERAL, "اطلاع‌رسانی‌های سامانه", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "اعلان انتشار دستورالعمل، گزارش جدید و تکمیل چک‌لیست" }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS, "هشدارهای مهم", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "هشدار موعد تجهیزات، اقدامات اصلاحی و حوادث" }
        manager.createNotificationChannel(general)
        manager.createNotificationChannel(alerts)
    }

    fun show(context: Context, title: String, body: String, alertsChannel: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, if (alertsChannel) CHANNEL_ALERTS else CHANNEL_GENERAL)
            .setSmallIcon(R.drawable.ic_hse_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(body.hashCode(), notification)
        } catch (e: SecurityException) { }
    }
}

/** سرویس دریافت اعلان‌های ابری Firebase Cloud Messaging */
class HseFcmService : com.google.firebase.messaging.FirebaseMessagingService() {

    override fun onMessageReceived(message: com.google.firebase.messaging.RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "سامانه HSE"
        val body = message.notification?.body ?: message.data["body"] ?: ""
        NotificationHelper.show(this, title, body, alertsChannel = true)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // ذخیره توکن در پروفایل کاربر برای ارسال اعلان هدفمند
        ir.hse.system.di.AppContainer.get(applicationContext).onFcmToken(token)
    }
}
