package com.touchless.studio.newappa2613e;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

final class AppUpdate {
    static final String API="https://api.github.com/repos/Stastyle/AdSprout/releases/latest";
    static int build(String tag) throws IOException {
        if(!tag.matches("v[0-9]+(?:\\.[0-9]+)*-b[0-9]+")) throw new IOException("Unknown release tag");
        return Integer.parseInt(tag.substring(tag.lastIndexOf('b')+1));
    }
    static void message(MainActivity a,String msg){
        a.runOnUiThread(()->{if(!a.isDestroyed()&&!a.isFinishing())new AlertDialog.Builder(a).setTitle("App update").setMessage(msg).setPositiveButton("OK",null).show();});
    }
    static void check(MainActivity a){
        Toast.makeText(a,"Checking GitHub Releases…",Toast.LENGTH_SHORT).show();
        new Thread(()->{try{
            HttpsURLConnection c=(HttpsURLConnection)new URL(API).openConnection();
            c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","AdSprout Android");
            JSONObject release;
            try(Scanner s=new Scanner(c.getInputStream(),"UTF-8")){release=new JSONObject(s.useDelimiter("\\A").next());}finally{c.disconnect();}
            String tag=release.getString("tag_name");int newest=build(tag),installed=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionCode;
            if(newest<=installed){message(a,"Installed build "+installed+" • latest published build "+newest+". You're up to date.");return;}
            JSONArray assets=release.getJSONArray("assets");
            for(int i=0;i<assets.length();i++){
                JSONObject item=assets.getJSONObject(i);String url=item.getString("browser_download_url"),digest=item.optString("digest");
                if(!url.toLowerCase(Locale.ROOT).startsWith("https://github.com/stastyle/adsprout/releases/download/"+tag.toLowerCase(Locale.ROOT)+"/") || !url.endsWith(".apk") || !digest.matches("sha256:[a-f0-9]{64}"))continue;
                a.runOnUiThread(()->{if(!a.isDestroyed()&&!a.isFinishing())new AlertDialog.Builder(a).setTitle("Update to build "+newest+"?").setMessage("Installed build "+installed+". Android will ask you to confirm installation.").setNegativeButton("Cancel",null).setPositiveButton("Update",(d,w)->download(a,url,digest)).show();});return;
            }
            throw new IOException("No signed APK with a published checksum");
        }catch(Exception e){message(a,"Update check failed • "+e.getMessage());}},"release-check").start();
    }
    static void download(MainActivity a,String url,String digest){
        if(!a.getPackageManager().canRequestPackageInstalls()){
            a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
            Toast.makeText(a,"Allow installs, then check for updates again",Toast.LENGTH_LONG).show();return;
        }
        Toast.makeText(a,"Downloading update…",Toast.LENGTH_SHORT).show();
        new Thread(()->{android.content.pm.PackageInstaller installer=a.getPackageManager().getPackageInstaller();int id=-1;
            try{
                android.content.pm.PackageInstaller.SessionParams p=new android.content.pm.PackageInstaller.SessionParams(1);p.setAppPackageName(a.getPackageName());
                id=installer.createSession(p);
                try(android.content.pm.PackageInstaller.Session session=installer.openSession(id)){
                    HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);
                    MessageDigest md=MessageDigest.getInstance("SHA-256");
                    try(InputStream in=c.getInputStream();OutputStream out=session.openWrite("base.apk",0,-1)){
                        byte[] b=new byte[16384];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>64000000)throw new IOException("APK too large");md.update(b,0,n);out.write(b,0,n);}session.fsync(out);
                    }finally{c.disconnect();}
                    StringBuilder actual=new StringBuilder("sha256:");for(byte b:md.digest())actual.append(String.format(Locale.ROOT,"%02x",b));
                    if(!actual.toString().equals(digest))throw new IOException("Checksum mismatch");
                    Intent intent=new Intent(a,UpdateResult.class);
                    PendingIntent result=PendingIntent.getBroadcast(a,id,intent,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
                    session.commit(result.getIntentSender());
                }
            }catch(Exception e){if(id>=0)installer.abandonSession(id);message(a,"Update failed • "+e.getMessage());}
        },"apk-update").start();
    }
}