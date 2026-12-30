package gamesiteonline.cineNova

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

object AccountSession {
    private val lock=Mutex()
    private const val alias="CineNova.refresh.v1"
    private fun prefs(c:Context)=c.getSharedPreferences("session",Context.MODE_PRIVATE)
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    private fun save(data:Data,response:JSONObject) {
        val user=response.getJSONObject("user")
        check(!user.isNull("email_confirmed_at"))
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val bytes=cipher.iv+cipher.doFinal(response.getString("refresh_token").toByteArray())
        check(prefs(data.context).edit().putString("refresh",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())
        Cloud.token=response.getString("access_token")
        data.user.value=user.getString("id")
    }
    suspend fun accept(data:Data,response:JSONObject)=withContext(Dispatchers.IO){ lock.withLock { save(data,response) } }
    suspend fun renew(data:Data)=withContext(Dispatchers.IO){
        lock.withLock {
            val stored=prefs(data.context).getString("refresh",null) ?: return@withLock
            val bytes=Base64.decode(stored,Base64.NO_WRAP)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
            val refresh=String(cipher.doFinal(bytes,12,bytes.size-12))
            val result=Cloud.call("/auth/v1/token?grant_type=refresh_token",JSONObject().put("refresh_token",refresh),bearer="")
            save(data,JSONObject(result))
        }
    }
    suspend fun clear(data:Data)=withContext(Dispatchers.IO){
        lock.withLock {
            check(prefs(data.context).edit().clear().commit())
            val old=Cloud.token
            Cloud.token=""
            old
        }
    }
}
