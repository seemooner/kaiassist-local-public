package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.net.Uri;
import java.util.concurrent.atomic.AtomicBoolean;

final class GoogleWarmup {
    private static final AtomicBoolean busy = new AtomicBoolean();
    private static final Uri PROBE = Uri.parse(
        "content://com.google.android.googlequicksearchbox.GsaPublicContentProvider/publicvalue/lens_oem_availability");

    static void request(Context context, Runnable ready) {
        if (!busy.compareAndSet(false,true)) return;
        Context app = context.getApplicationContext();
        ContentResolver resolver = app.getContentResolver();
        new Thread(() -> {
            try {
                android.content.pm.ProviderInfo provider = app.getPackageManager()
                        .resolveContentProvider(PROBE.getAuthority(),0);
                if (provider == null || !AppTrust.GOOGLE.equals(provider.packageName)
                        || provider.applicationInfo == null
                        || !AppTrust.trusted(app,AppTrust.GOOGLE,provider.applicationInfo.uid)) return;
                try (ContentProviderClient client = resolver.acquireUnstableContentProviderClient(PROBE)) {
                    if (client != null) client.getType(PROBE);
                }
            } catch (Exception unavailable) {
                // Provider is optional. A normal assistant request can still succeed.
            } finally {
                busy.set(false);
                ready.run();
            }
        }, "google-warmup").start();
    }
}
