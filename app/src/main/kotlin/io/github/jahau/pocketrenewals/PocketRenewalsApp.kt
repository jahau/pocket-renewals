package io.github.jahau.pocketrenewals

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.Configuration
import io.github.jahau.pocketrenewals.backup.BackupManager
import io.github.jahau.pocketrenewals.data.AppDatabase
import io.github.jahau.pocketrenewals.data.SettingsStore
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import io.github.jahau.pocketrenewals.reminders.Notifications
import io.github.jahau.pocketrenewals.reminders.ReminderScheduler
import io.github.jahau.pocketrenewals.reminders.WorkManagerReminderScheduler
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class PocketRenewalsApp : Application(), Configuration.Provider {

    /** Replaced by tests with a container that uses a fixed clock and an in-memory database. */
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannel(this)
    }

    // WorkManager is initialised on demand with this configuration (the default initializer is
    // removed in the manifest), so nothing runs at process start.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.INFO else Log.ERROR)
            .build()
}

/** Manual dependency container; one per process. */
class AppContainer(
    private val context: Context,
    val clock: Clock = Clock.systemUTC(),
    val zone: () -> ZoneId = { ZoneId.systemDefault() },
    databaseOverride: AppDatabase? = null,
    schedulerOverride: ReminderScheduler? = null,
) {
    val database: AppDatabase by lazy { databaseOverride ?: AppDatabase.build(context) }
    val settings: SettingsStore by lazy { SettingsStore(context) }
    val reminderScheduler: ReminderScheduler by lazy {
        schedulerOverride ?: WorkManagerReminderScheduler(context)
    }
    val repository: SubscriptionRepository by lazy { SubscriptionRepository(database, reminderScheduler) }
    val backupManager: BackupManager by lazy {
        BackupManager(context.contentResolver, repository, settings, clock, BuildConfig.VERSION_NAME)
    }

    fun today(): LocalDate = LocalDate.now(clock.withZone(zone()))
}
