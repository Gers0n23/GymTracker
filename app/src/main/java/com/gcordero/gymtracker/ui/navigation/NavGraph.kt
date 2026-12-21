package com.gcordero.gymtracker.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.material3.Text
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseAuth

import com.gcordero.gymtracker.GymTrackerApp
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.ui.components.AppBottomBar
import com.gcordero.gymtracker.ui.components.AppTab
import com.gcordero.gymtracker.ui.screens.auth.LoginScreen
import com.gcordero.gymtracker.ui.screens.auth.RegisterScreen
import com.gcordero.gymtracker.ui.screens.dashboard.DashboardScreen
import com.gcordero.gymtracker.ui.screens.paywall.PaywallScreen
import com.gcordero.gymtracker.ui.screens.routines.RoutinesScreen
import com.gcordero.gymtracker.ui.screens.routines.RoutineDetailScreen
import com.gcordero.gymtracker.ui.screens.routines.ExerciseLibraryScreen
import com.gcordero.gymtracker.ui.screens.routines.ExerciseDetailScreen
import com.gcordero.gymtracker.ui.screens.routines.ProgramCatalogScreen
import com.gcordero.gymtracker.ui.screens.routines.ProgramDetailScreen
import com.gcordero.gymtracker.ui.screens.routines.ProgramWizardScreen
import com.gcordero.gymtracker.ui.screens.session.ActiveSessionScreen
import com.gcordero.gymtracker.ui.screens.session.SessionSummaryScreen
import com.gcordero.gymtracker.ui.screens.metrics.BodyMetricsScreen
import com.gcordero.gymtracker.ui.screens.progress.CorrelationDashboardScreen
import com.gcordero.gymtracker.ui.screens.history.WorkoutHistoryScreen
import com.gcordero.gymtracker.ui.screens.history.SessionDetailScreen
import com.gcordero.gymtracker.ui.screens.onboarding.OnboardingScreen
import com.gcordero.gymtracker.ui.screens.nutrition.NutritionDayScreen
import com.gcordero.gymtracker.ui.screens.nutrition.NutritionScreen
import com.gcordero.gymtracker.ui.screens.splash.SplashScreen

// Simple in-memory holder to pass WorkoutSession object between screens without serialization
object SessionHolder {
    var selectedSession: WorkoutSession? = null
}

private fun isProfileSet(context: android.content.Context, userId: String): Boolean =
    context.getSharedPreferences("body_prefs_$userId", android.content.Context.MODE_PRIVATE)
        .getBoolean("profile_set", false)

