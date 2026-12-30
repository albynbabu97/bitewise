package site.albyn.bitewise;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import org.json.*;

public class Main extends Activity {
    static final String REPO = "albynbabu97/bitewise";
    WebView view;
    volatile boolean busy;

    public void onCreate(Bundle state) {
        super.onCreate(state);
        view = new WebView(this);
        setContentView(view);
        view.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                         i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.getSettings().setBlockNetworkLoads(true);
        view.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){return true;}
        });
        view.addJavascriptInterface(this,"Phone");
        view.loadUrl("file:///android_asset/index.html");
    }
    @JavascriptInterface public String version(){return BuildConfig.VERSION_NAME;}
    @JavascriptInterface public void share(String summary){
        runOnUiThread(()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
            .setType("text/plain").putExtra(Intent.EXTRA_TEXT,summary),"Share check-in")));
    }
    void note(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_LONG).show());}
    InputStream open(String url) throws IOException {
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent","Bitewise");
        return c.getInputStream();
    }
    @JavascriptInterface public synchronized void check(){
        if(busy){note("Already working on an update");return;}
        busy=true;
        note("Checking GitHub Releases…");
        new Thread(()->{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(
                    open("https://api.github.com/repos/"+REPO+"/releases/latest")))){
                StringBuilder json=new StringBuilder();
                String line;
                while((line=in.readLine())!=null)json.append(line);
                String tag=new JSONObject(json.toString()).getString("tag_name");
                if(!tag.matches("v1[.]0[.][0-9]+"))throw new IOException();
                int code=Integer.parseInt(tag.substring(5));
                if(code<=BuildConfig.VERSION_CODE)note("You're up to date");
                else runOnUiThread(()->{
                    if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this)
                        .setTitle("Bitewise "+tag).setMessage("Download and install this update?")
                        .setPositiveButton("Update",(d,w)->install(tag,code))
                        .setNegativeButton("Later",null).show();
                });
            }catch(Exception e){note("Could not find a release. Check your connection and try again.");}
            finally{busy=false;}
        }).start();
    }
    synchronized void install(String tag,int code){
        if(busy)return;
        if(!getPackageManager().canRequestPackageInstalls()){
            note("Allow installs from Bitewise, then check again");
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));
            return;
        }
        busy=true;
        note("Downloading update…");
        new Thread(()->{
            PackageInstaller pi=getPackageManager().getPackageInstaller();
            int id=-1;
            try(InputStream input=open("https://github.com/"+REPO+"/releases/download/"+tag+"/Bitewise.apk")){
                PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(getPackageName());
                id=pi.createSession(params);
                try(PackageInstaller.Session session=pi.openSession(id)){
                    try(OutputStream out=session.openWrite("base.apk",0,-1)){
                        byte[] buf=new byte[32768];
                        int n;
                        while((n=input.read(buf))!=-1)out.write(buf,0,n);
                        session.fsync(out);
                    }
                    Intent result=new Intent(this,Result.class).setAction("site.albyn.UPDATE").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    session.commit(PendingIntent.getActivity(this,code,result,PendingIntent.FLAG_UPDATE_CURRENT|0x02000000).getIntentSender());
                }
            }catch(Exception e){
                if(id>=0)pi.abandonSession(id);
                note("Update failed. Please try again.");
            }finally{busy=false;}
        }).start();
    }
}
