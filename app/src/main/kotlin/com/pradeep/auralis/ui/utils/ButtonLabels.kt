/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.LibraryViewType

/** What tapping a heart button does, for screen readers. */
@Composable
fun likeLabel(isLiked: Boolean): String =
    stringResource(if (isLiked) R.string.action_remove_like else R.string.action_like)

/** The current repeat mode, in the same words as the notification's repeat button. */
@Composable
fun repeatModeLabel(repeatMode: Int): String =
    stringResource(
        when (repeatMode) {
            Player.REPEAT_MODE_ONE -> R.string.repeat_mode_one
            Player.REPEAT_MODE_ALL -> R.string.repeat_mode_all
            else -> R.string.repeat_mode_off
        },
    )

/** What tapping a shuffle button does, in the same words as the notification's shuffle button. */
@Composable
fun shuffleLabel(isShuffleOn: Boolean): String =
    stringResource(if (isShuffleOn) R.string.action_shuffle_off else R.string.action_shuffle_on)

/** What tapping the button that selects or clears everything does. */
@Composable
fun selectAllLabel(allSelected: Boolean): String =
    stringResource(if (allSelected) R.string.deselect_all else R.string.select)

/** What tapping the button that switches between a list and a grid does. */
@Composable
fun viewTypeLabel(viewType: LibraryViewType): String =
    stringResource(
        when (viewType) {
            LibraryViewType.LIST -> R.string.show_as_grid
            LibraryViewType.GRID -> R.string.show_as_list
        },
    )
