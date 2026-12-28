package de.quadled.nowbar.livesync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.AppPreferences
import de.quadled.nowbar.livesync.service.FlashlightService
import de.quadled.nowbar.livesync.service.NetworkSpeedService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapsulesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current

    var flash by remember { mutableStateOf(AppPreferences.flashlightEnabled) }
    var netspeed by remember { mutableStateOf(AppPreferences.networkSpeedEnabled) }
    var otp by remember { mutableStateOf(AppPreferences.otpCopyEnabled) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.capsules_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
            }
        )
    }) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ToggleCard(
                title = stringResource(R.string.cap_flashlight_title),
                desc = stringResource(R.string.cap_flashlight_desc),
                checked = flash,
                onChange = {
                    flash = it
                    AppPreferences.flashlightEnabled = it
                    if (it) FlashlightService.start(ctx, turnOn = true) else FlashlightService.stop(ctx)
                }
            )
            ToggleCard(
                title = stringResource(R.string.cap_netspeed_title),
                desc = stringResource(R.string.cap_netspeed_desc),
                checked = netspeed,
                onChange = {
                    netspeed = it
                    AppPreferences.networkSpeedEnabled = it
                    if (it) NetworkSpeedService.start(ctx) else NetworkSpeedService.stop(ctx)
                }
            )
            ToggleCard(
                title = stringResource(R.string.cap_otp_title),
                desc = stringResource(R.string.cap_otp_desc),
                checked = otp,
                onChange = {
                    otp = it
                    AppPreferences.otpCopyEnabled = it
                }
            )
        }
    }
}

@Composable
private fun ToggleCard(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Card {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(desc, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
