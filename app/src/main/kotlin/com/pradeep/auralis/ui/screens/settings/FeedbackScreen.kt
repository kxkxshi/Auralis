package com.pradeep.auralis.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.IconButton
import com.pradeep.auralis.ui.utils.backToMain
import com.pradeep.auralis.utils.FeedbackKind
import com.pradeep.auralis.utils.UsageStats
import kotlinx.coroutines.launch

// The server has the same limits.
private const val MAX_NAME_LENGTH = 30
private const val MAX_TEXT_LENGTH = 1000

/** Sends an idea or a problem to the admin page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by rememberSaveable { mutableStateOf(FeedbackKind.Idea) }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var isSent by rememberSaveable { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.feedback)) },
                navigationIcon = {
                    IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = stringResource(R.string.back_button_desc))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(16.dp),
        ) {
            if (isSent) {
                Text(stringResource(R.string.feedback_sent), style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = {
                        text = ""
                        isSent = false
                    },
                ) {
                    Text(stringResource(R.string.feedback_again))
                }
                return@Column
            }

            Text(stringResource(R.string.feedback_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                FeedbackKind.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = kind == option,
                        onClick = { kind = option },
                        shape = SegmentedButtonDefaults.itemShape(index, FeedbackKind.entries.size),
                    ) {
                        Text(stringResource(if (option == FeedbackKind.Idea) R.string.feedback_idea else R.string.feedback_problem))
                    }
                }
            }
            FeedbackField(name, { name = it }, R.string.wish_name, MAX_NAME_LENGTH, !isSending)
            FeedbackField(
                value = text,
                onValueChange = { text = it },
                label = if (kind == FeedbackKind.Idea) R.string.feedback_idea_text else R.string.feedback_problem_text,
                maxLength = MAX_TEXT_LENGTH,
                isEnabled = !isSending,
                minLines = 5,
            )
            if (hasFailed) {
                Text(stringResource(R.string.feedback_failed), color = MaterialTheme.colorScheme.error)
            }
            Button(
                enabled = text.isNotBlank() && !isSending,
                onClick = {
                    isSending = true
                    hasFailed = false
                    scope.launch {
                        isSent = UsageStats.sendFeedback(context, kind, name, text)
                        hasFailed = !isSent
                        isSending = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (isSending) R.string.wish_sending else R.string.wish_send))
            }
        }
    }
}

@Composable
private fun FeedbackField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    maxLength: Int,
    isEnabled: Boolean,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.codePointCount(0, it.length) <= maxLength) onValueChange(it) },
        label = { Text(stringResource(label)) },
        enabled = isEnabled,
        singleLine = minLines == 1,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}
