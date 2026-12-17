package com.zynkart.rewind.disguise

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// A corrupt file must not lock the user out: corruption resets to "disguise off", the launcher
// reverts to Rewind on next start, and the archive itself is untouched.
private val Context.disguiseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "disguise_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

sealed interface CodeCheck {
    object Correct : CodeCheck
    object Wrong : CodeCheck
    data class LockedOut(val untilMillis: Long) : CodeCheck
}

/** Holds the code hash and wrong-attempt state. The disguise is on exactly when a hash is stored. */
class DisguisePreferences(
    context: Context,
    private val store: DataStore<Preferences> = context.applicationContext.disguiseDataStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val checkLock = Mutex()

    val isEnabledFlow: Flow<Boolean> = store.data.map { it[HASH] != null }

    suspend fun isEnabled(): Boolean = isEnabledFlow.first()

    suspend fun setCode(code: String) {
        require(ChallengeCode.isValid(code)) { "Invalid challenge code" }
        val salt = ChallengeCode.newSalt()
        val hash = withContext(Dispatchers.Default) { ChallengeCode.hash(code, salt) }
        checkLock.withLock {
            store.edit {
                it[HASH] = hash.toBase64()
                it[SALT] = salt.toBase64()
                it.remove(FAILURES)
                it.remove(LOCKOUT_UNTIL)
            }
        }
    }

    suspend fun clear() {
        checkLock.withLock {
            store.edit {
                it.remove(HASH)
                it.remove(SALT)
                it.remove(FAILURES)
                it.remove(LOCKOUT_UNTIL)
            }
        }
    }

    /** Serialized so concurrent wrong attempts are each counted. */
    suspend fun check(code: String): CodeCheck = checkLock.withLock {
        val prefs = store.data.first()
        val now = clock()
        val lockedUntil = prefs[LOCKOUT_UNTIL] ?: 0L
        // A lockout further ahead than the longest one was set under a clock that has since moved back;
        // honouring it could lock the user out of their own archive for years, so it counts as expired.
        if (lockedUntil > now && lockedUntil - now <= AttemptLimiter.MAX_MILLIS) {
            return@withLock CodeCheck.LockedOut(lockedUntil)
        }

        val hash = prefs[HASH]?.fromBase64()
        val salt = prefs[SALT]?.fromBase64()
        val correct = hash != null && salt != null &&
            withContext(Dispatchers.Default) { ChallengeCode.matches(code, salt, hash) }

        if (correct) {
            store.edit {
                it.remove(FAILURES)
                it.remove(LOCKOUT_UNTIL)
            }
            CodeCheck.Correct
        } else {
            val failures = (prefs[FAILURES] ?: 0) + 1
            val lockout = AttemptLimiter.lockoutMillis(failures)
            store.edit {
                it[FAILURES] = failures
                if (lockout > 0) it[LOCKOUT_UNTIL] = now + lockout else it.remove(LOCKOUT_UNTIL)
            }
            CodeCheck.Wrong
        }
    }

    private fun ByteArray.toBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
    private fun String.fromBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private companion object {
        val HASH = stringPreferencesKey("code_hash")
        val SALT = stringPreferencesKey("code_salt")
        val FAILURES = intPreferencesKey("failures")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until")
    }
}
