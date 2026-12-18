package io.github.jahau.pocketrenewals.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY id")
    suspend fun getAll(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun get(id: Long): SubscriptionEntity?

    @Insert
    suspend fun insert(entity: SubscriptionEntity): Long

    @Insert
    suspend fun insertAll(entities: List<SubscriptionEntity>)

    @Update
    suspend fun update(entity: SubscriptionEntity): Int

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun getAll(): List<CategoryEntity>

    @Insert
    suspend fun insert(entity: CategoryEntity): Long

    @Insert
    suspend fun insertAll(entities: List<CategoryEntity>)

    @Update
    suspend fun update(entity: CategoryEntity): Int

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

/**
 * The on-device database. The schema of every version is exported to `app/schemas` and committed;
 * `MigrationTest` checks that every historical version migrates to the current one. Add new
 * migrations to [MIGRATIONS] and never use destructive fallback: this is the user's only copy.
 */
@Database(
    entities = [SubscriptionEntity::class, CategoryEntity::class],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        const val VERSION = 1
        const val NAME = "pocket-renewals.db"

        /** Every migration, oldest first. Empty while the schema is at version 1. */
        val MIGRATIONS: Array<Migration> = arrayOf()

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
