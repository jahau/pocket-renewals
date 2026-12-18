package io.github.jahau.pocketrenewals.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.jahau.pocketrenewals.R
import io.github.jahau.pocketrenewals.core.reminder.ReminderEvent
import io.github.jahau.pocketrenewals.ui.MainActivity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

object Notifications {
    const val CHANNEL_ID = "renewal_reminders"
    private const val TAG = "renewal"

    fun createChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(context.getString(R.string.notification_channel_name))
            .setDescription(context.getString(R.string.notification_channel_description))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /** True when the app may post notifications (runtime permission on Android 13+, not blocked). */
    fun canPost(context: Context): Boolean =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun needsRuntimePermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun hasPermission(context: Context): Boolean =
        !needsRuntimePermission() ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun showReminder(context: Context, event: ReminderEvent, today: LocalDate) {
        if (!canPost(context)) return
        val sub = event.subscription
        val locale = context.resources.configuration.locales[0]
        val days = ChronoUnit.DAYS.between(today, event.renewalDate).toInt()
        val whenText = when (days) {
            0 -> context.getString(R.string.notification_renews_today)
            1 -> context.getString(R.string.notification_renews_tomorrow)
            else -> context.resources.getQuantityString(R.plurals.notification_renews_in_days, days, days)
        }
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(event.renewalDate)
        val text = context.getString(R.string.notification_text, whenText, date, sub.price.format(locale))

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(sub.name)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED || !needsRuntimePermission()
        ) {
            NotificationManagerCompat.from(context).notify(TAG, sub.id.hashCode(), notification)
        }
    }
}
