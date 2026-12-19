package app.feedometer.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.feedometer.R
import app.feedometer.brand.BrandIdentity

private val WordmarkFont = FontFamily(Font(R.font.syne_extra_bold, FontWeight.ExtraBold))

@Composable
fun BrandWordmark(modifier: Modifier = Modifier) {
    val name = stringResource(R.string.app_name)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val style = TextStyle(fontFamily = WordmarkFont, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        val measuredWidth = measurer.measure(BrandIdentity.Wordmark, style, maxLines = 1, softWrap = false).size.width
        val availableWidth = with(density) { maxWidth.toPx() }
        val scale = (availableWidth / measuredWidth.coerceAtLeast(1)).coerceAtMost(1f)
        Text(BrandIdentity.Wordmark, modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
            style = style.copy(fontSize = 22.sp * scale), color = MaterialTheme.colorScheme.primary,
            maxLines = 1, softWrap = false)
    }
}
