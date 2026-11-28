package com.touchless.studio.newappa2613e;
import android.app.*;import android.content.*;import android.content.pm.ServiceInfo;import android.net.*;import android.os.*;import android.service.quicksettings.TileService;import java.io.*;import java.net.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicLong;import javax.net.ssl.HttpsURLConnection;
public class DnsVpn extends VpnService {
 static final String START="sprout.START",STOP="sprout.STOP"; static final int NOTIFY=61, PAUSED_NOTIFY=62;
 static volatile boolean active=false,starting=false;static volatile String error="";
 static final AtomicLong queries=new AtomicLong(),blocks=new AtomicLong(),failures=new AtomicLong();
 static volatile String last="No blocked requests yet";
 static volatile long captureUntil=0;
 static final ArrayDeque<String> diagnostic=new ArrayDeque<>();
 static synchronized void startCapture(){diagnostic.clear();captureUntil=SystemClock.elapsedRealtime()+120000;}
 static synchronized void stopCapture(){captureUntil=0;}
 static synchronized boolean capturing(){return captureUntil>SystemClock.elapsedRealtime();}
 static synchronized void trace(String domain,int type,String result){if(!capturing())return;if(diagnostic.size()>=500)diagnostic.removeFirst();diagnostic.addLast(result+"  "+domain+"  [type "+type+"]");}
 static synchronized String diagnosticText(){return android.text.TextUtils.join("\n",diagnostic);}static volatile long lastNotify=0;
 private ParcelFileDescriptor tun;private ExecutorService workers;private Thread reader;private volatile boolean closed=false; private final Object writeLock=new Object();
 static void begin(Context c){if(VpnService.prepare(c)!=null)return;c.startForegroundService(new Intent(c,DnsVpn.class).setAction(START));}
 static void halt(Context c){c.startService(new Intent(c,DnsVpn.class).setAction(STOP));}
 static PendingIntent pi(Context c,String action){Intent i=new Intent(c,DnsVpn.class).setAction(action);return action.equals(START)?PendingIntent.getForegroundService(c,1,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE):PendingIntent.getService(c,2,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void channels(Context c){NotificationManager m=c.getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel("sprout","Protection active",NotificationManager.IMPORTANCE_LOW));m.createNotificationChannel(new NotificationChannel("sprout_paused","Resume protection",NotificationManager.IMPORTANCE_MIN));}
 static Notification notification(Context c,boolean on){channels(c);PendingIntent open=PendingIntent.getActivity(c,3,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 Notification.Builder b=new Notification.Builder(c,on?"sprout":"sprout_paused").setSmallIcon(on?R.drawable.ic_shield:R.drawable.ic_shield_off).setContentTitle(on?"AdSprout · protection on":"AdSprout · protection paused").setContentText(on?blocks.get()+" blocked · DNS filtering on":"Tap resume to turn blocking on").setContentIntent(open).setOnlyAlertOnce(true).setOngoing(on).setVisibility(Notification.VISIBILITY_PRIVATE);
 if(on)b.addAction(new Notification.Action.Builder(null,"Pause",pi(c,STOP)).build());else if(VpnService.prepare(c)==null)b.addAction(new Notification.Action.Builder(null,"Resume",pi(c,START)).build());else b.addAction(new Notification.Action.Builder(null,"Open",open).build());return b.build();}
 static void paused(Context c){try{NotificationManager m=c.getSystemService(NotificationManager.class);m.cancel(NOTIFY);m.notify(PAUSED_NOTIFY,notification(c,false));}catch(Exception ignored){}}
 static void tile(Context c){QuickTile.sync();}
 @Override public int onStartCommand(Intent i,int flags,int startId){String action=i==null?START:i.getAction();if(STOP.equals(action)){shutdown();stopForeground(STOP_FOREGROUND_REMOVE);paused(this);stopSelf();return START_NOT_STICKY;}
 if(active||starting)return START_NOT_STICKY;error="";starting=true;closed=false;
 try{getSystemService(NotificationManager.class).cancel(PAUSED_NOTIFY);if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFY,notification(this,true),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(NOTIFY,notification(this,true));
 if(prepare(this)!=null)throw new IOException("VPN permission required");
 tun=new Builder().setSession("AdSprout DNS").setMtu(8192).addAddress("10.111.0.1",32).addDnsServer("10.111.0.2").addRoute("10.111.0.2",32).allowFamily(android.system.OsConstants.AF_INET6).setBlocking(true).establish();
 if(tun==null)throw new IOException("VPN not established");
 workers=new ThreadPoolExecutor(4,4,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(128),new ThreadPoolExecutor.DiscardPolicy());active=true;starting=false;tile(this);
 reader=new Thread(()->runTun(),"sprout-tun");reader.start();
 }catch(Exception e){error="VPN start failed: "+e.getMessage();shutdown();stopForeground(STOP_FOREGROUND_REMOVE);paused(this);stopSelf();}return START_NOT_STICKY;}
 private void runTun(){try{Rules.load(this);FileInputStream in=new FileInputStream(tun.getFileDescriptor());FileOutputStream out=new FileOutputStream(tun.getFileDescriptor());byte[] b=new byte[16384];while(!closed){int n=in.read(b);if(n<0)break;if(n<28||(b[0]>>4&15)!=4||b[9]!=17)continue;int ih=(b[0]&15)*4;if(ih<20||n<ih+8||u16(b,ih+2)!=53||(u16(b,6)&0x3fff)!=0)continue;int len=u16(b,ih+4)-8;if(len<12||ih+8+len>n)continue;byte[] pkt=Arrays.copyOf(b,ih+8+len);workers.execute(()->handle(pkt,ih,out));}}catch(Exception e){if(!closed){error="DNS tunnel stopped: "+e.getMessage();new Handler(Looper.getMainLooper()).post(()->{shutdown();stopForeground(STOP_FOREGROUND_REMOVE);paused(this);stopSelf();});}}}
 static int u16(byte[] b,int i){return ((b[i]&255)<<8)|(b[i+1]&255);}static void put(byte[] b,int i,int n){b[i]=(byte)(n>>8);b[i+1]=(byte)n;}
 static String question(byte[] d){if(d.length<17||u16(d,4)!=1||(d[2]&128)!=0)return null;StringBuilder s=new StringBuilder();int i=12;while(i<d.length){int n=d[i++]&255;if(n==0)return i+4<=d.length&&s.length()>0?s.toString().toLowerCase(Locale.ROOT):null;if(n>63||i+n>d.length)return null;if(s.length()>0)s.append('.');for(int k=0;k<n;k++)s.append((char)(d[i++]&255));}return null;}
 static byte[] negative(byte[] d,int code){int i=12;while(i<d.length){int n=d[i++]&255;if(n==0)break;if(n>63||i+n>d.length)return null;i+=n;}if(i+4>d.length)return null;byte[] r=Arrays.copyOf(d,i+4);r[2]=(byte)(0x80|(d[2]&1));r[3]=(byte)(0x80|code);put(r,6,0);put(r,8,0);put(r,10,0);return r;}
 // FTL-compatible synthetic responses. EDE 15 is returned to EDNS-capable clients.
 static int writeNullRecord(byte[] r,int a,int type,int size){
  put(r,a,0xc00c);put(r,a+2,type);put(r,a+4,1);r[a+9]=2;put(r,a+10,size);return a+12+size;
 }
 static byte[] blockedReply(byte[] d,boolean useNull,String reason){
  byte[] q=negative(d,useNull?0:3);if(q==null)return null;
  int type=u16(q,q.length-4),klass=u16(q,q.length-2);
  boolean v4=useNull&&klass==1&&(type==1||type==255),v6=useNull&&klass==1&&(type==28||type==255);
  byte[] r=Arrays.copyOf(q,q.length+(v4?16:0)+(v6?28:0));put(r,6,(v4?1:0)+(v6?1:0));
  int a=q.length;if(v4)a=writeNullRecord(r,a,1,4);if(v6)writeNullRecord(r,a,28,16);
  return withEde(d,r,reason);
 }
 static byte[] withEde(byte[] request,byte[] response,String reason){
  if(response==null||request.length<12)return response;
  byte[] q=negative(request,0);if(q==null)return response;
  // A conventional DNS request has no answer/authority records.
  if(u16(request,6)!=0||u16(request,8)!=0)return response;
  int p=q.length,udp=0;int count=u16(request,10);
  for(int i=0;i<count&&i<64;i++){int[] next={p};String owner=readName(request,next);p=next[0];if(owner==null||p+10>request.length)return response;
   int type=u16(request,p),len=u16(request,p+8);if(p+10+len>request.length)return response;
   if(type==41&&owner.isEmpty()){if(request[p+5]!=0)return response;udp=Math.max(512,Math.min(1232,u16(request,p+2)));break;}
   p+=10+len;
  }
  if(udp==0)return response;
  byte[] msg=reason.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
  if(response.length+17+msg.length>udp)return response;
  int a=response.length;byte[] r=Arrays.copyOf(response,a+17+msg.length);put(r,10,1);
  r[a]=0;put(r,a+1,41);put(r,a+3,udp);put(r,a+9,6+msg.length);
  put(r,a+11,15);put(r,a+13,2+msg.length);put(r,a+15,15);System.arraycopy(msg,0,r,a+17,msg.length);
  return r;
 }
 static int specialReply(Context c,String domain,int type){
  if(Rules.allowed(c,domain))return -1;
  if(domain.equals("resolver.arpa")||domain.endsWith(".resolver.arpa"))return 0;
  if((type==1||type==28)&&(domain.equals("use-application-dns.net")||domain.equals("mask.icloud.com")||domain.equals("mask-h2.icloud.com")))return 3;
  if(domain.startsWith("_esni.")&&Rules.blocked(c,domain.substring(6)))return 3;
  return -1;
 }
 // Parse DNS names including compression, with bounds and loop protection.
 static String readName(byte[] b,int[] cursor){
  int pos=cursor[0],end=-1,hops=0;StringBuilder s=new StringBuilder();
  while(pos<b.length&&pos>=0&&hops++<128){int n=b[pos++]&255;
   if(n==0){cursor[0]=end<0?pos:end;return s.toString().toLowerCase(Locale.ROOT);}
   if((n&192)==192){if(pos>=b.length)return null;int target=((n&63)<<8)|(b[pos++]&255);if(end<0)end=pos;if(target>=b.length)return null;pos=target;continue;}
   if(n>63||pos+n>b.length||s.length()+n+1>254)return null;
   if(s.length()>0)s.append('.');for(int k=0;k<n;k++){int ch=b[pos++]&255;if(ch<33||ch>126)return null;s.append((char)ch);}
  }return null;
 }
 interface DomainTest {boolean blocked(String domain);}
 static String blockedAlias(byte[] response,String original,DomainTest test){
  if(response.length<12||u16(response,4)!=1||(response[3]&15)!=0)return null;
  int[] pos={12};String question=readName(response,pos);
  if(!original.equals(question)||pos[0]+4>response.length)return null;pos[0]+=4;
  Map<String,List<String>> chain=new HashMap<>();
  int count=u16(response,6);if(count>512)return null;
  for(int n=0;n<count;n++){String owner=readName(response,pos);int a=pos[0];if(owner==null||a+10>response.length)return null;
   int type=u16(response,a),klass=u16(response,a+2),len=u16(response,a+8),start=a+10,stop=start+len;if(stop>response.length)return null;
   if(type==5&&klass==1&&len>0){int[] targetPos={start};String target=readName(response,targetPos);if(target!=null&&!target.isEmpty()&&targetPos[0]==stop){List<String> targets=chain.get(owner);if(targets==null){targets=new ArrayList<>();chain.put(owner,targets);}targets.add(target);}}
   pos[0]=stop;
  }
  Set<String> visited=new HashSet<>();ArrayDeque<String> pending=new ArrayDeque<>();pending.add(original);visited.add(original);
  while(!pending.isEmpty()&&visited.size()<=512){List<String> targets=chain.get(pending.remove());if(targets==null)continue;for(String t:targets){if(test.blocked(t))return t;if(visited.add(t))pending.add(t);}}
  return null;
 }
 private void handle(byte[] p,int ih,FileOutputStream out){if(closed)return;byte[] d=Arrays.copyOfRange(p,ih+8,p.length);String domain=question(d);if(domain==null)return;queries.incrementAndGet();byte[] r;String verdict="ALLOW";int qtype=0;byte[] questionOnly=negative(d,0);if(questionOnly!=null)qtype=u16(questionOnly,questionOnly.length-4);
 int special=specialReply(this,domain,qtype);if(special>=0){blocks.incrementAndGet();last=domain;verdict="SPECIAL BLOCK";r=withEde(d,negative(d,special),"special");}else if(Rules.blocked(this,domain)){blocks.incrementAndGet();last=domain;verdict="BLOCK";r=blockedReply(d,Rules.nullMode(this),"gravity");}else{try{r=resolve(d);if(!Rules.allowed(this,domain)){String alias=blockedAlias(r,domain,target->Rules.blocked(this,target));if(alias!=null){blocks.incrementAndGet();last=domain+" → "+alias;verdict="CNAME BLOCK "+alias;r=blockedReply(d,Rules.nullMode(this),"gravity (CNAME)");}}}catch(Exception e){failures.incrementAndGet();verdict="ERROR";r=negative(d,2);}}trace(domain,qtype,verdict);if(r==null||closed)return;
 if(r.length>8000){r=negative(d,0);if(r==null)return;r[2]|=2;}
 byte[] response=packet(p,ih,r);try{synchronized(writeLock){if(!closed)out.write(response);}}catch(IOException ignored){}
 long now=SystemClock.elapsedRealtime();if(now-lastNotify>3000){lastNotify=now;new Handler(Looper.getMainLooper()).post(()->{if(active&&!closed)try{getSystemService(NotificationManager.class).notify(NOTIFY,notification(this,true));}catch(Exception ignored){}});}}
 private byte[] resolve(byte[] d)throws Exception{
 // IP literal avoids recursive lookups through our DNS VPN; all forwarded DNS uses TLS.
 HttpsURLConnection h=(HttpsURLConnection)new URL("https://1.1.1.1/dns-query").openConnection();h.setConnectTimeout(5000);h.setReadTimeout(6000);h.setRequestMethod("POST");h.setRequestProperty("Content-Type","application/dns-message");h.setRequestProperty("Accept","application/dns-message");h.setDoOutput(true);h.setFixedLengthStreamingMode(d.length);
 try{try(OutputStream out=h.getOutputStream()){out.write(d);}if(h.getResponseCode()!=200)throw new IOException("DNS HTTP "+h.getResponseCode());try(InputStream in=h.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){byte[] x=new byte[4096];int n;while((n=in.read(x))!=-1){buf.write(x,0,n);if(buf.size()>65535)throw new IOException("Oversize DNS");}byte[] r=buf.toByteArray();if(r.length<12||u16(r,0)!=u16(d,0)||(r[2]&128)==0)throw new IOException("Invalid DNS response");return r;}}finally{h.disconnect();}}
 static byte[] packet(byte[] p,int ih,byte[] dns){byte[] b=new byte[28+dns.length];b[0]=0x45;put(b,2,b.length);b[8]=64;b[9]=17;System.arraycopy(p,16,b,12,4);System.arraycopy(p,12,b,16,4);put(b,20,u16(p,ih+2));put(b,22,u16(p,ih));put(b,24,8+dns.length);System.arraycopy(dns,0,b,28,dns.length);long s=0;for(int k=0;k<20;k+=2)s+=u16(b,k);while((s>>16)!=0)s=(s&65535)+(s>>16);put(b,10,(int)(~s)&65535);return b;}
 private void shutdown(){closed=true;active=false;starting=false;try{if(tun!=null)tun.close();}catch(Exception ignored){}tun=null;if(workers!=null)workers.shutdownNow();workers=null;tile(this);}
 @Override public void onRevoke(){error="VPN permission revoked";shutdown();stopForeground(STOP_FOREGROUND_REMOVE);paused(this);stopSelf();}
 @Override public void onDestroy(){shutdown();getSystemService(NotificationManager.class).cancel(NOTIFY);super.onDestroy();}
}