package com.heckmannch.birthdaybuddy.screenshot.playstore

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heckmannch.birthdaybuddy.R
import kotlin.math.roundToInt

/**
 * Logical screen dimensions matching the Pixel 10 Pro SVG aperture (`655 x 1465`).
 */
internal val Pixel10ProLogicalWidth = 360.dp
internal val Pixel10ProLogicalHeight = 360.dp * (1465f / 655f) // 805.19 dp
internal val Pixel10ProStatusBarHeight = 50.dp
internal val Pixel10ProNavigationBarHeight = 22.dp

/**
 * Color palette presets for Play Store marketing screenshot backgrounds.
 */
enum class MarketingBackdropStyle(
    val gradientColors: List<Color>,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val badgeContainerColor: Color,
    val badgeContentColor: Color,
) {
    INDIGO_BRAND(
        gradientColors = listOf(
            Color(0xFF2B1E5C),
            Color(0xFF47338D),
            Color(0xFF1E1740),
        ),
        glowPrimary = Color(0x558B6EFF),
        glowSecondary = Color(0x44FF8A65),
        titleColor = Color.White,
        subtitleColor = Color(0xFFE5DEFF),
        badgeContainerColor = Color(0x33FFFFFF),
        badgeContentColor = Color(0xFFF6F2FF),
    ),
    GOLD_CELEBRATION(
        gradientColors = listOf(
            Color(0xFF2E214D),
            Color(0xFF4C336E),
            Color(0xFF231838),
        ),
        glowPrimary = Color(0x55FFD54F),
        glowSecondary = Color(0x44A98BFF),
        titleColor = Color.White,
        subtitleColor = Color(0xFFF3E9FF),
        badgeContainerColor = Color(0x33FFD54F),
        badgeContentColor = Color(0xFFFFECB3),
    ),
    MIDNIGHT_DARK(
        gradientColors = listOf(
            Color(0xFF0E101A),
            Color(0xFF1A2036),
            Color(0xFF0A0C14),
        ),
        glowPrimary = Color(0x555E8BFF),
        glowSecondary = Color(0x44A06CFF),
        titleColor = Color.White,
        subtitleColor = Color(0xFFD6E0FF),
        badgeContainerColor = Color(0x2E7C9EFF),
        badgeContentColor = Color(0xFFE3ECFF),
    ),
}

/**
 * Wraps a raw phone UI composable inside a Google Play Store marketing frame featuring
 * the exact Pixel 10 Pro Obsidian hardware chassis (`Pixel_10_Pro_front_(Obsidian).svg`),
 * edge-to-edge Pixel status bar, and ambient gradient backdrop.
 */
@Composable
fun PlayStorePhoneMarketingFrame(
    eyebrow: String,
    headline: String,
    subtitle: String,
    darkScreen: Boolean,
    backdropStyle: MarketingBackdropStyle = if (darkScreen) {
        MarketingBackdropStyle.MIDNIGHT_DARK
    } else {
        MarketingBackdropStyle.INDIGO_BRAND
    },
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backdropStyle.gradientColors)),
    ) {
        DecorativeAmbientGlow(
            glowPrimary = backdropStyle.glowPrimary,
            glowSecondary = backdropStyle.glowSecondary,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = 14.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = backdropStyle.badgeContainerColor,
            ) {
                Text(
                    text = eyebrow.uppercase(),
                    color = backdropStyle.badgeContentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = headline,
                color = backdropStyle.titleColor,
                fontSize = 23.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = subtitle,
                color = backdropStyle.subtitleColor,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Pixel10ProObsidianFrame(
                darkScreen = darkScreen,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                content = content,
            )
        }
    }
}

/**
 * Google Play Store Feature Graphic ("Vorstellungsgrafik", 1024 x 500 px at 512 x 250 dp @ xhdpi).
 * Features the BirthdayBuddy brand lockup, key value proposition, and a live Pixel 10 Pro Obsidian mockup.
 */
