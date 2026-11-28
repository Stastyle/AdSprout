package com.touchless.studio.newappa2613e;
import android.app.*;import android.content.*;import android.graphics.drawable.Icon;import android.net.VpnService;import android.os.Build;import android.service.quicksettings.*;
public class QuickTile extends TileService{
 @Override public void onStartListening(){super.onStartListening();refresh();}
 void refresh(){Tile t=getQsTile();if(t==null)return;boolean on=DnsVpn.active;t.setState(on?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);t.setLabel("AdSprout");if(Build.VERSION.SDK_INT>=29)t.setSubtitle(on?"Blocking ads":"Paused");t.setIcon(Icon.createWithResource(this,on?R.drawable.ic_shield:R.drawable.ic_shield_off));t.updateTile();}
 @Override public void onClick(){super.onClick();if(DnsVpn.active||DnsVpn.starting)DnsVpn.halt(this);else if(VpnService.prepare(this)==null)DnsVpn.begin(this);else{Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("enable",true);if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,4,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));else startActivityAndCollapse(i);}refresh();}
}