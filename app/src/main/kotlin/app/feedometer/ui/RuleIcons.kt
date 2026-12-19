package app.feedometer.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.feedometer.R

internal val RuleIcons = linkedMapOf(
    "target" to R.drawable.rule_icon_target, "rocket" to R.drawable.rule_icon_rocket,
    "clock" to R.drawable.rule_icon_clock, "shield" to R.drawable.rule_icon_shield,
    "headphone" to R.drawable.rule_icon_headphone, "home" to R.drawable.rule_icon_home,
    "music" to R.drawable.rule_icon_music, "heart" to R.drawable.rule_icon_heart,
    "star" to R.drawable.rule_icon_star, "sun" to R.drawable.rule_icon_sun,
    "fire" to R.drawable.rule_icon_fire, "coffee" to R.drawable.rule_icon_coffee,
    "lock" to R.drawable.rule_icon_lock, "guitar" to R.drawable.rule_icon_guitar,
    "camera" to R.drawable.rule_icon_camera)

@Composable
internal fun RuleIcon(key: String, modifier: Modifier = Modifier, description: String? = null) {
    Icon(painterResource(RuleIcons[key] ?: R.drawable.rule_icon_target), description,
        modifier = modifier, tint = MaterialTheme.colorScheme.primary)
}
