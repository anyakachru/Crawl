package com.crawl.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.crawl.app.ui.navigation.CrawlBottomBar
import com.crawl.app.ui.navigation.CrawlNavHost
import com.crawl.app.ui.state.BarsViewModel

@Composable
fun CrawlApp(
    isDarkTheme: Boolean = true,
    onDarkThemeChange: (Boolean) -> Unit = {}
) {
    val navController = rememberNavController()

    // One shared BarsViewModel for every screen, so favorites and crowd
    // reports stay in sync across Home, Map, Bar Details, and Profile.
    val barsViewModel: BarsViewModel = viewModel()

    Scaffold(
        bottomBar = { CrawlBottomBar(navController) },
    ) { innerPadding ->
        CrawlNavHost(
            navController = navController,
            barsViewModel = barsViewModel,
            isDarkTheme = isDarkTheme,
            onDarkThemeChange = onDarkThemeChange,
            modifier = Modifier.padding(innerPadding)
        )
    }
}
