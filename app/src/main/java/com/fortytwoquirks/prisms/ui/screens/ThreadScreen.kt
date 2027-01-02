package com.fortytwoquirks.prisms.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.domain.MessageLinkHelper
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SimSelectionHelper
import com.fortytwoquirks.prisms.domain.SimSlotInfo
import com.fortytwoquirks.prisms.domain.SmsAddressHelper
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsMessageModel
import com.fortytwoquirks.prisms.domain.SmsSendStatus
import com.fortytwoquirks.prisms.ui.components.SimSelectorChip
import com.fortytwoquirks.prisms.ui.components.categoryColor
import com.fortytwoquirks.prisms.ui.components.copyToClipboard
import com.fortytwoquirks.prisms.ui.components.formatFullDateTime
import com.fortytwoquirks.prisms.ui.theme.AppPalette
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
    threadId: Long,
    messages: List<SmsMessageModel>,
    fallbackAddress: String = "",
    fallbackDisplayName: String? = null,
    initialDraft: String = "",
    onInitialDraftConsumed: () -> Unit = {},
    quickReplies: List<String> = emptyList(),
    onManageQuickReplies: (() -> Unit)? = null,
    availableSims: List<SimSlotInfo> = emptyList(),
    defaultSmsSubId: Int? = null,
    highlightedSmsId: Long? = null,
    onHighlightConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onSend: (threadId: Long, address: String, body: String, subscriptionId: Int?) -> Unit,
    onRetryFailedMessage: (SmsMessageModel) -> Unit = {},
    onScheduleSend: (address: String, name: String, body: String, atMillis: Long) -> Unit,
    onToggleStar: (Long) -> Unit,
    onToggleStarMessages: (Set<Long>) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onDeleteMessages: (Set<Long>) -> Unit,
    onDeleteThread: (Long) -> Unit,
    onMarkUnread: (Long) -> Unit = {},
    onMoveCategory: (address: String, category: SmsCategory) -> Unit,
    onBlockSender: (String) -> Unit,
    onCreateReminder: (title: String, details: String, type: ReminderType, dueAtMillis: Long, sourceSmsId: Long?, sourceAddress: String?) -> Unit,
    onCopyToast: (String) -> Unit
) {
    val context = LocalContext.current
    val sortedMessages = remember(messages) { messages.sortedBy { it.timestamp } }
    val simBySubId = remember(availableSims) { availableSims.associateBy { it.subscriptionId } }
    val threadRecentSubIds = remember(sortedMessages) {
        sortedMessages.asReversed().mapNotNull { it.subscriptionId }
    }
    var manualSubId by remember(threadId) { mutableStateOf<Int?>(null) }
    val smartSuggestedSubId = remember(availableSims, threadRecentSubIds, defaultSmsSubId) {
        SimSelectionHelper.resolveSmartSubscriptionId(
            availableSims = availableSims,
            threadRecentSubIds = threadRecentSubIds,
            defaultSmsSubId = defaultSmsSubId
        )
    }
    val effectiveSubId = remember(availableSims, threadRecentSubIds, defaultSmsSubId, manualSubId) {
        SimSelectionHelper.resolveSmartSubscriptionId(
            availableSims = availableSims,
            threadRecentSubIds = threadRecentSubIds,
            defaultSmsSubId = defaultSmsSubId,
            manualOverrideSubId = manualSubId
        )
    }
    val listState = rememberLazyListState()
    var pulsedMessageId by remember(threadId) { mutableStateOf<Long?>(null) }
    var initialScrollDone by remember(threadId) { mutableStateOf(false) }

    LaunchedEffect(threadId, sortedMessages.size, highlightedSmsId) {
        if (sortedMessages.isEmpty()) return@LaunchedEffect
        val targetId = highlightedSmsId
        if (targetId != null) {
            val targetIdx = sortedMessages.indexOfFirst { it.id == targetId }
            if (targetIdx >= 0) {
                listState.scrollToItem(targetIdx)
                initialScrollDone = true
                pulsedMessageId = targetId
                delay(2_600L)
                pulsedMessageId = null
                onHighlightConsumed()
                return@LaunchedEffect
            }
        }
        if (!initialScrollDone) {
            listState.scrollToItem(sortedMessages.lastIndex)
            initialScrollDone = true
        }
    }

    val first = sortedMessages.lastOrNull()
    val address = first?.address?.takeIf { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }
        ?: fallbackAddress.trim()
    val displayName = first?.displayName?.takeIf { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }
        ?: fallbackDisplayName?.takeIf { it.isNotBlank() }
        ?: address.ifBlank { "Conversation" }
    val currentCategory = first?.category ?: SmsCategory.PERSONAL
    val canSendToAddress = SmsAddressHelper.isValidSendAddress(address)

    var draft by remember(threadId) { mutableStateOf("") }
    LaunchedEffect(threadId, initialDraft) {
        if (initialDraft.isNotBlank()) {
            draft = initialDraft
            onInitialDraftConsumed()
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<SmsMessageModel?>(null) }
    var selectedMessageIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val selectionMode = selectedMessageIds.isNotEmpty()
    var showScheduleDialog by remember { mutableStateOf(false) }
    var confirmDeleteThread by remember { mutableStateOf(false) }
    var confirmBlockSender by remember { mutableStateOf(false) }
    var confirmDeleteMessage by remember { mutableStateOf<SmsMessageModel?>(null) }
    var confirmBulkDeleteMessages by remember { mutableStateOf(false) }

    BackHandler(enabled = selectionMode) {
        selectedMessageIds = emptySet()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    navigationIcon = {
                        IconButton(onClick = { selectedMessageIds = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection")
                        }
                    },
                    title = {
                        Text(
                            text = "${selectedMessageIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            val allIds = sortedMessages.map { it.id }.toSet()
                            selectedMessageIds = if (selectedMessageIds.size >= allIds.size && allIds.isNotEmpty()) {
                                emptySet()
                            } else {
                                allIds
                            }
                        }) {
                            Icon(Icons.Default.SelectAll, contentDescription = "Select all messages")
                        }
                        IconButton(onClick = {
                            val combined = sortedMessages
                                .filter { it.id in selectedMessageIds }
                                .joinToString("\n\n") { it.body }
                            if (combined.isNotBlank()) {
                                copyToClipboard(context, "SMS", combined)
                                onCopyToast("Copied ${selectedMessageIds.size} message(s)")
                            }
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy selected")
                        }
                        IconButton(onClick = {
                            onToggleStarMessages(selectedMessageIds)
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(Icons.Default.Star, contentDescription = "Star selected", tint = AppPalette.Amber)
                        }
                        IconButton(onClick = { confirmBulkDeleteMessages = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            } else {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = categoryColor(currentCategory).copy(alpha = 0.2f),
                                    modifier = Modifier.clickable { categoryMenuExpanded = true }
                                ) {
                                    Text(
                                        text = "${currentCategory.label} ▾",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = categoryColor(currentCategory),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = categoryMenuExpanded,
                                    onDismissRequest = { categoryMenuExpanded = false }
                                ) {
                                    SmsCategory.entries.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text("Move to ${cat.label}") },
                                            onClick = {
                                                categoryMenuExpanded = false
                                                if (cat == SmsCategory.BLOCKED) {
                                                    confirmBlockSender = true
                                                } else {
                                                    onMoveCategory(address, cat)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            if (displayName != address) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = address,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (messages.any { it.isIncoming }) {
                                DropdownMenuItem(
                                    text = { Text("Mark as unread") },
                                    leadingIcon = { Icon(Icons.Default.MarkEmailUnread, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onMarkUnread(threadId)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Block sender") },
                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    confirmBlockSender = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete conversation") },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    confirmDeleteThread = true
                                }
                            )
                        }
                    }
                }
            )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val validQuickReplies = remember(quickReplies) {
                        quickReplies.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    }
                    if (canSendToAddress && validQuickReplies.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(validQuickReplies, key = { it }) { replyText ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable {
                                            draft = if (draft.isBlank()) replyText
                                            else "${draft.trimEnd()} $replyText"
                                        }
                                ) {
                                    Text(
                                        text = replyText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            if (onManageQuickReplies != null) {
                                item(key = "__manage_quick_replies__") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(onClick = onManageQuickReplies)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Edit quick replies",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Edit",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (draft.isNotBlank() && canSendToAddress) showScheduleDialog = true },
                            enabled = draft.isNotBlank() && canSendToAddress
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = "Schedule SMS",
                                tint = if (draft.isNotBlank() && canSendToAddress) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    if (canSendToAddress) "Text message" else "Replies unavailable for this sender"
                                )
                            },
                            enabled = canSendToAddress,
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        if (availableSims.size >= 2 && canSendToAddress) {
                            SimSelectorChip(
                                sims = availableSims,
                                selectedSubId = effectiveSubId,
                                smartSuggestedSubId = smartSuggestedSubId,
                                onSelect = { manualSubId = it }
                            )
                            Spacer(Modifier.width(2.dp))
                        }
                        IconButton(
                            onClick = {
                                if (draft.isNotBlank() && canSendToAddress) {
                                    onSend(threadId, address, draft, effectiveSubId)
                                    draft = ""
                                }
                            },
                            enabled = draft.isNotBlank() && canSendToAddress
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (draft.isNotBlank() && canSendToAddress) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(sortedMessages, key = { it.id }) { msg ->
                val isSelected = msg.id in selectedMessageIds
                val simLabel = if (availableSims.size >= 2) {
                    msg.subscriptionId?.let { simBySubId[it] }?.let { "SIM ${it.slotIndex + 1}" }
                } else {
                    null
                }
                MessageBubble(
                    msg = msg,
                    isSelected = isSelected,
                    isHighlighted = msg.id == pulsedMessageId,
                    simLabel = simLabel,
                    linksEnabled = !selectionMode,
                    onTap = {
                        if (selectionMode) {
                            selectedMessageIds = if (isSelected) selectedMessageIds - msg.id
                            else selectedMessageIds + msg.id
                        } else {
                            selectedMessage = msg
                        }
                    },
                    onLongPress = {
                        selectedMessageIds = if (isSelected) selectedMessageIds - msg.id
                        else selectedMessageIds + msg.id
                    },
                    onCopyOtp = { otp ->
                        copyToClipboard(context, "OTP", otp)
                        onCopyToast("Copied OTP $otp")
                    },
                    onLinkError = { onCopyToast("Unable to open link") },
                    onRetry = { onRetryFailedMessage(msg) }
                )
            }
        }
    }

    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            title = { Text("Message Actions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Press & hold text below to select & copy part:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = msg.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            copyToClipboard(context, "SMS", msg.body)
                            onCopyToast("Message copied")
                            selectedMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Copy full text", modifier = Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            onToggleStar(msg.id)
                            selectedMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (msg.isStarred) Icons.Default.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = AppPalette.Amber
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (msg.isStarred) "Unstar message" else "Star message", modifier = Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            onCreateReminder(
                                "Follow up: $displayName",
                                msg.body.take(140),
                                ReminderType.CUSTOM,
                                System.currentTimeMillis() + TimeUnit.HOURS.toMillis(3),
                                msg.id,
                                msg.address
                            )
                            selectedMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AlarmAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create reminder (+3h)", modifier = Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            confirmDeleteMessage = msg
                            selectedMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete message", color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessage = null }) { Text("Close") }
            }
        )
    }

    confirmDeleteMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { confirmDeleteMessage = null },
            title = { Text("Delete message?") },
            text = {
                Text("Delete this message from $displayName? You'll also have a few seconds to undo after confirming.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmDeleteMessage = null
                        onDeleteMessage(msg.id)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteMessage = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmBulkDeleteMessages) {
        val count = selectedMessageIds.size
        AlertDialog(
            onDismissRequest = { confirmBulkDeleteMessages = false },
            title = { Text("Delete $count message${if (count == 1) "" else "s"}?") },
            text = {
                Text("Delete the selected message(s) from $displayName? You'll also have a few seconds to undo after confirming.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmBulkDeleteMessages = false
                        val toDelete = selectedMessageIds
                        selectedMessageIds = emptySet()
                        onDeleteMessages(toDelete)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDeleteMessages = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmDeleteThread) {
        AlertDialog(
            onDismissRequest = { confirmDeleteThread = false },
            title = { Text("Delete conversation?") },
            text = {
                Text("Delete all ${sortedMessages.size} message(s) from $displayName? You'll also have a few seconds to undo after confirming.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmDeleteThread = false
                        onDeleteThread(threadId)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteThread = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmBlockSender) {
        AlertDialog(
            onDismissRequest = { confirmBlockSender = false },
            title = { Text("Block sender?") },
            text = {
                Text("Future messages from $displayName will be muted and moved to Blocked. You can undo or unblock anytime in Settings.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmBlockSender = false
                        onBlockSender(address)
                    }
                ) { Text("Block") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBlockSender = false }) { Text("Cancel") }
            }
        )
    }

    if (showScheduleDialog) {
        var selectedDelayMs by remember { mutableLongStateOf(TimeUnit.HOURS.toMillis(1)) }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Sending to $displayName:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(draft, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    val presets = listOf(
                        "In 15 min" to TimeUnit.MINUTES.toMillis(15),
                        "In 1 hour" to TimeUnit.HOURS.toMillis(1),
                        "In 3 hours" to TimeUnit.HOURS.toMillis(3),
                        "Tomorrow (+24h)" to TimeUnit.HOURS.toMillis(24)
                    )
                    presets.forEach { (label, delay) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedDelayMs == delay) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDelayMs = delay }
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                fontWeight = if (selectedDelayMs == delay) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onScheduleSend(address, displayName, draft, System.currentTimeMillis() + selectedDelayMs)
                    draft = ""
                    showScheduleDialog = false
                }) { Text("Schedule") }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    msg: SmsMessageModel,
    isSelected: Boolean,
    isHighlighted: Boolean = false,
    simLabel: String? = null,
    linksEnabled: Boolean = true,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onLinkError: () -> Unit = {},
    onRetry: () -> Unit = {}
) {
    val context = LocalContext.current
    val isIncoming = msg.isIncoming
    val baseBubbleColor = when {
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        isIncoming -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val bubbleColor by animateColorAsState(
        targetValue = if (isHighlighted && !isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
        } else {
            baseBubbleColor
        },
        animationSpec = tween(durationMillis = 420),
        label = "smsHighlightFill"
    )
    val highlightBorderColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 420),
        label = "smsHighlightBorder"
    )
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onBackground
        isIncoming -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val linkColor = if (isIncoming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer
    val detectedLinks = remember(msg.body) { MessageLinkHelper.findLinks(msg.body) }
    val annotatedBody = remember(msg.body, detectedLinks, linkColor, linksEnabled) {
        buildAnnotatedString {
            append(msg.body)
            detectedLinks.forEach { link ->
                if (linksEnabled) {
                    addLink(
                        LinkAnnotation.Url(
                            url = link.url,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = TextDecoration.Underline
                                )
                            ),
                            linkInteractionListener = {
                                val opened = runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(link.url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }.isSuccess
                                if (!opened) onLinkError()
                            }
                        ),
                        start = link.start,
                        end = link.end
                    )
                } else {
                    addStyle(
                        SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        ),
                        start = link.start,
                        end = link.end
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                else Modifier
            ),
        horizontalAlignment = if (isIncoming) Alignment.Start else Alignment.End
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSelected && isIncoming) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isIncoming) 4.dp else 18.dp,
                    bottomEnd = if (isIncoming) 18.dp else 4.dp
                ),
                color = bubbleColor,
                border = if (highlightBorderColor != Color.Transparent) BorderStroke(1.5.dp, highlightBorderColor) else null,
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = annotatedBody,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor
                )
                if (msg.isOtp && msg.otpCode != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.clickable { onCopyOtp(msg.otpCode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Copy OTP",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Copy OTP: ${msg.otpCode}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
            }
            if (isSelected && !isIncoming) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            if (msg.isStarred) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = "Starred",
                    tint = AppPalette.Amber,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = formatFullDateTime(msg.timestamp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (simLabel != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "• $simLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
            if (!msg.isIncoming) {
                when (msg.sendStatus) {
                    SmsSendStatus.SENDING -> {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "• Sending…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SmsSendStatus.FAILED -> {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "• Not sent · Tap to retry",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable(onClick = onRetry)
                        )
                    }
                    SmsSendStatus.NORMAL -> Unit
                }
            }
        }
    }
}