@Composable
fun NavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    openNutritionAddSignal: MutableState<Boolean> = remember { mutableStateOf(false) }
) {
    val context = LocalContext.current

    // ── Auth state tracking ──────────────────────────────────────────────────
    // Track the current user UID (String comparison is safe, FirebaseUser equality is not)
    var currentUserId by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser?.uid) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUserId = auth.currentUser?.uid
        }
        FirebaseAuth.getInstance().addAuthStateListener(listener)
        onDispose { FirebaseAuth.getInstance().removeAuthStateListener(listener) }
    }

    // Alinea el appUserID de RevenueCat con el uid de Firebase (roadmap §2, Fase C) — corre
    // aparte del efecto de ruteo de abajo porque ese hace return temprano si el NavHost todavía
    // no tiene una ruta actual, y esto debe correr siempre que cambie la sesión.
    LaunchedEffect(currentUserId) {
        val billingRepository = (context.applicationContext as GymTrackerApp).billingRepository
        val uid = currentUserId
        if (uid != null) billingRepository.identify(uid) else billingRepository.reset()
    }

    // React to auth state changes after initial composition
    LaunchedEffect(currentUserId) {
        val route = navController.currentDestination?.route ?: return@LaunchedEffect
        val authRoutes = setOf(Screen.Splash.route, Screen.Login.route, Screen.Register.route, Screen.Onboarding.route)

        if (currentUserId == null && route !in authRoutes) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        } else if (currentUserId != null && (route == Screen.Login.route || route == Screen.Register.route)) {
            val dest = if (isProfileSet(context, currentUserId!!)) Screen.Dashboard.route
                       else Screen.Onboarding.route
            navController.navigate(dest) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // La app siempre arranca en Splash; desde ahi se decide el destino real
    // (Login/Onboarding/Dashboard) una vez que termina su animacion minima.
    val startDestination = Screen.Splash.route

    // Deep link del widget de Nutrición: espera a que haya sesión y navega directo
    // a la hoja de "Agregar comida", sin pasar por el dashboard.
    val openNutritionAdd by openNutritionAddSignal
    LaunchedEffect(openNutritionAdd, currentUserId) {
        if (openNutritionAdd && currentUserId != null) {
            navController.navigate(Screen.Nutrition.createRoute(openAdd = true)) {
                launchSingleTop = true
            }
            openNutritionAddSignal.value = false
        }
    }

    NavHost(
        navController    = navController,
        startDestination = startDestination,
        modifier         = modifier
    ) {
        // ── Splash ──────────────────────────────────────────────────────────
        composable(Screen.Splash.route) {
            SplashScreen(
                onFinished = {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid
                    val dest = when {
                        uid == null                -> Screen.Login.route
                        isProfileSet(context, uid)  -> Screen.Dashboard.route
                        else                         -> Screen.Onboarding.route
                    }
                    navController.navigate(dest) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        // ── Auth ────────────────────────────────────────────────────────────
        composable(Screen.Login.route) {
            LoginScreen(
                onNavigateToRegister = { navController.navigate(Screen.Register.route) }
            )
        }
        composable(Screen.Register.route) {
            RegisterScreen(
                onNavigateToLogin = { navController.popBackStack() }
            )
        }

        // ── Onboarding ──────────────────────────────────────────────────────
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        // ── Main app ────────────────────────────────────────────────────────
        composable(Screen.Dashboard.route) {
            DashboardScreen(navController = navController)
        }
        composable(Screen.Routines.route) { backStackEntry ->
            val showMyRoutines by backStackEntry.savedStateHandle
                .getStateFlow(SHOW_MY_ROUTINES_KEY, false)
                .collectAsState()
            RoutinesScreen(
                showMyRoutinesRequest = showMyRoutines,
                onShowMyRoutinesHandled = { backStackEntry.savedStateHandle[SHOW_MY_ROUTINES_KEY] = false },
                onRoutineClick = { routineId ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.RoutineDetail.createRoute(routineId))
                    }
                },
                onStartRoutine = { routineId ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ActiveSession.createRoute(routineId))
                    }
                },
                onMuscleGroupClick = { muscleGroup ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ExerciseLibrary.createRoute(muscleGroup))
                    }
                },
                onWizardClick = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ProgramWizard.route)
                    }
                },
                onProgramCatalogClick = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ProgramCatalog.route)
                    }
                },
                onProgramClick = { programId ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ProgramDetail.createRoute(programId))
                    }
                },
                onOpenPaywall = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.Paywall.route)
                    }
                },
                bottomBar = { AppBottomBar(navController = navController, current = AppTab.ROUTINES) }
            )
        }
        composable(Screen.ProgramWizard.route) { backStackEntry ->
            ProgramWizardScreen(
                onClose = { navController.popBackStack() },
                onProgramClick = { programId ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ProgramDetail.createRoute(programId))
                    }
                },
                onViewCatalog = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ProgramCatalog.route)
                    }
                },
                onBuildFromScratch = { navController.popBackStack() }
            )
        }
        composable(Screen.ProgramCatalog.route) { backStackEntry ->
            ProgramCatalogScreen(
                onBack = { navController.popBackStack() },
                onProgramClick = { programId ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ProgramDetail.createRoute(programId))
                    }
                }
            )
        }
        composable(
            route     = Screen.ProgramDetail.route,
            arguments = listOf(navArgument("programId") { type = NavType.StringType })
        ) { backStackEntry ->
            val programId = backStackEntry.arguments?.getString("programId") ?: ""
            ProgramDetailScreen(
                programId = programId,
                onBack = { navController.popBackStack() },
                onProgramApplied = {
                    // Al volver, "Mis rutinas" y no Explorar: el sub-tab se guarda con
                    // rememberSaveable y el usuario no veía las rutinas que acababa de agregar.
                    runCatching {
                        navController.getBackStackEntry(Screen.Routines.route)
                            .savedStateHandle[SHOW_MY_ROUTINES_KEY] = true
                    }
                    navController.popBackStack(Screen.Routines.route, inclusive = false)
                }
            )
        }
        composable(
            route     = Screen.ExerciseLibrary.route,
            arguments = listOf(navArgument("muscleGroup") { type = NavType.StringType; defaultValue = "" })
        ) { backStackEntry ->
            val muscleGroup = backStackEntry.arguments?.getString("muscleGroup")
            ExerciseLibraryScreen(
                initialMuscleGroup = muscleGroup,
                onBack = { navController.popBackStack() },
                onExerciseClick = { exercise ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ExerciseDetail.createRoute(exercise.id))
                    }
                }
            )
        }
        composable(
            route     = Screen.ExerciseDetail.route,
            arguments = listOf(navArgument("catalogExerciseId") { type = NavType.StringType })
        ) { backStackEntry ->
            val catalogExerciseId = backStackEntry.arguments?.getString("catalogExerciseId") ?: ""
            ExerciseDetailScreen(
                catalogExerciseId = catalogExerciseId,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route     = Screen.RoutineDetail.route,
            arguments = listOf(navArgument("routineId") { type = NavType.StringType })
        ) { backStackEntry ->
            val routineId = backStackEntry.arguments?.getString("routineId") ?: ""
            RoutineDetailScreen(
                routineId    = routineId,
                onBackClick  = { navController.popBackStack() },
                onStartWorkout = { id ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.ActiveSession.createRoute(id))
                    }
                }
            )
        }
        composable(
            route     = Screen.ActiveSession.route,
            arguments = listOf(navArgument("routineId") { type = NavType.StringType })
        ) { backStackEntry ->
            val routineId = backStackEntry.arguments?.getString("routineId") ?: ""
            ActiveSessionScreen(
                routineId = routineId,
                onFinish  = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate("session_summary") {
                            popUpTo(Screen.Dashboard.route)
                        }
                    }
                },
                onAbandon = { navController.popBackStack() },
                onOpenPaywall = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.Paywall.route)
                    }
                }
            )
        }
        composable("session_summary") {
            val session = SessionHolder.selectedSession
            if (session != null) {
                SessionSummaryScreen(
                    session  = session,
                    onFinish = {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Dashboard.route) { inclusive = true }
                        }
                    }
                )
            } else {
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Dashboard.route) { inclusive = true }
                    }
                }
            }
        }
        composable(Screen.BodyMetrics.route) { backStackEntry ->
            BodyMetricsScreen(
                bottomBar = { AppBottomBar(navController = navController, current = AppTab.PROFILE) },
                onOpenCorrelation = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.CorrelationDashboard.route)
                    }
                },
                onOpenPaywall = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.Paywall.route)
                    }
                },
                // Herramienta de desarrollo (Perfil → Config, solo isDevUser): reabre el onboarding
                // apilado sobre Perfil, así Atrás en el primer paso vuelve acá sin tocar el perfil.
                onOpenOnboarding = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.Onboarding.route)
                    }
                }
            )
        }
        composable(Screen.CorrelationDashboard.route) {
            CorrelationDashboardScreen(onBack = { navController.popBackStack() })
        }
        composable(Screen.Paywall.route) {
            PaywallScreen(
                onDismiss = { navController.popBackStack() },
                onPurchased = { navController.popBackStack() }
            )
        }
        composable(
            route     = "nutrition?openAdd={openAdd}",
            arguments = listOf(navArgument("openAdd") { type = NavType.BoolType; defaultValue = false })
        ) { backStackEntry ->
            NutritionScreen(
                openAddOnStart = backStackEntry.arguments?.getBoolean("openAdd") ?: false,
                onOpenPaywall = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.Paywall.route)
                    }
                },
                onOpenDay = { meal ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.NutritionDay.createRoute(meal?.name))
                    }
                },
                bottomBar = { AppBottomBar(navController = navController, current = AppTab.NUTRITION) }
            )
        }
        composable(
            route     = Screen.NutritionDay.route,
            arguments = listOf(navArgument("meal") { type = NavType.StringType; defaultValue = "" })
        ) { backStackEntry ->
            val mealArg = backStackEntry.arguments?.getString("meal")
            NutritionDayScreen(
                initialMeal = mealArg?.takeIf { it.isNotBlank() }
                    ?.let { runCatching { MealType.valueOf(it) }.getOrNull() },
                onBack = { navController.popBackStack() },
                onOpenPaywall = {
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.Paywall.route)
                    }
                }
            )
        }

        // ── Historial ───────────────────────────────────────────────────────
        composable(Screen.WorkoutHistory.route) { backStackEntry ->
            WorkoutHistoryScreen(
                onSessionClick = { sessionId ->
                    if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Screen.SessionDetail.createRoute(sessionId))
                    }
                },
                bottomBar = { AppBottomBar(navController = navController, current = AppTab.HISTORY) }
            )
        }
        composable(
            route     = Screen.SessionDetail.route,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
        ) {
            val session = SessionHolder.selectedSession
            if (session != null) {
                SessionDetailScreen(
                    session     = session,
                    onBackClick = { navController.popBackStack() }
                )
            } else {
                SessionNotFoundScreen(onBackClick = { navController.popBackStack() })
            }
        }
    }
}

/**
 * Se muestra cuando se navega a SessionDetail pero [SessionHolder] perdió la referencia
 * a la sesión (p. ej. tras la muerte del proceso). A diferencia del placeholder anterior,
 * ofrece una salida real en vez de dejar al usuario en un callejón sin salida.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionNotFoundScreen(onBackClick: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sesión no encontrada", color = Primary) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Background
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.SearchOff,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(48.dp)
            )
            Box(Modifier.padding(top = 16.dp)) {
                Text(
                    "No pudimos recuperar esta sesión, probablemente porque la app se reinició. Vuelve al historial para abrirla de nuevo.",
                    color = TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            Button(
                onClick = onBackClick,
                modifier = Modifier.padding(top = 20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Volver al historial", color = Color.Black)
            }
        }
    }
}

/** Señal ProgramDetail → Routines: abrir el sub-tab "Mis rutinas" tras aplicar un programa. */
private const val SHOW_MY_ROUTINES_KEY = "show_my_routines"
