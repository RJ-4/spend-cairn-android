package io.github.rj_4.spendcairn.data

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A made-up session token that would be easy to find in a file. */
private const val TOKEN = "made-up-session-token-0123456789"

/**
 * Tests the app's real token store, with the phone's key storage and folders.
 */
class TokenStorageTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = keystoreTokenStore(context)

    /** Deletes the token. Throws no exceptions. */
    @After
    fun clear() = store.clear()

    /**
     * Lists every file that the app holds.
     *
     * Throws no exceptions.
     *
     * @return the files.
     */
    private fun files(): Set<File> = context.dataDir.walk().filter { it.isFile }.toSet()

    /**
     * Checks that a token can be read back, also by a store made later.
     *
     * @throws AssertionError if it is lost.
     */
    @Test
    fun auth6_theTokenIsKeptBetweenStarts() {
        store.write(TOKEN)

        assertEquals(TOKEN, keystoreTokenStore(context).read())

        store.clear()
        assertNull(keystoreTokenStore(context).read())
    }

    /**
     * Checks that no file of the app holds the token as plain text.
     *
     * @throws AssertionError if one does.
     */
    @Test
    fun app4_noFileHoldsTheTokenAsPlainText() {
        store.write(TOKEN)

        val holding = files().filter { TOKEN in it.readBytes().decodeToString() }

        assertEquals(emptyList<File>(), holding)
    }

    /**
     * Checks that the stored file is in the folder that Android leaves out of cloud backups and of
     * transfer to another phone, and that no backup agent of the app could add it.
     *
     * @throws AssertionError if the token lies elsewhere.
     */
    @Test
    fun app4_theTokenFileIsLeftOutOfBackups() {
        store.clear()
        val before = files()

        store.write(TOKEN)
        val written = files() - before

        assertTrue("nothing was written", written.isNotEmpty())
        val excluded = context.noBackupFilesDir.canonicalPath + File.separator
        for (file in written) {
            assertTrue(file.path, file.canonicalPath.startsWith(excluded))
        }
        assertFalse(excluded.startsWith(context.filesDir.canonicalPath + File.separator))
        assertNull(context.applicationInfo.backupAgentName)
    }
}
