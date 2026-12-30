package gamesiteonline.cineNova

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.*
import org.json.*

@Composable fun Portrait(value:String) {
    if(value.isNotBlank()) AsyncImage(remember(value){runCatching{Base64.decode(value,0)}.getOrNull()},l("Profile photo","Picha ya wasifu"),Modifier.size(64.dp).clip(CircleShape))
}

@Composable fun Community(owner:String) {
    val vm=LocalModel.current
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val guest=owner=="guest"
    var email by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf("") }
    val initial=LocalSettings.current["display.$owner"].orEmpty()
    var name by remember { mutableStateOf(initial) }
    var photo by remember { mutableStateOf("") }
    var publicRows by remember { mutableStateOf(JSONArray()) }
    var catalog by remember { mutableStateOf(JSONArray()) }
    var admin by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    var directory by remember { mutableStateOf(false) }
    val failed=l("Could not complete that request. Check your connection or sign in again.","Imeshindikana. Angalia mtandao au ingia tena.")
    val verified=l("Check your email to confirm, then sign in.","Thibitisha barua pepe kisha ingia.")
    val saved=l("Saved","Imehifadhiwa")
    fun runTask(block:suspend ()->Unit) {
        if(busy)return
        busy=true
        scope.launch { try { info=""; block() } catch(e:CancellationException){throw e} catch(e:Exception){info=failed} finally{busy=false} }
    }
    suspend fun listPeople(index:Int) {
        val rows=JSONArray(Cloud.call("/rest/v1/profiles?select=id,display_name,avatar&order=updated_at.desc,id.asc&limit=13&offset="+(index*12),bearer=""))
        page=index
        publicRows=rows
    }
    suspend fun refresh(){
        if(directory) listPeople(0)
        if(!guest){
            val me=JSONArray(Cloud.call("/rest/v1/profiles?id=eq.$owner")).optJSONObject(0)
            if(me!=null){ name=me.getString("display_name"); photo=if(me.isNull("avatar"))"" else me.getString("avatar") }
            admin=Cloud.call("/rest/v1/rpc/cinema_admin",JSONObject()).trim()=="true"
            if(admin)catalog=Cloud.films(true)
        }
    }
    LaunchedEffect(owner){runTask { refresh() }}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)runTask { photo=Cloud.picture(ctx,uri) }}
    GlassPanel(Modifier.fillMaxWidth().padding(8.dp)) {
        Text(if(guest) l("Guest","Mgeni") else if(admin) l("Administrator","Msimamizi") else l("My profile","Wasifu wangu"),style=MaterialTheme.typography.titleLarge)
        Portrait(photo)
        if(!guest){
            Text(l("Your saved name and photo are public.","Jina na picha unazohifadhi huonekana kwa wote."))
            TextButton({picker.launch("image/*")},enabled=!busy){Text(l("Choose photo","Chagua picha"))}
            if(photo.isNotEmpty()) TextButton({photo=""}){Text(l("Remove photo","Ondoa picha"))}
        }
        OutlinedTextField(name,{name=it.take(48)},Modifier.fillMaxWidth(),label={Text(l("Display name","Jina"))},singleLine=true)
        Row {
            TextButton({runTask {
                val display=name.trim()
                if(!guest){
                    val obj=JSONObject().put("display_name",display).put("avatar",if(photo.isBlank()) JSONObject.NULL else photo)
                    val exists=JSONArray(Cloud.call("/rest/v1/profiles?select=id&id=eq.$owner")).length()>0
                    if(exists) Cloud.call("/rest/v1/profiles?id=eq.$owner",obj,"PATCH")
                    else Cloud.call("/rest/v1/profiles",obj.put("id",owner))
                    refresh()
                }
                vm.set("display.$owner",display); info=saved
            }}, enabled=!busy && name.isNotBlank()){Text(l("Save","Hifadhi"))}
            if(guest) TextButton({show=!show}){Text(l("Sign in or register","Ingia au jisajili"))}
            else TextButton({
                vm.action {
                    val old=AccountSession.clear(vm.data)
                    vm.logout()
                    runCatching { Cloud.call("/auth/v1/logout?scope=local",JSONObject(),bearer=old) }
                }
            }){Text(l("Sign out","Ondoka"))}
        }
        if(guest && show){
            OutlinedTextField(email,{email=it.trim()},label={Text("Email")},singleLine=true)
            OutlinedTextField(pass,{pass=it},label={Text(l("Password","Nenosiri"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
            Row {
                listOf(false,true).forEach { create ->
                    TextButton({runTask {
                        val response=JSONObject(Cloud.call(if(create)"/auth/v1/signup" else "/auth/v1/token?grant_type=password",JSONObject().put("email",email).put("password",pass),bearer=""))
                        pass=""
                        if(response.has("access_token")){
                            val user=response.getJSONObject("user")
                            check(!user.isNull("email_confirmed_at"))
                            AccountSession.accept(vm.data,response)
                        } else info=verified
                    }},enabled=!busy && email.contains("@") && pass.length>=6){Text(if(create)l("Register","Jisajili") else l("Sign in","Ingia"))}
                }
            }
        }
            if(guest && show) {
                TextButton({runTask {
                    Cloud.call("/auth/v1/otp",JSONObject().put("email",email).put("create_user",true),bearer="")
                    sent=true
                }},enabled=!busy && email.contains("@")){Text(l("Email me a sign-in link","Nitumie kiungo cha kuingia"))}
                if(sent) Text(l("In your email, long-press the sign-in link and copy it without opening it. Paste it below. Never share it.","Bonyeza na ushikilie kiungo kwenye barua pepe. Nakili bila kukifungua, kisha bandika hapa. Usikishiriki."))
                OutlinedTextField(link,{link=it.trim().take(4096)},label={Text(l("Paste sign-in link","Bandika kiungo"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                if(link.isNotBlank()) Button({runTask {
                    val result=Cloud.emailLink(email,link)
                    link=""
                    AccountSession.accept(vm.data,result)
                }},enabled=!busy && email.contains("@")){Text(l("Verify and sign in","Thibitisha na ingia"))}
            }
            if(!guest){
                var changing by remember { mutableStateOf(false) }
                var confirm by remember { mutableStateOf("") }
                TextButton({changing=!changing;pass="";confirm=""}){Text(l("Set password","Weka nenosiri"))}
                if(changing){
                    OutlinedTextField(pass,{pass=it},label={Text(l("New password","Nenosiri jipya"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                    OutlinedTextField(confirm,{confirm=it},label={Text(l("Confirm password","Rudia nenosiri"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
                    Button({runTask {
                        Cloud.call("/auth/v1/user",JSONObject().put("password",pass),"PUT")
                        pass="";confirm="";changing=false;info=saved
                    }},enabled=!busy && pass.length>=8 && pass==confirm){Text(l("Save password","Hifadhi nenosiri"))}
                }
            }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(info.isNotEmpty()) Text(info)
        TextButton({directory=!directory;if(directory)runTask{listPeople(0)}}){Text(l("Community profiles","Wasifu wa jamii"))}
        if(directory && publicRows.length()==0 && !busy) Text(l("No public profiles yet.","Bado hakuna wasifu wa umma."))
        if(directory) for(i in 0 until minOf(12,publicRows.length())){
            val row=publicRows.getJSONObject(i)
            Row(verticalAlignment=Alignment.CenterVertically){
                if(!row.isNull("avatar"))Portrait(row.getString("avatar"))
                Text(row.getString("display_name"),Modifier.weight(1f).padding(8.dp))
            }
        }
        if(directory) Row {
            if(page>0) TextButton({runTask{listPeople(page-1)}},enabled=!busy){Text(l("Previous","Nyuma"))}
            if(publicRows.length()>12) TextButton({runTask{listPeople(page+1)}},enabled=!busy){Text(l("Next","Mbele"))}
        }
        if(admin){
            Text(l("Catalogue visibility","Mwonekano wa filamu"))
            for(i in 0 until catalog.length()){
                val film=catalog.getJSONObject(i)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(film.getJSONObject("info").getString("title"),Modifier.weight(1f))
                    Switch(film.getBoolean("visible"),{value->runTask{
                        Cloud.call("/rest/v1/films?id=eq."+film.getString("id"),JSONObject().put("visible",value),"PATCH")
                        catalog=Cloud.films(true);vm.refresh()
                    }},enabled=!busy)
                }
            }
        }
    }
}
