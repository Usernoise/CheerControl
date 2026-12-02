package ru.cheerscroll.app;

import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class RemoteTile extends TileService {
    @Override public void onStartListening(){super.onStartListening();update();}
    @Override public void onClick(){
        super.onClick();
        if(ScrollService.connected){
            SharedPreferences p=getSharedPreferences(ScrollService.PREFS,MODE_PRIVATE);
            p.edit().putBoolean("enabled",!p.getBoolean("enabled",false)).apply();
        }
        update();
    }
    private void update(){
        Tile tile=getQsTile();
        if(tile==null)return;
        boolean enabled=getSharedPreferences(ScrollService.PREFS,MODE_PRIVATE).getBoolean("enabled",false);
        tile.setState(!ScrollService.connected?Tile.STATE_UNAVAILABLE:enabled?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);
        tile.setSubtitle(!ScrollService.connected?"Служба выключена":enabled?"Переназначение включено":"На паузе");
        tile.updateTile();
    }
}
