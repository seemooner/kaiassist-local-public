package io.github.seemooner.kaiassistlocal;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.UUID;

/** One short-lived, read-only image. No filesystem or source URI access. */
public final class PhotoProvider extends ContentProvider {
    private static final long TTL = PhotoAccess.TTL_MS;
    private static volatile PhotoProvider.Snapshot active;

    private static final class Snapshot {
        final Uri uri;
        final String mime;
        final byte[] bytes;
        final long born = SystemClock.elapsedRealtime();
        Snapshot(Context c,String type,byte[] data) {
            uri = Uri.parse("content://" + c.getPackageName() + ".photo/" + UUID.randomUUID());
            mime = type;
            bytes = data;
        }
    }

    static Uri publish(Context c,String mime,byte[] bytes) {
        Context app = c.getApplicationContext();
        Snapshot previous = active;
        if (previous != null) expire(app,previous.uri);
        Snapshot next = new Snapshot(app,mime,bytes);
        active = next;
        Uri uri = next.uri;
        new Handler(Looper.getMainLooper()).postDelayed(() -> expire(app,uri),TTL);
        return uri;
    }

    static void expire(Context c,Uri uri) {
        Snapshot s = active;
        if (s == null || !s.uri.equals(uri)) return;
        active = null;
        try { c.revokeUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        catch (SecurityException denied) { /* No matching bytes remain. */ }
    }

    private Snapshot lookup(Uri uri) {
        Snapshot s = active;
        long now = SystemClock.elapsedRealtime();
        if (s == null || !s.uri.equals(uri) || !PhotoAccess.alive(s.born,now)) return null;
        int uid = Binder.getCallingUid();
        if (uid == android.os.Process.myUid())
            return PhotoAccess.allowed(true,active == s,s.born,SystemClock.elapsedRealtime(),true,false,false) ? s : null;
        long identity = Binder.clearCallingIdentity();
        try {
            Context context = getContext();
            boolean gemini = AppTrust.trusted(context,AppTrust.GEMINI,uid);
            boolean google = !gemini && AppTrust.trusted(context,AppTrust.GOOGLE,uid);
            // ContentProvider enforces the exact URI grant before this UID check.
            return PhotoAccess.allowed(s.uri.equals(uri),active == s,s.born,
                    SystemClock.elapsedRealtime(),false,gemini,google) ? s : null;
        }
        finally { Binder.restoreCallingIdentity(identity); }
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) {
        Snapshot s = lookup(uri);
        return s == null ? null : s.mime;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if (!PhotoAccess.allowMode(mode)) throw new FileNotFoundException();
        Snapshot s = lookup(uri);
        if (s == null) throw new FileNotFoundException();
        return openPipeHelper(uri,s.mime,null,s.bytes,(fd,u,m,opts,data) -> {
            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(fd)) {
                out.write(data);
            } catch (IOException closed) { /* Receiver cancelled. */ }
        });
    }

    @Override public Cursor query(Uri uri,String[] projection,String where,String[] args,String order) {
        Snapshot s = lookup(uri);
        if (s == null) return null;
        if (projection == null) projection = new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor rows = new MatrixCursor(projection);
        MatrixCursor.RowBuilder row = rows.newRow();
        for (String key : projection) {
            if (OpenableColumns.SIZE.equals(key)) row.add(s.bytes.length);
            else if (OpenableColumns.DISPLAY_NAME.equals(key)) {
                String ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(s.mime);
                row.add(ext == null ? "photo" : "photo."+ext);
            } else row.add(null);
        }
        return rows;
    }

    @Override public Uri insert(Uri u,ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u,ContentValues v,String w,String[] a) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u,String w,String[] a) { throw new UnsupportedOperationException(); }
}
