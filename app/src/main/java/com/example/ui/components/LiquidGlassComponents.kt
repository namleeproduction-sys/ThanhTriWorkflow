package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltDeep
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanIce
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBevelShadow
import com.example.ui.theme.GlassBodyDark
import com.example.ui.theme.GlassBodyElevated
import com.example.ui.theme.GlassFrostBottom
import com.example.ui.theme.GlassFrostTop
import com.example.ui.theme.GlassRimCyan
import com.example.ui.theme.GlassRimViolet
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.GlassWellDark
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RoseContainerDark
import com.example.ui.theme.RoseError
import com.example.ui.theme.VioletIridescent

/**
 * Full-bleed 3D Liquid Glass refractive backdrop.
 * Uses drawWithCache so volumetric caustic radial gradients and optical contrast veil
 * are allocated once per viewport size with zero per-frame GPU shader churn.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // Bespoke 3D Liquid Glass fluid sculpture artwork
        Image(
            painter = painterResource(id = R.drawable.img_liquid_glass_bg_1797272830637),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.58f,
            modifier = Modifier.fillMaxSize()
        )

        // Pre-cached volumetric caustic glows + contrast veil (zero per-frame shader allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cyanCenter = Offset(w * 0.20f, h * 0.14f)
                    val cyanRadius = (w * 0.72f).coerceAtLeast(1f)
                    val cyanBrush = Brush.radialGradient(
                        colors = listOf(
                            CyanBright.copy(alpha = 0.22f),
                            CobaltPrimary.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        center = cyanCenter,
                        radius = cyanRadius
                    )

                    val violetCenter = Offset(w * 0.82f, h * 0.56f)
                    val violetRadius = (w * 0.74f).coerceAtLeast(1f)
                    val violetBrush = Brush.radialGradient(
                        colors = listOf(
                            VioletIridescent.copy(alpha = 0.18f),
                            CobaltDeep.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = violetCenter,
                        radius = violetRadius
                    )

                    val bottomCenter = Offset(w * 0.34f, h * 0.90f)
                    val bottomRadius = (w * 0.62f).coerceAtLeast(1f)
                    val bottomBrush = Brush.radialGradient(
                        colors = listOf(
                            CobaltBright.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = bottomCenter,
                        radius = bottomRadius
                    )

                    val veilBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0x88040916),
                            Color(0x5A060E21),
                            Color(0x9E040916),
                        )
                    )

                    onDrawBehind {
                        drawCircle(brush = cyanBrush, radius = cyanRadius, center = cyanCenter)
                        drawCircle(brush = violetBrush, radius = violetRadius, center = violetCenter)
                        drawCircle(brush = bottomBrush, radius = bottomRadius, center = bottomCenter)
                        drawRect(brush = veilBrush)
                    }
                }
        )

        content()
    }
}

/**
 * Raised 3D Extruded Liquid Glass Surface.
 * All shapes, gradients, and specular highlight shaders are cached via remember + drawWithCache
 * for buttery 60fps scrolling in LazyColumn.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentColor: Color = CyanBright,
    elevated: Boolean = false,
    depthThickness: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val baseFill = if (elevated) GlassBodyElevated else GlassBodyDark

    val pedestalBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.22f),
                GlassBevelShadow,
                Color(0xE602050F)
            )
        )
    }
    val bodyBrush = remember(accentColor, elevated) {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = if (elevated) 0.18f else 0.12f),
                accentColor.copy(alpha = if (elevated) 0.13f else 0.08f),
                GlassFrostBottom,
                VioletIridescent.copy(alpha = 0.07f),
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 900f)
        )
    }
    val borderBrush = remember(accentColor, elevated) {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = if (elevated) 0.60f else 0.46f),
                accentColor.copy(alpha = 0.44f),
                GlassSpecularWhite.copy(alpha = 0.10f),
                GlassRimViolet.copy(alpha = 0.36f),
            ),
            start = Offset(0f, 0f),
            end = Offset(800f, 800f)
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (elevated) 10.dp else 6.dp,
                shape = shape,
                ambientColor = accentColor.copy(alpha = 0.28f),
                spotColor = Color(0xFF00081A)
            )
            .clip(shape)
            .background(pedestalBrush)
            .padding(bottom = depthThickness)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(baseFill)
                .background(bodyBrush)
                .drawWithCache {
                    val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                    val insetPx = 1.dp.toPx()
                    val highlightHeight = (size.height * 0.26f).coerceIn(18.dp.toPx(), 48.dp.toPx())
                    val topSheenBrush = Brush.verticalGradient(
                        colors = listOf(
                            GlassSpecularWhite.copy(alpha = if (elevated) 0.20f else 0.14f),
                            GlassSpecularWhite.copy(alpha = 0.03f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = highlightHeight
                    )
                    val bottomBounceBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = 0.40f),
                            VioletIridescent.copy(alpha = 0.26f),
                            Color.Transparent
                        )
                    )
                    val bounceStartX = cornerRadius.toPx().coerceAtMost(size.width * 0.4f)
                    val bounceEndX = (size.width - bounceStartX).coerceAtLeast(bounceStartX)
                    val bounceY = size.height - insetPx
                    val strokePx = 1.3.dp.toPx()

                    onDrawWithContent {
                        drawContent()
                        drawRoundRect(
                            brush = topSheenBrush,
                            topLeft = Offset(insetPx, insetPx),
                            size = Size((size.width - insetPx * 2f).coerceAtLeast(0f), highlightHeight),
                            cornerRadius = cr
                        )
                        drawLine(
                            brush = bottomBounceBrush,
                            start = Offset(bounceStartX, bounceY),
                            end = Offset(bounceEndX, bounceY),
                            strokeWidth = strokePx
                        )
                    }
                }
                .border(width = 1.15.dp, brush = borderBrush, shape = shape)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Recessed 3D Glass Pocket for nested metrics, KPIs, and content wells.
 */
