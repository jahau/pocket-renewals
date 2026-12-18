package io.github.jahau.pocketrenewals.core.backup

import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BackupCodecTest {
    private val exportedAt = Instant.parse("2026-12-18T10:15:30Z")

    private val sample = BackupData(
        categories = listOf(Category(1, "Streaming"), Category(2, "Jäsenyydet")),
        subscriptions = listOf(
            Subscription(
                id = 1, name = "Video service", price = Money(1299, CurrencyCode.of("EUR")),
                interval = RenewalInterval.MONTHLY, firstRenewal = LocalDate.parse("2026-01-31"),
                categoryId = 1, notes = "Family plan", reminderDaysBefore = 3,
            ),
            Subscription(
                id = 2, name = "Sports club", kind = RecordKind.MEMBERSHIP, price = Money(4800, CurrencyCode.of("JPY")),
                interval = RenewalInterval(6, IntervalUnit.MONTHS), firstRenewal = LocalDate.parse("2024-02-29"),
                endDate = LocalDate.parse("2027-08-31"), categoryId = 2, active = false,
            ),
            Subscription(
                id = 5, name = "Cloud", price = Money(12005, CurrencyCode.of("KWD")),
                interval = RenewalInterval(10, IntervalUnit.DAYS), firstRenewal = LocalDate.parse("2026-12-01"),
            ),
        ),
        reminderTime = LocalTime.of(8, 30),
    )

    private fun encode(data: BackupData = sample) = BackupCodec.encode(data, exportedAt, "0.1.0")

    @Test
    fun `round trip restores exactly the same records`() {
        assertEquals(sample, BackupCodec.decode(encode()))
    }

    @Test
    fun `round trip of an empty backup`() {
        val empty = BackupData(emptyList(), emptyList(), null)
        assertEquals(empty, BackupCodec.decode(encode(empty)))
    }

    @Test
    fun `format is stable`() {
        val expected = javaClass.getResource("/backup-v1.json")!!.readText().replace("\r\n", "\n")
        assertEquals(expected, encode())
    }

    @Test
    fun `amounts are plain decimal strings`() {
        val text = encode()
        assertTrue(text.contains("\"amount\": \"12.99\""))
        assertTrue(text.contains("\"amount\": \"4800\""))
        assertTrue(text.contains("\"amount\": \"12.005\""))
    }

    private fun failsWith(error: BackupError, text: String) {
        val e = assertFailsWith<BackupException> { BackupCodec.decode(text) }
        assertEquals(error, e.error, e.message)
    }

    private fun mutate(from: String, to: String): String {
        val text = encode()
        assertTrue(text.contains(from), "fixture contains $from")
        return text.replaceFirst(from, to)
    }

    @Test
    fun `rejects files that are not backups`() {
        failsWith(BackupError.NOT_JSON, "")
        failsWith(BackupError.NOT_JSON, "not json")
        failsWith(BackupError.NOT_JSON, "{\"format\": ")
        failsWith(BackupError.NOT_A_BACKUP, "[1, 2]")
        failsWith(BackupError.NOT_A_BACKUP, "{\"hello\": 1}")
        failsWith(BackupError.INVALID_CONTENT, "{\"format\": \"pocket-renewals-backup\", \"schemaVersion\": \"1\"}")
        failsWith(BackupError.INVALID_CONTENT, "{\"format\": \"pocket-renewals-backup\", \"schemaVersion\": 1}")
        failsWith(BackupError.NOT_A_BACKUP, "{\"format\": \"something-else\", \"schemaVersion\": 1}")
    }

    @Test
    fun `rejects newer schema versions`() {
        failsWith(BackupError.NEWER_VERSION, mutate("\"schemaVersion\": 1", "\"schemaVersion\": 2"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"schemaVersion\": 1", "\"schemaVersion\": 0"))
    }

    @Test
    fun `rejects oversized files`() {
        failsWith(BackupError.TOO_LARGE, " ".repeat(BackupCodec.MAX_CHARS + 1))
    }

    @Test
    fun `rejects invalid content`() {
        failsWith(BackupError.INVALID_CONTENT, mutate("\"currency\": \"EUR\"", "\"currency\": \"EURO\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"currency\": \"EUR\"", "\"currency\": \"eur\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"amount\": \"12.99\"", "\"amount\": \"12.999\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"amount\": \"12.99\"", "\"amount\": \"-12.99\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"amount\": \"12.99\"", "\"amount\": \"12,99\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"amount\": \"12.99\"", "\"amount\": 12.99"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"intervalCount\": 1", "\"intervalCount\": 0"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"intervalUnit\": \"MONTHS\"", "\"intervalUnit\": \"FORTNIGHTS\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"firstRenewal\": \"2026-01-31\"", "\"firstRenewal\": \"2026-02-30\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"firstRenewal\": \"2026-01-31\"", "\"firstRenewal\": \"1800-01-01\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"categoryId\": 1", "\"categoryId\": 99"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"name\": \"Video service\"", "\"name\": \"  \""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"reminderDaysBefore\": 3", "\"reminderDaysBefore\": 365"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"reminderTime\": \"08:30\"", "\"reminderTime\": \"25:00\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"id\": 5", "\"id\": 1"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"id\": 2,\n            \"name\": \"Jäsenyydet\"", "\"id\": 1,\n            \"name\": \"Jäsenyydet\""))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"notes\": \"Family plan\"", "\"notes\": \"Family plan\", \"extra\": true"))
        failsWith(BackupError.INVALID_CONTENT, mutate("\"endDate\": \"2027-08-31\"", "\"endDate\": \"2020-01-01\""))
    }
}
