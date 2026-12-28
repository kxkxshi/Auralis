/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.pradeep.auralis.R

/** What tapping a heart button does, for screen readers. */
@Composable
fun likeLabel(isLiked: Boolean): String =
    stringResource(if (isLiked) R.string.action_remove_like else R.string.action_like)