@Composable
fun PlayStoreFeatureGraphic(
    backdropStyle: MarketingBackdropStyle = MarketingBackdropStyle.INDIGO_BRAND,
    phoneContent: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backdropStyle.gradientColors)),
    ) {
        DecorativeAmbientGlow(
            glowPrimary = backdropStyle.glowPrimary,
            glowSecondary = Color(0x55FFD54F),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 32.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 20.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .size(42.dp)
                            .shadow(elevation = 10.dp, shape = RoundedCornerShape(12.dp), clip = false),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFDFBFF),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_app_logo),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "BirthdayBuddy",
                            color = backdropStyle.titleColor,
                            fontSize = 19.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "100% PRIVATE • OFFLINE",
                            color = backdropStyle.badgeContentColor.copy(alpha = 0.85f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Never Miss a\nBirthday Again",
                    color = backdropStyle.titleColor,
                    fontSize = 27.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                )

                Spacer(modifier = Modifier.height(7.dp))

                Text(
                    text = "Smart countdowns, gift checklists,\ncustom labels & flexible reminders.",
                    color = backdropStyle.subtitleColor,
                    fontSize = 12.5.sp,
                    lineHeight = 16.5.sp,
                    fontWeight = FontWeight.Medium,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FeatureGraphicChip(text = "Countdowns", style = backdropStyle)
                    FeatureGraphicChip(text = "Gift Ideas", style = backdropStyle)
                    FeatureGraphicChip(text = "Reminders", style = backdropStyle)
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Box(
                modifier = Modifier
                    .width(184.dp)
                    .fillMaxHeight()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .padding(top = 18.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Pixel10ProObsidianDevice(
                    deviceWidth = 172.dp,
                    darkScreen = false,
                    content = phoneContent,
                )
            }
        }
    }
}

