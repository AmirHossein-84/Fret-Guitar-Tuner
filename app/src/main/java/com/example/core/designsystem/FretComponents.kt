package com.example.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

// Give the dialog a key target before the first Tab, then intercept Escape from its children.
fun Modifier.dismissOnEscape(onDismiss: () -> Unit): Modifier = composed {
    val focus = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(focus) { focus.requestFocus() }
    this.onPreviewKeyEvent { event ->
        if (event.key != Key.Escape) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyUp) onDismiss()
        true
    }.focusRequester(focus).focusTarget()
}

@Composable
fun FretWordmark(
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val typography = FretTheme.typography
    val base = stringResource(R.string.brand_wordmark_base)
    val dot = stringResource(R.string.brand_wordmark_dot)

    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = colors.textPrimary)) {
                append(base)
            }
            withStyle(SpanStyle(color = colors.accent)) {
                append(dot)
            }
        },
        style = typography.wordmark,
        modifier = modifier.testTag("fret_wordmark"),
    )
}

@Composable
fun FretSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = FretTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = FretTheme.typography.sectionLabel,
            color = colors.textMuted,
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun FretSurfacePanel(
    modifier: Modifier = Modifier,
    backgroundColor: Color = FretTheme.colors.surface,
    borderColor: Color = FretTheme.colors.border,
    cornerRadius: Dp = FretSpacing.radiusMd,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

@Composable
fun <T> FretSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    testTagPrefix: String = "segment",
) {
    val colors = FretTheme.colors
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    val shape = RoundedCornerShape(FretSpacing.radiusSm)

    BoxWithConstraints(
        modifier = modifier
            .height(height.coerceAtLeast(48.dp))
            .clip(shape)
            .background(colors.backgroundSecondary)
            .border(1.dp, colors.border, shape)
            .padding(2.dp),
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "segment_thumb_offset",
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp)),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.textSecondary,
                    animationSpec = tween(FretSpacing.ANIM_FAST_MS),
                    label = "segment_text_color",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("${testTagPrefix}_${labelFor(option).lowercase().replace(" ", "_")}")
                        .semantics {
                            selected = isSelected
                        }
                        .clickable(
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = colors.accent),
                            onClick = { onSelect(option) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelFor(option),
                        style = FretTheme.typography.sectionLabel,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun FretHardwareToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "hardware_toggle",
) {
    val colors = FretTheme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accentSubtle else colors.backgroundSecondary,
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "toggle_track",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colors.accent.copy(alpha = 0.7f) else colors.border,
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "toggle_border",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.textMuted,
        animationSpec = tween(FretSpacing.ANIM_FAST_MS),
        label = "toggle_thumb",
    )
    val thumbFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "toggle_pos",
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = FretSpacing.minTouchTarget, minHeight = FretSpacing.minTouchTarget)
            .testTag(testTag)
            .semantics {
                stateDescription = if (checked) "On" else "Off"
            }
            .clickable(
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val trackShape = RoundedCornerShape(50)
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(26.dp)
                .clip(trackShape)
                .background(trackColor)
                .border(1.dp, borderColor, trackShape)
                .padding(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = (22.dp) * thumbFraction)
                    .size(20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(thumbColor),
            )
        }
    }
}

@Composable
fun FretTechnicalChip(
    label: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (highlighted) colors.accentSubtle else colors.backgroundSecondary)
            .border(
                width = 1.dp,
                color = if (highlighted) colors.accent.copy(alpha = 0.55f) else colors.borderSubtle,
                shape = shape,
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FretTheme.typography.technicalChip,
            color = if (highlighted) colors.accent else colors.textSecondary,
        )
    }
}

@Composable
fun FretHairlineDivider(
    modifier: Modifier = Modifier,
    color: Color = FretTheme.colors.borderSubtle,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}

@Composable
fun FretPrecisionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    testTag: String = "fret_button",
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = FretTheme.colors
    val shape = RoundedCornerShape(FretSpacing.radiusSm)
    val bg = when {
        !enabled -> colors.surface
        accent -> colors.accent
        else -> colors.surfaceElevated
    }
    val fg = when {
        !enabled -> colors.textMuted
        accent -> colors.onAccent
        else -> colors.textPrimary
    }
    val border = when {
        !enabled -> colors.borderSubtle
        accent -> colors.accent
        else -> colors.border
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .testTag(testTag)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = if (accent) colors.onAccent else colors.accent),
                onClick = onClick,
            )
            .padding(horizontal = FretSpacing.lg, vertical = FretSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(FretSpacing.sm))
        }
        Text(
            text = text,
            style = FretTheme.typography.titleMedium,
            color = fg,
        )
    }
}

@Composable
fun FretPrecisionGridBackground(
    modifier: Modifier = Modifier,
    lineColor: Color = FretTheme.colors.gridLine,
    centerAxisColor: Color = FretTheme.colors.border,
) {
    Canvas(modifier = modifier) {
        val step = 18.dp.toPx()
        val centerX = size.width / 2f

        var x = centerX
        while (x < size.width) {
            drawLine(
                color = lineColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 0.8f,
            )
            x += step
        }
        x = centerX - step
        while (x > 0f) {
            drawLine(
                color = lineColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 0.8f,
            )
            x -= step
        }

        var y = 0f
        while (y < size.height) {
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 0.8f,
            )
            y += step
        }

        drawLine(
            color = centerAxisColor,
            start = Offset(centerX, 0f),
            end = Offset(centerX, size.height),
            strokeWidth = 1.2f,
            cap = StrokeCap.Butt,
        )
    }
}
