package io.github.jahau.pocketrenewals.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every exported schema version must migrate to the current version without data loss.
 * When the schema changes: bump [AppDatabase.VERSION], add the migration to [AppDatabase.MIGRATIONS],
 * commit the new file in app/schemas and add a case here that inserts rows with the old schema.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ApplicationProvider.getApplicationContext<android.content.Context>().getDatabasePath(dbName),
        AndroidSQLiteDriver(),
        AppDatabase::class,
    )

    @Test
    fun `every exported schema version is committed`() {
        val dir = File("schemas/${AppDatabase::class.java.name}")
        val versions = dir.listFiles().orEmpty().map { it.nameWithoutExtension.toInt() }.sorted()
        assertEquals((1..AppDatabase.VERSION).toList(), versions)
    }

    @Test
    fun `migrations form a path from every version to the current one`() {
        var version = 1
        AppDatabase.MIGRATIONS.sortedBy { it.startVersion }.forEach {
            assertEquals(version, it.startVersion, "missing migration from $version")
            version = it.endVersion
        }
        assertEquals(AppDatabase.VERSION, version)
    }

    @Test
    fun `version 1 database opens with the current schema and keeps its rows`() {
        helper.createDatabase(1).apply {
            execSQL("INSERT INTO categories (id, name) VALUES (1, 'Software')")
            execSQL(
                "INSERT INTO subscriptions (id, name, kind, amount_minor, currency, interval_count, interval_unit, " +
                    "first_renewal, end_date, category_id, notes, reminder_days_before, active) VALUES " +
                    "(1, 'Cloud storage', 'SUBSCRIPTION', 9999, 'EUR', 1, 'YEARS', '2024-02-29', NULL, 1, '', 7, 1)",
            )
            close()
        }
        // Validates the schema against the current entities after running all migrations.
        helper.runMigrationsAndValidate(AppDatabase.VERSION, AppDatabase.MIGRATIONS.toList()).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        val subs = runBlocking { db.subscriptionDao().getAll() }.map { it.toModel() }
        db.close()
        assertEquals(1, subs.size)
        assertEquals("Cloud storage", subs.single().name)
        assertEquals(9999, subs.single().price.minorUnits)
        assertTrue(subs.single().interval.isYearly)
    }
}
