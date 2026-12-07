package com.anitail.desktop.security

import com.sun.jna.platform.win32.Crypt32Util
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.security.SecureRandom
import java.util.Base64
import java.util.Comparator
import java.util.EnumSet
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

interface SecureSecretsStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
    fun clearAll()
}

object DesktopSecureStore {
    val instance: SecureSecretsStore by lazy {
        FileBackedSecureStore(
            cipher = selectCipher(),
            storeFile = DesktopPaths.appDataDir().resolve("secure_secrets.json"),
        )
    }

    private fun selectCipher(): SecretCipher {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val aesFallback = AesFileCipher(DesktopPaths.appDataDir().resolve("secure_master.key"))
        return if (osName.contains("win")) {
            FallbackSecretCipher(primary = DpapiCipher, fallback = aesFallback)
        } else {
            aesFallback
        }
    }

    internal fun createFileBackedStoreForTest(
        storeFile: Path,
        keyFile: Path,
        failPrimaryCipher: Boolean = false,
    ): SecureSecretsStore {
        val aes = AesFileCipher(keyFile)
        val cipher: SecretCipher = if (failPrimaryCipher) {
            FallbackSecretCipher(primary = FailingCipher, fallback = aes)
        } else {
            aes
        }
        return FileBackedSecureStore(cipher = cipher, storeFile = storeFile)
    }
}

object DesktopAppDataCleaner {
    private const val DOWNLOADS_METADATA_FILE = "downloads.json"

    suspend fun clearAppDataPreservingDownloads() = withContext(Dispatchers.IO) {
        val appDataDir = DesktopPaths.appDataDir()
        if (!Files.exists(appDataDir)) return@withContext

        Files.newDirectoryStream(appDataDir).use { entries ->
            for (entry in entries) {
                if (entry.fileName.toString() == DOWNLOADS_METADATA_FILE) {
                    continue
                }
                deleteRecursively(entry)
            }
        }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { walk ->
            walk.sorted(Comparator.reverseOrder()).forEach { target ->
                Files.deleteIfExists(target)
            }
        }
    }
}

private class FileBackedSecureStore(
    private val cipher: SecretCipher,
    private val storeFile: Path,
) : SecureSecretsStore {
    private val lock = Any()
    private val encoder = Base64.getEncoder()
    private val decoder = Base64.getDecoder()
    private var cachedEntries: MutableMap<String, String>? = null
    private val decryptedCache = mutableMapOf<String, String>()

    override fun get(key: String): String? = synchronized(lock) {
        decryptedCache[key]?.let { return@synchronized it }
        val entries = readEntriesLocked()
        val encoded = entries[key] ?: return@synchronized null
        val encrypted = runCatching { decoder.decode(encoded) }.getOrNull() ?: return@synchronized null
        val decrypted = runCatching { cipher.decrypt(encrypted) }.getOrNull() ?: run {
            entries.remove(key)
            writeEntriesLocked(entries)
            return@synchronized null
        }
        decrypted.toString(StandardCharsets.UTF_8).also { decryptedCache[key] = it }
    }

    override fun put(key: String, value: String) = synchronized(lock) {
        val entries = readEntriesLocked()
        if (value.isEmpty()) {
            val hadEntry = entries.remove(key) != null
            decryptedCache.remove(key)
            if (hadEntry) {
                writeEntriesLocked(entries)
            }
            return@synchronized
        }
        if (decryptedCache[key] == value && entries.containsKey(key)) {
            return@synchronized
        }
        val encrypted = cipher.encrypt(value.toByteArray(StandardCharsets.UTF_8))
        entries[key] = encoder.encodeToString(encrypted)
        decryptedCache[key] = value
        writeEntriesLocked(entries)
    }

    override fun remove(key: String) = synchronized(lock) {
        val entries = readEntriesLocked()
        val removedEntry = entries.remove(key) != null
        decryptedCache.remove(key)
        if (removedEntry) {
            writeEntriesLocked(entries)
        }
    }

    override fun clearAll() = synchronized(lock) {
        cachedEntries = mutableMapOf()
        decryptedCache.clear()
        if (Files.exists(storeFile)) {
            Files.delete(storeFile)
        }
    }

    private fun readEntriesLocked(): MutableMap<String, String> {
        cachedEntries?.let { return it }
        val loaded = mutableMapOf<String, String>()
        if (Files.exists(storeFile)) {
            val raw = runCatching { Files.readString(storeFile, StandardCharsets.UTF_8) }.getOrDefault("")
            if (raw.isNotBlank()) {
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (json != null) {
                    val iterator = json.keys()
                    while (iterator.hasNext()) {
                        val key = iterator.next()
                        loaded[key] = json.optString(key, "")
                    }
                }
            }
        }
        cachedEntries = loaded
        return loaded
    }

    private fun writeEntriesLocked(entries: Map<String, String>) {
        ensureParentDirectory(storeFile)
        if (entries.isEmpty()) {
            if (Files.exists(storeFile)) {
                Files.delete(storeFile)
            }
            return
        }
        val isNewFile = !Files.exists(storeFile)
        val json = JSONObject()
        entries.forEach { (key, value) -> json.put(key, value) }
        val tempFile = storeFile.resolveSibling("${storeFile.fileName}.tmp")
        Files.writeString(tempFile, json.toString(2), StandardCharsets.UTF_8)
        moveAtomically(tempFile, storeFile)
        if (isNewFile) {
            setOwnerOnlyPermissions(storeFile)
        }
    }
}

