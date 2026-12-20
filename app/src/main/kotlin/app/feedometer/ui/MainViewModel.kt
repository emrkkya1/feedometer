package app.feedometer.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.feedometer.FeedometerApplication
import app.feedometer.R
import app.feedometer.accessibility.FeedometerService
import app.feedometer.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FeedometerApplication
    val repository = app.repository
    val rules = repository.rules
    val groups = repository.groups
    val apps = repository.apps
    val settings = app.settings.state
    val health = repository.health
    val enabled = MutableStateFlow(false)
    val elapsed = MutableStateFlow(SystemClock.elapsedRealtime())
    val messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val boot = app.bootId()
    @OptIn(ExperimentalCoroutinesApi::class)
    val history = flow {
        while (currentCoroutineContext().isActive) { emit(LocalDate.now().minusDays(29).toString()); delay(30_000) }
    }.distinctUntilChanged().flatMapLatest { repository.dao.observeHistory(it) }
        .catch { messages.emit(R.string.operation_failed); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            while (isActive) { elapsed.value = SystemClock.elapsedRealtime(); delay(1_000) }
        }
        refreshPermission()
    }

    fun refreshPermission() {
        perform { repository.refreshApps() }
        val component = ComponentName(app, FeedometerService::class.java)
        enabled.value = app.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { ComponentName(it.resolveInfo.serviceInfo.packageName, it.resolveInfo.serviceInfo.name) == component }
    }

    fun save(entity: RuleEntity, complete: () -> Unit, failed: () -> Unit) = viewModelScope.launch {
        try {
            entity.domain()
            repository.dao.saveRule(entity)
            complete()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { failed(); messages.emit(R.string.operation_failed) }
    }
    fun toggle(entity: RuleEntity, enabled: Boolean) = perform { repository.dao.setEnabled(entity.id, enabled) }
    fun saveGroup(group: RuleGroupEntity, limits: List<RuleEntity>, complete: () -> Unit, failed: () -> Unit) = viewModelScope.launch {
        try { repository.dao.saveGroup(group, limits); complete() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { failed(); messages.emit(R.string.operation_failed) }
    }
    fun toggleGroup(group: RuleGroupEntity, enabled: Boolean) = perform { repository.dao.setGroupEnabled(group.id, enabled) }
    fun deleteGroup(group: RuleGroupEntity) = perform { repository.dao.deleteGroup(group.id) }
    fun pauseGroup(group: RuleGroupEntity, resume: Boolean) = perform {
        repository.dao.pauseGroup(group.id, boot, if (resume) 0 else SystemClock.elapsedRealtime() + 15 * 60_000)
    }
    fun delete(entity: RuleEntity) = perform { repository.dao.deleteRule(entity.id) }
    fun pause(entity: RuleEntity, resume: Boolean) = perform {
        repository.dao.pause(entity.id, boot, if (resume) 0 else SystemClock.elapsedRealtime() + 15 * 60_000)
    }
    fun startFocus(packages: Set<String>, minutes: Int) = perform {
        check(repository.health.value.connected)
        app.settings.startFocus(packages, minutes, boot)
    }
    fun endFocus() = perform { app.settings.endFocus() }
    fun eraseHistory() = perform { repository.dao.eraseHistory(); messages.emit(R.string.erase_done) }
    fun setAutomaticUpdates(value: Boolean) = perform { app.settings.setAutomaticUpdates(value) }

    fun openAccessibility(accept: Boolean = false) = perform {
        if (accept) app.settings.acceptDisclosure()
        try { app.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: android.content.ActivityNotFoundException) { messages.emit(R.string.settings_unavailable) }
    }

    private fun perform(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { messages.emit(R.string.operation_failed) }
    }
}
