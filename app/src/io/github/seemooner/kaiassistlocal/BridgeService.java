package io.github.seemooner.kaiassistlocal;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.os.SystemClock;
import android.view.accessibility.*;
import java.util.*;

public final class BridgeService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final String GEMINI = "com.google.android.apps.bard";
    private final OriginWindowClassifier classifier = new OriginWindowClassifier();
    private final LaunchTicket ticket = new LaunchTicket();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final long TRANSIENT_PROBE_TIMEOUT_MS = 1800L;
    private boolean transientProbeActive;
    private volatile String lastCircleTrace = "NONE";
    private final android.os.Handler probeTimer = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable revertTransientProbe = this::endTransientWindowProbe;

    static final class CircleProbeResult {
        final CircleSourcePolicy.SourceVerdict verdict;
        final boolean retryable;

        CircleProbeResult(CircleSourcePolicy.SourceVerdict verdict, boolean retryable) {
            this.verdict = verdict;
            this.retryable = retryable;
        }
    }
    private static final ServiceOwner owner = new ServiceOwner();
    private final Object token = new Object();
    static volatile boolean connected;
    static volatile boolean configuring;
    static volatile boolean configurationFailed;

    static boolean retryConfiguration() {
        BridgeService service = active.get();
        if (!configurationFailed || service == null || !owner.owns(service.token)) return false;
        service.configure();
        return true;
    }
    private final BridgeSession session = new BridgeSession();
    private final android.os.Handler setup = new android.os.Handler(android.os.Looper.getMainLooper());
    private static java.lang.ref.WeakReference<BridgeService> active = new java.lang.ref.WeakReference<>(null);
    static final OverlayObservation overlay = new OverlayObservation();

    static VoiceOverlay36.Result requestOverlay(Context context) {
        if (!AssistantDispatch.voice(context)) return VoiceOverlay36.Result.DENIED;
        long up = SystemClock.uptimeMillis();
        long elapsed = SystemClock.elapsedRealtime();
        VoiceOverlay36.Result result = VoiceOverlay36.request(context);
        if (connected && context.getSharedPreferences("bridge",MODE_PRIVATE).getBoolean("on",false))
            overlay.record(result == VoiceOverlay36.Result.ACCEPTED,elapsed,up);
        else overlay.clear();
        return result;
    }
    static final WakeTrace trace = new WakeTrace();
    private static final android.os.Handler traceTimer = new android.os.Handler(android.os.Looper.getMainLooper());
    static void clearTrace() {
        traceTimer.removeCallbacksAndMessages(null);
        trace.clear();
    }
    static void beginTrace() {
        clearTrace();
        trace.begin(SystemClock.elapsedRealtime());
        traceTimer.postDelayed(BridgeService::clearTrace,120000);
    }
    private void mark(String step) { trace.step(SystemClock.elapsedRealtime(),step); }

    @Override protected void dump(java.io.FileDescriptor fd,java.io.PrintWriter out,String[] args) {
        if (args != null && args.length == 1 && "wake-trace".equals(args[0]))
            out.println(trace.report(SystemClock.elapsedRealtime()));
        else if (args != null && args.length == 1 && "circle-trace".equals(args[0]))
            out.println(lastCircleTrace);
        else if (args != null && args.length == 1 && "proxy-result".equals(args[0]))
            out.println(FlClash.report());
        else if (args != null && args.length == 1 && "proxy-arm".equals(args[0]))
            out.println(FlClash.arm());
    }
    private SharedPreferences prefs;
    private MicPolicy policy;
    private long launched, launchUptime;
    private int assistantWindow = -1;

    @Override protected void onServiceConnected() {
        overlay.clear();
        clearTrace();
        calibration.clear();
        BridgeService previous = active.get();
        if (previous != null && previous != this) previous.retire();
        owner.bind(token);
        active = new java.lang.ref.WeakReference<>(this);
        connected = false;
        prefs = getSharedPreferences("bridge", MODE_PRIVATE);
        BootPolicy.apply(this,prefs);
        prefs.registerOnSharedPreferenceChangeListener(this);
        configure();
    }

    private Set<String> blocked = Collections.emptySet();
    private final MicSource micSource = new MicSource();

    private void configure() {
        if (!owner.owns(token)) return;
        FlClash.reset();
        overlay.clear();
        if (!prefs.getBoolean("on",false)) { calibration.clear(); clearTrace(); }
        probeTimer.removeCallbacks(revertTransientProbe);
        transientProbeActive = false;
        lastCircleTrace = "NONE";
        cancel();
        blocked = new HashSet<>(prefs.getStringSet("blocked", Collections.emptySet()));
        setup.removeCallbacksAndMessages(null);
        connected = false;
        configurationFailed = false;
        configuring = true;
        if (pill != null) pill.update(false);
        installConfiguration(session.begin());
    }

    private void installConfiguration(Object id) {
        if (!owner.owns(token) || !session.current(id)) return;
        boolean success;
        try { success = applyFlags(); }
        catch (RuntimeException unavailable) { success = false; }
        if (!success) {
            int delay = session.retry(id);
            if (delay >= 0) setup.postDelayed(() -> installConfiguration(id),delay);
            else {
                configuring = false;
                configurationFailed = true;
                stopService(new Intent(this,BridgeMonitor.class));
            }
            return;
        }
        if (!session.ready(id,SystemClock.uptimeMillis())) return;
        configuring = false;
        connected = true;
        if (pillEnabled()) {
            if (pill == null) pill = new PillOverlay(this);
            pill.update(true);
        }
    }

    private boolean applyFlags() {
        android.accessibilityservice.AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return false;
        int flag = android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        if (prefs.getBoolean("on",false) || transientProbeActive) info.flags |= flag;
        else info.flags &= ~flag;
        int ids = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
        if (prefs.getBoolean("on",false) && prefs.getBoolean("dismiss",false)) info.flags |= ids;
        else info.flags &= ~ids;
        setServiceInfo(info);
        return true;
    }

    static boolean canProbeWindows() {
        BridgeService s = active.get();
        return connected && !configuring && !configurationFailed && s != null && owner.owns(s.token);
    }

    static boolean beginTransientWindowProbe() {
        BridgeService s = active.get();
        if (!canProbeWindows() || s.prefs == null) return false;
        if (s.prefs.getBoolean("on", false)) return true;
        s.transientProbeActive = true;
        s.probeTimer.removeCallbacks(s.revertTransientProbe);
        s.probeTimer.postDelayed(s.revertTransientProbe, TRANSIENT_PROBE_TIMEOUT_MS);
        try {
            if (s.applyFlags()) return true;
        } catch (RuntimeException unavailable) { /* Fall through to revert. */ }
        s.probeTimer.removeCallbacks(s.revertTransientProbe);
        s.transientProbeActive = false;
        return false;
    }

    private void recordCircleTrace(CircleSourcePolicy.SourceVerdict verdict, int attempt,
                                   long elapsedMs, String reasons) {
        lastCircleTrace = verdict.name() + " attempt=" + attempt + " elapsed=" + elapsedMs + "ms"
                + (reasons.isEmpty() ? "" : " reasons=" + reasons.trim());
    }

    static CircleProbeResult peekCircleSource(int attempt, long elapsedMs) {
        BridgeService s = active.get();
        if (s == null || !connected || !owner.owns(s.token)) {
            if (s != null) s.recordCircleTrace(CircleSourcePolicy.SourceVerdict.UNKNOWN, attempt, elapsedMs, "NOT_READY");
            return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.UNKNOWN, false);
        }
        return s.inspectCircleSource(attempt, elapsedMs);
    }

    static CircleSourcePolicy.SourceVerdict finishTransientWindowProbe() {
        BridgeService s = active.get();
        if (s == null || !connected || !owner.owns(s.token)) {
            if (s != null) s.endTransientWindowProbe();
            return CircleSourcePolicy.SourceVerdict.UNKNOWN;
        }
        try {
            return s.inspectCircleSource(1, 0L).verdict;
        } finally {
            s.endTransientWindowProbe();
        }
    }

    static void cancelTransientWindowProbe() {
        BridgeService s = active.get();
        if (s != null) s.endTransientWindowProbe();
    }

    private void endTransientWindowProbe() {
        probeTimer.removeCallbacks(revertTransientProbe);
        if (!transientProbeActive) return;
        transientProbeActive = false;
        if (owner.owns(token) && prefs != null) {
            try { applyFlags(); } catch (RuntimeException ignored) { }
        }
    }

    private boolean isOverlayBlocked(AccessibilityWindowInfo window, WindowGuard snapshot,
                                     Set<String> currentBlocked) {
        if (currentBlocked.isEmpty()) return false;
        AccessibilityNodeInfo overlayRoot = window.getRoot();
        if (overlayRoot == null) return false;
        try {
            String opkg = Objects.toString(overlayRoot.getPackageName(), null);
            return BlockedApps.valid(opkg) && snapshot.blocksOverlay(opkg);
        } finally {
            overlayRoot.recycle();
        }
    }

    private CircleProbeResult inspectCircleSource(int attempt, long elapsedMs) {
        Set<String> currentBlocked = prefs != null
                ? new HashSet<>(prefs.getStringSet("blocked", Collections.emptySet()))
                : blocked;
        WindowGuard snapshot = new WindowGuard(currentBlocked);
        boolean indeterminate = false;
        boolean imeSeen = false;
        StringBuilder reasons = new StringBuilder();
        List<AccessibilityWindowInfo> windows = null;
        try {
            windows = getWindows();
            if (windows == null || windows.isEmpty()) {
                recordCircleTrace(CircleSourcePolicy.SourceVerdict.UNKNOWN, attempt, elapsedMs, "NO_WINDOWS");
                return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.UNKNOWN, true);
            }
            for (AccessibilityWindowInfo window : windows) {
                int type = window.getType();
                if (type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    indeterminate = true;
                    imeSeen = true;
                    reasons.append("IME ");
                    continue;
                }
                if (type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) {
                    boolean ownedBySelf = pill != null && pill.owns(window.getId());
                    if (!ownedBySelf) {
                        if (isOverlayBlocked(window, snapshot, currentBlocked)) {
                            recordCircleTrace(CircleSourcePolicy.SourceVerdict.BLOCKED, attempt, elapsedMs, "A11Y_OVL_BLOCKED");
                            return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.BLOCKED, false);
                        }
                        android.graphics.Rect bounds = new android.graphics.Rect();
                        window.getBoundsInScreen(bounds);
                        boolean activeWin = window.isActive();
                        boolean focusedWin = window.isFocused();
                        int width = bounds.width();
                        int height = bounds.height();
                        if (!CircleSourcePolicy.isIgnorableAccessibilityOverlay(
                                false, false, activeWin, focusedWin, width, height)) {
                            indeterminate = true;
                            reasons.append("A11Y_OVL(").append(width).append('x').append(height)
                                    .append(activeWin ? ",A" : "")
                                    .append(focusedWin ? ",F" : "")
                                    .append(") ");
                        }
                    }
                    continue;
                }
                if (type != AccessibilityWindowInfo.TYPE_APPLICATION) {
                    if (isOverlayBlocked(window, snapshot, currentBlocked)) {
                        recordCircleTrace(CircleSourcePolicy.SourceVerdict.BLOCKED, attempt, elapsedMs, "SYS_OVL_BLOCKED");
                        return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.BLOCKED, false);
                    }
                    boolean activeWin = window.isActive();
                    boolean focusedWin = window.isFocused();
                    if (activeWin || focusedWin) {
                        indeterminate = true;
                        reasons.append("NON_APP(t=").append(type)
                                .append(activeWin ? ",A" : "")
                                .append(focusedWin ? ",F" : "")
                                .append(") ");
                    }
                    continue;
                }
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null) {
                    indeterminate = true;
                    reasons.append("APP_NO_ROOT(a=").append(window.isActive() ? 1 : 0)
                            .append(",f=").append(window.isFocused() ? 1 : 0).append(") ");
                    continue;
                }
                try {
                    if (root.getWindowId() != window.getId()) {
                        indeterminate = true;
                        reasons.append("APP_WIN_MISMATCH ");
                        continue;
                    }
                    snapshot.add(window.getId(), Objects.toString(root.getPackageName(), null));
                    if (snapshot.blockedDetected()) {
                        recordCircleTrace(CircleSourcePolicy.SourceVerdict.BLOCKED, attempt, elapsedMs, "APP_BLOCKED");
                        return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.BLOCKED, false);
                    }
                } finally {
                    root.recycle();
                }
            }
            if (snapshot.blockedDetected()) {
                recordCircleTrace(CircleSourcePolicy.SourceVerdict.BLOCKED, attempt, elapsedMs, "APP_BLOCKED");
                return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.BLOCKED, false);
            }
            if (indeterminate || !snapshot.safe()) {
                if (!snapshot.safe()) reasons.append("NOT_SAFE ");
                recordCircleTrace(CircleSourcePolicy.SourceVerdict.UNKNOWN, attempt, elapsedMs, reasons.toString());
                return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.UNKNOWN, !imeSeen);
            }
            recordCircleTrace(CircleSourcePolicy.SourceVerdict.SAFE, attempt, elapsedMs, "");
            return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.SAFE, false);
        } catch (IllegalStateException | SecurityException unavailable) {
            recordCircleTrace(CircleSourcePolicy.SourceVerdict.UNKNOWN, attempt, elapsedMs, "UNAVAILABLE");
            return new CircleProbeResult(CircleSourcePolicy.SourceVerdict.UNKNOWN, true);
        } finally {
            if (windows != null) for (AccessibilityWindowInfo w : windows) w.recycle();
        }
    }

    private boolean permits(boolean initial) { return permits(initial,false); }

    private boolean permits(boolean initial,boolean sharing) {
        if (!owner.owns(token) || locked() || !prefs.getBoolean("on",false)) return false;
        boolean required = sharing || !blocked.isEmpty();
        boolean mic = !sharing && prefs.getBoolean("mic",false);
        if (!required && !mic) return true;
        WindowGuard snapshot = windowsForSearch(false,sharing);
        boolean allowed = micSource.permits(snapshot,initial,required,sharing,mic);
        if (mic && !micSource.ready()) mark("MIC_SOURCE_SKIPPED");
        return allowed;
    }

    private PillOverlay pill;
    private boolean pillEnabled() {
        return connected && owner.owns(token) && prefs != null && prefs.getBoolean("on",false)
                && prefs.getBoolean("circle",false) && prefs.getBoolean("pill",false);
    }

    int pillSide() { return PillPlacement.side(prefs.getInt("pillSide",0)); }

    boolean raisedPill() { return prefs.getBoolean("raisedPill",false); }

    boolean pillVisible() {
        return pillEnabled() && !locked();
    }

    WindowGuard pillSnapshot() {
        long now = SystemClock.uptimeMillis();
        if (!pillVisible() || !AssistantDispatch.available() || calibration.active(now) || blocked.contains(GOOGLE)
                || (lastSearch >= 0 && now-lastSearch < 2000)) return null;
        return windowsForSearch(true,true);
    }

    void pillSearch(WindowGuard initial) {
        if (!pillVisible() || initial == null || !initial.safeForPill()) return;
        cancel();
        lastSearch = SystemClock.uptimeMillis();
        AssistantDispatch.Result result = GoogleSession.circle(this,() -> {
            if (!pillVisible() || blocked.contains(GOOGLE) || calibration.active(SystemClock.uptimeMillis()))
                return false;
            WindowGuard current = windowsForSearch(true,true);
            return current != null && current.sameSource(initial);
        });
        if (result != AssistantDispatch.Result.SEARCH_SENT) android.widget.Toast.makeText(this,result.label,0).show();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        if (pill != null) pill.update(pillEnabled());
    }

    private WindowGuard windowsForSearch(boolean pillMode,boolean sharing) {
        WindowGuard snapshot = new WindowGuard(blocked);
        List<AccessibilityWindowInfo> windows = null;
        try {
            windows = getWindows();
            if (windows == null || windows.isEmpty()) { mark("NO_WINDOWS"); return null; }
            for (AccessibilityWindowInfo window : windows) {
                if (window.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    mark("IME_PRESENT");
                    if (sharing || pillMode) return null;
                    snapshot.inputMethod();
                    continue;
                }
                if ((pillMode || sharing) && window.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) {
                    if (pill == null || !pill.owns(window.getId())) return null;
                    continue;
                }
                if (sharing && window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION
                        && (window.isActive() || window.isFocused())) return null;
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) {
                    if (!blocked.isEmpty()) {
                        AccessibilityNodeInfo overlayRoot = window.getRoot();
                        if (overlayRoot != null) {
                            try {
                                if (snapshot.blocksOverlay(Objects.toString(overlayRoot.getPackageName(), null))) {
                                    mark("OVERLAY_BLOCKED");
                                    return null;
                                }
                            } finally {
                                overlayRoot.recycle();
                            }
                        }
                    }
                    continue;
                }
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null) { mark("NO_APP_ROOT"); return null; }
                try {
                    if (root.getWindowId() != window.getId()) return null;
                    snapshot.add(window.getId(), Objects.toString(root.getPackageName(), null));
                } finally {
                    root.recycle();
                }
            }
            if (!snapshot.safe()) mark("NO_SAFE_APP");
            else if (!snapshot.singleSource()) mark("MULTIPLE_APPS");
            if (pillMode && !snapshot.safeForPill()) return null;
            return snapshot.safe() ? snapshot : null;
        } catch (IllegalStateException | SecurityException unavailable) {
            return null;
        } finally {
            if (windows != null) for (AccessibilityWindowInfo w : windows) w.recycle();
        }
    }

    private void cancel() {
        if (pill != null) pill.cancel();
        main.removeCallbacksAndMessages(null);
        ticket.cancel();
        stopMic();
    }

    // Ending mic work must not remove the already scheduled, guarded Vivo dismissal.
    private void stopMic() {
        if (policy != null) AssistantDispatch.record(AssistantDispatch.Result.MIC_SKIPPED);
        micSource.clear();
        policy = null;
        launched = launchUptime = 0;
        assistantWindow = -1;
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) { configure(); }
    @Override public void onInterrupt() {
        endTransientWindowProbe();
        lastCircleTrace = "NONE";
        if (owner.owns(token)) overlay.clear();
        cancel();
    }
    private void detach() {
        if (owner.release(token)) {
            active.clear();
            configurationFailed = false;
            configuring = false;
            connected = false;
            lastCircleTrace = "NONE";
            FlClash.reset();
            calibration.clear();
            overlay.clear();
            clearTrace();
            stopService(new Intent(this,BridgeMonitor.class));
        }
        retire();
    }

    private void retire() {
        endTransientWindowProbe();
        setup.removeCallbacksAndMessages(null);
        session.end();
        if (pill != null) pill.update(false);
        cancel();
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override public boolean onUnbind(Intent intent) {
        detach();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        detach();
        super.onDestroy();
    }
    // Launch first. A failed dismissal must never block the assistant.
    private void scheduleClose(int window) {
        if (window < 0) return;
        long started = SystemClock.elapsedRealtime();
        main.postDelayed(() -> closePanel(window,started),260);
        if (prefs.getBoolean("panelBack",false))
            main.postDelayed(() -> backIfStillCovered(window,started),720);
    }

    private void backIfStillCovered(int expected,long started) {
        if (!owner.owns(token) || locked() || !prefs.getBoolean("on",false)
                || !prefs.getBoolean("dismiss",false) || !prefs.getBoolean("panelBack",false)
                || blocked.contains("com.vivo.ai.copilot") || calibration.active(SystemClock.uptimeMillis())) return;
        List<AccessibilityWindowInfo> windows = null;
        AccessibilityNodeInfo root = null;
        try {
            windows = getWindows();
            if (windows == null) return;
            int focused = 0;
            boolean fullSystem = false;
            for (AccessibilityWindowInfo w : windows) {
                if (w.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD) return;
                if (!w.isFocused() && !w.isActive()) continue;
                focused++;
                if (w.getId()!=expected || !w.isFocused() || !w.isActive()
                        || w.getType()!=AccessibilityWindowInfo.TYPE_SYSTEM) return;
                android.graphics.Rect bounds = new android.graphics.Rect();
                w.getBoundsInScreen(bounds);
                android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
                fullSystem = bounds.width()>=screen.widthPixels*0.95 && bounds.height()>=screen.heightPixels*0.90;
            }
            if (!fullSystem || focused!=1 || !verifyPanel(expected) || locked()) return;
            root = getRootInActiveWindow();
            if (root == null || !root.refresh()) return;
            if (!DismissPolicy.singleBack(expected,root.getWindowId(),Objects.toString(root.getPackageName(),""),
                    focused,fullSystem,SystemClock.elapsedRealtime()-started)) return;
            mark(performGlobalAction(GLOBAL_ACTION_BACK) ? "BACK_SENT" : "BACK_REFUSED");
        } catch (IllegalStateException | SecurityException unavailable) {
            mark("BACK_UNAVAILABLE");
        } finally {
            if (root != null) root.recycle();
            if (windows != null) for (AccessibilityWindowInfo w : windows) w.recycle();
        }
    }

    private void closePanel(int window,long started) {
        if (!owner.owns(token) || locked() || !prefs.getBoolean("on",false)
                || !prefs.getBoolean("dismiss",false) || blocked.contains("com.vivo.ai.copilot")
                || calibration.active(SystemClock.uptimeMillis())
                || !verifyPanel(window)) { mark("PANEL_CHANGED"); return; }
        AccessibilityNodeInfo root = null;
        List<AccessibilityNodeInfo> matches = null;
        boolean attempted = false;
        try {
            root = getRootInActiveWindow();
            if (root == null || root.getWindowId()!=window
                    || !"com.vivo.ai.copilot".contentEquals(Objects.toString(root.getPackageName(),""))) return;
            matches = root.findAccessibilityNodeInfosByViewId(DismissPolicy.BACKDROP);
            if (matches != null && matches.size()==1) {
                AccessibilityNodeInfo node = matches.get(0);
                if (!node.refresh()) return;
                android.graphics.Rect bounds = new android.graphics.Rect();
                node.getBoundsInScreen(bounds);
                android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
                boolean full = bounds.width() >= screen.widthPixels*0.95
                        && bounds.height() >= screen.heightPixels*0.90;
                if (DismissPolicy.backdrop(node.getViewIdResourceName(),Objects.toString(node.getClassName(),""),
                        Objects.toString(node.getPackageName(),""),window,node.getWindowId(),
                        SystemClock.elapsedRealtime()-started,matches.size()==1,
                        node.isClickable() && node.isEnabled() && node.isVisibleToUser()
                                && !node.isEditable() && !node.isPassword(),full)
                        && verifyPanel(window) && !locked() && SystemClock.elapsedRealtime()-started<=450) {
                    attempted = true;
                    mark(node.performAction(AccessibilityNodeInfo.ACTION_CLICK) ? "PANEL_CLICK" : "CLICK_REFUSED");
                }
            }
            if (!attempted) mark("NO_BACKDROP");
        } catch (IllegalStateException | SecurityException stale) {
            mark("PANEL_STALE");
            return;
        } finally {
            if (matches != null) for (AccessibilityNodeInfo n : matches) n.recycle();
            if (root != null) root.recycle();
        }

    }

    // Called synchronously only for a classified overlay. Never send a global BACK.
    private boolean dismissIfSupported(String pkg, int window, long eventTime) {
        if (!prefs.getBoolean("dismiss",false)) return true;
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null || !root.refresh()) return false;
            if (!DismissPolicy.allow(pkg,window,Objects.toString(root.getPackageName(),null),
                    root.getWindowId(),SystemClock.uptimeMillis()-eventTime,true,!locked(),
                    prefs.getBoolean("on",false) && !blocked.contains(pkg))) return false;
            if (root.isVisibleToUser() && root.isEnabled() && root.getActionList().contains(
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_DISMISS)) {
                root.performAction(AccessibilityNodeInfo.ACTION_DISMISS);
            }
            return true;
        } catch (IllegalStateException | SecurityException stale) {
            return false;
        } finally {
            if (root != null) root.recycle();
        }
    }
    static final Calibration calibration = new Calibration();
    private long lastSearch = -1;

    static long version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(Calibration.PKG,0).getLongVersionCode();
        } catch (android.content.pm.PackageManager.NameNotFoundException | SecurityException missing) {
            return -1;
        }
    }

    private boolean searchEnabled() {
        return prefs.getBoolean("circle",false) && prefs.getBoolean("vtouch",false);
    }

    private boolean stillActive(int windowId) {
        AccessibilityNodeInfo current = null;
        try {
            current = getRootInActiveWindow();
            return current != null && current.refresh() && current.getWindowId() == windowId
                    && Calibration.PKG.equals(Objects.toString(current.getPackageName(),null));
        } catch (IllegalStateException | SecurityException unavailable) {
            return false;
        } finally {
            if (current != null) current.recycle();
        }
    }
    private void vtouch(AccessibilityEvent event, String cls) {
        long now = SystemClock.uptimeMillis();
        long age = now - event.getEventTime();
        if (age < 0 || age > 150 || event.getWindowId() < 0 || blocked.contains(Calibration.PKG)) return;
        boolean sampling = calibration.active(now);
        if (!sampling && (!searchEnabled() || !AssistantDispatch.available())) return;
        cancel();
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null || !root.refresh() || root.getWindowId() != event.getWindowId()
                    || !Calibration.PKG.equals(Objects.toString(root.getPackageName(),null))) return;
            long installed = version(this);
            if (sampling) {
                calibration.observe(now,event.getEventTime(),cls,installed);
                return;
            }
            if (installed <= 0 || installed != prefs.getLong("vtVersion",-1)
                    || (lastSearch >= 0 && now - lastSearch < 2000)
                    || blocked.contains(GOOGLE) || !VtouchPolicy.allow(Calibration.PKG,cls,
                    Collections.singleton(prefs.getString("vtClass","")),true,!locked(),false)
                    || !permits(true,true)) return;
            int windowId = event.getWindowId();
            lastSearch = now;
            long id = ticket.begin(SystemClock.elapsedRealtime());
            main.postDelayed(() -> {
                try {
                    if (!owner.owns(token) || calibration.active(SystemClock.uptimeMillis())
                            || !searchEnabled() || !ticket.current(id,SystemClock.elapsedRealtime())
                            || installed != version(this) || !permits(false,true)
                            || !stillActive(windowId) || locked() || SystemClock.uptimeMillis()-now > 600) return;
                    AssistantDispatch.Result result = GoogleSession.circle(this,() -> owner.owns(token) && !locked()
                            && searchEnabled() && !blocked.contains(GOOGLE)
                            && !calibration.active(SystemClock.uptimeMillis()) && installed == version(this)
                            && permits(false,true) && stillActive(windowId) && SystemClock.uptimeMillis()-now <= 600
                            && ticket.consume(id,SystemClock.elapsedRealtime(),true));
                    if (result != AssistantDispatch.Result.SEARCH_SENT) android.widget.Toast.makeText(this,result.label,0).show();
                } finally {
                    // Never clear a newer wake or search ticket.
                    ticket.consume(id,SystemClock.elapsedRealtime(),false);
                }
            },120);
            main.postDelayed(this::cancel,1000);
        } catch (IllegalStateException | SecurityException stale) {
            cancel();
        } finally {
            if (root != null) root.recycle();
        }
    }
    boolean proxyAllowed() {
        return owner.owns(token) && !blocked.contains(FlClash.PACKAGE) && !prefs.getBoolean("chatgpt",false)
                && !calibration.active(SystemClock.uptimeMillis()) && permits(false);
    }

    boolean locked() {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
        return keyguard == null || keyguard.isKeyguardLocked() || keyguard.isDeviceLocked()
                || power == null || !power.isInteractive();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!owner.owns(token) || prefs == null || !prefs.getBoolean("on", false)) {
            if (pill != null) pill.hide();
            cancel();
            return;
        }
        if (locked()) {
            // Screen-on may precede keyguard dismissal. Retain only the bounded
            // recovery window while the pill is absent; never show while locked.
            if (pill != null) pill.hideIfVisible();
            cancel();
            return;
        }
        if (!connected || !session.accepts(event.getEventTime())) return;
        if (pill != null && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            pill.recoverOnWindowEvent();
        String pkg = Objects.toString(event.getPackageName(), "");
        String cls = Objects.toString(event.getClassName(), "");
        long now = SystemClock.elapsedRealtime();
        boolean state = event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if (state && GOOGLE.equals(pkg) && !blocked.contains(pkg) && !calibration.active(SystemClock.uptimeMillis()))
            overlay.observe(now,SystemClock.uptimeMillis(),event.getEventTime(),event.getWindowId(),pkg,cls);
        if (!blocked.contains(pkg))
            trace.event(now,pkg,cls,state,SystemClock.uptimeMillis()-event.getEventTime(),event.getWindowId()>=0);
        if (Calibration.PKG.equals(pkg)) {
            if (state) vtouch(event,cls);
            return;
        }
        if (calibration.active(SystemClock.uptimeMillis())) { cancel(); return; }
        if (!GOOGLE.equals(pkg) && !GEMINI.equals(pkg)) {
            long age = SystemClock.uptimeMillis() - event.getEventTime();
            if (!state || age < 0 || age > 150 || event.getWindowId() < 0 || !AssistantDispatch.available()) return;
            if (CopilotPanel.candidate(pkg,cls)) {
                if (blocked.contains(pkg) || classifier.panel(now,pkg,cls,verifyPanel(event.getWindowId()))
                        == OriginWindowClassifier.Kind.IGNORE) return;
            } else if (classifier.classify(now, pkg, cls, true, blocked.contains(pkg)) == OriginWindowClassifier.Kind.IGNORE) return;
            cancel();
            mark("MATCH");
            if (blocked.contains(pkg) || !permits(true)) { mark("SOURCE_DENIED"); return; }
            String target = prefs.getBoolean("chatgpt",false) ? AppTrust.CHAT
                    : GoogleSession.selected(this) ? GOOGLE : GEMINI;
            if (blocked.contains(target) || (GEMINI.equals(target) && blocked.contains(GOOGLE))) {
                mark("TARGET_BLOCKED"); cancel(); return;
            }
            if (!AppTrust.trusted(this,target)) {
                mark(GEMINI.equals(target) ? "GEMINI_DENIED" : "TARGET_DENIED"); cancel(); return;
            }
            int panel = CopilotPanel.candidate(pkg,cls) && prefs.getBoolean("dismiss",false)
                    ? event.getWindowId() : -1;
            if (panel < 0 && !dismissIfSupported(pkg,event.getWindowId(),event.getEventTime())) {
                cancel(); return;
            }
            mark("QUEUED");
            main.postDelayed(this::cancel, 4000);
            long id = ticket.begin(now);
            if (!AppTrust.CHAT.equals(target) && FlClash.request(this,now)) {
                main.postDelayed(() -> launchOnce(id,target,panel),
                        ProxyNetworks.delay(now,SystemClock.elapsedRealtime()));
                if (GOOGLE.equals(target)) GoogleWarmup.request(this,() -> {});
                return;
            }
            if (!GOOGLE.equals(target)) {
                launchOnce(id,target,panel);
                return;
            }
            Runnable launch = () -> launchOnce(id,target,panel);
            main.postDelayed(launch, 150);
            GoogleWarmup.request(this, () -> main.post(launch));
            return;
        }
        if (policy == null || event.getEventTime() < launchUptime) return;
        if (!prefs.getBoolean("mic",false) || now < launched || now-launched >= 3000
                || !MicWindow.fresh(launchUptime,SystemClock.uptimeMillis(),event.getEventTime())) {
            stopMic();
            return;
        }
        if (!state && assistantWindow < 0) return;
        if (!MicWindow.matches(assistantWindow,event.getWindowId(),state,pkg,cls)
                || blocked.contains(pkg) || !AppTrust.trusted(this,pkg) || !permits(false) || !micSource.ready()) {
            stopMic();
            return;
        }
        assistantWindow = event.getWindowId();
        scan(pkg,event.getEventTime());
    }
    private boolean verifyPanel(int eventId) {
        AccessibilityNodeInfo root = null;
        AccessibilityWindowInfo window = null;
        try {
            root = getRootInActiveWindow();
            if (root == null || root.getWindowId()!=eventId) { mark("ROOT_MISMATCH"); return false; }
            window = root.getWindow();
            if (window == null) { mark("NO_WINDOW"); return false; }
            android.graphics.Rect bounds = new android.graphics.Rect();
            window.getBoundsInScreen(bounds);
            android.util.DisplayMetrics display = getResources().getDisplayMetrics();
            boolean full = bounds.width() >= display.widthPixels * 0.95
                    && bounds.height() >= display.heightPixels * 0.90;
            boolean system = window.getType()==AccessibilityWindowInfo.TYPE_SYSTEM;
            boolean named = "CopilotPanelWindow".contentEquals(Objects.toString(window.getTitle(),""));
            mark(system ? "SYSTEM" : "NON_SYSTEM");
            if (named) mark("PANEL_NAME");
            if (full) mark("FULL");
            if (window.isFocused()) mark("FOCUS");
            if (window.isActive()) mark("ACTIVE");
            return CopilotPanel.matches(eventId,root.getWindowId(),window.getId(),
                    Objects.toString(root.getPackageName(),""),window.isFocused(),window.isActive(),system,named,full);
        } catch (IllegalStateException | SecurityException e) {
            mark("WINDOW_UNAVAILABLE");
            return false;
        } finally {
            if (window != null) window.recycle();
            if (root != null) root.recycle();
        }
    }

    private void launchOnce(long id,String target,int panel) {
        long now = SystemClock.elapsedRealtime();
        if (AppTrust.CHAT.equals(target) != prefs.getBoolean("chatgpt",false)) return;
        if (!ticket.consume(id,now,owner.owns(token) && !calibration.active(SystemClock.uptimeMillis()))) return;
        if (!permits(false)) { cancel(); return; }
        try {
            mark("LAUNCH");
            if (!GOOGLE.equals(target)) {
                Intent app = getPackageManager().getLaunchIntentForPackage(target);
                if (app == null || app.getComponent() == null || !target.equals(app.getComponent().getPackageName())
                        || !AppTrust.trusted(this,target)) throw new ActivityNotFoundException();
                if (!permits(false) || SystemClock.elapsedRealtime()-now > LaunchTicket.MAX_AGE_MS) {
                    mark("STALE"); cancel(); return;
                }
                mark(GEMINI.equals(target) ? "GEMINI_APP" : "CHAT_APP");
                startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                mark("REQUEST_SENT");
                cancel();
                scheduleClose(panel);
                return;
            }
            launchUptime = SystemClock.uptimeMillis();
            if (OverlayPolicy.supported(android.os.Build.VERSION.SDK_INT,android.os.Build.MODEL,false)) {
                VoiceOverlay36.Result result = requestOverlay(this);
                mark("SESSION_"+result.name());
                if (result != VoiceOverlay36.Result.ACCEPTED) {
                    Diagnostics.update(this,ErrorHistory.Kind.VOICE);
                    cancel();
                    android.widget.Toast.makeText(this,"助手会话未启动 · "+result.name(),0).show();
                    return;
                }
            } else if (!GoogleSession.voice(this)) {
                cancel();
                android.widget.Toast.makeText(this,"系统未接受助手会话",0).show();
                return;
            }
            mark("REQUEST_SENT");
            scheduleClose(panel);
            if (prefs.getBoolean("mic", false) && !micSource.ready()) {
                AssistantDispatch.record(AssistantDispatch.Result.MIC_SOURCE_SKIPPED);
            } else if (prefs.getBoolean("mic", false)) {
                launched = now;
                policy = new MicPolicy();
                policy.arm(now);
                AssistantDispatch.record(AssistantDispatch.Result.MIC_PENDING);
            } else {
                AssistantDispatch.record(AssistantDispatch.Result.NATIVE_VOICE);
            }
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            mark("LAUNCH_DENIED");
            cancel();
            android.widget.Toast.makeText(this, prefs.getBoolean("chatgpt",false)
                    ? "无法打开 ChatGPT，请检查官方应用。" : "无法打开 Google 语音助手，请检查 Google 应用。", 0).show();
        }
    }

    // Reject incomplete snapshots. A second eligible button could be outside the budget.
    private void scan(String pkg,long eventTime) {
        ArrayList<AccessibilityNodeInfo> nodes = new ArrayList<>();
        ArrayList<MicCandidateSelector.Candidate> attrs = new ArrayList<>();
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return;
            nodes.add(root);
            // The Vivo panel can still have focus before the scheduled dismissal.
            if (root.getWindowId() != assistantWindow) return;
            for (int i=0; i<nodes.size(); i++) {
                AccessibilityNodeInfo node = nodes.get(i);
                if (node.getWindowId()!=assistantWindow || !pkg.equals(Objects.toString(node.getPackageName(),""))
                        || node.isPassword() || (node.isEditable() && node.isFocused())) {
                    stopMic();
                    return;
                }
                boolean eligible = !node.isEditable() && node.isVisibleToUser() && node.isEnabled() && node.isClickable();
                String label = eligible ? Objects.toString(node.getContentDescription(),"") : "";
                if (MicWindow.stopControl(label)) { stopMic(); return; }
                attrs.add(eligible ? new MicCandidateSelector.Candidate(pkg,label,true,true,true,false) : null);
                int count = node.getChildCount();
                if (count > 200-nodes.size()) { stopMic(); return; }
                for (int j=0; j<count; j++) {
                    AccessibilityNodeInfo child = node.getChild(j);
                    if (child == null) { stopMic(); return; }
                    nodes.add(child);
                }
            }
            int index = MicCandidateSelector.select(attrs);
            if (index < 0) return;
            AccessibilityNodeInfo button = nodes.get(index);
            if (!permits(false) || !micSource.ready() || !AppTrust.trusted(this,pkg) || !GoogleSession.selected(this)
                    || !prefs.getBoolean("mic",false) || prefs.getBoolean("chatgpt",false)
                    || !activeAssistant(pkg) || !button.refresh() || button.getWindowId()!=assistantWindow
                    || !button.isVisibleToUser() || button.isPassword() || button.isEditable()
                    || !pkg.equals(Objects.toString(button.getPackageName(),"")) || locked()
                    || !MicWindow.fresh(launchUptime,SystemClock.uptimeMillis(),eventTime)) {
                stopMic();
                return;
            }
            long now = SystemClock.elapsedRealtime();
            if (now >= launched && now-launched < 3000 && policy.tryConsume(now,pkg,
                    Objects.toString(button.getContentDescription(),""),button.isClickable(),button.isEnabled())) {
                stopMic();
                boolean sent = button.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                AssistantDispatch.record(sent ? AssistantDispatch.Result.MIC_SENT : AssistantDispatch.Result.MIC_FAILED);
                mark(sent ? "MIC_CLICK_SENT" : "MIC_CLICK_REFUSED");
            }
        } catch (IllegalStateException | SecurityException stale) {
            stopMic();
        } finally {
            for (AccessibilityNodeInfo node : nodes) node.recycle();
        }
    }

    private boolean activeAssistant(String pkg) {
        AccessibilityNodeInfo active = getRootInActiveWindow();
        if (active == null) return false;
        AccessibilityWindowInfo window = null;
        try {
            if (!active.refresh() || active.getWindowId()!=assistantWindow
                    || !pkg.equals(Objects.toString(active.getPackageName(),""))) return false;
            window = active.getWindow();
            return window != null && window.getId()==assistantWindow && window.isActive() && window.isFocused()
                    && window.getType()==AccessibilityWindowInfo.TYPE_APPLICATION;
        } finally {
            if (window != null) window.recycle();
            active.recycle();
        }
    }
}
