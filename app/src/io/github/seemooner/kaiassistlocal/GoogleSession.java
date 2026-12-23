package io.github.seemooner.kaiassistlocal;

import io.github.seemooner.kaiassistlocal.AssistantDispatch.Result;
import android.content.ComponentName;
import android.content.Context;
import android.os.*;
import android.provider.Settings;
import android.service.voice.VoiceInteractionSession;
import java.util.function.BooleanSupplier;

final class GoogleSession {
    static boolean voice(Context context) {
        if (!AssistantDispatch.voice(context)) return false;
        boolean accepted = reflect(context,null,null) == Result.SEARCH_SENT;
        if (!accepted) Diagnostics.update(context,ErrorHistory.Kind.VOICE);
        return accepted;
    }

    static Result circle(Context context,BooleanSupplier stillAllowed) {
        CircleGate gate = new CircleGate(SystemClock.elapsedRealtime());
        Result result;
        if (stillAllowed == null || !AssistantDispatch.circle(context))
            result = AssistantDispatch.available() ? Result.SEARCH_GUARD : Result.SEARCH_BUSY;
        else if (CircleGate.fixedRoute(Build.VERSION.SDK_INT,Build.MODEL))
            result = circle36(context,gate,stillAllowed);
        else result = reflect(context,gate,stillAllowed);
        AssistantDispatch.record(result);
        if (result != Result.SEARCH_SENT && result != Result.SEARCH_BUSY
                && result != Result.SEARCH_GUARD && result != Result.SEARCH_CHANGED)
            Diagnostics.update(context,ErrorHistory.Kind.SEARCH);
        return result;
    }

    private static boolean finalCheck(Context c,CircleGate gate,BooleanSupplier source) {
        return gate.take(SystemClock::elapsedRealtime,() -> AssistantDispatch.allowed(c,true),
                source,() -> AssistantDispatch.unlocked(c));
    }

    private static Bundle circleArgs() {
        Bundle args = new Bundle();
        args.putLong("invocation_time_ms",SystemClock.elapsedRealtime());
        args.putInt("omni.entry_point",1);
        args.putBoolean("micts_trigger",true);
        return args;
    }

    private static final int CIRCLE_FLAGS = VoiceInteractionSession.SHOW_SOURCE_ASSIST_GESTURE
            | VoiceInteractionSession.SHOW_WITH_ASSIST | VoiceInteractionSession.SHOW_WITH_SCREENSHOT;
    private static final String API = "com.android.internal.app.IVoiceInteractionManagerService";

    private static IBinder service() throws ReflectiveOperationException {
        return (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService",String.class).invoke(null,"voiceinteraction");
    }

    // Android 16 AIDL, method 3. Only reachable from a separately authorized circle.
    private static Result circle36(Context c,CircleGate gate,BooleanSupplier source) {
        Parcel in = Parcel.obtain(), out = Parcel.obtain();
        try {
            IBinder binder = service();
            if (binder == null || !API.equals(binder.getInterfaceDescriptor())) return Result.SEARCH_SERVICE;
            in.writeInterfaceToken(API);
            in.writeStrongBinder(null);
            in.writeTypedObject(circleArgs(),0);
            in.writeInt(CIRCLE_FLAGS);
            in.writeString(null);
            if (!finalCheck(c,gate,source)) return Result.SEARCH_CHANGED;
            if (!binder.transact(IBinder.FIRST_CALL_TRANSACTION+2,in,out,0)) return Result.SEARCH_API;
            out.readException();
            if (out.dataAvail()!=4) return Result.SEARCH_UNKNOWN;
            int value = out.readInt();
            return value == 1 ? Result.SEARCH_SENT : value == 0 ? Result.SEARCH_REJECTED : Result.SEARCH_UNKNOWN;
        } catch (SecurityException denied) {
            return Result.SEARCH_DENIED;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return Result.SEARCH_API;
        } catch (RemoteException | RuntimeException unknown) {
            return Result.SEARCH_UNKNOWN;
        } finally {
            in.recycle();
            out.recycle();
        }
    }

    static boolean selected(Context context) {
        try {
            String value = Settings.Secure.getString(context.getContentResolver(),"voice_interaction_service");
            ComponentName assistant = value == null ? null : ComponentName.unflattenFromString(value);
            return assistant != null && AppTrust.GOOGLE.equals(assistant.getPackageName());
        } catch (SecurityException unavailable) { return false; }
    }

    private static Result reflect(Context context,CircleGate gate,BooleanSupplier source) {
        try {
            boolean circle = gate != null;
            if (!AppTrust.trusted(context,AppTrust.GOOGLE) || !selected(context)) return Result.SEARCH_GUARD;
            Class<?> api = Class.forName(API);
            IBinder binder = service();
            if (binder == null) return Result.SEARCH_SERVICE;
            Object target = Class.forName(API+"$Stub").getMethod("asInterface",IBinder.class).invoke(null,binder);
            if (target == null) return Result.SEARCH_SERVICE;
            Bundle args = circle ? circleArgs() : new Bundle();
            int flags = circle ? CIRCLE_FLAGS : VoiceInteractionSession.SHOW_SOURCE_ASSIST_GESTURE;
            if (!circle) {
                args.putLong("invocation_time_ms",SystemClock.elapsedRealtime());
                args.putInt("invocation_type",6);
            }
            java.lang.reflect.Method method;
            try {
                method = api.getMethod("showSessionFromSession",IBinder.class,Bundle.class,int.class,String.class);
            } catch (NoSuchMethodException older) {
                method = api.getMethod("showSessionFromSession",IBinder.class,Bundle.class,int.class);
            }
            if (circle ? !finalCheck(context,gate,source) : !AssistantDispatch.allowed(context,false))
                return Result.SEARCH_CHANGED;
            Object answer = method.getParameterCount() == 4 ? method.invoke(target,null,args,flags,null)
                    : method.invoke(target,null,args,flags);
            return Boolean.TRUE.equals(answer) ? Result.SEARCH_SENT : Result.SEARCH_REJECTED;
        } catch (java.lang.reflect.InvocationTargetException failure) {
            return failure.getCause() instanceof SecurityException ? Result.SEARCH_DENIED : Result.SEARCH_UNKNOWN;
        } catch (SecurityException denied) {
            return Result.SEARCH_DENIED;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return Result.SEARCH_API;
        } catch (RuntimeException unknown) {
            return Result.SEARCH_UNKNOWN;
        }
    }
}
