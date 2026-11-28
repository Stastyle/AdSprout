package com.touchless.studio.newappa2613e;
import android.app.*;
import android.content.*;
import android.graphics.drawable.Icon;
import android.net.VpnService;
import android.os.*;
import android.service.quicksettings.*;
import java.lang.ref.WeakReference;
public class QuickTile extends TileService {
 private static WeakReference<QuickTile> current=new WeakReference<>(null);
 private final Handler handler=new Handler(Looper.getMainLooper());
 private boolean listening=false;
 private final Runnable updateLoop=new Runnable(){public void run(){if(!listening)return;refresh();handler.postDelayed(this,500);}};
 static void sync(){QuickTile q=current.get();if(q!=null)q.handler.post(()->{if(q.listening)q.refresh();});}
 @Override public void onStartListening(){super.onStartListening();listening=true;current=new WeakReference<>(this);handler.removeCallbacks(updateLoop);updateLoop.run();}
 @Override public void onStopListening(){listening=false;handler.removeCallbacks(updateLoop);if(current.get()==this)current.clear();super.onStopListening();}
 @Override public void onDestroy(){listening=false;handler.removeCallbacks(updateLoop);if(current.get()==this)current.clear();super.onDestroy();}
 void refresh(){Tile t=getQsTile();if(t==null)return;boolean on=DnsVpn.active;t.setState(on?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);t.setLabel("AdSprout");if(Build.VERSION.SDK_INT>=29)t.setSubtitle(DnsVpn.starting?"Starting…":on?"On":"Off");t.setIcon(Icon.createWithResource(this,R.drawable.ic_shield));t.setContentDescription(on?"AdSprout protection on":"AdSprout protection off");t.updateTile();}
 @Override public void onClick(){super.onClick();try{if(DnsVpn.active||DnsVpn.starting)DnsVpn.halt(this);else if(VpnService.prepare(this)==null)DnsVpn.begin(this);else{Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("enable",true);if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,4,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));else startActivityAndCollapse(i);}}catch(RuntimeException e){android.util.Log.e("AdSproutTile","Toggle failed",e);}refresh();}
}