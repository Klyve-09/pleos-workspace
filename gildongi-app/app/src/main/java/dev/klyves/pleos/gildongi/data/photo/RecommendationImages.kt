package dev.klyves.pleos.gildongi.data.photo

import android.content.Context
import android.graphics.BitmapFactory
import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.size.Precision
import dev.klyves.pleos.gildongi.agent.contract.PlacePhoto
import dev.klyves.pleos.gildongi.data.network.RecommendationHttp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Buffer

/** Coil owns image decoding, request lifecycle and memory caching; only transport is restricted. */
internal object RecommendationImages {
    @Volatile private var instance: ImageLoader? = null

    fun loader(context: Context): ImageLoader = instance ?: synchronized(this) {
        instance ?: ImageLoader.Builder(context.applicationContext)
            .components { add(PhotoFetcherFactory()) }
            .memoryCache {
                MemoryCache.Builder().maxSizeBytes(4L * 1024 * 1024)
                    .weakReferencesEnabled(false).build()
            }
            .diskCache(null)
            .diskCachePolicy(CachePolicy.DISABLED)
            .decoderCoroutineContext(Dispatchers.IO.limitedParallelism(1))
            .build().also { instance = it }
    }

    fun request(context: Context, photo: PlacePhoto): ImageRequest = ImageRequest.Builder(context)
        .data(photo.url)
        .memoryCacheKey("${photo.placeKey}|${photo.id}|${photo.url}")
        .diskCachePolicy(CachePolicy.DISABLED)
        .size(960, 960).precision(Precision.EXACT)
        .build()
}

/** Standard Coil fetcher extension: enforce the provider host and stream budgets before decoding. */
private class PhotoFetcherFactory : Fetcher.Factory<Uri> {
    private val gate = Mutex()
    private val http = RecommendationHttp()

    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher = Fetcher {
        gate.withLock {
            val bytes = http.image(data.toString()) ?: throw IOException("Photo unavailable")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth !in 1..4096 ||
                bounds.outHeight !in 1..4096 ||
                bounds.outWidth.toLong() * bounds.outHeight > 16_000_000
            ) {
                throw IOException("Photo dimensions exceed the budget")
            }
            SourceFetchResult(
                source = ImageSource(Buffer().write(bytes), options.fileSystem),
                mimeType = bounds.outMimeType,
                dataSource = DataSource.NETWORK,
            )
        }
    }
}
