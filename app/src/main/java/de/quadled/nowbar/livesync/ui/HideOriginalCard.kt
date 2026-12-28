package de.quadled.nowbar.livesync.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.AppPreferences
import de.quadled.nowbar.livesync.core.AppUsage

@Composable
fun HideOriginalCard() {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(AppPreferences.hideOriginal) }
    var usageAllowed by remember { mutableStateOf(AppUsage.isAllowed(ctx)) }

    LifecycleResumeEffect(Unit) {
        usageAllowed = AppUsage.isAllowed(ctx)
        onPauseOrDispose { }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.hide_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(stringResource(R.string.hide_desc), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    AppPreferences.hideOriginal = it
                })
            }
            if (enabled && !usageAllowed) {
                Text(stringResource(R.string.hide_usage), style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                }) { Text(stringResource(R.string.hide_usage_button)) }
            }
        }
    }
}
