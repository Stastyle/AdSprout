package com.touchless.studio.newappa2613e;

import android.content.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

final class ExtraLists {
    static final String[] NAMES = {"SELO • ads, trackers and malware", "DataBroker • may block entire companies", "TikTok trackers", "TikTok trackers • extended, more aggressive"};
    static final String[] URLS = {"https://raw.githubusercontent.com/seloc0des/SELO-Block-List/main/seloblocklist.txt",
        "https://raw.githubusercontent.com/seloc0des/databrokerblocklist/main/lists/databroker.txt",
        "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/native.tiktok.txt",
        "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/native.tiktok.extended.txt"};
    static final ExecutorService worker = Executors.newSingleThreadExecutor();
    static final Set<String> busy = Collections.synchronizedSet(new HashSet<String>());
    static final Pattern HOST = Pattern.compile("(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");
    static class Data {
        final Set<String> names = new HashSet<>(), suffix = new HashSet<>();
    }
    static List<String> urls(Context c) {
        List<String> urls = new ArrayList<>(Arrays.asList(URLS));
        urls.addAll(new TreeSet<>(Rules.custom(c,"extra.custom")));
        return urls;
    }
    static File cache(Context c,String url) throws IOException {
        return new File(c.getFilesDir(),"extra-"+UUID.nameUUIDFromBytes(url.getBytes("UTF-8")));
    }
    static URL secure(String raw) throws Exception {
        URI uri = new URI(raw);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null || uri.getFragment()!=null)
            throw new IOException("Enter a direct HTTPS URL");
        return uri.toURL();
    }
    static void add(Data d,String token,boolean suffix) {
        String host=token.toLowerCase(Locale.ROOT);
        if(host.endsWith(".")) host=host.substring(0,host.length()-1);
        if(!HOST.matcher(host).matches() || host.equals("localhost.localdomain") || host.endsWith(".localhost") || host.endsWith(".local")) return;
        d.names.add(host);
        if(suffix) d.suffix.add(host);
    }
    static Data parse(BufferedReader reader) throws IOException {
        Data d=new Data();
        String line;
        while((line=reader.readLine())!=null) {
            line=line.replace("\uFEFF","").trim();
            if(line.length()>16384) throw new IOException("Oversized line");
            if(line.startsWith("@@")) throw new IOException("List contains unsupported exceptions");
            if(line.isEmpty() || line.startsWith("!") || line.startsWith("#") || line.startsWith("[")) continue;
            if(line.startsWith("<")) throw new IOException("Received markup");
            line=line.replaceFirst("\\s+#.*$","").trim();
            if(line.startsWith("||") && line.endsWith("^")) add(d,line.substring(2,line.length()-1),true);
            else {
                String[] fields=line.split("\\s+");
                if(fields.length==1) add(d,fields[0],false);
                else if(Arrays.asList("0.0.0.0","127.0.0.1","::","::1").contains(fields[0]))
                    for(int i=1;i<fields.length;i++) add(d,fields[i],false);
            }
        }
        if(d.names.isEmpty()) throw new IOException("No supported DNS entries");
        return d;
    }
    static Data read(File f) throws IOException {
        try(BufferedReader r=Files.newBufferedReader(f.toPath())) {return parse(r);}
    }
    static boolean enabled(Context c,String u) {return Rules.prefs(c).getBoolean("on."+u,false);}
    static void merge(Context c,Data all) {
        for(String u:urls(c)) if(enabled(c,u)) try {
            File f=cache(c,u);
            if(f.exists()) {Data d=read(f); all.names.addAll(d.names); all.suffix.addAll(d.suffix);}
        } catch(IOException e) {status(c,u,"Cache unavailable");}
    }
    static void status(Context c,String u,String msg) {Rules.prefs(c).edit().putString("state."+u,msg).apply();}
    static void rebuild(Context c) {synchronized(Rules.class) {Rules.load(c); Rules.installLists(c,Rules.original);}}
    static void select(Context c,String u,boolean on) {
        Rules.prefs(c).edit().putBoolean("on."+u,on).apply();
        worker.execute(()->{rebuild(c); try {if(enabled(c,u) && !cache(c,u).exists()) refresh(c,u);}catch(IOException ignored){}});
    }
    static void refresh(Context c,String u) {
        if(!busy.add(u)) return;
        worker.execute(()->{
            File tmp=null;
            HttpsURLConnection con=null;
            try {
                tmp=File.createTempFile("fetch",".tmp",c.getFilesDir());
                con=(HttpsURLConnection)secure(u).openConnection();
                con.setInstanceFollowRedirects(false); con.setConnectTimeout(12000); con.setReadTimeout(20000);
                con.setRequestProperty("Accept-Encoding","identity");
                if(con.getResponseCode()!=200) throw new IOException("HTTP "+con.getResponseCode());
                long total=0, length=con.getContentLengthLong();
                try(InputStream in=con.getInputStream(); OutputStream out=new FileOutputStream(tmp)){
                    byte[] buf=new byte[16384];int n;
                    while((n=in.read(buf))!=-1){total+=n;if(total>24*1024*1024) throw new IOException("24 MiB limit");out.write(buf,0,n);}
                }
                if(length>=0 && length!=total) throw new IOException("Incomplete download");
                Data d=read(tmp);
                Files.move(tmp.toPath(),cache(c,u).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                Rules.prefs(c).edit().putString("cache."+u,d.names.size()+" domains • "+java.text.DateFormat.getDateTimeInstance().format(new Date())).apply();
                status(c,u,"Ready"); rebuild(c);
            } catch(Exception e){status(c,u,"Refresh failed • "+e.getMessage());}
            finally {if(con!=null) con.disconnect();if(tmp!=null) tmp.delete();busy.remove(u);}
        });
    }
}