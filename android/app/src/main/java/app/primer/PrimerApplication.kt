package app.primer

import android.app.Application
import app.primer.di.AppContainer

class PrimerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
