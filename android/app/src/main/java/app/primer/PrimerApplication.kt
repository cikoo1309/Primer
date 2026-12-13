package app.primer

import android.app.Application
import app.primer.di.AppContainer
import app.primer.notification.ScreenOnReceiver
import app.primer.notification.WakeDetection

class PrimerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Dynamic receiver hidup selama app process tersedia. Tidak didaftarkan di manifest
        // agar hanya aktif saat proses benar-benar berjalan.
        ScreenOnReceiver.register(
            this,
            ScreenOnReceiver { signal -> WakeDetection.triggerSmartWakeEvaluation(this, signal) },
        )
    }
}
