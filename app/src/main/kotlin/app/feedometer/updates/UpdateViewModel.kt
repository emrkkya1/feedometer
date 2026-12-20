package app.feedometer.updates

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.feedometer.R
import app.feedometer.core.updates.ReleaseVersion
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.security.MessageDigest

internal data class UpdateState(val checking: Boolean = false, val release: Release? = null, val visible: Boolean = false,
    val downloading: Boolean = false, val progress: Int = 0, val ready: File? = null, val message: Int? = null)

internal class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<Application>()
    private val client = UpdateClient()
    private val mutable = MutableStateFlow(UpdateState())
    val state = mutable.asStateFlow()
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var lastAttempt: Long? = null
    fun check(manual: Boolean = false) {
        if (checkJob?.isActive == true || state.value.downloading) return
        if (!manual && lastAttempt?.let { SystemClock.elapsedRealtime() - it < 6 * 60 * 60_000L } == true) return
        lastAttempt = SystemClock.elapsedRealtime()
        mutable.update { it.copy(checking = true, message = null) }
        checkJob = viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) { client.latest(installed().versionName.orEmpty()) }
                mutable.update { old -> old.copy(checking = false, release = release, visible = release != null,
                    ready = old.ready.takeIf { old.release == release },
                    message = if (manual && release == null) R.string.update_current else null) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(checking = false, message = if (manual) R.string.update_error else null) } }
        }
    }
    fun dismiss() { mutable.update { it.copy(visible = false) } }
    fun show() { mutable.update { it.copy(visible = true) } }
    fun download() {
        val release = state.value.release ?: return
        if (downloadJob?.isActive == true || state.value.ready != null) return
        mutable.update { it.copy(downloading = true, message = null, progress = 0) }
        downloadJob = viewModelScope.launch {
            val directory = File(app.cacheDir, "updates")
            val partial = File(directory, "partial.apk")
            val final = File(directory, "feedometer.apk")
            try {
                withContext(Dispatchers.IO) {
                    check(directory.isDirectory || directory.mkdirs())
                    client.download(release, partial) { progress -> mutable.update { it.copy(progress = progress) } }
                    validate(partial, release)
                    check(partial.renameTo(final))
                }
                mutable.update { it.copy(downloading = false, ready = final) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.update { it.copy(downloading = false, message = R.string.update_validation_error) } }
            finally { withContext(NonCancellable + Dispatchers.IO) { partial.delete() } }
        }
    }
    fun install() {
        val file = state.value.ready ?: return
        try {
            if (!app.packageManager.canRequestPackageInstalls()) {
                app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                mutable.update { it.copy(message = R.string.update_install_permission) }
                return
            }
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", file)
            app.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) { mutable.update { it.copy(message = R.string.update_error) } }
    }
    @Suppress("DEPRECATION")
    private fun flags() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    @Suppress("DEPRECATION")
    private fun installed() = app.packageManager.getPackageInfo(app.packageName, flags())
    @Suppress("DEPRECATION")
    private fun validate(file: File, release: Release) {
        val archive = app.packageManager.getPackageArchiveInfo(file.absolutePath, flags()) ?: error("Invalid APK")
        val current = installed()
        fun code(p: PackageInfo) = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
        fun signers(p: PackageInfo) = (if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else p.signatures).orEmpty()
            .map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toList() }.toSet()
        check(archive.packageName == app.packageName && ReleaseVersion.parse(archive.versionName.orEmpty()) == release.version)
        check(code(archive) == release.version.code && code(archive) > code(current))
        check(archive.applicationInfo?.flags?.and(android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0)
        check(signers(current).isNotEmpty() && signers(current) == signers(archive))
    }
}
