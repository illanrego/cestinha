package br.com.cestinha

import android.app.Application
import android.content.Context
import br.com.cestinha.data.EspnNbaSource
import br.com.cestinha.data.NbaRepository
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.util.concurrent.TimeUnit

class CestinhaApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.client })) }
        .diskCache {
            DiskCache.Builder().directory(cacheDir.resolve("images").toOkioPath()).maxSizePercent(0.02).build()
        }
        .build()
}

class AppContainer(app: Application) {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    val favorites = br.com.cestinha.data.FavoritesStore(app)
    val updateChecker = br.com.cestinha.data.UpdateChecker(client)
    val repository = NbaRepository(EspnNbaSource(client), app.filesDir.resolve("cache"))
}
