@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package gamesiteonline.cineNova

import android.app.Notification
import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.*
import androidx.media3.datasource.cache.*
import androidx.media3.exoplayer.offline.*
import androidx.media3.exoplayer.scheduler.*
import androidx.work.*
import cine.*
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable

@Serializable
data class Ticket(
    val user: String,
    val title: Title,
    val size: Long,
    val digest: String,
    val until: Long,
    val quality: Int,
)

fun Download.ticket() = json.decodeFromString<Ticket>(request.data.decodeToString())

fun Download.key() = request.id

fun Download.valid(c: Context) =
    c.getSharedPreferences("verified", 0).getString(key(), null) == ticket().digest &&
        state == Download.STATE_COMPLETED &&
        ticket().until > System.currentTimeMillis()

class Offline private constructor(val context: Context) {
    companion object {
        @Volatile private var current: Offline? = null

        @Synchronized
        fun get(c: Context) = current ?: Offline(c.applicationContext).also { current = it }
    }

    private val db = StandaloneDatabaseProvider(context)
    val cache = SimpleCache(context.noBackupFilesDir.resolve("cinema"), NoOpCacheEvictor(), db)
    val helper = DownloadNotificationHelper(context, "downloads")
    val manager =
        DownloadManager(
                context,
                db,
                cache,
                DefaultHttpDataSource.Factory(),
                Executors.newFixedThreadPool(3),
            )
            .apply {
                maxParallelDownloads = 2
                setRequirements(Requirements(Requirements.NETWORK_UNMETERED))
                addListener(
                    object : DownloadManager.Listener {
                        override fun onDownloadChanged(
                            manager: DownloadManager,
                            download: Download,
                            finalException: Exception?,
                        ) {
                            if (download.state == Download.STATE_COMPLETED) {
                                val task =
                                    OneTimeWorkRequestBuilder<Verify>()
                                        .setInputData(workDataOf("id" to download.key()))
                                        .build()
                                WorkManager.getInstance(context)
                                    .enqueueUniqueWork(
                                        download.key(),
                                        ExistingWorkPolicy.REPLACE,
                                        task,
                                    )
                            }
                        }

                        override fun onDownloadRemoved(
                            manager: DownloadManager,
                            download: Download,
                        ) {
                            context
                                .getSharedPreferences("verified", 0)
                                .edit()
                                .remove(download.key())
                                .apply()
                        }
                    }
                )
            }

    fun all(user: String): List<Download> = buildList {
        manager.downloadIndex.getDownloads().use { cursor ->
            while (cursor.moveToNext()) if (cursor.download.ticket().user == user)
                add(cursor.download)
        }
    }

    fun enqueue(user: String, t: Title, s: Session) {
        require(
            s.id == t.id &&
                s.format == "mp4" &&
                s.url.startsWith("https://") &&
                s.expires > System.currentTimeMillis()
        )
        val ticket = Ticket(user, t, s.bytes!!, s.sha256!!, s.offlineUntil!!, s.quality!!)
        require(ticket.until > System.currentTimeMillis() && ticket.quality in t.downloads)
        require(context.noBackupFilesDir.usableSpace - ticket.size > 64L * 1024 * 1024)
        val key = "$user:${t.id}"
        context.getSharedPreferences("verified", 0).edit().remove(key).apply()
        val request =
            DownloadRequest.Builder(key, android.net.Uri.parse(s.url))
                .setMimeType("video/mp4")
                .setCustomCacheKey(key)
                .setData(json.encodeToString(ticket).encodeToByteArray())
                .build()
        DownloadService.sendAddDownload(context, Transfers::class.java, request, true)
        DownloadService.sendResumeDownloads(context, Transfers::class.java, true)
    }

    fun remove(key: String) =
        DownloadService.sendRemoveDownload(context, Transfers::class.java, key, true)

    fun pause(key: String, pause: Boolean) =
        DownloadService.sendSetStopReason(
            context,
            Transfers::class.java,
            key,
            if (pause) 1 else 0,
            true,
        )
}

class Verify(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val store = withContext(Dispatchers.Main) { Offline.get(applicationContext) }
            val id = inputData.getString("id") ?: return@withContext Result.failure()
            val d =
                store.manager.downloadIndex.getDownload(id) ?: return@withContext Result.failure()
            val t = d.ticket()
            if (d.state != Download.STATE_COMPLETED) return@withContext Result.failure()
            val hash = MessageDigest.getInstance("SHA-256")
            val src = CacheDataSource.Factory().setCache(store.cache).createDataSource()
            val spec = DataSpec.Builder().setUri(d.request.uri).setKey(id).setLength(t.size).build()
            var count = 0L
            DataSourceInputStream(src, spec).use { stream ->
                val buf = ByteArray(65536)
                while (true) {
                    ensureActive()
                    val n = stream.read(buf)
                    if (n < 0) break
                    hash.update(buf, 0, n)
                    count += n
                }
            }
            val digest = hash.digest().joinToString("") { "%02x".format(it) }
            val valid = count == t.size && d.bytesDownloaded == count && digest == t.digest
            applicationContext
                .getSharedPreferences("verified", 0)
                .edit()
                .putString(id, if (valid) digest else "failed")
                .commit()
            if (valid) Result.success() else Result.failure()
        }
}

class Transfers : DownloadService(103, 1000L, "downloads", android.R.string.copy, 0) {
    private val offline
        get() = Offline.get(this)

    override fun getDownloadManager() = offline.manager

    override fun getScheduler() = PlatformScheduler(this, 104)

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int,
    ): Notification =
        offline.helper.buildProgressNotification(
            this,
            android.R.drawable.stat_sys_download,
            null,
            "CineNova",
            downloads,
            notMetRequirements,
        )
}
