package com.example.inputmonitor.data.security

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Result of attempting to change the user's 6-digit lock PIN.
 */
sealed class ChangePinResult {
    object Success : ChangePinResult()
    object IncorrectCurrentPin : ChangePinResult()
    object InvalidPinFormat : ChangePinResult()
    object PinMismatch : ChangePinResult()
    object StorageError : ChangePinResult()
}

/**
 * Abstraction for one-way salted PIN verification and atomic PIN updates.
 * Implementations must never store or return the plaintext PIN.
 */
interface PinRepository {
    fun hasPin(): Boolean
    fun verifyPin(pin: String): Boolean
    fun changePin(currentPin: String, newPin: String, confirmPin: String): ChangePinResult
}

/**
 * Persistence abstraction for the serialized PIN verifier string.
 */
interface PinVerifierStore {
    fun read(): String?
    fun write(serializedVerifier: String)
}

class FilePinVerifierStore(private val file: File) : PinVerifierStore {
    override fun read(): String? {
        if (!file.exists()) return null
        return file.readText(Charsets.UTF_8).trim().ifEmpty { null }
    }

    override fun write(serializedVerifier: String) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(parent, "${file.name}.tmp")
        tempFile.writeText(serializedVerifier, Charsets.UTF_8)
        if (!tempFile.renameTo(file)) {
            file.writeText(serializedVerifier, Charsets.UTF_8)
            tempFile.delete()
        }
    }
}

/**
 * PBKDF2-HMAC-SHA256 salted PIN repository with one-time migration from the
 * legacy initial PIN when no persisted verifier exists yet.
 */
class Pbkdf2PinRepository(
    private val store: PinVerifierStore,
    private val random: SecureRandom = SecureRandom(),
    private val iterations: Int = DEFAULT_ITERATIONS
) : PinRepository {

    constructor(context: Context) : this(
        store = FilePinVerifierStore(File(context.filesDir, VERIFIER_FILE_NAME))
    )

    companion object {
        private const val VERIFIER_FILE_NAME = "pin_verifier.dat"
        private const val LEGACY_INITIAL_PIN = "123456"
        private const val PIN_LENGTH = 6
        private const val SALT_BYTES = 16
        private const val HASH_BITS = 256
        private const val DEFAULT_ITERATIONS = 120_000
        private const val FORMAT_VERSION = "v1"
        private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    }

    private val lock = Any()

    override fun hasPin(): Boolean = synchronized(lock) {
        ensureInitialized()
        parseVerifier(store.read()) != null
    }

    override fun verifyPin(pin: String): Boolean = synchronized(lock) {
        if (!isValidPinFormat(pin)) return@synchronized false
        ensureInitialized()
        val parsed = parseVerifier(store.read()) ?: return@synchronized false
        val derived = deriveHash(pin.toCharArray(), parsed.salt, parsed.iterations)
        try {
            MessageDigest.isEqual(derived, parsed.hash)
        } finally {
            derived.fill(0)
        }
    }

    override fun changePin(
        currentPin: String,
        newPin: String,
        confirmPin: String
    ): ChangePinResult = synchronized(lock) {
        if (!isValidPinFormat(newPin) || !isValidPinFormat(confirmPin)) {
            return@synchronized ChangePinResult.InvalidPinFormat
        }
        if (newPin != confirmPin) {
            return@synchronized ChangePinResult.PinMismatch
        }
        ensureInitialized()
        val parsed = parseVerifier(store.read()) ?: return@synchronized ChangePinResult.StorageError
        val currentDerived = deriveHash(currentPin.toCharArray(), parsed.salt, parsed.iterations)
        val currentMatches = try {
            isValidPinFormat(currentPin) && MessageDigest.isEqual(currentDerived, parsed.hash)
        } finally {
            currentDerived.fill(0)
        }
        if (!currentMatches) {
            return@synchronized ChangePinResult.IncorrectCurrentPin
        }

        return@synchronized try {
            val serialized = createSerializedVerifier(newPin)
            store.write(serialized)
            ChangePinResult.Success
        } catch (_: Throwable) {
            ChangePinResult.StorageError
        }
    }

    private fun ensureInitialized() {
        if (store.read() == null) {
            val serialized = createSerializedVerifier(LEGACY_INITIAL_PIN)
            store.write(serialized)
        }
    }

    private fun createSerializedVerifier(pin: String): String {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val hash = deriveHash(pin.toCharArray(), salt, iterations)
        return try {
            val encoder = Base64.getEncoder()
            "$FORMAT_VERSION:$iterations:${encoder.encodeToString(salt)}:${encoder.encodeToString(hash)}"
        } finally {
            hash.fill(0)
        }
    }

    private fun deriveHash(pinChars: CharArray, salt: ByteArray, iterCount: Int): ByteArray {
        val spec = PBEKeySpec(pinChars, salt, iterCount, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            pinChars.fill('\u0000')
        }
    }

    private fun parseVerifier(raw: String?): ParsedVerifier? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(':')
        if (parts.size != 4 || parts[0] != FORMAT_VERSION) return null
        val iter = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
        return try {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(parts[2])
            val hash = decoder.decode(parts[3])
            if (salt.isEmpty() || hash.isEmpty()) null else ParsedVerifier(iter, salt, hash)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    private data class ParsedVerifier(
        val iterations: Int,
        val salt: ByteArray,
        val hash: ByteArray
    )
}
