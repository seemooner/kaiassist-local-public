package io.github.seemooner.kaiassistlocal;

import android.app.KeyguardManager;
import android.content.Context;
import android.os.*;
import android.service.voice.VoiceInteractionSession;

/** Android 16 IVoiceInteractionManagerService.aidl, third declaration.
 * Fixed request only. No caller-provided flags, arguments, attribution or transaction IDs.
 */
final class VoiceOverlay36 {
    private static final String DESCRIPTOR = "com.android.internal.app.IVoiceInteractionManagerService";
    enum Result { UNAVAILABLE, LOCKED, NOT_GOOGLE, DENIED, UNSUPPORTED, ERROR, REJECTED, ACCEPTED }

    static Result request(Context context) {
        if (!OverlayPolicy.supported(Build.VERSION.SDK_INT,Build.MODEL,false)) return Result.UNAVAILABLE;
        int flags = VoiceInteractionSession.SHOW_SOURCE_ASSIST_GESTURE;
        if (!OverlayPolicy.voiceOnly(flags,flags,VoiceInteractionSession.SHOW_WITH_ASSIST,
                VoiceInteractionSession.SHOW_WITH_SCREENSHOT)) return Result.DENIED;
        Parcel in = Parcel.obtain(), out = Parcel.obtain();
        try {
            IBinder service = (IBinder) Class.forName("android.os.ServiceManager")
                    .getMethod("getService",String.class).invoke(null,"voiceinteraction");
            if (service == null || !DESCRIPTOR.equals(service.getInterfaceDescriptor())) return Result.UNAVAILABLE;
            if (!AppTrust.trusted(context,AppTrust.GOOGLE) || !GoogleSession.selected(context))
                return Result.NOT_GOOGLE;
            KeyguardManager guard = context.getSystemService(KeyguardManager.class);
            PowerManager power = context.getSystemService(PowerManager.class);
            if (guard == null || guard.isDeviceLocked() || guard.isKeyguardLocked()
                    || power == null || !power.isInteractive()) return Result.LOCKED;
            Bundle args = new Bundle();
            args.putLong("invocation_time_ms",SystemClock.elapsedRealtime());
            args.putInt("invocation_type",6);
            in.writeInterfaceToken(DESCRIPTOR);
            in.writeStrongBinder(null);
            in.writeTypedObject(args,0);
            in.writeInt(flags);
            in.writeString(null);
            if (!service.transact(IBinder.FIRST_CALL_TRANSACTION+2,in,out,0)) return Result.UNSUPPORTED;
            out.readException();
            if (out.dataAvail()!=4) return Result.ERROR;
            return out.readInt()==1 ? Result.ACCEPTED : Result.REJECTED;
        } catch (SecurityException denied) {
            return Result.DENIED;
        } catch (ReflectiveOperationException | RemoteException | RuntimeException | LinkageError unavailable) {
            return Result.ERROR;
        } finally {
            in.recycle();
            out.recycle();
        }
    }
}
