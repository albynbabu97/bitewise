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
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        boolean dark = (getResources().getConfiguration().uiMode & 48) == 32;
        int paper = android.graphics.Color.parseColor(dark ? "#0c1c18" : "#f6f6ee");
        root.setBackgroundColor(paper);
        view.setBackgroundColor(paper);
        root.addView(view);
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                      | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : light, light);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout()
                    | android.view.WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return android.view.WindowInsets.CONSUMED;
            });
            root.requestApplyInsets();
        } else {
            getWindow().setStatusBarColor(paper);
            getWindow().setNavigationBarColor(paper);
            getWindow().getDecorView().setSystemUiVisibility(dark ? 0 :
                android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::navigateBack);
        }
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
    @Override public void onBackPressed(){ navigateBack(); }
    private void navigateBack(){
        view.evaluateJavascript("window.goBack && window.goBack()", handled -> {
            if (!"true".equals(handled)) finish();
        });
    }
    @JavascriptInterface public String version(){return BuildConfig.VERSION_NAME;}
    @JavascriptInterface public void shareCard(String image){
        try {
            if(image.length()>4000000 || !image.startsWith("data:image/png;base64,"))throw new IOException();
            File folder=new File(getCacheDir(),"cards");
            folder.mkdirs();
            File[] old=folder.listFiles();
            if(old!=null)for(File f:old)
                if(f.lastModified()<System.currentTimeMillis()-86400000L) f.delete();
            File file=File.createTempFile("Bitewise-", ".png",folder);
            try(FileOutputStream out=new FileOutputStream(file)){
                out.write(android.util.Base64.decode(image.substring(22),android.util.Base64.DEFAULT));
            }
            Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".cards",file);
            Intent send=new Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("Bitewise",uri));
            runOnUiThread(()->{
                try {startActivity(Intent.createChooser(send,"Share progress card"));}
                catch(ActivityNotFoundException e){note("No image sharing app available");}
            });
        }catch(Exception e){note("Couldn't create the card. Please try again.");}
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
