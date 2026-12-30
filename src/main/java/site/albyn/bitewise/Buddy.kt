package site.albyn.bitewise

import android.os.Bundle
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.content.Intent
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class Snapshot(val name:String,val month:YearMonth,val used:Int,val limit:Int,val streak:Int,val days:Int,val updated:Long){
    fun json()=JSONObject().put("name",name).put("month",month.toString()).put("used",used)
        .put("limit",limit).put("streak",streak).put("days",days).put("updated",updated)
    fun code()="Bitewise • "+json().toString()
    companion object{
        fun parse(raw:String):Snapshot{
            require(raw.length<=2048)
            val o=JSONObject(raw.substringAfter("Bitewise • "))
            return Snapshot(o.getString("name"),YearMonth.parse(o.getString("month")),o.getInt("used"),
                o.getInt("limit"),o.getInt("streak"),o.getInt("days"),o.getLong("updated")).also{
                require(it.name.length in 1..32 && it.name.none(Char::isISOControl) && it.limit in 1..12 &&
                    it.used in 0..1000000 && it.streak in 0..it.days && it.days in 0..100000)
            }
        }
    }
}
fun Journal.snapshot(name:String,today:LocalDate)=Snapshot(name.ifBlank{"Buddy"},YearMonth.from(today),
    entries(YearMonth.from(today)).size,limit(today.year),streak(today),days,System.currentTimeMillis())

private suspend fun call(host:String,route:String,body:JSONObject)=withContext(Dispatchers.IO){
    require(host.matches(Regex("https://[a-zA-Z0-9.-]+(:[0-9]{1,5})?")))
    val http=URL("$host/$route").openConnection() as HttpsURLConnection
    try{
        http.connectTimeout=9000;http.readTimeout=10000;http.instanceFollowRedirects=false
        http.requestMethod="POST";http.doOutput=true
        http.setRequestProperty("Content-Type","application/json")
        http.outputStream.use{it.write(body.toString().toByteArray())}
        if(http.responseCode==404)throw NoSuchElementException()
        require(http.responseCode==200)
        val result=StringBuilder()
        http.inputStream.bufferedReader().use{r->
            val buffer=CharArray(1024)
            while(true){
                val n=r.read(buffer)
                if(n<0)break
                result.append(buffer,0,n)
                require(result.length<=8192)
            }
        }
        JSONObject(result.toString())
    }finally{http.disconnect()}
}
class BuddyState(private val phone:android.content.Context){
    private val prefs=phone.getSharedPreferences("buddy",0)
    var nickname by mutableStateOf(prefs.getString("name","").orEmpty())
    var host by mutableStateOf(prefs.getString("host","").orEmpty())
    var token by mutableStateOf(prefs.getString("token","").orEmpty())
    var invite by mutableStateOf(prefs.getString("invite","").orEmpty())
    var peer by mutableStateOf(runCatching{Snapshot.parse(prefs.getString("peer","").orEmpty())}.getOrNull())
    var enabled by mutableStateOf(prefs.getBoolean("enabled",token.isNotBlank() || peer!=null))
        private set
    val showOnHome get()=enabled && peer!=null
    fun toggle(value:Boolean){
        enabled=value
        prefs.edit().putBoolean("enabled",value).apply()
    }
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    fun rename(value:String){
        nickname=value.trim()
        prefs.edit().putString("name",nickname).apply()
    }
    fun show(p:Snapshot?){
        peer=p
        prefs.edit().putString("peer",p?.code()).apply()
    }
    fun share(text:String){
        phone.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Share with your buddy"))
    }
    fun reset(){
        token="";invite="";host="";peer=null
        prefs.edit().clear().putBoolean("enabled",enabled).putString("name",nickname).apply()
        message="Disconnected"
    }
    suspend fun connect(server:String,code:String){
        if(busy)return
        busy=true
        try{
            val response=call(server,if(code.isEmpty())"create" else "join",JSONObject().put("invite",code))
            host=server;invite=response.optString("invite");token=response.getString("token")
            prefs.edit().putString("host",host).putString("token",token).putString("invite",invite).remove("peer").apply()
            peer=null;message="Connected"
        }catch(e:Exception){message=if(e is NoSuchElementException)"Invite expired or already used." else "Check the HTTPS server address and connection."}
        finally{busy=false}
    }
    suspend fun sync(snapshot:Snapshot,leave:Boolean=false){
        if(!enabled||busy||token.isBlank())return
        busy=true
        try{
            val reply=call(host,if(leave)"leave" else "sync",snapshot.json().put("token",token))
            if(leave){reset();return}
            if(!enabled||token.isBlank())return
            if(reply.optBoolean("paired")){
                invite=""
                prefs.edit().remove("invite").apply()
                reply.optJSONObject("peer")?.let{show(Snapshot.parse(it.toString()))}
                message=if(peer==null)"Waiting for their first check-in summary" else "Connected"
            }else message="Waiting for your buddy"
        }catch(e:CancellationException){throw e}
        catch(e:NoSuchElementException){if(enabled){reset();message="Pairing expired or ended."}}
        catch(e:Exception){message="Server unavailable. Showing the last saved summary."}
        finally{busy=false}
    }
}

