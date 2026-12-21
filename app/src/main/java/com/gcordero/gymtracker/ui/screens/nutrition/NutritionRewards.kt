package com.gcordero.gymtracker.ui.screens.nutrition

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.ui.components.AnimatedCounter
import com.gcordero.gymtracker.ui.components.ConfettiBurst
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Success
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

// ── Paleta de la constancia ──────────────────────────────────────────────────────
private val FlameHot = Color(0xFFFFD166)
private val FlameMid = Color(0xFFFF8A1F)
private val FlameDeep = Color(0xFFE5361B)
private val FlameCore = Color(0xFFFFF4D6)
private val Ash = Color(0xFF3A3A3A)

private val Gold = listOf(Color(0xFFFFE9A8), Color(0xFFE0A526), Color(0xFFFFF4D0), Color(0xFFB9791A), Color(0xFFFFE9A8))
private val Mint = listOf(Color(0xFFB8F5DD), Color(0xFF22B07D), Color(0xFFE6FFF4), Color(0xFF178A60), Color(0xFFB8F5DD))
private val Iris = listOf(Color(0xFFD7DBFF), Color(0xFF6366F1), Color(0xFFF0F1FF), Color(0xFF4338CA), Color(0xFFD7DBFF))

// ── Llama animada ────────────────────────────────────────────────────────────────

/**
 * Llama dibujada en Canvas que titila (vaivén de la punta y respiración de la altura). Encendida
 * cuando la racha está viva hoy; tenue si sigue viva pero falta registrar hoy; ceniza si no hay.
 */
@Composable
fun StreakFlame(size: Dp, state: FlameState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "flame")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "flameT"
    )
    Canvas(modifier.size(size)) {
        val phase = (2 * PI * t).toFloat()
        when (state) {
            FlameState.OUT -> drawFlame(sway = 0f, stretch = 1f, outline = true)
            else -> {
                val alpha = if (state == FlameState.LIT) 1f else 0.45f
                // Halo cálido
                drawCircle(
                    Brush.radialGradient(
                        listOf(FlameMid.copy(alpha = 0.38f * alpha), Color.Transparent),
                        center = Offset(this.size.width / 2, this.size.height * 0.68f),
                        radius = this.size.minDimension * 0.62f
                    ),
                    radius = this.size.minDimension * 0.62f,
                    center = Offset(this.size.width / 2, this.size.height * 0.68f)
                )
                drawFlame(
                    sway = sin(phase) * 0.06f,
                    stretch = 1f + 0.05f * sin(phase * 2 + 1f),
                    alpha = alpha
                )
            }
        }
    }
}

enum class FlameState { LIT, PENDING, OUT }

private fun flamePath(w: Float, h: Float, sway: Float): Path = Path().apply {
    val tipX = w * (0.5f + sway)
    moveTo(tipX, h * 0.04f)
    cubicTo(w * 0.60f, h * 0.24f, w * 0.90f, h * 0.40f, w * 0.88f, h * 0.66f)
    cubicTo(w * 0.86f, h * 0.88f, w * 0.68f, h * 0.99f, w * 0.50f, h * 0.99f)
    cubicTo(w * 0.32f, h * 0.99f, w * 0.13f, h * 0.88f, w * 0.12f, h * 0.66f)
    cubicTo(w * 0.11f, h * 0.50f, w * 0.22f, h * 0.40f, w * 0.30f, h * 0.30f)
    cubicTo(w * 0.33f, h * 0.40f, w * 0.38f, h * 0.45f, w * 0.42f, h * 0.46f)
    cubicTo(w * 0.40f, h * 0.30f, w * 0.44f, h * 0.16f, tipX, h * 0.04f)
    close()
}

