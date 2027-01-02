package ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import presentation.pressScale
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun Panel(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f)),
    shadowElevation = 1.dp,
    modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressScale(interaction) else Modifier),
  ) {
    Column(
      Modifier.then(
        if (onClick != null) {
          Modifier.clickable(interaction, LocalIndication.current, onClick = onClick)
        } else {
          Modifier
        },
      ).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      content = content,
    )
  }
}

@Composable
fun SquareButton(onClick: () -> Unit, content: @Composable () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    shadowElevation = 1.dp,
    modifier = Modifier.size(46.dp),
  ) {
    Box(contentAlignment = Alignment.Center) { content() }
  }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
  Text(
    text,
    color = MaterialTheme.colorScheme.onPrimaryContainer,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.Bold,
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.primaryContainer)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(horizontal = 12.dp, vertical = 6.dp),
  )
}

/** Row of choices where a highlight glides to the selected one. */
@Composable
fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
  BoxWithConstraints(
    modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerHighest)
      .padding(4.dp),
  ) {
    val width = maxWidth / labels.size
    val position by animateDpAsState(
      width * selected.coerceAtLeast(0),
      spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow),
    )
    if (selected >= 0) {
      Box(Modifier.matchParentSize()) {
        Box(
          Modifier.offset(x = position).width(width).fillMaxHeight().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        )
      }
    }
    Row(Modifier.fillMaxWidth()) {
      labels.forEachIndexed { index, label ->
        val color by animateColorAsState(
          if (index == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          label,
          textAlign = TextAlign.Center,
          maxLines = 1,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = color,
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSelect(index) }
            .padding(vertical = 12.dp, horizontal = 2.dp),
        )
      }
    }
  }
}

@Composable
fun Tile(icon: ImageVector, label: String, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
  Panel(modifier, onClick) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
      IconBox(icon, accent)
      Text(
        label,
        maxLines = 1,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}

@Composable
fun SectionTitle(title: String, action: String? = null, onAction: () -> Unit = {}) {
  Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
    if (action != null) {
      Text(
        action,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clickable(onClick = onAction),
      )
    }
  }
}

@Composable
fun ChoicePills(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    labels.forEachIndexed { index, label ->
      val active = index == selected
      Surface(
        onClick = { onSelect(index) },
        shape = RoundedCornerShape(18.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (active) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.weight(1f),
      ) {
        Text(
          label,
          textAlign = TextAlign.Center,
          maxLines = 1,
          fontWeight = FontWeight.Bold,
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      }
    }
  }
}

/** An icon on a soft tint of its own colour. */
@Composable
fun IconBox(icon: ImageVector, accent: Color) {
  Box(
    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = .14f)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, null, tint = accent)
  }
}

val Mint = Color(0xFF0B8A63)
val Sky = Color(0xFF0E83A8)
val Lavender = Color(0xFF6D5BD0)
val Amber = Color(0xFFC2700C)
