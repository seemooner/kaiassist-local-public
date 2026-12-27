package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.Context;
import android.os.*;
import android.widget.Toast;
import java.util.Collections;
import io.github.seemooner.kaiassistlocal.CircleSourcePolicy.Decision;
import io.github.seemooner.kaiassistlocal.CircleSourcePolicy.Entry;
import io.github.seemooner.kaiassistlocal.CircleSourcePolicy.SourceVerdict;

public final class CircleRequest extends Activity {
    // Only the newest foreground request may survive the shade dismissal delay.
    private static final LaunchTicket pending = new LaunchTicket();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        pending.cancel();
        BridgeService.cancelTransientWindowProbe();
        if (saved != null) { finish(); return; }
        if (!allowed(this)) {
            Toast.makeText(this,"暂不能画圈，请检查解锁状态、Google 助手和排除名单，或稍后重试",Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        boolean hasBlocked = hasBlockedApps(this);
        boolean askTile = ask(this);
        boolean probeAvail = BridgeService.canProbeWindows();
        Decision p1 = CircleSourcePolicy.phase1(
                Entry.TILE, AssistantDispatch.unlocked(this), hasBlocked, askTile, probeAvail);
        if (p1 == Decision.ALLOW) {
            proceed(this, Entry.TILE, false);
            return;
        }
        if (p1 != Decision.REQUIRE_CONFIRM_ONCE) {
            Toast.makeText(this, AssistantDispatch.Result.SEARCH_GUARD.label, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("分享返回后的屏幕？")
                .setMessage(CircleSourcePolicy.confirmMessage(Entry.TILE, hasBlocked, probeAvail))
                .setNegativeButton("取消",(d,w) -> finish())
                .setPositiveButton("继续",(d,w) -> proceed(this, Entry.TILE, true))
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

    static boolean hasBlockedApps(Context c) {
        return !c.getSharedPreferences("bridge",MODE_PRIVATE)
                .getStringSet("blocked",Collections.emptySet()).isEmpty();
    }

    static void cancelPending() {
        pending.cancel();
        BridgeService.cancelTransientWindowProbe();
    }

    static void powerConfirmed(DoublePower activity) {
        proceed(activity, Entry.DOUBLE_POWER, true);
    }

    private static void proceed(Activity activity, Entry entry, boolean confirmedOnce) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Context app = activity.getApplicationContext();
        android.view.View closing = activity.getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 34)
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,0,0);
        activity.finish();
        if (Build.VERSION.SDK_INT < 34) activity.overridePendingTransition(0,0);
        if (!allowed(app) || (entry == Entry.DOUBLE_POWER && !DoublePower.enabled(app))) return;
        pending.cancel();
        BridgeService.beginTransientWindowProbe();
        long issued = SystemClock.elapsedRealtime();
        long id = pending.begin(issued, entry, confirmedOnce);
        GoogleWarmup.request(app, () -> {});
        Handler handler = new Handler(Looper.getMainLooper());
        handler.postDelayed(
                () -> evaluateAttempt(app, closing, handler, id, issued, entry, confirmedOnce, 1),
                CircleSourcePolicy.INITIAL_DELAY_MS);
    }

    private static void evaluateAttempt(Context app, android.view.View closing, Handler handler,
                                        long id, long issued, Entry entry, boolean confirmedOnce,
                                        int attempt) {
        long maxAgeMs = CircleSourcePolicy.ticketMaxAgeMs(entry);
        if (!pending.current(id, SystemClock.elapsedRealtime(), entry, false, maxAgeMs)) {
            return;
        }
        boolean ownProbe = true;
        boolean scheduledNext = false;
        try {
            long now = SystemClock.elapsedRealtime();
            long elapsed = Math.max(0L, now - issued);
            boolean hasBlocked = hasBlockedApps(app);
            boolean askTile = ask(app);
            boolean phase1ConfirmedRequired = entry == Entry.DOUBLE_POWER || askTile;
            boolean unlocked = AssistantDispatch.unlocked(app);
            boolean probeAvail = BridgeService.canProbeWindows();
            boolean ticketValid = pending.current(id, now, entry, phase1ConfirmedRequired, maxAgeMs)
                    && !closing.isAttachedToWindow() && allowed(app)
                    && (entry != Entry.DOUBLE_POWER || DoublePower.enabled(app));
            BridgeService.CircleProbeResult probe = BridgeService.peekCircleSource(attempt, elapsed);
            if (CircleSourcePolicy.shouldRetryUnknown(
                    entry, probe.verdict, probe.retryable, unlocked, ticketValid,
                    hasBlocked, confirmedOnce, probeAvail, attempt)) {
                if (handler.postDelayed(
                        () -> evaluateAttempt(app, closing, handler, id, issued, entry, confirmedOnce, attempt + 1),
                        CircleSourcePolicy.SETTLE_RETRY_DELAY_MS)) {
                    scheduledNext = true;
                    ownProbe = false;
                    return;
                }
            }
            BridgeService.cancelTransientWindowProbe();
            ownProbe = false;
            Decision p2 = CircleSourcePolicy.phase2(
                    entry, probe.verdict, unlocked, ticketValid,
                    hasBlocked, askTile, confirmedOnce);
            if (p2 == Decision.BLOCK_BLACKLIST) {
                pending.consume(id, SystemClock.elapsedRealtime(), entry, phase1ConfirmedRequired, false, maxAgeMs);
                AssistantDispatch.record(AssistantDispatch.Result.SEARCH_BLOCKED);
                Toast.makeText(app, AssistantDispatch.Result.SEARCH_BLOCKED.label, Toast.LENGTH_SHORT).show();
                return;
            }
            if (p2 == Decision.BLOCK_UNKNOWN_STRICT) {
                pending.consume(id, SystemClock.elapsedRealtime(), entry, phase1ConfirmedRequired, false, maxAgeMs);
                AssistantDispatch.record(AssistantDispatch.Result.SEARCH_SOURCE_UNKNOWN);
                Toast.makeText(app, AssistantDispatch.Result.SEARCH_SOURCE_UNKNOWN.label, Toast.LENGTH_SHORT).show();
                return;
            }
            if (p2 != Decision.ALLOW) {
                pending.consume(id, SystemClock.elapsedRealtime(), entry, phase1ConfirmedRequired, false, maxAgeMs);
                return;
            }
            boolean requireConfirmFinal = phase1ConfirmedRequired
                    || (hasBlocked && probe.verdict == SourceVerdict.UNKNOWN);
            // The shared slot is reserved before this final source check.
            boolean[] consumed = {false};
            AssistantDispatch.Result result = GoogleSession.circle(app,() -> {
                boolean valid = !closing.isAttachedToWindow() && AssistantDispatch.allowed(app,true)
                        && (entry != Entry.DOUBLE_POWER || DoublePower.enabled(app));
                consumed[0] = pending.consume(id, SystemClock.elapsedRealtime(), entry, requireConfirmFinal, valid, maxAgeMs);
                return consumed[0];
            });
            if (result != AssistantDispatch.Result.SEARCH_SENT
                    && (consumed[0] || pending.current(id, SystemClock.elapsedRealtime(), entry, false, maxAgeMs)))
                Toast.makeText(app,result.label,Toast.LENGTH_SHORT).show();
        } finally {
            if (!scheduledNext) {
                if (ownProbe) BridgeService.cancelTransientWindowProbe();
                pending.consume(id, SystemClock.elapsedRealtime(), entry, false, false, maxAgeMs);
            }
        }
    }

    private static boolean allowed(Context c) {
        return AssistantDispatch.available() && AssistantDispatch.allowed(c,true);
    }
}
