package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** Never forward caller-supplied data or grants. Recheck trust on each tap. */
public final class AssistantShortcut extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            if (state != null || !Intent.ACTION_MAIN.equals(getIntent().getAction())) return;
            String pkg = getIntent().getBooleanExtra("chat",false) ? AppTrust.CHAT : AppTrust.GEMINI;
            Intent target = getPackageManager().getLaunchIntentForPackage(pkg);
            if (target == null || target.getComponent() == null
                    || !pkg.equals(target.getComponent().getPackageName()) || !AppTrust.trusted(this,pkg)) {
                Toast.makeText(this,"助手不可用或签名校验失败",Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(target);
        } catch (RuntimeException unavailable) {
            Toast.makeText(this,"无法启动助手",Toast.LENGTH_SHORT).show();
        } finally { finish(); }
    }
}
