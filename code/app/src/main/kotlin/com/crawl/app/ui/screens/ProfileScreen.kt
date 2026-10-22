package com.crawl.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crawl.app.data.MockData
import androidx.compose.foundation.background


// Crawl color palette
private val CrawlBackground = Color(0xFF161413)
private val CrawlCard = Color(0xFF24201E)
private val CrawlPrimary = Color(0xFF8C3A36)
private val CrawlSecondary = Color(0xFFC6A15B)
private val CrawlText = Color(0xFFEAE3D2)
private val CrawlMutedText = Color(0xFFA39B8B)

@Composable
fun ProfileScreen(
    onSavedCrawlClick: (crawlId: String) -> Unit = {},
    onFavoriteBarClick: (barId: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val user = MockData.currentUser

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CrawlBackground),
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
                displayName = user.displayName,
                username = user.username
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FavoriteBarCard(
                        name = "State Street Brats",
                        modifier = Modifier.weight(1f),
                        onClick = { onFavoriteBarClick("state-street-brats") }
                    )

                    FavoriteBarCard(
                        name = "Chasers 2.0",
                        modifier = Modifier.weight(1f),
                        onClick = { onFavoriteBarClick("chasers") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FavoriteBarCard(
                        name = "Kollege Klub",
                        modifier = Modifier.weight(1f),
                        onClick = { onFavoriteBarClick("kollege-klub") }
                    )

                    FavoriteBarCard(
                        name = "City Bar",
                        modifier = Modifier.weight(1f),
                        onClick = { onFavoriteBarClick("city-bar") }
                    )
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
                        containerColor = CrawlCard
                    )
                ) {
                    SettingsRow("Account")
                    HorizontalDivider(color = CrawlMutedText.copy(alpha = 0.15f))

                    SettingsRow("Notifications")
                    HorizontalDivider(color = CrawlMutedText.copy(alpha = 0.15f))

                    SettingsRow("Accessibility")
                    HorizontalDivider(color = CrawlMutedText.copy(alpha = 0.15f))

                    SettingsRow("About Crawl")
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    displayName: String,
    username: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "My Profile",
            color = CrawlText,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(22.dp))

        Surface(
            modifier = Modifier.size(92.dp),
            shape = CircleShape,
            color = CrawlPrimary
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profile picture",
                    tint = CrawlText,
                    modifier = Modifier.size(46.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = displayName,
            color = CrawlText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = "@$username",
            color = CrawlMutedText,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = CrawlText,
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
            containerColor = CrawlCard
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
                    color = CrawlPrimary,
                    shape = RoundedCornerShape(12.dp)
                ) {}

                Text(
                    text = "C",
                    color = CrawlText,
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
                    color = CrawlText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = details,
                    color = CrawlMutedText,
                    fontSize = 13.sp
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open crawl",
                tint = CrawlSecondary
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
            containerColor = CrawlCard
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
                tint = CrawlPrimary,
                modifier = Modifier.size(24.dp)
            )

            Text(
                text = name,
                color = CrawlText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SettingsRow(
    title: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { }
            .padding(horizontal = 18.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = CrawlText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = CrawlMutedText,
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
        color = CrawlBackground
    ) {
        ProfileScreen()
    }
}