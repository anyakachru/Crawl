package com.crawl.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import com.crawl.app.data.Review
import com.crawl.app.ui.state.AuthViewModel
import com.crawl.app.ui.theme.LocalIsDarkTheme
import com.crawl.app.ui.theme.cardBorder

private val AccentGold = Color(0xFFFFC107)

@Composable
fun HomeScreen(
    onBarClick: (barId: String) -> Unit,
    onCrawlClick: (crawlId: String) -> Unit,
    onStartCrawlClick: () -> Unit,
    onBuildCrawlClick: () -> Unit = {},
    onOpenCamera: () -> Unit = {},
    modifier: Modifier = Modifier,
    trendingCrawls: List<Crawl> = MockData.trendingCrawls(),
    authViewModel: AuthViewModel = viewModel(),
) {
    val context = LocalContext.current
    val sharedPrefs = remember {
        context.getSharedPreferences("crawl_prefs", Context.MODE_PRIVATE)
    }
    var isDismissed by rememberSaveable {
        mutableStateOf(sharedPrefs.getBoolean("hero_dismissed", false))
    }

    val currentUser by authViewModel.currentUser.collectAsState()
    val activeDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: MockData.currentUser.displayName
    val firstName = activeDisplayName.substringBefore(" ")

    var showAddFriendsDialog by rememberSaveable { mutableStateOf(false) }
    var showCreatePostDialog by rememberSaveable { mutableStateOf(false) }
    var feedReviews by rememberSaveable { mutableStateOf(MockData.reviews) }

    if (showAddFriendsDialog) {
        AddFriendsDialog(onDismiss = { showAddFriendsDialog = false })
    }

    if (showCreatePostDialog) {
        CreatePostDialog(
            onDismiss = { showCreatePostDialog = false },
            onOpenCamera = {
                showCreatePostDialog = false
                onOpenCamera()
            },
            onPostCreated = { text, photoUrl ->
                val newReview = Review(
                    id = "r_${System.currentTimeMillis()}",
                    barId = "kk",
                    userId = MockData.currentUser.id,
                    rating = 5,
                    text = text,
                    postedAgo = "Just now",
                    photoUrl = photoUrl,
                )
                feedReviews = listOf(newReview) + feedReviews
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (!isDismissed) {
            item {
                HeroBanner(
                    userName = firstName,
                    onStartCrawlClick = onStartCrawlClick,
                    onBuildCrawlClick = onBuildCrawlClick,
                    onDismiss = {
                        isDismissed = true
                        sharedPrefs.edit().putBoolean("hero_dismissed", true).apply()
                    },
                )
            }
        }

        // Section 1: Trending Crawls
        item {
            SectionHeader(
                title = "Trending Crawls",
                actionLabel = "Plan your own crawl →",
                onAction = onStartCrawlClick,
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(trendingCrawls, key = { it.id }) { crawl ->
                    TrendingCrawlCardHorizontal(crawl = crawl, onClick = { onCrawlClick(crawl.id) })
                }
            }
        }

        // Section 2: Your Feed with Add Friends & Make a Post buttons
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Your Feed",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showAddFriendsDialog = true }) {
                        Text("+ Add Friends", color = MaterialTheme.colorScheme.secondary)
                    }
                    Button(
                        onClick = { showCreatePostDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("Post", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        items(feedReviews, key = { it.id }) { review ->
            FeedCard(
                review = review,
                onBarClick = onBarClick,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun AddFriendsDialog(onDismiss: () -> Unit) {
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val allPeople = remember {
        listOf(
            Pair("Jamie Lee", "@jamielee"),
            Pair("Sam Ortiz", "@samo"),
            Pair("Alex Miller", "@alexm"),
            Pair("Taylor Swift", "@taylors"),
            Pair("Jordan Smith", "@jordans"),
            Pair("Morgan Davis", "@morgand"),
        )
    }

    val filteredPeople = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allPeople else allPeople.filter {
            it.first.lowercase().contains(q) || it.second.lowercase().contains(q)
        }
    }

    var addedUserIds by rememberSaveable { mutableStateOf(emptySet<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Friends", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by name or username…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredPeople) { person ->
                        val isAdded = person.second in addedUserIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(person.first, fontWeight = FontWeight.SemiBold)
                                Text(person.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = {
                                    addedUserIds = if (isAdded) addedUserIds - person.second else addedUserIds + person.second
                                },
                                colors = if (isAdded) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                                         else ButtonDefaults.buttonColors(),
                            ) {
                                Text(if (isAdded) "Added" else "Add")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun CreatePostDialog(
    onDismiss: () -> Unit,
    onOpenCamera: () -> Unit,
    onPostCreated: (String, String?) -> Unit,
) {
    var postText by rememberSaveable { mutableStateOf("") }
    var selectedBarName by rememberSaveable { mutableStateOf("Kollege Klub") }
    var attachedPhotoUrl by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share an Update", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = selectedBarName,
                    onValueChange = { selectedBarName = it },
                    label = { Text("Bar / Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )

                OutlinedTextField(
                    value = postText,
                    onValueChange = { postText = it },
                    placeholder = { Text("How's the line? What are you drinking?...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    shape = RoundedCornerShape(12.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onOpenCamera,
                        shape = RoundedCornerShape(50),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Open Camera")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (postText.isNotBlank()) {
                        onPostCreated(postText, attachedPhotoUrl)
                        onDismiss()
                    }
                },
                enabled = postText.isNotBlank(),
            ) {
                Text("Post", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

/**
 * The top-of-Home banner. Swipe right for page 2, "Let Crawl build your crawl",
 * which opens the Build Crawl screen. The X hides the whole banner.
 */
@Composable
private fun HeroBanner(
    userName: String,
    onStartCrawlClick: () -> Unit,
    onBuildCrawlClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(state = pagerState, verticalAlignment = Alignment.Top) { page ->
            when (page) {
                0 -> PlanCrawlCard(userName, onStartCrawlClick, onDismiss)
                else -> BuildCrawlCard(onBuildCrawlClick, onDismiss)
            }
        }
        // Page dots, so people know they can swipe.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(pagerState.pageCount) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    Modifier
                        .size(if (selected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(alpha = if (selected) 0.8f else 0.3f)
                        )
                )
            }
        }
    }
}

/** Page 2 of the banner: opens "Build my crawl". Same layout as page 1 so the pages are the same height. */
@Composable
private fun BuildCrawlCard(onBuildCrawlClick: () -> Unit, onDismiss: () -> Unit) {
    val gradient = Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(gradient)
            .padding(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.2f)) {
                    Text(
                        text = "🪄 New",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Dismiss", tint = Color.White)
                }
            }
            Text(
                text = "Let Crawl build your crawl",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Text(
                text = "Pick how many bars, the vibe, and where you're starting. We'll plan the route.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onBuildCrawlClick,
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            ) {
                Text("🪄 Build my crawl", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

/** Page 1 of the banner: the original "Plan a Crawl" card. */
@Composable
private fun PlanCrawlCard(
    userName: String,
    onStartCrawlClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val gradient = Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(gradient)
            .padding(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = "👋 Hey $userName",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = Color.White,
                    )
                }
            }
            Text(
                text = "Where's the night taking you?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Text(
                text = "Live crowd levels, tonight's specials, and crawl plans for Madison.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStartCrawlClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentGold,
                    contentColor = Color.Black,
                ),
                shape = RoundedCornerShape(50),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            ) {
                Text("✨ Plan a Crawl", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TrendingCrawlCardHorizontal(crawl: Crawl, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val stops = MockData.barsInCrawl(crawl)
    val hours = crawl.totalMinutes / 60
    val mins = crawl.totalMinutes % 60
    val duration = if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
    val isDark = LocalIsDarkTheme.current
    val containerColor = if (isDark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface

    Card(
        modifier = modifier
            .width(260.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = crawl.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stops.joinToString(" → ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${stops.size} stops · $duration",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun FeedCard(review: Review, onBarClick: (String) -> Unit, modifier: Modifier = Modifier) {
    val user = MockData.getUser(review.userId)
    val bar = MockData.getBar(review.barId)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { if (bar != null) onBarClick(bar.id) },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user?.displayName ?: "User",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = review.postedAgo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (bar != null) {
                Text(
                    text = "at ${bar.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                text = review.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (review.photoUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    AsyncImage(
                        model = review.photoUrl,
                        contentDescription = "Post photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    MaterialTheme {
        HomeScreen(onBarClick = {}, onCrawlClick = {}, onStartCrawlClick = {})
    }
}
