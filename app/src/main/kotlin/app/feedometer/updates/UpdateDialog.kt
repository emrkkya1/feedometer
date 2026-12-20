package app.feedometer.updates

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.feedometer.R
import app.feedometer.ui.components.FmTextButton

@Composable
internal fun UpdateDialog(state: UpdateState, vm: UpdateViewModel) {
    if (!state.visible || state.release == null) return
    AlertDialog(onDismissRequest = vm::dismiss, title = { Text(stringResource(R.string.update_available, state.release.version.toString())) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.update_confirm_body))
            if (state.downloading) { LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth()); Text("${state.progress}%") }
            state.message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        } }, confirmButton = { FmTextButton(enabled = !state.downloading, onClick = { if (state.ready != null) vm.install() else vm.download() }) {
            Text(stringResource(if (state.ready != null) R.string.update_install else R.string.update_download))
        } }, dismissButton = { FmTextButton(onClick = vm::dismiss) { Text(stringResource(R.string.close)) } })
}
