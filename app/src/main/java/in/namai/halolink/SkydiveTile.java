// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/** A deliberate tap while unlocked starts Skydive over whatever is on screen. */
public final class SkydiveTile extends TileService {
    @Override public void onStartListening(){
        super.onStartListening();
        Tile t=getQsTile();
        if(t!=null){
            t.setLabel("Space Dive");t.setContentDescription("Start Space Dive");
            t.setState(Tile.STATE_INACTIVE);t.updateTile();
        }
    }
    @Override public void onClick(){
        super.onClick();
        if(isLocked()){
            Toast.makeText(this,"Unlock your phone first.",Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i=SkydiveActivity.compose(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try{
            if(Build.VERSION.SDK_INT>=34){
                PendingIntent open=PendingIntent.getActivity(this,1,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                startActivityAndCollapse(open);
            }else startActivityAndCollapse(i);
        }catch(RuntimeException failure){
            Toast.makeText(this,"Open Space Dive to start.",Toast.LENGTH_SHORT).show();
        }
    }
}
