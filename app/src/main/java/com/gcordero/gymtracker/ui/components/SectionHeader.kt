package com.gcordero.gymtracker.ui.components

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.ui.theme.GymType
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextSecondary

// Header de sección con el motivo de marca repetido: un dash rotado con
// degradado indigo→cian antes del título, tal como en
// design-system/explorations/home-redesign-icon-exploration.html (tag 10).
@Composable
fun SectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 16.dp, height = 2.dp)
                .rotate(-12f)
                .clip(RoundedCornerShape(1.dp))
                .background(Brush.horizontalGradient(listOf(Primary, Secondary)))
        )
        Spacer(Modifier.width(8.dp))
        // Título con prioridad y ambos en una línea: con fuente grande el subtítulo se partía
        // en dos renglones y se montaba sobre el título.
        Text(
            title, style = GymType.overline, color = TextSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
