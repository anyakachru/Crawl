package com.crawl.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector

data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val bottomTabs = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Filled.Home),
    BottomTab(Routes.BROWSE, "Browse", Icons.Filled.Search),
    BottomTab(Routes.MAP, "Map", Icons.Filled.Place),
    BottomTab(Routes.CRAWL_PLANNER, "Crawl", Icons.AutoMirrored.Filled.List),
    BottomTab(Routes.PROFILE, "Profile", Icons.Filled.Person),
)