private fun DrawScope.drawFlame(sway: Float, stretch: Float, alpha: Float = 1f, outline: Boolean = false) {
    val w = size.width
    val h = size.height
    scale(scaleX = 1f, scaleY = stretch, pivot = Offset(w / 2, h)) {
        val outer = flamePath(w, h, sway)
        if (outline) {
            drawPath(outer, Ash, style = Stroke(width = w * 0.07f))
            return@scale
        }
        drawPath(
            outer,
            Brush.verticalGradient(listOf(FlameHot, FlameMid, FlameDeep), startY = 0f, endY = h),
            alpha = alpha
        )
        // Núcleo: la misma forma al 55 %, anclada a la base, más clara.
        translate(left = w * 0.225f, top = h * 0.43f) {
            scale(0.55f, 0.55f, pivot = Offset.Zero) {
                drawPath(
                    flamePath(w, h, -sway * 1.4f),
                    Brush.verticalGradient(listOf(FlameCore, FlameHot), startY = 0f, endY = h),
                    alpha = alpha
                )
            }
        }
    }
}

// ── Chip de racha (barra superior) ──────────────────────────────────────────────

@Composable
fun StreakChip(consistency: LoggingConsistency, modifier: Modifier = Modifier) {
    val state = when {
        consistency.loggedToday -> FlameState.LIT
        consistency.streak > 0 -> FlameState.PENDING
        else -> FlameState.OUT
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (state == FlameState.LIT) FlameMid.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, if (state == FlameState.LIT) FlameMid.copy(alpha = 0.35f) else Border, RoundedCornerShape(999.dp))
            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StreakFlame(20.dp, state)
        Spacer(Modifier.width(4.dp))
        AnimatedCounter(
            value = consistency.streak,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = if (state == FlameState.LIT) FlameHot else Txt2
        )
    }
}

// ── Tarjeta de constancia ───────────────────────────────────────────────────────

/**
 * La racha, la semana y el siguiente hito. El hito usa el efecto de meta cercana: "faltan 2
 * días para la medalla de 7" empuja más que un contador que sólo sube.
 */
@Composable
fun ConsistencyCard(consistency: LoggingConsistency) {
    val state = when {
        consistency.loggedToday -> FlameState.LIT
        consistency.streak > 0 -> FlameState.PENDING
        else -> FlameState.OUT
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF241509), Card, Card),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 600f)
                )
            )
            .border(1.dp, if (state == FlameState.LIT) FlameMid.copy(alpha = 0.22f) else Border, RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StreakFlame(54.dp, state)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedCounter(
                        value = consistency.streak,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        color = Txt1
                    )
                    Text(
                        if (consistency.streak == 1) " día seguido" else " días seguidos",
                        fontSize = 14.sp,
                        color = Txt2,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Text(
                    when (state) {
                        FlameState.LIT -> "Registraste hoy. Mejor racha: ${consistency.bestStreak} días."
                        FlameState.PENDING -> "Anota algo hoy para no perderla."
                        FlameState.OUT -> "Anota tu primera comida y enciende la racha."
                    },
                    fontSize = 12.sp,
                    color = if (state == FlameState.PENDING) FlameHot else Txt3,
                    lineHeight = 16.sp
                )
            }
        }

        // Semana: el anillo de cada día se llena con las comidas principales anotadas.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            consistency.week.forEachIndexed { i, day -> DayDot(day, delayMs = i * 60) }
        }

        val next = consistency.nextMilestone
        val prev = consistency.previousMilestone
        val toGo = next - consistency.streak
        val frac = ((consistency.streak - prev).toFloat() / (next - prev)).coerceIn(0f, 1f)
        val grow = remember { Animatable(0f) }
        LaunchedEffect(frac) { grow.animateTo(frac, tween(900, delayMillis = 200, easing = FastOutSlowInEasing)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MedalBadge(size = 30.dp, value = next, palette = Gold, dimmed = true)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    if (toGo == 1) "Mañana ganas la medalla de $next días"
                    else "Faltan $toGo días para la medalla de $next",
                    fontSize = 12.sp,
                    color = Txt2
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.06f))
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(grow.value)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(FlameDeep, FlameMid, FlameHot)))
                    )
                }
            }
        }
    }
}

