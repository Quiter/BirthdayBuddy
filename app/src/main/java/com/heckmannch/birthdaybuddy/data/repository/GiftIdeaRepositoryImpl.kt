package com.heckmannch.birthdaybuddy.data.repository

import android.content.ContentResolver
import android.util.Log
import androidx.core.net.toUri
import com.heckmannch.birthdaybuddy.data.local.AppDatabase
import com.heckmannch.birthdaybuddy.data.local.ContactDao
import com.heckmannch.birthdaybuddy.data.local.ContactEntity
import com.heckmannch.birthdaybuddy.data.local.ContactUserData
import com.heckmannch.birthdaybuddy.data.local.ContactUserDataDao
import com.heckmannch.birthdaybuddy.data.local.GiftIdeaConverters
import com.heckmannch.birthdaybuddy.data.local.SettingsDatabase
import com.heckmannch.birthdaybuddy.di.IoDispatcher
import com.heckmannch.birthdaybuddy.domain.model.GiftIdea
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.GiftIdeaRepository
import com.heckmannch.birthdaybuddy.domain.repository.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

/**
 * Implementation of [GiftIdeaRepository] managing the persistence, export, import,
 * and 2-phase transactional updates of gift ideas.
 *
 * Persists user-authored gift ideas to [SettingsDatabase] as the single source of truth
 * while maintaining a synchronized cached copy in [AppDatabase]. Home screen widgets
 * are notified of changes through [WidgetUpdater].
 */
