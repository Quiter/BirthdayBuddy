package com.heckmannch.birthdaybuddy.ui.components.cards

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

val LocalCardBackground = compositionLocalOf<Color?> { null }

fun List<Color>.blend(): Color = when {
    isEmpty() -> Color.Transparent
    size == 1 -> first()
    else -> Color(
        red = sumOf { it.red.toDouble() }.toFloat() / size,
        green = sumOf { it.green.toDouble() }.toFloat() / size,
        blue = sumOf { it.blue.toDouble() }.toFloat() / size,
        alpha = sumOf { it.alpha.toDouble() }.toFloat() / size
    )
}

val LayoutDirection.isRtl: Boolean get() = this == LayoutDirection.Rtl

@Composable
fun isRtl(): Boolean = LocalLayoutDirection.current.isRtl

fun startEdgeX(width: Float, rtl: Boolean, inset: Float = 0f): Float = if (rtl) width - inset else inset
fun endEdgeX(width: Float, rtl: Boolean, inset: Float = 0f): Float = if (rtl) inset else width - inset

fun startToEndGradient(colors: List<Color>, rtl: Boolean): Brush =
    Brush.horizontalGradient(if (rtl) colors.reversed() else colors)

const val PressedScale = 0.97f

@Composable
fun rememberPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = PressedScale,
    label: String = "press_scale"
): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = label
    )
}

@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = PressedScale,
    label: String = "press_scale"
): Modifier {
    val scale = rememberPressScale(interactionSource, enabled, pressedScale, label)
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
