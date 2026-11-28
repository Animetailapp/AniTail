package com.anitail.music.discord

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.CompletableDeferred
import timber.log.Timber
import java.security.KeyStore

object DiscordTokenStore {
    private const val PREFS_NAME = "discord_token"
    private const val TOKEN_KEY = "access_token"
    private const val REFRESH_TOKEN_KEY = "refresh_token"
    private const val EXPIRES_AT_KEY = "expires_at"

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var initDeferred = CompletableDeferred<Unit>()

    private fun createEncryptedPrefs(appCtx: Context): SharedPreferences {
        val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        return EncryptedSharedPreferences.create(
            PREFS_NAME,
            masterKey,
            appCtx,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun init(context: Context) {
        if (prefs != null) {
            initDeferred.complete(Unit)
            return
        }
        val appCtx = context.applicationContext
        synchronized(this) {
            if (prefs != null) {
                initDeferred.complete(Unit)
                return
            }
            if (initDeferred.isCompleted) {
                initDeferred = CompletableDeferred()
            }
            val resolvedPrefs =
                try {
                    createEncryptedPrefs(appCtx)
                } catch (e: Exception) {
                    Timber.w(e, "DiscordTokenStore: encrypted prefs init failed, resetting corrupted keystore/prefs")
                    runCatching { appCtx.deleteSharedPreferences(PREFS_NAME) }
                    runCatching {
                        val keyStore = KeyStore.getInstance("AndroidKeyStore")
                        keyStore.load(null)
                        keyStore.deleteEntry(MasterKeys.AES256_GCM_SPEC.keystoreAlias)
                    }
                    try {
                        createEncryptedPrefs(appCtx)
                    } catch (retryError: Exception) {
                        Timber.e(
                            retryError,
                            "DiscordTokenStore: encrypted prefs retry failed, falling back to private SharedPreferences",
                        )
                        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    }
                }
            prefs = resolvedPrefs
            initDeferred.complete(Unit)
        }
    }

    suspend fun awaitInit(): Boolean {
        return try {
            initDeferred.await()
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun retrieveSuspend(): String? {
        if (!awaitInit()) return null
        return retrieve()
    }

    fun store(token: String) {
        prefs?.edit()?.putString(TOKEN_KEY, token)?.commit()
    }

    fun storeTokens(accessToken: String, refreshToken: String?, expiresAtMillis: Long) {
        prefs?.edit()?.apply {
            putString(TOKEN_KEY, accessToken)
            if (!refreshToken.isNullOrBlank()) {
                putString(REFRESH_TOKEN_KEY, refreshToken)
            }
            if (expiresAtMillis > 0L) {
                putLong(EXPIRES_AT_KEY, expiresAtMillis)
            }
        }?.commit()
    }

    fun storeRefreshToken(refreshToken: String) {
        if (refreshToken.isBlank()) return
        prefs?.edit()?.putString(REFRESH_TOKEN_KEY, refreshToken)?.commit()
    }

    fun storeExpiresAt(expiresAtMillis: Long) {
        if (expiresAtMillis <= 0L) return
        prefs?.edit()?.putLong(EXPIRES_AT_KEY, expiresAtMillis)?.commit()
    }

    fun retrieve(): String? = prefs?.getString(TOKEN_KEY, null)

    fun retrieveRefreshToken(): String? =
        prefs?.getString(REFRESH_TOKEN_KEY, null)?.takeIf { it.isNotBlank() }

    suspend fun retrieveRefreshTokenSuspend(): String? =
        if (awaitInit()) retrieveRefreshToken() else null

    fun retrieveExpiresAt(): Long = prefs?.getLong(EXPIRES_AT_KEY, 0L) ?: 0L

    fun clear() {
        prefs?.edit()?.apply {
            remove(TOKEN_KEY)
            remove(REFRESH_TOKEN_KEY)
            remove(EXPIRES_AT_KEY)
        }?.commit()
    }
}
