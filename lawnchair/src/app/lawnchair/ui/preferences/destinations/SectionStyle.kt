/*
 * Copyright 2026, Solina-Projects
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.destinations

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.launcher3.R

/** Colour, drawing and icon shared by a category's tile and the pages behind it. */
internal enum class SectionStyle(
    val accent: Color,
    val art: DashboardArt,
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
) {
    Appearance(Color(0xFF4F8EF7), DashboardArt.Palette, R.drawable.ic_general, R.string.settings_appearance_label),
    Home(Color(0xFF26A69A), DashboardArt.HomeGrid, R.drawable.ic_home_screen, R.string.home_screen_label),
    Dock(Color(0xFF7E57C2), DashboardArt.Dock, R.drawable.ic_dock, R.string.dock_label),
    Drawer(Color(0xFF42A5F5), DashboardArt.Drawer, R.drawable.ic_apps, R.string.app_drawer_label),
    Cards(Color(0xFF26C6DA), DashboardArt.Cards, R.drawable.ic_card_play, R.string.solina_cards_label),
    Search(Color(0xFFEC407A), DashboardArt.Search, R.drawable.ic_search, R.string.search_bar_label),
    Motion(Color(0xFF66BB6A), DashboardArt.Motion, R.drawable.ic_gestures, R.string.settings_motion_label),
    System(Color(0xFFEF5350), DashboardArt.Shield, R.drawable.ic_lock, R.string.settings_system_label),
    Folders(Color(0xFFFF8A65), DashboardArt.Folders, R.drawable.ic_folder, R.string.folders_label),
    Smartspace(Color(0xFF26A69A), DashboardArt.HomeGrid, R.drawable.ic_home_screen, R.string.smartspace_widget),
    Gestures(Color(0xFF66BB6A), DashboardArt.Motion, R.drawable.ic_gestures, R.string.gestures_label),
    About(Color(0xFFFFA000), DashboardArt.About, R.drawable.ic_about, R.string.about_solina_label),
}

/** Headings, switches and sliders of a section take the colour of its tile. */
@Composable
internal fun SectionTheme(
    style: SectionStyle,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme
    val dark = base.surface.luminance() < 0.5f
    val primary = lerp(style.accent, if (dark) Color.White else Color.Black, if (dark) 0.35f else 0.3f)
    val container = lerp(base.surface, style.accent, 0.3f)
    MaterialTheme(
        colorScheme = base.copy(
            primary = primary,
            onPrimary = if (dark) Color.Black else Color.White,
            primaryContainer = container,
            onPrimaryContainer = base.onSurface,
            secondaryContainer = container,
            onSecondaryContainer = base.onSurface,
        ),
        content = content,
    )
}

/** The banner at the top of a section, with one line on how things are set now. */
@Composable
internal fun SectionHeader(
    style: SectionStyle,
    status: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val base = colors.surfaceContainer
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(listOf(lerp(base, style.accent, 0.34f), lerp(base, style.accent, 0.08f))),
            )
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(style.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(style.icon),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
            ) {
                drawArt(style.art, style.accent)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(style.title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}