@Composable
private fun FeatureGraphicChip(
    text: String,
    style: MarketingBackdropStyle,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = style.badgeContainerColor,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = Color.White.copy(alpha = 0.22f),
        ),
    ) {
        Text(
            text = text,
            color = style.badgeContentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * Fits [Pixel10ProObsidianDevice] inside the available bounds while keeping the exact SVG aspect ratio.
 */
@Composable
private fun Pixel10ProObsidianFrame(
    darkScreen: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val svgAspect = 723f / 1525f
        val deviceHeight = minOf(maxHeight, maxWidth / svgAspect)
        val deviceWidth = deviceHeight * svgAspect

        Pixel10ProObsidianDevice(
            deviceWidth = deviceWidth,
            darkScreen = darkScreen,
            content = content,
        )
    }
}

/**
 * Exact Compose vector reproduction of `playstore-screenshots/Pixel_10_Pro_front_(Obsidian).svg`
 * (`viewBox="0 0 723 1525"`), hosting the app at `360 x 805.19 dp` edge-to-edge inside
 * the rounded screen aperture (`655 x 1465`, `rx=92.5`) with the centered punch-hole
 * camera drawn above the Pixel status bar overlay.
 */
@Composable
private fun Pixel10ProObsidianDevice(
    deviceWidth: Dp,
    darkScreen: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val svgWidth = 723f
    val svgHeight = 1525f
    val deviceHeight = deviceWidth * (svgHeight / svgWidth)
    val unitDp = deviceWidth / svgWidth

    val screenLeft = unitDp * 31.25f
    val screenTop = unitDp * 30f
    val screenWidth = unitDp * 655f
    val screenHeight = unitDp * 1465f
    val screenCornerRadius = unitDp * 92.5f
    val screenScale = screenWidth / Pixel10ProLogicalWidth

    val bodyLeft = unitDp * 5f
    val bodyTop = unitDp * 5f
    val bodyWidth = unitDp * 707.5f
    val bodyHeight = unitDp * 1515f
    val bodyCornerRadius = unitDp * 120f

    Box(
        modifier = modifier.requiredSize(width = deviceWidth, height = deviceHeight),
    ) {
        // Soft ambient drop shadow beneath the Pixel 10 Pro body
        Box(
            modifier = Modifier
                .offset(x = bodyLeft, y = bodyTop)
                .size(width = bodyWidth, height = bodyHeight)
                .shadow(
                    elevation = 26.dp,
                    shape = RoundedCornerShape(bodyCornerRadius),
                    clip = false,
                ),
        )

        // 1. Hardware body, buttons, metallic rim, and antenna bands (SVG layers)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val u = size.width / svgWidth

            val buttonColor = Color(0xFF393D46)
            val chassisFill = Color(0xFF111111)
            val metallicRim = Color(0xFFA9ABAB)

            // Power button
            drawRoundRect(
                color = buttonColor,
                topLeft = Offset(682.5f * u, 425.00f * u),
                size = Size(40f * u, 130f * u),
                cornerRadius = CornerRadius(10f * u, 10f * u),
            )

            // Volume rocker
            drawRoundRect(
                color = buttonColor,
                topLeft = Offset(682.5f * u, 615.00f * u),
                size = Size(40f * u, 215f * u),
                cornerRadius = CornerRadius(10f * u, 17.2f * u),
            )

            // Main chassis fill
            drawRoundRect(
                color = chassisFill,
                topLeft = Offset(5f * u, 5.00f * u),
                size = Size(707.5f * u, 1515f * u),
                cornerRadius = CornerRadius(120f * u, 120f * u),
            )

            // Metallic outer frame stroke
            drawRoundRect(
                color = metallicRim,
                topLeft = Offset(5f * u, 5.00f * u),
                size = Size(707.5f * u, 1515f * u),
                cornerRadius = CornerRadius(120f * u, 120f * u),
                style = Stroke(width = 10f * u),
            )

            // Antenna bands across the metallic rim
            val antennaStroke = 10f * u
            drawLine(
                color = buttonColor,
                start = Offset(0f * u, 255.00f * u),
                end = Offset(10f * u, 255.00f * u),
                strokeWidth = antennaStroke,
                cap = StrokeCap.Butt,
            )
            drawLine(
                color = buttonColor,
                start = Offset(707.5f * u, 255.00f * u),
                end = Offset(717.5f * u, 255.00f * u),
                strokeWidth = antennaStroke,
                cap = StrokeCap.Butt,
            )
            drawLine(
                color = buttonColor,
                start = Offset(352.5f * u, 5.00f * u),
                end = Offset(362.5f * u, 5.00f * u),
                strokeWidth = antennaStroke,
                cap = StrokeCap.Butt,
            )
            drawLine(
                color = buttonColor,
                start = Offset(0f * u, 1367.50f * u),
                end = Offset(10f * u, 1367.50f * u),
                strokeWidth = antennaStroke,
                cap = StrokeCap.Butt,
            )
            drawLine(
                color = buttonColor,
                start = Offset(707.5f * u, 1367.50f * u),
                end = Offset(717.5f * u, 1367.50f * u),
                strokeWidth = antennaStroke,
                cap = StrokeCap.Butt,
            )
            drawLine(
                color = buttonColor,
                start = Offset(437.5f * u, 1519.98f * u),
                end = Offset(447.5f * u, 1519.98f * u),
                strokeWidth = antennaStroke,
                cap = StrokeCap.Butt,
            )
        }

        // 2. Clipped display aperture hosting the edge-to-edge 360x805.19dp app UI
        Box(
            modifier = Modifier
                .offset(x = screenLeft, y = screenTop)
                .size(width = screenWidth, height = screenHeight)
                .clip(RoundedCornerShape(screenCornerRadius))
                .background(MaterialTheme.colorScheme.background),
        ) {
            ScaledViewport(
                targetWidth = Pixel10ProLogicalWidth,
                targetHeight = Pixel10ProLogicalHeight,
                scale = screenScale,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()

                    PixelStatusBarOverlay(
                        darkScreen = darkScreen,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    GestureNavigationBarOverlay(
                        darkScreen = darkScreen,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        // 3. Punch-hole front camera drawn over the display (exact SVG circles)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val u = size.width / svgWidth
            val cameraCenter = Offset(358.75f * u, 84.79f * u)

            drawCircle(
                color = Color(0xFF111111),
                radius = 22.5f * u,
                center = cameraCenter,
            )
            drawCircle(
                color = Color(0xFF8844FF).copy(alpha = 0.13333f),
                radius = 12.5f * u,
                center = cameraCenter,
            )
            drawCircle(
                color = Color(0xFF0044FF).copy(alpha = 0.26667f),
                radius = 7.5f * u,
                center = cameraCenter,
            )
        }
    }
}

/**
 * Transparent edge-to-edge Pixel status bar overlay rendered inside the `360dp` screen space.
 * The row is centered vertically at `y = 30.11dp` so the clock and status icons align with the
 * Pixel 10 Pro punch-hole camera, while `padding(start = 28.dp, end = 26.dp)` keeps them
 * comfortably clear of the deep rounded display corners.
 */
@Composable
private fun PixelStatusBarOverlay(
    darkScreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val barTint = if (darkScreen) {
        Color(0xFFF3F3F7)
    } else {
        Color(0xFF1B1B1F)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Pixel10ProStatusBarHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = 18.dp)
                .height(24.dp)
                .padding(start = 28.dp, end = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "9:41",
                color = barTint,
                fontSize = 13.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PixelCellularIcon(tint = barTint)
                PixelWifiIcon(tint = barTint)
                PixelBatteryIcon(tint = barTint)
            }
        }
    }
}

@Composable
private fun PixelCellularIcon(tint: Color) {
    Canvas(modifier = Modifier.size(width = 14.dp, height = 11.5.dp)) {
        val barCount = 4
        val gap = size.width * 0.12f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until barCount) {
            val fraction = 0.34f + (i * 0.22f)
            val h = size.height * fraction
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = tint,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
private fun PixelWifiIcon(tint: Color) {
    Canvas(modifier = Modifier.size(width = 15.dp, height = 11.5.dp)) {
        val cx = size.width / 2f
        val baseY = size.height * 0.88f
        val strokeWidth = 1.65.dp.toPx()

        // Bottom dot
        drawCircle(
            color = tint,
            radius = 1.35.dp.toPx(),
            center = Offset(cx, baseY - 0.5.dp.toPx()),
        )

        // Inner & outer Wi-Fi arcs
        val radii = listOf(4.2.dp.toPx(), 7.4.dp.toPx(), 10.6.dp.toPx())
        radii.forEach { r ->
            drawArc(
                color = tint,
                startAngle = -133f,
                sweepAngle = 86f,
                useCenter = false,
                topLeft = Offset(cx - r, baseY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun PixelBatteryIcon(tint: Color) {
    Canvas(modifier = Modifier.size(width = 22.dp, height = 11.5.dp)) {
        val strokeWidth = 1.35.dp.toPx()
        val nubWidth = 1.8.dp.toPx()
        val nubGap = 1.dp.toPx()
        val bodyWidth = size.width - nubWidth - nubGap
        val bodyHeight = size.height

        // Battery outline
        drawRoundRect(
            color = tint,
            topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
            size = Size(bodyWidth - strokeWidth, bodyHeight - strokeWidth),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = strokeWidth),
        )

        // Charge fill (~90%)
        val inset = strokeWidth * 1.45f
        val fillMaxWidth = (bodyWidth - inset * 2f).coerceAtLeast(0f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(fillMaxWidth * 0.90f, (bodyHeight - inset * 2f).coerceAtLeast(0f)),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )

        // Right positive terminal nub
        val nubHeight = bodyHeight * 0.44f
        drawRoundRect(
            color = tint.copy(alpha = 0.85f),
            topLeft = Offset(bodyWidth + nubGap, (bodyHeight - nubHeight) / 2f),
            size = Size(nubWidth, nubHeight),
            cornerRadius = CornerRadius(nubWidth / 2f, nubWidth / 2f),
        )
    }
}

@Composable
private fun GestureNavigationBarOverlay(
    darkScreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val pillColor = if (darkScreen) {
        Color.White.copy(alpha = 0.65f)
    } else {
        Color(0xFF1C1B1F).copy(alpha = 0.55f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Pixel10ProNavigationBarHeight),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = 8.dp)
                .width(108.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(pillColor),
        )
    }
}

/**
 * Wraps a raw tablet UI composable inside a Google Play Store 10-inch tablet marketing frame
 * (designed for a 960x600dp @ xhdpi -> 1920x1200px canvas).
 */
@Composable
fun PlayStoreTabletMarketingFrame(
    eyebrow: String,
    headline: String,
    subtitle: String,
    darkScreen: Boolean,
    backdropStyle: MarketingBackdropStyle = if (darkScreen) {
        MarketingBackdropStyle.MIDNIGHT_DARK
    } else {
        MarketingBackdropStyle.INDIGO_BRAND
    },
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backdropStyle.gradientColors)),
    ) {
        DecorativeAmbientGlow(
            glowPrimary = backdropStyle.glowPrimary,
            glowSecondary = backdropStyle.glowSecondary,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 40.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = backdropStyle.badgeContainerColor,
                ) {
                    Text(
                        text = eyebrow.uppercase(),
                        color = backdropStyle.badgeContentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                Text(
                    text = headline,
                    color = backdropStyle.titleColor,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                color = backdropStyle.subtitleColor,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(14.dp))

            TabletDeviceBezel(darkScreen = darkScreen) {
                ScaledViewport(
                    targetWidth = 960.dp,
                    targetHeight = 600.dp,
                    scale = 0.78f,
                ) {
                    SimulatedTabletScreenChrome(darkScreen = darkScreen) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun DecorativeAmbientGlow(
    glowPrimary: Color,
    glowSecondary: Color,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowPrimary, Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.12f),
                radius = size.maxDimension * 0.55f,
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.15f, size.height * 0.12f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowSecondary, Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.82f),
                radius = size.maxDimension * 0.55f,
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.88f, size.height * 0.82f),
        )
    }
}

@Composable
private fun TabletDeviceBezel(
    darkScreen: Boolean,
    modifier: Modifier = Modifier,
    screenContent: @Composable () -> Unit,
) {
    val outerShape = RoundedCornerShape(24.dp)
    val screenShape = RoundedCornerShape(16.dp)
    val bezelColor = if (darkScreen) Color(0xFF1F222D) else Color(0xFF14151B)
    val rimColor = if (darkScreen) Color(0x44FFFFFF) else Color(0x33FFFFFF)

    Box(
        modifier = modifier
            .shadow(elevation = 24.dp, shape = outerShape, clip = false)
            .clip(outerShape)
            .background(bezelColor)
            .border(width = 1.5.dp, color = rimColor, shape = outerShape)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(screenShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            screenContent()
        }
    }
}

/**
 * Adds a clean Android tablet status bar (9:41, network, Wi-Fi, battery) at the top
 * and a subtle gesture bar pill at the bottom for framed tablet screenshots.
 */
@Composable
private fun SimulatedTabletScreenChrome(
    darkScreen: Boolean,
    content: @Composable () -> Unit,
) {
    val barTint = if (darkScreen) Color.White.copy(alpha = 0.88f) else Color(0xFF1C1B1F).copy(alpha = 0.88f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "9:41",
                    color = barTint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1B1B1F).copy(alpha = if (darkScreen) 0.9f else 0.75f)),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SignalCellular4Bar,
                        contentDescription = null,
                        tint = barTint,
                        modifier = Modifier.size(13.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = barTint,
                        modifier = Modifier.size(13.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.BatteryFull,
                        contentDescription = null,
                        tint = barTint,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                content()
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
                .width(108.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(barTint.copy(alpha = 0.45f)),
        )
    }
}

/**
 * Measures [content] at the exact logical device size ([targetWidth] x [targetHeight])
 * and scales it visually by [scale] so layout, typography, and breakpoints remain authentic.
 */
@Composable
private fun ScaledViewport(
    targetWidth: Dp,
    targetHeight: Dp,
    scale: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier.size(targetWidth * scale, targetHeight * scale),
    ) { measurables, _ ->
        val w = targetWidth.roundToPx()
        val h = targetHeight.roundToPx()
        val placeable = measurables.first().measure(Constraints.fixed(w, h))
        layout((w * scale).roundToInt(), (h * scale).roundToInt()) {
            placeable.placeRelativeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}
