package com.xconn.noorqurantv;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** Small wide top strip above other apps when SYSTEM_ALERT_WINDOW is granted. */
public class OverlayService extends Service {
    private WindowManager wm;
    private View root;
    private final Handler handler = new Handler();

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String title = intent != null ? intent.getStringExtra("title") : null;
        final String body = intent != null ? intent.getStringExtra("body") : null;
        final String type = intent != null ? intent.getStringExtra("type") : null;
        final String action = intent != null ? intent.getStringExtra("action") : null;
        final int openItem = intent != null ? intent.getIntExtra("open_item", 0) : 0;
        final String audioUrl = intent != null ? intent.getStringExtra("audio_url") : null;
        final String ttsText = intent != null ? intent.getStringExtra("tts_text") : null;
        final String fTitle = title == null ? "xconn نور القرآن" : title;
        final String fBody = body == null ? "" : body;
        remove();
        try {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            String openLabel = (action == null || action.isEmpty()) ? null
                    : ("ramadan".equals(action) ? "فتح العد التنازلي"
                    : (action.startsWith("hisn") ? "فتح حصن المسلم" : "فتح الأذكار"));
            FrameLayout strip = PopupStrip.build(this, fTitle, fBody, openLabel, new PopupStrip.Actions() {
                @Override public void onClose() { stopSelf(); }
                @Override public void onSnooze() {
                    Scheduler.snooze(OverlayService.this, type, fTitle, fBody, action, openItem, audioUrl, ttsText, 10);
                    stopSelf();
                }
                @Override public void onOpen() {
                    try {
                        Intent i = new Intent(OverlayService.this, MainActivity.class);
                        i.putExtra("open_screen", "ramadan".equals(action) ? "ramadan" : "adhkar");
                        i.putExtra("open_item", openItem);
                        i.putExtra("open_category", action);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(i);
                    } catch (Exception ignored) {}
                    stopSelf();
                }
            });
            strip.setFocusable(true);
            strip.setFocusableInTouchMode(true);
            strip.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN
                            && (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
                        stopSelf();
                        return true;
                    }
                    return false;
                }
            });
            int typeWin = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    typeWin, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.x = 0;
            lp.y = Ui.dp(this, 10);
            lp.horizontalMargin = 0.02f;
            root = strip;
            wm.addView(root, lp);
            PopupAudio.play(this, audioUrl, ttsText);
            strip.requestFocus();
            handler.postDelayed(new Runnable() {
                @Override public void run() { stopSelf(); }
            }, Prefs.popupDurationSec(this) * 1000L);
        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void remove() {
        PopupAudio.stop();
        handler.removeCallbacksAndMessages(null);
        if (wm != null && root != null) {
            try { wm.removeView(root); } catch (Exception ignored) {}
        }
        root = null;
    }
    @Override public void onDestroy() { remove(); super.onDestroy(); }
}
