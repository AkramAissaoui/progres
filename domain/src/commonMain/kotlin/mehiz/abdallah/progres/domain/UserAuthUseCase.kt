package mehiz.abdallah.progres.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format.DateTimeComponents
import mehiz.abdallah.progres.api.ProgresApi
import mehiz.abdallah.progres.data.daos.UserAuthDao
import mehiz.abdallah.progres.data.db.UserAuthTable
import mehiz.abdallah.progres.domain.models.UserAuthModel
import mehiz.abdallah.progres.domain.models.toUserAuthModel
import mehiz.abdallah.progres.domain.models.toUserAuthTable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val LOGIN_ATTEMPTS = 3
private const val RETRY_DELAY_MS = 800L

class UserAuthUseCase(
  private val api: ProgresApi,
  private val userAuthDao: UserAuthDao,
  private val cipher: PasswordCipher,
) {
  private val renewal = Mutex()

  init {
    api.renewToken = ::renewToken
  }

  private suspend fun renewToken(rejected: String): String? = renewal.withLock {
    runCatching {
      // another request may already have renewed it
      val stored = getToken()
      if (stored != rejected) return@runCatching stored
      val password = getPassword() ?: return@runCatching null
      refreshLogin(getUsername(), password)
      getToken()
    }.getOrNull()
  }

  suspend fun login(id: String, password: String): UserAuthModel {
    return apiLogin(id, password).also { userAuthDao.insert(it) }.toUserAuthModel()
  }

  private suspend fun apiLogin(id: String, password: String): UserAuthTable {
    var attempt = 1
    while (true) {
      try {
        return api.login(id, password).toUserAuthTable(cipher.protect(password))
      } catch (e: Exception) {
        if (e.message != "Connection reset" || attempt >= LOGIN_ATTEMPTS) throw e
        attempt++
        delay(RETRY_DELAY_MS)
      }
    }
  }

  fun hasAccount(): Boolean = userAuthDao.hasUser()

  /** Encrypts a password that an older version saved as plain Base64. */
  suspend fun protectStoredPassword() {
    if (!hasAccount()) return
    val user = userAuthDao.getUserAuth()
    val stored = user.password64 ?: return
    if (':' in stored) return
    val protected = cipher.reveal(stored)?.let(cipher::protect) ?: return
    userAuthDao.insert(user.copy(password64 = protected))
  }

  suspend fun getUsername(): String {
    return userAuthDao.getUsername()
  }

  suspend fun getPassword(): String? {
    return userAuthDao.getBase64EncodedPassword()?.let(cipher::reveal)
  }

  suspend fun getToken(): String {
    return userAuthDao.getToken()
  }

  @OptIn(ExperimentalUuidApi::class)
  suspend fun getUuid(): Uuid {
    return userAuthDao.getUuid()
  }

  suspend fun getFullUserAuth(): UserAuthModel {
    return userAuthDao.getUserAuth().toUserAuthModel()
  }

  suspend fun getExpirationDate(): LocalDateTime {
    return DateTimeComponents.Formats.ISO_DATE_TIME_OFFSET.parse(userAuthDao.getExpirationDate()).toLocalDateTime()
  }

  suspend fun refreshLogin(id: String, password: String) {
    val newAuth = apiLogin(id, password)
    userAuthDao.insert(newAuth)
  }

  suspend fun getEstablishmentId(): Long {
    return userAuthDao.getEstablishmentId()
  }
}
