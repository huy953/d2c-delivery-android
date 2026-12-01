package com.example.drinkapp.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.drinkapp.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hiển thị Local Notification kèm rung mức HIGH khi trạng thái đơn hàng thay đổi.
 */
object OrderNotificationHelper {

    private const val CHANNEL_ID = "d2c_order_updates"
    private const val CHANNEL_NAME = "Cập nhật đơn hàng"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Thông báo trạng thái pha chế và giao hàng"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 150, 250)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun notifyOrderUpdate(context: Context, orderId: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.logo_coffee)
            .setContentTitle("Cập nhật đơn #$orderId")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 250, 150, 250))
            .setAutoCancel(true)
            .build()

        manager.notify(orderId.hashCode(), notification)
    }

    /**
     * Phát âm báo (RingtoneManager) + rung + notification cho Barista khi có đơn NEW mới.
     */
    fun notifyNewOrderForBarista(context: Context, orderId: String, customerName: String) {
        try {
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, ringtoneUri)?.play()
        } catch (_: Exception) {}

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(longArrayOf(0, 300, 150, 300), -1)
                }
            }
        } catch (_: Exception) {}

        notifyOrderUpdate(context, orderId, "Có đơn mới #$orderId từ $customerName")
    }

    /**
     * Chuyển chuỗi ISO-8601 từ BE thành "x phút trước" hoặc "HH:mm dd/MM".
     */
    fun formatOrderTime(isoTime: String): String {
        val clean = isoTime.substringBefore(".").replace("T", " ").trim()
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val date: Date = parser.parse(clean) ?: return isoTime
            val diffMinutes = ((System.currentTimeMillis() - date.time) / 60_000L).coerceAtLeast(0L)
            when {
                diffMinutes < 1L -> "Vừa xong"
                diffMinutes < 60L -> "$diffMinutes phút trước"
                else -> SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(date)
            }
        } catch (_: Exception) {
            isoTime
        }
    }
}

