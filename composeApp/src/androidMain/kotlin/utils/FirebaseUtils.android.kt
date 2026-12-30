package utils

// Reporting is disabled in this copy: nothing is sent to any third party.
actual object FirebaseUtils {
  actual fun reportException(throwable: Throwable) {
    throwable.printStackTrace()
  }
}