@Composable
private fun DayDot(day: DayMark, delayMs: Int) {
    val target = when {
        day.complete -> 1f
        day.mainMeals > 0 -> day.mainMeals / MAIN_MEALS.toFloat()
        day.logs > 0 -> 0.12f
        else -> 0f
    }
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(target) { sweep.animateTo(target, tween(650, delayMillis = delayMs, easing = FastOutSlowInEasing)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.5.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                if (day.complete) {
                    drawCircle(
                        Brush.linearGradient(listOf(FlameHot, FlameMid, FlameDeep)),
                        radius = size.minDimension / 2 * sweep.value.coerceAtLeast(0.01f)
                    )
                } else {
                    drawArc(Color.White.copy(alpha = 0.07f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    if (sweep.value > 0f) {
                        drawArc(
                            FlameMid, -90f, 360f * sweep.value, false, Offset(inset, inset), arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    }
                }
                if (day.isToday && !day.complete) {
                    drawCircle(Color.White.copy(alpha = 0.04f), radius = size.minDimension / 2 - stroke * 1.8f)
                }
            }
            if (day.complete) {
                Icon(Icons.Default.Check, null, tint = Color(0xFF2A1205), modifier = Modifier.size(18.dp).graphicsLayer {
                    alpha = sweep.value
                })
            }
        }
        Text(
            if (day.isToday) "Hoy" else day.initial,
            fontSize = 11.sp,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (day.isToday) Txt1 else Txt3
        )
    }
}

// ── Medalla ─────────────────────────────────────────────────────────────────────

/** Medalla en Canvas: aro metálico con degradado de barrido y un brillo que gira. */
@Composable
fun MedalBadge(
    size: Dp,
    value: Int?,
    palette: List<Color> = Gold,
    dimmed: Boolean = false,
    icon: (@Composable () -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "medal")
    val spin by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "medalSpin"
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            val a = if (dimmed) 0.55f else 1f
            drawCircle(Brush.sweepGradient(palette), radius = r, alpha = a)
            drawCircle(
                Brush.radialGradient(
                    listOf(lerp(palette[3], Color.Black, 0.72f), lerp(palette[3], Color.Black, 0.9f)),
                    radius = r * 0.8f
                ),
                radius = r * 0.78f
            )
            if (!dimmed) {
                rotate(spin) {
                    drawArc(
                        Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent)),
                        startAngle = 0f, sweepAngle = 70f, useCenter = false,
                        topLeft = Offset(r * 0.11f, r * 0.11f),
                        size = Size(r * 1.78f, r * 1.78f),
                        style = Stroke(r * 0.2f)
                    )
                }
            }
        }
        when {
            icon != null -> icon()
            value != null -> Text(
                "$value",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                color = palette[0].copy(alpha = if (dimmed) 0.7f else 1f)
            )
        }
    }
}

// ── Progreso del día (cabecera de "Comidas de hoy") ─────────────────────────────

