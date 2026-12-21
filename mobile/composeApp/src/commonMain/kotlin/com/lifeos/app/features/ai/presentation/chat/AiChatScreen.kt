package com.lifeos.app.features.ai.presentation.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.lifeos.app.core.designsystem.components.AppTopBar
import com.lifeos.app.core.designsystem.components.ConfirmationDialog
import com.lifeos.app.core.designsystem.components.EmptyState
import com.lifeos.app.core.designsystem.components.SuggestionChip
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.core.presentation.CollectActions
import com.lifeos.app.features.ai.domain.model.ChatRole
import com.lifeos.app.features.ai.presentation.chat.sections.ChatInputBar
import com.lifeos.app.features.ai.presentation.chat.sections.ChatMessageBubble
import com.lifeos.app.features.ai.presentation.chat.sections.SuggestedTaskCard
import com.lifeos.app.features.ai.presentation.chat.sections.TaskActionCard
import com.lifeos.app.features.ai.presentation.chat.voice.rememberVoiceInput
import com.lifeos.app.features.planner.domain.model.TaskDraft
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

/**
 * The chat screen's route: collects [AiChatViewModel]; back is plain navigation.
 * [onEditDraft] opens Create Task filled with the suggested task, and
 * [draftSaved] comes back true when it was saved there.
 */
@Composable
fun AiChatRoute(
    onNavigateBack: () -> Unit,
    onEditDraft: (TaskDraft) -> Unit,
    draftSaved: Boolean,
    onDraftSavedHandled: () -> Unit,
    viewModel: AiChatViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    CollectActions(viewModel.actions) { action ->
        when (action) {
            is AiChatAction.EditDraft -> onEditDraft(action.draft)
        }
    }
    LaunchedEffect(draftSaved) {
        if (draftSaved) {
            viewModel.onEvent(AiChatEvent.EditedTaskSaved)
            onDraftSavedHandled()
        }
    }
    val focusManager = LocalFocusManager.current
    val voiceInput = rememberVoiceInput { viewModel.onEvent(AiChatEvent.VoiceInputFinished(it)) }
    AiChatScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        onVoiceClick = if (voiceInput.isSupported) {
            {
                // A focused field would keep its cursor before the added text.
                focusManager.clearFocus()
                voiceInput.start()
            }
        } else {
            null
        },
    )
}

/** [onVoiceClick] is null on a device without speech recognition, which hides the microphone. */
@Composable
private fun AiChatScreen(
    uiState: AiChatUiState,
    onEvent: (AiChatEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onVoiceClick: (() -> Unit)?,
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = AiChatStrings.TITLE,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navigationContentDescription = AiChatStrings.BACK_DESCRIPTION,
                onNavigationClick = onNavigateBack,
            )
        },
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues).imePadding()) {
            if (uiState.showSuggestions) {
                ChatSuggestions(
                    enabled = !uiState.isLimitReached,
                    showVoiceHint = onVoiceClick != null && uiState.canUseVoice,
                    onSuggestionClick = { onEvent(AiChatEvent.SuggestionClicked(it)) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                ChatMessageList(uiState = uiState, onEvent = onEvent, modifier = Modifier.weight(1f))
            }
            ChatInputBar(
                state = uiState,
                onInputChange = { onEvent(AiChatEvent.InputChanged(it)) },
                onSendClick = { onEvent(AiChatEvent.SendClicked) },
                onRetryClick = { onEvent(AiChatEvent.RetryClicked) },
                onVoiceClick = onVoiceClick,
            )
        }
    }

    if (uiState.pastWarningMessageId != null) {
        ConfirmationDialog(
            title = AiChatStrings.PAST_TASK_TITLE,
            message = if (uiState.isPastWarningForChange) {
                AiChatStrings.PAST_CHANGE_MESSAGE
            } else {
                AiChatStrings.PAST_TASK_MESSAGE
            },
            confirmLabel = if (uiState.isPastWarningForChange) {
                AiChatStrings.PAST_CHANGE_CONFIRM
            } else {
                AiChatStrings.PAST_TASK_CONFIRM
            },
            dismissLabel = AiChatStrings.PAST_TASK_DISMISS,
            onConfirm = { onEvent(AiChatEvent.PastTaskConfirmed) },
            onDismiss = { onEvent(AiChatEvent.PastTaskDismissed) },
        )
    }
}

