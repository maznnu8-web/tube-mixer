package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.PuzzleEngine
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassCardFill
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.LabThemeStyle
import com.example.ui.theme.LiquidColor
import com.example.ui.theme.SecondaryCyan
import com.example.ui.theme.TertiaryPink
import com.example.ui.theme.TubeSkinStyle

@Composable
fun AmbientBackground(
    labTheme: LabThemeStyle,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "ambient_blobs")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "blob_scale",
    )

    val bgColor by animateColorAsState(
        targetValue = labTheme.backgroundColor,
        animationSpec = tween(400),
        label = "bg_color",
    )
    val blobOne by animateColorAsState(targetValue = labTheme.blobOne, animationSpec = tween(400), label = "b1")
    val blobTwo by animateColorAsState(targetValue = labTheme.blobTwo, animationSpec = tween(400), label = "b2")
    val blobThree by animateColorAsState(targetValue = labTheme.blobThree, animationSpec = tween(400), label = "b3")

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blobOne, Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.08f),
                radius = size.width * 0.62f * pulse,
            ),
            radius = size.width * 0.62f * pulse,
            center = Offset(size.width * 0.12f, size.height * 0.08f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blobTwo, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.42f),
                radius = size.width * 0.68f * (2.07f - pulse),
            ),
            radius = size.width * 0.68f * (2.07f - pulse),
            center = Offset(size.width * 0.92f, size.height * 0.42f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blobThree, Color.Transparent),
                center = Offset(size.width * 0.35f, size.height * 0.92f),
                radius = size.width * 0.58f * pulse,
            ),
            radius = size.width * 0.58f * pulse,
            center = Offset(size.width * 0.35f, size.height * 0.92f),
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderColor: Color = GlassBorderLight,
    fillColor: Color = GlassCardFill,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = fillColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
    ) {
        Column(content = content)
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderColor: Color = GlassBorderLight,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = GlassPanelFill,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp,
        content = content,
    )
}

@Composable
fun StarRow(
    stars: Int,
    maxStars: Int = 3,
    starSize: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 1..maxStars) {
            val filled = i <= stars
            Icon(
                imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (filled) TertiaryPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                modifier = Modifier.size(starSize),
            )
        }
    }
}

@Composable
fun TestTubeItem(
    index: Int,
    segments: List<LiquidColor>,
    skin: TubeSkinStyle,
    isSelected: Boolean,
    isHintSource: Boolean,
    isHintTarget: Boolean,
    errorShakeTick: Int,
    tubeWidth: Dp,
    tubeHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liftOffset by animateDpAsState(
        targetValue = if (isSelected) (-14).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tube_lift",
    )

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(errorShakeTick) {
        if (errorShakeTick > 0) {
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(10f, tween(55))
            shakeOffset.animateTo(-10f, tween(55))
            shakeOffset.animateTo(7f, tween(50))
            shakeOffset.animateTo(-5f, tween(50))
            shakeOffset.animateTo(0f, tween(45))
        }
    }

    val hintTransition = rememberInfiniteTransition(label = "hint_pulse")
    val hintAlpha by hintTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hint_alpha",
    )

    val baseBorder = when (skin) {
        TubeSkinStyle.GLASS -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        TubeSkinStyle.METAL -> Color(0xFF94A3B8).copy(alpha = 0.85f)
        TubeSkinStyle.NEON -> SecondaryCyan.copy(alpha = 0.72f)
    }
    val borderColor = when {
        isSelected -> SecondaryCyan
        isHintSource -> TertiaryPink.copy(alpha = hintAlpha)
        isHintTarget -> SecondaryCyan.copy(alpha = hintAlpha)
        else -> baseBorder
    }

    val borderWidth = if (isSelected || isHintSource || isHintTarget || skin == TubeSkinStyle.NEON) 2.2.dp else 1.8.dp
    val tubeFill = when (skin) {
        TubeSkinStyle.GLASS -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
        TubeSkinStyle.METAL -> Color(0xFF1E293B).copy(alpha = 0.8f)
        TubeSkinStyle.NEON -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f)
    }

    val tubeShape = RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 6.dp,
        bottomStart = 24.dp,
        bottomEnd = 24.dp,
    )

    val description = buildString {
        append("Tube ${index + 1}, ")
        if (segments.isEmpty()) append("empty")
        else append(segments.joinToString(", ") { it.displayName })
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .offset(x = shakeOffset.value.dp, y = liftOffset)
            .testTag("tube_$index")
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        // Glass / Metallic Collar Lip
        Box(
            modifier = Modifier
                .width(tubeWidth + 8.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    when (skin) {
                        TubeSkinStyle.METAL -> Color(0xFF64748B)
                        TubeSkinStyle.NEON -> SecondaryCyan.copy(alpha = 0.35f)
                        TubeSkinStyle.GLASS -> Color.White.copy(alpha = 0.14f)
                    }
                )
                .border(1.2.dp, borderColor, RoundedCornerShape(50)),
        )

        // Tube Body
        Box(
            modifier = Modifier
                .width(tubeWidth)
                .height(tubeHeight)
                .then(
                    if (isSelected || skin == TubeSkinStyle.NEON) {
                        Modifier.shadow(
                            elevation = if (isSelected) 14.dp else 8.dp,
                            shape = tubeShape,
                            ambientColor = SecondaryCyan,
                            spotColor = SecondaryCyan,
                        )
                    } else Modifier
                )
                .clip(tubeShape)
                .background(tubeFill)
                .border(borderWidth, borderColor, tubeShape)
                .padding(horizontal = 5.dp, vertical = 6.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
            ) {
                // Render from top slot down to bottom slot so slot 0 sits at the bottom
                for (slot in (PuzzleEngine.TUBE_CAPACITY - 1) downTo 0) {
                    val liquid = segments.getOrNull(slot)
                    val isBottomSlot = slot == 0
                    val segmentShape = if (isBottomSlot) {
                        RoundedCornerShape(
                            topStart = 8.dp,
                            topEnd = 8.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 18.dp,
                        )
                    } else {
                        RoundedCornerShape(8.dp)
                    }

                    if (liquid != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(segmentShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            liquid.highlightColor.copy(alpha = 0.9f),
                                            liquid.color,
                                            liquid.color.copy(alpha = 0.85f),
                                        )
                                    )
                                ),
                        ) {
                            // Specular top meniscus highlight
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(Color.White.copy(alpha = 0.35f)),
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            // Subtle vertical glass sheen overlay
            Box(
                modifier = Modifier
                    .padding(start = 4.dp, top = 8.dp, bottom = 14.dp)
                    .width(4.dp)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f)),
            )
        }
    }
}
