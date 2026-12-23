package io.github.seemooner.kaiassistlocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.ImageDecoder;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.WindowManager;
import android.widget.*;
import java.io.IOException;

/** Forwards one explicitly approved image to Gemini without storing a local copy. */
public final class ShareActivity extends ThemedActivity {
    private static final String GEMINI = "com.google.android.apps.bard";
    private static final String[][] TOOLS = {
        {"智能消除", "请移除画面中的指定物体，自然补全背景。需要移除的是"},
        {"消除路人", "请移除背景中的路人，保留主体，自然补全背景。"},
        {"背景替换", "请保留主体和边缘细节，匹配环境光。将背景换成"},
        {"局部重绘", "请只修改指定区域，保持其他区域不变。具体要求是"},
        {"老照片修复", "请修复划痕、污渍和褪色，保留人物原貌和年代感。"},
        {"照片增强", "请自然改善曝光、色彩和清晰度，保留真实纹理。"},
        {"风格转换", "请保留人物特征和原构图，将图片转换为"},
        {"智能扩图", "请自然延伸画面边缘，保持原图内容和透视关系。"},
        {"自定义修图", ""}
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        Uri image;
        try {
            Intent incoming = getIntent();
            image = incoming.getParcelableExtra(Intent.EXTRA_STREAM);
            ClipData clip = incoming.getClipData();
            int count = clip == null ? 1 : clip.getItemCount();
            int flags = incoming.getFlags();
            boolean readOnly = (flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
                    && (flags & (Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)) == 0;
            if (image == null || !ShareInputPolicy.allow(incoming.getAction(),image.getScheme(),
                    image.getEncodedAuthority(),incoming.getType(),readOnly,count)
                    || (clip != null && (!image.equals(clip.getItemAt(0).getUri())
                    || clip.getItemAt(0).getIntent() != null))
                    || (incoming.getData() != null && !image.equals(incoming.getData()))
                    || checkUriPermission(image, android.os.Process.myPid(), android.os.Process.myUid(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                unavailable();
                return;
            }
        } catch (RuntimeException malformed) {
            unavailable();
            return;
        }
        setTitle("Gemini 修图");
        setContentView(new ProgressBar(this));
        if (!loading.compareAndSet(false, true)) {
            unavailable();
            return;
        }
        try {
            new Thread(() -> preview(image), "photo-preview").start();
        } catch (Throwable failed) {
            loading.set(false);
            throw failed;
        }
    }

    private static final java.util.concurrent.atomic.AtomicBoolean loading = new java.util.concurrent.atomic.AtomicBoolean();
    private byte[] approved;

    @Override protected void onDestroy() {
        approved = null;
        super.onDestroy();
    }

    private void preview(Uri image) {
        try {
            String mime = getContentResolver().getType(image);
            if (!ShareInputPolicy.allow(Intent.ACTION_SEND,image.getScheme(),image.getEncodedAuthority(),mime,true,1)
                    || !mime.equalsIgnoreCase(getIntent().getType())) throw new IOException();
            byte[] data;
            try (java.io.InputStream stream = getContentResolver().openInputStream(image)) {
                data = PhotoBytes.read(stream,PhotoBytes.LIMIT);
            }
            String[] decodedMime = new String[1];
            Bitmap bitmap = ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data)), (decoder, info, source) -> {
                        if (!mime.equalsIgnoreCase(info.getMimeType()))
                            throw new IllegalArgumentException("Unexpected image type");
                        decodedMime[0] = info.getMimeType().toLowerCase(java.util.Locale.ROOT);
                        int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        decoder.setTargetSampleSize(1 + (max - 1) / 768);
                    });
            String canonicalMime = decodedMime[0] != null ? decodedMime[0] : mime.toLowerCase(java.util.Locale.ROOT);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                approved = data;
                showEditor(canonicalMime, bitmap);
            });
        } catch (IOException | RuntimeException invalid) {
            runOnUiThread(this::unavailable);
        } finally {
            loading.set(false);
        }
    }

    private void unavailable() {
        if (isDestroyed() || isFinishing()) return;
        Diagnostics.update(this,ErrorHistory.Kind.PHOTO);
        toast("无法读取图片，请选择不超过 16 MiB 的照片。");
        finish();
    }

    private void showEditor(String mime, Bitmap bitmap) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad, pad, pad, pad);
        scroll.addView(panel);
        ImageView photo = new ImageView(this);
        photo.setImageBitmap(bitmap);
        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photo.setContentDescription("将分享的原图预览");
        panel.addView(photo, -1, pad * 11);
        TextView notice = new TextView(this);
        notice.setText("确认后将原图和指令交给 Gemini，照片可能包含位置等元数据并由 Google 云端处理。若需保留指令，请先复制。分享后本页关闭。");
        panel.addView(notice);
        EditText prompt = new EditText(this);
        prompt.setHint("输入修图要求");
        prompt.setMinLines(3);
        prompt.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        prompt.setText(TOOLS[1][1]);
        String[] names = new String[TOOLS.length];
        for (int i = 0; i < names.length; i++) names[i] = TOOLS[i][0];
        Button choose = new Button(this);
        choose.setText("选择修图预设（当前为消除路人）");
        choose.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("选择预设将替换当前指令")
                .setItems(names, (dialog, index) -> {
                    choose.setText("选择修图预设（当前为" + names[index] + "）");
                    prompt.setText(TOOLS[index][1]);
                    prompt.setSelection(prompt.length());
                    prompt.requestFocus();
                }).show());
        panel.addView(choose);
        panel.addView(prompt);
        Button copy = new Button(this);
        copy.setText("复制指令到剪贴板");
        copy.setOnClickListener(v -> {
            String text = prompt.getText().toString().trim();
            if (text.isEmpty()) { toast("请填写修图指令"); return; }
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("修图指令", text));
            toast("已复制");
        });
        panel.addView(copy);
        Button share = new Button(this);
        share.setText("交给 Gemini");
        share.setOnClickListener(v -> {
            String text = prompt.getText().toString().trim();
            if (text.isEmpty() || text.equals(TOOLS[0][1]) || text.equals(TOOLS[2][1])
                    || text.equals(TOOLS[3][1]) || text.equals(TOOLS[6][1])) {
                toast("请补充完整的修图要求");
                return;
            }
            AlertDialog consent = new AlertDialog.Builder(this).setTitle("将原图及以下指令交给 Gemini？")
                    .setMessage("Gemini 可能由已核验签名的 Google 应用读取此图。图片可能上传至 Google 云端。\n\n"+text).setNegativeButton("取消", null)
                    .setPositiveButton("确认分享", (dialog, which) -> send(mime, text)).show();
            consent.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            consent.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
        });
        panel.addView(share);
        Button cancel = new Button(this);
        cancel.setText("关闭");
        cancel.setOnClickListener(v -> finish());
        panel.addView(cancel);
        setContentView(scroll);
    }

    private void send(String mime, String text) {
        if (approved == null || isFinishing() || isDestroyed()) return;
        if (!AppTrust.trusted(this,GEMINI)) {
            toast("未找到签名匹配的 Gemini，已停止分享。");
            return;
        }
        Uri image = PhotoProvider.publish(this,mime,approved);
        Intent outgoing = new Intent(Intent.ACTION_SEND).setPackage(GEMINI).setType(mime)
                .putExtra(Intent.EXTRA_STREAM, image).putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        outgoing.setClipData(ClipData.newRawUri("image", image));
        try {
            // Gemini may delegate attachment reading to the signed Google application.
            // Only the user-approved snapshot gets a temporary read grant.
            if (AppTrust.trusted(this,AppTrust.GOOGLE))
                grantUriPermission(AppTrust.GOOGLE,image,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(outgoing);
            approved = null;
            finish();
        } catch (RuntimeException unavailable) {
            PhotoProvider.expire(this,image);
            toast("无法分享，请检查 Gemini 是否已安装，或复制指令后在 Gemini 中手动添加照片。");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
