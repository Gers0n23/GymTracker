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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.ui.theme.Background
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
                    Text("Programas", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 18.sp)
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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

@Composable
fun ProgramCard(template: ProgramTemplate, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(template.name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                Text(template.subtitle, fontSize = 12.5.sp, color = TextMuted, lineHeight = 16.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextMuted)
        }
        Text(
            "${template.daysPerWeek} días · ${ProgramLabels.duration(template.durationWeeks)} · ${ProgramLabels.equipmentProfile(template.equipmentProfileEnum)}",
            fontSize = 12.sp,
            color = TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallTag(ProgramLabels.level(template.levelEnum))
            SmallTag(ProgramLabels.goal(template.goalEnum))
        }
    }
}

@Composable
private fun SmallTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Primary.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Primary)
    }
}
