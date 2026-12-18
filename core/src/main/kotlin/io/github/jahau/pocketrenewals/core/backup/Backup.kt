package io.github.jahau.pocketrenewals.core.backup

import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.Limits
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.model.validate
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** Everything a backup restores: all categories and subscriptions, and the reminder time. */
data class BackupData(
    val categories: List<Category>,
    val subscriptions: List<Subscription>,
    val reminderTime: LocalTime?,
)

/** Why a file could not be restored. Nothing is changed when restore fails. */
enum class BackupError { TOO_LARGE, NOT_JSON, NOT_A_BACKUP, NEWER_VERSION, INVALID_CONTENT }

class BackupException(val error: BackupError, message: String, cause: Throwable? = null) :
    Exception(message, cause)

/**
 * The JSON backup format, version 1. See `docs/backup-format.md`.
 *
 * Amounts are written as plain decimal strings (`"12.99"`) next to their ISO 4217 currency code, so
 * the file is readable and does not depend on how many minor-unit digits a currency has. Dates are
 * ISO-8601 calendar dates. Unknown fields are rejected: a newer app that adds fields also raises
 * [SCHEMA_VERSION], and this version refuses files with a higher version instead of silently
 * dropping data.
 */
object BackupCodec {
    const val FORMAT = "pocket-renewals-backup"
    const val SCHEMA_VERSION = 1
    const val MAX_CHARS = 5_000_000
    const val MAX_SUBSCRIPTIONS = 10_000
    const val MAX_CATEGORIES = 1_000

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = false
    }

    private val DECIMAL = Regex("\\d{1,15}(\\.\\d{1,4})?")

    fun encode(data: BackupData, exportedAt: Instant, appVersion: String): String {
        val file = BackupFile(
            format = FORMAT,
            schemaVersion = SCHEMA_VERSION,
            exportedAt = exportedAt.toString(),
            appVersion = appVersion,
            categories = data.categories.sortedBy { it.id }.map { BackupCategory(it.id, it.name) },
            subscriptions = data.subscriptions.sortedBy { it.id }.map { it.toBackup() },
            settings = BackupSettings(reminderTime = data.reminderTime?.toString()),
        )
        return json.encodeToString(BackupFile.serializer(), file) + "\n"
    }

    fun decode(text: String): BackupData {
        if (text.length > MAX_CHARS) throw BackupException(BackupError.TOO_LARGE, "File is larger than $MAX_CHARS characters")
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: SerializationException) {
            throw BackupException(BackupError.NOT_JSON, "Not JSON: ${e.message}", e)
        }
        val header = element as? JsonObject
        val format = (header?.get("format") as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (header == null || format != FORMAT) {
            throw BackupException(BackupError.NOT_A_BACKUP, "format is not '$FORMAT'")
        }
        val version = (header["schemaVersion"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
            ?: throw BackupException(BackupError.INVALID_CONTENT, "schemaVersion is missing or not an integer")
        if (version > SCHEMA_VERSION) {
            throw BackupException(BackupError.NEWER_VERSION, "schemaVersion $version is newer than $SCHEMA_VERSION")
        }
        if (version < 1) throw BackupException(BackupError.INVALID_CONTENT, "schemaVersion must be at least 1")

        val file = try {
            json.decodeFromJsonElement(BackupFile.serializer(), element)
        } catch (e: SerializationException) {
            throw BackupException(BackupError.INVALID_CONTENT, "Invalid backup: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw BackupException(BackupError.INVALID_CONTENT, "Invalid backup: ${e.message}", e)
        }
        return validate(file)
    }

    private fun validate(file: BackupFile): BackupData {
        fun invalid(message: String): Nothing = throw BackupException(BackupError.INVALID_CONTENT, message)

        if (file.categories.size > MAX_CATEGORIES) invalid("More than $MAX_CATEGORIES categories")
        if (file.subscriptions.size > MAX_SUBSCRIPTIONS) invalid("More than $MAX_SUBSCRIPTIONS subscriptions")

        val categories = file.categories.map { c ->
            if (c.id <= 0) invalid("Category id must be positive: ${c.id}")
            if (c.name.isBlank() || c.name.length > Limits.CATEGORY_NAME_MAX) invalid("Invalid category name for id ${c.id}")
            Category(c.id, c.name.trim())
        }
        val categoryIds = categories.map { it.id }
        if (categoryIds.toSet().size != categoryIds.size) invalid("Duplicate category ids")

        val subscriptions = file.subscriptions.map { s ->
            if (s.id <= 0) invalid("Subscription id must be positive: ${s.id}")
            val currency = CurrencyCode.parseOrNull(s.currency)?.takeIf { it.code == s.currency }
                ?: invalid("Unknown currency '${s.currency}' in subscription ${s.id}")
            if (!DECIMAL.matches(s.amount)) invalid("Amount '${s.amount}' in subscription ${s.id} is not a plain decimal")
            val price = try {
                Money.of(BigDecimal(s.amount), currency)
            } catch (e: ArithmeticException) {
                invalid("Amount '${s.amount}' has more decimals than ${currency.code} allows (subscription ${s.id})")
            }
            val interval = try {
                RenewalInterval(s.intervalCount, s.intervalUnit)
            } catch (e: IllegalArgumentException) {
                invalid("Invalid interval in subscription ${s.id}: ${e.message}")
            }
            if (s.categoryId != null && s.categoryId !in categoryIds) invalid("Subscription ${s.id} refers to missing category ${s.categoryId}")
            val subscription = Subscription(
                id = s.id,
                name = s.name.trim(),
                kind = s.kind,
                price = price,
                interval = interval,
                firstRenewal = parseDate(s.firstRenewal, s.id),
                endDate = s.endDate?.let { parseDate(it, s.id) },
                categoryId = s.categoryId,
                notes = s.notes,
                reminderDaysBefore = s.reminderDaysBefore,
                active = s.active,
            )
            val problems = subscription.validate()
            if (problems.isNotEmpty()) invalid("Subscription ${s.id} is invalid: ${problems.joinToString()}")
            subscription
        }
        if (subscriptions.map { it.id }.toSet().size != subscriptions.size) invalid("Duplicate subscription ids")

        val reminderTime = file.settings.reminderTime?.let {
            try {
                LocalTime.parse(it)
            } catch (e: DateTimeParseException) {
                invalid("Invalid reminderTime '$it'")
            }
        }
        return BackupData(categories, subscriptions, reminderTime)
    }

    private fun parseDate(text: String, id: Long): LocalDate = try {
        LocalDate.parse(text)
    } catch (e: DateTimeParseException) {
        throw BackupException(BackupError.INVALID_CONTENT, "Invalid date '$text' in subscription $id", e)
    }

    private fun Subscription.toBackup() = BackupSubscription(
        id = id,
        name = name,
        kind = kind,
        amount = price.toPlainString(),
        currency = price.currency.code,
        intervalCount = interval.count,
        intervalUnit = interval.unit,
        firstRenewal = firstRenewal.toString(),
        endDate = endDate?.toString(),
        categoryId = categoryId,
        notes = notes,
        reminderDaysBefore = reminderDaysBefore,
        active = active,
    )
}

@Serializable
private data class BackupFile(
    val format: String,
    val schemaVersion: Int,
    val exportedAt: String,
    val appVersion: String,
    val categories: List<BackupCategory>,
    val subscriptions: List<BackupSubscription>,
    val settings: BackupSettings = BackupSettings(),
)

@Serializable
private data class BackupCategory(val id: Long, val name: String)

@Serializable
private data class BackupSettings(val reminderTime: String? = null)

@Serializable
private data class BackupSubscription(
    val id: Long,
    val name: String,
    val kind: RecordKind,
    val amount: String,
    val currency: String,
    val intervalCount: Int,
    val intervalUnit: IntervalUnit,
    val firstRenewal: String,
    val endDate: String?,
    val categoryId: Long?,
    val notes: String,
    val reminderDaysBefore: Int?,
    val active: Boolean,
)
