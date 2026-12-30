/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.R

/** True inside a [SettingsGroup], where every row draws a thin line above itself. */
internal val LocalIsInSettingsGroup = compositionLocalOf { false }

private val PageHeaderHeight = 72.dp

/** The title row of a page: a round back button, the name of the page and its own buttons. */
@Composable
fun PageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .topBarScrim()
            .windowInsetsPadding(
                WindowInsets.systemBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ).fillMaxWidth()
            .height(PageHeaderHeight)
            .padding(horizontal = 16.dp),
    ) {
        GlassIconButton(
            icon = R.drawable.arrow_back,
            contentDescription = stringResource(R.string.back_button_desc),
            onClick = onBack,
            size = 46.dp,
            iconSize = 23.dp,
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = title,
            fontSize = 23.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}

/** A settings page: its title stays at the top while the groups scroll under it. */
@Composable
fun SettingsPage(
    title: String,
    navController: NavController,
    hasSearch: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                .padding(top = PageHeaderHeight, bottom = 24.dp),
            content = content,
        )
        PageHeader(title = title, onBack = { navController.navigateUp() }) {
            actions()
            if (hasSearch) {
                GlassIconButton(
                    icon = R.drawable.search,
                    contentDescription = stringResource(R.string.search_settings),
                    onClick = { navController.navigate("settings/search") { launchSingleTop = true } },
                    size = 46.dp,
                    iconSize = 21.dp,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** Rows that belong together, on one glass panel. */
@Composable
fun SettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.padding(top = if (title == null) 14.dp else 20.dp)) {
        if (title != null) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp).semantics { heading() },
            )
        }
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .glassPanel(RoundedCornerShape(26.dp)),
        ) {
            CompositionLocalProvider(LocalIsInSettingsGroup provides true) { content() }
        }
    }
}

/** The line that parts a row from the one above. On the first row it lies under the panel's edge. */
@Composable
internal fun Modifier.settingsRowLine(): Modifier {
    if (!LocalIsInSettingsGroup.current) return this
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f)
    return drawBehind {
        val inset = 16.dp.toPx()
        drawLine(color, Offset(inset, 0f), Offset(size.width - inset, 0f), 1.dp.toPx())
    }
}

/** A row that opens another page. */
@Composable
fun SettingsLink(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    value: String? = null,
    description: String? = null,
) {
    PreferenceEntry(
        modifier = modifier,
        title = { Text(title) },
        value = value,
        description = description,
        icon = icon?.let { { SettingsIcon(it) } },
        trailingContent = { SettingsArrow() },
        onClick = onClick,
    )
}

@Composable
internal fun SettingsIcon(
    @DrawableRes icon: Int,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(44.dp).glassPanel(CircleShape),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
internal fun SettingsArrow() {
    Icon(
        painter = painterResource(R.drawable.navigate_next),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(22.dp),
    )
}

/** A row that shows itself only while [visible], opening and closing smoothly. */
@Composable
fun ColumnScope.RowWhen(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visible) { Column { content() } }
}

/** A row with its slider in place. The value is stored when the finger lifts. */
@Composable
fun SliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: @Composable (Float) -> String,
    modifier: Modifier = Modifier,
    description: String? = null,
    steps: Int = 0,
    enabled: Boolean = true,
    onDrag: (Float) -> Unit = {},
) {
    var shown by remember(value) { mutableFloatStateOf(value) }
    val text = valueText(shown)
    Column(
        modifier
            .fillMaxWidth()
            .settingsRowLine()
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp)
            .padding(top = 13.dp, bottom = 4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (description != null) {
            Text(description, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LiquidSlider(
            value = shown.coerceIn(valueRange),
            onValueChange = {
                shown = it
                onDrag(it)
            },
            onValueChangeFinished = { onValueChange(shown) },
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = text
            },
        )
    }
}

/** A plain bar with a round, light knob. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        thumb = {
            Box(Modifier.size(22.dp).drawBehind { drawCircle(colors.onSurface) })
        },
        track = { state ->
            val span = state.valueRange.endInclusive - state.valueRange.start
            Box(
                Modifier.fillMaxWidth().height(6.dp).drawBehind {
                    val done = size.width * ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
                    val corner = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    val isRtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                    drawRoundRect(colors.onSurface.copy(alpha = 0.18f), cornerRadius = corner)
                    drawRoundRect(
                        colors.primary,
                        topLeft = Offset(if (isRtl) size.width - done else 0f, 0f),
                        size = size.copy(width = done),
                        cornerRadius = corner,
                    )
                },
            )
        },
    )
}

/** A text row that keeps no value of its own. An empty text is allowed when [allowEmpty] is set. */
@Composable
fun NoteRow(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    PreferenceEntry(modifier = modifier, title = { Text(title) }, description = description)
}

/** Asks before something that can't be undone. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
            ) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** One choice in a list that grows out of the tapped row. */
data class Choice<T>(
    val value: T,
    val title: String,
    val description: String? = null,
)

/** Opens the list of [choices] in the same growing card as the app's menus. */
fun <T> MenuState.showChoices(
    title: String,
    choices: List<Choice<T>>,
    selected: T,
    onSelected: (T) -> Unit,
) = show {
    val listState = rememberLazyListState(choices.indexOfFirst { it.value == selected }.minus(3).coerceAtLeast(0))
    Text(
        text = title,
        fontSize = 19.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp).semantics { heading() },
    )
    LazyColumn(state = listState) {
        items(choices) { choice ->
            val isSelected = choice.value == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .selectable(isSelected, role = Role.RadioButton) {
                        dismiss()
                        onSelected(choice.value)
                    }.heightIn(min = 52.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = choice.title,
                        fontSize = 16.sp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (choice.description != null) {
                        Text(
                            text = choice.description,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isSelected) {
                    Icon(
                        painter = painterResource(R.drawable.check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
