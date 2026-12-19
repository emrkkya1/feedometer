package app.feedometer.ui

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Bounded, process-local artwork cache. Package updates invalidate the versioned key. */
internal object InstalledAppIcons {
    private data class Key(val packageName: String, val updatedAt: Long, val pixels: Int)
    private val cache = object : LruCache<Key, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: Bitmap) = value.allocationByteCount
    }

    /** Call on a worker: both package lookup and drawable rasterization may be expensive. */
    fun load(context: Context, packageName: String, pixels: Int): Bitmap? = try {
        val pm = context.packageManager
        val version = pm.getPackageInfo(packageName, 0).lastUpdateTime
        val key = Key(packageName, version, pixels)
        cache.get(key) ?: pm.getApplicationIcon(packageName).toBitmap(pixels, pixels, Bitmap.Config.ARGB_8888).also {
            cache.put(key, it)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null // Historical usage/rules may refer to an uninstalled app.
    } catch (_: Resources.NotFoundException) {
        null
    } catch (_: RuntimeException) {
        null // Malformed third-party icon resources must not crash the app list.
    }
}

/** Decorative next to the visible app label: preserve original artwork, not a cyan tint. */
@Composable
internal fun InstalledAppIcon(packageName: String, modifier: Modifier = Modifier, size: Dp = 42.dp) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) revision++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val pixels = with(LocalDensity.current) { size.roundToPx().coerceIn(1, 256) }
    val bitmap by produceState<Bitmap?>(null, packageName, pixels, revision) {
        value = null
        value = withContext(Dispatchers.IO) { InstalledAppIcons.load(context, packageName, pixels) }
    }
    Box(modifier.size(size)) {
        val loaded = bitmap
        if (loaded != null) Image(loaded.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size))
        else Icon(painterResource(UiIcons.AppFallback), contentDescription = null,
            modifier = Modifier.size(size), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
