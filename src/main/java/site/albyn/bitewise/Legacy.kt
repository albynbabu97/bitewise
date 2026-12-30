package site.albyn.bitewise

import android.content.Context
import android.webkit.*
import kotlinx.coroutines.*
import org.json.JSONTokener
import kotlin.coroutines.resume

// Read only the former local file origin. No JS bridge, remote content or rendered UI.
@Suppress("SetJavaScriptEnabled")
suspend fun readLegacy(context:Context):Journal {
    val reader=WebView(context)
    try {
        reader.settings.apply{
            blockNetworkLoads=true
            allowFileAccess=false
            allowContentAccess=false
            domStorageEnabled=true
            javaScriptEnabled=true
        }
        val raw=withTimeout(15000){
            suspendCancellableCoroutine<String>{result->
                reader.webViewClient=object:WebViewClient(){
                    override fun onPageFinished(view:WebView,url:String){
                        if(url!="file:///android_asset/index.html")return
                        view.evaluateJavascript("JSON.stringify({value:localStorage.getItem('bitewise')})"){
                            if(result.isActive)result.resume(it)
                        }
                    }
                }
                reader.loadUrl("file:///android_asset/index.html")
            }
        }
        val obj=org.json.JSONObject(JSONTokener(raw).nextValue() as String)
        require(obj.has("value"))
        return if(obj.isNull("value")) Journal() else Journal.decode(obj.getString("value"))
    } finally { reader.destroy() }
}
