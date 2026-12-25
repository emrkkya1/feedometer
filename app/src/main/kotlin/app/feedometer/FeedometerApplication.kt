package app.feedometer

import android.app.Application
import app.feedometer.data.AppRepository
import app.feedometer.data.SettingsStore
import app.feedometer.data.StrictStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FeedometerApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settings by lazy { SettingsStore(this, applicationScope) }
    val repository by lazy { AppRepository(this, applicationScope) }
    val strict by lazy { StrictStore(this, repository, applicationScope) }
}
