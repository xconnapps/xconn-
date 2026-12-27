package com.xconn.noorqurantv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

/** Fallback popup: same small wide top strip as the overlay. */
public class PopupActivity extends Activity {
    private final Handler handler = new Handler();
    private String title, body, type, action;
    private int openItem;
    private String audioUrl, ttsText;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        title = getIntent().getStringExtra("title");
        body = getIntent().getStringExtra("body");
        type = getIntent().getStringExtra("type");
        action = getIntent().getStringExtra("action");
        openItem = getIntent().getIntExtra("open_item", 0);
        audioUrl = getIntent().getStringExtra("audio_url");
        ttsText = getIntent().getStringExtra("tts_text");
        if (title == null) title = "xconn نور القرآن";
        if (body == null) body = "";

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x66000000);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        String openLabel = (action == null || action.isEmpty()) ? null
                    : ("ramadan".equals(action) ? "فتح العد التنازلي"
                    : (action.startsWith("hisn") ? "فتح حصن المسلم" : "فتح الأذكار"));
        FrameLayout strip = PopupStrip.build(this, title, body, openLabel, new PopupStrip.Actions() {
            @Override public void onClose() { finish(); }
            @Override public void onSnooze() {
                Scheduler.snooze(PopupActivity.this, type, title, body, action, openItem, audioUrl, ttsText, 10);
                finish();
            }
            @Override public void onOpen() {
                try {
                    Intent i = new Intent(PopupActivity.this, MainActivity.class);
                    i.putExtra("open_screen", "ramadan".equals(action) ? "ramadan" : "adhkar");
                        i.putExtra("open_item", openItem);
                    i.putExtra("open_category", action);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(i);
                } catch (Exception ignored) {}
                finish();
            }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.setMargins(Ui.dp(this, 24), Ui.dp(this, 14), Ui.dp(this, 24), 0);
        root.addView(strip, lp);
        setContentView(root);
        PopupAudio.play(this, audioUrl, ttsText);
        handler.postDelayed(new Runnable() {
            @Override public void run() { if (!isFinishing()) finish(); }
        }, Prefs.popupDurationSec(this) * 1000L);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
    @Override protected void onDestroy() {
        PopupAudio.stop();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
