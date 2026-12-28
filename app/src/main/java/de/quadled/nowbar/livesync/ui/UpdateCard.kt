package de.quadled.nowbar.livesync.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.quadled.nowbar.livesync.BuildConfig
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.update.UpdateState
import de.quadled.nowbar.livesync.update.Updater

@Composable
fun UpdateCard() {
    val ctx = LocalContext.current
    val state = Updater.state
    val highlight = state is UpdateState.Available || state is UpdateState.Downloading ||
        state is UpdateState.Installing

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (highlight) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state) {
                is UpdateState.Available -> {
                    Title(stringResource(R.string.update_available, state.update.name))
                    if (state.update.notes.isNotEmpty()) {
                        Text(state.update.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { Updater.install(ctx, state.update) }) {
                        Text(stringResource(R.string.update_install))
                    }
                }
                is UpdateState.Downloading -> {
                    Title(stringResource(R.string.update_downloading, (state.progress * 100).toInt()))
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                }
                UpdateState.Installing -> {
                    Title(stringResource(R.string.update_installing))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Title(stringResource(R.string.update_version, BuildConfig.VERSION_NAME))
                        val info = when (state) {
                            UpdateState.UpToDate -> stringResource(R.string.update_current)
                            is UpdateState.Failed -> state.message
                            else -> stringResource(R.string.update_auto)
                        }
                        Text(info, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(
                        onClick = { Updater.check(manual = true) },
                        enabled = state !is UpdateState.Checking
                    ) { Text(stringResource(R.string.update_check)) }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
