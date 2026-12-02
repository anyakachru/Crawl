package com.crawl.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crawl.app.data.Bar
import com.crawl.app.ui.components.AuthDialog
import com.crawl.app.ui.components.CrawlPhotoCard
import com.crawl.app.ui.state.AuthViewModel
import com.crawl.app.ui.state.CompletedCrawl
import com.crawl.app.ui.state.ProfileViewModel
import com.crawl.app.ui.theme.cardBorder

@Composable
fun ProfileScreen(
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
    profileViewModel: ProfileViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
) {
    val uiState by profileViewModel.uiState.collectAsState()

    if (uiState.showAuthDialog) {
        AuthDialog(
            authViewModel = authViewModel,
            onDismiss = { profileViewModel.hideAuthDialog() },
        )
    }

    if (uiState.showAccountSheet) {
        AccountSheet(
            displayName = uiState.displayName,
            username = uiState.username,
            email = uiState.email,
            avatarUri = uiState.avatarUri,
            onSave = { newName, newUsername, newEmail, newAvatarUri ->
                profileViewModel.updateProfile(newName, newUsername, newEmail, newAvatarUri)
            },
            onLogOut = {
                profileViewModel.signOut()
            },
            onDismiss = { profileViewModel.hideAccountSheet() },
        )
    }

    if (uiState.showAboutSheet) {
        AboutCrawlSheet(onDismiss = { profileViewModel.hideAboutSheet() })
    }

    if (uiState.showAccessibilitySheet) {
        AccessibilitySheet(onDismiss = { profileViewModel.hideAccessibilitySheet() })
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
                displayName = uiState.displayName,
                username = uiState.username,
                avatarUri = uiState.avatarUri
            )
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
                    if (uiState.isLoggedIn && !uiState.isAnonymous) {
                        SettingsRow("Account", onClick = { profileViewModel.showAccountSheet() })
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

                    SettingsRow("Accessibility", onClick = { profileViewModel.showAccessibilitySheet() })
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                    SettingsRow("About Crawl", onClick = { profileViewModel.showAboutSheet() })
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