@Composable
private fun ChatMessageList(
    uiState: AiChatUiState,
    onEvent: (AiChatEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val itemCount = uiState.messages.size + if (uiState.isSending) 1 else 0

    val focusManager = LocalFocusManager.current

    // Keep the newest message (or the typing note) in view. An answer takes the typing note's
    // place, so the item count alone would not change. A card needs the room to show
    // its buttons, so the keyboard closes for it.
    LaunchedEffect(uiState.messages.size, uiState.isSending) {
        if (uiState.messages.lastOrNull()?.hasCard == true) focusManager.clearFocus()
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = LifeOSSpacing.lg, vertical = LifeOSSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
    ) {
        items(uiState.messages, key = { it.id }) { message ->
            Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm)) {
                ChatMessageBubble(message)
                message.suggestedTask?.let { task ->
                    SuggestedTaskCard(
                        task = task,
                        onAddClick = { onEvent(AiChatEvent.AddSuggestedTaskClicked(message.id)) },
                        onEditClick = { onEvent(AiChatEvent.EditSuggestedTaskClicked(message.id)) },
                    )
                }
                message.taskAction?.let { task ->
                    TaskActionCard(
                        task = task,
                        onConfirmClick = { onEvent(AiChatEvent.TaskActionConfirmed(message.id)) },
                        onDismissClick = { onEvent(AiChatEvent.TaskActionDismissed(message.id)) },
                    )
                }
            }
        }
        if (uiState.isSending) {
            item(key = "typing") {
                Text(
                    text = AiChatStrings.TYPING,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatSuggestions(
    enabled: Boolean,
    showVoiceHint: Boolean,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(LifeOSSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.lg),
    ) {
        EmptyState(
            title = AiChatStrings.EMPTY_TITLE,
            description = if (showVoiceHint) {
                "${AiChatStrings.EMPTY_DESCRIPTION} ${AiChatStrings.VOICE_HINT}"
            } else {
                AiChatStrings.EMPTY_DESCRIPTION
            },
            icon = Icons.Filled.AutoAwesome,
        )
        // With no messages left today a tap could not be sent.
        if (!enabled) return@Column
        Text(
            text = AiChatStrings.SUGGESTIONS_TITLE,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
        ) {
            AiChatStrings.SUGGESTIONS.forEach { suggestion ->
                SuggestionChip(
                    label = suggestion,
                    onClick = { onSuggestionClick(suggestion) },
                    modifier = Modifier.semantics {
                        contentDescription = AiChatStrings.suggestionDescription(suggestion)
                    },
                )
            }
        }
    }
}

@Preview
@Composable
private fun AiChatScreenEmptyPreview() {
    LifeOSTheme {
        AiChatScreen(
            uiState = AiChatUiState(remainingMessages = 5),
            onEvent = {},
            onNavigateBack = {},
            onVoiceClick = {},
        )
    }
}

@Preview
@Composable
private fun AiChatScreenConversationPreview() {
    LifeOSTheme {
        AiChatScreen(
            uiState = AiChatUiState(
                messages = listOf(
                    ChatMessageUi(0, ChatRole.USER, "Bugün neye odaklanmalıyım?"),
                    ChatMessageUi(1, ChatRole.ASSISTANT, "Önce saat 16:00'daki raporu bitirmeye odaklanabilirsin."),
                ),
                remainingMessages = 4,
            ),
            onEvent = {},
            onNavigateBack = {},
            onVoiceClick = {},
        )
    }
}
