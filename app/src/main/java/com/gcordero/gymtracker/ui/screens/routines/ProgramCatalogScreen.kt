package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Lista completa de programas curados (roadmap §16.4 paso 3) — destino del "Ver todos" desde
 * Explorar, no el destino primario (rediseno-rutinas.md §3): el wizard sigue siendo el camino
 * recomendado, esto es para quien prefiere mirar todo antes de decidir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramCatalogScreen(
    onBack: () -> Unit,
    onProgramClick: (String) -> Unit,
    viewModel: ProgramTemplateViewModel = viewModel()
) {
    val templates by viewModel.templates.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    val sorted = remember(templates) {
        templates.sortedWith(compareBy({ it.levelEnum.ordinal }, { it.daysPerWeek }))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Programas", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 17.sp)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = TextSecondary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Background
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Primary)
                sorted.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Todavía no hay programas disponibles", color = TextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(sorted, key = { it.id }) { template ->
                            ProgramCard(template = template, onClick = { onProgramClick(template.id) })
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de programa. Arriba, el "retrato" del programa (color del objetivo + cuerpo con los
 * músculos que más trabaja); abajo, nombre y lo que decide si te sirve: días, equipo y ritmo
 * semanal. [compact] es la del carrusel de Explorar (ancho fijo): sin subtítulo ni semana.
 */
@Composable
fun ProgramCard(template: ProgramTemplate, onClick: () -> Unit, compact: Boolean = false) {
    val palette = goalPalette(template.goalEnum)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Mínimo, no fijo: con alto fijo un título de 2 líneas ("Primera vez en el gym
            // (Máquinas)") o la fuente del sistema agrandada recortaban las etiquetas de abajo.
            .then(if (compact) Modifier.heightIn(min = COMPACT_CARD_HEIGHT) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        ProgramArt(
            template = template,
            modifier = Modifier.fillMaxWidth().height(if (compact) 104.dp else 128.dp),
            figureHeight = if (compact) 84.dp else 104.dp
        ) {
            Column(
                Modifier.align(Alignment.TopStart).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallTag(ProgramLabels.goal(template.goalEnum), color = palette.accent)
                SmallTag(ProgramLabels.level(template.levelEnum), color = TextSecondary)
            }
        }
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                template.name,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 15.sp else 17.sp,
                color = TextPrimary,
                maxLines = 2,
                lineHeight = if (compact) 19.sp else 21.sp,
                overflow = TextOverflow.Ellipsis
            )
            // En el carrusel el subtítulo salía truncado y repetía la línea de meta: sólo en catálogo.
            if (!compact && template.subtitle.isNotEmpty()) {
                Text(template.subtitle, fontSize = 13.sp, color = TextSecondary, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (compact) {
                        "${template.daysPerWeek} días · ${ProgramLabels.equipmentProfile(template.equipmentProfileEnum)}"
                    } else {
                        "${template.daysPerWeek} días · ${ProgramLabels.duration(template.durationWeeks)} · ${ProgramLabels.equipmentProfile(template.equipmentProfileEnum)}"
                    },
                    fontSize = 12.sp,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!compact) {
                    Spacer(Modifier.width(8.dp))
                    WeekStrip(template.daysPerWeek, palette.accent, compact = true)
                }
            }
        }
    }
}

private val COMPACT_CARD_HEIGHT = 204.dp

@Composable
private fun SmallTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
