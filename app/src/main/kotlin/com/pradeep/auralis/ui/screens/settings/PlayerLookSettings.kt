/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.AuralisCanvasKey
import com.pradeep.auralis.constants.CropThumbnailToSquareKey
import com.pradeep.auralis.constants.HidePlayerThumbnailKey
import com.pradeep.auralis.constants.PlayerBackgroundStyle
import com.pradeep.auralis.constants.PlayerBackgroundStyleKey
import com.pradeep.auralis.constants.PlayerButtonsStyle
import com.pradeep.auralis.constants.PlayerButtonsStyleKey
import com.pradeep.auralis.constants.PlayerDesignStyle
import com.pradeep.auralis.constants.PlayerDesignStyleKey
import com.pradeep.auralis.constants.SwipeSensitivityKey
import com.pradeep.auralis.constants.SwipeThumbnailKey
import com.pradeep.auralis.constants.ThumbnailCornerRadiusKey
import com.pradeep.auralis.constants.UseNewMiniPlayerDesignKey
import com.pradeep.auralis.ui.component.EnumListPreference
import com.pradeep.auralis.ui.component.ListPreference
import com.pradeep.auralis.ui.component.RowWhen
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SliderRow
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference
import kotlin.math.roundToInt

@Composable
fun PlayerLookSettings(navController: NavController) {
    val (design, onDesignChange) = rememberEnumPreference(PlayerDesignStyleKey, PlayerDesignStyle.COVER)
    val (buttons, onButtonsChange) = rememberEnumPreference(PlayerButtonsStyleKey, PlayerButtonsStyle.DEFAULT)
    val (newMiniPlayer, onNewMiniPlayerChange) = rememberPreference(UseNewMiniPlayerDesignKey, defaultValue = true)
    val (background, onBackgroundChange) = rememberEnumPreference(PlayerBackgroundStyleKey, PlayerBackgroundStyle.COLORING)
    val (hideCover, onHideCoverChange) = rememberPreference(HidePlayerThumbnailKey, defaultValue = false)
    val (canvas, onCanvasChange) = rememberPreference(AuralisCanvasKey, defaultValue = false)
    val (corners, onCornersChange) = rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 16f)
    val (squareCovers, onSquareCoversChange) = rememberPreference(CropThumbnailToSquareKey, defaultValue = false)
    val (swipe, onSwipeChange) = rememberPreference(SwipeThumbnailKey, defaultValue = true)
    val (sensitivity, onSensitivityChange) = rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
    val isCoverDesign = design == PlayerDesignStyle.COVER

    SettingsPage(title = stringResource(R.string.player_look), navController = navController) {
        SettingsGroup(stringResource(R.string.player_style)) {
            SettingsLink(
                title = stringResource(R.string.song_bar),
                value = songBarName(),
                onClick = { navController.navigate("settings/song_bar") },
            )
            EnumListPreference(
                title = stringResource(R.string.player_design_style),
                selectedValue = design,
                onValueSelected = onDesignChange,
                valueText = {
                    when (it) {
                        PlayerDesignStyle.COVER -> stringResource(R.string.player_design_cover)
                        PlayerDesignStyle.V1 -> stringResource(R.string.player_design_v1)
                        PlayerDesignStyle.V2 -> stringResource(R.string.player_design_v2)
                        PlayerDesignStyle.V3 -> stringResource(R.string.player_design_v3)
                        PlayerDesignStyle.V4 -> stringResource(R.string.player_design_v4)
                        PlayerDesignStyle.V5 -> stringResource(R.string.player_design_v5)
                    }
                },
            )
            // The cover layout has its own background and buttons.
            RowWhen(!isCoverDesign) {
                EnumListPreference(
                    title = stringResource(R.string.player_buttons_style),
                    selectedValue = buttons,
                    onValueSelected = onButtonsChange,
                    valueText = {
                        when (it) {
                            PlayerButtonsStyle.DEFAULT -> stringResource(R.string.default_style)
                            PlayerButtonsStyle.SECONDARY -> stringResource(R.string.secondary_color_style)
                        }
                    },
                )
                ListPreference(
                    title = stringResource(R.string.player_background_style),
                    selectedValue = background,
                    values = PlayerBackgroundStyle.entries.filter {
                        it != PlayerBackgroundStyle.BLUR || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    },
                    onValueSelected = onBackgroundChange,
                    valueText = {
                        when (it) {
                            PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
                            PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
                            PlayerBackgroundStyle.CUSTOM -> stringResource(R.string.custom)
                            PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
                            PlayerBackgroundStyle.COLORING -> stringResource(R.string.coloring)
                            PlayerBackgroundStyle.BLUR_GRADIENT -> stringResource(R.string.blur_gradient)
                            PlayerBackgroundStyle.GLOW -> stringResource(R.string.glow)
                            PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.glow_animated)
                        }
                    },
                )
            }
            RowWhen(!isCoverDesign && background == PlayerBackgroundStyle.CUSTOM) {
                SettingsLink(
                    title = stringResource(R.string.customized_background),
                    onClick = { navController.navigate("customize_background") },
                )
            }
            SwitchRow(
                title = stringResource(R.string.new_mini_player_design),
                checked = newMiniPlayer,
                onCheckedChange = onNewMiniPlayerChange,
            )
        }

        SettingsGroup(stringResource(R.string.cover_art)) {
            SwitchRow(
                title = stringResource(R.string.auralis_canvas),
                description = stringResource(R.string.auralis_canvas_desc),
                checked = canvas,
                onCheckedChange = onCanvasChange,
            )
            SwitchRow(
                title = stringResource(R.string.hide_player_thumbnail),
                checked = hideCover,
                onCheckedChange = onHideCoverChange,
            )
            SwitchRow(
                title = stringResource(R.string.crop_thumbnail_to_square),
                description = stringResource(R.string.crop_thumbnail_to_square_desc),
                checked = squareCovers,
                onCheckedChange = onSquareCoversChange,
            )
            RowWhen(!isCoverDesign) {
                SliderRow(
                    title = stringResource(R.string.round_corners),
                    value = corners,
                    onValueChange = { onCornersChange(it.roundToInt().toFloat()) },
                    valueRange = 0f..40f,
                    valueText = { "${it.roundToInt()} dp" },
                )
            }
        }

        SettingsGroup(stringResource(R.string.swiping)) {
            SwitchRow(
                title = stringResource(R.string.enable_swipe_thumbnail),
                checked = swipe,
                onCheckedChange = onSwipeChange,
            )
            RowWhen(swipe) {
                SliderRow(
                    title = stringResource(R.string.swipe_sensitivity),
                    value = sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0f..1f,
                    valueText = { stringResource(R.string.sensitivity_percentage, (it * 100).roundToInt()) },
                )
            }
        }
    }
}