@Composable
fun LiquidGlassInsetWell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    accentColor: Color = CyanBright,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val bgBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                GlassWellDark,
                accentColor.copy(alpha = 0.08f),
                Color(0xA60A152D)
            )
        )
    }
    val borderBrush = remember(accentColor) {
        Brush.linearGradient(
            colors = listOf(
                Color(0x4D020612),
                accentColor.copy(alpha = 0.34f),
                GlassSpecularWhite.copy(alpha = 0.26f),
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Tactile 3D Raised Liquid Crystal Primary CTA Button.
 * Uses pure GPU graphicsLayer transforms on press (zero relayout) and cached specular brushes.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 18.dp,
    startColor: Color = CyanBright,
    endColor: Color = CobaltPrimary,
    contentColor: Color = Color.White,
    height: Dp = 52.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "glass_btn_scale"
    )
    val pressOffsetY by animateFloatAsState(
        targetValue = if (pressed && enabled) 2.5f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "glass_btn_offset"
    )

    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val lipBrush = remember(endColor) {
        Brush.verticalGradient(colors = listOf(endColor.copy(alpha = 0.95f), Color(0xFF0B2361)))
    }
    val surfaceBrush = remember(startColor, endColor) {
        Brush.linearGradient(colors = listOf(startColor, endColor, Color(0xFF3B4EE8)))
    }
    val rimBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.76f),
                CyanIce.copy(alpha = 0.45f),
                GlassSpecularWhite.copy(alpha = 0.18f),
            )
        )
    }
    val effectiveAlpha = if (enabled) 1f else 0.44f

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = pressOffsetY
                alpha = effectiveAlpha
            }
            .shadow(
                elevation = if (enabled) 8.dp else 2.dp,
                shape = shape,
                ambientColor = startColor.copy(alpha = 0.45f),
                spotColor = endColor.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(lipBrush)
            .padding(bottom = 3.dp)
            .clip(shape)
            .background(surfaceBrush)
            .drawWithCache {
                val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                val sheenHeight = size.height * 0.50f
                val sheenBrush = Brush.verticalGradient(
                    colors = listOf(
                        GlassSpecularWhite.copy(alpha = 0.42f),
                        GlassSpecularWhite.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = sheenHeight
                )
                val insetX = 2.dp.toPx()
                val insetY = 1.dp.toPx()
                onDrawBehind {
                    drawRoundRect(
                        brush = sheenBrush,
                        topLeft = Offset(insetX, insetY),
                        size = Size((size.width - insetX * 2f).coerceAtLeast(0f), sheenHeight),
                        cornerRadius = cr
                    )
                }
            }
            .border(width = 1.1.dp, brush = rimBrush, shape = shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

/**
 * Frosted 3D Translucent Tonal / Secondary Glass Button with zero-relayout GPU press physics.
 */
@Composable
fun LiquidGlassTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    tint: Color = CyanBright,
    height: Dp = 46.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "tonal_glass_scale"
    )

    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val fillBrush = remember(tint) {
        Brush.linearGradient(
            colors = listOf(
                tint.copy(alpha = 0.28f),
                GlassBodyElevated.copy(alpha = 0.85f),
                tint.copy(alpha = 0.14f)
            )
        )
    }
    val rimBrush = remember(tint) {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.48f),
                tint.copy(alpha = 0.44f),
                GlassSpecularWhite.copy(alpha = 0.12f)
            )
        )
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .shadow(
                elevation = if (enabled) 5.dp else 1.dp,
                shape = shape,
                ambientColor = tint.copy(alpha = 0.22f),
                spotColor = Color(0xFF020612)
            )
            .clip(shape)
            .background(Color(0xC2050D1F))
            .padding(bottom = 2.dp)
            .clip(shape)
            .background(fillBrush)
            .drawWithCache {
                val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                val sheenHeight = size.height * 0.48f
                val sheenBrush = Brush.verticalGradient(
                    colors = listOf(
                        GlassSpecularWhite.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = sheenHeight
                )
                onDrawBehind {
                    drawRoundRect(
                        brush = sheenBrush,
                        topLeft = Offset.Zero,
                        size = Size(size.width, sheenHeight),
                        cornerRadius = cr
                    )
                }
            }
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = tint),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides Color(0xFFF0F9FF)) {
            Row(
                modifier = Modifier.padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

/**
 * 3D Spherical Raised Glass Orb for Icon Buttons and Feature Badges.
 */
@Composable
fun LiquidGlassIconOrb(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    accentColor: Color = CyanBright,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && onClick != null) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "orb_scale"
    )

    val radialBrush = remember(accentColor) {
        Brush.radialGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.34f),
                accentColor.copy(alpha = 0.28f),
                GlassBodyDark
            ),
            center = Offset(24f, 18f),
            radius = 120f
        )
    }
    val rimBrush = remember(accentColor) {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.66f),
                accentColor.copy(alpha = 0.40f),
                GlassSpecularWhite.copy(alpha = 0.12f)
            )
        )
    }

    val clickModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = false, color = accentColor),
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(clickModifier)
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                ambientColor = accentColor.copy(alpha = 0.35f),
                spotColor = Color(0xFF010510)
            )
            .clip(CircleShape)
            .background(Color(0xCC040A19))
            .padding(bottom = 2.dp)
            .clip(CircleShape)
            .background(radialBrush)
            .border(width = 1.15.dp, brush = rimBrush, shape = CircleShape),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Glowing 3D Liquid Glass Feedback Banner (Error or Success).
 */
