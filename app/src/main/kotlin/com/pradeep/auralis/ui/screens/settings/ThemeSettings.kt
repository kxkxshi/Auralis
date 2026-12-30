/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.AuroraMovesKey
import com.pradeep.auralis.constants.CustomThemeColorKey
import com.pradeep.auralis.constants.DarkModeKey
import com.pradeep.auralis.constants.DisableBlurKey
import com.pradeep.auralis.constants.DynamicThemeKey
import com.pradeep.auralis.constants.LiquidGlassKey
import com.pradeep.auralis.constants.PureBlackKey
import com.pradeep.auralis.constants.RandomThemeOnStartupKey
import com.pradeep.auralis.constants.SpecialThemesKey
import com.pradeep.auralis.constants.UseSystemFontKey
import com.pradeep.auralis.ui.component.AuroraLights
import com.pradeep.auralis.ui.component.EnumListPreference
import com.pradeep.auralis.ui.component.RowWhen
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.ui.component.bouncyClickable
import com.pradeep.auralis.ui.component.rememberWhyAuroraRests
import com.pradeep.auralis.ui.theme.AuralisLook
import com.pradeep.auralis.ui.theme.ThemeSeedPaletteCodec
import com.pradeep.auralis.ui.theme.isDarkScheme
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference

/** The name of the theme that is in use, for the rows that lead to it. */
@Composable
internal fun themeName(): String {
    val chosen by rememberPreference(CustomThemeColorKey, defaultValue = AuralisLook.Wine.id)
    val isFromSong by rememberPreference(DynamicThemeKey, defaultValue = false)
    if (isFromSong) return stringResource(R.string.enable_dynamic_theme)
    val title =
        remember(chosen) {
            AuralisLook.find(chosen)?.title
                ?: ThemePalettes.findById(chosen)?.nameResId
                ?: ThemePalettes.findByPrimaryColor(chosen)?.nameResId
                ?: if (ThemeSeedPaletteCodec.decodeFromPreference(chosen) != null) R.string.palette_custom else R.string.look_wine
        }
    return stringResource(title)
}

