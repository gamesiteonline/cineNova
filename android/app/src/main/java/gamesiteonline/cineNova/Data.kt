package gamesiteonline.cineNova

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import cine.*
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.*
import okhttp3.*
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url

@HiltAndroidApp class Nova : Application()

val json = Json { ignoreUnknownKeys = true }
private val Context.preferences by preferencesDataStore("settings")

@Entity(primaryKeys = ["owner", "id"])
data class Entry(
    val owner: String,
    val id: String,
    val payload: String,
    val saved: Boolean = false,
    val favorite: Boolean = false,
    val watched: Boolean = false,
    val progress: Long = 0,
    val updated: Long = System.currentTimeMillis(),
) {
    fun item() = json.decodeFromString<Title>(payload)
}

@Entity data class Cache(@PrimaryKey val path: String, val payload: String)

@Dao
interface Library {
    @Query("SELECT * FROM Entry WHERE owner=:user ORDER BY updated DESC LIMIT 500")
    fun observe(user: String): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE owner=:user AND id=:id")
    suspend fun get(user: String, id: String): Entry?

    @Upsert suspend fun put(row: Entry)

    @Query("UPDATE Entry SET progress=0, watched=0 WHERE owner=:owner")
    suspend fun clear(owner: String)

    @Upsert suspend fun cache(row: Cache)

    @Query("SELECT payload FROM Cache WHERE path=:path") suspend fun read(path: String): String?
}

@Database(entities = [Entry::class, Cache::class], version = 1, exportSchema = false)
abstract class Store : RoomDatabase() {
    abstract fun library(): Library
}

interface Service {
    @GET suspend fun get(@Url path: String): ResponseBody

    @POST
    @retrofit2.http.Headers("Content-Type: application/json")
    suspend fun post(@Url path: String, @Body data: RequestBody): ResponseBody
}

@Singleton
class Data @Inject constructor(@ApplicationContext val context: Context) {
    private val dbLocal = Room.databaseBuilder(context, Store::class.java, "library.db").build()
    val dao = dbLocal.library()
    val auth = if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseAuth.getInstance()
    val user = MutableStateFlow(auth?.uid ?: "guest")
    val settings =
        context.preferences.data.map { p ->
            p.asMap().mapKeys { it.key.name }.mapValues { it.value.toString() }
        }

    suspend fun set(key: String, value: String) {
        context.preferences.edit { it[stringPreferencesKey(key)] = value }
    }

    private val service =
        BuildConfig.API.takeIf { it.isNotEmpty() }
            ?.let {
                Retrofit.Builder()
                    .baseUrl("$it/v1/")
                    .client(
                        OkHttpClient.Builder()
                            .followRedirects(false)
                            .callTimeout(15, TimeUnit.SECONDS)
                            .build()
                    )
                    .build()
                    .create(Service::class.java)
            }

    suspend fun get(path: String) = checkNotNull(service).get(path).use { it.string() }

    suspend fun post(path: String, fields: JsonObject) =
        checkNotNull(service)
            .post(path, RequestBody.create(null as MediaType?, fields.toString()))
            .use { it.string() }

    suspend fun page(path: String): Page {
        if (BuildConfig.API.isBlank()) return Cloud.page(path)
        val raw = get(path)
        val result = json.decodeFromString<Page>(raw)
        if (path == "home?page=1" && result.items.isNotEmpty()) {
            // Persist only when a metadata cache grant is explicitly configured.
            if (BuildConfig.CACHE_ALLOWED) dao.cache(Cache(path, raw))
        }
        return result
    }

    suspend fun change(t: Title, update: (Entry) -> Entry) {
        val owner = user.value
        val row = dbLocal.withTransaction { dao.editEntry(owner, t, update) }
        if (owner != "guest" && auth?.uid == owner) {
            FirebaseFirestore.getInstance().document("users/$owner/library/${t.id}").set(row)
        }
    }

    private suspend fun Library.editEntry(
        owner: String,
        t: Title,
        update: (Entry) -> Entry,
    ): Entry {
        val entry =
            update(get(owner, t.id) ?: Entry(owner, t.id, json.encodeToString(t)))
                .copy(updated = System.currentTimeMillis(), payload = json.encodeToString(t))
        put(entry)
        return entry
    }

    suspend fun sign(email: String, password: String, name: String, create: Boolean) {
        val provider = checkNotNull(auth)
        if (create) require(usernameValid(name))
        val account =
            if (create) provider.createUserWithEmailAndPassword(email, password).await()
            else provider.signInWithEmailAndPassword(email, password).await()
        val uid = checkNotNull(account.user).uid
        if (create) {
            try {
                val db = FirebaseFirestore.getInstance()
                db.runTransaction { tx ->
                        val ref = db.document("handles/$name")
                        check(!tx.get(ref).exists())
                        tx.set(ref, mapOf("uid" to uid))
                        tx.set(
                            db.document("users/$uid"),
                            mapOf(
                                "username" to name,
                                "created" to
                                    com.google.firebase.firestore.FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    .await()
            } catch (e: Exception) {
                runCatching { account.user?.delete()?.await() }
                provider.signOut()
                throw e
            }
        }
        user.value = uid
    }

    suspend fun sync(uid: String) {
        if (uid == "guest") return
        val docs =
            FirebaseFirestore.getInstance()
                .collection("users/$uid/library")
                .limit(500)
                .get()
                .await()
        for (doc in docs) {
            val payload = doc.getString("payload") ?: continue
            val t = runCatching { json.decodeFromString<Title>(payload) }.getOrNull() ?: continue
            if (t.id != doc.id) continue
            val time = doc.getLong("updated") ?: continue
            if ((dao.get(uid, t.id)?.updated ?: 0) < time)
                dao.put(
                    Entry(
                        uid,
                        t.id,
                        payload,
                        doc.getBoolean("saved") == true,
                        doc.getBoolean("favorite") == true,
                        doc.getBoolean("watched") == true,
                        doc.getLong("progress") ?: 0,
                        time,
                    )
                )
        }
    }
}
