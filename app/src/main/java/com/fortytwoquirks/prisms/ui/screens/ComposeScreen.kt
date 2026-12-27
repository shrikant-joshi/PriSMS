package com.fortytwoquirks.prisms.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.data.ContactSuggestion
import com.fortytwoquirks.prisms.domain.SimSelectionHelper
import com.fortytwoquirks.prisms.domain.SimSlotInfo
import com.fortytwoquirks.prisms.domain.SmsAddressHelper
import com.fortytwoquirks.prisms.domain.SmsThreadSummary
import com.fortytwoquirks.prisms.ui.components.SenderAvatar
import com.fortytwoquirks.prisms.ui.components.SimSelectorChip
import java.util.concurrent.TimeUnit

private data class RecipientOption(
    val name: String,
    val address: String,
    val existingThreadId: Long? = null
)

/**
 * Email-style SMS compose screen (without CC/BCC).
 * Automatically routes to the existing conversation history in ThreadScreen
 * whenever the chosen or typed phone number already has prior messages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeScreen(
    threads: List<SmsThreadSummary>,
    contactSuggestions: List<ContactSuggestion>,
    signatureEnabled: Boolean,
    signatureText: String,
    availableSims: List<SimSlotInfo> = emptyList(),
    defaultSmsSubId: Int? = null,
    initialAddress: String = "",
    initialDraft: String = "",
    onSearchContacts: (String) -> Unit,
    onOpenExistingThread: (threadId: Long, draft: String) -> Unit,
    onSendNew: (address: String, displayName: String, body: String, subscriptionId: Int?) -> Unit,
    onScheduleNew: (address: String, displayName: String, body: String, atMillis: Long) -> Unit,
    onBack: () -> Unit
) {
    var manualSubId by remember { mutableStateOf<Int?>(null) }
    val smartSuggestedSubId = remember(availableSims, defaultSmsSubId) {
        SimSelectionHelper.resolveSmartSubscriptionId(
            availableSims = availableSims,
            threadRecentSubIds = emptyList(),
            defaultSmsSubId = defaultSmsSubId
        )
    }
    val effectiveSubId = remember(availableSims, smartSuggestedSubId, manualSubId) {
        SimSelectionHelper.resolveSmartSubscriptionId(
            availableSims = availableSims,
            threadRecentSubIds = emptyList(),
            defaultSmsSubId = defaultSmsSubId,
            manualOverrideSubId = manualSubId
        )
    }
    var recipientQuery by remember(initialAddress) { mutableStateOf(initialAddress) }
    var selectedRecipient by remember(initialAddress) {
        mutableStateOf(
            initialAddress.takeIf { SmsAddressHelper.isValidSendAddress(it) }?.let { addr ->
                RecipientOption(name = addr, address = addr, existingThreadId = null)
            }
        )
    }
    var body by remember(initialDraft) { mutableStateOf(initialDraft) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    val toFocusRequester = remember { FocusRequester() }
    val bodyFocusRequester = remember { FocusRequester() }

    BackHandler(onBack = onBack)

    // Initial focus: To field if empty, otherwise straight into message body
    LaunchedEffect(Unit) {
        if (selectedRecipient == null) {
            runCatching { toFocusRequester.requestFocus() }
        } else {
            runCatching { bodyFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(recipientQuery, selectedRecipient) {
        if (selectedRecipient == null) {
            onSearchContacts(recipientQuery)
        }
    }

    // Build deduplicated autocomplete list: existing threads first, then device contacts
    val suggestions = remember(recipientQuery, threads, contactSuggestions, selectedRecipient) {
        if (selectedRecipient != null) return@remember emptyList()
        val q = recipientQuery.trim()
        val qLower = q.lowercase()
        val qMatch = SmsAddressHelper.normalizeForMatch(q)
        val seen = mutableSetOf<String>()
        val items = mutableListOf<RecipientOption>()

        val matchingThreads = threads.filter { t ->
            if (q.isEmpty()) SmsAddressHelper.isValidSendAddress(t.address)
            else {
                t.displayName.lowercase().contains(qLower) ||
                    t.address.lowercase().contains(qLower) ||
                    (qMatch.length >= 3 && SmsAddressHelper.normalizeForMatch(t.address).contains(qMatch))
            }
        }.filter { SmsAddressHelper.isValidSendAddress(it.address) }
            .sortedByDescending { it.latestTimestamp }
            .take(8)

        for (t in matchingThreads) {
            val key = SmsAddressHelper.normalizeForMatch(t.address)
            if (key.isNotEmpty() && seen.add(key)) {
                items += RecipientOption(
                    name = t.displayName,
                    address = t.address,
                    existingThreadId = t.threadId
                )
            }
        }

        for (c in contactSuggestions) {
            val key = SmsAddressHelper.normalizeForMatch(c.phoneNumber)
            if (key.isEmpty() || !seen.add(key)) continue
            val existing = threads.firstOrNull { SmsAddressHelper.sameRecipient(it.address, c.phoneNumber) }
            items += RecipientOption(
                name = c.name,
                address = c.phoneNumber,
                existingThreadId = existing?.threadId
            )
            if (items.size >= 14) break
        }
        items
    }

    // Helper: commit a recipient, jumping straight to history if prior thread exists
    fun pickRecipient(option: RecipientOption) {
        errorMessage = null
        val matchedThread = option.existingThreadId?.let { id ->
            threads.firstOrNull { it.threadId == id }
        } ?: threads.firstOrNull { SmsAddressHelper.sameRecipient(it.address, option.address) }

        if (matchedThread != null) {
            onOpenExistingThread(matchedThread.threadId, body)
        } else {
            selectedRecipient = option
            recipientQuery = option.address
            runCatching { bodyFocusRequester.requestFocus() }
        }
    }

    fun tryLockTypedRecipient(): Boolean {
        val raw = recipientQuery.trim()
        if (!SmsAddressHelper.isValidSendAddress(raw)) {
            errorMessage = "Enter a valid phone number or pick a contact"
            return false
        }
        val clean = SmsAddressHelper.sanitizeForSend(raw)
        val matchedThread = threads.firstOrNull { SmsAddressHelper.sameRecipient(it.address, clean) }
        if (matchedThread != null) {
            onOpenExistingThread(matchedThread.threadId, body)
            return false // Navigated away to history
        }
        val contactName = contactSuggestions.firstOrNull {
            SmsAddressHelper.sameRecipient(it.phoneNumber, clean)
        }?.name ?: raw
        selectedRecipient = RecipientOption(name = contactName, address = clean)
        errorMessage = null
        runCatching { bodyFocusRequester.requestFocus() }
        return true
    }

    val effectiveAddress = selectedRecipient?.address ?: recipientQuery.trim()
    val hasValidRecipient = SmsAddressHelper.isValidSendAddress(effectiveAddress)
    val canSend = hasValidRecipient && body.isNotBlank()
    val (charCount, segmentCap, segmentCount) = remember(body) {
        SmsAddressHelper.estimateSmsSegments(body)
    }

    fun handleSend() {
        val addr = selectedRecipient?.address ?: recipientQuery.trim()
        if (!SmsAddressHelper.isValidSendAddress(addr)) {
            errorMessage = "Enter a valid phone number before sending"
            runCatching { toFocusRequester.requestFocus() }
            return
        }
        if (body.isBlank()) {
            errorMessage = "Write a message before sending"
            runCatching { bodyFocusRequester.requestFocus() }
            return
        }
        val cleanAddr = SmsAddressHelper.sanitizeForSend(addr)
        val existing = threads.firstOrNull { SmsAddressHelper.sameRecipient(it.address, cleanAddr) }
        val displayName = selectedRecipient?.name?.takeIf { it.isNotBlank() } ?: cleanAddr
        errorMessage = null
        if (existing != null) {
            // Even if user typed a matching number manually without tapping a suggestion,
            // open the thread history cleanly and send right inside that conversation!
            onSendNew(existing.address, existing.displayName, body, effectiveSubId)
        } else {
            onSendNew(cleanAddr, displayName, body, effectiveSubId)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                TopAppBar(
                    modifier = Modifier.statusBarsPadding(),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Text(
                            text = "New Message",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (hasValidRecipient && body.isNotBlank()) {
                                    showScheduleDialog = true
                                } else {
                                    errorMessage = if (!hasValidRecipient) "Enter a valid phone number" else "Write a message first"
                                }
                            },
                            enabled = canSend
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = "Schedule SMS",
                                tint = if (canSend) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        }
                        IconButton(
                            onClick = { handleSend() },
                            enabled = canSend
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send SMS",
                                tint = if (canSend) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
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
                    modifier = Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$charCount / $segmentCap • $segmentCount SMS",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (signatureEnabled && signatureText.isNotBlank()) {
                                Text(
                                    text = "+ Signature: ${signatureText.trim()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (availableSims.size >= 2) {
                                SimSelectorChip(
                                    sims = availableSims,
                                    selectedSubId = effectiveSubId,
                                    smartSuggestedSubId = smartSuggestedSubId,
                                    onSelect = { manualSubId = it }
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Button(
                                onClick = { handleSend() },
                                enabled = canSend,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Email-style "To" row (no CC / BCC)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "To",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp)
                )

                val picked = selectedRecipient
                if (picked != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (picked.name != picked.address) "${picked.name} • ${picked.address}" else picked.address,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Change recipient",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        selectedRecipient = null
                                        recipientQuery = ""
                                    }
                            )
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        if (recipientQuery.isEmpty()) {
                            Text(
                                text = "Name or phone number",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                        BasicTextField(
                            value = recipientQuery,
                            onValueChange = { raw ->
                                recipientQuery = raw
                                errorMessage = null
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { tryLockTypedRecipient() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(toFocusRequester)
                        )
                    }
                    if (recipientQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { recipientQuery = ""; errorMessage = null },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 52.dp, end = 16.dp, bottom = 6.dp)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Live contact & recent-conversation suggestions while entering "To"
            if (selectedRecipient == null && suggestions.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(
                            items = suggestions,
                            key = { "${it.existingThreadId ?: "c"}_${it.address}" }
                        ) { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pickRecipient(option) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SenderAvatar(name = option.name, size = 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = option.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (option.existingThreadId != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "History",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                modifier = Modifier.padding(start = 64.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            } else if (selectedRecipient == null &&
                SmsAddressHelper.isValidSendAddress(recipientQuery.trim()) &&
                recipientQuery.trim().filter { it.isDigit() }.length >= 3
            ) {
                val clean = SmsAddressHelper.sanitizeForSend(recipientQuery.trim())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { tryLockTypedRecipient() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SenderAvatar(name = clean, size = 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Send to $clean",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Email-style open message body area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (body.isEmpty()) {
                    Text(
                        text = "Write your message…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                BasicTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        if (errorMessage != null) errorMessage = null
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(bodyFocusRequester)
                )
            }
        }
    }

    if (showScheduleDialog) {
        val options = listOf(
            "In 15 minutes" to TimeUnit.MINUTES.toMillis(15),
            "In 1 hour" to TimeUnit.HOURS.toMillis(1),
            "In 3 hours" to TimeUnit.HOURS.toMillis(3),
            "Tomorrow (24h)" to TimeUnit.DAYS.toMillis(1)
        )
        var selectedDelayMs by remember { mutableLongStateOf(options[1].second) }

        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Schedule Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { (label, delay) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selectedDelayMs == delay) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable { selectedDelayMs = delay }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selectedDelayMs == delay) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val addr = SmsAddressHelper.sanitizeForSend(effectiveAddress)
                    val name = selectedRecipient?.name?.takeIf { it.isNotBlank() } ?: addr
                    onScheduleNew(addr, name, body, System.currentTimeMillis() + selectedDelayMs)
                    showScheduleDialog = false
                }) { Text("Schedule") }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") }
            }
        )
    }
}
