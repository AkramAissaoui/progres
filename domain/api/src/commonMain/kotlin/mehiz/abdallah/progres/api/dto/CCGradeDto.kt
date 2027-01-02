package mehiz.abdallah.progres.api.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class CCGradeDto(
  val absent: Boolean? = null,
  val apCode: String,
  val autorisationDemandeRecours: Boolean,
  val dateDebutDepotRecours: String? = null,
  val dateLimiteDepotRecours: String? = null,
  val id: Long,
  val llPeriode: String,
  val llPeriodeAr: String,
  val note: Double? = null,
  val observation: String? = null,
  val rattachementMcMcLibelleAr: String,
  val rattachementMcMcLibelleFr: String,
  // only read when an appeal is sent
  val recoursDemande: JsonElement? = null,
  val rattachementMcId: Long? = null,
)
