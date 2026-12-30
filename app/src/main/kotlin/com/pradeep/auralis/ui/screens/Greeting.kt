package com.pradeep.auralis.ui.screens

import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.ShowGreetingKey
import com.pradeep.auralis.constants.UserNameKey
import com.pradeep.auralis.ui.component.ambientBackground
import com.pradeep.auralis.ui.component.glassPanel
import com.pradeep.auralis.utils.MAX_USER_NAME_LENGTH
import com.pradeep.auralis.utils.cleanUserName
import com.pradeep.auralis.utils.rememberPreference
import java.time.LocalTime

/** @param hour 0 to 23 */
@StringRes
internal fun greetingFor(hour: Int): Int =
    when (hour) {
        in 5..11 -> R.string.good_morning
        in 12..16 -> R.string.good_afternoon
        else -> R.string.good_evening
    }

/** The greeting only fades in after the app was started, not each time that Home is opened. */
private var hasGreeted = false

/** "Good evening, Maya" at the top of Home. Shows nothing when it is turned off. */
@Composable
fun HomeGreeting(modifier: Modifier = Modifier) {
    val showGreeting by rememberPreference(ShowGreetingKey, defaultValue = true)
    val name by rememberPreference(UserNameKey, defaultValue = "")
    if (!showGreeting) return

    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LifecycleResumeEffect(Unit) {
        hour = LocalTime.now().hour
        onPauseOrDispose {}
    }
    val appear = remember { Animatable(if (hasGreeted) 1f else 0f) }
    LaunchedEffect(Unit) {
        hasGreeted = true
        appear.animateTo(1f, tween(durationMillis = 700, delayMillis = 150, easing = FastOutSlowInEasing))
    }

    val hello = stringResource(greetingFor(hour))
    Text(
        text = if (name.isBlank()) hello else stringResource(R.string.greeting_with_name, hello, name),
        fontSize = 27.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 6.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14.dp.toPx()
            },
    )
}

/** Asked once, on the first start. [onDone] gets an empty name when it was skipped. */
@Composable
fun NameQuestionScreen(
    onDone: (name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by rememberSaveable { mutableStateOf("") }
    val cleaned = cleanUserName(name)
    val save = { if (cleaned.isNotEmpty()) onDone(cleaned) }
    BackHandler { onDone("") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .ambientBackground(pureBlack = false)
            // Keeps taps away from the app underneath.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Image(
                painter = painterResource(R.drawable.auralis_favicon),
                contentDescription = null,
                modifier = Modifier.size(84.dp),
            )
            Text(
                text = stringResource(R.string.name_question),
                fontSize = 32.sp,
                lineHeight = 39.sp,
                letterSpacing = (-0.7).sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
            )
            Text(
                text = stringResource(R.string.name_question_why),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val label = stringResource(R.string.your_name)
            BasicTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_USER_NAME_LENGTH || it.length < name.length) name = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier
                    .padding(top = 28.dp)
                    .fillMaxWidth()
                    .semantics { contentDescription = label },
                decorationBox = { field ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .heightIn(min = 60.dp)
                            .glassPanel(RoundedCornerShape(30.dp))
                            .padding(horizontal = 20.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.person),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Box(Modifier.weight(1f)) {
                            if (name.isEmpty()) {
                                Text(text = label, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            field()
                        }
                    }
                },
            )
            Text(
                text = stringResource(R.string.name_question_privacy),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 14.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = { onDone("") },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.skip))
            }
            Button(
                onClick = { save() },
                enabled = cleaned.isNotEmpty(),
                modifier = Modifier.weight(2f).heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.continue_button))
            }
        }
    }
}
