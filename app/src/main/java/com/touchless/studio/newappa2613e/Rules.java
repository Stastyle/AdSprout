package com.touchless.studio.newappa2613e;
import android.content.*;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
public final class Rules {
 public static final String SOURCE="https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts";
 static volatile Set<String> hosts=Collections.emptySet(),baseHosts=Collections.emptySet(); static volatile boolean loaded=false;
 static volatile String note="Loading bundled list…";
 static volatile boolean refreshing=false;
 static final String SEED="doubleclick.net googleadservices.com googlesyndication.com adservice.google.com ads.google.com app-measurement.com scorecardresearch.com adsrvr.org adnxs.com taboola.com outbrain.com pubmatic.com rubiconproject.com criteo.com amazon-adsystem.com ads.kway.co.il tags.dxmdp.com event.dxmdp.com";
 static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("sprout",0);}
 static Set<String> parse(Reader reader) throws IOException {
  Set<String> result=new HashSet<>(); try(BufferedReader b=new BufferedReader(reader)){String line;while((line=b.readLine())!=null){int i=line.indexOf('#');if(i>=0)line=line.substring(0,i);String[] a=line.trim().split("\\s+");if(a.length>=2&&(a[0].equals("0.0.0.0")||a[0].equals("127.0.0.1"))){for(int k=1;k<a.length;k++){String s=a[k].toLowerCase(Locale.ROOT);if(s.contains(".")&&!s.equals("localhost.localdomain")&&!s.equals("local")&&!s.equals("broadcasthost"))result.add(s);}}}}return result;
 }
 static void addHebrew(Context c,Set<String> s){try(BufferedReader b=new BufferedReader(new InputStreamReader(c.getAssets().open("hebrew_hosts.txt"),"UTF-8"))){String line;while((line=b.readLine())!=null){String d=clean(line);if(!d.isEmpty()&&!d.matches("[0-9.]+"))s.add(d);}}catch(Exception ignored){}}
 static synchronized void load(Context c){if(loaded)return;Set<String> s=new HashSet<>();File f=new File(c.getFilesDir(),"hosts.txt");try{Set<String> data=f.exists()?parse(new FileReader(f)):parse(new InputStreamReader(c.getAssets().open("hosts.txt"),"UTF-8"));s.addAll(data);note="Local list ready";}catch(Exception e){note="Base list unavailable · refresh to load";}installLists(c,s);loaded=true;}
 static Set<String> original=Collections.emptySet();
 static volatile Set<String> suffix=Collections.emptySet();
 static synchronized void installLists(Context c,Set<String> base){original=base; ExtraLists.Data extras=new ExtraLists.Data(); ExtraLists.merge(c,extras); extras.names.addAll(base); baseHosts=extras.names; suffix=extras.suffix; Set<String> expanded=new HashSet<>(baseHosts);expanded.addAll(Arrays.asList(SEED.split(" ")));addHebrew(c,expanded);hosts=Collections.unmodifiableSet(expanded);}
 static boolean exact(Context c){return !prefs(c).getBoolean("expanded_profile",false);}
 static int count(Context c){return (exact(c)?baseHosts:hosts).size();}
 static boolean allowed(Context c,String d){return !exact(c)&&match(custom(c,"allow"),d);}
 static boolean nullMode(Context c){return exact(c)||!prefs(c).getBoolean("nxdomain",false);}
 static boolean match(Set<String> set,String d){while(true){if(set.contains(d))return true;int i=d.indexOf('.');if(i<0)return false;d=d.substring(i+1);}}
 static Set<String> custom(Context c,String key){return prefs(c).getStringSet(key,Collections.emptySet());}
 static boolean blocked(Context c,String d){if(exact(c))return baseHosts.contains(d)||match(suffix,d);if(allowed(c,d))return false;return match(custom(c,"deny"),d)||match(hosts,d);}
 static void update(Context c){if(refreshing)return;refreshing=true;note="Downloading list…";new Thread(()->{File tmp=new File(c.getFilesDir(),"hosts.tmp");try{HttpsURLConnection h=(HttpsURLConnection)new URL(SOURCE).openConnection();h.setConnectTimeout(12000);h.setReadTimeout(15000);try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[16384];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>12000000)throw new IOException("List too large");out.write(b,0,n);}}finally{h.disconnect();}Set<String> s=parse(new FileReader(tmp));if(s.size()<1000)throw new IOException("Incomplete list");if(!tmp.renameTo(new File(c.getFilesDir(),"hosts.txt")))throw new IOException("Save failed");installLists(c,s);loaded=true;prefs(c).edit().putLong("updated",System.currentTimeMillis()).apply();note="Local list updated";}catch(Exception e){note="Update failed · previous list kept";}finally{tmp.delete();refreshing=false;}},"list-update").start();}
 static String clean(String raw){try{String s=IDN.toASCII(raw.trim().toLowerCase(Locale.ROOT));if(s.endsWith("."))s=s.substring(0,s.length()-1);return s.matches("[a-z0-9]([a-z0-9.-]*[a-z0-9])?")&&s.contains(".")&&!s.contains("..")?s:"";}catch(Exception e){return "";}}
}