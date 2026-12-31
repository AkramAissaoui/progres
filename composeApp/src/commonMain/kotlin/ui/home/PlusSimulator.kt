package ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val shares = listOf(0.6, 0.5, 0.67, 1.0)

private fun Double.shareLabel(): String {
  val exam = (this * 100).roundToInt()
  return "$exam/${100 - exam}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorSheet(
  modules: List<SimModule>,
  onChange: (List<SimModule>) -> Unit,
  onDismiss: () -> Unit,
) {
  val arabic = isArabic()
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val average = modules.generalAverage()
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          tr("Average simulator", "Simulateur de moyenne", "محاكي الاستدراك والنجاح"),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        Pill(average?.mark() ?: "—")
      }

      val manual = modules.map { it.manualExamShare }.distinct()
      val selected = if (manual == listOf(null)) 0 else if (manual.size == 1) shares.indexOf(manual[0]) + 1 else -1
      Segments(
        listOf(tr("Auto", "Auto", "تلقائي")) + shares.map { it.shareLabel() },
        selected,
        { index -> onChange(modules.map { it.copy(manualExamShare = shares.getOrNull(index - 1)) }) },
      )

      Panel {
        Text(
          when {
            average == null -> tr("Incomplete average: fill the empty marks", "Moyenne incomplète : remplissez les notes vides", "المعدل غير مكتمل: املأ النقاط الفارغة")
            average >= 10 -> tr("Semester passed without rattrapage", "Semestre validé sans rattrapage", "ناجح في السداسي بدون استدراك")
            else -> tr("Below 10: rattrapage", "Moins de 10 : rattrapage", "أقل من 10: استدراك")
          },
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      modules.forEachIndexed { index, module ->
        fun update(changed: SimModule) = onChange(modules.toMutableList().also { it[index] = changed })
        Panel {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              (if (arabic) module.arabic else module.latin).ifEmpty { tr("Module", "Module", "مقياس") },
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
            )
            Pill(module.examShare.shareLabel(), onClick = {
              val next = shares[(shares.indexOf(module.examShare) + 1) % shares.size]
              update(module.copy(manualExamShare = next))
            })
            Pill(module.average?.mark() ?: "—")
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(tr("Exam", "Examen", "الامتحان"), module.exam, Modifier.weight(1f)) { update(module.copy(exam = it)) }
            Field("CC", module.cc, Modifier.weight(1f)) { update(module.copy(cc = it)) }
            Field("Coef", module.coefficient, Modifier.weight(.8f)) { update(module.copy(coefficient = it)) }
          }
        }
      }
      OutlinedButton(
        onClick = { onChange(modules + SimModule("", "", "1", "", "", 0.6)) },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(tr("Add a module", "Ajouter un module", "إضافة مقياس"))
      }
    }
  }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier, onValue: (String) -> Unit) {
  OutlinedTextField(
    value = value,
    onValueChange = onValue,
    label = { Text(label, maxLines = 1) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    modifier = modifier,
  )
}
