package com.crawl.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.ui.state.FriendsViewModel
import com.crawl.app.ui.state.NotificationViewModel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crawl.app.data.Bar
import com.crawl.app.data.Crawl
import com.crawl.app.ui.components.BarImagePlaceholder
import androidx.compose.ui.graphics.Brush

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrawlPlannerScreen(
    bars: List<Bar> = emptyList(),
    crawlBarIds: List<String> = emptyList(),
    activeCrawl: Crawl? = null,
    onAddBar: (String) -> Unit = {},
    onRemoveBar: (String) -> Unit = {},
    onMoveStop: (Int, Int) -> Unit = { _, _ -> },
    onSaveCrawl: (name: String, crawlId: String?) -> Unit = { _, _ -> },
    onViewSummaryClicked: () -> Unit = {},
    isCrawlStarted: Boolean = false,
    onStartCrawl: () -> Unit = {},
) {
    val context = LocalContext.current
    val itineraryBars = remember(crawlBarIds, bars) {
        crawlBarIds.mapNotNull { id -> bars.find { it.id == id } ?: com.crawl.app.data.MockData.getBar(id) }
    }

    var stayTimes by remember { mutableStateOf(mapOf<String, Int>()) } // barId -> stay minutes

    var showAddBarDialog by remember { mutableStateOf(false) }
    var showInviteFriendsDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var crawlNameInput by remember(activeCrawl) { mutableStateOf(activeCrawl?.name ?: "My Bar Crawl") }
    var searchQuery by remember { mutableStateOf("") }
    val searchResults = remember(searchQuery, bars) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) bars else bars.filter {
            it.name.lowercase().contains(q) || it.address.lowercase().contains(q)
        }
    }

    if (showAddBarDialog) {
        AlertDialog(
            onDismissRequest = { showAddBarDialog = false },
            title = { Text("Search & Add Bar") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search bars...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (searchResults.isEmpty()) {
                        Text(
                            text = "No bars found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(searchResults) { bar ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onAddBar(bar.id)
                                            showAddBarDialog = false
                                            searchQuery = ""
                                        },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(text = bar.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text(text = bar.address, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddBarDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(if (activeCrawl != null) "Update Bar Crawl" else "Save Bar Crawl") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (activeCrawl != null) "Update the name or stops for this saved crawl:" else "Give your crawl itinerary a name to save it to your profile:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = crawlNameInput,
                        onValueChange = { crawlNameInput = it },
                        label = { Text("Crawl Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val defaultName = activeCrawl?.name ?: "My Bar Crawl"
                        val name = crawlNameInput.trim().ifBlank { defaultName }
                        onSaveCrawl(name, activeCrawl?.id)
                        showSaveDialog = false
                        val actionText = if (activeCrawl != null) "updated!" else "saved to profile!"
                        Toast.makeText(context, "Crawl '$name' $actionText", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(if (activeCrawl != null) "Update" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showInviteFriendsDialog) {
        InviteFriendsToCrawlDialog(
            crawlTitle = activeCrawl?.name ?: crawlNameInput.ifBlank { "Bar Crawl" },
            onDismiss = { showInviteFriendsDialog = false }
        )
    }

    val totalMinutes = itineraryBars.sumOf { stayTimes[it.id] ?: 45 }
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    val durationText = if (hours == 0) "$mins mins" else if (mins == 0) "$hours hrs" else "$hours hrs $mins mins"

    Scaffold(
        topBar = { PlannerHeader(firstBar = itineraryBars.firstOrNull()) },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
        ) {
            // Header Info Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = activeCrawl?.name ?: "Bar Crawl Itinerary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${itineraryBars.size} Stops • Est. Total Duration: $durationText",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Section Label & Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Itinerary Route",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showInviteFriendsDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = "Invite Friends", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Invite Friends", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showAddBarDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Stop", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Bar", fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Stop List with Reordering & Swipe-to-Dismiss or Empty State
            if (itineraryBars.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No bars in your crawl yet. Tap 'Add Bar' to start planning!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = itineraryBars,
                        key = { _, bar -> bar.id },
                    ) { index, bar ->
                        val currentStay = stayTimes[bar.id] ?: 45
                        SwipeableCrawlStopCard(
                            stopNumber = index + 1,
                            bar = bar,
                            stayMinutes = currentStay,
                            canMoveUp = index > 0,
                            canMoveDown = index < itineraryBars.size - 1,
                            onMoveUp = {
                                if (index > 0) {
                                    onMoveStop(index, index - 1)
                                }
                            },
                            onMoveDown = {
                                if (index < itineraryBars.size - 1) {
                                    onMoveStop(index, index + 1)
                                }
                            },
                            onCycleStayTime = {
                                val next = when (currentStay) {
                                    30 -> 45
                                    45 -> 60
                                    60 -> 90
                                    90 -> 120
                                    else -> 30
                                }
                                stayTimes = stayTimes + (bar.id to next)
                            },
                            onRemove = {
                                onRemoveBar(bar.id)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Start the crawl (opens the Map, which checks if you're at the first bar)
            if (itineraryBars.isNotEmpty()) {
                Button(
                    onClick = onStartCrawl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCrawlStarted) "Crawl in progress · Open map" else "Start crawl",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { showSaveDialog = true },
                    enabled = itineraryBars.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(if (activeCrawl != null) "Update Crawl" else "Save Crawl", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onViewSummaryClicked,
                    enabled = itineraryBars.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Summary", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableCrawlStopCard(
    stopNumber: Int,
    bar: Bar,
    stayMinutes: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCycleStayTime: () -> Unit,
    onRemove: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            if (dismissValue == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color = when (dismissState.dismissDirection) {
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error
                else -> Color.Transparent
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Remove",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove",
                        tint = Color.White,
                    )
                }
            }
        },
        content = {
            CrawlStopCard(
                stopNumber = stopNumber,
                bar = bar,
                stayMinutes = stayMinutes,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onCycleStayTime = onCycleStayTime,
            )
        },
    )
}

@Composable
fun CrawlStopCard(
    stopNumber: Int,
    bar: Bar,
    stayMinutes: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCycleStayTime: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$stopNumber",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = bar.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(text = bar.address, style = MaterialTheme.typography.bodySmall, color = Color.Gray)

                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.clickable(onClick = onCycleStayTime),
                ) {
                    Text(
                        text = "⏱ Planned Stay: $stayMinutes mins (Tap to change)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Reorder controls
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Move Up",
                        tint = if (canMoveUp) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.3f),
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Move Down",
                        tint = if (canMoveDown) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.3f),
                    )
                }
            }
        }
    }
}

/**
 * Top of the planner: the first stop's photo with the title over it, so the
 * crawl feels like a plan. Changes when the stops are reordered. With no stops
 * yet it's just the title.
 */
@Composable
private fun PlannerHeader(firstBar: Bar?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (firstBar != null) 180.dp else 72.dp),
    ) {
        if (firstBar != null) {
            BarImagePlaceholder(bar = firstBar, height = 180.dp)
            // Darkens the bottom of the photo so the white title is readable on any picture.
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Crawl Planner",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (firstBar != null) Color.White else MaterialTheme.colorScheme.onSurface,
            )
            if (firstBar != null) {
                Text(
                    text = "Starting at ${firstBar.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InviteFriendsToCrawlDialog(
    crawlTitle: String,
    onDismiss: () -> Unit,
    friendsViewModel: FriendsViewModel = viewModel(),
    notificationViewModel: NotificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val friends by friendsViewModel.friends.collectAsState()
    var selectedFriendIds by remember { mutableStateOf(emptySet<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invite Friends to Crawl", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select friends to invite to '$crawlTitle':",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (friends.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("No friends added yet. Add friends from the Home Feed!", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(friends) { friend ->
                            val isSelected = friend.id in selectedFriendIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedFriendIds = if (isSelected) selectedFriendIds - friend.id else selectedFriendIds + friend.id
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = {
                                        selectedFriendIds = if (isSelected) selectedFriendIds - friend.id else selectedFriendIds + friend.id
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(friend.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(friend.username, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedFriendIds.forEach { friendId ->
                        notificationViewModel.sendCrawlInvitation(friendId, crawlTitle)
                    }
                    if (selectedFriendIds.isNotEmpty()) {
                        Toast.makeText(context, "Invitations sent to ${selectedFriendIds.size} friends!", Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                },
                enabled = selectedFriendIds.isNotEmpty()
            ) {
                Text("Send Invites (${selectedFriendIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
