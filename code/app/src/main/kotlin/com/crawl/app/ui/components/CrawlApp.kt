package com.crawl.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.crawl.app.ui.navigation.CrawlBottomBar
import com.crawl.app.ui.navigation.CrawlNavHost

@Composable
fun CrawlApp() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = { CrawlBottomBar(navController) },
    ) { innerPadding ->
        CrawlNavHost(navController, Modifier.padding(innerPadding))
    }
}