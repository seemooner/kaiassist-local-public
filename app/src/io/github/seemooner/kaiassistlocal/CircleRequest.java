package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.Context;
import android.os.*;
import android.widget.Toast;

public final class CircleRequest extends Activity {
    // Only the newest foreground request may survive the shade dismissal delay.
    private static final LaunchTicket pending = new LaunchTicket();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        pending.cancel();
        if (saved != null) { finish(); return; }
        if (!allowed(this)) {
            Toast.makeText(this,"暂不能画圈，请检查解锁状态、Google 助手和排除名单，或稍后重试",Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (!ask(this)) {
            proceed(this,false,false);
            return;
        }
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("分享返回后的屏幕？")
                .setMessage("系统可能将返回后显示的屏幕截图和上下文交给 Google 云端处理。请确认没有敏感内容。")
                .setNegativeButton("取消",(d,w) -> finish())
                .setPositiveButton("继续",(d,w) -> proceed(this,true,false))
                .setOnCancelListener(d -> finish()).show();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(-1).setFilterTouchesWhenObscured(true);
    }

    @Override protected void onStop() {
        super.onStop();
        if (!isFinishing()) finish();
    }

    private static boolean ask(Context c) {
        return c.getSharedPreferences("privacy",MODE_PRIVATE).getBoolean("askTile",false);
    }

    static void cancelPending() { pending.cancel(); }

    static void powerConfirmed(DoublePower activity) {
        proceed(activity,true,true);
    }

    private static void proceed(Activity activity,boolean confirmed,boolean power) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Context app = activity.getApplicationContext();
        android.view.View closing = activity.getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 34)
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,0,0);
        activity.finish();
        if (Build.VERSION.SDK_INT < 34) activity.overridePendingTransition(0,0);
        if (!allowed(app) || (!confirmed && ask(app)) || (power && !DoublePower.enabled(app))) return;
        long issued = SystemClock.elapsedRealtime();
        long id = pending.begin(issued);
        GoogleWarmup.request(app, () -> {});
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                if (!pending.current(id,SystemClock.elapsedRealtime()) || !allowed(app)
                        || (!confirmed && ask(app)) || (power && !DoublePower.enabled(app))) return;
                // The shared slot is reserved before this final source check.
                boolean[] consumed = {false};
                AssistantDispatch.Result result = GoogleSession.circle(app,() -> {
                    boolean valid = !closing.isAttachedToWindow() && AssistantDispatch.allowed(app,true)
                            && (confirmed || !ask(app)) && (!power || DoublePower.enabled(app));
                    consumed[0] = pending.consume(id,SystemClock.elapsedRealtime(),valid);
                    return consumed[0];
                });
                if (result != AssistantDispatch.Result.SEARCH_SENT
                        && (consumed[0] || pending.current(id,SystemClock.elapsedRealtime())))
                    Toast.makeText(app,result.label,Toast.LENGTH_SHORT).show();
            } finally {
                pending.consume(id,SystemClock.elapsedRealtime(),false);
            }
        },350);
    }

    private static boolean allowed(Context c) {
        return AssistantDispatch.available() && AssistantDispatch.allowed(c,true);
    }
}
