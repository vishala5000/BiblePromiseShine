package com.biblepromiseshine.app;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private String lang;
    private final List<String> lines = new ArrayList<>();
    private String lockedPromise = "";
    private Typeface font;
    private TextView promiseText, appTitle, dateChip, todayLabel;
    private Button shareBtn, replayBtn;
    private View card, pickerRoot, mainRoot, langBtn;
    private WebView adWeb;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final ArgbEvaluator argb = new ArgbEvaluator();
    private String lastDay = "";
    private int step = 0;
    private Runnable shuffleTick;
    private ValueAnimator bgAnim;
    private static final int[] DELAYS = {60,60,60,60,60,60,60,60,60,60,60,60,60,60,60,60,80,100,130,170,220,290,380};
    private static final int[][] PAL = {
        {0xFF6A11CB, 0xFF2575FC}, {0xFF8E2DE2, 0xFFFF6A00},
        {0xFFDD2476, 0xFF4A00E0}, {0xFFFC466B, 0xFF3F5EFB}};

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("shine_prefs", MODE_PRIVATE);
        lang = prefs.getString("lang", null);

        promiseText = findViewById(R.id.promiseText);
        appTitle = findViewById(R.id.appTitle);
        dateChip = findViewById(R.id.dateChip);
        todayLabel = findViewById(R.id.todayLabel);
        shareBtn = findViewById(R.id.shareBtn);
        replayBtn = findViewById(R.id.replayBtn);
        card = findViewById(R.id.card);
        pickerRoot = findViewById(R.id.pickerRoot);
        mainRoot = findViewById(R.id.mainRoot);
        langBtn = findViewById(R.id.langBtn);
        adWeb = findViewById(R.id.adWeb);

        startGradient();
        findViewById(R.id.btnEn).setOnClickListener(v -> { setLang("en"); showMain(); });
        findViewById(R.id.btnKn).setOnClickListener(v -> { setLang("kn"); showMain(); });

        if (lang != null) showMain();
        else pickerRoot.setVisibility(View.VISIBLE);
    }

    private void setLang(String l) {
        lang = l;
        prefs.edit().putString("lang", l).apply();   // saved forever — never asked again
    }

    private boolean kn() { return "kn".equals(lang); }

    private void showMain() {
        pickerRoot.setVisibility(View.GONE);
        mainRoot.setVisibility(View.VISIBLE);
        mainRoot.setAlpha(0f);
        mainRoot.animate().alpha(1f).setDuration(500).start();

        loadLines();
        try { font = Typeface.createFromAsset(getAssets(), kn() ? "kannada.ttf" : "english.ttf"); }
        catch (Exception e) { font = Typeface.create("sans-serif-medium", Typeface.NORMAL); }
        promiseText.setTypeface(font);
        appTitle.setTypeface(font);
        shareBtn.setTypeface(font);
        dateChip.setTypeface(font);
        todayLabel.setTypeface(font);

        appTitle.setText(kn() ? "ಬೈಬಲ್ ವಾಗ್ದಾನ ಪ್ರಕಾಶ" : "Bible Promise Shine");
        todayLabel.setText(kn() ? "✨ ಇಂದಿನ ವಾಗ್ದಾನ ✨" : "✨ Today's Promise ✨");
        shareBtn.setText(kn() ? "📤 ಹಂಚಿಕೊಳ್ಳಿ" : "📤 Share Promise");
        updateDateChip();

        shareBtn.setOnClickListener(v -> sharePromise());
        replayBtn.setOnClickListener(v -> runShuffle());
        langBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Language / ಭಾಷೆ")
            .setItems(new String[]{"English", "ಕನ್ನಡ"}, (d, w) -> { setLang(w == 0 ? "en" : "kn"); recreate(); })
            .show());

        setupAds();
        runShuffle();
    }

    private void updateDateChip() {
        dateChip.setText(new SimpleDateFormat("EEEE, dd MMM yyyy",
                kn() ? new Locale("kn") : Locale.US).format(new Date()));
    }

    @Override protected void onResume() {
        super.onResume();
        if (lang != null && mainRoot.getVisibility() == View.VISIBLE
                && !todayKey().equals(lastDay)) {
            updateDateChip();
            runShuffle();   // new day → new locked promise
        }
    }

    private void loadLines() {
        lines.clear();
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(
                    getAssets().open(kn() ? "kannada.txt" : "english.txt"), StandardCharsets.UTF_8));
            String l;
            while ((l = br.readLine()) != null) { l = l.trim(); if (!l.isEmpty()) lines.add(l); }
            br.close();
        } catch (Exception ignored) {}
        if (lines.isEmpty()) lines.add(kn() ? "ದೇವರು ನಿನ್ನನ್ನು ಪ್ರೀತಿಸುತ್ತಾನೆ. — ಯೋಹಾನ 3:16" : "God loves you. — John 3:16");
    }

    private String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    // Deterministic per-date pick: shuffled permutation cycled by local day number.
    // Same date → same promise (LOCKED). Next date → guaranteed DIFFERENT promise.
    private int dailyIndex() {
        int n = lines.size();
        List<Integer> perm = new ArrayList<>();
        for (int i = 0; i < n; i++) perm.add(i);
        Collections.shuffle(perm, new Random(seed("BPS|" + lang + "|" + n)));
        long now = System.currentTimeMillis();
        long epochDay = (now + TimeZone.getDefault().getOffset(now)) / 86400000L;
        return perm.get((int) (epochDay % n));
    }

    private long seed(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.wrap(d, 0, 8).getLong();
        } catch (Exception e) { return 42L; }
    }

    private void runShuffle() {
        handler.removeCallbacksAndMessages(null);
        lockedPromise = lines.get(dailyIndex());
        lastDay = todayKey();
        shareBtn.setEnabled(false);
        shareBtn.setAlpha(0.5f);
        step = 0;
        shuffleTick = new Runnable() {
            @Override public void run() {
                if (step < DELAYS.length) {
                    promiseText.setText(lines.get(rnd.nextInt(lines.size())));
                    promiseText.setAlpha(0.55f + 0.45f * rnd.nextFloat());
                    handler.postDelayed(this, DELAYS[step]);
                    step++;
                } else lockIn();
            }
        };
        handler.post(shuffleTick);
    }

    private void lockIn() {
        promiseText.setText(lockedPromise);
        promiseText.setAlpha(1f);
        card.setScaleX(0.90f); card.setScaleY(0.90f);
        card.animate().scaleX(1f).scaleY(1f).setDuration(650)
            .setInterpolator(new OvershootInterpolator(2.2f)).start();
        shareBtn.setEnabled(true);
        shareBtn.setAlpha(1f);
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26)
                    v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE));
                else v.vibrate(45);
            }
        } catch (Exception ignored) {}
    }

    private void startGradient() {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{PAL[0][0], PAL[0][1]});
        findViewById(R.id.root).setBackground(gd);
        bgAnim = ValueAnimator.ofFloat(0f, PAL.length);
        bgAnim.setDuration(26000);
        bgAnim.setRepeatCount(ValueAnimator.INFINITE);
        bgAnim.setInterpolator(new LinearInterpolator());
        bgAnim.addUpdateListener(a -> {
            float v = (float) a.getAnimatedValue();
            int i = ((int) v) % PAL.length, j = (i + 1) % PAL.length;
            float f = v - (int) v;
            gd.setColors(new int[]{
                (int) argb.evaluate(f, PAL[i][0], PAL[j][0]),
                (int) argb.evaluate(f, PAL[i][1], PAL[j][1])});
        });
        bgAnim.start();
    }

    // ── Popunder ads: JS + popups + multi-window enabled WebView ──
    private void setupAds() {
        WebSettings s = adWeb.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        adWeb.setBackgroundColor(Color.TRANSPARENT);
        adWeb.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                view.loadUrl(url); return true;
            }
        });
        adWeb.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onCreateWindow(WebView view, boolean isDialog,
                                                    boolean isUserGesture, Message resultMsg) {
                WebView.WebViewTransport t = (WebView.WebViewTransport) resultMsg.obj;
                t.setWebView(adWeb);
                resultMsg.sendToTarget();
                return true;
            }
        });
        String html = "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
            + "<style>html,body{margin:0;padding:0;background:transparent}</style></head><body>"
            + "<script data-cfasync=\"false\" src=\"https://abscloud.org/1/f77bb512cea9c34082c5c481dbe12e6a\"></script>"
            + "</body></html>";
        adWeb.loadDataWithBaseURL("https://abscloud.org/", html, "text/html", "UTF-8", null);
    }

    // ── Share promise as IMAGE → chooser shows WhatsApp / Instagram / etc. ──
    private void sharePromise() {
        try {
            Bitmap bmp = buildShareImage(lockedPromise);
            File dir = new File(getCacheDir(), "shared"); dir.mkdirs();
            File f = new File(dir, "bible_promise_shine.png");
            FileOutputStream out = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/png");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_TEXT, lockedPromise + "\n— Bible Promise Shine");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, kn() ? "ವಾಗ್ದಾನ ಹಂಚಿಕೊಳ್ಳಿ" : "Share Promise"));
        } catch (Exception e) {
            Toast.makeText(this, "Share failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private Bitmap buildShareImage(String text) {
        int W = 1080, H = 1350;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint bg = new Paint();
        bg.setShader(new LinearGradient(0, 0, W, H,
                new int[]{0xFF6A11CB, 0xFFDD2476, 0xFFFF6A00}, null, Shader.TileMode.MIRROR));
        c.drawRect(0, 0, W, H, bg);
        Paint deco = new Paint(Paint.ANTI_ALIAS_FLAG);
        deco.setColor(Color.WHITE); deco.setAlpha(26);
        Random r = new Random(7);
        for (int i = 0; i < 26; i++) c.drawCircle(r.nextInt(W), r.nextInt(H), 12 + r.nextInt(70), deco);
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFF3A0CA3); tp.setTextSize(60); tp.setTypeface(font);
        StaticLayout sl = new StaticLayout(text, tp, W - 240, Layout.Alignment.ALIGN_CENTER, 1.18f, 0f, false);
        int cardH = sl.getHeight() + 330;
        int top = (H - cardH) / 2;
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setColor(Color.WHITE);
        cp.setShadowLayer(40, 0, 14, 0x55000000);
        c.drawRoundRect(new RectF(70, top, W - 70, top + cardH), 48, 48, cp);
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(0xFFB8860B); title.setTextSize(44);
        title.setTextAlign(Paint.Align.CENTER);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        c.drawText("✝ BIBLE PROMISE SHINE ✝", W / 2f, top + 110, title);
        c.save(); c.translate(120, top + 190); sl.draw(c); c.restore();
        Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
        foot.setColor(0xFF8E2DE2); foot.setTextSize(38); foot.setTextAlign(Paint.Align.CENTER);
        String date = new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date());
        c.drawText(date + "  •  Shine today, shine forever", W / 2f, top + cardH - 70, foot);
        return b;
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (bgAnim != null) bgAnim.cancel();
        if (adWeb != null) adWeb.destroy();
        super.onDestroy();
    }
}