private interface SecretCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(cipherText: ByteArray): ByteArray
}

private class FallbackSecretCipher(
    private val primary: SecretCipher,
    private val fallback: SecretCipher,
) : SecretCipher {
    override fun encrypt(plain: ByteArray): ByteArray =
        try {
            primary.encrypt(plain)
        } catch (err: Exception) {
            println("[DesktopSecureStore] Primary cipher encrypt failed (${err.message}), falling back")
            fallback.encrypt(plain)
        }

    override fun decrypt(cipherText: ByteArray): ByteArray =
        try {
            primary.decrypt(cipherText)
        } catch (_: Exception) {
            fallback.decrypt(cipherText)
        }
}

private object FailingCipher : SecretCipher {
    override fun encrypt(plain: ByteArray): ByteArray = error("Simulated primary cipher failure")

    override fun decrypt(cipherText: ByteArray): ByteArray = error("Simulated primary cipher failure")
}

private object DpapiCipher : SecretCipher {
    override fun encrypt(plain: ByteArray): ByteArray = Crypt32Util.cryptProtectData(plain)

    override fun decrypt(cipherText: ByteArray): ByteArray = Crypt32Util.cryptUnprotectData(cipherText)
}

private class AesFileCipher(
    private val keyFile: Path,
) : SecretCipher {
    private val secureRandom = SecureRandom()
    private val key: ByteArray by lazy { loadOrCreateKey() }

    override fun encrypt(plain: ByteArray): ByteArray {
        val iv = ByteArray(12)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain)
        return iv + encrypted
    }

    override fun decrypt(cipherText: ByteArray): ByteArray {
        require(cipherText.size > 12) { "Invalid cipher payload" }
        val iv = cipherText.copyOfRange(0, 12)
        val payload = cipherText.copyOfRange(12, cipherText.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(payload)
    }

    private fun loadOrCreateKey(): ByteArray {
        ensureParentDirectory(keyFile)
        if (Files.exists(keyFile)) {
            val existing = Files.readAllBytes(keyFile)
            if (existing.size == 32) {
                return existing
            }
        }

        val newKey = ByteArray(32)
        secureRandom.nextBytes(newKey)
        val tempFile = keyFile.resolveSibling("${keyFile.fileName}.tmp")
        Files.write(tempFile, newKey)
        moveAtomically(tempFile, keyFile)
        setOwnerOnlyPermissions(keyFile)
        return newKey
    }
}

private fun moveAtomically(source: Path, target: Path) {
    runCatching {
        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }.getOrElse {
        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
    }
}

private fun ensureParentDirectory(path: Path) {
    val parent = path.parent ?: return
    if (!Files.exists(parent)) {
        Files.createDirectories(parent)
    }
}

private val supportsPosixPermissions: Boolean by lazy {
    runCatching {
        FileSystems.getDefault().supportedFileAttributeViews().contains("posix")
    }.getOrDefault(false)
}

private fun setOwnerOnlyPermissions(path: Path) {
    runCatching {
        val file = path.toFile()
        file.setReadable(false, false)
        file.setWritable(false, false)
        file.setExecutable(false, false)
        file.setReadable(true, true)
        file.setWritable(true, true)
    }
    if (supportsPosixPermissions) {
        runCatching {
            Files.setPosixFilePermissions(
                path,
                EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }
    }
}
