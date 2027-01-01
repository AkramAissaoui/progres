package mehiz.abdallah.progres.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mehiz.abdallah.progres.api.ProgresApi
import mehiz.abdallah.progres.data.daos.IndividualInfoDao
import mehiz.abdallah.progres.data.daos.StudentCardDao
import mehiz.abdallah.progres.domain.models.IndividualInfoModel
import mehiz.abdallah.progres.domain.models.StudentCardModel
import mehiz.abdallah.progres.domain.models.toModel
import mehiz.abdallah.progres.domain.models.toTable
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class StudentCardUseCase(
  private val api: ProgresApi,
  private val studentCardDao: StudentCardDao,
  private val individualInfoDao: IndividualInfoDao,
  private val userAuthUseCase: UserAuthUseCase,
) {
  val photoReport get() = api.photoReport
  val lastResponseMs get() = api.lastResponseMs

  private var photoRetried = false
  private val cardsLock = Mutex()
  private var cardsFetched: TimeMark? = null

  suspend fun getLatestStudentPhoto(refresh: Boolean): ByteArray? {
    return getLatestStudentCard(refresh).photo
  }

  @OptIn(ExperimentalUuidApi::class)
  suspend fun getAllStudentCards(refresh: Boolean): List<StudentCardModel> = if (!refresh) {
    loadStudentCards(false)
  } else {
    // one refresh asks for the cards many times: download them only once
    cardsLock.withLock {
      val recent = cardsFetched?.let { it.elapsedNow() < 30.seconds } == true
      loadStudentCards(!recent).also { if (!recent) cardsFetched = TimeSource.Monotonic.markNow() }
    }
  }

  @OptIn(ExperimentalUuidApi::class)
  private suspend fun loadStudentCards(refresh: Boolean): List<StudentCardModel> {
    studentCardDao.getAllStudentCards().let {
      val individual = getIndividualInfo(false)
      if (it.isNotEmpty() && !refresh) {
        return it.map { it.toModel(individual.photo) }
      }
    }
    val token = userAuthUseCase.getToken()
    val auth = userAuthUseCase.getFullUserAuth()
    val individual = getIndividualInfo(refresh)
    val establishmentLogo = api.getEstablishmentLogo(auth.establishmentId, token)
    val cards = api.getStudentCards(auth.uuid, token).map { card ->
      card.toTable(api.getTransportState(auth.uuid, card.id, token)?.transportPayed == true, establishmentLogo)
    }
    if (refresh) studentCardDao.deleteAllCards()
    return cards.map {
      studentCardDao.insert(it)
      it.toModel(
        photo = individual.photo,
      )
    }
  }

  suspend fun getLatestStudentCard(refresh: Boolean): StudentCardModel {
    return if (refresh) {
      getAllStudentCards(true).maxBy { it.id }
    } else {
      studentCardDao.getLatestStudentCard()?.let {
        val individualInfo = getIndividualInfo(false)
        it.toModel(individualInfo.photo)
      } ?: getAllStudentCards(false).maxBy { it.id }
    }
  }

  @OptIn(ExperimentalUuidApi::class)
  suspend fun getIndividualInfo(refresh: Boolean): IndividualInfoModel {
    individualInfoDao.getIndividualInfo()?.let {
      if (!refresh) {
        // a photo that failed to download must not stay missing
        // retried once per run, so a missing photo doesn't slow every screen
        if (it.photo != null || photoRetried) return it.toModel()
        photoRetried = true
        val photo = runCatching {
          api.getStudentPhoto(uuid = Uuid.parse(it.uuid), token = userAuthUseCase.getToken())
        }.getOrNull() ?: return it.toModel()
        return it.copy(photo = photo).also { updated -> individualInfoDao.insert(updated) }.toModel()
      }
    }
    val uuid = userAuthUseCase.getUuid()
    val token = userAuthUseCase.getToken()
    val info = api.getIndividualInfo(uuid, token)
    // a failed photo download must not block the rest of the card, nor erase a saved photo
    val photo = runCatching { api.getStudentPhoto(uuid = uuid, token = token) }.getOrNull()
      ?: individualInfoDao.getIndividualInfo()?.photo
    if (refresh) individualInfoDao.deleteAllIndividualInfo()
    return info.let { dto ->
      dto.toTable(
        photo,
        uuid = uuid.toString(),
      ).also { individualInfoDao.insert(it) }
    }.toModel()
  }
}
