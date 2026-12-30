package site.albyn.bitewise;

import android.app.*;
import android.content.*;

import android.net.Uri;
import android.os.Bundle;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import java.util.Arrays;
import androidx.lifecycle.Lifecycle;


import android.widget.Toast;
import java.io.*;
import java.net.*;
import org.json.*;

public abstract class PhoneActivity extends androidx.activity.ComponentActivity {
    static final String REPO = "albynbabu97/bitewise";

    static volatile boolean busy;
    static volatile String status="Ready to check";
    static volatile long received,total;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(!busy){
            File[] stale=new File(getCacheDir(),"updates").listFiles();
            if(stale!=null)for(File old:stale)old.delete();
        }
    }
    public void shareCard(android.graphics.Bitmap image){
        new Thread(()->{
        try {
            File folder=new File(getCacheDir(),"cards");
            folder.mkdirs();
            File[] old=folder.listFiles();
            if(old!=null)for(File f:old)
                if(f.lastModified()<System.currentTimeMillis()-86400000L) f.delete();
            File file=File.createTempFile("Bitewise-", ".png",folder);
            try(FileOutputStream out=new FileOutputStream(file)){
                image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);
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
        }).start();
    }
    void note(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_LONG).show());}
    InputStream open(String url) throws IOException {
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent","Bitewise");
        return c.getInputStream();
    }
    public synchronized void check(){
        if(busy){note("Already working on an update");return;}
        busy=true;
        received=total=0; status="Checking GitHub Releases…";
        new Thread(()->{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(
                    open("https://api.github.com/repos/"+REPO+"/releases/latest")))){
                StringBuilder json=new StringBuilder();
                String line;
                while((line=in.readLine())!=null)json.append(line);
                JSONObject release=new JSONObject(json.toString());
                String tag=release.getString("tag_name");
                if(!tag.matches("v1[.]0[.][0-9]+"))throw new IOException();
                int code=Integer.parseInt(tag.substring(5));
                if(code<=BuildConfig.VERSION_CODE)status="You're up to date";
                else {
                    JSONArray assets=release.getJSONArray("assets");
                    JSONObject apk=null;
                    for(int i=0;i<assets.length();i++){
                        JSONObject a=assets.getJSONObject(i);
                        if("Bitewise.apk".equals(a.getString("name"))) apk=a;
                    }
                    if(apk==null)throw new IOException();
                    long size=apk.getLong("size");
                    String digest=apk.optString("digest","");
                    if(size<=0 || !digest.matches("sha256:[0-9a-fA-F]{64}")){
                        status="Missing release verification data. Download stopped.";
                        return;
                    }
                    status=tag+" available";
                runOnUiThread(()->{
                    if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this)
                        .setTitle("Bitewise "+tag).setMessage("Bitewise will verify the download and open Android’s installer. You’ll confirm the update there.")
                        .setPositiveButton("Download and install",(d,w)->download(tag,code,size,digest))
                        .setNegativeButton("Later",null).show();
                });
                }
            }catch(Exception e){status="Could not check GitHub Releases. Try again later.";}
            finally{busy=false;}
        }).start();
    }
    private static final int ALLOW_SOURCE=601, INSTALL=602;
    private static volatile File ready;
    private static volatile boolean launchOnResume;
    private static volatile boolean externalPrompt;

    static void verifyArchive(PackageInfo installed,PackageInfo candidate,int expected){
        if(candidate==null || !installed.packageName.equals(candidate.packageName)
                || candidate.versionCode!=expected || expected<=installed.versionCode
                || installed.signatures==null || installed.signatures.length==0
                || !Arrays.equals(installed.signatures,candidate.signatures))
            throw new SecurityException("Unexpected update identity");
    }

    static void copyVerified(InputStream input,OutputStream out,long size,String digest) throws Exception {
        byte[] buf=new byte[32768];
        java.security.MessageDigest hash=java.security.MessageDigest.getInstance("SHA-256");
        long count=0;
        int n;
        while((n=input.read(buf))!=-1){
            if(count+n>size)throw new SecurityException("Unexpected download size");
            out.write(buf,0,n);
            hash.update(buf,0,n);
            count+=n;
            received=count;
        }
        status="Checking download integrity…";
        StringBuilder actual=new StringBuilder("sha256:");
        for(byte b:hash.digest())actual.append(String.format("%02x",b&255));
        if(count!=size || !digest.equalsIgnoreCase(actual.toString()))
            throw new SecurityException("Invalid update");
    }

    private void download(String tag,int code,long size,String digest){
        if(busy)return;
        busy=true;
        received=0;total=size;status="Downloading "+tag;
        new Thread(()->{
            File file=null;
            try{
                File dir=new File(getCacheDir(),"updates");
                dir.mkdirs();
                File[] stale=dir.listFiles();
                if(stale!=null)for(File old:stale)old.delete();
                file=File.createTempFile("Bitewise-", ".apk",dir);
                try(InputStream in=open("https://github.com/"+REPO+"/releases/download/"+tag+"/Bitewise.apk");
                    OutputStream out=new FileOutputStream(file)){
                    copyVerified(in,out,size,digest);
                }
                status="Verifying Bitewise signature…";
                PackageManager pm=getPackageManager();
                verifyArchive(pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNATURES),
                    pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNATURES),code);
                ready=file;
                status="Verified. Waiting for Android…";
                launchOnResume=true;
                runOnUiThread(this::continueUpdate);
            }catch(Exception e){
                if(file!=null)file.delete();
                finishUpdate(e instanceof SecurityException?"Verification failed. Update stopped.":"Download failed. Please try again.");
            }
        }).start();
    }

    @Override protected void onPostResume(){
        super.onPostResume();
        getWindow().getDecorView().post(this::continueUpdate);
    }

    private void continueUpdate(){
        if(!launchOnResume || externalPrompt || ready==null || isFinishing() || isDestroyed())return;
        if(!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED))return;
        launchOnResume=false;
        try{
            if(!ready.isFile()){finishUpdate("Download expired. Check again.");return;}
            externalPrompt=true;
            if(!getPackageManager().canRequestPackageInstalls()){
                status="Waiting for permission to install from Bitewise…";
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+getPackageName())),ALLOW_SOURCE);
                return;
            }
            Uri apk=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".cards",ready);
            Intent intent=new Intent(Intent.ACTION_INSTALL_PACKAGE)
                .setDataAndType(apk,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(Intent.EXTRA_RETURN_RESULT,true);
            status="Confirm the update in Android";
            startActivityForResult(intent,INSTALL);
        }catch(RuntimeException e){finishUpdate("Could not open Android’s installer.");}
    }

    private void finishUpdate(String message){
        File file=ready;
        ready=null;launchOnResume=false;externalPrompt=false;
        if(file!=null)file.delete();
        status=message;
        busy=false;
    }

    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request==ALLOW_SOURCE){
            externalPrompt=false;
            if(ready!=null && getPackageManager().canRequestPackageInstalls()){
                launchOnResume=true;
                continueUpdate();
            }else finishUpdate("Update cancelled. Check again when ready.");
        }else if(request==INSTALL){
            finishUpdate(result==RESULT_OK?"Update installed":"Installation cancelled or blocked.");
        }
    }
}
