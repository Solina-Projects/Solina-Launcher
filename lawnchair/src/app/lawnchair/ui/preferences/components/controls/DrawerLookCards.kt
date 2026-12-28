package app.lawnchair.ui.preferences.components.controls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lawnchair.allapps.DrawerLook
import app.lawnchair.ui.preferences.components.layout.searchHighlight
import app.lawnchair.ui.util.bottomSheetHandler
import com.android.launcher3.R
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

private class Look(val id: String, val title: Int, val summary: Int)

private val looks = listOf(
    Look(DrawerLook.PRESET_GLASS, R.string.drawer_look_glass, R.string.drawer_look_glass_summary),
    Look(DrawerLook.PRESET_MINIMAL, R.string.drawer_look_minimal, R.string.drawer_look_minimal_summary),
    Look(DrawerLook.PRESET_COLORFUL, R.string.drawer_look_colorful, R.string.drawer_look_colorful_summary),
)

/** The ready-made drawer looks as miniature drawers. Picking one asks before overwriting settings. */
@Composable
fun DrawerLookCards(
    selected: String,
    onApply: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheet = bottomSheetHandler
    val haptics = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .height(IntrinsicSize.Max)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            looks.forEach { look ->
                val isSelected = selected == look.id
                val title = stringResource(look.title)
                val confirmation = stringResource(R.string.drawer_look_confirm)
                Surface(
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = MaterialTheme.shapes.large,
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .searchHighlight(title),
                ) {
                    Column(
                        modifier = Modifier
                            .selectable(selected = isSelected, role = Role.RadioButton) {
                                haptics.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                                sheet.show {
                                    PreferenceClickConfirmation(
                                        title = title,
                                        text = confirmation,
                                        onDismissRequest = { sheet.hide() },
                                        onConfirm = { onApply(look.id) },
                                    )
                                }
                            }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LookMiniature(look.id)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(text = title, style = MaterialTheme.typography.labelLarge)
                        }
                        Text(
                            text = stringResource(look.summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LookMiniature(id: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val glass = id == DrawerLook.PRESET_GLASS
    val minimal = id == DrawerLook.PRESET_MINIMAL
    val background = when {
        glass -> Brush.linearGradient(listOf(colors.primary.copy(alpha = 0.55f), colors.tertiary.copy(alpha = 0.35f)))
        minimal -> Brush.linearGradient(listOf(colors.surface, colors.surface))
        else -> Brush.linearGradient(listOf(colors.tertiaryContainer, colors.secondaryContainer))
    }
    val pill = when {
        glass -> Color.White.copy(alpha = 0.55f)
        minimal -> colors.surfaceVariant
        else -> colors.surface
    }
    val dots = if (minimal) {
        listOf(colors.outline, colors.outline, colors.outline)
    } else {
        listOf(colors.primary, colors.tertiary, colors.secondary)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .background(pill, CircleShape),
        )
        repeat(2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (minimal) Color.Transparent else pill, RoundedCornerShape(if (glass) 10.dp else 14.dp))
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                dots.forEach { color ->
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(color, CircleShape),
                    )
                }
            }
        }
    }
}
