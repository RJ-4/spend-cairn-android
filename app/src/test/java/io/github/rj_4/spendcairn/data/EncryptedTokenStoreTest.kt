package io.github.rj_4.spendcairn.data

import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests the encrypted token file with a key from this computer. The instrumented test checks the
 * phone's key storage and the folder.
 */
class EncryptedTokenStoreTest {
    /** A folder that is deleted after each test. */
    @get:Rule
    val folder = TemporaryFolder()

    private val key = newKey()
    private val file by lazy { File(folder.root, "session-token") }

    /**
     * Makes a new AES key.
     *
     * Throws no exceptions.
     *
     * @return the key.
     */
    private fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    /**
     * Builds the store under test.
     *
     * Throws no exceptions.
     *
     * @param secret the key of the store.
     * @return the store.
     */
    private fun store(secret: SecretKey = key) = EncryptedTokenStore(file) { secret }

    /**
     * Checks that the file does not hold the token, and that it can be read back.
     *
     * @throws AssertionError if the token is stored as plain text or lost.
     */
    @Test
    fun `APP-4 the file does not contain the token`() {
        store().write("made-up-token")

        assertFalse(file.readBytes().decodeToString().contains("made-up-token"))
        assertEquals("made-up-token", store().read())
    }

    /**
     * Checks that the same token does not give the same bytes twice.
     *
     * @throws AssertionError if the initialization vector is used again.
     */
    @Test
    fun `APP-4 each write uses a new initialization vector`() {
        store().write("made-up-token")
        val first = file.readBytes().toList()
        store().write("made-up-token")

        assertFalse(first == file.readBytes().toList())
    }

    /**
     * Checks that without a file there is no token, and that the key is not asked for.
     *
     * @throws AssertionError if something is read, or the key is asked for.
     */
    @Test
    fun `without a file there is no token and no key is needed`() {
        val store = EncryptedTokenStore(file) { throw AssertionError("The key was asked for") }

        assertNull(store.read())
    }

    /**
     * Checks that a changed, cut or foreign file gives no token instead of failing.
     *
     * @throws AssertionError if such a file gives a token.
     */
    @Test
    fun `a file that cannot be decrypted gives no token`() {
        store().write("made-up-token")
        assertNull(store(newKey()).read())

        val bytes = file.readBytes()
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        file.writeBytes(bytes)
        assertNull(store().read())

        file.writeBytes(ByteArray(5))
        assertNull(store().read())
    }

    /**
     * Checks that clearing deletes the file, also twice.
     *
     * @throws AssertionError if the file stays.
     */
    @Test
    fun `AUTH-6 clearing deletes the file`() {
        store().write("made-up-token")

        store().clear()
        store().clear()

        assertFalse(file.exists())
        assertNull(store().read())
    }
}
