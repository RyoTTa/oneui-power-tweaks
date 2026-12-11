package com.galaxy.powermanager.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.galaxy.powermanager.BuildConfig
import com.galaxy.powermanager.R
import com.galaxy.powermanager.data.BackupEntry
import java.text.DateFormat
import java.util.Date

@Composable
fun AdvancedScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    AppScaffold(title = stringResource(R.string.advanced_title), onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = vm::refresh) { Text(stringResource(R.string.refresh_values)) }

            SectionHeader(stringResource(R.string.raw_settings))
            state.snapshots.forEach { snap ->
                SectionCard {
                    Text(settingTitle(snap.setting), style = MaterialTheme.typography.titleMedium)
                    KeyValue(stringResource(R.string.label_key), "global/${snap.setting.key}")
                    KeyValue(stringResource(R.string.label_enabled_value), snap.setting.enabledValue)
                    KeyValue(stringResource(R.string.label_current_value), snap.readError ?: rawValueText(snap.currentValue))
                    KeyValue(stringResource(R.string.label_original_value), backupText(snap.backup))
                    KeyValue(
                        stringResource(R.string.label_state),
                        stringResource(if (snap.isAtOriginal) R.string.state_at_original else R.string.state_modified),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.restoreOne(snap.setting) },
                            enabled = state.hasPermission && snap.backup != null && !snap.isAtOriginal && !state.busy,
                        ) { Text(stringResource(R.string.restore_this)) }
                        TextButton(
                            onClick = { vm.forgetBackup(snap.setting) },
                            // Only allowed when nothing would be lost.
                            enabled = snap.backup != null && snap.isAtOriginal && !state.busy,
                        ) { Text(stringResource(R.string.forget_backup)) }
                    }
                }
            }

            if (state.lastResults.isNotEmpty()) {
                SectionCard {
                    Text(stringResource(R.string.last_result), style = MaterialTheme.typography.titleMedium)
                    ResultList(state.lastResults)
                }
            }

            SectionHeader(stringResource(R.string.device_info))
            SectionCard {
                val d = state.deviceInfo
                KeyValue(stringResource(R.string.label_model), "${d.manufacturer} ${d.model}")
                KeyValue(stringResource(R.string.label_android), "${d.androidVersion} (API ${d.sdkInt})")
                KeyValue(stringResource(R.string.label_oneui), d.oneUiVersion ?: stringResource(R.string.unknown))
                KeyValue(stringResource(R.string.label_build), Build.DISPLAY)
                KeyValue(stringResource(R.string.label_app_version), BuildConfig.VERSION_NAME)
                if (!d.isSamsung) {
                    Text(stringResource(R.string.not_samsung_warning), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionHeader(stringResource(R.string.debug_log))
            SectionCard {
                if (state.log.isEmpty()) {
                    Text(stringResource(R.string.log_empty), style = MaterialTheme.typography.bodySmall)
                } else {
                    CodeBlock(state.log.takeLast(100).reversed().joinToString("\n"))
                }
                TextButton(onClick = vm::clearLog) { Text(stringResource(R.string.clear_log)) }
            }
        }
    }
}

@Composable
private fun KeyValue(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun backupText(b: BackupEntry?): String = when {
    b == null -> stringResource(R.string.backup_none)
    !b.existed -> stringResource(R.string.backup_not_existed, formatTime(b.capturedAtMillis))
    else -> stringResource(R.string.backup_value, b.originalValue ?: "", formatTime(b.capturedAtMillis))
}

private fun formatTime(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))
