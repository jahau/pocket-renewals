package io.github.jahau.pocketrenewals.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.RecordKind
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.core.money.CurrencyCode
import io.github.jahau.pocketrenewals.core.money.Money
import io.github.jahau.pocketrenewals.core.recurrence.IntervalUnit
import io.github.jahau.pocketrenewals.core.recurrence.RenewalInterval
import java.time.LocalDate

// Persistence types only. Enums are stored by name and dates as ISO-8601 text so that the database
// stays readable and does not depend on Kotlin ordinal order. Amounts are integer minor units of the
// row's currency (see core Money/CurrencyCode).

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "subscriptions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("category_id")],
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val currency: String,
    @ColumnInfo(name = "interval_count") val intervalCount: Int,
    @ColumnInfo(name = "interval_unit") val intervalUnit: String,
    @ColumnInfo(name = "first_renewal") val firstRenewal: String,
    @ColumnInfo(name = "end_date") val endDate: String?,
    @ColumnInfo(name = "category_id") val categoryId: Long?,
    val notes: String,
    @ColumnInfo(name = "reminder_days_before") val reminderDaysBefore: Int?,
    val active: Boolean,
)

fun CategoryEntity.toModel() = Category(id = id, name = name)

fun Category.toEntity() = CategoryEntity(id = id, name = name)

fun SubscriptionEntity.toModel() = Subscription(
    id = id,
    name = name,
    kind = RecordKind.valueOf(kind),
    price = Money(amountMinor, CurrencyCode.of(currency)),
    interval = RenewalInterval(intervalCount, IntervalUnit.valueOf(intervalUnit)),
    firstRenewal = LocalDate.parse(firstRenewal),
    endDate = endDate?.let(LocalDate::parse),
    categoryId = categoryId,
    notes = notes,
    reminderDaysBefore = reminderDaysBefore,
    active = active,
)

fun Subscription.toEntity() = SubscriptionEntity(
    id = id,
    name = name,
    kind = kind.name,
    amountMinor = price.minorUnits,
    currency = price.currency.code,
    intervalCount = interval.count,
    intervalUnit = interval.unit.name,
    firstRenewal = firstRenewal.toString(),
    endDate = endDate?.toString(),
    categoryId = categoryId,
    notes = notes,
    reminderDaysBefore = reminderDaysBefore,
    active = active,
)
