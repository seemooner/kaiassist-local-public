package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Toast;

/** Shared UI click-filtering and scoped settings-navigation guards. */
final class UiGuards {
    private UiGuards() {}

    static AlertDialog protect(AlertDialog dialog, boolean secure) {
        if (dialog == null) return null;
        if (secure && dialog.getWindow() != null) {
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (positive != null) positive.setFilterTouchesWhenObscured(true);
        return dialog;
    }

    static void openSettings(Context context, Intent intent, String fallbackToast) {
        if (intent.getComponent() == null && intent.getPackage() == null) {
            try {
                context.startActivity(new Intent(intent).setPackage("com.android.settings"));
                return;
            } catch (ActivityNotFoundException | SecurityException unavailable) { }
        }
        try {
            context.startActivity(intent);
        } catch (RuntimeException unavailable) {
            Toast.makeText(context, fallbackToast, Toast.LENGTH_LONG).show();
        }
    }
}
