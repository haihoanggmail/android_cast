package com.hachihi.cast;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public final class CastTile extends TileService {
    @Override public void onStartListening(){
        super.onStartListening();Tile tile=getQsTile();
        if(tile!=null){tile.setState(CastService.running?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);tile.updateTile();}
    }
    @Override public void onClick(){
        super.onClick();
        Intent intent=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("tile",true);
        if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,3,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        else startActivityAndCollapse(intent);
    }
}
