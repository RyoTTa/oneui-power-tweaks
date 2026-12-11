package com.galaxy.powermanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.galaxy.powermanager.R
import com.galaxy.powermanager.data.Action
import com.galaxy.powermanager.data.Failure
import com.galaxy.powermanager.data.ManagedSetting
import com.galaxy.powermanager.data.Note
import com.galaxy.powermanager.data.OperationResult
import com.galaxy.powermanager.data.PowerProfile
import com.galaxy.powermanager.ui.theme.StatusColors

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp),
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun CodeBlock(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            Text(text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
        }
    }
}

@Composable
fun StatusText(ok: Boolean, text: String) {
    Text(
        (if (ok) "● " else "▲ ") + text,
        color = if (ok) StatusColors.ok() else StatusColors.error(),
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
fun rawValueText(value: String?): String = value ?: stringResource(R.string.value_not_set)

@Composable
fun settingTitle(setting: ManagedSetting): String = stringResource(
    when (setting) {
        ManagedSetting.CPU_PERFORMANCE_RESTRICTION -> R.string.setting_cpu_title
        ManagedSetting.BACKGROUND_DATA_RETENTION -> R.string.setting_bgdata_title
    }
)

@Composable
fun settingDescription(setting: ManagedSetting): String = stringResource(
    when (setting) {
        ManagedSetting.CPU_PERFORMANCE_RESTRICTION -> R.string.setting_cpu_desc
        ManagedSetting.BACKGROUND_DATA_RETENTION -> R.string.setting_bgdata_desc
    }
)

@Composable
fun profileName(profile: PowerProfile): String = stringResource(
    when (profile) {
        PowerProfile.ORIGINAL -> R.string.profile_original
        PowerProfile.CUSTOM_POWER_SAVING -> R.string.profile_power_saving
        PowerProfile.CUSTOM -> R.string.profile_custom
    }
)

@Composable
fun ResultList(results: List<OperationResult>) {
    val failed = results.count { !it.success }
    StatusText(
        ok = failed == 0,
        text = if (failed == 0) stringResource(R.string.result_all_ok) else stringResource(R.string.result_some_failed, failed, results.size),
    )
    results.forEach { r ->
        Column(Modifier.padding(top = 4.dp)) {
            Text(
                "${settingTitle(r.setting)} · ${stringResource(if (r.action == Action.ENABLE) R.string.action_enable else R.string.action_restore)}",
                style = MaterialTheme.typography.labelLarge,
            )
            val color = if (r.success) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
            Text(resultLine(r), style = MaterialTheme.typography.bodySmall, color = color)
            r.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = color) }
        }
    }
    Text(stringResource(R.string.result_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun resultLine(r: OperationResult): String {
    val actual = rawValueText(r.actualValue)
    if (!r.success) {
        return when (r.failure) {
            Failure.NO_PERMISSION -> stringResource(R.string.failure_no_permission)
            Failure.SECURITY_EXCEPTION -> stringResource(R.string.failure_security)
            Failure.WRITE_REJECTED -> stringResource(R.string.failure_write_rejected)
            Failure.VERIFY_MISMATCH -> stringResource(R.string.failure_verify_mismatch, rawValueText(r.expectedValue), actual)
            Failure.READ_FAILED -> stringResource(R.string.failure_read)
            null -> stringResource(R.string.failure_write_rejected)
        }
    }
    return when (r.note) {
        Note.ALREADY_ENABLED -> stringResource(R.string.note_already_enabled, actual)
        Note.ALREADY_ORIGINAL -> stringResource(R.string.note_already_original, actual)
        Note.NO_BACKUP -> stringResource(R.string.note_no_backup, actual)
        Note.ORIGINAL_EQUALS_ENABLED -> stringResource(R.string.note_original_equals_enabled, actual)
        Note.DELETED -> stringResource(R.string.note_deleted)
        null -> stringResource(R.string.result_verified, actual)
    }
}

@Composable
fun warningColor(): Color = MaterialTheme.colorScheme.error
