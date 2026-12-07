package com.anitail.desktop.auth

import com.anitail.desktop.security.DesktopSecureStore
import com.anitail.desktop.security.SecureSecretsStore
import com.anitail.desktop.security.SensitiveKeys
import com.anitail.desktop.storage.DesktopPreferences
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopDiscordTokenRefreshTest {
    private class InMemorySecureStore(
        initialEntries: Map<String, String> = emptyMap(),
    ) : SecureSecretsStore {
        private val map = ConcurrentHashMap(initialEntries)
        @Volatile var failWrites: Boolean = false

        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) {
            if (failWrites) throw IOException("Simulated write failure")
            map[key] = value
        }

        override fun remove(key: String) {
            if (failWrites) throw IOException("Simulated remove failure")
            map.remove(key)
        }

        override fun clearAll() {
            map.clear()
        }

        fun snapshot(): InMemorySecureStore = InMemorySecureStore(map)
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

            val reloadedStore = secureStore.snapshot()
            val reloaded = DesktopPreferences.createForTest(tempFile, reloadedStore)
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
            assertEquals(null, reloadedStore.get(SensitiveKeys.DISCORD_TOKEN))
            assertEquals(null, reloadedStore.get(SensitiveKeys.DISCORD_REFRESH_TOKEN))
        } finally {
            Files.deleteIfExists(tempFile)
        }
    }

    @Test
    fun `FileBackedSecureStore persists atomically across restarts without leftover temp files`() {
        val tempDir = Files.createTempDirectory("anitail-secure-store-test")
        val prefsFile = tempDir.resolve("prefs.json")
        val storeFile = tempDir.resolve("secure_secrets.json")
        val keyFile = tempDir.resolve("secure_master.key")
        try {
            val store = DesktopSecureStore.createFileBackedStoreForTest(
                storeFile = storeFile,
                keyFile = keyFile,
            )
            val prefs = DesktopPreferences.createForTest(prefsFile, store)
            prefs.setDiscordToken("fallback_acc")
            prefs.setDiscordRefreshToken("fallback_ref")
            prefs.flush()

            assertFalse(Files.exists(storeFile.resolveSibling("secure_secrets.json.tmp")))
            assertFalse(Files.exists(keyFile.resolveSibling("secure_master.key.tmp")))

            val reloadedStore = DesktopSecureStore.createFileBackedStoreForTest(
                storeFile = storeFile,
                keyFile = keyFile,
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

    @Test
    fun `corrupt preferences json does not erase existing secrets on load and flush`() {
        val tempFile = Files.createTempFile("anitail-prefs-corrupt", ".json")
        val secureStore = InMemorySecureStore(
            mapOf(
                SensitiveKeys.DISCORD_TOKEN to "saved_discord_token",
                SensitiveKeys.DISCORD_REFRESH_TOKEN to "saved_discord_refresh",
                SensitiveKeys.YOUTUBE_COOKIE to "SAPISID=abc123",
            ),
        )
        try {
            Files.writeString(tempFile, "{corrupt json")
            val prefs = DesktopPreferences.createForTest(tempFile, secureStore)
            assertEquals("saved_discord_token", prefs.discordToken.value)
            assertEquals("saved_discord_refresh", prefs.discordRefreshToken.value)
            assertEquals("SAPISID=abc123", prefs.youtubeCookie.value)

            prefs.flush()

            assertEquals("saved_discord_token", secureStore.get(SensitiveKeys.DISCORD_TOKEN))
            assertEquals("saved_discord_refresh", secureStore.get(SensitiveKeys.DISCORD_REFRESH_TOKEN))
            assertEquals("SAPISID=abc123", secureStore.get(SensitiveKeys.YOUTUBE_COOKIE))
        } finally {
            Files.deleteIfExists(tempFile)
        }
    }

    @Test
    fun `flush propagates secret store write failure and retries successfully after recovery`() {
        val tempFile = Files.createTempFile("anitail-prefs-retry", ".json")
        val secureStore = InMemorySecureStore()
        try {
            val prefs = DesktopPreferences.createForTest(tempFile, secureStore)
            secureStore.failWrites = true
            prefs.setDiscordToken("retry_acc")
            prefs.setDiscordRefreshToken("retry_ref")

            assertFailsWith<IOException> {
                prefs.flush()
            }
            assertEquals(null, secureStore.get(SensitiveKeys.DISCORD_TOKEN))

            secureStore.failWrites = false
            prefs.flush()

            assertEquals("retry_acc", secureStore.get(SensitiveKeys.DISCORD_TOKEN))
            assertEquals("retry_ref", secureStore.get(SensitiveKeys.DISCORD_REFRESH_TOKEN))
        } finally {
            Files.deleteIfExists(tempFile)
        }
    }

    @Test
    fun `flush does not overwrite untouched shared secrets modified externally`() {
        val tempFile = Files.createTempFile("anitail-prefs-external-cookie", ".json")
        val secureStore = InMemorySecureStore()
        try {
            val prefs = DesktopPreferences.createForTest(tempFile, secureStore)
            secureStore.put(SensitiveKeys.YOUTUBE_COOKIE, "SAPISID=fresh_from_auth_service")

            prefs.setDiscordToken("discord_acc")
            prefs.flush()

            assertEquals("discord_acc", secureStore.get(SensitiveKeys.DISCORD_TOKEN))
            assertEquals("SAPISID=fresh_from_auth_service", secureStore.get(SensitiveKeys.YOUTUBE_COOKIE))
        } finally {
            Files.deleteIfExists(tempFile)
        }
    }

    @Test
    fun `partial legacy migration failure preserves legacy json fields`() {
        val tempFile = Files.createTempFile("anitail-prefs-legacy-partial", ".json")
        val failingRefreshStore = object : SecureSecretsStore {
            private val map = ConcurrentHashMap<String, String>()
            override fun get(key: String): String? = map[key]
            override fun put(key: String, value: String) {
                if (key == SensitiveKeys.DISCORD_REFRESH_TOKEN) {
                    throw IOException("Simulated refresh migration failure")
                }
                map[key] = value
            }

            override fun remove(key: String) {
                map.remove(key)
            }

            override fun clearAll() {
                map.clear()
            }
        }
        try {
            Files.writeString(
                tempFile,
                """{"discordToken":"legacy_acc","discordRefreshToken":"legacy_ref"}""",
            )
            DesktopPreferences.createForTest(tempFile, failingRefreshStore)
            Thread.sleep(400L)

            val afterLoadJson = Files.readString(tempFile)
            assertTrue(afterLoadJson.contains("legacy_ref"), "Legacy refresh token must remain in JSON when migration fails")
            assertEquals("legacy_acc", failingRefreshStore.get(SensitiveKeys.DISCORD_TOKEN))
        } finally {
            Files.deleteIfExists(tempFile)
        }
    }
}
