package com.crawl.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Accessibility" page that pops up from Profile > Settings > Accessibility (AC-18).
 * Explains how Crawl works with the phone's accessibility features and has
 * buttons that open the matching Android settings screens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessibilitySheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 32.dp),
        ) {
            Text(
                text = "Accessibility",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Crawl works with your phone's accessibility settings, so you can use it the way that works best for you.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                lineHeight = 22.sp,
            )

            Spacer(Modifier.height(24.dp))

            SheetSection(title = "How Crawl Helps") {
                InfoRow(
                    Icons.Default.RecordVoiceOver,
                    "Screen readers",
                    "Buttons and icons have labels, so TalkBack reads what they do, like \"Add to favorites\".",
                )
                InfoRow(
                    Icons.Default.Palette,
                    "More than color",
                    "Crowd levels are written out (\"Low\", \"Medium\", \"High\") next to the colored dot, so you don't need to tell colors apart.",
                )
                InfoRow(
                    Icons.Default.FormatSize,
                    "Your text size",
                    "Text in Crawl follows your phone's font size, so it gets bigger when you make it bigger.",
                )
                InfoRow(
                    Icons.Default.DarkMode,
                    "Dark and light mode",
                    "Switch between them in Profile > Dark Mode. Dark mode is easier on the eyes at night.",
                )
                InfoRow(
                    Icons.Default.TouchApp,
                    "Easy to tap",
                    "Main buttons are big enough to tap easily, and the tabs at the bottom are always in reach.",
                )
            }

            SheetSection(title = "Phone Settings") {
                Text(
                    text = "These open your phone's own settings. Changes there apply to Crawl too.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(12.dp))
                SettingsButton(
                    icon = Icons.Default.Accessibility,
                    label = "Open Accessibility settings",
                    detail = "TalkBack, color correction, and more",
                    onClick = { openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                )
                Spacer(Modifier.height(10.dp))
                SettingsButton(
                    icon = Icons.Default.FormatSize,
                    label = "Open Display settings",
                    detail = "Font size and display size",
                    onClick = { openSettings(context, Settings.ACTION_DISPLAY_SETTINGS) },
                )
            }
        }
    }
}

/** Opens an Android settings screen, or the main Settings app if this phone doesn't have that screen. */
private fun openSettings(context: Context, action: String) {
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    try {
        context.startActivity(Intent(action).addFlags(flags))
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(flags))
        } catch (_: ActivityNotFoundException) {
            // No Settings app at all (very unlikely). Nothing else we can do.
        }
    }
}

@Composable
private fun SheetSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 22.dp)
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }, // TalkBack announces it as a heading
        )
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // the title next to it says the same thing
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

/** A full-width button at least 48 dp tall that opens a phone settings screen. */
@Composable
private fun SettingsButton(
    icon: ImageVector,
    label: String,
    detail: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
