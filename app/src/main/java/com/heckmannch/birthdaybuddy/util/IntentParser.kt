package com.heckmannch.birthdaybuddy.util

import android.content.Intent
import androidx.annotation.VisibleForTesting
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.ui.navigation.AppAction
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Parser that converts incoming Android [Intent] payloads into type-safe [AppAction] instances.
 *
 * Encapsulates safe extraction of intent extras (e.g. from app shortcuts, widgets, notifications,
 * or AppFunctions) so UI components and ViewModels remain free of direct Android framework
 * dependencies.
 *
 * ### Deep-Link Authentication for AppFunctions
 * Because `MainActivity` is exported (`android:exported="true"`), untrusted third-party apps can
 * deliver arbitrary extras to it. To prevent external intent spoofing of
 * [AppAction.OpenBirthdayPicker], `APPFN_*` intents are only accepted when accompanied by a
 * single-use, cryptographically random [IntentExtras.APPFN_LAUNCH_TOKEN] issued in-process by
 * [issueAppFunctionToken] and bound to the exact `(contactId, year, month, day)` payload.
 * Tokens are stored in a thread-safe, size-bounded, TTL-expiring in-memory registry and consumed
 * atomically upon parsing.
 *
 * **Trade-off:** Because tokens are kept in process memory, a PendingIntent issued before an
 * OS-triggered process death will be rejected on restart (fail-closed) rather than allowing an
 * unauthenticated external launch.
 */
object IntentParser {

    /** Validity window for issued AppFunction launch tokens (15 minutes). */
    internal const val TOKEN_TTL_MS: Long = 15L * 60L * 1000L

    /** Maximum number of concurrently active launch tokens kept in memory. */
    internal const val MAX_ACTIVE_TOKENS: Int = 64

    private const val TOKEN_BYTE_LENGTH: Int = 32
    private val tokenTtlNanos: Long = TimeUnit.MILLISECONDS.toNanos(TOKEN_TTL_MS)

    private data class IssuedToken(
        val contactId: String,
        val year: Int?,
        val month: Int,
        val day: Int,
        val issuedAtNanos: Long,
    )

    private val secureRandom = SecureRandom()
    private val tokenLock = Any()
    private val activeTokens = LinkedHashMap<String, IssuedToken>()

    /**
     * Monotonic time source in nanoseconds used for TTL checks; replaceable in unit tests for
     * deterministic expiration testing without wall-clock dependencies.
     */
    @VisibleForTesting
    internal var nanoTimeProvider: () -> Long = System::nanoTime

    /**
     * Issues a new single-use, cryptographically random token bound to the given AppFunction
     * birthday-picker payload.
     *
     * Thread-safe. Expired tokens are pruned automatically and, if [MAX_ACTIVE_TOKENS] is
     * reached, the oldest active token is evicted to keep memory usage bounded.
     *
     * @param contactId Target contact lookup key authorized by `BirthdayAppFunctionService`.
     * @param year Authorized birth year (`null` when no year was supplied).
     * @param month Authorized birth month (1–12).
     * @param day Authorized birth day of month (1–31).
     * @return URL-safe Base64 token string to attach via [IntentExtras.APPFN_LAUNCH_TOKEN].
     */
    fun issueAppFunctionToken(
        contactId: String,
        year: Int?,
        month: Int,
        day: Int,
    ): String {
        require(contactId.isNotBlank()) { "contactId must not be blank" }
        val randomBytes = ByteArray(TOKEN_BYTE_LENGTH)
        secureRandom.nextBytes(randomBytes)
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes)

        synchronized(tokenLock) {
            val nowNanos = nanoTimeProvider()
            pruneExpiredTokensLocked(nowNanos)
            while (activeTokens.size >= MAX_ACTIVE_TOKENS) {
                val eldestIterator = activeTokens.entries.iterator()
                if (eldestIterator.hasNext()) {
                    eldestIterator.next()
                    eldestIterator.remove()
                }
            }
            activeTokens[token] = IssuedToken(
                contactId = contactId,
                year = year,
                month = month,
                day = day,
                issuedAtNanos = nowNanos,
            )
        }
        return token
    }

    /**
     * Atomically validates and consumes [token], returning its bound [IssuedToken] metadata if
     * it was issued by this process and has not expired, or `null` otherwise.
     */
    private fun consumeAppFunctionToken(token: String): IssuedToken? = synchronized(tokenLock) {
        val nowNanos = nanoTimeProvider()
        pruneExpiredTokensLocked(nowNanos)
        val entry = activeTokens.remove(token) ?: return null
        if ((nowNanos - entry.issuedAtNanos) >= tokenTtlNanos) {
            return null
        }
        entry
    }

    private fun pruneExpiredTokensLocked(nowNanos: Long) {
        val iterator = activeTokens.entries.iterator()
        while (iterator.hasNext()) {
            val (_, entry) = iterator.next()
            if ((nowNanos - entry.issuedAtNanos) >= tokenTtlNanos) {
                iterator.remove()
            }
        }
    }

    /**
     * Clears all stored AppFunction launch tokens and restores the default monotonic clock.
     * Intended solely for test isolation.
     */
    @VisibleForTesting
    internal fun resetTokensForTesting() {
        synchronized(tokenLock) {
            activeTokens.clear()
        }
        nanoTimeProvider = System::nanoTime
    }

    /**
     * Parses an incoming Android [Intent] and returns the corresponding [AppAction],
     * or `null` if the intent is `null`, contains no recognized action, or fails
     * AppFunction launch-token authentication.
     *
     * @param intent The Android intent to parse.
     * @return The resolved [AppAction] or `null`.
     */
    fun parse(intent: Intent?): AppAction? {
        if (intent == null) return null

        if (intent.safeGetBooleanExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS)) {
            return AppAction.NavigateToNotifications
        }

        val appFnContactId = intent.safeGetStringExtra(IntentExtras.APPFN_CONTACT_ID)
        if (!appFnContactId.isNullOrBlank()) {
            val launchToken = intent.safeGetStringExtra(IntentExtras.APPFN_LAUNCH_TOKEN)
            val issuedToken = launchToken
                ?.takeIf { it.isNotBlank() }
                ?.let { consumeAppFunctionToken(it) }
                ?: return null

            if (issuedToken.contactId != appFnContactId) {
                return null
            }

            val yearExtra = intent.safeGetIntExtra(IntentExtras.APPFN_BIRTHDAY_YEAR, NO_YEAR_MARKER)
            val month = intent.safeGetIntExtra(IntentExtras.APPFN_BIRTHDAY_MONTH, -1)
            val day = intent.safeGetIntExtra(IntentExtras.APPFN_BIRTHDAY_DAY, -1)
            val year = if (yearExtra > 0 && yearExtra != NO_YEAR_MARKER) yearExtra else null

            if (issuedToken.year != year || issuedToken.month != month || issuedToken.day != day) {
                return null
            }

            return AppAction.OpenBirthdayPicker(
                contactLookupKey = appFnContactId,
                year = year,
                month = month,
                day = day,
            )
        }

        if (intent.safeGetBooleanExtra(IntentExtras.OPEN_SEARCH)) {
            return AppAction.OpenSearch
        }

        if (intent.safeGetBooleanExtra(IntentExtras.SCROLL_TO_TOP)) {
            return AppAction.ScrollToTop
        }

        if (intent.safeGetBooleanExtra(IntentExtras.OPEN_ADD_CONTACT)) {
            return AppAction.OpenAddContact
        }

        return null
    }
}
