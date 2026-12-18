package io.github.jahau.pocketrenewals.backup

import android.content.ContentResolver
import android.net.Uri
import io.github.jahau.pocketrenewals.core.backup.BackupCodec
import io.github.jahau.pocketrenewals.core.backup.BackupData
import io.github.jahau.pocketrenewals.core.backup.BackupError
import io.github.jahau.pocketrenewals.core.backup.BackupException
import io.github.jahau.pocketrenewals.data.SettingsStore
import io.github.jahau.pocketrenewals.data.SubscriptionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.time.Clock

/**
 * JSON backup and restore through the Storage Access Framework: the user picks the file in the
 * system file picker, so the app needs no storage permission and sees no other files.
 */
class BackupManager(
    private val contentResolver: ContentResolver,
    private val repository: SubscriptionRepository,
    private val settings: SettingsStore,
    private val clock: Clock,
    private val appVersion: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Writes a backup of everything to [uri] and returns the number of subscriptions written. */
    suspend fun export(uri: Uri): Int = withContext(io) {
        val data = currentData()
        val text = BackupCodec.encode(data, clock.instant(), appVersion)
        val stream = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        data.subscriptions.size
    }

    suspend fun currentData(): BackupData = BackupData(
        categories = repository.allCategories(),
        subscriptions = repository.allSubscriptions(),
        reminderTime = settings.settings.value.reminderTime,
    )

    /** Reads and fully validates a backup without changing anything. */
    suspend fun read(uri: Uri): BackupData = withContext(io) {
        val stream = contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        decode(stream.use { readLimited(it) })
    }

    /** Replaces all records with [data] (already validated by [read]). */
    suspend fun restore(data: BackupData) {
        repository.replaceAll(data)
        data.reminderTime?.let(settings::setReminderTime)
    }

    companion object {
        // UTF-8 needs at most 4 bytes per character.
        private const val MAX_BYTES = BackupCodec.MAX_CHARS * 4L

        fun decode(bytes: ByteArray): BackupData {
            val text = try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
                    .removePrefix(Char(0xFEFF).toString())
            } catch (e: CharacterCodingException) {
                throw BackupException(BackupError.NOT_JSON, "File is not UTF-8 text", e)
            }
            return BackupCodec.decode(text)
        }

        fun readLimited(input: InputStream): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_BYTES) throw BackupException(BackupError.TOO_LARGE, "File is larger than $MAX_BYTES bytes")
                out.write(buffer, 0, n)
            }
            return out.toByteArray()
        }
    }
}
