package mehiz.abdallah.progres.domain

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val STORE = "AndroidKeyStore"
private const val ALIAS = "progres_password"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val PREFIX = "v1:"
private const val IV_BYTES = 12
private const val TAG_BITS = 128

@OptIn(ExperimentalEncodingApi::class)
actual class PasswordCipher actual constructor() {

  actual fun protect(password: String): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
    return runCatching {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key())
      PREFIX + Base64.encode(cipher.iv + cipher.doFinal(password.encodeToByteArray()))
    }.getOrNull()
  }

  actual fun reveal(stored: String): String? = runCatching {
    // saved by an older version as plain Base64, which never contains a colon
    if (!stored.startsWith(PREFIX)) return@runCatching Base64.decode(stored).decodeToString()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return@runCatching null
    val bytes = Base64.decode(stored.removePrefix(PREFIX))
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
    cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
  }.getOrNull()

  @Suppress("NewApi") // both callers check the version
  private fun key(): SecretKey {
    val store = KeyStore.getInstance(STORE).apply { load(null) }
    (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
    generator.init(
      KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .build(),
    )
    return generator.generateKey()
  }
}
