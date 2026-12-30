package site.albyn.bitewise;

import android.app.*;
import android.content.*;

import android.net.Uri;
import android.os.Bundle;


import android.widget.Toast;
import java.io.*;
import java.net.*;
import org.json.*;

public abstract class PhoneActivity extends androidx.activity.ComponentActivity {
    static final String REPO = "albynbabu97/bitewise";

    static volatile boolean busy;
    static volatile String status="Ready to check";
    static volatile long received,total;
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
                        .setTitle("Bitewise "+tag).setMessage("Save the verified APK, then open it from Files. Keep Play Protect enabled and stop if Android blocks it.")
                        .setPositiveButton("Choose location",(d,w)->choose(tag,size,digest))
                        .setNegativeButton("Later",null).show();
                });
                }
            }catch(Exception e){status="Could not check GitHub Releases. Try again later.";}
            finally{busy=false;}
        }).start();
    }
    private void choose(String tag,long size,String digest){
        getPreferences(MODE_PRIVATE).edit().putString("tag",tag).putLong("size",size)
            .putString("digest",digest).apply();
        Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/vnd.android.package-archive")
            .putExtra(Intent.EXTRA_TITLE,"Bitewise-"+tag+".apk");
        try{startActivityForResult(save,42);}
        catch(ActivityNotFoundException e){status="No system file picker available";}
    }
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request!=42)return;
        if(result!=RESULT_OK||intent==null||intent.getData()==null){
            status="Download cancelled";return;
        }
        Uri destination=intent.getData();
        SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        String tag=prefs.getString("tag","");
        long size=prefs.getLong("size",0);
        String digest=prefs.getString("digest","");
        busy=true;
        received=0;total=size;status="Downloading "+tag;
        new Thread(()->{
            File temp=null;
            try(InputStream input=open("https://github.com/"+REPO+"/releases/download/"+tag+"/Bitewise.apk")){
                temp=File.createTempFile("update-", ".tmp",getCacheDir());
                try(OutputStream out=new FileOutputStream(temp)){
                        byte[] buf=new byte[32768];
                        int n;
                        java.security.MessageDigest hash=java.security.MessageDigest.getInstance("SHA-256");
                        while((n=input.read(buf))!=-1){
                            if(received+n>size)throw new SecurityException();
                            out.write(buf,0,n);
                            hash.update(buf,0,n);
                            received+=n;
                        }
                        status="Checking download integrity…";
                        StringBuilder actual=new StringBuilder("sha256:");
                        for(byte b:hash.digest())actual.append(String.format("%02x",b&255));
                        if(received!=size || !digest.equalsIgnoreCase(actual.toString()))
                            throw new SecurityException();
                }
                status="Saving verified download…";
                try(InputStream from=new FileInputStream(temp);
                    OutputStream to=getContentResolver().openOutputStream(destination,"wt")){
                    if(to==null)throw new IOException();
                    byte[] buffer=new byte[32768];
                    int n;
                    while((n=from.read(buffer))!=-1)to.write(buffer,0,n);
                }
                status="Saved "+tag+". Open the APK in Files. Stop if Play Protect blocks it.";
            }catch(Exception e){
                status=e instanceof SecurityException?"Verification or file access failed. Do not open the file.":"Download failed. Delete the incomplete file and try again.";
            }finally{
                if(temp!=null)temp.delete();
                busy=false;
            }
        }).start();
    }
}
