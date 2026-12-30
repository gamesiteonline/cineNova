package gamesiteonline.cineNova

import android.graphics.*
import android.util.Base64
import android.content.Context
import android.net.Uri
import cine.*
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.*
import java.io.ByteArrayOutputStream

object Cloud {
    private const val base = "https://kwpacbsadzicaygtrdga.supabase.co"
    private const val key = "sb_publishable_aY4yr3Wqnw0i65lxgGIrJQ_O-cLxmkP"
    private val http = OkHttpClient.Builder().followRedirects(false).build()
    @Volatile var token = ""
    suspend fun call(path:String, body:JSONObject?=null, method:String=if(body==null)"GET" else "POST", bearer:String=token):String = withContext(Dispatchers.IO) {
        val req=Request.Builder().url(base+path).header("apikey",key)
        if(bearer.isNotEmpty()) req.header("Authorization","Bearer "+bearer)
        req.method(method,body?.toString()?.toRequestBody("application/json".toMediaType()))
        http.newCall(req.build()).execute().use {
            check(it.isSuccessful) { "HTTP "+it.code }
            it.body.string()
        }
    }
    suspend fun films(all:Boolean=false):JSONArray = JSONArray(call("/rest/v1/films?select=*&order=id"+(if(all)"" else "&visible=eq.true"),bearer=if(all)token else ""))
    suspend fun page(path:String):Page {
        val q=Uri.parse("https://local/"+path).getQueryParameter("q").orEmpty()
        val rows=films()
        return Page((0 until rows.length()).map {
            json.decodeFromString<Title>(rows.getJSONObject(it).getJSONObject("info").toString())
        }.filter { it.matches(q) })
    }
    suspend fun session(t:Title,quality:Int?):Session {
        val rows=films()
        val row=(0 until rows.length()).map{rows.getJSONObject(it)}.first{it.getString("id")==t.id}
        val url=row.getString("media")
        require(url.startsWith("https://archive.org/download/") && (quality==null || quality==row.getInt("quality")))
        return Session(t.id,url,"mp4",System.currentTimeMillis()+3600000,row.getLong("size_bytes"),row.getString("digest"),Long.MAX_VALUE,quality)
    }
    suspend fun picture(ctx:Context,uri:Uri):String=withContext(Dispatchers.IO) {
        val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,opts) }
        require(opts.outWidth>0 && opts.outHeight>0)
        while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize.coerceAtLeast(1)>1024) opts.inSampleSize=opts.inSampleSize.coerceAtLeast(1)*2
        opts.inJustDecodeBounds=false
        val src=ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,opts)!! }
        val thumb=android.media.ThumbnailUtils.extractThumbnail(src,256,256)
        val out=ByteArrayOutputStream()
        check(thumb.compress(Bitmap.CompressFormat.JPEG,80,out) && out.size()<67000)
        Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)
    }
}
