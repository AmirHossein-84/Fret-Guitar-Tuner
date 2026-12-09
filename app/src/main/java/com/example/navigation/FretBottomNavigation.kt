package com.example.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.FretHairlineDivider
import com.example.core.designsystem.FretSpacing
import com.example.core.designsystem.FretTheme
import com.example.core.designsystem.MetronomeNavIcon
import com.example.core.designsystem.TunerNavIcon
import com.example.core.designsystem.TuningsNavIcon

object FretRoutes {
    const val TUNER = "tuner"
    const val TUNINGS = "tunings"
    const val METRONOME = "metronome"
    const val SETTINGS = "settings"
}

enum class FretTopDestination(
    val route: String,
    val labelRes: Int,
    val testTag: String,
) {
    TUNER(FretRoutes.TUNER, R.string.nav_tuner, "nav_tuner"),
    TUNINGS(FretRoutes.TUNINGS, R.string.nav_tunings, "nav_tunings"),
    METRONOME(FretRoutes.METRONOME, R.string.nav_metronome, "nav_metronome"),
}

@Composable
fun FretBottomNavigation(
    currentRoute: String?,
    onNavigate: (FretTopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FretTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.backgroundSecondary)
            .navigationBarsPadding(),
    ) {
        FretHairlineDivider(color = colors.borderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FretSpacing.lg, vertical = FretSpacing.sm),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FretTopDestination.entries.forEach { destination ->
                val isSelected = currentRoute == destination.route
                val tint by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.textMuted,
                    animationSpec = tween(FretSpacing.ANIM_FAST_MS),
                    label = "nav_tint",
                )
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) colors.accentSubtle else colors.backgroundSecondary,
                    animationSpec = tween(FretSpacing.ANIM_FAST_MS),
                    label = "nav_bg",
                )
                val label = stringResource(destination.labelRes)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = FretSpacing.minTouchTarget)
                        .clip(RoundedCornerShape(FretSpacing.radiusSm))
                        .background(pillBg)
                        .testTag(destination.testTag)
                        .semantics {
                            selected = isSelected
                        }
                        .clickable(
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = colors.accent),
                            onClick = { onNavigate(destination) },
                        )
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (isSelected) colors.accent else colors.backgroundSecondary),
                    )
                    Spacer(Modifier.height(5.dp))
                    when (destination) {
                        FretTopDestination.TUNER -> TunerNavIcon(color = tint, active = isSelected)
                        FretTopDestination.TUNINGS -> TuningsNavIcon(color = tint, active = isSelected)
                        FretTopDestination.METRONOME -> MetronomeNavIcon(color = tint, active = isSelected)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = FretTheme.typography.navLabel,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
