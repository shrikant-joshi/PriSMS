package com.fortytwoquirks.prisms.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsThreadSummary
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.ui.InboxFilter
import com.fortytwoquirks.prisms.ui.components.CompactTag
import com.fortytwoquirks.prisms.ui.components.EmptyStateCard
import com.fortytwoquirks.prisms.ui.components.SenderAvatar
import com.fortytwoquirks.prisms.ui.components.categoryColor
import com.fortytwoquirks.prisms.ui.components.copyToClipboard
import com.fortytwoquirks.prisms.ui.components.formatRelativeTime
import com.fortytwoquirks.prisms.ui.components.reminderColor
import com.fortytwoquirks.prisms.ui.theme.AppPalette
import kotlinx.coroutines.flow.distinctUntilChanged

private data class CategoryPickerRequest(
    val targets: List<SmsThreadSummary>,
    val clearSelectionOnApply: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun InboxScreen(
    threads: List<SmsThreadSummary>,
    isLoading: Boolean = false,
    archivedThreadIds: Set<Long>,
    pendingDeletedThreadIds: Set<Long>,
    leftSwipeAction: SwipeAction,
    rightSwipeAction: SwipeAction,
    edgeTabSwipeEnabled: Boolean,
    edgeStripWidthDp: Int,
    activeFilter: InboxFilter,
    unreadOnly: Boolean,
    searchQuery: String,
    isDefaultSms: Boolean,
    hasSmsPermission: Boolean,
    onSelectFilter: (InboxFilter) -> Unit,
    onToggleUnread: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenThread: (Long) -> Unit,
    onNewMessage: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onDeleteThread: (Long) -> Unit,
    onDeleteThreads: (Set<Long>) -> Unit,
    onArchiveThread: (Long) -> Unit,
    onArchiveThreads: (Set<Long>) -> Unit,
    onMarkThreadsRead: (Set<Long>) -> Unit,
    onMarkThreadsUnread: (Set<Long>) -> Unit = {},
    onToggleThreadStar: (Long) -> Unit,
    onMarkThreadRead: (Long) -> Unit,
    onMoveSenderCategory: (address: String, category: SmsCategory) -> Unit,
    onMoveSendersCategory: (addresses: List<String>, category: SmsCategory) -> Unit = { addrs, cat ->
        addrs.forEach { onMoveSenderCategory(it, cat) }
    },
    onRequestDefaultSms: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var categoryPickerRequest by remember { mutableStateOf<CategoryPickerRequest?>(null) }
    var confirmDeleteThread by remember { mutableStateOf<SmsThreadSummary?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var confirmBlockRequest by remember { mutableStateOf<CategoryPickerRequest?>(null) }
    var selectedThreadIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val selectionMode = selectedThreadIds.isNotEmpty()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = selectionMode || searchExpanded) {
        if (selectionMode) {
            selectedThreadIds = emptySet()
        } else {
            onSearchChange("")
            searchExpanded = false
        }
    }

    val pagerSwipeEnabled = leftSwipeAction == SwipeAction.TAB_CHANGE || rightSwipeAction == SwipeAction.TAB_CHANGE
    val pagerState = rememberPagerState(
        initialPage = activeFilter.ordinal,
        pageCount = { InboxFilter.entries.size }
    )

    val pageScrollSpec = remember {
        spring<Float>(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val currentActiveFilter by rememberUpdatedState(activeFilter)
    val currentOnSelectFilter by rememberUpdatedState(onSelectFilter)

    LaunchedEffect(activeFilter) {
        if (pagerState.settledPage != activeFilter.ordinal || pagerState.targetPage != activeFilter.ordinal) {
            pagerState.animateScrollToPage(
                page = activeFilter.ordinal,
                animationSpec = pageScrollSpec
            )
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val target = InboxFilter.entries[page]
                if (target != currentActiveFilter) {
                    currentOnSelectFilter(target)
                }
            }
    }

    val visibleThreads = remember(threads, archivedThreadIds, pendingDeletedThreadIds) {
        threads.filter {
            it.category != SmsCategory.BLOCKED &&
                it.threadId !in archivedThreadIds &&
                it.threadId !in pendingDeletedThreadIds
        }
    }

    fun executeSwipe(action: SwipeAction, thread: SmsThreadSummary) {
        when (action) {
            SwipeAction.DELETE -> confirmDeleteThread = thread
            SwipeAction.ARCHIVE -> onArchiveThread(thread.threadId)
            SwipeAction.CHANGE_CATEGORY -> categoryPickerRequest = CategoryPickerRequest(
                targets = listOf(thread),
                clearSelectionOnApply = false
            )
            SwipeAction.TOGGLE_STAR -> onToggleThreadStar(thread.threadId)
            SwipeAction.MARK_READ -> onMarkThreadRead(thread.threadId)
            SwipeAction.TAB_CHANGE, SwipeAction.NONE -> Unit
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewMessage,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "New message")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            if (!isDefaultSms) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Set as Default SMS App",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Unlock live sorting, auto-clean & OTP delete.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(onClick = onRequestDefaultSms) {
                            Text("Enable")
                        }
                    }
                }
            }

            if (selectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { selectedThreadIds = emptySet() },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear selection",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = "${selectedThreadIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                        )
                        IconButton(
                            onClick = {
                                val pageFilter = InboxFilter.entries[pagerState.currentPage]
                                val q = searchQuery.trim().lowercase()
                                val currentPageIds = visibleThreads.filter { t ->
                                    val categoryMatch = when (pageFilter) {
                                        InboxFilter.PERSONAL -> t.category == SmsCategory.PERSONAL
                                        InboxFilter.TRANSACTIONS -> t.category == SmsCategory.TRANSACTIONS
                                        InboxFilter.PROMOTIONS -> t.category == SmsCategory.PROMOTIONS
                                        InboxFilter.STARRED -> t.isStarred
                                        InboxFilter.ALL -> true
                                    }
                                    val unreadMatch = !unreadOnly || t.unreadCount > 0
                                    val queryMatch = q.isEmpty() ||
                                        t.displayName.lowercase().contains(q) ||
                                        t.address.lowercase().contains(q) ||
                                        t.latestBody.lowercase().contains(q)
                                    categoryMatch && unreadMatch && queryMatch
                                }.map { it.threadId }.toSet()
                                selectedThreadIds = if (currentPageIds.isNotEmpty() && currentPageIds.all { it in selectedThreadIds }) {
                                    selectedThreadIds - currentPageIds
                                } else {
                                    currentPageIds
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.SelectAll,
                                contentDescription = "Select all",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        val allSelectedRead = remember(visibleThreads, selectedThreadIds) {
                            val selected = visibleThreads.filter { it.threadId in selectedThreadIds }
                            selected.isNotEmpty() && selected.all { it.unreadCount == 0 }
                        }
                        IconButton(
                            onClick = {
                                val ids = selectedThreadIds
                                selectedThreadIds = emptySet()
                                if (allSelectedRead) {
                                    onMarkThreadsUnread(ids)
                                } else {
                                    onMarkThreadsRead(ids)
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                if (allSelectedRead) Icons.Default.MarkEmailUnread else Icons.Default.MarkEmailRead,
                                contentDescription = if (allSelectedRead) "Mark selected unread" else "Mark selected read",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                val selectedThreads = visibleThreads.filter { it.threadId in selectedThreadIds }
                                if (selectedThreads.isNotEmpty()) {
                                    categoryPickerRequest = CategoryPickerRequest(
                                        targets = selectedThreads,
                                        clearSelectionOnApply = true
                                    )
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Label,
                                contentDescription = "Change type",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                onArchiveThreads(selectedThreadIds)
                                selectedThreadIds = emptySet()
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Archive,
                                contentDescription = "Archive selected",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { confirmBulkDelete = true },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete selected",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            } else if (searchExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search senders or messages...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        onSearchChange("")
                        searchExpanded = false
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Close search")
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = unreadOnly,
                        onClick = onToggleUnread,
                        label = { Text("Unread only", style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.MarkEmailUnread,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                    if (!hasSmsPermission) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "DEMO",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { searchExpanded = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = pagerSwipeEnabled && !selectionMode,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    val pageFilter = InboxFilter.entries[pageIndex]
                    val filteredThreads = remember(visibleThreads, pageFilter, unreadOnly, searchQuery) {
                        val q = searchQuery.trim().lowercase()
                        visibleThreads.filter { t ->
                            val categoryMatch = when (pageFilter) {
                                InboxFilter.PERSONAL -> t.category == SmsCategory.PERSONAL
                                InboxFilter.TRANSACTIONS -> t.category == SmsCategory.TRANSACTIONS
                                InboxFilter.PROMOTIONS -> t.category == SmsCategory.PROMOTIONS
                                InboxFilter.STARRED -> t.isStarred
                                InboxFilter.ALL -> true
                            }
                            val unreadMatch = !unreadOnly || t.unreadCount > 0
                            val queryMatch = q.isEmpty() ||
                                t.displayName.lowercase().contains(q) ||
                                t.address.lowercase().contains(q) ||
                                t.latestBody.lowercase().contains(q)
                            categoryMatch && unreadMatch && queryMatch
                        }
                    }

                    if (filteredThreads.isEmpty()) {
                        if (isLoading) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp
                                )
                            }
                        } else {
                            EmptyStateCard(
                                icon = Icons.Outlined.Inbox,
                                title = "No messages in ${pageFilter.label}",
                                subtitle = when {
                                    pageFilter == InboxFilter.STARRED -> "Star important texts inside any conversation to keep them right here."
                                    unreadOnly -> "You're all caught up on unread messages in ${pageFilter.label}."
                                    else -> "Swipe from either edge to switch tabs, or adjust swipe actions in Settings."
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(filteredThreads, key = { "${pageFilter.name}_${it.threadId}" }) { thread ->
                                val isSelected = thread.threadId in selectedThreadIds
                                val rowLeftActive = !selectionMode && leftSwipeAction !in setOf(SwipeAction.TAB_CHANGE, SwipeAction.NONE)
                                val rowRightActive = !selectionMode && rightSwipeAction !in setOf(SwipeAction.TAB_CHANGE, SwipeAction.NONE)

                                val handleClick: () -> Unit = {
                                    if (selectionMode) {
                                        selectedThreadIds = if (isSelected) selectedThreadIds - thread.threadId
                                        else selectedThreadIds + thread.threadId
                                    } else {
                                        onOpenThread(thread.threadId)
                                    }
                                }
                                val handleLongClick: () -> Unit = {
                                    selectedThreadIds = if (isSelected) selectedThreadIds - thread.threadId
                                    else selectedThreadIds + thread.threadId
                                }

                                if (rowLeftActive || rowRightActive) {
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            when (value) {
                                                SwipeToDismissBoxValue.EndToStart -> if (rowLeftActive) {
                                                    executeSwipe(leftSwipeAction, thread)
                                                }
                                                SwipeToDismissBoxValue.StartToEnd -> if (rowRightActive) {
                                                    executeSwipe(rightSwipeAction, thread)
                                                }
                                                SwipeToDismissBoxValue.Settled -> Unit
                                            }
                                            false
                                        },
                                        positionalThreshold = { it * 0.45f }
                                    )
                                    SwipeToDismissBox(
                                        state = dismissState,
                                        enableDismissFromEndToStart = rowLeftActive,
                                        enableDismissFromStartToEnd = rowRightActive,
                                        backgroundContent = {
                                            val direction = dismissState.dismissDirection
                                            val action = when (direction) {
                                                SwipeToDismissBoxValue.EndToStart -> leftSwipeAction
                                                SwipeToDismissBoxValue.StartToEnd -> rightSwipeAction
                                                SwipeToDismissBoxValue.Settled -> SwipeAction.NONE
                                            }
                                            val (bg, icon) = swipeVisuals(action)
                                            val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                                Alignment.CenterStart
                                            } else {
                                                Alignment.CenterEnd
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(bg)
                                                    .padding(horizontal = 20.dp),
                                                contentAlignment = alignment
                                            ) {
                                                if (icon != null && action != SwipeAction.NONE) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(icon, contentDescription = action.label, tint = Color.White, modifier = Modifier.size(20.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(action.label, color = Color.White, style = MaterialTheme.typography.labelLarge)
                                                    }
                                                }
                                            }
                                        },
                                        content = {
                                            ThreadRow(
                                                thread = thread,
                                                isSelected = isSelected,
                                                showCategoryTag = activeFilter == InboxFilter.ALL || activeFilter == InboxFilter.STARRED,
                                                onClick = handleClick,
                                                onLongClick = handleLongClick,
                                                onChangeCategory = {
                                                    if (selectionMode) handleClick() else categoryPickerRequest = CategoryPickerRequest(listOf(thread), clearSelectionOnApply = false)
                                                },
                                                onCopyOtp = { otp ->
                                                    copyToClipboard(context, "OTP", otp)
                                                    onCopyOtp(otp)
                                                }
                                            )
                                        }
                                    )
                                } else {
                                    ThreadRow(
                                        thread = thread,
                                        isSelected = isSelected,
                                        showCategoryTag = activeFilter == InboxFilter.ALL || activeFilter == InboxFilter.STARRED,
                                        onClick = handleClick,
                                        onLongClick = handleLongClick,
                                        onChangeCategory = {
                                            if (selectionMode) handleClick() else categoryPickerRequest = CategoryPickerRequest(listOf(thread), clearSelectionOnApply = false)
                                        },
                                        onCopyOtp = { otp ->
                                            copyToClipboard(context, "OTP", otp)
                                            onCopyOtp(otp)
                                        }
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 66.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }

                // Edge hotspot strips: swipe inward from either edge to switch tabs,
                // while swiping anywhere inside the list acts on the message underneath.
                if (!pagerSwipeEnabled && edgeTabSwipeEnabled && edgeStripWidthDp > 0 && !selectionMode) {
                    val stripWidth = edgeStripWidthDp.dp
                    val density = LocalDensity.current
                    val triggerThresholdPx = with(density) { 24.dp.toPx() }
                    var leftEdgeDragging by remember { mutableStateOf(false) }
                    var rightEdgeDragging by remember { mutableStateOf(false) }

                    // Left edge -> swipe right for previous tab
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .width(stripWidth)
                            .pointerInput(triggerThresholdPx) {
                                var totalDrag = 0f
                                var triggered = false
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        totalDrag = 0f
                                        triggered = false
                                        leftEdgeDragging = true
                                    },
                                    onDragEnd = { leftEdgeDragging = false },
                                    onDragCancel = { leftEdgeDragging = false },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        totalDrag += dragAmount
                                        val page = pagerState.targetPage
                                        if (!triggered && totalDrag > triggerThresholdPx && page > 0) {
                                            triggered = true
                                            val nextFilter = InboxFilter.entries[page - 1]
                                            if (currentActiveFilter != nextFilter) {
                                                currentOnSelectFilter(nextFilter)
                                            } else {
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(page - 1, animationSpec = pageScrollSpec)
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        // Exclude thumb zone (~190dp) from Android edge back gesture so swipes don't randomly drop
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth()
                                .height(190.dp)
                                .systemGestureExclusion()
                        )
                        if (leftEdgeDragging) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(3.dp)
                                    .fillMaxHeight(0.35f)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                            )
                        }
                    }

                    // Right edge -> swipe left for next tab
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(stripWidth)
                            .pointerInput(triggerThresholdPx) {
                                var totalDrag = 0f
                                var triggered = false
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        totalDrag = 0f
                                        triggered = false
                                        rightEdgeDragging = true
                                    },
                                    onDragEnd = { rightEdgeDragging = false },
                                    onDragCancel = { rightEdgeDragging = false },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        totalDrag += dragAmount
                                        val page = pagerState.targetPage
                                        if (!triggered && totalDrag < -triggerThresholdPx && page < InboxFilter.entries.lastIndex) {
                                            triggered = true
                                            val nextFilter = InboxFilter.entries[page + 1]
                                            if (currentActiveFilter != nextFilter) {
                                                currentOnSelectFilter(nextFilter)
                                            } else {
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(page + 1, animationSpec = pageScrollSpec)
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxWidth()
                                .height(190.dp)
                                .systemGestureExclusion()
                        )
                        if (rightEdgeDragging) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(3.dp)
                                    .fillMaxHeight(0.35f)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                            )
                        }
                    }
                }
            }
        }
    }

    categoryPickerRequest?.let { request ->
        val targets = request.targets
        AlertDialog(
            onDismissRequest = { categoryPickerRequest = null },
            title = {
                Text(
                    if (targets.size == 1) "Move ${targets.first().displayName}"
                    else "Move ${targets.size} conversations"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmsCategory.entries.forEach { cat ->
                        val isCurrentCategory = targets.isNotEmpty() && targets.all { it.category == cat }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCurrentCategory) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    categoryPickerRequest = null
                                    if (cat == SmsCategory.BLOCKED) {
                                        confirmBlockRequest = request
                                    } else {
                                        if (request.clearSelectionOnApply) selectedThreadIds = emptySet()
                                        onMoveSendersCategory(targets.map { it.address }, cat)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(categoryColor(cat))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(cat.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { categoryPickerRequest = null }) { Text("Cancel") }
            }
        )
    }

    confirmDeleteThread?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteThread = null },
            title = { Text("Delete conversation?") },
            text = {
                Text(
                    "Delete ${target.messageCount} message(s) from ${target.displayName}? You'll also have a few seconds to undo after confirming."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmDeleteThread = null
                        onDeleteThread(target.threadId)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteThread = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmBulkDelete) {
        val count = selectedThreadIds.size
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete $count conversation${if (count == 1) "" else "s"}?") },
            text = {
                Text("Delete the selected conversation(s)? You'll also have a few seconds to undo after confirming.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmBulkDelete = false
                        val toDelete = selectedThreadIds
                        selectedThreadIds = emptySet()
                        onDeleteThreads(toDelete)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") }
            }
        )
    }

    confirmBlockRequest?.let { request ->
        val targets = request.targets
        val distinctCount = targets.distinctBy { it.address }.size
        AlertDialog(
            onDismissRequest = { confirmBlockRequest = null },
            title = { Text(if (distinctCount == 1) "Block sender?" else "Block $distinctCount senders?") },
            text = {
                Text(
                    if (distinctCount == 1) {
                        "Future messages from ${targets.first().displayName} will be muted and moved to Blocked. You can undo or unblock anytime."
                    } else {
                        "Future messages from these $distinctCount senders will be muted and moved to Blocked. You can undo or unblock anytime."
                    }
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmBlockRequest = null
                        if (request.clearSelectionOnApply) selectedThreadIds = emptySet()
                        onMoveSendersCategory(targets.map { it.address }, SmsCategory.BLOCKED)
                    }
                ) { Text("Block") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBlockRequest = null }) { Text("Cancel") }
            }
        )
    }
}

private fun swipeVisuals(action: SwipeAction) = when (action) {
    SwipeAction.DELETE -> AppPalette.Rose to Icons.Default.Delete
    SwipeAction.ARCHIVE -> AppPalette.Emerald to Icons.Default.Archive
    SwipeAction.CHANGE_CATEGORY -> AppPalette.SkyDark to Icons.AutoMirrored.Filled.Label
    SwipeAction.TOGGLE_STAR -> AppPalette.Amber to Icons.Default.Star
    SwipeAction.MARK_READ -> AppPalette.SkyDark to Icons.Default.MarkEmailRead
    SwipeAction.TAB_CHANGE, SwipeAction.NONE -> Color.Transparent to null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThreadRow(
    thread: SmsThreadSummary,
    isSelected: Boolean,
    showCategoryTag: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onChangeCategory: () -> Unit,
    onCopyOtp: (String) -> Unit
) {
    val unread = thread.unreadCount > 0
    val accent = categoryColor(thread.category)
    val rowBg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        unread -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.background
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(62.dp)
                .background(
                    when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        unread -> MaterialTheme.colorScheme.primary
                        else -> Color.Transparent
                    }
                )
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 11.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                SenderAvatar(
                    name = thread.displayName,
                    size = 40.dp,
                    accentOverride = accent,
                    isUnread = unread
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = thread.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (unread) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (unread) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (thread.reminderType != null) {
                            Spacer(Modifier.width(6.dp))
                            CompactTag(
                                label = thread.reminderType.label,
                                color = reminderColor(thread.reminderType),
                                onClick = onChangeCategory
                            )
                        } else if (showCategoryTag) {
                            Spacer(Modifier.width(6.dp))
                            CompactTag(
                                label = thread.category.label,
                                color = categoryColor(thread.category),
                                onClick = onChangeCategory
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    if (thread.isStarred) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "Starred",
                            tint = AppPalette.Amber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = formatRelativeTime(thread.latestTimestamp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                        color = if (unread) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = thread.latestBody.replace("\n", " "),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
                        color = if (unread) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = thread.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                if (thread.hasOtp && thread.lastOtp != null) {
                    Spacer(Modifier.height(5.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.clickable { onCopyOtp(thread.lastOtp) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Copy OTP",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "OTP ${thread.lastOtp}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
