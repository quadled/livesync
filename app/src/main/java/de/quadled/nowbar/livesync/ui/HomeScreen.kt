package de.quadled.nowbar.livesync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.AppPreferences
import de.quadled.nowbar.livesync.update.Updater

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenApps: () -> Unit,
    onOpenCapsules: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    isListenerEnabled: () -> Boolean
) {
    var master by remember { mutableStateOf(AppPreferences.masterEnabled) }
    var listener by remember { mutableStateOf(isListenerEnabled()) }

    // Auch beim Zurueckkommen aus den Einstellungen neu pruefen
    LifecycleResumeEffect(Unit) {
        listener = isListenerEnabled()
        master = AppPreferences.masterEnabled
        Updater.check(manual = false)
        onPauseOrDispose { }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.app_name)) })
    }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!listener) {
                PermissionCard(onFix = onOpenListenerSettings)
            }

            Card {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.home_master_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                stringResource(R.string.home_master_desc),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(checked = master, onCheckedChange = {
                            master = it
                            AppPreferences.masterEnabled = it
                        })
                    }
                }
            }

            SectionTile(
                icon = Icons.Default.Apps,
                title = stringResource(R.string.home_apps_title),
                subtitle = stringResource(R.string.home_apps_desc),
                onClick = onOpenApps
            )

            SectionTile(
                icon = Icons.Default.FlashOn,
                title = stringResource(R.string.home_capsules_title),
                subtitle = stringResource(R.string.home_capsules_desc),
                onClick = onOpenCapsules
            )

            HideOriginalCard()

            NowBarCard()

            UpdateCard()

            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.home_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionCard(onFix: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.perm_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.perm_desc))
            Spacer(Modifier.height(12.dp))
            Button(onClick = onFix) { Text(stringResource(R.string.perm_button)) }
        }
    }
}

@Composable
private fun SectionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(onClick = onClick) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun stringResource(id: Int): String =
    androidx.compose.ui.res.stringResource(id = id)
