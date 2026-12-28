package de.quadled.nowbar.livesync.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.LiveUpdateManager
import de.quadled.nowbar.livesync.core.OneUi
import de.quadled.nowbar.livesync.core.SamsungNowBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Zeigt, ob Live-Updates erlaubt sind, und schickt eine Test-Capsule. */
@Composable
fun NowBarCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val nm = remember { ctx.getSystemService(NotificationManager::class.java) }
    var allowed by remember { mutableStateOf(nm.canPostPromotedNotifications()) }
    var result by remember { mutableStateOf<Int?>(null) }

    LifecycleResumeEffect(Unit) {
        allowed = nm.canPostPromotedNotifications()
        onPauseOrDispose { }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.nowbar_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            OneUi.label?.let {
                Text(stringResource(R.string.nowbar_version, it), style = MaterialTheme.typography.bodySmall)
            }
            if (OneUi.needsDeveloperOption) {
                Text(stringResource(R.string.nowbar_devoption), style = MaterialTheme.typography.bodySmall)
            }
            // One UI vor 8.5 meldet hier immer "aus", auch wenn es funktioniert
            if (!allowed && !OneUi.needsDeveloperOption && !SamsungNowBar.enabled) {
                Text(stringResource(R.string.nowbar_denied), style = MaterialTheme.typography.bodySmall)
                Button(onClick = { openPromotionSettings(ctx) }) {
                    Text(stringResource(R.string.nowbar_allow))
                }
            }
            result?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(onClick = {
                scope.launch {
                    result = null
                    LiveUpdateManager.postTest(ctx)
                    delay(1200)
                    val promoted = LiveUpdateManager.isTestPromoted(ctx)
                    result = when {
                        promoted == null -> R.string.nowbar_blocked
                        SamsungNowBar.enabled -> R.string.nowbar_sent_samsung
                        promoted -> R.string.nowbar_ok
                        OneUi.needsDeveloperOption -> R.string.nowbar_sent
                        else -> R.string.nowbar_not_promoted
                    }
                }
            }) { Text(stringResource(R.string.nowbar_test)) }
        }
    }
}

private fun openPromotionSettings(ctx: Context) {
    val app = Uri.fromParts("package", ctx.packageName, null)
    val intents = listOf(
        Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).setData(app),
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
    )
    intents.firstOrNull { runCatching { ctx.startActivity(it) }.isSuccess }
}
