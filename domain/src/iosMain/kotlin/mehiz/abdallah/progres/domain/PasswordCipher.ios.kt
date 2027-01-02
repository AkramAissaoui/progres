package mehiz.abdallah.progres.domain

/** iOS is not built yet. Until it has a Keychain version, no password is saved there. */
actual class PasswordCipher actual constructor() {
  actual fun protect(password: String): String? = null

  actual fun reveal(stored: String): String? = null
}
