package mehiz.abdallah.progres.domain

import mehiz.abdallah.progres.api.ProgresApi
import mehiz.abdallah.progres.api.dto.appealRequested

enum class AppealOutcome { SENT, CLOSED, ALREADY_SENT, NOT_FOUND }

private class Target(val diaId: Long, val mcId: Long?, val allowed: Boolean, val requested: Boolean)

class AppealUseCase(
  private val api: ProgresApi,
  private val studentCardUseCase: StudentCardUseCase,
  private val userAuthUseCase: UserAuthUseCase,
) {
  /**
   * Looks the mark up on the server first, so that the appeal carries its current ids and is only sent
   * while the university still accepts it. Throws when the server refuses or can't be reached.
   */
  suspend fun submit(exam: Boolean, gradeId: Long, motif: Int): AppealOutcome {
    val target = find(exam, gradeId) ?: return AppealOutcome.NOT_FOUND
    val mcId = target.mcId ?: return AppealOutcome.NOT_FOUND
    if (target.requested) return AppealOutcome.ALREADY_SENT
    if (!target.allowed) return AppealOutcome.CLOSED
    api.submitAppeal(exam, target.diaId, mcId, motif, userAuthUseCase.getToken())
    return AppealOutcome.SENT
  }

  private suspend fun find(exam: Boolean, gradeId: Long): Target? {
    val cards = studentCardUseCase.getAllStudentCards(false).sortedByDescending { it.academicYearId }
    for (card in cards) {
      val token = userAuthUseCase.getToken()
      val found = if (exam) {
        api.getExamGrades(card.id, token).firstOrNull { it.id == gradeId }?.let {
          Target(card.id, it.rattachementMcId, it.autorisationDemandeRecours, it.appealRequested)
        }
      } else {
        api.getCCGrades(card.id, token).firstOrNull { it.id == gradeId }?.let {
          Target(card.id, it.rattachementMcId, it.autorisationDemandeRecours, it.appealRequested)
        }
      }
      if (found != null) return found
    }
    return null
  }
}
