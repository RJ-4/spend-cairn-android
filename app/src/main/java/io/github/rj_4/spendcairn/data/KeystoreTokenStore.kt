package io.github.rj_4.spendcairn.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** The phone's own key storage. A key in it cannot be copied off the phone. */
private const val KEYSTORE = "AndroidKeyStore"

/** Name of the key in the key storage. */
private const val KEY_ALIAS = "session-token"

/** Name of the file with the encrypted token. */
private const val TOKEN_FILE = "session-token"

/**
 * Builds the token store of the app. The key stays in the phone's key storage, and the file is in
 * the folder that Android never backs up or moves to another phone.
 *
 * Throws no exceptions.
 *
 * @param context any context of the app.
 * @return the store.
 */
fun keystoreTokenStore(context: Context): TokenStore =
    EncryptedTokenStore(File(context.noBackupFilesDir, TOKEN_FILE), ::keystoreKey)

/**
 * Gets the key that encrypts the token, and creates it the first time.
 *
 * @return the key.
 * @throws java.security.GeneralSecurityException if the key storage cannot give or create it.
 * @throws java.security.ProviderException if the key storage fails.
 * @throws java.io.IOException if the key storage cannot be opened.
 */
private fun keystoreKey(): SecretKey {
    val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
    (store.getKey(KEY_ALIAS, null) as SecretKey?)?.let { return it }
    val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
    generator.init(
        KeyGenParameterSpec.Builder(KEY_ALIAS, purposes)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build(),
    )
    return generator.generateKey()
}
