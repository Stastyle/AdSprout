package com.touchless.studio.newappa2613e;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;
public class UpdateResult extends BroadcastReceiver {
    public void onReceive(Context c,Intent i){
        int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,1);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent confirm=i.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm!=null)c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }else if(status!=PackageInstaller.STATUS_SUCCESS)Toast.makeText(c,"Update failed: "+i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),Toast.LENGTH_LONG).show();
    }
}