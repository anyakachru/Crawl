package com.crawl.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import com.crawl.app.ui.components.BarThumbnail
import com.crawl.app.ui.components.CrawlPhotoCard
import com.crawl.app.ui.state.CompletedCrawl
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crawl.app.data.Crawl
import com.crawl.app.data.MockData
import androidx.compose.foundation.background
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.data.Bar
import com.crawl.app.ui.components.AuthDialog
import com.crawl.app.ui.state.AuthViewModel
import com.crawl.app.ui.theme.cardBorder

@Composable
fun ProfileScreen(
    savedCrawls: List<Crawl> = emptyList(),
    onSavedCrawlClick: (crawlId: String) -> Unit = {},
    onSeeAllSavedCrawlsClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onFriendsClick: () -> Unit = {},
    onCameraClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    favoriteBars: List<Bar> = emptyList(),
    crawlHistory: List<CompletedCrawl> = emptyList(),
    onCrawlHistoryClick: (crawlId: String) -> Unit = {},
    loadPhotoUrl: suspend (barId: String) -> String? = { null },
    isDarkTheme: Boolean = true,
    onDarkThemeChange: (Boolean) -> Unit = {},
    shareCheckIns: Boolean = false,
    onShareCheckInsChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
) {
    val user = MockData.currentUser
    val currentUser by authViewModel.currentUser.collectAsState()

    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showAuthDialog by rememberSaveable { mutableStateOf(false) }

    val activeDisplayName = currentUser?.displayName?.ifBlank { null } ?: user.displayName
    val activeEmail = currentUser?.email ?: if (currentUser?.isAnonymous == true) "Guest User" else "${user.username.removePrefix("@")}@wisc.edu"
    val activeUsername = if (currentUser != null && !currentUser!!.isAnonymous && currentUser?.email != null) {
        "@" + currentUser?.email?.substringBefore("@").orEmpty()
    } else {
        user.username
    }

    var displayName by rememberSaveable(activeDisplayName) { mutableStateOf(activeDisplayName) }
    var username by rememberSaveable(activeUsername) { mutableStateOf(activeUsername) }
    var email by rememberSaveable(activeEmail) { mutableStateOf(activeEmail) }
    var avatarUri by rememberSaveable { mutableStateOf<String?>(null) }

    if (showAuthDialog) {
        AuthDialog(
            authViewModel = authViewModel,
            onDismiss = { showAuthDialog = false },
        )
    }

    if (showAccount) {
        AccountSheet(
            displayName = displayName,
            username = username,
            email = email,
            avatarUri = avatarUri,
            onSave = { newName, newUsername, newEmail, newAvatarUri ->
                displayName = newName
                username = newUsername
                email = newEmail
                avatarUri = newAvatarUri
                showAccount = false
            },
            onLogOut = {
                authViewModel.signOut()
                showAccount = false
            },
            onDismiss = { showAccount = false },
        )
    }

    if (showAbout) {
        AboutCrawlSheet(onDismiss = { showAbout = false })
    }



    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 24.dp,
            bottom = 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            ProfileHeader(
                displayName = displayName,
                username = username,
                avatarUri = avatarUri
            )
        }

        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle("Saved Crawls")
                    TextButton(onClick = onSeeAllSavedCrawlsClick) {
                        Text(
                            text = "See all",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (savedCrawls.isEmpty()) {
                    Text(
                        text = "No saved crawls yet. Start planning one!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(savedCrawls) { crawl ->
                            HorizontalSavedCrawlCard(
                                crawl = crawl,
                                loadPhotoUrl = loadPhotoUrl,
                                onClick = { onSavedCrawlClick(crawl.id) }
                            )
                        }
                    }
                }
            }
        }

        // Crawls the user finished on the Map, newest first
        item {
            Column {
                SectionTitle("Crawl History")

                Spacer(modifier = Modifier.height(12.dp))

                if (crawlHistory.isEmpty()) {
                    Text(
                        text = "No finished crawls yet. Start one from the Map or Crawl tab.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Tap a finished crawl to see its bars (with photos)
        items(crawlHistory, key = { it.id }) { crawl ->
            CrawlPhotoCard(
                title = crawl.barNames.joinToString(" → "),
                details = crawlDetails(crawl),
                firstBarId = crawl.barIds.firstOrNull(),
                firstBarName = crawl.barNames.firstOrNull().orEmpty(),
                loadPhotoUrl = loadPhotoUrl,
                onClick = { onCrawlHistoryClick(crawl.id) }
            )
        }



        item {
            Column {
                SectionTitle("Settings")

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = cardBorder(),
                ) {
                    if (currentUser != null && !currentUser!!.isAnonymous) {
                        SettingsRow("Account", onClick = { showAccount = true })
                    } else {
                        SettingsRow("Sign In / Register", onClick = onLoginClick)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsSwitchRow(
                        title = "Dark Mode",
                        checked = isDarkTheme,
                        onCheckedChange = onDarkThemeChange
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    // Anonymous "I'm at this bar" crowd counts (see BarPresence.kt)
                    SettingsSwitchRow(
                        title = "Share Bar Check-ins",
                        checked = shareCheckIns,
                        onCheckedChange = onShareCheckInsChange
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("Notifications", onClick = onNotificationsClick)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("Find & Add Friends", onClick = onFriendsClick)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("Camera", onClick = onCameraClick)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("Accessibility")
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("About Crawl", onClick = { showAbout = true })
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    displayName: String,
    username: String,
    avatarUri: String?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "My Profile",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(22.dp))

        ProfileAvatar(imageUri = avatarUri, size = 92.dp)

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = displayName,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = "@${username.removePrefix("@")}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun HorizontalSavedCrawlCard(
    crawl: Crawl,
    loadPhotoUrl: suspend (barId: String) -> String?,
    onClick: () -> Unit
) {
    val totalMinutes = crawl.totalMinutes
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    val durationText = if (hours == 0) "$mins mins" else if (mins == 0) "$hours hrs" else "$hours hrs $mins mins"

    Card(
        modifier = Modifier
            .width(200.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Photo of the crawl's first bar
                val firstStop = crawl.stops.minByOrNull { it.order }
                BarThumbnail(
                    barId = firstStop?.barId.orEmpty(),
                    barName = crawl.name,
                    loadPhotoUrl = { id -> if (id.isEmpty()) null else loadPhotoUrl(id) },
                    size = 36.dp,
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = crawl.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "${crawl.stops.size} bars  •  Est. $durationText",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = crawl.date,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}



@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFF161413
)
@Composable
fun ProfileScreenPreview() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        ProfileScreen()
    }
}

/** "3 bars  •  Finished Mon, Nov 16" */
private fun crawlDetails(crawl: CompletedCrawl): String {
    val count = crawl.barNames.size
    return "$count ${if (count == 1) "bar" else "bars"}  •  Finished ${crawl.finishedOn}"
}
