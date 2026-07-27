package com.gcordero.gymtracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.gcordero.gymtracker.ui.navigation.Screen
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.TextMuted

/**
 * Los 5 destinos de nivel superior alcanzables desde la barra de navegación inferior.
 * Se muestra en Dashboard, Rutinas, Historial, Nutrición y Composición Corporal —
 * las pantallas de detalle/flujo (RoutineDetail, ActiveSession, SessionDetail) no la incluyen.
 */
enum class AppTab(val screen: Screen, val label: String, val icon: ImageVector) {
    HOME(Screen.Dashboard, "Inicio", Icons.Default.Home),
    ROUTINES(Screen.Routines, "Rutinas", Icons.Default.Star),
    HISTORY(Screen.WorkoutHistory, "Historial", Icons.Default.List),
    NUTRITION(Screen.Nutrition, "Nutrición", Icons.Default.Restaurant),
    PROFILE(Screen.BodyMetrics, "Perfil", Icons.Default.Person)
}

@Composable
fun AppBottomBar(
    navController: NavHostController,
    current: AppTab
) {
    NavigationBar(containerColor = Background, tonalElevation = 0.dp) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Primary,
            selectedTextColor = Primary,
            unselectedIconColor = TextMuted,
            unselectedTextColor = TextMuted,
            indicatorColor = Color.Transparent
        )
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = current == tab,
                onClick = {
                    if (current != tab) {
                        navController.navigate(tab.screen.route) {
                            popUpTo(Screen.Dashboard.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = colors
            )
        }
    }
}
