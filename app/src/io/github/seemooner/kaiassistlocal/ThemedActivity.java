package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.WindowInsetsController;
import android.widget.*;

abstract class ThemedActivity extends Activity {
    Palette colors;
    UiTokens tokens;
    int mode;

    @Override protected void onCreate(Bundle state) {
        mode = getSharedPreferences("appearance",MODE_PRIVATE).getInt("mode",0);
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        colors = new Palette(mode,night);
        tokens = new UiTokens(colors);
        boolean home = this instanceof HomeActivity;
        setTheme(home ? (colors.dark ? android.R.style.Theme_Material_NoActionBar
                        : android.R.style.Theme_Material_Light_NoActionBar)
                : (colors.dark ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light));
        super.onCreate(state);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(colors.paper));
        getWindow().setStatusBarColor(colors.paper);
        getWindow().setNavigationBarColor(colors.paper);
    }

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        WindowInsetsController bars = getWindow().getDecorView().getWindowInsetsController();
        int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (bars != null) bars.setSystemBarsAppearance(colors.dark ? 0 : mask,mask);
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    void heading(LinearLayout panel, String label) {
        TextView title = new TextView(this);
        title.setText(label);
        title.setAccessibilityHeading(true);
        title.setTextSize(17);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        title.setTextColor(colors.accent);
        title.setPadding(0,dp(22),0,dp(8));
        panel.addView(title);
    }
}
