package app.lawnchair.ui.preferences.destinations

import android.content.Intent
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.lawnchair.cards.PlayerCardController
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.ui.preferences.components.controls.ChoiceCard
import app.lawnchair.ui.preferences.components.controls.ChoiceCardsPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R

/** Cards shown inside the app drawer. The media player is the first one. */
@Composable
fun CardsPreferences(modifier: Modifier = Modifier) {
    val prefs = preferenceManager()
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(PlayerCardController.hasAccess(context)) }
    LifecycleResumeEffect(context) {
        hasAccess = PlayerCardController.hasAccess(context)
        onPauseOrDispose {}
    }
    PreferenceLayout(
        label = stringResource(id = R.string.solina_cards_label),
        modifier = modifier,
    ) {
        val enabled = prefs.cardsPlayerEnabled.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.solina_cards_player_label)) {
            SwitchPreference(
                adapter = enabled,
                label = stringResource(id = R.string.solina_cards_player_switch),
                description = stringResource(id = R.string.solina_cards_player_summary),
            )
            ExpandAndShrink(visible = enabled.state.value && !hasAccess) {
                ClickablePreference(
                    label = stringResource(id = R.string.solina_cards_access_label),
                    subtitle = stringResource(id = R.string.solina_cards_access_summary),
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                )
            }
        }
        ExpandAndShrink(visible = enabled.state.value) {
            PreferenceGroup(heading = stringResource(id = R.string.style)) {
                val style = prefs.cardsPlayerStyle.getAdapter()
                ChoiceCardsPreference(
                    label = stringResource(id = R.string.solina_cards_color_label),
                    choices = listOf(
                        ChoiceCard("surface", stringResource(R.string.solina_cards_color_surface), Icons.Rounded.LightMode),
                        ChoiceCard("accent", stringResource(R.string.solina_cards_color_accent), Icons.Rounded.Palette),
                        ChoiceCard("dark", stringResource(R.string.solina_cards_color_dark), Icons.Rounded.DarkMode),
                    ),
                    value = style.state.value,
                    onValueChange = style::onChange,
                )
                val progress = prefs.cardsPlayerProgress.getAdapter()
                ChoiceCardsPreference(
                    label = stringResource(id = R.string.solina_cards_progress_label),
                    choices = listOf(
                        ChoiceCard("wavy", stringResource(R.string.solina_cards_progress_wavy), Icons.Rounded.Waves),
                        ChoiceCard("line", stringResource(R.string.solina_cards_progress_line), Icons.Rounded.LinearScale),
                        ChoiceCard("none", stringResource(R.string.solina_cards_progress_none), Icons.Rounded.Remove),
                    ),
                    value = progress.state.value,
                    onValueChange = progress::onChange,
                )
                SwitchPreference(
                    adapter = prefs.cardsPlayerArtwork.getAdapter(),
                    label = stringResource(id = R.string.solina_cards_artwork_label),
                )
                SliderPreference(
                    label = stringResource(id = R.string.drawer_caddy_card_radius_label),
                    adapter = prefs.cardsPlayerCorner.getAdapter(),
                    step = 2,
                    valueRange = 8..36,
                    showUnit = "dp",
                )
            }
        }
    }
}
