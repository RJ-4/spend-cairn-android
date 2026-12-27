package io.github.rj_4.spendcairn.data

import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the session token between starts of the app.
 */
interface TokenStore {
    /**
     * Reads the stored token.
     *
     * Throws no exceptions.
     *
     * @return the token, or `null` if none is stored or it cannot be read.
     */
    fun read(): String?

    /**
     * Stores a token in place of any earlier one.
     *
     * @param token the token.
     * @throws java.io.IOException if it cannot be written.
     * @throws java.security.GeneralSecurityException if it cannot be encrypted.
     * @throws java.security.ProviderException if the phone's key storage fails.
     */
    fun write(token: String)

    /**
     * Deletes the stored token. Nothing happens if there is none.
     *
     * Throws no exceptions.
     */
    fun clear()
}

/** Name of the encryption: AES in GCM mode, which also notices a changed file. */
private const val TRANSFORMATION = "AES/GCM/NoPadding"

/** Bytes of the initialization vector at the start of the file. */
private const val IV_BYTES = 12

/** Bits of the value that shows whether the file was changed. */
private const val TAG_BITS = 128

/**
 * Stores the token encrypted in a file: the initialization vector, then the encrypted token.
 *
 * @property file where the bytes go. It must be a place that backups leave out.
 * @property key gives the encryption key. It is asked for only when there is something to do.
 */
class EncryptedTokenStore(private val file: File, private val key: () -> SecretKey) : TokenStore {
    /**
     * Reads and decrypts the token.
     *
     * Throws no exceptions.
     *
     * @return the token, or `null` if there is no file, or it was changed, or the key is gone. The
     *   user then logs in again.
     */
    @Synchronized
    override fun read(): String? = try {
        val bytes = file.readBytes()
        if (bytes.size <= IV_BYTES) {
            null
        } else {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
        }
    } catch (_: IOException) {
        null
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: ProviderException) {
        null
    }

    /**
     * Encrypts the token with a new initialization vector and writes it.
     *
     * @param token the token.
     * @throws java.io.IOException if the file cannot be written.
     * @throws java.security.GeneralSecurityException if the token cannot be encrypted.
     * @throws java.security.ProviderException if the phone's key storage fails.
     */
    @Synchronized
    override fun write(token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        file.writeBytes(cipher.iv + cipher.doFinal(token.encodeToByteArray()))
    }

    /**
     * Deletes the file.
     *
     * Throws no exceptions.
     */
    @Synchronized
    override fun clear() {
        file.delete()
    }
}
