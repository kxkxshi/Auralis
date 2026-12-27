/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune Project Original (2026)
 * Kòi Natsuko (github.com/koiverse)
 * Licensed Under GPL-3.0 | see git history for contributors
 */



package com.pradeep.auralis.innertube.pages

import com.pradeep.auralis.innertube.models.SongItem

data class PlaylistContinuationPage(
    val songs: List<SongItem>,
    val continuation: String?,
)
