package de.quadled.nowbar.livesync.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
private data class AppItem(val pkg: String, val label: String, val isSystem: Boolean)

private val iconCache = LruCache<String, ImageBitmap>(200)

/** Laeuft im Hintergrund, weil das Laden aller App-Namen dauern kann. */
private suspend fun loadApps(ctx: Context): List<AppItem> = withContext(Dispatchers.IO) {
    val pm = ctx.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val launchable = pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
        .mapTo(HashSet()) { it.activityInfo.packageName }
    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        .filter { it.enabled && it.packageName != ctx.packageName }
        .map {
            AppItem(
                pkg = it.packageName,
                label = pm.getApplicationLabel(it).toString(),
                isSystem = it.flags and ApplicationInfo.FLAG_SYSTEM != 0 && it.packageName !in launchable
            )
        }
        .sortedBy { it.label.lowercase() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppListScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val apps by produceState<List<AppItem>?>(null) { value = loadApps(ctx.applicationContext) }

    var query by rememberSaveable { mutableStateOf("") }
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(AppPreferences.allowedPackages.toSet()) }

    fun save(new: Set<String>) {
        selected = new
        AppPreferences.allowedPackages = new
    }

    val visible = remember(query, showSystem, apps) {
        val q = query.trim()
        apps.orEmpty().filter { app ->
            (showSystem || !app.isSystem) &&
                (q.isEmpty() || app.label.contains(q, true) || app.pkg.contains(q, true))
        }
    }
    val allSelected = visible.isNotEmpty() && visible.all { it.pkg in selected }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text(stringResource(R.string.apps_title))
                    Text(
                        stringResource(R.string.apps_count, selected.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
            }
        )
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.apps_search)) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, stringResource(R.string.apps_clear))
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showSystem,
                    onClick = { showSystem = !showSystem },
                    label = { Text(stringResource(R.string.apps_system)) }
                )
                // Wirkt auf das, was gerade in der Liste steht
                TextButton(
                    enabled = visible.isNotEmpty(),
                    onClick = {
                        val pkgs = visible.mapTo(HashSet()) { it.pkg }
                        save(if (allSelected) selected - pkgs else selected + pkgs)
                    }
                ) {
                    Text(stringResource(if (allSelected) R.string.apps_none else R.string.apps_all))
                }
            }
            when {
                apps == null -> Centered { CircularProgressIndicator() }
                visible.isEmpty() -> Centered { Text(stringResource(R.string.apps_empty)) }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(visible, key = { it.pkg }, contentType = { "app" }) { item ->
                        AppRow(item, item.pkg in selected) { on ->
                            save(if (on) selected + item.pkg else selected - item.pkg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }

@Composable
private fun AppRow(item: AppItem, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(item.pkg)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.pkg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Icon wird erst geladen, wenn die Zeile sichtbar ist. */
@Composable
private fun AppIcon(pkg: String) {
    val pm = LocalContext.current.packageManager
    val icon by produceState(iconCache.get(pkg), pkg) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching { pm.getApplicationIcon(pkg).toBitmap(120, 120).asImageBitmap() }
                .getOrNull()?.also { iconCache.put(pkg, it) }
        }
    }
    val current = icon
    if (current != null) {
        Image(current, null, Modifier.size(40.dp))
    } else {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
}
