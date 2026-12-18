package io.github.jahau.pocketrenewals.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.jahau.pocketrenewals.PocketRenewalsApp

/**
 * Reminders fire at a local time of day. When the time zone or the clock changes, the instant of
 * the next reminder changes too, so it is planned again. Both broadcasts are exempt from the
 * Android 8 implicit-broadcast restrictions and need no permission.
 */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED ->
                (context.applicationContext as PocketRenewalsApp).container.reminderScheduler.reschedule()
        }
    }
}
