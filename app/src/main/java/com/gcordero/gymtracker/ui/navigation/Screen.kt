package com.gcordero.gymtracker.ui.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object Onboarding : Screen("onboarding")
    data object Dashboard : Screen("dashboard")
    data object Routines : Screen("routines")
    data object RoutineDetail : Screen("routine_detail/{routineId}") {
        fun createRoute(routineId: String) = "routine_detail/$routineId"
    }
    // Roadmap §16.4 paso 2: biblioteca de ejercicios navegable desde el sub-tab "Explorar",
    // antes solo alcanzable como ModalBottomSheet dentro de una rutina ya creada.
    data object ExerciseLibrary : Screen("exercise_library?muscleGroup={muscleGroup}") {
        fun createRoute(muscleGroup: String? = null): String =
            if (muscleGroup.isNullOrBlank()) "exercise_library?muscleGroup="
            else "exercise_library?muscleGroup=${android.net.Uri.encode(muscleGroup)}"
    }
    data object ExerciseDetail : Screen("exercise_detail/{catalogExerciseId}") {
        fun createRoute(catalogExerciseId: String) = "exercise_detail/$catalogExerciseId"
    }
    // Roadmap §16.4 paso 3-4: catálogo de programas curados + wizard "Arma mi plan".
    data object ProgramWizard : Screen("program_wizard")
    data object ProgramCatalog : Screen("program_catalog")
    data object ProgramDetail : Screen("program_detail/{programId}") {
        fun createRoute(programId: String) = "program_detail/$programId"
    }
    data object ActiveSession : Screen("active_session/{routineId}") {
        fun createRoute(routineId: String) = "active_session/$routineId"
    }
    data object BodyMetrics : Screen("body_metrics")
    // Roadmap §5 (Fase F): dashboard de correlación entre volumen, calorías y medidas.
    data object CorrelationDashboard : Screen("correlation_dashboard")
    data object WorkoutHistory : Screen("workout_history")
    data object SessionDetail : Screen("session_detail/{sessionId}") {
        fun createRoute(sessionId: String) = "session_detail/$sessionId"
    }
    // Roadmap §2 (Fase C): pantalla de paywall Pro. Sin gating real todavía — solo alcanzable
    // manualmente hasta que exista la Fase D (cuota de IA), que es su gatillo real.
    data object Paywall : Screen("paywall")
    data object Nutrition : Screen("nutrition") {
        /** [openAdd] = true abre directo la hoja de "Agregar comida" (usado por el widget). */
        fun createRoute(openAdd: Boolean = false): String =
            if (openAdd) "nutrition?openAdd=true" else "nutrition"
    }
    // Detalle del día: las comidas registradas franja por franja. Salió del resumen de
    // Nutrición para dejarle el espacio a los avisos. [meal] preabre una franja concreta.
    data object NutritionDay : Screen("nutrition_day?meal={meal}") {
        fun createRoute(meal: String? = null): String =
            if (meal.isNullOrBlank()) "nutrition_day?meal=" else "nutrition_day?meal=$meal"
    }
}
