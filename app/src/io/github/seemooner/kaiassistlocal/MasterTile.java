package io.github.seemooner.kaiassistlocal;

import android.content.SharedPreferences;
import android.service.quicksettings.*;
import android.widget.Toast;

public final class MasterTile extends TileService {
    private SharedPreferences settings() { return getSharedPreferences("bridge",MODE_PRIVATE); }

    @Override public void onStartListening() {
        super.onStartListening();
        BootPolicy.apply(this,settings());
        update();
    }

    private void update() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = settings().getBoolean("on",false);
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(!on ? "已关闭" : BridgeService.connected ? "已连接" : "等待无障碍连接");
        tile.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) return;
        boolean on = !settings().getBoolean("on",false);
        SharedPreferences.Editor editor = settings().edit().putBoolean("on",on);
        if (!on) editor.putBoolean("mic",false).putBoolean("vtouch",false).putBoolean("pill",false);
        editor.apply();
        update();
        if (on && !BridgeService.connected)
            Toast.makeText(this,"桥接开关已打开，仍需连接无障碍服务",Toast.LENGTH_SHORT).show();
    }
}
