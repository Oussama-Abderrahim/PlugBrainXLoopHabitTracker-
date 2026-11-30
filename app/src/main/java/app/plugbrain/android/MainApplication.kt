package app.plugbrain.android

import android.app.Application
import app.plugbrain.android.di.appsUsageModule
import app.plugbrain.android.di.challengesModule
import app.plugbrain.android.di.dataStoreModule
import app.plugbrain.android.di.repositoryModule
import app.plugbrain.android.di.viewModelModule
import app.plugbrain.android.widgets.HomeWidgets
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin
import timber.log.Timber

class MainApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
    startKoin {
      androidLogger()
      androidContext(this@MainApplication)
      modules(
        dataStoreModule,
        viewModelModule,
        repositoryModule,
        appsUsageModule,
        challengesModule,
      )
    }
    // Home-screen widgets follow every tick and every banked minute while the app runs.
    get<HomeWidgets>().keepUpdated(widgetScope)
  }

  private val widgetScope =
    CoroutineScope(
      SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> Timber.e(error, "Widget update failed") },
    )
}