@Composable fun BuddyCard(b:BuddyState,open:(()->Unit)?=null){
    val p=b.peer
    Tile{
        Line{Heading("My buddy");if(open!=null)TextButton(onClick=open){Text(if(p==null)"Connect ›" else "View details ›")}}
        if(p==null)Hint(if(b.token.isBlank())"Invite a friend to grow your trees together." else b.message)
        else {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Box(Modifier.size(40.dp).background(Color(0xffe4defa),CircleShape),contentAlignment=Alignment.Center){
                    Text(p.name.take(1).uppercase(),color=pine)
                }
                Column(Modifier.weight(1f)){
                    Bold(p.name)
                    Hint("${p.used} of ${p.limit} used · ${p.month.format(monthFormat)}")
                }
                Bold("🔥 ${p.streak}")
            }
            Hint("Updated "+java.text.DateFormat.getDateTimeInstance(2,3).format(java.util.Date(p.updated)))
            if(open==null){
                Tree(p.days,true,Modifier.fillMaxWidth().height(132.dp))
                Bold("${stages[stage(p.days)].second} · Level ${p.days/5+1}")
                Action("Send encouragement"){b.share("Hey ${p.name}, let's keep our Bitewise pact going! 🌱")}
            }
        }
    }
}
@Composable fun Profile(b:BuddyState){
    var draft by rememberSaveable(b.nickname){mutableStateOf(b.nickname)}
    Tile{
        OutlinedTextField(draft,{if(it.length<=32)draft=it},label={Text("Your nickname")},singleLine=true,modifier=Modifier.fillMaxWidth())
        if(draft!=b.nickname)TextButton(onClick={b.rename(draft)}){Text("Save name")}
    }
}
@Composable fun BuddyPage(b:BuddyState,j:Journal,today:LocalDate){
    val scope=rememberCoroutineScope()
    var pasted by remember{mutableStateOf("")}
    var server by remember{mutableStateOf("")}
    var code by remember{mutableStateOf("")}
    var ending by remember{mutableStateOf(false)}
    val mine=j.snapshot(b.nickname,today)
    BuddyCard(b)
    Profile(b)
    Tile{
        Bold("Your shared summary")
        Hint("${mine.name} · ${mine.month} · ${mine.used}/${mine.limit} treats · ${mine.streak} day streak · ${mine.days} check-ins")
        Hint("Meal names, costs and individual dates stay on your phone.")
        Action("Share summary code"){b.share(j.snapshot(b.nickname,today).code())}
        if(b.token.isBlank()){
            OutlinedTextField(pasted,{pasted=it.take(2048)},label={Text("Paste buddy’s summary code")},maxLines=3)
            val preview=runCatching{Snapshot.parse(pasted)}.getOrNull()
            if(preview!=null)Action("Show ${preview.name} on Home"){b.show(preview);pasted=""}
            else if(pasted.isNotBlank())Hint("Paste the complete Bitewise summary.")
            if(b.peer!=null)TextButton(onClick={b.show(null)}){Text("Remove saved summary")}
        }
    }
    Tile{
        Heading("Automatic sync")
        if(b.token.isBlank()){
            Hint("Optional • Requires a Bitewise server you trust. Creating or joining shares the summary above with that server and your paired friend while the app is open. A pairing replaces your saved buddy.")
            OutlinedTextField(server,{server=it.trim().trimEnd('/')},label={Text("HTTPS server address")},singleLine=true)
            OutlinedTextField(code,{code=it.trim()},label={Text("Invite code if joining")},singleLine=true)
            Action(if(code.isBlank())"Create private invite" else "Join buddy",!b.busy&&server.startsWith("https://")){
                scope.launch{b.connect(server,code)}
            }
        }else{
            Hint(b.host)
            if(b.invite.isNotBlank()){
                Hint("Only share this single-use code privately. It expires in 24 hours.")
                Action("Share invite"){b.share("Bitewise buddy invite\nServer: ${b.host}\nInvite code: ${b.invite}")}
            }
            TextButton(onClick={ending=true},enabled=!b.busy){Text("Disconnect")}
        }
        if(b.message.isNotBlank())Hint(b.message)
    }
    if(ending)AlertDialog(onDismissRequest={ending=false},title={Text("Disconnect buddies?")},
        text={Text("Disconnect removes both shared summaries from the server. Forget locally stops syncing only on this phone. Your journals are unchanged.")},
        confirmButton={TextButton(onClick={ending=false;scope.launch{b.sync(mine,true)}}){Text("Disconnect both")}},
        dismissButton={TextButton(onClick={ending=false;b.reset()}){Text("Forget locally")}})
}
