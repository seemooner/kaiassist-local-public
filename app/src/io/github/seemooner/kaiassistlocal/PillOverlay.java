package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.TextView;

final class PillOverlay extends BroadcastReceiver {
    private final BridgeService service;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PillHold hold = new PillHold();
    private TextView grip;
    private WindowGuard start;
    private boolean listening;
    private final PillRecovery recoveryState = new PillRecovery();
    private final Handler recovery = new Handler(Looper.getMainLooper());
    private final Runnable restore = this::restoreIfPending;

    PillOverlay(BridgeService s) {
        service = s;
        wm = s.getSystemService(WindowManager.class);
    }

    void update(boolean enabled) {
        hide();
        if (!enabled) {
            if (listening) {
                try { service.unregisterReceiver(this); }
                catch (IllegalArgumentException ignored) { /* Already detached. */ }
            }
            listening = false;
            return;
        }
        if (!listening) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            try {
                if (Build.VERSION.SDK_INT >= 33) service.registerReceiver(this,filter,Context.RECEIVER_NOT_EXPORTED);
                else service.registerReceiver(this,filter);
                listening = true;
            } catch (SecurityException | IllegalStateException denied) {
                android.widget.Toast.makeText(service,"无法监听锁屏状态，搜索条已暂停",0).show();
                return;
            }
        }
        ensureVisible();
    }

    private void ensureVisible() {
        if (!listening || !service.pillVisible()) return;
        if (grip != null) {
            stopRecovery();
            return;
        }
        TextView v = new TextView(service);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        bg.setStroke(dp(1),0xffa7ddff);
        bg.setColor(0xee193650);
        v.setBackground(bg);
        v.setTextColor(0xffffffff);
        v.setTextSize(14);
        v.setText("长按搜索");
        v.setGravity(Gravity.CENTER);
        v.setOnTouchListener((view,event) -> touch(event));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(dp(112),dp(48),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        int side = service.pillSide();
        lp.gravity = Gravity.BOTTOM | (side == 1 ? Gravity.LEFT : side == 2 ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL);
        lp.x = dp(PillPlacement.inset(side));
        lp.y = dp(service.raisedPill() ? 112 : 48);
        lp.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.mandatorySystemGestures()
                | WindowInsets.Type.ime());
        try {
            wm.addView(v,lp);
            grip = v;
            stopRecovery();
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException | SecurityException denied) {
            stopRecovery();
            android.widget.Toast.makeText(service,"系统未允许显示搜索条",0).show();
        }
    }

    private int dp(int n) { return Math.round(n * service.getResources().getDisplayMetrics().density); }

    @Override public void onReceive(Context context, Intent intent) {
        if (!listening) return;
        String action = intent.getAction();
        if (Intent.ACTION_SCREEN_OFF.equals(action)) {
            hide();
            return;
        }
        if (!Intent.ACTION_SCREEN_ON.equals(action) && !Intent.ACTION_USER_PRESENT.equals(action)) return;
        if (!service.pillVisible()) hide();
        else stopRecovery();
        long now = SystemClock.elapsedRealtime();
        recoveryState.start(now);
        restoreIfPending();
        if (recoveryState.active(SystemClock.elapsedRealtime())) {
            recovery.postDelayed(restore,PillRecovery.FIRST_RETRY_MS);
            recovery.postDelayed(restore,PillRecovery.SECOND_RETRY_MS);
            recovery.postDelayed(this::stopRecovery,PillRecovery.WINDOW_MS);
        }
    }

    private void stopRecovery() {
        recovery.removeCallbacksAndMessages(null);
        recoveryState.clear();
    }

    private boolean recoveryPending() {
        boolean pending = recoveryState.active(SystemClock.elapsedRealtime());
        if (!pending) recovery.removeCallbacksAndMessages(null);
        return pending;
    }

    private void restoreIfPending() {
        if (recoveryPending()) ensureVisible();
    }

    void recoverOnWindowEvent() {
        if (recoveryPending() && recoveryState.consumeWindowEvent(SystemClock.elapsedRealtime(),service.pillVisible()))
            ensureVisible();
    }

    void cancel() {
        handler.removeCallbacksAndMessages(null);
        hold.cancel();
        start = null;
    }

    void hideIfVisible() {
        if (grip != null) hide();
    }

    void hide() {
        stopRecovery();
        cancel();
        if (grip != null) {
            try { wm.removeViewImmediate(grip); }
            catch (IllegalArgumentException detached) { /* System removed the window. */ }
            grip = null;
        }
    }

    private boolean touch(MotionEvent e) {
        int action = e.getActionMasked();
        if (e.getPointerCount()!=1 || (e.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED
                | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED))!=0) {
            cancel();
        } else if (action == MotionEvent.ACTION_DOWN) {
            cancel();
            start = service.pillSnapshot();
            if (start != null) {
                hold.down(e.getEventTime(),e.getX(),e.getY(),ViewConfiguration.get(service).getScaledTouchSlop());
                handler.postAtTime(this::fire,e.getEventTime()+550);
            }
        } else if (action == MotionEvent.ACTION_MOVE && start != null) {
            for (int i=0;i<e.getHistorySize();i++)
                hold.move(e.getHistoricalEventTime(i),e.getHistoricalX(i),e.getHistoricalY(i),1);
            hold.move(e.getEventTime(),e.getX(),e.getY(),1);
        } else cancel();
        return true;
    }

    boolean owns(int id) {
        if (grip == null || id < 0) return false;
        android.view.accessibility.AccessibilityNodeInfo node = grip.createAccessibilityNodeInfo();
        if (node == null) return false;
        try { return node.getWindowId() == id; }
        finally { node.recycle(); }
    }

    private void fire() {
        WindowGuard current = service.pillSnapshot();
        boolean allowed = grip != null && grip.isShown() && service.pillVisible()
                && current != null && current.sameSource(start);
        boolean launch = hold.poll(SystemClock.uptimeMillis(),allowed);
        cancel();
        if (launch) service.pillSearch(current);
    }
}
