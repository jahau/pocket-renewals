package io.github.jahau.pocketrenewals.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.jahau.pocketrenewals.PocketRenewalsApp
import io.github.jahau.pocketrenewals.TestData
import io.github.jahau.pocketrenewals.backup.BackupManager
import io.github.jahau.pocketrenewals.core.backup.BackupCodec
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.backup.BackupError
import io.github.jahau.pocketrenewals.core.backup.BackupException
import io.github.jahau.pocketrenewals.core.model.Category
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class RepositoryBackupTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: SubscriptionRepository
    private lateinit var settings: SettingsStore
    private lateinit var backup: BackupManager
    private var reschedules = 0
    private val app: PocketRenewalsApp = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = SubscriptionRepository(db) { reschedules++ }
        settings = SettingsStore(app)
        val clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
        backup = BackupManager(app.contentResolver, repository, settings, clock, "test")
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed() {
        repository.replaceAll(BackupData(TestData.categories, emptyList(), null))
        TestData.subscriptions.forEach { repository.save(it.copy(id = 0)) }
    }

    @Test
    fun `save, update and delete reschedule reminders`() = runBlocking {
        val id = repository.save(TestData.subscriptions.first().copy(id = 0, categoryId = null))
        repository.save(repository.get(id)!!.copy(name = "Renamed"))
        assertEquals("Renamed", repository.get(id)!!.name)
        repository.delete(id)
        assertNull(repository.get(id))
        assertEquals(3, reschedules)
    }

    @Test
    fun `deleting a category keeps its subscriptions`() = runBlocking {
        seed()
        repository.deleteCategory(2)
        val subs = repository.allSubscriptions()
        assertEquals(TestData.subscriptions.size, subs.size)
        assertEquals(emptyList(), subs.filter { it.categoryId == 2L })
        assertEquals(2, repository.categories.first().size)
    }

    @Test
    fun `backup and restore round trip restores identical records`() = runBlocking {
        seed()
        settings.setReminderTime(LocalTime.of(7, 45))
        val before = backup.currentData()
        val text = BackupCodec.encode(before, Instant.EPOCH, "test")

        repository.replaceAll(BackupData(emptyList(), emptyList(), null))
        settings.setReminderTime(LocalTime.of(9, 0))
        assertEquals(0, repository.allSubscriptions().size)

        val parsed = BackupManager.decode(BackupManager.readLimited(ByteArrayInputStream(text.toByteArray())))
        backup.restore(parsed)

        assertEquals(before.subscriptions, repository.allSubscriptions())
        assertEquals(before.categories, repository.allCategories())
        assertEquals(LocalTime.of(7, 45), settings.settings.value.reminderTime)
    }

    @Test
    fun `restore replaces existing records and keeps backup ids`() = runBlocking {
        repository.saveCategory(Category(name = "Old"))
        repository.save(TestData.subscriptions[1].copy(id = 0, categoryId = null, name = "Old record"))
        val data = BackupData(TestData.categories, TestData.subscriptions, null)
        backup.restore(data)
        assertEquals(TestData.subscriptions, repository.allSubscriptions())
        assertEquals(TestData.categories, repository.allCategories())
    }

    @Test
    fun `invalid backup is rejected before anything changes`() = runBlocking {
        seed()
        val valid = BackupCodec.encode(backup.currentData(), Instant.EPOCH, "test")
        val broken = valid.replaceFirst("\"currency\": \"EUR\"", "\"currency\": \"???\"")
        val error = assertFailsWith<BackupException> { BackupManager.decode(broken.toByteArray()) }
        assertEquals(BackupError.INVALID_CONTENT, error.error)
        assertEquals(TestData.subscriptions.size, repository.allSubscriptions().size)
    }

    @Test
    fun `non UTF-8 and oversized files are rejected`() {
        assertEquals(BackupError.NOT_JSON, assertFailsWith<BackupException> { BackupManager.decode(byteArrayOf(0xC3.toByte(), 0x28)) }.error)
        val huge = ByteArrayInputStream(ByteArray(BackupCodec.MAX_CHARS * 4 + 1))
        assertEquals(BackupError.TOO_LARGE, assertFailsWith<BackupException> { BackupManager.readLimited(huge) }.error)
    }

    @Test
    fun `a UTF-8 byte order mark is accepted`() {
        val text = BackupCodec.encode(BackupData(emptyList(), emptyList(), null), Instant.EPOCH, "test")
        val data = BackupManager.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray())
        assertEquals(0, data.subscriptions.size)
    }
}
