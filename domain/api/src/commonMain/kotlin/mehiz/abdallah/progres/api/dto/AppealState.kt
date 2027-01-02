package mehiz.abdallah.progres.api.dto

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** The server's type for "appeal requested" is not documented, so anything that isn't empty or false counts. */
private fun JsonElement?.isSet() = when (this) {
  null, JsonNull -> false
  is JsonPrimitive -> content != "false" && content != "0" && content.isNotBlank()
  else -> true
}

val ExamGradeDto.appealRequested: Boolean get() = recoursDemande.isSet()

val CCGradeDto.appealRequested: Boolean get() = recoursDemande.isSet()
