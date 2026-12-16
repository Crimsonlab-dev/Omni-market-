package com.example.omnimarket.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.omnimarket.domain.model.AiChatMessage
import com.example.omnimarket.domain.model.AiChatRole
import com.example.omnimarket.domain.model.AiTurnPhase
import com.example.omnimarket.domain.model.OmniAiStatus
import com.example.omnimarket.ui.components.CircularGlassIconButton
import com.example.omnimarket.ui.components.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniMarketPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OmniAiScreen(
    uiState: OmniAiUiState,
    onBack: (() -> Unit)?,
    onInputChange: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onSendSuggestedPrompt: (String) -> Unit,
    onRetryLastPrompt: () -> Unit,
    onCancelGeneration: () -> Unit,
    onClearConversation: () -> Unit,
    modifier: Modifier = Modifier,
    onRegenerateLast: () -> Unit = onRetryLastPrompt,
    onOpenAiSettings: (() -> Unit)? = null
) {
    val palette = LocalOmniMarketPalette.current
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.content?.length) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("ai_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Compact Top Bar: Back, Title + Live Status + Active Provider/Model, Settings & Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) {
                CircularGlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.primaryText,
                    onClick = onBack,
                    modifier = Modifier.testTag("ai_back_button")
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Omni AI",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.primaryText,
                        maxLines = 1
                    )
                    AiStatusPill(status = uiState.aiStatus)
                }
                Spacer(modifier = Modifier.height(2.dp))
                val activeModel = uiState.activeModelId ?: uiState.configuredModelId
                Text(
                    text = if (uiState.isGenerating) {
                        "${uiState.turnPhase.label} • ${uiState.activeProviderLabel} ($activeModel)"
                    } else {
                        "${uiState.activeProviderLabel} • $activeModel"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("ai_provider_badge")
                )
            }
            if (onOpenAiSettings != null) {
                CircularGlassIconButton(
                    icon = Icons.Filled.Settings,
                    contentDescription = "AI Settings",
                    tint = palette.secondaryText,
                    onClick = onOpenAiSettings,
                    modifier = Modifier.testTag("ai_settings_button")
                )
            }
            if (uiState.messages.isNotEmpty()) {
                CircularGlassIconButton(
                    icon = Icons.Filled.DeleteSweep,
                    contentDescription = stringResource(R.string.cd_clear_chat),
                    tint = palette.secondaryText,
                    onClick = onClearConversation,
                    modifier = Modifier.testTag("ai_clear_button")
                )
            }
        }

        if (uiState.isOffline) {
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = "Device is offline. Reconnect to ask Omni AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.warning
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Conversation Messages OR Compact Welcome Bento Grid
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uiState.messages.isEmpty()) {
                item(key = "ai_welcome_hero", contentType = "welcome") {
                    GlassCard(
                        highlighted = true,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.primaryAccent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Market Analyst Ready",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryText
                                )
                                Text(
                                    text = stringResource(R.string.ai_disclaimer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    }
                }

                // 2x2 Bento Quick-Start Grid
                item(key = "ai_bento_grid", contentType = "bento_grid") {
                    val cards = listOf(
                        Triple("Market Overview", "Live global movers & index drivers", Icons.AutoMirrored.Filled.TrendingUp),
                        Triple("Compare Equities", "Side-by-side price & volume telemetry", Icons.AutoMirrored.Filled.CompareArrows),
                        Triple("Hindi / EN Guide", "Explain NIFTY 50 & SENSEX simply", Icons.Filled.Language),
                        Triple("News Summary", "Latest headlines with verified links", Icons.Filled.Newspaper)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            cards.take(2).forEachIndexed { idx, (title, sub, icon) ->
                                val prompt = uiState.suggestedPrompts.getOrNull(idx) ?: title
                                AiFeatureBentoCard(
                                    title = title,
                                    subtitle = sub,
                                    icon = icon,
                                    accent = if (idx == 0) palette.primaryAccent else palette.secondaryAccent,
                                    enabled = !uiState.isGenerating,
                                    onClick = { onSendSuggestedPrompt(prompt) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_prompt_$idx")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            cards.drop(2).forEachIndexed { offset, (title, sub, icon) ->
                                val idx = offset + 2
                                val prompt = uiState.suggestedPrompts.getOrNull(idx) ?: title
                                AiFeatureBentoCard(
                                    title = title,
                                    subtitle = sub,
                                    icon = icon,
                                    accent = if (offset == 0) palette.positive else palette.primaryAccent,
                                    enabled = !uiState.isGenerating,
                                    onClick = { onSendSuggestedPrompt(prompt) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_prompt_$idx")
                                )
                            }
                        }
                    }
                }
            } else {
                val lastAssistantId = uiState.messages.lastOrNull { it.role == AiChatRole.ASSISTANT }?.id
                items(
                    items = uiState.messages,
                    key = { it.id },
                    contentType = { it.role.name }
                ) { message ->
                    ChatMessageBubble(
                        message = message,
                        turnPhase = uiState.turnPhase,
                        isLatestAssistant = message.id == lastAssistantId,
                        isLatestMessage = message.id == uiState.messages.lastOrNull()?.id,
                        isGenerating = uiState.isGenerating,
                        onRetry = onRetryLastPrompt,
                        onRegenerate = onRegenerateLast
                    )
                }
            }
        }

        // Quick Prompt Chips
        val chipPrompts = if (uiState.messages.isEmpty()) {
            uiState.suggestedPrompts.drop(4).mapIndexed { i, p -> (i + 4) to p }
        } else {
            uiState.suggestedPrompts.mapIndexed { i, p -> i to p }
        }
        if (chipPrompts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chipPrompts.forEach { (idx, prompt) ->
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !uiState.isGenerating) {
                                onSendSuggestedPrompt(prompt)
                            }
                            .testTag("ai_prompt_$idx"),
                        color = if (palette.isDark) Color(0xDF101524) else palette.glassSurface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.9.dp, palette.subtleBorder)
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryText,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Fixed Bottom Composer
        val composerGradient = remember(palette.primaryAccent, palette.secondaryAccent) {
            Brush.horizontalGradient(listOf(palette.primaryAccent, palette.secondaryAccent))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_input_field"),
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                placeholder = {
                    Text(
                        text = "Ask Omni AI (English or Hindi)...",
                        color = palette.secondaryText
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (!uiState.isGenerating) onSendPrompt()
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = if (palette.isDark) Color(0xEB10172A) else palette.glassSurface,
                    unfocusedContainerColor = if (palette.isDark) Color(0xDF0D1322) else palette.glassSurface,
                    focusedBorderColor = palette.primaryAccent,
                    unfocusedBorderColor = palette.primaryAccent.copy(alpha = 0.45f),
                    focusedTextColor = palette.primaryText,
                    unfocusedTextColor = palette.primaryText,
                    cursorColor = palette.primaryAccent
                )
            )
            if (uiState.isGenerating) {
                Surface(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable { onCancelGeneration() }
                        .testTag("ai_cancel_button"),
                    color = palette.negative.copy(alpha = 0.22f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, palette.negative.copy(alpha = 0.65f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = "Stop generating",
                            tint = palette.negative
                        )
                    }
                }
            } else {
                val canSend = uiState.inputText.isNotBlank()
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .let { mod ->
                            if (canSend) mod.background(composerGradient)
                            else mod.background(if (palette.isDark) Color(0xDF101524) else palette.glassSurface)
                                .border(0.9.dp, palette.subtleBorder, CircleShape)
                        }
                        .clickable(enabled = canSend) { onSendPrompt() }
                        .testTag("ai_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.cd_send_prompt),
                        tint = if (canSend) Color.White else palette.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun AiFeatureBentoCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier,
        onClick = if (enabled) onClick else null,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(0.8.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.primaryText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AiStatusPill(status: OmniAiStatus) {
    val palette = LocalOmniMarketPalette.current
    val statusColor = when (status) {
        OmniAiStatus.CONNECTED -> palette.positive
        OmniAiStatus.PROCESSING -> palette.primaryAccent
        OmniAiStatus.TEMPORARILY_UNAVAILABLE -> palette.warning
        OmniAiStatus.CONFIGURATION_REQUIRED -> palette.negative
    }
    Surface(
        modifier = Modifier.testTag("ai_status_indicator"),
        color = statusColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, statusColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = statusColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: AiChatMessage,
    turnPhase: AiTurnPhase,
    isLatestAssistant: Boolean,
    isLatestMessage: Boolean,
    isGenerating: Boolean,
    onRetry: () -> Unit,
    onRegenerate: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var copiedFeedback by remember(message.id) { mutableStateOf(false) }
    val isUser = message.role == AiChatRole.USER

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        val bgColor = when {
            message.isError -> palette.negative.copy(alpha = 0.14f)
            isUser -> palette.primaryAccent.copy(alpha = 0.22f)
            else -> palette.glassSurfaceElevated
        }
        val borderColor = when {
            message.isError -> palette.negative.copy(alpha = 0.52f)
            isUser -> palette.primaryAccent.copy(alpha = 0.55f)
            else -> palette.subtleBorder
        }
        Column(
            modifier = Modifier
                .widthIn(max = 350.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(bgColor)
                .border(0.9.dp, borderColor, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .testTag(if (isUser) "ai_user_msg_${message.id}" else "ai_assistant_msg_${message.id}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isUser) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (message.isError) palette.negative else palette.primaryAccent,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = if (isUser) "You" else "Omni AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        message.isError -> palette.negative
                        isUser -> palette.primaryAccent
                        else -> palette.positive
                    },
                    fontWeight = FontWeight.Bold
                )
                if (!isUser && !message.modelUsed.isNullOrBlank()) {
                    val providerPrefix = message.providerUsed?.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                    Text(
                        text = "• $providerPrefix${message.modelUsed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (message.content.isEmpty() && message.isStreaming) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.primaryAccent
                    )
                    Text(
                        text = when (turnPhase) {
                            AiTurnPhase.RETRIEVING_DATA -> "Retrieving live market data..."
                            AiTurnPhase.CONNECTING -> "Connecting to AI provider..."
                            AiTurnPhase.THINKING -> "Analyzing market telemetry..."
                            else -> "Preparing response..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            } else if (isUser) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.primaryText
                )
            } else {
                OmniMarkdownText(
                    markdown = message.content,
                    textColor = if (message.isError) palette.negative else palette.primaryText,
                    linkColor = palette.primaryAccent,
                    codeBackground = if (palette.isDark) Color(0xFF0A0F18) else palette.background
                )
            }

            // Message Actions: Copy, Regenerate, Retry
            if (!isUser && !message.isStreaming && message.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!message.isError) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.content))
                                copiedFeedback = true
                                scope.launch {
                                    delay(1600L)
                                    copiedFeedback = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("ai_copy_msg_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy response",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (copiedFeedback) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copiedFeedback) palette.positive else palette.secondaryText
                            )
                        }
                        if (isLatestAssistant && !isGenerating) {
                            TextButton(
                                onClick = onRegenerate,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("ai_regenerate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Regenerate response",
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Regenerate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primaryAccent
                                )
                            }
                        }
                    } else if (message.canRetry && isLatestMessage && !isGenerating) {
                        OutlinedButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.primaryAccent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("ai_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class CodeFence(val lang: String, val code: String) : MarkdownBlock
}

@Composable
private fun OmniMarkdownText(
    markdown: String,
    textColor: Color,
    linkColor: Color,
    codeBackground: Color
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    Text(
                        text = buildInlineAnnotatedString(block.text, linkColor, codeBackground),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            2 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            else -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        },
                        color = textColor
                    )
                }

                is MarkdownBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = linkColor
                        )
                        Text(
                            text = buildInlineAnnotatedString(block.text, linkColor, codeBackground),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.CodeFence -> {
                    Surface(
                        color = codeBackground,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.7.dp, linkColor.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (block.lang.isNotBlank()) {
                                Text(
                                    text = block.lang.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = linkColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp
                                ),
                                color = textColor
                            )
                        }
                    }
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineAnnotatedString(block.text, linkColor, codeBackground),
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val result = mutableListOf<MarkdownBlock>()
    val paraBuffer = mutableListOf<String>()
    val codeBuffer = mutableListOf<String>()
    var inCode = false
    var codeLang = ""

    fun flushPara() {
        if (paraBuffer.isNotEmpty()) {
            result += MarkdownBlock.Paragraph(paraBuffer.joinToString("\n"))
            paraBuffer.clear()
        }
    }

    lines.forEach { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            flushPara()
            if (!inCode) {
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
            } else {
                result += MarkdownBlock.CodeFence(codeLang, codeBuffer.joinToString("\n"))
                codeBuffer.clear()
                inCode = false
                codeLang = ""
            }
            return@forEach
        }
        if (inCode) {
            codeBuffer += line
            return@forEach
        }
        when {
            trimmed.isEmpty() -> flushPara()
            trimmed.startsWith("### ") -> {
                flushPara()
                result += MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim())
            }
            trimmed.startsWith("## ") -> {
                flushPara()
                result += MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim())
            }
            trimmed.startsWith("# ") -> {
                flushPara()
                result += MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim())
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushPara()
                result += MarkdownBlock.Bullet(trimmed.drop(2).trim())
            }
            else -> paraBuffer += line
        }
    }
    if (inCode && codeBuffer.isNotEmpty()) {
        result += MarkdownBlock.CodeFence(codeLang, codeBuffer.joinToString("\n"))
    }
    flushPara()
    return result
}

private val INLINE_URL_REGEX = Regex("https?://[^\\s)\\]>\"']+")

private fun buildInlineAnnotatedString(
    text: String,
    linkColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    var idx = 0
    while (idx < text.length) {
        when {
            text.startsWith("**", idx) -> {
                val end = text.indexOf("**", idx + 2)
                if (end > idx + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(text.substring(idx + 2, end))
                    pop()
                    idx = end + 2
                } else {
                    append("**")
                    idx += 2
                }
            }
            text[idx] == '`' -> {
                val end = text.indexOf('`', idx + 1)
                if (end > idx + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg
                        )
                    )
                    append(text.substring(idx + 1, end))
                    pop()
                    idx = end + 1
                } else {
                    append('`')
                    idx += 1
                }
            }
            else -> {
                append(text[idx])
                idx += 1
            }
        }
    }

    val plain = toString()
    INLINE_URL_REGEX.findAll(plain).forEach { match ->
        addLink(
            url = LinkAnnotation.Url(
                url = match.value,
                styles = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium
                    )
                )
            ),
            start = match.range.first,
            end = match.range.last + 1
        )
    }
}
