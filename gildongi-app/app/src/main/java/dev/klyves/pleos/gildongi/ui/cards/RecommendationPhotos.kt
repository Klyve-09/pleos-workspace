package dev.klyves.pleos.gildongi.ui.cards

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.recommendation.PlacePoint
import dev.klyves.pleos.gildongi.recommendation.RecommendationPlace
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** App-owned photo references. Only a named, geographically matched venue gets a photo. */
internal enum class RecommendationPhoto(
    val asset: String,
    val author: String,
    private val center: PlacePoint,
    private val streetAddress: String,
    private val names: Set<String>,
) {
    MUSEUM(
        "gunsan-modern-history-museum.jpg",
        "Dquai",
        PlacePoint(35.991093, 126.712025),
        "해망로240",
        setOf("군산근대역사박물관", "근대역사박물관"),
    ),
    OLD_CUSTOMS(
        "gunsan-old-customs.jpg",
        "Kimhs5400",
        PlacePoint(35.991074, 126.711234),
        "해망로244-7",
        setOf("옛군산세관", "구군산세관", "옛군산세관본관", "구군산세관본관"),
    ),
    DONGGUKSA(
        "gunsan-dongguksa.jpg",
        "Minseong Kim",
        PlacePoint(35.9825, 126.7075),
        "동국사길16",
        setOf("동국사", "군산동국사", "군산동국사대웅전", "동국사대웅전"),
    ),
    ;

    companion object {
        fun forPlace(place: RecommendationPlace): RecommendationPhoto? {
            val name = place.name.filterNot(Char::isWhitespace)
            val address = place.address.filterNot(Char::isWhitespace).substringBefore('(')
            return entries.singleOrNull {
                name in it.names &&
                    address.endsWith(it.streetAddress) &&
                    place.point.isValid &&
                    place.point.distanceTo(it.center) <= 75f
            }
        }
    }
}

@Composable
internal fun RecommendationPhotoImage(photo: RecommendationPhoto, placeName: String) {
    val assets = LocalContext.current.assets
    val bitmap by produceState<Bitmap?>(null, assets, photo) {
        value = PlacePhotoLoader.load(assets, photo)
    }
    bitmap?.let {
        Image(
            it.asImageBitmap(),
            stringResource(R.string.recommendation_photo_description, placeName),
            Modifier.fillMaxWidth().heightIn(max = 300.dp)
                .clip(MaterialTheme.shapes.medium).testTag("recommendation-place-photo"),
            contentScale = ContentScale.Fit,
        )
        Text(
            stringResource(R.string.recommendation_photo_credit, photo.author),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private object PlacePhotoLoader {
    private const val MAX_BYTES = 256 * 1024
    private const val MAX_SIDE = 960
    private val decodeLock = Mutex()
    private val cache = object : LruCache<RecommendationPhoto, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: RecommendationPhoto, value: Bitmap) = value.allocationByteCount
    }

    suspend fun load(assets: AssetManager, photo: RecommendationPhoto): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeLock.withLock {
                cache.get(photo)?.let { return@withLock it }
                try {
                    val bytes = assets.open("place-photos/${photo.asset}").use {
                        val buffer = ByteArray(MAX_BYTES + 1)
                        var count = 0
                        while (count < buffer.size) {
                            ensureActive()
                            val read = it.read(buffer, count, buffer.size - count)
                            if (read < 0) break
                            count += read
                        }
                        if (count > MAX_BYTES) return@withLock null
                        buffer.copyOf(count)
                    }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    if (bounds.outWidth !in 1..MAX_SIDE || bounds.outHeight !in 1..MAX_SIDE) {
                        return@withLock null
                    }
                    ensureActive()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also {
                        ensureActive()
                        cache.put(photo, it)
                    }
                } catch (_: IOException) {
                    null
                }
            }
        }
}
