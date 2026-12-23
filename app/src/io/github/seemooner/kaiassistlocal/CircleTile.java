package io.github.seemooner.kaiassistlocal;

import android.app.PendingIntent;
import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;
import android.widget.Toast;

public final class CircleTile extends TileService {
    private static final String MANUAL = "请打开控制中心，编辑磁贴并添加“画圈搜索”";

    static void offer(Activity host) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                StatusBarManager bar = host.getSystemService(StatusBarManager.class);
                if (bar != null) {
                    bar.requestAddTileService(new ComponentName(host,CircleTile.class),"画圈搜索",
                            Icon.createWithResource(host,android.R.drawable.ic_menu_search),
                            host.getMainExecutor(),result -> {
                                if (host.isDestroyed() || host.isFinishing()) return;
                                String label = result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                                        ? "已添加画圈搜索磁贴"
                                        : result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                                        ? "控制中心已有画圈搜索磁贴"
                                        : result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED
                                        ? "未添加画圈搜索磁贴" : MANUAL;
                                Toast.makeText(host,label,Toast.LENGTH_SHORT).show();
                            });
                    return;
                }
            } catch (RuntimeException unavailable) { /* Use manual tile editor. */ }
        }
        Toast.makeText(host,MANUAL,Toast.LENGTH_LONG).show();
    }

    @Override public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = getSharedPreferences("bridge",MODE_PRIVATE).getBoolean("circle",false);
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(!on ? "尚未开启" : isLocked() ? "请先解锁" : "点击向 Google 分享屏幕");
        tile.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) { message("请解锁后再使用画圈搜索"); return; }
        if (!getSharedPreferences("bridge", MODE_PRIVATE).getBoolean("circle",false)) {
            message("请先在 KaiAssist Local 中开启画圈搜索");
            return;
        }
        Intent launch = new Intent(this,CircleRequest.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this,0,launch,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT));
            } else {
                startActivityAndCollapse(launch);
            }
        } catch (RuntimeException unavailable) {
            message("无法启动画圈搜索");
        }
    }
    private void message(String text) { Toast.makeText(this,text,Toast.LENGTH_SHORT).show(); }
}
