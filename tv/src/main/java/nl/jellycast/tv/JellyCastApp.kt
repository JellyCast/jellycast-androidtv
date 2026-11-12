package nl.jellycast.tv

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import nl.jellycast.core.data.repository.LanguageRepository
import nl.jellycast.tv.di.jellyCastModules
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import timber.log.Timber

class JellyCastApp :
    Application(),
    SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        // Release builds log nothing, so tokens and stream URLs never reach logcat.
        if (BuildConfig.DEV_TOOLS) Timber.plant(Timber.DebugTree())

        startKoin {
            androidContext(this@JellyCastApp)
            modules(jellyCastModules)
        }
        // Before the first Activity, so it opens in the default language instead of the TV's.
        get<LanguageRepository>().applyDefaultIfUnset()
        watchStandby(get())
    }

    /** For as long as the process lives: the screen also goes off while the app is not in view. */
    private fun watchStandby(standby: StandbyWatch) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        Intent.ACTION_SCREEN_OFF -> standby.onScreenOff()
                        Intent.ACTION_SCREEN_ON -> standby.onScreenOn()
                    }
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = get()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            get<ImageLoader>().memoryCache?.clear()
        }
    }
}