@Composable
fun MainMealsProgress(mainMeals: Int) {
    val complete = mainMeals >= MAIN_MEALS
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(MAIN_MEALS) { i ->
            val on = i < mainMeals
            val w = remember { Animatable(if (on) 1f else 0f) }
            LaunchedEffect(on) { w.animateTo(if (on) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }
            Box(
                Modifier
                    .padding(end = 3.dp)
                    .width(14.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(w.value.coerceIn(0f, 1f))
                        .background(if (complete) Success else FlameMid)
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            if (complete) "Día completo" else "$mainMeals/$MAIN_MEALS",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (complete) Success else Txt3
        )
    }
}

// ── Capa de recompensas ─────────────────────────────────────────────────────────

/**
 * Feedback inmediato al registrar. Lo chico (comida anotada, racha encendida, proteína) es un
 * aviso que baja desde arriba y se va solo; lo grande (hito de racha, día completo) es una
 * medalla al centro con confeti y háptica. Nunca dos a la vez.
 */
@Composable
fun RewardHost(reward: NutritionReward?, onConsumed: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var shown by remember { mutableStateOf<NutritionReward?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(reward?.id) {
        if (reward == null) return@LaunchedEffect
        shown = reward
        // Espera a que se cierre la hoja de "Agregar comida": encima de ella no se vería.
        delay(350)
        visible = true
        haptic.performHapticFeedback(
            if (reward.isBig) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
        )
        delay(if (reward.isBig) 5200 else 2900)
        visible = false
        delay(400)
        onConsumed()
    }

    val current = shown ?: return
    if (current.isBig) {
        BigReward(current, visible) { visible = false }
    } else {
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp, start = 16.dp, end = 16.dp)) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = 380f)) { -it * 2 } + fadeIn(),
                exit = slideOutVertically(tween(260)) { -it * 2 } + fadeOut(tween(260)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                SmallReward(current)
            }
        }
    }
}

@Composable
private fun SmallReward(reward: NutritionReward) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1F1F22))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (reward.kind) {
            RewardKind.PROTEIN_GOAL -> MedalBadge(40.dp, null, Iris, icon = {
                Icon(Icons.Outlined.FitnessCenter, null, tint = Iris[0], modifier = Modifier.size(18.dp))
            })
            else -> Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                StreakFlame(34.dp, FlameState.LIT)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(reward.title, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Txt1)
            Text(reward.subtitle, fontSize = 12.sp, color = Txt2, lineHeight = 16.sp)
        }
        if (reward.kind == RewardKind.MEAL_LOGGED || reward.kind == RewardKind.STREAK_STARTED) {
            Spacer(Modifier.width(8.dp))
            Text(
                "${reward.value ?: 0}",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = FlameHot
            )
        }
    }
}

@Composable
private fun BigReward(reward: NutritionReward, visible: Boolean, onDismiss: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(visible) {
        if (visible) {
            alpha.animateTo(1f, tween(220))
            pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 260f))
        } else {
            alpha.animateTo(0f, tween(300))
        }
    }
    if (alpha.value <= 0.01f && !visible) return
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .scale(pop.value)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (reward.kind == RewardKind.DAY_COMPLETE) Color(0xFF0E2A20) else Color(0xFF2E1D08),
                            Color(0xFF151515)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (reward.kind == RewardKind.DAY_COMPLETE) {
                MedalBadge(104.dp, null, Mint, icon = {
                    Icon(Icons.Default.Check, null, tint = Mint[0], modifier = Modifier.size(46.dp))
                })
            } else {
                Box(contentAlignment = Alignment.Center) {
                    MedalBadge(112.dp, reward.value, Gold)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                reward.title,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = Txt1,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(reward.subtitle, fontSize = 14.sp, color = Txt2, textAlign = TextAlign.Center, lineHeight = 20.sp)
            Spacer(Modifier.height(22.dp))
            Text(
                "Seguir",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 28.dp, vertical = 11.dp)
            )
        }
        ConfettiBurst(
            modifier = Modifier.fillMaxSize(),
            key = reward.id,
            colors = if (reward.kind == RewardKind.DAY_COMPLETE)
                listOf(Mint[0], Mint[1], Color(0xFF22D3EE), Color.White, FlameHot)
            else listOf(FlameHot, FlameMid, FlameDeep, Gold[0], Color.White),
            startDelayMillis = 120
        )
    }
}

/** Ícono de la comida que "salta" al pasar de vacío a registrado. */
@Composable
fun Modifier.popWhen(key: Boolean): Modifier {
    val s = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) { first = false; return@LaunchedEffect }
        if (key) {
            s.snapTo(0.6f)
            s.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f))
        }
    }
    return this.scale(s.value)
}

