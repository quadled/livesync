package de.quadled.nowbar.livesync.ui

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.AppPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppListScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager

    val apps = remember {
        pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 || it.enabled }
            .map { AppItem(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    var filter by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(AppPreferences.allowedPackages) }

    val filtered = remember(filter, apps) {
        if (filter.isBlank()) apps
        else apps.filter { it.label.contains(filter, ignoreCase = true) }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.apps_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
            }
        )
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                label = { Text(stringResource(R.string.apps_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(filtered, key = { it.pkg }) { item ->
                    val checked = item.pkg in selected
                    ListItem(
                        headlineContent = { Text(item.label) },
                        supportingContent = { Text(item.pkg, style = MaterialTheme.typography.labelSmall) },
                        trailingContent = {
                            Switch(checked = checked, onCheckedChange = { on ->
                                AppPreferences.toggleApp(item.pkg, on)
                                selected = AppPreferences.allowedPackages
                            })
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

private data class AppItem(val pkg: String, val label: String)
