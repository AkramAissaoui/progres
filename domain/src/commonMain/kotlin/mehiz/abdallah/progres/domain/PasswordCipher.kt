package mehiz.abdallah.progres.domain

/** Encrypts the saved password with a key that never leaves the phone. */
expect class PasswordCipher() {
  /** Null when the phone cannot protect it: the password is then not saved at all. */
  fun protect(password: String): String?

  /** Null when the stored value can no longer be read. */
  fun reveal(stored: String): String?
}
