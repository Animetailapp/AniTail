package com.anitail.desktop.auth

import com.anitail.desktop.security.DesktopSecureStore
import com.anitail.desktop.security.SecureSecretsStore
import com.anitail.desktop.security.SensitiveKeys
import com.anitail.desktop.storage.DesktopPreferences
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopDiscordTokenRefreshTest {
    private class InMemorySecureStore : SecureSecretsStore {
        private val map = ConcurrentHashMap<String, String>()
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) {
            map[key] = value
        }

        override fun remove(key: String) {
            map.remove(key)
        }

        override fun clearAll() {
            map.clear()
        }
    }

    @Test
    fun `computeExpiresAtMillis and shouldRefreshProactively respect 24h margin`() {
        val now = 1_700_000_000_000L
        val expiresAt = DesktopDiscordService.computeExpiresAtMillis(now, 604_800L)
        assertEquals(now + 604_800_000L, expiresAt)
        assertEquals(0L, DesktopDiscordService.computeExpiresAtMillis(now, 0L))

        assertFalse(DesktopDiscordService.shouldRefreshProactively(now, expiresAt))
        assertTrue(
            DesktopDiscordService.shouldRefreshProactively(
                expiresAt - 23L * 60L * 60L * 1000L,
                expiresAt,
            ),
        )
        assertTrue(DesktopDiscordService.shouldRefreshProactively(expiresAt + 1_000L, expiresAt))
        assertFalse(DesktopDiscordService.shouldRefreshProactively(now, 0L))
    }

    @Test
    fun `formatBearerToken avoids double prefixing`() {
        assertEquals("", DesktopDiscordService.formatBearerToken("   "))
        assertEquals("Bearer abc123", DesktopDiscordService.formatBearerToken("abc123"))
        assertEquals("Bearer abc123", DesktopDiscordService.formatBearerToken("  abc123  "))
        assertEquals("Bearer abc123", DesktopDiscordService.formatBearerToken("Bearer abc123"))
        assertEquals("Bearer abc123", DesktopDiscordService.formatBearerToken("bearer   abc123 "))
    }

    @Test
    fun `DesktopPreferences persists discordTokenExpiryEpochMillis and clearDiscordSession resets all fields`() {
        val tempFile = Files.createTempFile("anitail-prefs-discord", ".json")
        val secureStore = InMemorySecureStore()
        try {
            val prefs = DesktopPreferences.createForTest(tempFile, secureStore)
            val expectedExpiry = 1_700_604_800_000L
            prefs.setDiscordToken("acc_token")
            prefs.setDiscordRefreshToken("ref_token")
            prefs.setDiscordTokenExpiryEpochMillis(expectedExpiry)
            prefs.setDiscordName("Display")
            prefs.setDiscordUsername("user")
            prefs.setDiscordAvatarUrl("https://cdn.discordapp.com/avatars/1/a.png")
            prefs.flush()

            assertEquals("acc_token", secureStore.get(SensitiveKeys.DISCORD_TOKEN))
            assertEquals("ref_token", secureStore.get(SensitiveKeys.DISCORD_REFRESH_TOKEN))

            val reloaded = DesktopPreferences.createForTest(tempFile, secureStore)
            assertEquals("acc_token", reloaded.discordToken.value)
            assertEquals("ref_token", reloaded.discordRefreshToken.value)
            assertEquals(expectedExpiry, reloaded.discordTokenExpiryEpochMillis.value)
            assertEquals("Display", reloaded.discordName.value)
            assertEquals("user", reloaded.discordUsername.value)

            reloaded.clearDiscordSession()
            reloaded.flush()

            assertEquals("", reloaded.discordToken.value)
            assertEquals("", reloaded.discordRefreshToken.value)
            assertEquals(0L, reloaded.discordTokenExpiryEpochMillis.value)
            assertEquals("", reloaded.discordName.value)
            assertEquals("", reloaded.discordUsername.value)
            assertEquals("", reloaded.discordAvatarUrl.value)
            assertEquals(null, secureStore.get(SensitiveKeys.DISCORD_TOKEN))
            assertEquals(null, secureStore.get(SensitiveKeys.DISCORD_REFRESH_TOKEN))
        } finally {
            Files.deleteIfExists(tempFile)
        }
    }

    @Test
    fun `FileBackedSecureStore persists atomically across restarts and falls back when primary cipher fails`() {
        val tempDir = Files.createTempDirectory("anitail-secure-store-test")
        val prefsFile = tempDir.resolve("prefs.json")
        val storeFile = tempDir.resolve("secure_secrets.json")
        val keyFile = tempDir.resolve("secure_master.key")
        try {
            val store = DesktopSecureStore.createFileBackedStoreForTest(
                storeFile = storeFile,
                keyFile = keyFile,
                failPrimaryCipher = true,
            )
            val prefs = DesktopPreferences.createForTest(prefsFile, store)
            prefs.setDiscordToken("fallback_acc")
            prefs.setDiscordRefreshToken("fallback_ref")
            prefs.flush()

            val reloadedStore = DesktopSecureStore.createFileBackedStoreForTest(
                storeFile = storeFile,
                keyFile = keyFile,
                failPrimaryCipher = true,
            )
            val reloadedPrefs = DesktopPreferences.createForTest(prefsFile, reloadedStore)
            assertEquals("fallback_acc", reloadedPrefs.discordToken.value)
            assertEquals("fallback_ref", reloadedPrefs.discordRefreshToken.value)
        } finally {
            Files.deleteIfExists(storeFile)
            Files.deleteIfExists(storeFile.resolveSibling("secure_secrets.json.tmp"))
            Files.deleteIfExists(keyFile)
            Files.deleteIfExists(keyFile.resolveSibling("secure_master.key.tmp"))
            Files.deleteIfExists(prefsFile)
            Files.deleteIfExists(tempDir)
        }
    }
}
