package com.crawl.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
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
import com.crawl.app.data.Bar
import com.crawl.app.data.MockData
import androidx.compose.foundation.background
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.ui.components.AuthDialog
import com.crawl.app.ui.state.AuthViewModel

@Composable
fun ProfileScreen(
    onSavedCrawlClick: (crawlId: String) -> Unit = {},
    onFavoriteBarClick: (barId: String) -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onCameraClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    favoriteBars: List<Bar> = MockData.favoriteBars(),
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
                SectionTitle("Saved Crawls")

                Spacer(modifier = Modifier.height(12.dp))

                SavedCrawlCard(
                    title = "Friday Night",
                    details = "3 bars  •  Oct 9",
                    onClick = { onSavedCrawlClick("friday-night") }
                )

                Spacer(modifier = Modifier.height(10.dp))

                SavedCrawlCard(
                    title = "Saturday Crawl",
                    details = "4 bars  •  Sept 27",
                    onClick = { onSavedCrawlClick("saturday-crawl") }
                )
            }
        }

        item {
            Column {
                SectionTitle("Favorite Bars")

                Spacer(modifier = Modifier.height(12.dp))

                if (favoriteBars.isEmpty()) {
                    Text(
                        text = "Tap the heart on a bar to save it here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }

                // Two favorites per row (AC-09: updates when the heart is tapped)
                favoriteBars.chunked(2).forEach { rowBars ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowBars.forEach { bar ->
                            FavoriteBarCard(
                                name = bar.name,
                                modifier = Modifier.weight(1f),
                                onClick = { onFavoriteBarClick(bar.id) }
                            )
                        }

                        // Keep a lone last card at half width
                        if (rowBars.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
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
                    )
                ) {
                    if (currentUser != null) {
                        SettingsRow("Account", onClick = { showAccount = true })
                    } else {
                        SettingsRow("Sign In / Register", onClick = { showAuthDialog = true })
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("Notifications", onClick = onNotificationsClick)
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
private fun SavedCrawlCard(
    title: String,
    details: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp)
                ) {}

                Text(
                    text = "C",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = details,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open crawl",
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun FavoriteBarCard(
    name: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(125.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = "Favorite",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )

            Text(
                text = name,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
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