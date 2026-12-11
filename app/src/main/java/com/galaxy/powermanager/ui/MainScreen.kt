package com.galaxy.powermanager.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.galaxy.powermanager.R
import com.galaxy.powermanager.data.PowerProfile
import com.galaxy.powermanager.service.PowerTileService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: UiState,
    vm: MainViewModel,
    onOpenPermission: () -> Unit,
    onOpenAdvanced: () -> Unit,
) {
    AppScaffold(
        title = stringResource(R.string.app_name),
        onBack = null,
        actions = {
            TextButton(onClick = onOpenAdvanced) { Text(stringResource(R.string.nav_advanced)) }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            // Permission status
            SectionCard {
                Text(stringResource(R.string.permission_status), style = MaterialTheme.typography.titleMedium)
                StatusText(
                    ok = state.hasPermission,
                    text = stringResource(if (state.hasPermission) R.string.permission_granted else R.string.permission_missing),
                )
                if (!state.hasPermission) {
                    Text(stringResource(R.string.permission_missing_hint), style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(onClick = onOpenPermission) { Text(stringResource(R.string.open_permission_screen)) }
            }

            // Profile
            SectionCard {
                Text(stringResource(R.string.current_profile), style = MaterialTheme.typography.titleMedium)
                Text(profileName(state.profile), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                val profiles = PowerProfile.entries
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    profiles.forEachIndexed { i, p ->
                        SegmentedButton(
                            selected = state.profile == p,
                            onClick = { vm.applyProfile(p) },
                            enabled = state.hasPermission && !state.busy,
                            shape = SegmentedButtonDefaults.itemShape(i, profiles.size),
                        ) { Text(profileName(p), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                Text(stringResource(R.string.profile_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Individual settings
            SectionCard {
                state.snapshots.forEachIndexed { index, snap ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    SwitchRow(
                        title = settingTitle(snap.setting),
                        subtitle = settingDescription(snap.setting),
                        checked = snap.isEnabled,
                        enabled = state.hasPermission && !state.busy && snap.readError == null,
                        onChange = { vm.setEnabled(snap.setting, it) },
                    )
                    Text(
                        stringResource(R.string.raw_value_line, snap.setting.key, rawValueText(snap.currentValue)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.enabled_value_line, snap.setting.enabledValue),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    snap.readError?.let {
                        Text(stringResource(R.string.read_error, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.applyProfile(PowerProfile.CUSTOM_POWER_SAVING) },
                    enabled = state.hasPermission && !state.busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                ) { Text(stringResource(R.string.apply_all)) }
                OutlinedButton(
                    onClick = vm::restoreAll,
                    enabled = state.hasPermission && !state.busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                ) { Text(stringResource(R.string.restore_original)) }
            }

            if (state.lastResults.isNotEmpty()) {
                SectionCard {
                    Text(stringResource(R.string.last_result), style = MaterialTheme.typography.titleMedium)
                    ResultList(state.lastResults)
                    TextButton(onClick = vm::dismissResults) { Text(stringResource(R.string.dismiss)) }
                }
            }

            // Boot
            SectionCard {
                SwitchRow(
                    title = stringResource(R.string.auto_apply_on_boot),
                    subtitle = stringResource(R.string.auto_apply_on_boot_desc),
                    checked = state.autoApplyOnBoot,
                    enabled = true,
                    onChange = vm::setAutoApplyOnBoot,
                )
            }

            // Quick Settings tile
            SectionCard {
                Text(stringResource(R.string.tile_guide_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.tile_guide_body), style = MaterialTheme.typography.bodyMedium)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val context = LocalContext.current
                    val tileLabel = stringResource(R.string.tile_label)
                    OutlinedButton(onClick = {
                        val sbm = context.getSystemService(StatusBarManager::class.java)
                        sbm?.requestAddTileService(
                            ComponentName(context, PowerTileService::class.java),
                            tileLabel,
                            Icon.createWithResource(context, R.drawable.ic_tile),
                            context.mainExecutor,
                        ) { }
                    }) { Text(stringResource(R.string.tile_add)) }
                }
            }
        }
    }
}
