package hi3.hashkit

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class HashkitApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var settingsRepository: hi3.hashkit.data.prefs.SettingsRepository

    override fun onCreate() {
        super.onCreate()
        // Load the honeypot ignore list before any scan or poll can start (one small read).
        runCatching { kotlinx.coroutines.runBlocking { settingsRepository.current() } }
        // ≤0.82.x stored three credentials as plaintext; move them into the Keystore once.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { settingsRepository.migrateLegacyPlaintextSecrets() }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
