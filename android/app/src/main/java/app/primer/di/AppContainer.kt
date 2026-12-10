package app.primer.di

import android.content.Context
import androidx.room.Room
import app.primer.data.local.PrimerDatabase
import app.primer.data.preferences.UserPreferencesRepository
import app.primer.data.preferences.userPreferencesDataStore
import app.primer.data.rust.RustCoreGateway

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: PrimerDatabase by lazy {
        Room.databaseBuilder(appContext, PrimerDatabase::class.java, "primer.db").build()
    }

    val userPreferencesRepository = UserPreferencesRepository(appContext.userPreferencesDataStore)

    val rustCoreGateway = RustCoreGateway()
}
