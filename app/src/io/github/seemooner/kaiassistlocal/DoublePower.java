package io.github.seemooner.kaiassistlocal;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Bundle;

public final class DoublePower extends Activity {
    static boolean enabled(Context context) {
        return context.getPackageManager().getComponentEnabledSetting(
                new ComponentName(context,DoublePower.class)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    static void enable(Context context, boolean on) {
        context.getPackageManager().setComponentEnabledSetting(new ComponentName(context,DoublePower.class),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                PackageManager.DONT_KILL_APP);
    }

    private boolean allowed() {
        return enabled(this) && !getSystemService(KeyguardManager.class).isKeyguardLocked()
                && getSharedPreferences("bridge",MODE_PRIVATE).getBoolean("circle",false);
    }

    @Override protected void onStop() {
        super.onStop();
        if (!isFinishing()) finish();
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        String action = getIntent().getAction();
        if (!allowed() || !AssistantDispatch.available() || !AssistantDispatch.allowed(this,true) || saved != null || !("vivo.intent.action.NFC_BUS_SWINGSPLASH".equals(action)
                || "vivo.intent.action.NFC_BASEAPP_SWIPE_ACTIVITY".equals(action))) {
            finish();
            return;
        }
        CircleRequest.cancelPending();
        // An exported action alone does not prove a physical key press.
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("启动画圈搜索？")
                .setMessage(CircleSourcePolicy.confirmMessage(
                        CircleSourcePolicy.Entry.DOUBLE_POWER,
                        CircleRequest.hasBlockedApps(this),
                        BridgeService.canProbeWindows()))
                .setNegativeButton("取消",(d,w) -> finish())
                .setPositiveButton("继续",(d,w) -> {
                    if (allowed()) CircleRequest.powerConfirmed(this);
                    finish();
                }).setOnCancelListener(d -> finish()).show();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }
}