@Composable
fun ThemeSettings(navController: NavController) {
    val (chosen, onChosenChange) = rememberPreference(CustomThemeColorKey, defaultValue = AuralisLook.Wine.id)
    val (isFromSong, onIsFromSongChange) = rememberPreference(DynamicThemeKey, defaultValue = false)
    val (isRandom, onIsRandomChange) = rememberPreference(RandomThemeOnStartupKey, defaultValue = false)
    val (darkMode, onDarkModeChange) = rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
    val (pureBlack, onPureBlackChange) = rememberPreference(PureBlackKey, defaultValue = false)
    val (specialThemes, onSpecialThemesChange) = rememberPreference(SpecialThemesKey, defaultValue = true)
    val (liquidGlass, onLiquidGlassChange) = rememberPreference(LiquidGlassKey, defaultValue = true)
    val (disableBlur, onDisableBlurChange) = rememberPreference(DisableBlurKey, defaultValue = true)
    val (useSystemFont, onUseSystemFontChange) = rememberPreference(UseSystemFontKey, defaultValue = false)
    val (auroraMoves, onAuroraMovesChange) = rememberPreference(AuroraMovesKey, defaultValue = true)

    val look = if (isFromSong) null else AuralisLook.find(chosen)
    val pick: (AuralisLook) -> Unit = {
        // A theme that is picked by hand should be seen, and stay.
        onChosenChange(it.id)
        if (isFromSong) onIsFromSongChange(false)
        if (isRandom) onIsRandomChange(false)
    }
    val isDark = MaterialTheme.colorScheme.isDarkScheme

    SettingsPage(title = stringResource(R.string.theme), navController = navController) {
        AuroraCard(
            isSelected = look == AuralisLook.Aurora,
            onClick = { pick(AuralisLook.Aurora) },
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 18.dp),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 16.dp).selectableGroup(),
        ) {
            (AuralisLook.entries - AuralisLook.Aurora).chunked(4).forEach { row ->
                Row {
                    row.forEach { item ->
                        LookTile(
                            look = item,
                            isSelected = look == item,
                            onClick = { pick(item) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        SettingsGroup(stringResource(R.string.colors)) {
            RowWhen(look == AuralisLook.Aurora) {
                SwitchRow(
                    title = stringResource(R.string.moving_lights),
                    description = stringResource(rememberWhyAuroraRests() ?: R.string.moving_lights_desc),
                    checked = auroraMoves,
                    onCheckedChange = onAuroraMovesChange,
                )
            }
            SwitchRow(
                title = stringResource(R.string.enable_dynamic_theme),
                description = stringResource(R.string.enable_dynamic_theme_desc),
                checked = isFromSong,
                onCheckedChange = onIsFromSongChange,
            )
            RowWhen(!isFromSong || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                SwitchRow(
                    title = stringResource(R.string.random_theme_on_startup),
                    description = stringResource(R.string.random_theme_on_startup_desc),
                    checked = isRandom,
                    onCheckedChange = onIsRandomChange,
                )
                SettingsLink(
                    title = stringResource(R.string.color_palette),
                    value = themeName(),
                    onClick = { navController.navigate("settings/appearance/palette_picker") },
                )
                SettingsLink(
                    title = stringResource(R.string.theme_creator_title),
                    description = stringResource(R.string.theme_creator_subtitle),
                    onClick = { navController.navigate("settings/appearance/theme_creator") },
                )
            }
        }

        SettingsGroup(stringResource(R.string.brightness)) {
            EnumListPreference(
                title = stringResource(R.string.dark_theme),
                selectedValue = darkMode,
                onValueSelected = onDarkModeChange,
                valueText = {
                    when (it) {
                        DarkMode.ON -> stringResource(R.string.dark_theme_on)
                        DarkMode.OFF -> stringResource(R.string.dark_theme_off)
                        DarkMode.AUTO -> stringResource(R.string.dark_theme_follow_system)
                    }
                },
            )
            RowWhen(isDark) {
                SwitchRow(
                    title = stringResource(R.string.pure_black),
                    checked = pureBlack,
                    onCheckedChange = onPureBlackChange,
                )
            }
        }

        SettingsGroup(stringResource(R.string.effects)) {
            SwitchRow(
                title = stringResource(R.string.special_themes),
                description = stringResource(R.string.special_themes_desc),
                checked = specialThemes,
                onCheckedChange = onSpecialThemesChange,
            )
            SwitchRow(
                title = stringResource(R.string.liquid_glass),
                description = stringResource(R.string.liquid_glass_desc),
                checked = liquidGlass,
                onCheckedChange = onLiquidGlassChange,
            )
            SwitchRow(
                title = stringResource(R.string.disable_blur),
                description = stringResource(R.string.disable_blur_desc),
                checked = disableBlur,
                onCheckedChange = onDisableBlurChange,
            )
            SwitchRow(
                title = stringResource(R.string.use_system_font),
                description = stringResource(R.string.use_system_font_desc),
                checked = useSystemFont,
                onCheckedChange = onUseSystemFontChange,
            )
        }
    }
}

private val AuroraCardShape: Shape = RoundedCornerShape(30.dp)

@Composable
private fun AuroraCard(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(148.dp)
            .bouncyClickable(pressedScale = 0.97f, role = Role.RadioButton, onClick = onClick)
            .clip(AuroraCardShape)
            .border(
                if (isSelected) 2.5.dp else 1.dp,
                if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                AuroraCardShape,
            ),
    ) {
        AuroraLights(isMoving = true, isCard = true, modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xFF03070F).copy(alpha = 0.72f)),
            ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.look_aurora),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(stringResource(if (MaterialTheme.colorScheme.isDarkScheme) R.string.look_aurora_desc else R.string.look_aurora_needs_dark), color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp)
            }
            if (isSelected) {
                Icon(painterResource(R.drawable.check), null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun LookTile(
    look: AuralisLook,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .selectable(
                selected = isSelected,
                interactionSource = null,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ).padding(horizontal = 2.dp),
    ) {
        TwoColorTile(top = look.base, bottom = look.accent, isSelected = isSelected)
        Text(
            text = stringResource(look.title),
            fontSize = 13.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
            minLines = 2,
        )
    }
}

/** A rounded square cut from corner to corner into two colours. */
@Composable
internal fun TwoColorTile(
    top: Color,
    bottom: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(62.dp)
            .clip(shape)
            .border(
                if (isSelected) 3.dp else 1.dp,
                if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                shape,
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(top)
            drawPath(
                Path().apply {
                    moveTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                },
                bottom,
            )
        }
        if (isSelected) {
            Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(26.dp)
                    .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(4.dp),
            )
        }
    }
}
