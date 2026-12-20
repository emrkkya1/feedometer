package app.feedometer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.feedometer.R
import app.feedometer.core.rules.*
import app.feedometer.data.*
import app.feedometer.ui.components.*
import java.util.UUID

@Composable
internal fun WebsiteEditor(apps: List<InstalledApp>, existing: RuleEntity?, groupId: String, dismiss: () -> Unit, save: (List<RuleEntity>) -> Unit) {
    var value by rememberSaveable { mutableStateOf(existing?.packageName?.let(Websites::domain).orEmpty()) }
    val domain = Websites.host(value)
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.website)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FmTextField(value, { value = it }, stringResource(R.string.website_domain), Modifier.fillMaxWidth())
            Text(stringResource(R.string.website_hint), style = MaterialTheme.typography.bodySmall)
            apps.mapNotNull { Websites.suggestions[it.packageName] }.distinct().forEach { suggestion ->
                FmTextButton(onClick = { value = suggestion }) { Text(suggestion) }
            }
        }
    }, confirmButton = { FmTextButton(enabled = domain != null, onClick = {
        val id = existing?.id ?: UUID.randomUUID().toString()
        val rule = Rule(id, Scope(Websites.PREFIX + requireNotNull(domain)), Mode.BLOCK)
        save(listOf(RuleEntity.from(rule, domain).copy(groupId = groupId, entryId = existing?.entryId ?: id)))
    }) { Text(stringResource(R.string.done)) } }, dismissButton = { FmTextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } })
}
