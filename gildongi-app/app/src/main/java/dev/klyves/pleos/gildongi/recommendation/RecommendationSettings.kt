package dev.klyves.pleos.gildongi.recommendation

import android.content.Context
import dev.klyves.pleos.gildongi.BuildConfig
import java.io.IOException
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun loadRecommendationSettings(context: Context): Properties? =
    withContext(Dispatchers.IO) {
        if (!BuildConfig.DEBUG) return@withContext null
        try {
            Properties().apply {
                context.noBackupFilesDir.resolve("recommendation.properties")
                    .inputStream().use(::load)
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

internal fun Properties.recommendationKey(name: String): String? =
    getProperty(name)?.trim()?.takeIf { value ->
        value.isNotEmpty() && value.all { it in '!'..'~' }
    }