@Composable
fun LiquidGlassBanner(
    isError: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val accent = if (isError) RoseError else EmeraldSuccess
    val tintBg = if (isError) RoseContainerDark.copy(alpha = 0.82f) else EmeraldContainerDark.copy(alpha = 0.82f)
    val shape = remember { RoundedCornerShape(16.dp) }
    val sheenBrush = remember {
        Brush.linearGradient(colors = listOf(GlassFrostTop.copy(alpha = 0.18f), Color.Transparent))
    }
    val borderStroke = remember(accent) {
        BorderStroke(
            1.1.dp,
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.72f),
                    GlassSpecularWhite.copy(alpha = 0.30f),
                    accent.copy(alpha = 0.35f)
                )
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 5.dp,
                shape = shape,
                ambientColor = accent.copy(alpha = 0.28f),
                spotColor = Color(0xFF020612)
            )
            .clip(shape)
            .background(tintBg)
            .background(sheenBrush)
            .border(borderStroke, shape = shape)
            .padding(14.dp),
        content = content
    )
}

@Composable
fun liquidGlassTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color(0x9E081228),
    unfocusedContainerColor = Color(0x7A060E21),
    disabledContainerColor = Color(0x55060E21),
    focusedBorderColor = CyanBright,
    unfocusedBorderColor = Color(0x52B8D8FF),
    focusedLabelColor = CyanIce,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = CyanBright,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun liquidGlassFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = Color(0x8C0A1530),
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = CobaltPrimary.copy(alpha = 0.42f),
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = CyanIce,
)

@Composable
fun liquidGlassFilterChipBorder(selected: Boolean): BorderStroke = remember(selected) {
    BorderStroke(
        width = if (selected) 1.25.dp else 1.dp,
        brush = if (selected) {
            Brush.linearGradient(
                listOf(GlassSpecularWhite.copy(alpha = 0.7f), CyanBright, VioletIridescent.copy(alpha = 0.6f))
            )
        } else {
            Brush.linearGradient(
                listOf(GlassSpecularWhite.copy(alpha = 0.25f), GlassRimCyan.copy(alpha = 0.18f))
            )
        }
    )
}

@Composable
fun liquidGlassSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = CyanBright.copy(alpha = 0.72f),
    checkedBorderColor = GlassSpecularWhite.copy(alpha = 0.55f),
    uncheckedThumbColor = Color(0xFFCBD5E1),
    uncheckedTrackColor = Color(0x880B1733),
    uncheckedBorderColor = Color(0x44FFFFFF)
)
