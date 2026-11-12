package dev.klyves.pleos.gildongi.data.journey

import android.content.Context
import android.util.AtomicFile
import dev.klyves.pleos.gildongi.context.journey.JourneyContext
import dev.klyves.pleos.gildongi.context.journey.RecentJourney
import dev.klyves.pleos.gildongi.context.journey.RecentJourneyStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** User-private storage. AtomicFile preserves the previous record on write failure. */
class FileRecentJourneyStore(context: Context) : RecentJourneyStore {
    private val file = AtomicFile(File(context.filesDir, FILE_NAME))

    override suspend fun read(): RecentJourney? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!file.baseFile.exists() &&
                !File(file.baseFile.path + ".bak").exists()
            ) {
                return@withLock null
            }
            val json = JSONObject(
                file.openRead().use { input ->
                    val bytes = ByteArray(4097)
                    var size = 0
                    while (size < bytes.size) {
                        val count = input.read(bytes, size, bytes.size - size)
                        if (count < 0) break
                        size += count
                    }
                    require(size <= 4096)
                    String(bytes, 0, size, Charsets.UTF_8)
                },
            )
            require(json.getInt("version") == RecentJourney.FORMAT_VERSION)
            val id = requireNotNull(json.get("id") as? String)
            require(id.isNotBlank() && id.length <= 100)
            val rawText = requireNotNull(json.get("situationText") as? String)
            val text = JourneyContext.normalize(rawText)
            val time = json.getLong("updatedAtMillis")
            require(time > 0)
            RecentJourney(id, text, time, requireNotNull(json.get("ended") as? Boolean))
        }
    }

    override suspend fun write(record: RecentJourney) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val json = JSONObject()
                .put("version", RecentJourney.FORMAT_VERSION)
                .put("id", record.id)
                .put("situationText", record.situationText)
                .put("updatedAtMillis", record.updatedAtMillis)
                .put("ended", record.ended)
            val output = file.startWrite()
            try {
                output.write(json.toString().toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
            } catch (error: Exception) {
                file.failWrite(output)
                throw error
            }
        }
    }

    companion object {
        // Activities and readers in the same process share AtomicFile access.
        private val mutex = Mutex()
        const val FILE_NAME = "recent-journey.json"
    }
}
