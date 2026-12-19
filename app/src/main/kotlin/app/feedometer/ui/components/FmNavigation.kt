package app.feedometer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

data class FmNavigationItem(val icon: Int, val label: String)

@Composable
fun FmNavigationBar(items: List<FmNavigationItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().background(colors.background).navigationBarsPadding().selectableGroup().padding(horizontal = 12.dp, vertical = 6.dp)) {
        items.forEachIndexed { index, item ->
            val active = selected == index
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val shape = RoundedCornerShape(10.dp)
            Column(Modifier.weight(1f).heightIn(min = 60.dp)
                .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                .selectable(active, interaction, null, role = Role.Tab) { onSelect(index) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(painterResource(item.icon), null, Modifier.size(23.dp), tint = if (active) colors.primary else colors.onSurfaceVariant)
                Text(item.label, style = MaterialTheme.typography.labelMedium, color = if (active) colors.primary else colors.onSurfaceVariant)
            }
        }
    }
}
