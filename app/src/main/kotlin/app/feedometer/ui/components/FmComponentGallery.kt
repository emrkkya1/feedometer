package app.feedometer.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.feedometer.ui.FeedometerTheme

/** Standalone, non-persisted component workbench for previews and future design changes. */
@Composable
fun FmComponentGallery(modifier: Modifier = Modifier) {
    var name by remember { mutableStateOf("Çalışma saatleri") }
    var checked by remember { mutableStateOf(true) }
    var selected by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Feedometer components", style = MaterialTheme.typography.titleLarge)
        FmTextField(name, { name = it }, "Kural adı", Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FmSwitch(checked, { checked = it }, Modifier.semantics { contentDescription = "Enabled switch" })
            FmSwitch(false, {}, Modifier.semantics { contentDescription = "Disabled switch" }, enabled = false)
            FmCheckbox(checked, { checked = it }, Modifier.semantics { contentDescription = "Checkbox" })
        }
        FmSegments(listOf("Oturumluk", "Günlük"), selected, { selected = it }, Modifier.fillMaxWidth())
        Box {
            FmSecondaryButton(onClick = { open = true }) { Text("Select period") }
            FmPopover(open, { open = false }) {
                listOf("Oturumluk", "Günlük").forEachIndexed { index, title ->
                    FmMenuItem(text = { Text(title) }, selected = selected == index, onClick = { selected = index; open = false })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FmButton(onClick = {}) { Text("Kaydet") }
            FmSecondaryButton(onClick = {}) { Text("Vazgeç") }
        }
        FmButton(onClick = {}, enabled = false) { Text("Disabled") }
        FmTextField("", {}, "Example error", Modifier.fillMaxWidth(), isError = true, supportingText = "Enter a value.")
    }
}

@Preview(name = "Controls · dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Controls · light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun FmGalleryPreview() { FeedometerTheme { FmComponentGallery() } }
