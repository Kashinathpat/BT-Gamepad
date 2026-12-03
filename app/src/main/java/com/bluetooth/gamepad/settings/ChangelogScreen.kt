package com.bluetooth.gamepad.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ChangelogScreen(appVersion: String, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val releases = remember { readChangelog(context) }

    Scaffold(containerColor = cs.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = cs.onSurface)
                }
                Text("What's new", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
            }

            if (releases.isEmpty()) {
                Text(
                    "Release notes are not available.",
                    fontSize = 14.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
            releases.forEach { release ->
                SettingsSection(releaseTitle(release, appVersion), innerPadding = 6.dp) {
                    ReleaseItems(release)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun WhatsNewDialog(release: ReleaseNotes, onDismiss: () -> Unit, onSeeAll: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What's new in ${release.version}") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                ReleaseItems(release)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        dismissButton = { TextButton(onClick = onSeeAll) { Text("See all") } }
    )
}

@Composable
private fun ReleaseItems(release: ReleaseNotes) {
    val cs = MaterialTheme.colorScheme
    release.items.forEach { item ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("•", fontSize = 14.sp, color = cs.onSurfaceVariant)
            Text(item, fontSize = 14.sp, color = cs.onSurface, modifier = Modifier.weight(1f))
        }
    }
}

private fun releaseTitle(release: ReleaseNotes, appVersion: String): String {
    val date = release.date?.let { "  ·  ${it.uppercase()}" } ?: ""
    val installed = if (release.version == appVersion) "  ·  INSTALLED" else ""
    return release.version + date + installed
}
