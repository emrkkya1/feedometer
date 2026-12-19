package app.feedometer

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.ui.InstalledAppIcons
import app.feedometer.ui.UiIcons
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Read-only artwork checks: no Activity, rules, storage, permissions or target-app UI changes. */
@RunWith(AndroidJUnit4::class)
class ArtworkTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun lucideVectorsInflateAndDraw() {
        val icons = listOf(UiIcons.Home, UiIcons.Rules, UiIcons.Insights, UiIcons.Focus, UiIcons.Settings,
            UiIcons.Back, UiIcons.Add, UiIcons.Check, UiIcons.Info, UiIcons.More, UiIcons.Close,
            UiIcons.ChevronDown, UiIcons.AppFallback)
        for (id in icons) {
            val drawable = requireNotNull(ResourcesCompat.getDrawable(context.resources, id, null))
            val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, 72, 72)
            drawable.draw(Canvas(bitmap))
            val pixels = IntArray(72 * 72)
            bitmap.getPixels(pixels, 0, 72, 0, 0, 72, 72)
            assertTrue("Empty vector resource $id", pixels.any { it ushr 24 != 0 })
            bitmap.recycle()
        }
    }

    @Test fun installedIconIsCachedAndMissingAppFallsBack() {
        val icon = requireNotNull(InstalledAppIcons.load(context, context.packageName, 96))
        assertEquals(96, icon.width)
        assertEquals(96, icon.height)
        assertSame(icon, InstalledAppIcons.load(context, context.packageName, 96))
        assertNull(InstalledAppIcons.load(context, "app.feedometer.test.nonexistent.package", 96))
    }

    @Test fun instagramAndMapsArtworkLoadsWhenInstalled() {
        val installed = listOf("com.instagram.android", "com.google.android.apps.maps").filter {
            try { context.packageManager.getPackageInfo(it, 0); true }
            catch (_: PackageManager.NameNotFoundException) { false }
        }
        assumeTrue("Neither optional test app is installed", installed.isNotEmpty())
        for (pkg in installed) assertNotNull("Cannot load installed artwork for $pkg", InstalledAppIcons.load(context, pkg, 96))
    }
}
