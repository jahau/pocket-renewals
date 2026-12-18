package io.github.jahau.pocketrenewals.data

import androidx.room.withTransaction
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.model.Category
import io.github.jahau.pocketrenewals.core.model.Subscription
import io.github.jahau.pocketrenewals.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The single entry point to stored records. Every change that can affect reminders asks the
 * [ReminderScheduler] to recalculate the next reminder.
 */
class SubscriptionRepository(
    private val database: AppDatabase,
    private val scheduler: ReminderScheduler,
) {
    private val subscriptionDao = database.subscriptionDao()
    private val categoryDao = database.categoryDao()

    val subscriptions: Flow<List<Subscription>> =
        subscriptionDao.observeAll().map { list -> list.map { it.toModel() } }

    val categories: Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toModel() } }

    suspend fun allSubscriptions(): List<Subscription> = subscriptionDao.getAll().map { it.toModel() }

    suspend fun allCategories(): List<Category> = categoryDao.getAll().map { it.toModel() }

    suspend fun get(id: Long): Subscription? = subscriptionDao.get(id)?.toModel()

    /** Inserts (id 0) or updates the record and returns its id. */
    suspend fun save(subscription: Subscription): Long {
        val id = if (subscription.id == 0L) {
            subscriptionDao.insert(subscription.toEntity())
        } else {
            subscriptionDao.update(subscription.toEntity())
            subscription.id
        }
        scheduler.reschedule()
        return id
    }

    suspend fun delete(id: Long) {
        subscriptionDao.delete(id)
        scheduler.reschedule()
    }

    suspend fun saveCategory(category: Category): Long =
        if (category.id == 0L) {
            categoryDao.insert(category.toEntity())
        } else {
            categoryDao.update(category.toEntity())
            category.id
        }

    /** Deletes the category; its subscriptions keep existing without a category. */
    suspend fun deleteCategory(id: Long) {
        categoryDao.delete(id)
    }

    /** Replaces every category and subscription with the backup's contents in one transaction. */
    suspend fun replaceAll(data: BackupData) {
        database.withTransaction {
            subscriptionDao.deleteAll()
            categoryDao.deleteAll()
            categoryDao.insertAll(data.categories.map { it.toEntity() })
            subscriptionDao.insertAll(data.subscriptions.map { it.toEntity() })
        }
        scheduler.reschedule()
    }
}
