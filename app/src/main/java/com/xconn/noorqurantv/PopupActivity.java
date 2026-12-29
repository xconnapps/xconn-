package com.xconn.noorqurantv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

/** Fallback popup: same faint top news-ticker bar as the overlay. */
public class PopupActivity extends Activity {
    private final Handler handler = new Handler(android.os.Looper.getMainLooper());
    private String title, body, type, action;
    private int openItem;
    private String audioUrl, ttsText, soundKind;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try { onCreateInner(savedInstanceState); }
        catch (Throwable t) { try { finish(); } catch (Throwable ignored) {} }
    }
    private void onCreateInner(Bundle savedInstanceState) {
        // v1.10.38: never over the player/reading pages or a
        // playing recitation (home/other sections may show it).
        if (MainActivity.popupSuppressed()) { finish(); return; }
        setRequestedOrientation(DeviceMode.isPhone(this)
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        title = getIntent().getStringExtra("title");
        body = getIntent().getStringExtra("body");
        type = getIntent().getStringExtra("type");
        action = getIntent().getStringExtra("action");
        openItem = getIntent().getIntExtra("open_item", 0);
        audioUrl = getIntent().getStringExtra("audio_url");
        ttsText = getIntent().getStringExtra("tts_text");
        soundKind = getIntent().getStringExtra("sound_kind");
        if (title == null) title = Lang.s("xconn نور القرآن");
        if (body == null) body = "";

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x00000000);
        Lang.code(this);
        root.setLayoutDirection(Lang.rtl(this) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        String openLabel = PopupStrip.openLabelFor(this, action);
        FrameLayout strip = PopupStrip.build(this, title, body, openLabel, new PopupStrip.Actions() {
            @Override public void onClose() { finish(); }
            @Override public void onOpen() {
                try {
                    Intent i = new Intent(PopupActivity.this, MainActivity.class);
                    i.putExtra("open_screen", action != null && action.startsWith("live") ? "live"
                            : "ramadan".equals(action) ? "ramadan" : "adhkar");
                        i.putExtra("open_item", openItem);
                    i.putExtra("open_category", action);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(i);
                } catch (Exception ignored) {}
                finish();
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, PopupStrip.HEIGHT_DP));
        lp.gravity = Gravity.TOP;
        root.addView(strip, lp);
        setContentView(root);
        // v1.10.24 (Ali): popup with sound goes after its sound
        // ends; no sound keeps the chosen duration (default 20s).
        // v1.10.48: the adhan announcement stays for the adhan's
        // full length, even on an early audio finish/failure.
        final boolean adhan = "adhan".equals(soundKind);
        final long adhanDurationMs = adhan ? PopupAudio.noteAdhanPopup(this) : 0L;
        final long adhanStartMs = System.currentTimeMillis();
        PopupAudio.setOnFinished(new Runnable() {
            @Override public void run() {
                long delay = 600L;
                if (adhan) {
                    long remaining = adhanStartMs + adhanDurationMs
                            - System.currentTimeMillis();
                    if (remaining > delay) delay = remaining + 600L;
                }
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (!isFinishing()) finish();
                    }
                }, delay);
            }
        });
        boolean sounding = soundKind != null
                ? PopupAudio.playPrayer(this, soundKind, ttsText)
                : PopupAudio.play(this, audioUrl, ttsText);
        handler.postDelayed(new Runnable() {
            @Override public void run() { if (!isFinishing()) finish(); }
        }, adhan ? (sounding ? adhanDurationMs + 120000L
                        : adhanDurationMs + 600L)
                : sounding ? 600000L
                : Prefs.popupDurationSec(this) * 1000L);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
    @Override protected void onDestroy() {
        try { PopupAudio.setOnFinished(null); } catch (Throwable ignored) {}
        try { PopupAudio.stop(); } catch (Throwable ignored) {}
        try { handler.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        super.onDestroy();
    }
}
