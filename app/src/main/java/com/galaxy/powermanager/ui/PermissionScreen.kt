package com.galaxy.powermanager.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.galaxy.powermanager.R
import com.galaxy.powermanager.permission.PermissionManager
import com.galaxy.powermanager.permission.ShizukuManager
import com.galaxy.powermanager.permission.ShizukuState

@Composable
fun PermissionScreen(state: UiState, vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val command = PermissionManager.adbGrantCommand(context)

    AppScaffold(title = stringResource(R.string.permission_title), onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                Text(stringResource(R.string.permission_status), style = MaterialTheme.typography.titleMedium)
                StatusText(
                    ok = state.hasPermission,
                    text = stringResource(if (state.hasPermission) R.string.permission_granted else R.string.permission_missing),
                )
                Text(stringResource(R.string.permission_explain), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = vm::refresh) { Text(stringResource(R.string.recheck_permission)) }
            }

            // Method A
            SectionHeader(stringResource(R.string.method_a_title))
            SectionCard {
                Text(stringResource(R.string.method_a_steps), style = MaterialTheme.typography.bodyMedium)
                CodeBlock(command)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { copy(context, command) }) { Text(stringResource(R.string.copy_command)) }
                    OutlinedButton(onClick = { openDeveloperOptions(context) }) { Text(stringResource(R.string.open_developer_options)) }
                }
                Text(stringResource(R.string.method_a_verify), style = MaterialTheme.typography.bodySmall)
                CodeBlock(PermissionManager.adbVerifyCommands().joinToString("\n"))
            }

            // Method B
            SectionHeader(stringResource(R.string.method_b_title))
            SectionCard {
                Text(stringResource(R.string.method_b_desc), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.shizuku_state, shizukuStateText(state.shizukuState)),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (state.busy) LinearProgressIndicator()
                when (state.shizukuState) {
                    ShizukuState.NOT_INSTALLED -> OutlinedButton(onClick = { openUrl(context, ShizukuManager.SHIZUKU_URL) }) {
                        Text(stringResource(R.string.shizuku_get))
                    }
                    ShizukuState.NOT_RUNNING -> {
                        Text(stringResource(R.string.shizuku_start_hint), style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { openShizuku(context) }) { Text(stringResource(R.string.shizuku_open)) }
                    }
                    ShizukuState.UNSUPPORTED_VERSION -> OutlinedButton(onClick = { openUrl(context, ShizukuManager.SHIZUKU_URL) }) {
                        Text(stringResource(R.string.shizuku_update))
                    }
                    ShizukuState.PERMISSION_REQUIRED -> Button(onClick = vm::requestShizukuPermission) {
                        Text(stringResource(R.string.shizuku_request))
                    }
                    ShizukuState.PERMISSION_DENIED -> {
                        Text(stringResource(R.string.shizuku_denied_hint), style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { openShizuku(context) }) { Text(stringResource(R.string.shizuku_open)) }
                    }
                    ShizukuState.READY -> Button(onClick = vm::grantWithShizuku, enabled = !state.busy && !state.hasPermission) {
                        Text(stringResource(R.string.shizuku_grant))
                    }
                }
                state.shizukuMessage?.let { msg ->
                    when (msg) {
                        ShizukuMessage.PermissionGranted -> StatusText(true, stringResource(R.string.shizuku_msg_perm_granted))
                        ShizukuMessage.PermissionDenied -> StatusText(false, stringResource(R.string.shizuku_msg_perm_denied))
                        ShizukuMessage.WriteSecureSettingsGranted -> StatusText(true, stringResource(R.string.shizuku_msg_granted))
                        is ShizukuMessage.GrantFailed -> {
                            StatusText(false, stringResource(R.string.shizuku_msg_failed))
                            CodeBlock(msg.reason)
                            Text(stringResource(R.string.shizuku_failed_hint), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Method C
            SectionHeader(stringResource(R.string.method_c_title))
            SectionCard {
                Text(stringResource(R.string.method_c_desc), style = MaterialTheme.typography.bodyMedium)
            }

            // Troubleshooting
            SectionHeader(stringResource(R.string.troubleshooting_title))
            SectionCard {
                Text(stringResource(R.string.troubleshooting_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun shizukuStateText(s: ShizukuState): String = stringResource(
    when (s) {
        ShizukuState.NOT_INSTALLED -> R.string.shizuku_not_installed
        ShizukuState.NOT_RUNNING -> R.string.shizuku_not_running
        ShizukuState.UNSUPPORTED_VERSION -> R.string.shizuku_unsupported
        ShizukuState.PERMISSION_REQUIRED -> R.string.shizuku_permission_required
        ShizukuState.PERMISSION_DENIED -> R.string.shizuku_permission_denied
        ShizukuState.READY -> R.string.shizuku_ready
    }
)

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("adb", text))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}

private fun openDeveloperOptions(context: Context) =
    startSafely(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))

private fun openShizuku(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE)
    if (intent != null) startSafely(context, intent) else openUrl(context, ShizukuManager.SHIZUKU_URL)
}

private fun openUrl(context: Context, url: String) =
    startSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

private fun startSafely(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.cannot_open, Toast.LENGTH_SHORT).show()
    }
}
