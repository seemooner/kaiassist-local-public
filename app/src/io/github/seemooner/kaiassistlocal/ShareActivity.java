package io.github.seemooner.kaiassistlocal;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Forwards one explicitly approved image to Gemini without storing a local copy. */
public final class ShareActivity extends ThemedActivity {
    private static final String GEMINI = "com.google.android.apps.bard";
    private static final AtomicBoolean loading = new AtomicBoolean();
    private byte[] approved;
    private int selectedPreset = 1;
    private String draftPrompt;
    private EditText promptInput;
    private TextView presetValue, previewText;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (saved != null) {
            selectedPreset = SharePromptPolicy.clampIndex(saved.getInt("selectedPreset", 1));
            draftPrompt = saved.getString("draftPrompt");
        }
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
            if (image == null || !ShareInputPolicy.allow(incoming.getAction(), image.getScheme(),
                    image.getEncodedAuthority(), incoming.getType(), readOnly, count)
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

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("selectedPreset", selectedPreset);
        if (promptInput != null) {
            out.putString("draftPrompt", promptInput.getText().toString());
        } else if (draftPrompt != null) {
            out.putString("draftPrompt", draftPrompt);
        }
    }

    @Override protected void onDestroy() {
        approved = null;
        super.onDestroy();
    }

    private void preview(Uri image) {
        try {
            String mime = getContentResolver().getType(image);
            if (!ShareInputPolicy.allow(Intent.ACTION_SEND, image.getScheme(), image.getEncodedAuthority(), mime, true, 1)
                    || !mime.equalsIgnoreCase(getIntent().getType())) throw new IOException();
            byte[] data;
            try (java.io.InputStream stream = getContentResolver().openInputStream(image)) {
                data = PhotoBytes.read(stream, PhotoBytes.LIMIT);
            }
            String[] decodedMime = new String[1];
            Bitmap bitmap = ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data)), (decoder, info, source) -> {
                        if (!mime.equalsIgnoreCase(info.getMimeType()))
                            throw new IllegalArgumentException("Unexpected image type");
                        decodedMime[0] = info.getMimeType().toLowerCase(Locale.ROOT);
                        int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        decoder.setTargetSampleSize(1 + (max - 1) / 768);
                    });
            String canonicalMime = decodedMime[0] != null ? decodedMime[0] : mime.toLowerCase(Locale.ROOT);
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
        Diagnostics.update(this, ErrorHistory.Kind.PHOTO);
        toast("无法读取图片，请选择不超过 16 MiB 的照片。");
        finish();
    }

    private void showEditor(String mime, Bitmap bitmap) {
        LinearLayout panel = UiWidgets.rootPanel(this, tokens);

        LinearLayout imageCard = UiWidgets.card(this, tokens);
        LinearLayout imageWrap = new LinearLayout(this);
        imageWrap.setOrientation(LinearLayout.VERTICAL);
        imageWrap.setPadding(dp(12), dp(12), dp(12), dp(12));
        ImageView photo = new ImageView(this);
        photo.setImageBitmap(bitmap);
        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photo.setContentDescription("将分享的原图预览");
        imageWrap.addView(photo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        imageCard.addView(imageWrap);
        panel.addView(imageCard);

        UiWidgets.addGap(this, panel, UiTokens.GAP);
        panel.addView(UiWidgets.riskBanner(this, tokens,
                "隐私与发送说明：确认后将原图和指令交给官方 Gemini，图片可能含位置等元数据并由 Google 云端处理。部分版本接收后不会自动填入文字，到达 Gemini 后可能需要手动粘贴。应用不会自动发送对话。"));

        panel.addView(UiWidgets.sectionTitle(this, tokens, "修图指令"));
        LinearLayout editCard = UiWidgets.card(this, tokens);

        String[] names = SharePromptPolicy.names();
        LinearLayout presetRow = UiWidgets.actionRow(this, tokens, null,
                "修图预设", "切换前若已修改内容会先弹窗确认", names[selectedPreset], true,
                () -> choosePreset(names));
        presetValue = findTrailingText(presetRow, names[selectedPreset]);
        editCard.addView(presetRow);
        editCard.addView(UiWidgets.divider(this, tokens));

        LinearLayout inputWrap = new LinearLayout(this);
        inputWrap.setOrientation(LinearLayout.VERTICAL);
        inputWrap.setPadding(dp(14), dp(12), dp(14), dp(14));

        promptInput = new EditText(this);
        promptInput.setId(android.R.id.edit);
        promptInput.setHint("输入修图要求");
        promptInput.setMinLines(3);
        promptInput.setGravity(Gravity.TOP | Gravity.START);
        promptInput.setTextSize(14.5f);
        promptInput.setTextColor(colors.ink);
        promptInput.setHintTextColor(colors.muted);
        promptInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        promptInput.setBackground(UiWidgets.rounded(this, tokens.base.paper, tokens.divider, 12));
        promptInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        promptInput.setFilterTouchesWhenObscured(true);
        String initial = draftPrompt != null ? draftPrompt : SharePromptPolicy.TOOLS[selectedPreset][1];
        promptInput.setText(initial);
        promptInput.setSelection(promptInput.length());
        inputWrap.addView(promptInput);

        UiWidgets.addGap(this, inputWrap, 10);
        TextView previewLabel = new TextView(this);
        previewLabel.setText("将发送的指令预览（仅内存，不写入日志）");
        previewLabel.setTextSize(12);
        previewLabel.setTypeface(Typeface.create("sans-serif-medium", 0));
        previewLabel.setTextColor(colors.muted);
        inputWrap.addView(previewLabel);
        UiWidgets.addGap(this, inputWrap, 4);

        previewText = new TextView(this);
        previewText.setTextSize(13);
        previewText.setTextColor(colors.ink);
        previewText.setLineSpacing(dp(2), 1f);
        previewText.setPadding(dp(10), dp(8), dp(10), dp(8));
        previewText.setBackground(UiWidgets.rounded(this, tokens.surfaceSoft, tokens.divider, 10));
        inputWrap.addView(previewText);
        updatePreview();

        promptInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                draftPrompt = s.toString();
                updatePreview();
            }
        });
        editCard.addView(inputWrap);
        panel.addView(editCard);

        UiWidgets.addGap(this, panel, 14);
        panel.addView(UiWidgets.primaryButton(this, tokens, "复制指令并前往 Gemini",
                () -> confirmShare(mime, true)));
        UiWidgets.addGap(this, panel, 8);
        panel.addView(UiWidgets.secondaryButton(this, tokens, "仅分享图片和指令（不复制）",
                () -> confirmShare(mime, false)));
        UiWidgets.addGap(this, panel, 8);
        panel.addView(UiWidgets.secondaryButton(this, tokens, "仅复制指令", this::copyOnly));
        UiWidgets.addGap(this, panel, 8);
        panel.addView(UiWidgets.secondaryButton(this, tokens, "关闭", this::finish));

        setContentView(UiWidgets.wrapScroll(this, panel, true));
    }

    private TextView findTrailingText(ViewGroup row, String expected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (child instanceof TextView && expected.equals(((TextView) child).getText().toString())) {
                return (TextView) child;
            }
            if (child instanceof ViewGroup) {
                TextView nested = findTrailingText((ViewGroup) child, expected);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private void updatePreview() {
        if (previewText == null || promptInput == null) return;
        String text = promptInput.getText().toString().trim();
        previewText.setText(text.isEmpty() ? "（尚未填写指令）" : text);
    }

    private void choosePreset(String[] names) {
        UiGuards.protect(new AlertDialog.Builder(this)
                .setTitle("选择修图预设")
                .setSingleChoiceItems(names, selectedPreset, (dialog, index) -> {
                    dialog.dismiss();
                    String current = promptInput.getText().toString();
                    if (SharePromptPolicy.needsOverwriteConfirm(current, selectedPreset, index)) {
                        UiGuards.protect(new AlertDialog.Builder(this)
                                .setTitle("替换当前修图指令？")
                                .setMessage("切换为「" + names[index] + "」将覆盖你已编辑的指令内容。")
                                .setNegativeButton("保留当前内容", null)
                                .setPositiveButton("确认替换", (d, w) -> applyPreset(names, index))
                                .show(), true);
                    } else {
                        applyPreset(names, index);
                    }
                }).setNegativeButton("取消", null).show(), true);
    }

    private void applyPreset(String[] names, int index) {
        selectedPreset = SharePromptPolicy.clampIndex(index);
        if (presetValue != null) presetValue.setText(names[selectedPreset]);
        promptInput.setText(SharePromptPolicy.TOOLS[selectedPreset][1]);
        promptInput.setSelection(promptInput.length());
        promptInput.requestFocus();
    }

    private void copyOnly() {
        String text = promptInput.getText().toString().trim();
        if (text.isEmpty()) { toast("请填写修图指令"); return; }
        copySensitive(text);
        toast("已复制到剪贴板（系统 13+ 已标记为敏感内容以减少预览暴露，无法保证剪贴板保密）");
    }

    private void copySensitive(String text) {
        ClipData data = ClipData.newPlainText("修图指令", text);
        if (Build.VERSION.SDK_INT >= 33) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            data.getDescription().setExtras(extras);
        }
        getSystemService(android.content.ClipboardManager.class).setPrimaryClip(data);
    }

    private void confirmShare(String mime, boolean copyBeforeSend) {
        String text = promptInput.getText().toString().trim();
        if (SharePromptPolicy.isIncomplete(text)) {
            toast("请补充完整的修图要求");
            return;
        }
        String title = copyBeforeSend ? "复制指令并将原图交给 Gemini？" : "将原图及以下指令交给 Gemini？";
        String clipNote = copyBeforeSend
                ? "确认后会将指令写入系统剪贴板（Android 13+ 已标记敏感以减少预览暴露，但不承诺剪贴板绝对保密），方便到达 Gemini 后粘贴。\n\n"
                : "不会修改剪贴板。\n\n";
        UiGuards.protect(new AlertDialog.Builder(this).setTitle(title)
                .setMessage("Gemini 可能由已核验签名的 Google 应用读取此图。图片与元数据可能上传至 Google 云端。\n\n"
                        + clipNote + text)
                .setNegativeButton("取消", null)
                .setPositiveButton(copyBeforeSend ? "复制并分享" : "确认分享", (dialog, which) -> {
                    if (approved == null || isFinishing() || isDestroyed()) return;
                    if (copyBeforeSend) copySensitive(text);
                    send(mime, text);
                }).show(), true);
    }

    private void send(String mime, String text) {
        if (approved == null || isFinishing() || isDestroyed()) return;
        if (!AppTrust.trusted(this, GEMINI)) {
            toast("未找到签名匹配的 Gemini，已停止分享。");
            return;
        }
        Uri image = PhotoProvider.publish(this, mime, approved);
        Intent outgoing = new Intent(Intent.ACTION_SEND).setPackage(GEMINI).setType(mime)
                .putExtra(Intent.EXTRA_STREAM, image).putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        outgoing.setClipData(ClipData.newRawUri("image", image));
        try {
            // Gemini may delegate attachment reading to the signed Google application.
            // Only the user-approved snapshot gets a temporary read grant.
            if (AppTrust.trusted(this, AppTrust.GOOGLE))
                grantUriPermission(AppTrust.GOOGLE, image, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(outgoing);
            approved = null;
            finish();
        } catch (RuntimeException unavailable) {
            PhotoProvider.expire(this, image);
            toast("无法分享，请检查 Gemini 是否已安装，或复制指令后在 Gemini 中手动添加照片。");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