class GiftIdeaRepositoryImpl @Inject constructor(
    private val contentResolver: ContentResolver,
    private val contactDao: ContactDao,
    private val contactUserDataDao: ContactUserDataDao,
    private val giftIdeaBackupManager: GiftIdeaBackupManager,
    private val contactRepository: ContactRepository,
    private val appDatabase: AppDatabase,
    private val settingsDatabase: SettingsDatabase,
    private val widgetUpdater: WidgetUpdater,
    private val giftIdeaConverters: GiftIdeaConverters = GiftIdeaConverters(),
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : GiftIdeaRepository {

    /**
     * Mutex serializing read-modify-write operations on gift ideas to prevent lost updates
     * when multiple mutations occur concurrently.
     */
    private val giftIdeaMutex = Mutex()

    private suspend fun updateGiftIdeas(lookupKey: String, ideas: List<GiftIdea>) {
        withContext(ioDispatcher) {
            executeWithSettingsRollback(
                settingsDatabase = settingsDatabase,
                appDatabase = appDatabase,
                logTag = TAG,
                errorMessage = "Failed to update gift idea cache, rolling back",
                readPreviousState = {
                    contactUserDataDao.getUserDataForContact(lookupKey)
                },
                writeSettings = { prevUserData ->
                    contactUserDataDao.upsertUserData(
                        ContactUserData(
                            lookupKey = lookupKey,
                            giftIdeasJson = giftIdeaConverters.fromGiftIdeaList(ideas),
                            spouseLookupKey = prevUserData?.spouseLookupKey
                        )
                    )
                },
                rollbackSettings = { prevUserData ->
                    val rollbackData = prevUserData
                        ?: contactUserDataDao.getUserDataForContact(lookupKey)?.copy(giftIdeasJson = "[]")
                        ?: ContactUserData(lookupKey = lookupKey, giftIdeasJson = "[]")
                    contactUserDataDao.upsertUserData(rollbackData)
                },
                updateAppDbCache = {
                    contactDao.getContactByLookupKey(lookupKey)?.let { contact ->
                        contactDao.upsertContact(contact.copy(giftIdeasJson = giftIdeaConverters.fromGiftIdeaList(ideas)))
                    }
                },
            )
        }
        updateWidgetSafely()
    }

    private suspend fun resolveContactForGiftIdea(
        lookupKey: String,
        ideaId: String
    ): Pair<String, ContactEntity>? {
        val contact = contactDao.getContactByLookupKey(lookupKey) ?: return null
        val contactIdeas = giftIdeaConverters.toGiftIdeaList(contact.giftIdeasJson)
        if (contactIdeas.any { it.id == ideaId }) {
            return lookupKey to contact
        }
        val spouseKey = contact.spouseLookupKey ?: return null
        val spouseContact = contactDao.getContactByLookupKey(spouseKey) ?: return null
        val spouseIdeas = giftIdeaConverters.toGiftIdeaList(spouseContact.giftIdeasJson)
        if (spouseIdeas.any { it.id == ideaId }) {
            return spouseKey to spouseContact
        }
        return null
    }

    override suspend fun addGiftIdea(lookupKey: String, newIdea: GiftIdea) =
        withContext(ioDispatcher) {
            giftIdeaMutex.withLock {
                val contact = contactDao.getContactByLookupKey(lookupKey) ?: return@withLock
                val ideas = giftIdeaConverters.toGiftIdeaList(contact.giftIdeasJson)
                val updatedIdeas = GiftIdea.withNewIdea(ideas, newIdea)
                updateGiftIdeas(lookupKey, updatedIdeas)
            }
        }

    override suspend fun removeGiftIdea(lookupKey: String, ideaId: String) =
        withContext(ioDispatcher) {
            giftIdeaMutex.withLock {
                val (targetKey, targetContact) = resolveContactForGiftIdea(lookupKey, ideaId)
                    ?: return@withLock
                val ideas = giftIdeaConverters.toGiftIdeaList(targetContact.giftIdeasJson)
                val updatedIdeas = ideas.filter { it.id != ideaId }
                updateGiftIdeas(targetKey, updatedIdeas)
            }
        }

    override suspend fun deleteGiftIdea(lookupKey: String, ideaId: String) =
        removeGiftIdea(lookupKey, ideaId)

    override suspend fun toggleGiftIdea(lookupKey: String, idea: GiftIdea, isChecked: Boolean) =
        withContext(ioDispatcher) {
            giftIdeaMutex.withLock {
                val (targetKey, targetContact) = resolveContactForGiftIdea(lookupKey, idea.id)
                    ?: return@withLock
                val ideas = giftIdeaConverters.toGiftIdeaList(targetContact.giftIdeasJson)
                val updatedIdeas = GiftIdea.withToggledIdea(ideas, idea, isChecked)
                updateGiftIdeas(targetKey, updatedIdeas)
            }
        }

    override suspend fun updateGiftIdeaText(lookupKey: String, ideaId: String, newText: String) =
        withContext(ioDispatcher) {
            giftIdeaMutex.withLock {
                val (targetKey, targetContact) = resolveContactForGiftIdea(lookupKey, ideaId)
                    ?: return@withLock
                val ideas = giftIdeaConverters.toGiftIdeaList(targetContact.giftIdeasJson)
                val updatedIdeas = ideas.map {
                    if (it.id == ideaId) it.copy(text = newText) else it
                }
                updateGiftIdeas(targetKey, updatedIdeas)
            }
        }

    override suspend fun exportGiftIdeas(uriString: String): Unit = withContext(ioDispatcher) {
        val json = giftIdeaBackupManager.exportGiftIdeas()
        val uri = uriString.toUri()
        // Open with "wt" (write + truncate) so overwriting an existing SAF document does not leave trailing bytes.
        // Fall back to "w" only if a provider explicitly rejects the "wt" mode.
        val outputStream = try {
            contentResolver.openOutputStream(uri, "wt")
        } catch (_: IllegalArgumentException) {
            contentResolver.openOutputStream(uri, "w")
        } catch (_: UnsupportedOperationException) {
            contentResolver.openOutputStream(uri, "w")
        } ?: throw IOException("Could not open output stream for URI: $uri")

        outputStream.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
        }
    }

    /**
     * Imports gift ideas from the specified source document URI into [SettingsDatabase],
     * triggers a contact synchronization, and refreshes cached contact gift ideas in [AppDatabase].
     *
     * Entries with a non-blank `lookupKey` are persisted to [ContactUserData] even when the local
     * contact cache in [AppDatabase] is empty (e.g., before the initial contact sync or without
     * `READ_CONTACTS` permission), so they remain stored and are merged on a subsequent sync.
     *
     * @param uriString The URI string pointing to the source JSON document.
     * @return The total number of imported gift ideas across all updated contacts (`0` for an
     *   empty array or when no valid entries match), or `-1` if the file could not be read or parsed.
     * @throws IllegalArgumentException If the backup file exceeds [MAX_BACKUP_SIZE_BYTES].
     */
    override suspend fun importGiftIdeas(uriString: String): Int = withContext(ioDispatcher) {
        val uri = uriString.toUri()
        val json = contentResolver.openInputStream(uri)?.use { inputStream ->
            readBoundedUtf8Text(inputStream) { coroutineContext.ensureActive() }
        } ?: return@withContext -1
        val importedIdeaCount = giftIdeaMutex.withLock {
            giftIdeaBackupManager.importGiftIdeas(json)
        }
        if (importedIdeaCount > 0) {
            try {
                contactRepository.syncContacts()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing contacts after gift idea import: ${e.message}", e)
            }
            syncCachedContactGiftIdeas()
        }
        importedIdeaCount
    }

    /**
     * Reads UTF-8 text from [inputStream] in fixed-size chunks up to [maxBytes] bytes.
     *
     * Aborts immediately once the stream exceeds [maxBytes] so arbitrarily large SAF files
     * cannot be buffered into the heap and trigger an [OutOfMemoryError].
     *
     * @throws IllegalArgumentException If the stream exceeds [maxBytes] bytes.
     */
    private fun readBoundedUtf8Text(
        inputStream: InputStream,
        maxBytes: Int = MAX_BACKUP_SIZE_BYTES,
        checkActive: () -> Unit = {},
    ): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_SIZE_BYTES)
        var totalBytesRead = 0L

        while (true) {
            checkActive()
            val bytesRead = inputStream.read(buffer)
            if (bytesRead == -1) break
            totalBytesRead += bytesRead
            if (totalBytesRead > maxBytes) {
                throw IllegalArgumentException(
                    "Backup file exceeds maximum allowed size of ${maxBytes / BYTES_PER_MIB} MB"
                )
            }
            output.write(buffer, 0, bytesRead)
        }

        return output.toString(Charsets.UTF_8.name())
    }

    /**
     * Synchronizes the cached `giftIdeasJson` fields in [AppDatabase] from [SettingsDatabase]
     * for all contacts currently present in the local cache.
     *
     * When cached contacts exist (e.g., if [ContactRepository.syncContacts] fails or returns early
     * without refreshing the cache), their cached gift ideas and the home screen widget are updated
     * immediately. When [AppDatabase] is empty (e.g., before initial sync or without `READ_CONTACTS`
     * permission), the imported [ContactUserData] entries remain persisted in [SettingsDatabase]
     * and are merged automatically on the next contact sync.
     */
    private suspend fun syncCachedContactGiftIdeas() {
        giftIdeaMutex.withLock {
            val cachedContacts = contactDao.getAllContactsImmediate()
            if (cachedContacts.isEmpty()) return

            val userDataByKey = contactUserDataDao.getAllUserDataImmediate()
                .associateBy { it.lookupKey }
            if (userDataByKey.isEmpty()) return

            val contactsToUpdate = cachedContacts.mapNotNull { contact ->
                val userData = userDataByKey[contact.lookupKey] ?: return@mapNotNull null
                if (contact.giftIdeasJson != userData.giftIdeasJson) {
                    contact.copy(giftIdeasJson = userData.giftIdeasJson)
                } else {
                    null
                }
            }

            if (contactsToUpdate.isNotEmpty()) {
                contactDao.upsertContacts(contactsToUpdate)
                updateWidgetSafely()
            }
        }
    }

    /**
     * Triggers a best-effort home screen widget refresh so widget rendering failures cannot
     * abort or mask already-committed gift idea persistence.
     */
    private suspend fun updateWidgetSafely() {
        try {
            widgetUpdater.updateWidget()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error updating widget after gift idea update: ${e.message}", e)
        }
    }

    companion object {
        private const val TAG = "GiftIdeaRepository"
        private const val BYTES_PER_MIB = 1024 * 1024
        internal const val MAX_BACKUP_SIZE_BYTES = 10 * BYTES_PER_MIB
        private const val READ_BUFFER_SIZE_BYTES = 8 * 1024
    }
}
