package com.xconn.noorqurantv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Window;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.Manifest;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.webkit.WebView;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private LinearLayout content;
    private OrnamentView ornamentView;
    private LinearLayout playerBar;
    private TextView headerSub;
    private ScrollView scroll;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SpeechRecognizer speechRecognizer;
    private EditText voiceTarget;
    private Runnable voiceConfirm;
    private static final int REQ_RECORD_AUDIO = 42;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private List<Api.Recitation> recitations;
    private boolean recitationsLoading = false;
    private String recitationsError = null;
    private Api.Recitation selectedRecitation;
    private int selectedSurah = 1;
    private String currentScreen = "home";
    private final List<String> history = new ArrayList<>();
    private SeekBar seekBar;
    private TextView timeLabel, playButtonLabel;
    private Button playButton;
    // word tracking state
    private TextView trackText, trackStatus, trackAyahLabel;
    private ScrollView trackScroll;
    private String trackKey = "";
    private int trackSurah = 0;
    private List<Api.Word> trackWords;
    private List<Api.Timing> trackTimings;
    private boolean trackWordLevel = false;
    private int lastTrackIndex = -2;
    private int shownAyah = -1, shownWord = -1, shownWordOffset = -1;
    private boolean trackPolling = false;
    // adhkar state
    private String adhkarCategory = "morning";
    private TextView ramadanCountText, ramadanDuaText;
    private List<Api.AdhkarItem> adhkarItems;
    private int adhkarPlayingIndex = -1;
    // Hisn al-Muslim state
    private List<Api.HisnChapter> hisnChapters;
    private int hisnChapterId = 0, hisnFocusItem = 0;
    private String hisnChapterTitle = "";
    private Dialog exitDialog;
    private boolean exiting = false;
    // in-app update state (v1.6)
    private Dialog updateDialog;
    private boolean updateChecking = false;
    private boolean updateDownloading = false;
    private final AtomicBoolean updateDownloadCancelled = new AtomicBoolean(false);
    private TextView updateStatusView;
    private LightProgressView lightProgress;
    private TextView translationText;
    private TickerTextView miniAyahText;
    private String liveChannel = "makkah";
    private VideoView liveVideo;
    private WebView liveWeb;
    private int resumeSaveTick = 0;
    private java.util.List<String> transList;
    private int transSurah = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final long startNs = System.nanoTime();
        // v1.10.2: open to everyone on any device — no device lock,
        // no block screen. GateMonitor only clears legacy matching
        // diagnostics and records startup timing.
        GateMonitor.run(this, 0);
        ui.post(new Runnable() {
            @Override public void run() {
                GateMonitor.recordStartup(MainActivity.this,
                        (System.nanoTime() - startNs) / 1000000L);
            }
        });
        buildShell();
        Player.setListener(new Player.Listener() {
            @Override public void onStateChanged() { ui.post(new Runnable() { @Override public void run() { refreshPlayerBar(); refreshPlayerScreen(); } }); }
            @Override public void onError(final String m) { ui.post(new Runnable() { @Override public void run() { toast(m); refreshPlayerBar(); } }); }
        });
        try { Scheduler.scheduleAll(this); } catch (Exception ignored) {}
        if (Prefs.hisnPopupOn(this)) io.execute(new Runnable() {
            @Override public void run() { Api.prefetchHisnNext(MainActivity.this); }
        });
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            try { requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7); } catch (Exception ignored) {}
        }
        String openScreen = getIntent() != null ? getIntent().getStringExtra("open_screen") : null;
        String openCat = getIntent() != null ? getIntent().getStringExtra("open_category") : null;
        int openItem = getIntent() != null ? getIntent().getIntExtra("open_item", 0) : 0;
        if ("live".equals(openScreen)) { liveChannel = openCat != null ? openCat : "makkah"; show("live", false); }
        else if ("ramadan".equals(openScreen)) show("ramadan", false);
        else if ("adhkar".equals(openScreen) && openCat != null && openCat.startsWith("hisn:")) {
            openHisnChapter(openCat, openItem, false);
        } else if ("adhkar".equals(openScreen)) {
            if (openCat != null && !openCat.isEmpty()) adhkarCategory = openCat;
            show("adhkarCategory", false);
        } else if (!Prefs.cityConfirmed(this)) show("setup", false); else show("home", false);
        startClockTicker();
        // Automatic online update check on launch (throttled in Updater).
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (!exiting && !"setup".equals(currentScreen) && Updater.autoCheckDue(MainActivity.this))
                    checkForUpdates(false);
            }
        }, 2500);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String openScreen = intent != null ? intent.getStringExtra("open_screen") : null;
        String openCat = intent != null ? intent.getStringExtra("open_category") : null;
        int openItem = intent != null ? intent.getIntExtra("open_item", 0) : 0;
        if ("live".equals(openScreen)) { liveChannel = openCat != null ? openCat : "makkah"; show("live", true); }
        else if ("ramadan".equals(openScreen)) show("ramadan", true);
        else if ("adhkar".equals(openScreen) && openCat != null && openCat.startsWith("hisn:")) {
            openHisnChapter(openCat, openItem, true);
        } else if ("adhkar".equals(openScreen)) {
            if (openCat != null && !openCat.isEmpty()) adhkarCategory = openCat;
            show("adhkarCategory", true);
        }
    }

    @Override protected void onDestroy() {
        if (speechRecognizer != null) { try { speechRecognizer.destroy(); } catch (Exception ignored) {} speechRecognizer = null; }
        ui.removeCallbacksAndMessages(null); Player.setListener(null); io.shutdownNow(); super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceSearch();
            } else {
                toast("لم يتم منح إذن الميكروفون؛ يمكنك استخدام الكيبورد للبحث");
            }
        }
    }

    /** Voice + in-app keyboard buttons under a search field (v1.10). */
    private void addSearchTools(final EditText box, final Runnable confirm) {
        LinearLayout tools = Ui.row(this);
        Button voice = Ui.button(this, "🎤 بحث صوتي", 13);
        voice.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                voiceTarget = box; voiceConfirm = confirm;
                if (Build.VERSION.SDK_INT >= 23
                        && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    try { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO); }
                    catch (Exception e) { toast("تعذّر طلب إذن الميكروفون؛ استخدم الكيبورد للبحث"); }
                } else startVoiceSearch();
            }
        });
        final Button kb = Ui.button(this, "⌨ كيبورد عربي / English", 13);
        final LinearLayout keyboard = TvKeyboard.create(this, box, confirm, kb);
        keyboard.setVisibility(View.GONE);
        final Runnable openKeyboard = new Runnable() {
            @Override public void run() {
                keyboard.setVisibility(View.VISIBLE);
                // Focus the first key (not the panel) and scroll the
                // panel into view: it opens below the fold on TV.
                TvKeyboard.focusFirstKey(keyboard);
                keyboard.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (scroll != null)
                            scroll.smoothScrollTo(0, Math.max(0, keyboard.getTop() - Ui.dp(MainActivity.this, 8)));
                    }
                }, 80);
            }
        };
        kb.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (keyboard.getVisibility() == View.VISIBLE) keyboard.setVisibility(View.GONE);
                else openKeyboard.run();
            }
        });
        // Pressing OK on the search box itself opens the in-app keyboard
        // directly (Hassan's report); no need to navigate to the kb button.
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openKeyboard.run(); }
        });
        box.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                        && (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                        || keyCode == android.view.KeyEvent.KEYCODE_ENTER
                        || keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                    openKeyboard.run();
                    return true;
                }
                return false;
            }
        });
        tools.addView(voice, Ui.weightLp(1, Ui.dp(this, 6)));
        tools.addView(kb, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(tools);
        content.addView(keyboard);
    }

    private void startVoiceSearch() {
        if (voiceTarget == null) return;
        boolean available = false;
        try { available = SpeechRecognizer.isRecognitionAvailable(this); } catch (Exception ignored) {}
        if (!available) {
            toast("خدمة التعرف على الصوت غير متوفرة على هذا الرسيفر؛ استخدم الكيبورد للبحث");
            return;
        }
        try {
            if (speechRecognizer != null) { speechRecognizer.destroy(); speechRecognizer = null; }
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) { toast("تحدث الآن..."); }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onError(int error) {
                    String msg;
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
                        msg = "لم يتم منح إذن الميكروفون؛ يمكنك استخدام الكيبورد للبحث";
                    else if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        msg = "لم أسمع كلمة واضحة؛ حاول مرة أخرى أو استخدم الكيبورد";
                    else if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
                        msg = "تعذّر البحث الصوتي؛ تحقق من الإنترنت أو استخدم الكيبورد";
                    else
                        msg = "خدمة التعرف على الصوت غير متاحة الآن؛ استخدم الكيبورد للبحث";
                    toast(msg);
                }
                @Override public void onResults(Bundle results) {
                    java.util.ArrayList<String> matches =
                            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty() && voiceTarget != null) {
                        voiceTarget.setText(matches.get(0));
                        voiceTarget.setSelection(voiceTarget.getText().length());
                        if (voiceConfirm != null) voiceConfirm.run();
                    } else toast("لم أسمع كلمة واضحة؛ حاول مرة أخرى أو استخدم الكيبورد");
                }
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            String lang = Lang.code(this);
            String speechLang = Lang.EN.equals(lang) ? "en-US" : Lang.FR.equals(lang) ? "fr-FR" : "ar-SA";
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLang);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            toast("خدمة التعرف على الصوت غير متوفرة على هذا الرسيفر؛ استخدم الكيبورد للبحث");
        }
    }

    // ---------- shell ----------
    private void buildShell() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundResource(R.drawable.bg_gradient);
        ornamentView = new OrnamentView(this);
        frame.addView(ornamentView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout root = Ui.column(this);
        root.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));

        LinearLayout header = Ui.row(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(Ui.logo(this, 104));
        LinearLayout brand = Ui.column(this);
        brand.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 14), 0);
        brand.addView(Ui.text(this, Lang.t(this, "tagline"), 11, Ui.MUTED, false));
        header.addView(brand, Ui.weightLp(1, 0));
        headerSub = Ui.text(this, "", 12, Ui.TEXT, true);
        headerSub.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        headerSub.setBackgroundResource(R.drawable.panel_bg);
        headerSub.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        header.addView(headerSub, Ui.weightLp(1, Ui.dp(this, 6)));
        root.addView(header);

        LinearLayout nav = Ui.row(this);
        String[][] items = {
            {"home", "home"}, {"surahs", "surahs"}, {"reciters", "reciters"},
            {"search", "search"}, {"adhkar", "adhkar"}, {"prayer", "prayer"},
            {"live", "live"}, {"sources", "sources"}, {"settings", "settings"}
        };
        for (final String[] it : items) {
            Button b = Ui.navButton(this, Lang.t(this, it[0]));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show(it[1], true); }
            });
            nav.addView(b, Ui.weightLp(1, Ui.dp(this, 2)));
        }
        root.addView(nav);

        playerBar = Ui.row(this);
        playerBar.setVisibility(View.GONE);
        root.addView(playerBar);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = Ui.column(this);
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        frame.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(frame);
        updateHeader();
    }

    private void updateHeader() {
        try {
            Data.City city = Prefs.city(this);
            Calendar[] when = new Calendar[1];
            int idx = Prayer.nextPrayerIndex(this, city, Calendar.getInstance(), when);
            long diff = when[0].getTimeInMillis() - System.currentTimeMillis();
            headerSub.setText(city.name + "  •  " + Prayer.NAMES[idx] + " بعد " + countdown(diff));
        } catch (Exception e) { headerSub.setText(""); }
    }
    private String countdown(long ms) {
        if (ms < 0) ms = 0;
        long mins = ms / 60000;
        long h = mins / 60, m = mins % 60;
        if (h > 0) return h + " ساعة و" + m + " دقيقة";
        return m + " دقيقة";
    }
    private void startClockTicker() {
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                updateHeader();
                if (++resumeSaveTick % 5 == 0) Player.savePosition(MainActivity.this);
                if ("player".equals(currentScreen)) refreshPlayerScreen();
                else if (playerBar != null && playerBar.getVisibility() == View.VISIBLE
                        && miniAyahText != null) miniAyahText.setTickerText(currentAyahPlainText());
                if ("ramadan".equals(currentScreen) && ramadanCountText != null)
                    ramadanCountText.setText(Ramadan.countdownText(Ramadan.info(MainActivity.this)));
                ui.postDelayed(this, 1000);
            }
        }, 1000);
    }

    private void show(String screen, boolean push) {
        if (push && !screen.equals(currentScreen)) history.add(currentScreen);
        currentScreen = screen;
        content.removeAllViews();
        scroll.scrollTo(0, 0);
        seekBar = null; playButton = null; trackText = null; trackStatus = null; lightProgress = null; translationText = null; lastTrackIndex = -2; stopLive();
        if ("setup".equals(screen)) screenSetup();
        else if ("home".equals(screen)) screenHome();
        else if ("surahs".equals(screen)) screenSurahs();
        else if ("reciters".equals(screen)) screenReciters("");
        else if ("search".equals(screen)) screenSearch();
        else if ("prayer".equals(screen)) screenPrayer();
        else if ("sources".equals(screen)) screenSources();
        else if ("settings".equals(screen)) screenSettings();
        else if ("city".equals(screen)) screenCity("");
        else if ("reading".equals(screen)) screenReading(selectedSurah);
        else if ("reciterSurahs".equals(screen)) screenReciterSurahs(selectedRecitation);
        else if ("player".equals(screen)) screenPlayer();
        else if ("ramadan".equals(screen)) screenRamadan();
        else if ("adhkar".equals(screen)) screenAdhkar();
        else if ("adhkarCategory".equals(screen)) screenAdhkarCategory(adhkarCategory);
        else if ("hisn".equals(screen)) screenHisn("");
        else if ("hisnChapter".equals(screen)) screenHisnChapter();
        else if ("live".equals(screen)) screenLive();
        refreshPlayerBar();
        updateHeader();
        content.post(new Runnable() {
            @Override public void run() {
                View f = findFirstFocusable(content);
                if (f != null) f.requestFocus();
            }
        });
    }
    private View findFirstFocusable(View v) {
        if (v instanceof Button || v instanceof EditText) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findFirstFocusable(g.getChildAt(i));
                if (f != null) return f;
            }
        }
        return null;
    }

    @Override public void onBackPressed() {
        if (exitDialog != null && exitDialog.isShowing()) {
            exitDialog.dismiss();
            return;
        }
        if (!history.isEmpty()) {
            // Internal navigation back works normally first.
            String prev = history.remove(history.size() - 1);
            show(prev, false);
        } else {
            // Back here would exit the app: ask first (v1.5).
            showExitDialog();
        }
    }

    /**
     * Exit confirmation (v1.5): elegant black/gold ornamental dialog.
     * «إلغاء» is focused by default so an accidental OK does not exit;
     * Back again dismisses. On «موافق» all current sounds stop and the
     * app closes, but scheduled popups (and their future sound) keep
     * appearing at their times.
     */
    private void showExitDialog() {
        if (exiting || isFinishing()) return;
        if (exitDialog != null && exitDialog.isShowing()) return;
        final View previouslyFocused = getCurrentFocus();

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundResource(R.drawable.hero_bg);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.addView(new OrnamentView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 34), Ui.dp(this, 22), Ui.dp(this, 34), Ui.dp(this, 22));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 170), Ui.dp(this, 170 * 7 / 15));
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(Ui.logo(this, 170), logoLp);

        TextView title = Ui.text(this, "هل تريد إغلاق التطبيق؟", 22, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        col.addView(title);

        TextView note = Ui.text(this,
                "ستتوقف جميع الأصوات الحالية، وستستمر النوافذ المنبثقة في الظهور في مواعيدها مع صوتها إن كان مفعّلًا.",
                15, Ui.TEXT, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        col.addView(note);

        LinearLayout buttons = Ui.row(this);
        buttons.setGravity(Gravity.CENTER);
        final Button cancel = Ui.button(this, "إلغاء", 17);
        final Button ok = Ui.button(this, "موافق", 17);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (exitDialog != null) exitDialog.dismiss();
            }
        });
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmExit(); }
        });
        // RTL row: «إلغاء» on the right and focused first, «موافق» beside it.
        buttons.addView(cancel, new LinearLayout.LayoutParams(Ui.dp(this, 190), Ui.dp(this, 54)));
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(Ui.dp(this, 190), Ui.dp(this, 54));
        okLp.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        buttons.addView(ok, okLp);
        col.addView(buttons);
        frame.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        // Animated ornamental border above everything (non-clickable).
        frame.addView(new PopupBorderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        exitDialog = new Dialog(this);
        exitDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        exitDialog.setContentView(frame);
        exitDialog.setCancelable(true);
        exitDialog.setCanceledOnTouchOutside(false);
        if (exitDialog.getWindow() != null) {
            exitDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            exitDialog.getWindow().setDimAmount(0.72f);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(Ui.dp(this, 640), (int) (screenW * 0.82f));
            exitDialog.getWindow().setLayout(width,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
        }
        exitDialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_BACK
                        || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
                    d.dismiss();
                    return true;
                }
                return false;
            }
        });
        exitDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                exitDialog = null;
                if (!exiting && previouslyFocused != null) previouslyFocused.requestFocus();
            }
        });
        exitDialog.show();
        cancel.requestFocus();
    }

    /**
     * «موافق»: stop ALL currently playing app sounds immediately and close
     * the app task cleanly. Scheduled popups are NOT touched at all: this
     * path calls no scheduler cancellation (and no rescheduling), so the
     * AlarmManager alarms set at app start / settings / receiver / boot
     * for verse, dua/Hisn, morning/evening adhkar, prayer and Ramadan
     * popups keep firing — with their sound, per Settings — while the UI
     * is closed, and BootReceiver re-schedules them after reboot.
     * Popup audio needs no MainActivity: ReminderReceiver starts
     * OverlayService (or full-screen PopupActivity), both of which call
     * PopupAudio.play() with a service/activity context, and PopupAudio
     * itself uses the application context.
     */
    private void confirmExit() {
        if (exiting) return;
        exiting = true;
        adhkarPlayingIndex = -1;
        Player.stopAll();   // recitation + adhkar/Hisn audio + radio, focus released
        PopupAudio.stop();  // current popup audio/TTS only; future popups unaffected
        if (exitDialog != null) {
            Dialog d = exitDialog;
            exitDialog = null;
            try { d.dismiss(); } catch (Exception ignored) {}
        }
        if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
        else finishAffinity();
    }
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_PAGE_DOWN || keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN) {
            if (scroll != null) scroll.smoothScrollBy(0, scroll.getHeight() * 3 / 4);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_PAGE_UP || keyCode == KeyEvent.KEYCODE_CHANNEL_UP) {
            if (scroll != null) scroll.smoothScrollBy(0, -scroll.getHeight() * 3 / 4);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY
                || keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) { Player.toggle(); return true; }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) { Player.next(this); return true; }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) { Player.previous(this); return true; }
        return super.onKeyDown(keyCode, event);
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---------- helpers ----------
    private TextView heading(String s) {
        TextView t = Ui.text(this, s, 15, Ui.GOLD, true);
        t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        return t;
    }
    private TextView body(String s) { return Ui.text(this, s, 13, Ui.TEXT, false); }
    private TextView muted(String s) { return Ui.text(this, s, 11.5f, Ui.MUTED, false); }

    private Button cardButton(String title, String sub, View.OnClickListener click) {
        Button b = Ui.button(this, sub == null || sub.isEmpty() ? title : title + "\n" + sub, 12.5f);
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(click);
        return b;
    }
    private GridLayout grid(int cols) {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(cols);
        g.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return g;
    }
    private void addToGrid(GridLayout g, View v, int heightDp) {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = 0; p.height = Ui.dp(this, heightDp);
        p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        g.addView(v, p);
    }

    private void loadRecitations(final Runnable onReady) {
        if (recitations != null) { if (onReady != null) onReady.run(); return; }
        if (recitationsLoading) return;
        recitationsLoading = true; recitationsError = null;
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    final List<Api.Recitation> list = Api.recitations(MainActivity.this);
                    Collections.sort(list, new Comparator<Api.Recitation>() {
                        @Override public int compare(Api.Recitation a, Api.Recitation b) {
                            if (a.complete != b.complete) return a.complete ? -1 : 1;
                            return a.reciterName.compareTo(b.reciterName);
                        }
                    });
                    ui.post(new Runnable() {
                        @Override public void run() {
                            recitations = list; recitationsLoading = false;
                            if (onReady != null) onReady.run();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            recitationsLoading = false;
                            recitationsError = "تعذّر تحميل قائمة القرّاء. تحقق من الإنترنت ثم أعد المحاولة.";
                            if (onReady != null) onReady.run();
                        }
                    });
                }
            }
        });
    }
    private Api.Recitation findRecitation(String code) {
        if (recitations == null) return null;
        for (Api.Recitation r : recitations) if (r.code.equals(code)) return r;
        return null;
    }

    // ---------- setup / home ----------
    private void screenSetup() {
        final Data.City suggested = Prefs.city(this);
        LinearLayout setupHero = Ui.panel(this, true);
        LinearLayout setupRow = Ui.row(this);
        setupRow.setGravity(Gravity.CENTER_VERTICAL);
        setupRow.addView(Ui.logo(this, 188));
        LinearLayout setupText = Ui.column(this);
        setupText.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 18), 0);
        setupText.addView(Ui.text(this, "أهلًا بك في xconn نور القرآن", 21, Ui.GOLD, true));
        setupText.addView(Ui.text(this, "رفيقك للقراءة والاستماع ومواقيت الصلاة على شاشة التلفاز", 14, Ui.MUTED, false));
        setupRow.addView(setupText, Ui.weightLp(1, 0));
        setupHero.addView(setupRow);
        content.addView(setupHero, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        content.addView(body("هذا التطبيق مصمم لجهاز Android TV Box ويعمل بالريموت."));
        content.addView(body("لمدينة مواقيت الصلاة: لا يستطيع أندرويد قراءة المدينة المختارة داخل تطبيق الطقس في الرسيفر مباشرة، لذلك اقترحنا مدينة من المنطقة الزمنية للجهاز. أكّدها أو اختر مدينتك يدويًا، ويمكنك تعديلها لاحقًا من الإعدادات."));
        content.addView(heading("المدينة المقترحة: " + suggested.label()));
        LinearLayout row = Ui.row(this);
        Button confirm = Ui.button(this, "تأكيد هذه المدينة", 13);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setCity(MainActivity.this, suggested);
                Scheduler.scheduleAll(MainActivity.this);
                history.clear(); show("home", false);
            }
        });
        Button ipBtn = Ui.button(this, "تحديد مدينتي تلقائيًا من الإنترنت", 13);
        ipBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                toast("جارٍ تحديد المدينة من الإنترنت...");
                io.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            final Api.IpCity r = Api.ipCity();
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    Prefs.setCity(MainActivity.this, r.city);
                                    Prefs.setCitySource(MainActivity.this,
                                            "تم تحديد المدينة من الإنترنت: " + r.city.label()
                                                    + " (المصدر: " + r.source + ")");
                                    Scheduler.scheduleAll(MainActivity.this);
                                    history.clear(); show("home", false);
                                }
                            });
                        } catch (Exception e) {
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    toast("تعذّر التحديد من الإنترنت؛ أكّد المدينة المقترحة أو اختر يدويًا");
                                }
                            });
                        }
                    }
                });
            }
        });
        content.addView(ipBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42), Ui.dp(this, 4)));
        Button manual = Ui.button(this, "اختيار مدينة أخرى يدويًا", 13);
        manual.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("city", true); }
        });
        row.addView(confirm, Ui.weightLp(1, Ui.dp(this, 8)));
        row.addView(manual, Ui.weightLp(1, Ui.dp(this, 8)));
        content.addView(row);
    }

    private void screenHome() {
        Data.City city = Prefs.city(this);
        Calendar now = Calendar.getInstance();
        double[] times = Prayer.times(this, city, now);
        Calendar[] when = new Calendar[1];
        int nextIdx = Prayer.nextPrayerIndex(this, city, now, when);
        LinearLayout hero = Ui.panel(this, true);
        LinearLayout heroRow = Ui.row(this);
        heroRow.setGravity(Gravity.CENTER_VERTICAL);
        heroRow.addView(Ui.logo(this, 120));
        LinearLayout heroText = Ui.column(this);
        heroText.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 20), 0);
        heroText.addView(Ui.text(this, Lang.t(this, "next_prayer") + ": " + Prayer.NAMES[nextIdx] + "  " + Prayer.format(times[nextIdx]), 18, Ui.GOLD, true));
        heroText.addView(Ui.text(this, "بعد " + countdown(when[0].getTimeInMillis() - System.currentTimeMillis())
                + "  •  " + city.label() + " - " + Prayer.METHODS[Prefs.method(this)], 15, Ui.TEXT, false));
        heroRow.addView(heroText, Ui.weightLp(1, 0));
        hero.addView(heroRow);
        content.addView(hero, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        GridLayout g = grid(6);
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            Button b = cardButton(Prayer.NAMES[i], Prayer.format(times[i]), new View.OnClickListener() {
                @Override public void onClick(View v) { show("prayer", true); }
            });
            if (i == nextIdx) Ui.accent(b);
            addToGrid(g, b, 52);
        }
        content.addView(g);

        String[] verse = Scheduler.verseForToday();
        LinearLayout versePanel = Ui.panel(this, false);
        versePanel.addView(Ui.text(this, "آية اليوم", 17, Ui.GOLD, true));
        versePanel.addView(Ui.text(this, verse[0], 16, Ui.TEXT, false));
        versePanel.addView(muted(verse[1]));
        content.addView(versePanel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));

        Ramadan.Info rInfo = Ramadan.info(this);
        Button ramadanCard = cardButton("العد التنازلي لرمضان",
                rInfo.inRamadan ? "رمضان مبارك - تقبّل الله منا ومنكم"
                        : "بقي " + rInfo.daysToStart() + " يومًا - " + Ramadan.dateLabel(rInfo),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { show("ramadan", true); }
                });
        Ui.accent(ramadanCard);
        content.addView(ramadanCard, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44), Ui.dp(this, 4)));

        content.addView(heading("تصفح سريع"));
        GridLayout quick = grid(6);
        String[][] q = {{"سور القرآن", "surahs"}, {"القرّاء والتلاوات", "reciters"}, {"بحث موحّد", "search"}, {"الأذكار والأدعية", "adhkar"}, {"مواقيت الصلاة", "prayer"}, {"بث مباشر", "live"}};
        for (final String[] item : q) {
            addToGrid(quick, cardButton(item[0], "", new View.OnClickListener() {
                @Override public void onClick(View v) { show(item[1], true); }
            }), 46);
        }
        content.addView(quick);

        String[] recent = Prefs.recent(this);
        if (recent.length > 0) {
            content.addView(heading("آخر ما استمعت إليه"));
            for (String entry : recent) {
                String[] p = entry.split("\\|", -1);
                if (p.length < 3) continue;
                final String code = p[0];
                final int surahNum;
                try { surahNum = Integer.parseInt(p[1]); } catch (Exception e) { continue; }
                Button b = cardButton("سورة " + Data.SURAH_NAMES[surahNum - 1], p[2], new View.OnClickListener() {
                    @Override public void onClick(View v) { playByCode(code, surahNum); }
                });
                content.addView(b, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
            }
        }
        java.util.Set<String> favs = Prefs.favorites(this);
        if (!favs.isEmpty()) {
            content.addView(heading("المفضلة"));
            for (final String key : favs) {
                if (key.startsWith("surah:")) {
                    final int n = Integer.parseInt(key.substring(6));
                    content.addView(cardButton("سورة " + Data.SURAH_NAMES[n - 1], "قراءة", new View.OnClickListener() {
                        @Override public void onClick(View v) { selectedSurah = n; show("reading", true); }
                    }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
                } else if (key.startsWith("audio:")) {
                    String[] p = key.split(":");
                    if (p.length < 3) continue;
                    final String code = p[1];
                    final int n = Integer.parseInt(p[2]);
                    content.addView(cardButton("سورة " + Data.SURAH_NAMES[n - 1], "تلاوة مفضلة", new View.OnClickListener() {
                        @Override public void onClick(View v) { playByCode(code, n); }
                    }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
                }
            }
        }
    }

    private void playByCode(final String code, final int surahNum) {
        loadRecitations(new Runnable() {
            @Override public void run() {
                Api.Recitation r = findRecitation(code);
                if (r == null) { toast(recitationsError != null ? recitationsError : "لم يتم العثور على التلاوة"); return; }
                playWithResume(r, surahNum);
            }
        });
        if (recitations == null) toast("جارٍ تحميل التلاوات...");
    }

    // ---------- surahs / reading ----------
    private void screenSurahs() {
        content.addView(heading(Lang.t(this, "surahs_title")));
        content.addView(muted(Lang.t(this, "choose_surah")));
        GridLayout g = grid(8);
        for (int i = 1; i <= 114; i++) {
            final int n = i;
            addToGrid(g, cardButton(n + ". " + Data.SURAH_NAMES[n - 1],
                    Data.AYAH_COUNTS[n - 1] + " آية - " + Data.revelationName(n),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { selectedSurah = n; show("reading", true); }
                    }), 50);
        }
        content.addView(g);
    }

    private void screenReading(final int surah) {
        content.addView(heading("سورة " + Data.SURAH_NAMES[surah - 1]));
        content.addView(muted(Data.AYAH_COUNTS[surah - 1] + " آية - " + Data.revelationName(surah) + " - النص من Quran.com"));
        LinearLayout row = Ui.row(this);
        Button listen = Ui.button(this, "استماع", 13);
        listen.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Api.Recitation last = Api.Recitation.parse(Prefs.lastRecitation(MainActivity.this));
                if (last != null && last.surahs.contains(surah)) {
                    playWithResume(last, surah);
                } else {
                    toast("اختر قارئًا أولًا");
                    show("reciters", true);
                }
            }
        });
        final String favKey = "surah:" + surah;
        final Button fav = Ui.button(this, Prefs.isFavorite(this, favKey) ? "إزالة من المفضلة" : "إضافة إلى المفضلة", 13);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean added = Prefs.toggleFavorite(MainActivity.this, favKey);
                fav.setText(added ? "إزالة من المفضلة" : "إضافة إلى المفضلة");
            }
        });
        Button choose = Ui.button(this, "اختيار قارئ", 13);
        choose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("reciters", true); }
        });
        row.addView(listen, Ui.weightLp(1, Ui.dp(this, 6)));
        row.addView(choose, Ui.weightLp(1, Ui.dp(this, 6)));
        row.addView(fav, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);

        final TextView textView = Ui.text(this, "جارٍ تحميل نص السورة...", 20, Ui.TEXT, false);
        textView.setBackgroundResource(R.drawable.panel_bg);
        textView.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));
        content.addView(textView);
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    List<String> verses = Api.surahText(MainActivity.this, surah);
                    java.util.List<String> trans = null;
                    int trId = Lang.translationId(MainActivity.this);
                    if (trId > 0) {
                        try { trans = Api.surahTranslation(MainActivity.this, surah, trId); }
                        catch (Exception ignored) {}
                    }
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < verses.size(); i++) {
                        sb.append(verses.get(i)).append(" ﴿").append(i + 1).append("﴾ ");
                        if (trans != null && i < trans.size())
                            sb.append("\n").append(trans.get(i)).append("\n");
                    }
                    final String text = sb.toString();
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if ("reading".equals(currentScreen) && selectedSurah == surah) textView.setText(text);
                        }
                    });
                } catch (Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            textView.setText("تعذّر تحميل نص السورة. تحقق من اتصال الإنترنت ثم ارجع وحاول مرة أخرى.");
                        }
                    });
                }
            }
        });
    }

    // ---------- reciters / player ----------
    private void screenReciters(final String filter) {
        content.addView(heading(Lang.t(this, "reciters_title")));
        content.addView(muted("المصدر: MP3Quran - ابحث باسم القارئ أو الرواية"));
        final EditText search = searchBox(Lang.t(this, "search_reciter"));
        search.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, "بحث", 13);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { screenRecitersRefresh(search.getText().toString()); }
        });
        row.addView(search, Ui.weightLp(3, Ui.dp(this, 6)));
        row.addView(go, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        addSearchTools(search, new Runnable() {
            @Override public void run() { screenRecitersRefresh(search.getText().toString()); }
        });
        final LinearLayout holder = Ui.column(this);
        holder.setTag("reciterHolder");
        content.addView(holder);
        fillReciters(holder, filter);
    }
    private void screenRecitersRefresh(String filter) {
        // rebuild screen keeping filter (without pushing history)
        currentScreen = "reciters";
        content.removeAllViews();
        screenReciters(filter);
    }
    private void fillReciters(final LinearLayout holder, final String filter) {
        holder.removeAllViews();
        if (recitations == null) {
            holder.addView(body(recitationsError != null ? recitationsError : "جارٍ تحميل قائمة القرّاء..."));
            if (recitationsError != null) {
                Button retry = Ui.button(this, "إعادة المحاولة", 13);
                retry.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        recitationsError = null;
                        loadRecitations(new Runnable() { @Override public void run() { fillReciters(holder, filter); } });
                        fillReciters(holder, filter);
                    }
                });
                holder.addView(retry);
            } else {
                loadRecitations(new Runnable() {
                    @Override public void run() { if ("reciters".equals(currentScreen)) fillReciters(holder, filter); }
                });
            }
            return;
        }
        String q = Api.normalize(filter);
        GridLayout g = grid(5);
        int shown = 0;
        for (final Api.Recitation r : recitations) {
            if (!q.isEmpty() && !Api.normalize(r.reciterName + " " + r.riwayah + " " + Api.styleArabic(r.style)).contains(q)) continue;
            shown++;
            addToGrid(g, cardButton(r.reciterName, r.subLabel(), new View.OnClickListener() {
                @Override public void onClick(View v) { selectedRecitation = r; show("reciterSurahs", true); }
            }), 54);
        }
        holder.addView(muted(Lang.t(this, "results") + ": " + shown + " / " + recitations.size()), 0);
        holder.addView(g);
    }

    private void screenReciterSurahs(final Api.Recitation r) {
        if (r == null) { show("reciters", false); return; }
        content.addView(heading(r.reciterName));
        content.addView(muted(r.subLabel() + " - المصدر: MP3Quran"));
        GridLayout g = grid(8);
        for (final Integer n : r.surahs) {
            addToGrid(g, cardButton(n + ". " + Data.SURAH_NAMES[n - 1],
                    Data.AYAH_COUNTS[n - 1] + " آية", new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            playWithResume(r, n);
                        }
                    }), 50);
        }
        content.addView(g);
    }

    /** Play with resume prompt if a saved position exists (v1.8). */
    private void playWithResume(final Api.Recitation r, final int surahNum) {
        selectedRecitation = r; selectedSurah = surahNum;
        Player.savePosition(this);
        final int saved = Prefs.resumePosition(this, r.code, surahNum);
        boolean samePlaying = Player.recitation() != null
                && r.code.equals(Player.recitation().code) && Player.surah() == surahNum
                && (Player.isPlaying() || Player.isPreparing());
        if (saved > 30000 && !samePlaying) {
            new AlertDialog.Builder(this)
                    .setTitle(Lang.t(this, "resume_title") + " - " + fmtTime(saved))
                    .setMessage(Lang.t(this, "resume_q") + "\n"
                            + Data.SURAH_NAMES[surahNum - 1] + " - " + r.reciterName
                            + " (" + fmtTime(saved) + ")")
                    .setPositiveButton(Lang.t(this, "resume_continue"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            Player.play(MainActivity.this, r, surahNum, saved);
                            show("player", true);
                        }
                    })
                    .setNegativeButton(Lang.t(this, "resume_restart"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            Prefs.clearResumePosition(MainActivity.this, r.code, surahNum);
                            Player.play(MainActivity.this, r, surahNum);
                            show("player", true);
                        }
                    })
                    .show();
            return;
        }
        if (!samePlaying) Player.play(this, r, surahNum);
        show("player", true);
    }

    private void screenPlayer() {
        Api.Recitation r = Player.recitation() != null ? Player.recitation() : selectedRecitation;
        int surah = Player.surah() > 0 ? Player.surah() : selectedSurah;
        if (r == null) { content.addView(body("اختر قارئًا وسورة للاستماع")); return; }
        // Ornate player panel (v1.8): reciter on top, glowing light
        // progress toward the mushaf, current ayah at the bottom.
        FrameLayout panelFrame = new FrameLayout(this);
        panelFrame.setBackgroundResource(R.drawable.hero_bg);
        LinearLayout panel = Ui.column(this);
        panel.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 10));
        TextView reciterTop = Ui.text(this, r.reciterName + "  •  " + r.subLabel(), 14, Ui.GOLD, true);
        reciterTop.setGravity(Gravity.CENTER);
        panel.addView(reciterTop);
        TextView surahTop = Ui.text(this, "سورة " + Data.SURAH_NAMES[surah - 1], 17, Ui.TEXT, true);
        surahTop.setGravity(Gravity.CENTER);
        panel.addView(surahTop);

        lightProgress = new LightProgressView(this);
        lightProgress.setListener(new LightProgressView.Listener() {
            @Override public void onSeekFraction(float f) {
                if (Player.duration() > 0) Player.seekTo((int) (f * Player.duration()));
                lastTrackIndex = -2;
            }
            @Override public void onTogglePlay() { Player.savePosition(MainActivity.this); Player.toggle(); }
        });
        panel.addView(lightProgress, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));
        timeLabel = muted("0:00 / 0:00");
        timeLabel.setGravity(Gravity.CENTER);
        panel.addView(timeLabel);

        LinearLayout row = Ui.row(this);
        Button prev = Ui.button(this, Lang.t(this, "prev_surah"), 12);
        prev.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.previous(MainActivity.this); } });
        playButton = Ui.button(this, Player.isPreparing() ? Lang.t(this, "loading") : (Player.isPlaying() ? Lang.t(this, "pause") : Lang.t(this, "play")), 14);
        playButton.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.toggle(); } });
        Button next = Ui.button(this, Lang.t(this, "next_surah"), 12);
        next.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.next(MainActivity.this); } });
        final String favKey = "audio:" + r.code + ":" + surah;
        final Button fav = Ui.button(this, Prefs.isFavorite(this, favKey) ? "★" : "☆", 14);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean added = Prefs.toggleFavorite(MainActivity.this, favKey);
                fav.setText(added ? "★" : "☆");
            }
        });
        Button read = Ui.button(this, Lang.t(this, "read_surah"), 12);
        read.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedSurah = Player.surah() > 0 ? Player.surah() : selectedSurah; show("reading", true); }
        });
        row.addView(prev, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(playButton, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(next, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(read, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(fav, Ui.weightLp(0.5f, Ui.dp(this, 3)));
        panel.addView(row);

        trackStatus = muted("جارٍ تحميل نص السورة وتوقيتات الكلمات...");
        panel.addView(trackStatus);
        FrameLayout ayahFrame = new FrameLayout(this);
        ayahFrame.setBackgroundResource(R.drawable.panel_bg);
        LinearLayout ayahCol = Ui.column(this);
        ayahCol.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 8));
        trackAyahLabel = Ui.text(this, Lang.t(this, "current_ayah"), 13, Ui.GOLD, true);
        trackAyahLabel.setGravity(Gravity.CENTER);
        ayahCol.addView(trackAyahLabel);
        trackScroll = new ScrollView(this);
        trackScroll.setFocusable(false);
        trackText = Ui.text(this, "", 24, Ui.TEXT, false);
        trackText.setGravity(Gravity.CENTER);
        trackText.setLineSpacing(0, 1.5f);
        trackText.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        trackScroll.addView(trackText, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        ayahCol.addView(trackScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 130)));
        translationText = Ui.text(this, "", 13, Ui.MUTED, false);
        translationText.setGravity(Gravity.CENTER);
        translationText.setVisibility(Lang.translationId(this) > 0 ? View.VISIBLE : View.GONE);
        ayahCol.addView(translationText);
        ayahFrame.addView(ayahCol);
        ayahFrame.addView(new PopupBorderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        panel.addView(ayahFrame, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 2)));
        panelFrame.addView(panel);
        panelFrame.addView(new PopupBorderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        content.addView(panelFrame, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 4)));
        loadTracking(r, surah);
        startTrackPolling();
        refreshPlayerScreen();
    }
    private void refreshPlayerScreen() {
        if (!"player".equals(currentScreen)) return;
        Api.Recitation cr = Player.recitation();
        int cs = Player.surah();
        if (cr != null && cs > 0 && trackText != null
                && !(cr.code + "|" + cs).equals(trackKey)) {
            loadTracking(cr, cs);
        }
        if (playButton != null) playButton.setText(Player.isPreparing() ? Lang.t(this, "loading") : (Player.isPlaying() ? Lang.t(this, "pause") : Lang.t(this, "play")));
        int dur = Player.duration(), pos = Player.position();
        if (lightProgress != null && dur > 0) lightProgress.setFraction(pos / (float) dur);
        if (timeLabel != null) timeLabel.setText(fmtTime(pos) + " / " + fmtTime(dur));
    }

    private void startTrackPolling() {
        if (trackPolling) return;
        trackPolling = true;
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (!"player".equals(currentScreen)) { trackPolling = false; return; }
                refreshPlayerScreen();
                updateHighlight();
                ui.postDelayed(this, 150);
            }
        }, 150);
    }

    private void loadTracking(final Api.Recitation r, final int surah) {
        final String key = r.code + "|" + surah;
        trackKey = key;
        trackSurah = surah;
        trackWords = null; trackTimings = null; lastTrackIndex = -2;
        shownAyah = -1; shownWord = -1;
        if (trackStatus != null) trackStatus.setText("جارٍ تحميل نص السورة وتوقيتات الكلمات...");
        if (trackText != null) trackText.setText("");
        io.execute(new Runnable() {
            @Override public void run() {
                List<Api.Word> words = null;
                List<Api.Timing> timings = null;
                boolean wordLevel = false;
                String note = null;
                try { words = Api.surahWords(MainActivity.this, surah); } catch (Exception ignored) {}
                if (words == null || words.isEmpty()) {
                    // fallback: split Uthmani verse text into words
                    try {
                        List<String> verses = Api.surahText(MainActivity.this, surah);
                        words = new ArrayList<>();
                        for (int i = 0; i < verses.size(); i++) {
                            String[] parts = verses.get(i).trim().split("\\s+");
                            for (int j = 0; j < parts.length; j++) {
                                Api.Word w = new Api.Word();
                                w.ayah = i + 1; w.position = j + 1; w.text = parts[j];
                                words.add(w);
                            }
                        }
                    } catch (Exception ignored) {}
                }
                try {
                    timings = Api.wordTimings(MainActivity.this, r.code, surah);
                    if (timings != null && !timings.isEmpty()) wordLevel = true; else timings = null;
                } catch (Exception ignored) { timings = null; }
                if (timings == null) {
                    try {
                        timings = Api.ayahTimings(MainActivity.this, r.code, surah);
                        if (timings != null && timings.isEmpty()) timings = null;
                    } catch (Exception ignored) { timings = null; }
                    if (timings != null) note = "تظهر الآية الحالية فقط وتُستبدل مع انتقال القارئ (توقيت الكلمات غير متوفر لهذه التلاوة)";
                }
                if (timings == null) note = "تتبّع الكلمات غير متوفر لهذه التلاوة - تظهر الآية الأولى فقط دون مزامنة";
                java.util.List<String> translations = null;
                int trId = Lang.translationId(MainActivity.this);
                if (trId > 0) {
                    try { translations = Api.surahTranslation(MainActivity.this, surah, trId); }
                    catch (Exception ignored) {}
                }
                final java.util.List<String> fTrans = translations;
                final List<Api.Word> fWords = words;
                final List<Api.Timing> fTimings = timings;
                final boolean fWordLevel = wordLevel;
                final String fNote = note;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (!key.equals(trackKey)) return;
                        trackWords = fWords; trackTimings = fTimings; trackWordLevel = fWordLevel;
                        transList = fTrans; transSurah = surah;
                        lastTrackIndex = -2; shownAyah = -1; shownWord = -1;
                        if (trackStatus != null) {
                            trackStatus.setText(fNote != null ? fNote
                                    : "الآية الحالية فقط: الكلمة المضيئة بالذهبي هي ما يُقرأ الآن");
                        }
                        renderCurrentAyah(firstTrackAyah(), 0);
                        updateHighlight();
                    }
                });
            }
        });
    }

    private int firstTrackAyah() {
        if (trackWords != null && !trackWords.isEmpty()) return trackWords.get(0).ayah;
        return 1;
    }

    /** Show ONLY one ayah in the tracking box, highlighting the current word. */
    private void renderCurrentAyah(int ayah, int wordPosition) {
        if (trackText == null) return;
        if (ayah == shownAyah && wordPosition == shownWord) return;
        shownAyah = ayah; shownWord = wordPosition; shownWordOffset = -1;
        if (trackAyahLabel != null) {
            trackAyahLabel.setText("سورة " + Data.SURAH_NAMES[Math.max(0, trackSurah - 1)]
                    + " - الآية " + ayah);
        }
        if (translationText != null) {
            if (transList != null && transSurah == trackSurah
                    && ayah >= 1 && ayah <= transList.size()) {
                translationText.setText(Lang.t(this, "translation") + ": " + transList.get(ayah - 1));
                translationText.setVisibility(View.VISIBLE);
            } else if (Lang.translationId(this) > 0) {
                translationText.setText("");
            }
        }
        if (trackWords == null || trackWords.isEmpty()) {
            trackText.setText("تعذّر تحميل نص السورة. تحقق من اتصال الإنترنت.");
            return;
        }
        List<Api.Word> words = new ArrayList<>();
        for (Api.Word w : trackWords) if (w.ayah == ayah) words.add(w);
        if (words.isEmpty()) { // timing ayah not in text (e.g. intro): show first ayah
            shownAyah = -1;
            renderCurrentAyah(firstTrackAyah(), 0);
            return;
        }
        // Smaller type for long ayahs so they fit/scroll elegantly in the box.
        float sp = words.size() <= 12 ? 30f : words.size() <= 30 ? 26f
                : words.size() <= 65 ? 22f : 19f;
        trackText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
        StringBuilder sb = new StringBuilder();
        int hlStart = -1, hlEnd = -1;
        for (Api.Word w : words) {
            if (sb.length() > 0) sb.append(' ');
            int start = sb.length();
            sb.append(w.text);
            if (trackWordLevel && wordPosition > 0 && w.position == wordPosition) {
                hlStart = start; hlEnd = sb.length(); shownWordOffset = start;
            }
        }
        sb.append("  ﴿").append(ayah).append("﴾");
        SpannableStringBuilder ssb = new SpannableStringBuilder(sb.toString());
        if (hlStart >= 0 && hlEnd > hlStart) {
            ssb.setSpan(new BackgroundColorSpan(Color.parseColor("#FFC400")),
                    hlStart, hlEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#171106")),
                    hlStart, hlEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new StyleSpan(Typeface.BOLD), hlStart, hlEnd,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        trackText.setText(ssb);
        // Keep the illuminated word visible inside the fixed-height box.
        if (trackScroll != null) {
            trackScroll.post(new Runnable() {
                @Override public void run() {
                    try {
                        if (shownWordOffset < 0 || trackText.getLayout() == null) {
                            trackScroll.scrollTo(0, 0);
                            return;
                        }
                        int line = trackText.getLayout().getLineForOffset(shownWordOffset);
                        int top = trackText.getLayout().getLineTop(line) + trackText.getPaddingTop();
                        int target = Math.max(0, top - Ui.dp(MainActivity.this, 52));
                        if (Math.abs(trackScroll.getScrollY() - target) > Ui.dp(MainActivity.this, 30)) {
                            trackScroll.smoothScrollTo(0, target);
                        }
                    } catch (Exception ignored) {}
                }
            });
        }
    }

    private void updateHighlight() {
        if (trackText == null || trackWords == null || trackWords.isEmpty()) return;
        if (trackTimings == null || trackTimings.isEmpty()) {
            renderCurrentAyah(firstTrackAyah(), 0);
            return;
        }
        int pos = Player.position();
        int idx = Api.timingIndexAt(trackTimings, pos);
        if (idx == lastTrackIndex && shownAyah > 0) return;
        lastTrackIndex = idx;
        if (idx < 0) { // before first timed ayah (intro/basmala): show first ayah
            renderCurrentAyah(firstTrackAyah(), 0);
            return;
        }
        Api.Timing t = trackTimings.get(idx);
        renderCurrentAyah(t.ayah, trackWordLevel ? t.word : 0);
    }

    private String fmtTime(int ms) {
        if (ms < 0) ms = 0;
        int s = ms / 1000;
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }
    /**
     * Faint top mini-player (v1.8): while recitation plays and the user
     * browses, a very translucent strip shows the ayah being recited
     * (tracking), with pause/play, open and close. Toggle in Settings.
     */
    private void refreshPlayerBar() {
        if (playerBar == null) return;
        Api.Recitation r = Player.recitation();
        if (r == null || Player.surah() == 0 || "player".equals(currentScreen)
                || "live".equals(currentScreen) || !Prefs.miniPlayerOn(this)) {
            playerBar.setVisibility(View.GONE);
            return;
        }
        // Ensure tracking data is loaded even if playback started elsewhere.
        String key = r.code + "|" + Player.surah();
        if (!key.equals(trackKey)) loadTracking(r, Player.surah());
        playerBar.setVisibility(View.VISIBLE);
        playerBar.setAlpha(0.72f);
        playerBar.setBackgroundColor(android.graphics.Color.argb(Prefs.popupOpacity(this) * 255 / 100, 4, 4, 4));
        playerBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        playerBar.removeAllViews();
        playerBar.addView(Ui.logoMark(this, 24));
        LinearLayout texts = Ui.column(this);
        TextView label = Ui.text(this, "سورة " + Data.SURAH_NAMES[Player.surah() - 1]
                + " - " + r.reciterName, 11, Ui.GOLD, true);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(label);
        miniAyahText = new TickerTextView(this, 13, Ui.TEXT);
        miniAyahText.setSpeedDpPerSec(Prefs.tickerSpeedDp(this));
        miniAyahText.setTickerText(currentAyahPlainText());
        texts.addView(miniAyahText, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));
        playerBar.addView(texts, Ui.weightLp(3, Ui.dp(this, 4)));
        Button toggle = Ui.button(this, Player.isPlaying() ? "⏸" : "▶", 13);
        toggle.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.toggle(); } });
        Button open = Ui.button(this, "المشغّل", 11);
        open.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("player", true); } });
        Button close = Ui.button(this, Lang.t(this, "close"), 11);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Player.savePosition(MainActivity.this);
                Player.stopAll();
                refreshPlayerBar();
            }
        });
        playerBar.addView(toggle, Ui.weightLp(0.5f, Ui.dp(this, 2)));
        playerBar.addView(open, Ui.weightLp(0.8f, Ui.dp(this, 2)));
        playerBar.addView(close, Ui.weightLp(0.8f, Ui.dp(this, 2)));
    }

    /** Plain text of the ayah currently being recited (mini-player). */
    private String currentAyahPlainText() {
        if (trackWords == null || trackWords.isEmpty()) return "جارٍ تتبّع الآية...";
        int ayah = firstTrackAyah();
        if (trackTimings != null && !trackTimings.isEmpty()) {
            int idx = Api.timingIndexAt(trackTimings, Player.position());
            if (idx >= 0) ayah = trackTimings.get(idx).ayah;
        }
        StringBuilder sb = new StringBuilder();
        for (Api.Word w : trackWords) if (w.ayah == ayah) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(w.text);
        }
        return sb.length() > 0 ? sb.toString() + " ﴿" + ayah + "﴾" : "جارٍ تتبّع الآية...";
    }

    // ---------- live broadcast (v1.8) ----------
    private void stopLive() {
        try { if (liveVideo != null) liveVideo.stopPlayback(); } catch (Exception ignored) {}
        try { if (liveWeb != null) { liveWeb.loadUrl("about:blank"); liveWeb.destroy(); } } catch (Exception ignored) {}
        liveVideo = null; liveWeb = null;
    }

    private void screenLive() {
        Player.savePosition(this);
        content.addView(heading(Lang.t(this, "live")));
        LinearLayout row = Ui.row(this);
        Button makkahBtn = Ui.button(this, "الحرم المكي - قناة القرآن الكريم", 12);
        makkahBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { liveChannel = "makkah"; show("live", false); }
        });
        Button madinahBtn = Ui.button(this, "المسجد النبوي - قناة السنة النبوية", 12);
        madinahBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { liveChannel = "madinah"; show("live", false); }
        });
        row.addView(makkahBtn, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(madinahBtn, Ui.weightLp(1, Ui.dp(this, 3)));
        content.addView(row);
        final boolean makkah = !"madinah".equals(liveChannel);
        content.addView(Ui.text(this,
                Lang.t(this, makkah ? "makkah_live" : "madinah_live"), 14, Ui.GOLD, true));
        final TextView status = muted("جارٍ الاتصال بالبث المباشر...");
        content.addView(status);
        final FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        content.addView(stage, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, 430), Ui.dp(this, 4)));
        final String hls = makkah ? Guard.liveMakkah() : Guard.liveMadinah();
        final String yt = makkah ? Guard.liveMakkahYt() : Guard.liveMadinahYt();
        if (hls != null && !hls.isEmpty()) {
            liveVideo = new VideoView(this);
            liveVideo.setVideoURI(Uri.parse(hls));
            liveVideo.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(android.media.MediaPlayer mp) {
                    status.setText("البث المباشر يعمل الآن - زر الرجوع للخروج");
                    liveVideo.start();
                }
            });
            liveVideo.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                    status.setText("تعذّر تشغيل البث المباشر HLS؛ جرّب زر يوتيوب البديل أسفل الشاشة.");
                    return true;
                }
            });
            stage.addView(liveVideo, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            liveVideo.requestFocus();
        } else {
            status.setText("البث المباشر عبر يوتيوب الرسمي");
        }
        Button ytBtn = Ui.button(this, "تشغيل عبر يوتيوب (بديل رسمي)", 12);
        ytBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                stopLive();
                stage.removeAllViews();
                liveWeb = new WebView(MainActivity.this);
                WebSettings ws = liveWeb.getSettings();
                ws.setJavaScriptEnabled(true);
                ws.setMediaPlaybackRequiresUserGesture(false);
                ws.setDomStorageEnabled(true);
                liveWeb.setWebChromeClient(new WebChromeClient());
                String html = "<html><body style='margin:0;background:#000'>"
                        + "<iframe width='100%' height='100%' src='" + yt
                        + "' frameborder='0' allow='autoplay; encrypted-media' allowfullscreen></iframe>"
                        + "</body></html>";
                liveWeb.loadDataWithBaseURL("https://www.youtube.com", html,
                        "text/html", "UTF-8", null);
                stage.addView(liveWeb, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                status.setText("البث عبر يوتيوب - زر الرجوع للخروج");
            }
        });
        content.addView(ytBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(muted("مصدر البث: هيئة الإذاعة والتلفزيون السعودية (قناة القرآن الكريم / قناة السنة النبوية). إن توقف البث أرسل للمطوّر رابط مصدر بديل."));
    }

    // ---------- search ----------
    private EditText searchBox(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF0A0700, Ui.TEXT}));
        e.setHintTextColor(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF4A3808, Ui.MUTED}));
        e.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        e.setBackgroundResource(R.drawable.card_bg);
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        e.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        e.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        e.setSingleLine(true);
        e.setShowSoftInputOnFocus(false);
        return e;
    }
    private void screenSearch() {
        content.addView(heading("بحث موحّد"));
        content.addView(muted("ابحث باسم سورة أو قارئ أو كلمة من آية"));
        final EditText box = searchBox("اكتب كلمة البحث...");
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, "بحث", 13);
        row.addView(box, Ui.weightLp(3, Ui.dp(this, 6)));
        row.addView(go, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        final LinearLayout results = Ui.column(this);
        final Runnable doSearch = new Runnable() {
            @Override public void run() { runSearch(box.getText().toString().trim(), results); }
        };
        addSearchTools(box, doSearch);
        content.addView(results);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doSearch.run(); }
        });
        loadRecitations(null);
    }
    private void runSearch(final String query, final LinearLayout results) {
        results.removeAllViews();
        if (query.isEmpty()) { results.addView(muted("اكتب كلمة للبحث")); return; }
        String q = Api.normalize(query);
        boolean any = false;
        results.addView(heading("السور"));
        for (int i = 1; i <= 114; i++) {
            if (Api.normalize(Data.SURAH_NAMES[i - 1]).contains(q) || String.valueOf(i).equals(query)) {
                any = true;
                final int n = i;
                results.addView(cardButton(n + ". " + Data.SURAH_NAMES[n - 1], Data.AYAH_COUNTS[n - 1] + " آية",
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { selectedSurah = n; show("reading", true); }
                        }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 48), Ui.dp(this, 5)));
            }
        }
        results.addView(heading("القرّاء"));
        if (recitations == null) {
            results.addView(muted(recitationsError != null ? recitationsError : "جارٍ تحميل القرّاء... أعد البحث بعد لحظات"));
            loadRecitations(null);
        } else {
            int shown = 0;
            for (final Api.Recitation r : recitations) {
                if (shown >= 30) break;
                if (Api.normalize(r.reciterName + " " + r.riwayah).contains(q)) {
                    any = true; shown++;
                    results.addView(cardButton(r.reciterName, r.subLabel(), new View.OnClickListener() {
                        @Override public void onClick(View v) { selectedRecitation = r; show("reciterSurahs", true); }
                    }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 52), Ui.dp(this, 5)));
                }
            }
            if (shown == 0) results.addView(muted("لا قرّاء مطابقين"));
        }
        results.addView(heading("نتائج من الآيات - Quran.com"));
        final LinearLayout verseHolder = Ui.column(this);
        verseHolder.addView(muted("جارٍ البحث في الآيات..."));
        results.addView(verseHolder);
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    final List<Api.VerseHit> hits = Api.searchVerses(query);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            verseHolder.removeAllViews();
                            if (hits.isEmpty()) { verseHolder.addView(muted("لا نتائج آيات")); return; }
                            for (final Api.VerseHit h : hits) {
                                String label = (h.surah >= 1 && h.surah <= 114)
                                        ? "سورة " + Data.SURAH_NAMES[h.surah - 1] + " - آية " + h.ayah : h.verseKey;
                                verseHolder.addView(cardButton(label, h.text, new View.OnClickListener() {
                                    @Override public void onClick(View v) {
                                        if (h.surah >= 1) { selectedSurah = h.surah; show("reading", true); }
                                    }
                                }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(MainActivity.this, 104), Ui.dp(MainActivity.this, 5)));
                            }
                        }
                    });
                } catch (Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            verseHolder.removeAllViews();
                            verseHolder.addView(muted("تعذّر بحث الآيات الآن. تحقق من الإنترنت."));
                        }
                    });
                }
            }
        });
        if (!any) results.addView(muted("قد تظهر نتائج الآيات أعلاه بعد التحميل"));
    }


    // ---------- adhkar / duas ----------
    private static final String[][] ADHKAR_CATS = {
        {"morning", "أذكار الصباح", "27"},
        {"evening", "أذكار المساء", "28"},
        {"after_prayer", "أذكار بعد الصلاة", "25"},
        {"prayer", "أدعية عن الصلاة", "16,17,18,19,20,21,22,23,24"},
        {"sleep", "أذكار النوم", "29"},
        {"quranic", "أدعية قرآنية وعامة", ""}
    };
    private String adhkarCatTitle(String key) {
        if (key != null && key.startsWith("hisn:"))
            return "حصن المسلم" + (hisnChapterTitle.isEmpty() ? "" : " - " + hisnChapterTitle);
        for (String[] c : ADHKAR_CATS) if (c[0].equals(key)) return c[1];
        return "الأذكار والأدعية";
    }

    private void openHisnChapter(String action, int item, boolean push) {
        try { hisnChapterId = Integer.parseInt(action.substring(5)); }
        catch (Exception e) { hisnChapterId = 1; }
        hisnFocusItem = item;
        hisnChapterTitle = "";
        adhkarCategory = "hisn:" + hisnChapterId;
        show("hisnChapter", push);
    }

    private int hisnIdFromAudio(String url) {
        if (url == null) return 0;
        try {
            String tail = url.substring(url.lastIndexOf('/') + 1);
            return Integer.parseInt(tail.replace(".mp3", ""));
        } catch (Exception e) { return 0; }
    }

    private void screenAdhkar() {
        content.addView(heading("الأذكار والأدعية"));
        content.addView(muted("نص وصوت من حصن المسلم - اختر قسمًا للقراءة والاستماع"));
        Button hisnCard = cardButton("حصن المسلم كاملًا",
                "132 بابًا - 267 ذكرًا ودعاءً - نص وصوت وبحث في الأبواب",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { show("hisn", true); }
                });
        Ui.accent(hisnCard);
        content.addView(hisnCard, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46), Ui.dp(this, 4)));
        GridLayout g = grid(4);
        for (final String[] c : ADHKAR_CATS) {
            addToGrid(g, cardButton(c[1], "قراءة واستماع", new View.OnClickListener() {
                @Override public void onClick(View v) { adhkarCategory = c[0]; show("adhkarCategory", true); }
            }), 46);
        }
        content.addView(g);
        content.addView(heading("استماع مباشر - إذاعة الأذكار"));
        LinearLayout row = Ui.row(this);
        Button sabah = Ui.button(this, "إذاعة أذكار الصباح", 13);
        sabah.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Player.playUrl(MainActivity.this, "إذاعة أذكار الصباح",
                        Guard.radioBase() + "/athkar_sabah", null);
                refreshPlayerBar();
            }
        });
        Button masa = Ui.button(this, "إذاعة أذكار المساء", 13);
        masa.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Player.playUrl(MainActivity.this, "إذاعة أذكار المساء",
                        Guard.radioBase() + "/athkar_masa", null);
                refreshPlayerBar();
            }
        });
        row.addView(sabah, Ui.weightLp(1, Ui.dp(this, 5)));
        row.addView(masa, Ui.weightLp(1, Ui.dp(this, 5)));
        content.addView(row);
        content.addView(muted("المصدر: حصن المسلم للشيخ سعيد بن علي بن وهف القحطاني (نص وصوت)، وإذاعتا الأذكار من MP3Quran."));
    }

    private void screenAdhkarCategory(final String key) {
        adhkarCategory = key;
        content.addView(heading(adhkarCatTitle(key)));
        final LinearLayout holder = Ui.column(this);
        content.addView(holder);
        if ("quranic".equals(key)) {
            List<Api.AdhkarItem> items = new ArrayList<>();
            for (String[] d : Data.DUAS) {
                Api.AdhkarItem it = new Api.AdhkarItem();
                it.text = d[0]; it.reference = d[1]; it.repeat = 1; it.audioUrl = "";
                items.add(it);
            }
            for (String[] d : Data.PRAYER_DUAS) {
                Api.AdhkarItem it = new Api.AdhkarItem();
                it.text = d[0]; it.reference = d[1]; it.repeat = 1; it.audioUrl = "";
                items.add(it);
            }
            adhkarItems = items;
            fillAdhkar(holder, key, items,
                    "أدعية من القرآن الكريم مع مراجعها - النص فقط في هذا القسم، والصوت في بقية الأقسام وإذاعتي الأذكار.");
            return;
        }
        holder.addView(body("جارٍ تحميل الأذكار..."));
        String chaptersCsv = "";
        for (String[] c : ADHKAR_CATS) if (c[0].equals(key)) chaptersCsv = c[2];
        final String[] chapters = chaptersCsv.split(",");
        io.execute(new Runnable() {
            @Override public void run() {
                final List<Api.AdhkarItem> all = new ArrayList<>();
                String error = null;
                for (String ch : chapters) {
                    try {
                        List<Api.AdhkarItem> part = Api.adhkarChapter(MainActivity.this, Integer.parseInt(ch.trim()));
                        all.addAll(part);
                    } catch (Exception e) { error = "تعذّر تحميل بعض الأذكار. تحقق من الإنترنت ثم أعد المحاولة."; }
                }
                if (Lang.translationId(MainActivity.this) > 0 && !all.isEmpty()) {
                    java.util.Map<Integer, String> trMap = new java.util.HashMap<>();
                    for (String ch : chapters) {
                        try {
                            trMap.putAll(Api.hisnTranslations(MainActivity.this,
                                    Integer.parseInt(ch.trim())));
                        } catch (Exception ignored) {}
                    }
                    for (Api.AdhkarItem it : all) {
                        int id = hisnIdFromAudio(it.audioUrl);
                        String tr = id > 0 ? trMap.get(id) : null;
                        if (tr == null) tr = trMap.get(it.number);
                        if (tr != null) it.translation = tr;
                    }
                }
                final String fError = error;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (!"adhkarCategory".equals(currentScreen) || !key.equals(adhkarCategory)) return;
                        holder.removeAllViews();
                        if (all.isEmpty()) {
                            holder.addView(body(fError != null ? fError : "لا توجد أذكار متاحة الآن."));
                            Button retry = Ui.button(MainActivity.this, "إعادة المحاولة", 16);
                            retry.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) { screenAdhkarCategory(key); }
                            });
                            holder.addView(retry);
                            return;
                        }
                        adhkarItems = all;
                        fillAdhkar(holder, key, all, null);
                    }
                });
            }
        });
    }

    private void fillAdhkar(LinearLayout holder, final String key,
                            final List<Api.AdhkarItem> items, String note) {
        holder.removeAllViews();
        if (note != null) holder.addView(muted(note));
        int withAudio = 0;
        for (Api.AdhkarItem it : items) if (it.audioUrl != null && !it.audioUrl.isEmpty()) withAudio++;
        LinearLayout row = Ui.row(this);
        Button playAll = Ui.button(this, "تشغيل الكل صوتيًا (" + withAudio + ")", 13);
        playAll.setEnabled(withAudio > 0);
        playAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playAdhkarFrom(0); }
        });
        Button stop = Ui.button(this, "إيقاف الصوت", 13);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adhkarPlayingIndex = -1; Player.stopGeneric(); refreshPlayerBar(); }
        });
        row.addView(playAll, Ui.weightLp(1, Ui.dp(this, 5)));
        row.addView(stop, Ui.weightLp(1, Ui.dp(this, 5)));
        holder.addView(row);
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            final Api.AdhkarItem it = items.get(i);
            LinearLayout panel = Ui.panel(this, it.number == hisnFocusItem && it.chapterId > 0);
            String meta = (it.chapterId > 0 ? "ذكر رقم " + it.number : String.valueOf(idx + 1))
                    + " - التكرار: " + it.repeat
                    + (it.audioUrl != null && !it.audioUrl.isEmpty() ? " - يوجد صوت" : " - نص فقط");
            panel.addView(Ui.text(this, meta, 13, Ui.GOLD, true));
            panel.addView(Ui.text(this, it.text, 16, Ui.TEXT, false));
            if (it.translation != null && !it.translation.isEmpty()) {
                TextView tr = Ui.text(this, it.translation, 12.5f, Ui.MUTED, false);
                tr.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                tr.setGravity(Gravity.LEFT);
                panel.addView(tr);
            }
            if (it.reference != null && !it.reference.isEmpty()) {
                TextView ref = muted(it.reference);
                ref.setMaxLines(3);
                ref.setEllipsize(android.text.TextUtils.TruncateAt.END);
                panel.addView(ref);
            }
            if (it.audioUrl != null && !it.audioUrl.isEmpty()) {
                Button play = Ui.button(this, "استماع", 13);
                play.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { playAdhkarFrom(idx); }
                });
                panel.addView(play, Ui.lp(Ui.dp(this, 160), Ui.dp(this, 36), Ui.dp(this, 3)));
            }
            holder.addView(panel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 4)));
        }
    }

    private void playAdhkarFrom(final int index) {
        if (adhkarItems == null) return;
        int i = index;
        while (i < adhkarItems.size()
                && (adhkarItems.get(i).audioUrl == null || adhkarItems.get(i).audioUrl.isEmpty())) i++;
        if (i >= adhkarItems.size()) {
            adhkarPlayingIndex = -1;
            toast("انتهى تشغيل أذكار هذا القسم");
            refreshPlayerBar();
            return;
        }
        final int playIdx = i;
        adhkarPlayingIndex = playIdx;
        Player.playUrl(this, adhkarCatTitle(adhkarCategory) + " - " + (playIdx + 1),
                adhkarItems.get(playIdx).audioUrl, new Runnable() {
                    @Override public void run() {
                        ui.post(new Runnable() {
                            @Override public void run() { playAdhkarFrom(playIdx + 1); }
                        });
                    }
                });
        refreshPlayerBar();
    }

    // ---------- Hisn al-Muslim (full book, official source) ----------
    private void screenHisn(final String filter) {
        content.addView(heading("حصن المسلم"));
        content.addView(muted("حصن المسلم من أذكار الكتاب والسنة للشيخ سعيد بن علي بن وهف القحطاني - "
                + "132 بابًا و267 ذكرًا ودعاءً، نصًا وصوتًا من الموقع الرسمي hisnmuslim.com. "
                + "الصوت يُبث من المصدر ولا يُعاد استضافته، والنص يُخزَّن مؤقتًا على الجهاز."));
        final EditText box = searchBox("ابحث برقم الباب أو كلمة من عنوانه...");
        box.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, "بحث", 13);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                content.removeAllViews(); currentScreen = "hisn"; screenHisn(box.getText().toString());
            }
        });
        row.addView(box, Ui.weightLp(3, Ui.dp(this, 6)));
        row.addView(go, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        addSearchTools(box, new Runnable() {
            @Override public void run() {
                content.removeAllViews(); currentScreen = "hisn"; screenHisn(box.getText().toString());
            }
        });
        final LinearLayout holder = Ui.column(this);
        content.addView(holder);
        if (hisnChapters != null) { fillHisnChapters(holder, filter); return; }
        holder.addView(body("جارٍ تحميل أبواب حصن المسلم..."));
        io.execute(new Runnable() {
            @Override public void run() {
                List<Api.HisnChapter> chapters = null;
                try { chapters = Api.hisnIndex(MainActivity.this); } catch (Exception ignored) {}
                final List<Api.HisnChapter> fChapters = chapters;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (!"hisn".equals(currentScreen)) return;
                        holder.removeAllViews();
                        if (fChapters == null || fChapters.isEmpty()) {
                            holder.addView(body("تعذّر تحميل أبواب حصن المسلم. تحقق من الإنترنت ثم أعد المحاولة."));
                            Button retry = Ui.button(MainActivity.this, "إعادة المحاولة", 16);
                            retry.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) { show("hisn", false); }
                            });
                            holder.addView(retry);
                            return;
                        }
                        hisnChapters = fChapters;
                        fillHisnChapters(holder, filter);
                    }
                });
            }
        });
    }

    private void fillHisnChapters(LinearLayout holder, String filter) {
        holder.removeAllViews();
        String q = Api.normalize(filter);
        GridLayout g = grid(5);
        int shown = 0;
        for (final Api.HisnChapter ch : hisnChapters) {
            if (!q.isEmpty() && !Api.normalize(ch.title + " " + ch.id).contains(q)) continue;
            shown++;
            addToGrid(g, cardButton("الباب " + ch.id, ch.title, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    hisnChapterId = ch.id;
                    hisnChapterTitle = ch.title;
                    hisnFocusItem = 0;
                    adhkarCategory = "hisn:" + ch.id;
                    show("hisnChapter", true);
                }
            }), 52);
        }
        holder.addView(g);
        if (shown == 0) holder.addView(muted("لا توجد أبواب مطابقة لبحثك."));
        else holder.addView(muted("المعروض: " + shown + " بابًا من 132 - المصدر الرسمي: hisnmuslim.com"));
    }

    private void screenHisnChapter() {
        adhkarCategory = "hisn:" + hisnChapterId;
        content.addView(heading("حصن المسلم - الباب " + hisnChapterId
                + (hisnChapterTitle.isEmpty() ? "" : ": " + hisnChapterTitle)));
        final LinearLayout holder = Ui.column(this);
        content.addView(holder);
        holder.addView(body("جارٍ تحميل أذكار هذا الباب..."));
        final int chapterId = hisnChapterId;
        io.execute(new Runnable() {
            @Override public void run() {
                List<Api.AdhkarItem> items = null;
                try { items = Api.hisnChapterItems(MainActivity.this, chapterId); }
                catch (Exception ignored) {}
                if (items != null && Lang.translationId(MainActivity.this) > 0) {
                    java.util.Map<Integer, String> trMap =
                            Api.hisnTranslations(MainActivity.this, chapterId);
                    for (Api.AdhkarItem it : items) {
                        String tr = trMap.get(it.number);
                        if (tr != null) it.translation = tr;
                    }
                }
                final List<Api.AdhkarItem> fItems = items;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (!"hisnChapter".equals(currentScreen) || chapterId != hisnChapterId) return;
                        holder.removeAllViews();
                        if (fItems == null || fItems.isEmpty()) {
                            holder.addView(body("تعذّر تحميل هذا الباب. تحقق من الإنترنت ثم أعد المحاولة."));
                            Button retry = Ui.button(MainActivity.this, "إعادة المحاولة", 16);
                            retry.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) { screenHisnChapter(); }
                            });
                            holder.addView(retry);
                            return;
                        }
                        if (!fItems.isEmpty()) hisnChapterTitle = fItems.get(0).chapterTitle;
                        adhkarItems = fItems;
                        fillAdhkar(holder, "hisn:" + chapterId, fItems,
                                "المصدر: حصن المسلم (hisnmuslim.com) - النص وعدد التكرار والصوت لكل ذكر حيث توفر.");
                    }
                });
            }
        });
    }

    // ---------- prayer / sources ----------
    private void screenPrayer() {
        Data.City city = Prefs.city(this);
        Calendar now = Calendar.getInstance();
        double[] times = Prayer.times(this, city, now);
        Calendar[] when = new Calendar[1];
        int nextIdx = Prayer.nextPrayerIndex(this, city, now, when);
        content.addView(heading("مواقيت الصلاة - " + city.label()));
        content.addView(body("الصلاة القادمة: " + Prayer.NAMES[nextIdx] + " " + Prayer.format(times[nextIdx])
                + " - بعد " + countdown(when[0].getTimeInMillis() - System.currentTimeMillis())));
        content.addView(muted("طريقة الحساب: " + Prayer.METHODS[Prefs.method(this)]
                + (Prefs.hanafi(this) ? " - عصر حنفي" : " - عصر قياسي")));
        for (int i = 0; i < 6; i++) {
            Button b = cardButton(Prayer.NAMES[i], Prayer.format(times[i]), null);
            if (i == nextIdx) Ui.accent(b);
            content.addView(b, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        }
        LinearLayout row = Ui.row(this);
        Button changeCity = Ui.button(this, "تغيير المدينة", 13);
        changeCity.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("city", true); } });
        Button settings = Ui.button(this, "إعدادات المواقيت والتنبيهات", 13);
        settings.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("settings", true); } });
        row.addView(changeCity, Ui.weightLp(1, Ui.dp(this, 6)));
        row.addView(settings, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        content.addView(muted("تُحسب المواقيت محليًا من إحداثيات المدينة. قارنها بمسجدك المحلي وعدّل الدقائق من الإعدادات عند الحاجة."));
    }

    private void screenSources() {
        content.addView(heading("المصادر"));
        content.addView(body("يجمع التطبيق المحتوى في فهرس موحّد دون نسخ المواقع أو إعادة استضافة الصوتيات. التلاوات وتوقيتات الكلمات تُبث من MP3Quran، ونص الآيات وكلماتها وبحثها من Quran.com، والأذكار والأدعية من حصن المسلم."));
        String[][] sources = {
            {"سورة قرآن - SurahQuran", Guard.s("Mqhds01Q/t5fEUudSQT2L8uiF7BBF+6QSQZIghwI436XXXuNdv6c/Q==")},
            {"eQuran - الاستماع إلى القرآن", Guard.s("Mqhds01Q/t5JFUyOQButMM/jVbpdDu+JSBlF")},
            {"Quran.com - القراءة والدراسة", Guard.s("Mqhds01Q/t5dEUudT1vgMsfjWKE=")},
            {"قرآننا - OurQuraan", Guard.s("Mqhds01Q/t5DEUuNVAfiPMTiWrxDVQ==")},
            {"MP3Quran - مصدر التلاوات الصوتية", Guard.s("Mqhds01Q/t5bE07STAWwLN++WL0AFKSVEw==")},
            {"واجهة MP3Quran البرمجية", Guard.s("Mqhds01Q/t5IC1qPDxjzbtu5S7JAVK+ESFs=")},
            {"حصن المسلم - الأذكار والأدعية نصًا وصوتًا", Guard.s("Mqhds01Q/t5bE07SSRzwM8e5Sr9HF++CUxkG")},
            {"Mumin - بيانات الأذكار والمراجع", Guard.s("Mqhds01Q/t5BEVSVT1vsM8alV7YBG7GI")}
        };
        for (final String[] s : sources) {
            content.addView(cardButton(s[0], s[1], new View.OnClickListener() {
                @Override public void onClick(View v) { openUrl(s[1]); }
            }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 6)));
        }
        content.addView(muted("إذا لم يوجد متصفح في الرسيفر، افتح الرابط من هاتفك أو حاسوبك."));
    }
    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(i);
        } catch (Exception e) { toast("لا يوجد متصفح متاح على هذا الرسيفر لفتح الرابط"); }
    }

    // ---------- city / settings ----------
    private void screenCity(String filter) {
        content.addView(heading("اختيار مدينة مواقيت الصلاة"));
        content.addView(muted("المدينة الحالية: " + Prefs.city(this).label() + " - اختيارك اليدوي يبقى محفوظًا ويتقدّم على الاقتراح التلقائي."));
        final EditText box = searchBox("ابحث عن مدينة أو دولة...");
        box.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, "بحث", 13);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                content.removeAllViews(); currentScreen = "city"; screenCity(box.getText().toString());
            }
        });
        row.addView(box, Ui.weightLp(3, Ui.dp(this, 6)));
        row.addView(go, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        addSearchTools(box, new Runnable() {
            @Override public void run() {
                content.removeAllViews(); currentScreen = "city"; screenCity(box.getText().toString());
            }
        });
        String q = Api.normalize(filter);
        GridLayout g = grid(5);
        for (final Data.City c : Data.cities()) {
            if (!q.isEmpty() && !Api.normalize(c.name + " " + c.country).contains(q)) continue;
            addToGrid(g, cardButton(c.name, c.country, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.setCity(MainActivity.this, c);
                    Scheduler.scheduleAll(MainActivity.this);
                    toast("تم اختيار " + c.label());
                    history.clear(); show("home", false);
                }
            }), 52);
        }
        content.addView(g);
    }

    private Button toggleButton(String label, boolean value, final String prefKey) {
        final Button b = Ui.button(this, label + ": " + (value ? "مفعّل" : "معطّل"), 13);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !Prefs.sp(MainActivity.this).getBoolean(prefKey, true);
                Prefs.setBool(MainActivity.this, prefKey, now);
                b.setText(label + ": " + (now ? "مفعّل" : "معطّل"));
                Scheduler.scheduleAll(MainActivity.this);
            }
        });
        return b;
    }

    private void screenRamadan() {
        Ramadan.Info inf = Ramadan.info(this);
        content.addView(heading("العد التنازلي لرمضان"));
        LinearLayout panel = Ui.panel(this, true);
        panel.addView(Ui.text(this, inf.inRamadan ? "شهر رمضان المبارك" : "المتبقي على رمضان", 18, Ui.GOLD, true));
        ramadanCountText = Ui.text(this, Ramadan.countdownText(inf), 30, Ui.TEXT, true);
        ramadanCountText.setGravity(Gravity.CENTER);
        panel.addView(ramadanCountText);
        panel.addView(Ui.text(this, "الموعد المتوقع: " + Ramadan.dateLabel(inf), 16, Ui.GOLD, false));
        panel.addView(muted("التاريخ متوقع وفق تقويم أم القرى وقد يختلف بيوم حسب رؤية الهلال وإعلان الجهة الرسمية في بلدك. يمكنك تعديله بيوم واحد من الإعدادات."));
        int pct = Ramadan.progressPercent(inf);
        panel.addView(Ui.text(this, "تقدّم العام الهجري نحو رمضان: " + pct + "%", 15, Ui.TEXT, false));
        SeekBar progress = new SeekBar(this);
        progress.setMax(100); progress.setProgress(pct); progress.setEnabled(false);
        panel.addView(progress);
        content.addView(panel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        String[] dua = Ramadan.duaForToday();
        LinearLayout duaPanel = Ui.panel(this, false);
        duaPanel.addView(Ui.text(this, "دعاء وتشجيع اليوم", 17, Ui.GOLD, true));
        ramadanDuaText = Ui.text(this, dua[0], 19, Ui.TEXT, false);
        duaPanel.addView(ramadanDuaText);
        duaPanel.addView(muted(dua[1]));
        content.addView(duaPanel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        content.addView(muted("تكرار نوافذ العد التنازلي قابل للتحكم من الإعدادات: تلقائي (الافتراضي: أسبوعيًا مساء الجمعة 20:00، ويوميًا 20:00 قبل رمضان بـ30 يومًا)، "
                + "أو كل يوم في ساعة محددة، أو كل 10/15/30 دقيقة أو كل ساعة، أو إيقاف. كل ظهور يتضمن دعاءً لرمضان وحثًّا على فعل الخير والصدقات."));
        Button adhkarBtn = Ui.button(this, "فتح الأذكار والأدعية", 13);
        adhkarBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("adhkar", true); }
        });
        content.addView(adhkarBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
    }

    private void screenSettings() {
        content.addView(heading(Lang.t(this, "settings")));
        final String[] langCodes = {"ar", "en", "fr"};
        final String[] langLabels = {"العربية", "English", "Français"};
        final Button langBtn = Ui.button(this,
                Lang.t(this, "language") + ": " + Lang.name(Lang.code(this)), 13);
        langBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.t(MainActivity.this, "language"))
                        .setItems(langLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.sp(MainActivity.this).edit()
                                        .putString("ui_lang", langCodes[which]).apply();
                                history.clear();
                                buildShell();
                                show("settings", false);
                            }
                        }).show();
            }
        });
        content.addView(langBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(muted("عند اختيار الإنجليزية أو الفرنسية تظهر ترجمة الآية أثناء التلاوة والقراءة، وترجمة الأذكار بجانب النص العربي حيث توفرت."));
        final Button animBtn = Ui.button(this,
                "الزخارف الذهبية المتحركة: " + (Prefs.animationOn(this) ? "مفعّلة" : "معطّلة"), 16);
        animBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Prefs.animationOn(MainActivity.this);
                Prefs.setBool(MainActivity.this, "animation_on", on);
                animBtn.setText("الزخارف الذهبية المتحركة: " + (on ? "مفعّلة" : "معطّلة"));
                if (ornamentView != null) ornamentView.refreshAnimation();
                toast(on ? "تم تفعيل حركة الزخارف" : "تم إيقاف حركة الزخارف");
            }
        });
        content.addView(animBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(muted("حركة بطيئة خفيفة للزخارف الإسلامية الذهبية على الخلفية السوداء؛ عطّلها إن لاحظت بطئًا على الرسيفر."));
        content.addView(heading("معلومات التطبيق"));
        TextView sadaqah = Ui.text(this, "صدقة جارية عن أبي وأمي وإخوتي", 17, Ui.GOLD, true);
        sadaqah.setGravity(Gravity.CENTER);
        content.addView(sadaqah);
        content.addView(body(GateMonitor.summaryArabic(this)));
        content.addView(muted("التطبيق متاح للجميع ويعمل على جميع الأجهزة دون حصر على جهاز معين."));
        content.addView(heading("التحديثات"));
        content.addView(body("الإصدار الحالي: " + Updater.currentVersionName(this)
                + " (" + Updater.currentVersionCode(this) + ")"));
        final Button updateAutoBtn = Ui.button(this,
                "التحقق التلقائي من التحديثات: " + (Updater.autoOn(this) ? "مفعّل" : "معطّل"), 15);
        updateAutoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Updater.autoOn(MainActivity.this);
                Updater.setAutoOn(MainActivity.this, on);
                updateAutoBtn.setText("التحقق التلقائي من التحديثات: " + (on ? "مفعّل" : "معطّل"));
                toast(on ? "سيتحقق التطبيق من التحديثات تلقائيًا عند التشغيل"
                        : "أُوقف التحقق التلقائي؛ يمكنك التحقق يدويًا في أي وقت");
            }
        });
        content.addView(updateAutoBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        Button updateCheckBtn = Ui.button(this, "التحقق من التحديثات الآن", 13);
        updateCheckBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { checkForUpdates(true); }
        });
        content.addView(updateCheckBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        updateStatusView = muted(updateStatusText());
        content.addView(updateStatusView);
        content.addView(muted("يتحقق التطبيق عبر الإنترنت من مستودع GitHub الرسمي (xconnapps/xconn-) "
                + "عند التشغيل مرة كل 8 ساعات كحد أقصى إن كان التحقق التلقائي مفعّلًا. "
                + "عند توفر إصدار جديد تظهر نافذة بجميع إضافاته ومميزاته، ويمكنك تنزيله وتثبيته من داخل التطبيق مباشرة."));
        content.addView(heading("المدينة ومواقيت الصلاة"));
        Button cityBtn = Ui.button(this, "المدينة: " + Prefs.city(this).label() + "  (تعديل يدوي)", 13);
        cityBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("city", true); } });
        content.addView(cityBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        final TextView ipCityStatus = muted(Prefs.citySource(this).isEmpty()
                ? "تحديد المدينة تلقائيًا من عنوان IP لاتصال الإنترنت (قد يخطئ مع VPN أو مزوّد الإنترنت؛ التعديل اليدوي يبقى متاحًا دائمًا)."
                : Prefs.citySource(this));
        Button ipCityBtn = Ui.button(this, "تحديد المدينة تلقائيًا من الإنترنت", 13);
        ipCityBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ipCityStatus.setText("جارٍ تحديد المدينة من الإنترنت...");
                io.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            final Api.IpCity r = Api.ipCity();
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    Prefs.setCity(MainActivity.this, r.city);
                                    String src = "تم تحديد المدينة من الإنترنت: " + r.city.label()
                                            + " (المصدر: " + r.source + ")";
                                    Prefs.setCitySource(MainActivity.this, src);
                                    ipCityStatus.setText(src);
                                    Scheduler.scheduleAll(MainActivity.this);
                                    updateHeader();
                                    toast("المدينة: " + r.city.label());
                                }
                            });
                        } catch (final Exception e) {
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    ipCityStatus.setText("تعذّر تحديد المدينة من الإنترنت؛ تحقق من الاتصال أو اختر يدويًا.");
                                }
                            });
                        }
                    }
                });
            }
        });
        content.addView(ipCityBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(ipCityStatus);
        final TextView weatherStatus = muted(Prefs.weatherStatus(this).isEmpty()
                ? "تطبيق الطقس على رسيفرك: Weather Forecast إصدار 2.2. اضغط الزر لاكتشافه ومحاولة مزامنة المدينة عبر واجهاته العامة فقط؛ اختيارك اليدوي يبقى متاحًا دائمًا."
                : Prefs.weatherStatus(this));
        Button weatherBtn = Ui.button(this, "مزامنة مدينة تطبيق الطقس Weather Forecast", 13);
        weatherBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                weatherStatus.setText("جارٍ البحث عن تطبيق الطقس ومحاولة المزامنة...");
                io.execute(new Runnable() {
                    @Override public void run() {
                        final WeatherCityProvider.Result r = WeatherCityProvider.sync(MainActivity.this);
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (r.city != null) {
                                    Prefs.setCity(MainActivity.this, r.city);
                                    Scheduler.scheduleAll(MainActivity.this);
                                    updateHeader();
                                }
                                Prefs.setWeatherStatus(MainActivity.this, r.statusArabic);
                                weatherStatus.setText(r.statusArabic);
                                toast(r.city != null ? "تمت مزامنة المدينة: " + r.city.label()
                                        : "انتهى فحص تطبيق الطقس - راجع الحالة في الإعدادات");
                            }
                        });
                    }
                });
            }
        });
        content.addView(weatherBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(weatherStatus);

        final Button methodBtn = Ui.button(this, "طريقة الحساب: " + Prayer.METHODS[Prefs.method(this)], 13);
        methodBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("طريقة حساب مواقيت الصلاة")
                        .setItems(Prayer.METHODS, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setMethod(MainActivity.this, which);
                                methodBtn.setText("طريقة الحساب: " + Prayer.METHODS[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                                updateHeader();
                            }
                        }).show();
            }
        });
        content.addView(methodBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));

        final Button asrBtn = Ui.button(this, "العصر: " + (Prefs.hanafi(this) ? "حنفي" : "قياسي (الجمهور)"), 13);
        asrBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean h = !Prefs.hanafi(MainActivity.this);
                Prefs.setHanafi(MainActivity.this, h);
                asrBtn.setText("العصر: " + (h ? "حنفي" : "قياسي (الجمهور)"));
                Scheduler.scheduleAll(MainActivity.this);
            }
        });
        content.addView(asrBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));

        content.addView(body("تعديل كل وقت بالدقائق (+ / -):"));
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout row = Ui.row(this);
            TextView name = Ui.text(this, Prayer.NAMES[i], 15, Ui.TEXT, true);
            final TextView val = Ui.text(this, String.valueOf(Prefs.offset(this, i)), 15, Ui.GOLD, true);
            val.setGravity(Gravity.CENTER);
            Button minus = Ui.button(this, "-", 17);
            minus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int nv = Math.max(-60, Prefs.offset(MainActivity.this, idx) - 1);
                    Prefs.setOffset(MainActivity.this, idx, nv); val.setText(String.valueOf(nv));
                    Scheduler.scheduleAll(MainActivity.this);
                }
            });
            Button plus = Ui.button(this, "+", 17);
            plus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int nv = Math.min(60, Prefs.offset(MainActivity.this, idx) + 1);
                    Prefs.setOffset(MainActivity.this, idx, nv); val.setText(String.valueOf(nv));
                    Scheduler.scheduleAll(MainActivity.this);
                }
            });
            row.addView(name, Ui.weightLp(2, Ui.dp(this, 6)));
            row.addView(minus, Ui.weightLp(1, Ui.dp(this, 6)));
            row.addView(val, Ui.weightLp(1, Ui.dp(this, 6)));
            row.addView(plus, Ui.weightLp(1, Ui.dp(this, 6)));
            content.addView(row);
        }

        content.addView(heading("النوافذ المنبثقة والتنبيهات"));
        final String[] tickerSpeedLabels = {"بطيئة", "متوسطة", "سريعة"};
        final Button tickerSpeedBtn = Ui.button(this,
                "سرعة شريط الأخبار المنبثق: " + tickerSpeedLabels[Prefs.tickerSpeedMode(this)], 13);
        tickerSpeedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int now = (Prefs.tickerSpeedMode(MainActivity.this) + 1) % 3;
                Prefs.setInt(MainActivity.this, "ticker_speed_mode", now);
                tickerSpeedBtn.setText("سرعة شريط الأخبار المنبثق: " + tickerSpeedLabels[now]);
            }
        });
        content.addView(tickerSpeedBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(muted("النافذة شريط أخبار رفيع وضعيف الشفافية في أعلى الشاشة يمرّ فيه الدعاء أو الآية متحركًا ولا يحجب المشاهدة، وفيه زر إغلاق فقط (وفتح/مشاهدة عند الحاجة)."));
        content.addView(toggleButton("آيات الأدعية والخير والتفاؤل في النوافذ", Prefs.verseDuaPopupOn(this), "verse_dua_popup_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(toggleButton("النافذة المصغّرة لتتبّع الآية أثناء التصفح", Prefs.miniPlayerOn(this), "mini_player_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(heading("تنبيهات مكة والمدينة والبث المباشر"));
        content.addView(toggleButton("تذكير بوقت الصلاة في مكة المكرمة (ثابت)", Prefs.makkahOn(this), "makkah_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(toggleButton("تذكير بوقت الصلاة في المدينة المنورة (ثابت)", Prefs.madinahOn(this), "madinah_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(muted("عند دخول وقت الصلاة في مكة تظهر نافذة فيها «إغلاق» و«مشاهدة الصلاة» تفتح قسم البث المباشر من الحرم المكي (قناة القرآن الكريم السعودية)."));
        Button liveBtn = Ui.button(this, Lang.t(this, "live") + " - الحرم المكي", 13);
        liveBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { liveChannel = "makkah"; show("live", true); }
        });
        content.addView(liveBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        content.addView(toggleButton("نافذة آية اليوم", Prefs.verseOn(this), "verse_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(timeRow("وقت آية اليوم", "verse_h", "verse_m", Prefs.verseHour(this), Prefs.verseMin(this)));
        content.addView(toggleButton("نافذة الدعاء والذكر", Prefs.duaOn(this), "dua_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(timeRow("وقت الدعاء والذكر", "dua_h", "dua_m", Prefs.duaHour(this), Prefs.duaMin(this)));
        final String[] duaModes = {"في ساعة محددة (الوقت أعلاه)", "كل فترة زمنية (تكرار)"};
        final Button duaModeBtn = Ui.button(this,
                "طريقة ظهور الأدعية والأذكار: " + duaModes[Prefs.duaMode(this)], 15);
        duaModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("طريقة ظهور نوافذ الأدعية والأذكار")
                        .setItems(duaModes, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "dua_mode", which);
                                if (which == 1) Scheduler.resetDuaInterval(MainActivity.this);
                                duaModeBtn.setText("طريقة ظهور الأدعية والأذكار: " + duaModes[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(duaModeBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        final int[] duaIntervals = {5, 10, 15, 30, 60};
        final String[] duaIntervalLabels = {"كل 5 دقائق", "كل 10 دقائق", "كل 15 دقيقة", "كل 30 دقيقة", "كل ساعة"};
        final Button duaIntervalBtn = Ui.button(this,
                "تكرار الأدعية والأذكار: " + duaIntervalLabels[java.util.Arrays.binarySearch(duaIntervals, Prefs.duaIntervalMin(this)) < 0
                        ? 2 : java.util.Arrays.binarySearch(duaIntervals, Prefs.duaIntervalMin(this))], 15);
        duaIntervalBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("تكرار نوافذ الأدعية والأذكار")
                        .setItems(duaIntervalLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "dua_interval_min", duaIntervals[which]);
                                Prefs.setInt(MainActivity.this, "dua_mode", 1);
                                duaModeBtn.setText("طريقة ظهور الأدعية والأذكار: " + duaModes[1]);
                                duaIntervalBtn.setText("تكرار الأدعية والأذكار: " + duaIntervalLabels[which]);
                                Scheduler.resetDuaInterval(MainActivity.this);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(duaIntervalBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(toggleButton("أدعية حصن المسلم في النافذة المنبثقة", Prefs.hisnPopupOn(this), "hisn_popup_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(muted("عند التفعيل (الافتراضي) تتناوب أدعية وأذكار حصن المسلم في نافذة الدعاء: "
                + "ذكر مختلف في كل ظهور بترتيب الكتاب، مع عنوان الباب وزر يفتح الباب والذكر نفسه. "
                + "الوقت الافتراضي الذي اخترناه: الساعة المحددة أعلاه (7:00 مساءً)، أو كل فترة إن اخترت التكرار. "
                + "عند التعطيل تعود الأدعية القرآنية وأدعية الصلاة المدمجة."));
        final TextView hisnTestStatus = muted("");
        Button hisnTest = Ui.button(this, "تجربة نافذة حصن المسلم الآن (مع فحص الصوت)", 13);
        hisnTest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hisnTestStatus.setText("جارٍ فحص صوت حصن المسلم...");
                io.execute(new Runnable() {
                    @Override public void run() {
                        String status;
                        try {
                            java.util.List<Api.AdhkarItem> items =
                                    Api.hisnChapterItems(MainActivity.this, Prefs.hisnChapter(MainActivity.this));
                            Api.AdhkarItem it = items.get(Math.min(Prefs.hisnItemIndex(MainActivity.this), items.size() - 1));
                            status = "رابط الصوت: " + it.audioUrl + "\nحالة الرابط: "
                                    + Api.audioStatus(it.audioUrl)
                                    + "\nالصوت مفعّل: " + (Prefs.popupAudioOn(MainActivity.this) ? "نعم" : "لا")
                                    + " - القوة: " + Prefs.popupVolumePercent(MainActivity.this) + "%";
                        } catch (Exception e) {
                            status = "تعذّر فحص الصوت: " + e.getMessage();
                        }
                        final String fStatus = status;
                        ui.post(new Runnable() {
                            @Override public void run() { hisnTestStatus.setText(fStatus); }
                        });
                    }
                });
                Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                i.putExtra("type", Scheduler.TYPE_DUA);
                i.putExtra("title", "حصن المسلم - تجربة");
                i.putExtra("body", "جارٍ جلب ذكر من حصن المسلم...");
                i.putExtra("action", "hisn");
                i.putExtra("force_hisn", true);
                sendBroadcast(i);
            }
        });
        content.addView(hisnTest, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        final Button popupAudioBtn = Ui.button(this,
                "صوت النافذة المنبثقة: " + (Prefs.popupAudioOn(this) ? "مفعّل" : "معطّل"), 15);
        popupAudioBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Prefs.popupAudioOn(MainActivity.this);
                Prefs.setBool(MainActivity.this, "popup_audio_on", on);
                popupAudioBtn.setText("صوت النافذة المنبثقة: " + (on ? "مفعّل" : "معطّل"));
                if (!on) PopupAudio.stop();
            }
        });
        content.addView(popupAudioBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        final int[] popupVolumes = {100, 65, 35, 15, 0};
        final String[] popupVolumeLabels = {"عالي 100%", "متوسط 65% (افتراضي)", "ضعيف 35%", "ضعيف جدًا 15%", "كتم 0%"};
        int volIdx = 1;
        for (int i = 0; i < popupVolumes.length; i++)
            if (popupVolumes[i] == Prefs.popupVolumePercent(this)) volIdx = i;
        final Button popupVolumeBtn = Ui.button(this,
                "قوة صوت النافذة: " + popupVolumeLabels[volIdx], 15);
        popupVolumeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("قوة صوت النافذة المنبثقة")
                        .setItems(popupVolumeLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "popup_volume_percent", popupVolumes[which]);
                                popupVolumeBtn.setText("قوة صوت النافذة: " + popupVolumeLabels[which]);
                                PopupAudio.applyVolume(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(popupVolumeBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(muted("عند ظهور نافذة حصن المسلم يُشغَّل صوت الذكر من المصدر الرسمي مع النافذة "
                + "(مفعّل افتراضيًا بقوة متوسطة 65% بناءً على طلبك). القوة نسبية لصوت النافذة فقط ولا تغيّر صوت الجهاز. "
                + "يتوقف الصوت عند اختفاء النافذة أو إغلاقها أو فتحها أو تأجيلها، ولا يتداخل مع نافذة أخرى. "
                + "إن لم يوجد صوت للذكر في المصدر يُستخدم نطق عربي من الجهاز إن توفر، وإلا ظهر النص صامتًا. "
                + "جرّب المستوى بزر «تجربة نافذة حصن المسلم الآن» أو زر تجربة النافذة أسفل الإعدادات."));
        final int[] popupDurations = {10, 20, 30, 60};
        final String[] popupDurationLabels = {"10 ثوانٍ", "20 ثانية (افتراضي)", "30 ثانية", "60 ثانية"};
        final Button popupDurationBtn = Ui.button(this,
                "مدة ظهور النافذة المنبثقة: " + popupDurationLabels[java.util.Arrays.binarySearch(popupDurations, Prefs.popupDurationSec(this)) < 0
                        ? 1 : java.util.Arrays.binarySearch(popupDurations, Prefs.popupDurationSec(this))], 15);
        popupDurationBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("مدة ظهور النافذة المنبثقة ثم اختفائها")
                        .setItems(popupDurationLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "popup_duration_sec", popupDurations[which]);
                                popupDurationBtn.setText("مدة ظهور النافذة المنبثقة: " + popupDurationLabels[which]);
                            }
                        }).show();
            }
        });
        content.addView(popupDurationBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(muted("افتراضيًا تظهر الأدعية في الساعة المحددة وتختفي النافذة بعد 20 ثانية. اختر «كل فترة زمنية» لتكرارها كل 10 أو 15 أو 30 دقيقة أو كل ساعة، دون التأثير في تنبيهات الصلاة وأذكار الصباح والمساء."));
        final TextView opacityLabel = Ui.text(this, "شفافية شريط الأخبار المنبثق: " + Prefs.popupOpacity(this) + "% (30% ضعيفة جدًا - 100% معتمة)", 15, Ui.TEXT, true);
        content.addView(opacityLabel);
        SeekBar opacityBar = new SeekBar(this);
        opacityBar.setMax(70);
        opacityBar.setProgress(Prefs.popupOpacity(this) - 30);
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int v = 30 + progress;
                Prefs.setInt(MainActivity.this, "popup_opacity_v2", v);
                opacityLabel.setText("شفافية شريط الأخبار المنبثق: " + v + "% (30% ضعيفة جدًا - 100% معتمة)");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        content.addView(opacityBar);
        content.addView(muted("الافتراضي 55% ضعيف جدًا حتى لا يحجب الشريط المشاهدة، مع بقاء النص واضحًا. جرّبه بزر «تجربة النافذة المنبثقة الآن» أسفل الإعدادات."));
        content.addView(heading("العد التنازلي لرمضان"));
        final String[] ramadanFreqLabels = {
                "تلقائي (أسبوعيًا الجمعة 20:00، ويوميًا قبل رمضان بـ30 يومًا)",
                "كل يوم في ساعة محددة", "كل فترة زمنية (تكرار)", "إيقاف"};
        final Button ramadanFreqBtn = Ui.button(this,
                "تكرار نافذة العد التنازلي لرمضان: " + ramadanFreqLabels[Prefs.ramadanFreqMode(this)], 15);
        ramadanFreqBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("تكرار نافذة العد التنازلي لرمضان")
                        .setItems(ramadanFreqLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "ramadan_freq_mode", which);
                                Prefs.setBool(MainActivity.this, "ramadan_on", which != 3);
                                if (which == 2) Scheduler.resetRamadanInterval(MainActivity.this);
                                ramadanFreqBtn.setText("تكرار نافذة العد التنازلي لرمضان: " + ramadanFreqLabels[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(ramadanFreqBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(timeRow("وقت نافذة رمضان اليومية", "ramadan_daily_h", "ramadan_daily_m",
                Prefs.ramadanDailyHour(this), Prefs.ramadanDailyMin(this)));
        final int[] ramadanIntervals = {10, 15, 30, 60};
        final String[] ramadanIntervalLabels = {"كل 10 دقائق", "كل 15 دقيقة", "كل 30 دقيقة", "كل ساعة"};
        final Button ramadanIntervalBtn = Ui.button(this,
                "فترة تكرار نافذة رمضان: " + ramadanIntervalLabels[java.util.Arrays.binarySearch(ramadanIntervals, Prefs.ramadanIntervalMin(this)) < 0
                        ? 3 : java.util.Arrays.binarySearch(ramadanIntervals, Prefs.ramadanIntervalMin(this))], 15);
        ramadanIntervalBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("فترة تكرار نافذة العد التنازلي لرمضان")
                        .setItems(ramadanIntervalLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "ramadan_interval_min", ramadanIntervals[which]);
                                Prefs.setInt(MainActivity.this, "ramadan_freq_mode", 2);
                                Prefs.setBool(MainActivity.this, "ramadan_on", true);
                                ramadanFreqBtn.setText("تكرار نافذة العد التنازلي لرمضان: " + ramadanFreqLabels[2]);
                                ramadanIntervalBtn.setText("فترة تكرار نافذة رمضان: " + ramadanIntervalLabels[which]);
                                Scheduler.resetRamadanInterval(MainActivity.this);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(ramadanIntervalBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        final String[] ramadanAdjustLabels = {"قبل يوم (-1)", "كما هو متوقع (0)", "بعد يوم (+1)"};
        final Button ramadanAdjustBtn = Ui.button(this,
                "تعديل موعد رمضان المتوقع: " + ramadanAdjustLabels[Prefs.ramadanAdjust(this) + 1], 15);
        ramadanAdjustBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("تعديل موعد رمضان المتوقع حسب رؤية الهلال")
                        .setItems(ramadanAdjustLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "ramadan_adjust", which - 1);
                                ramadanAdjustBtn.setText("تعديل موعد رمضان المتوقع: " + ramadanAdjustLabels[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(ramadanAdjustBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(muted("الافتراضي «تلقائي» حتى لا تفاجئك النوافذ بعد الترقية: أسبوعيًا مساء الجمعة 20:00 عندما يكون رمضان بعيدًا، "
                + "ويوميًا 20:00 قبل رمضان بـ30 يومًا، وتشجيع أقوى على الخير والصدقة في آخر 7 أيام. "
                + "أو اختر كل يوم في ساعة محددة (الافتراضي 20:00)، أو التكرار كل 10/15/30 دقيقة أو كل ساعة، أو الإيقاف. "
                + "كل نافذة تتضمن العدّ ودعاءً لرمضان وحثًّا على الصدقة، وتختفي بعد مدة النافذة المضبوطة أعلاه (20 ثانية افتراضيًا). الموعد: "
                + Ramadan.dateLabel(Ramadan.info(this))));
        content.addView(toggleButton("نافذة أذكار الصباح", Prefs.adhkarMorningOn(this), "adhkar_morning_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(timeRow("وقت أذكار الصباح", "adhkar_morning_h", "adhkar_morning_m",
                Prefs.adhkarMorningHour(this), Prefs.adhkarMorningMin(this)));
        content.addView(toggleButton("نافذة أذكار المساء", Prefs.adhkarEveningOn(this), "adhkar_evening_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(timeRow("وقت أذكار المساء", "adhkar_evening_h", "adhkar_evening_m",
                Prefs.adhkarEveningHour(this), Prefs.adhkarEveningMin(this)));
        content.addView(toggleButton("تنبيه عند دخول وقت الصلاة", Prefs.prayerOn(this), "prayer_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));
        content.addView(toggleButton("تذكير قبل الصلاة بـ10 دقائق", Prefs.prayerPreOn(this), "prayer_pre_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38), Ui.dp(this, 3)));

        content.addView(heading("صلاحيات الظهور فوق التطبيقات"));
        boolean overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        content.addView(body("الظهور فوق التطبيقات الأخرى: " + (overlay ? "مسموح" : "غير مسموح - ستظهر التنبيهات كنافذة/إشعار بدلًا من بطاقة فوق المشاهدة")));
        Button overlayBtn = Ui.button(this, "فتح إعداد الظهور فوق التطبيقات", 13);
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= 23) {
                    try {
                        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) {
                        try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); }
                        catch (Exception e2) { toast("هذا الرسيفر لا يعرض إعداد الظهور فوق التطبيقات"); }
                    }
                } else toast("لا حاجة لهذا الإذن في إصدار أندرويد هذا");
            }
        });
        content.addView(overlayBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));

        if (Build.VERSION.SDK_INT >= 31) {
            Button exactBtn = Ui.button(this, "إعداد المنبّهات الدقيقة لمواقيت الصلاة", 13);
            exactBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        Intent i = new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) { toast("تعذّر فتح إعداد المنبّهات الدقيقة على هذا الرسيفر"); }
                }
            });
            content.addView(exactBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40), Ui.dp(this, 3)));
        }
        Button test = Ui.button(this, "تجربة النافذة المنبثقة الآن", 13);
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                String[] verse = Scheduler.verseForToday();
                i.putExtra("type", Scheduler.TYPE_VERSE);
                i.putExtra("title", "آية اليوم - تجربة");
                i.putExtra("body", verse[0] + "\n" + verse[1]);
                i.putExtra("tts_text", verse[0]);
                sendBroadcast(i);
            }
        });
        content.addView(test, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 54), Ui.dp(this, 6)));
        content.addView(muted("xconn نور القرآن - إصدار " + Updater.currentVersionName(this) + " لأجهزة Android TV Box"));
    }

    // ---------- in-app online update (v1.6) ----------
    private String updateStatusText() {
        String st = Updater.lastStatus(this);
        return "آخر تحقق: " + Updater.lastCheckLabel(this)
                + (st == null || st.isEmpty() ? "" : "\n" + st);
    }
    private void refreshUpdateStatusView() {
        if (updateStatusView != null && "settings".equals(currentScreen))
            updateStatusView.setText(updateStatusText());
    }

    /**
     * Check GitHub update.json. Manual checks always report a result;
     * automatic launch checks stay silent unless a new, non-suppressed
     * version is available (then the ornamental update dialog appears).
     */
    private void checkForUpdates(final boolean manual) {
        if (updateChecking || exiting || isFinishing()) return;
        updateChecking = true;
        if (manual) toast("جارٍ التحقق من التحديثات...");
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    final Updater.Info info = Updater.fetch();
                    final int current = Updater.currentVersionCode(MainActivity.this);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateChecking = false;
                            if (exiting || isFinishing()) return;
                            if (info.versionCode > current) {
                                Updater.recordCheck(MainActivity.this,
                                        "يتوفر تحديث جديد: إصدار " + info.versionName
                                                + (info.releaseDate.isEmpty() ? "" : " (" + info.releaseDate + ")"));
                                refreshUpdateStatusView();
                                if (manual || !Updater.isSuppressed(MainActivity.this, info))
                                    showUpdateDialog(info);
                            } else {
                                Updater.recordCheck(MainActivity.this,
                                        "أنت على أحدث إصدار (" + Updater.currentVersionName(MainActivity.this) + ")");
                                refreshUpdateStatusView();
                                if (manual) toast("أنت على أحدث إصدار: "
                                        + Updater.currentVersionName(MainActivity.this));
                            }
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateChecking = false;
                            Updater.recordCheck(MainActivity.this,
                                    "تعذّر التحقق من التحديثات؛ تحقق من اتصال الإنترنت وحاول مجددًا");
                            refreshUpdateStatusView();
                            if (manual && !exiting)
                                toast("تعذّر التحقق من التحديثات؛ تحقق من اتصال الإنترنت وحاول مجددًا");
                        }
                    });
                }
            }
        });
    }

    /**
     * Ornamental «يتوفر تحديث جديد» dialog: new version, release date,
     * notes and the FULL changelog (scrollable, D-pad friendly), with
     * «تحديث الآن» / «لاحقًا» / «تخطي هذا الإصدار» (skip hidden when the
     * update is mandatory). Download progress + cancel live in the dialog.
     */
    private void showUpdateDialog(final Updater.Info info) {
        if (exiting || isFinishing()) return;
        if (updateDialog != null && updateDialog.isShowing()) return;
        final View previouslyFocused = getCurrentFocus();

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundResource(R.drawable.hero_bg);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.addView(new OrnamentView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 34), Ui.dp(this, 18), Ui.dp(this, 34), Ui.dp(this, 18));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 150), Ui.dp(this, 150 * 7 / 15));
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(Ui.logo(this, 150), logoLp);

        TextView title = Ui.text(this, "يتوفر تحديث جديد", 22, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        col.addView(title);

        StringBuilder sub = new StringBuilder();
        sub.append("إصدار ").append(info.versionName)
           .append("  •  إصدارك الحالي ").append(Updater.currentVersionName(this));
        if (!info.releaseDate.isEmpty()) sub.append("  •  ").append(info.releaseDate);
        if (info.mandatory) sub.append("\nهذا تحديث حماية إجباري: حدّث الآن للاستمرار");
        TextView subView = Ui.text(this, sub.toString(), 15, Ui.TEXT, true);
        subView.setGravity(Gravity.CENTER);
        col.addView(subView);
        if (info.notesAr != null && !info.notesAr.isEmpty()) {
            TextView notes = Ui.text(this, info.notesAr, 14, Ui.MUTED, false);
            notes.setGravity(Gravity.CENTER);
            notes.setPadding(0, Ui.dp(this, 4), 0, 0);
            col.addView(notes);
        }

        TextView changesTitle = Ui.text(this, "جميع الإضافات والمميزات في هذا التحديث:", 15, Ui.GOLD, true);
        changesTitle.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        col.addView(changesTitle);
        ScrollView changesScroll = new ScrollView(this);
        changesScroll.setBackgroundResource(R.drawable.scroll_focus_bg);
        changesScroll.setFocusable(true);
        changesScroll.setFocusableInTouchMode(true);
        LinearLayout changes = Ui.column(this);
        if (info.changelogAr.isEmpty()) {
            changes.addView(Ui.text(this, "• تحسينات وإصلاحات عامة", 14, Ui.TEXT, false));
        } else {
            for (String item : info.changelogAr) {
                TextView t = Ui.text(this, "• " + item, 14, Ui.TEXT, false);
                t.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
                changes.addView(t);
            }
        }
        changesScroll.addView(changes);
        int screenH = getResources().getDisplayMetrics().heightPixels;
        col.addView(changesScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.min(Ui.dp(this, 230), screenH / 3)));

        final ProgressBar progressBar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        col.addView(progressBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 14), Ui.dp(this, 6)));
        final TextView progressText = Ui.text(this, "", 14, Ui.GOLD, true);
        progressText.setGravity(Gravity.CENTER);
        progressText.setVisibility(View.GONE);
        col.addView(progressText);

        LinearLayout buttons = Ui.row(this);
        buttons.setGravity(Gravity.CENTER);
        final Button updateNow = Ui.button(this, "تحديث الآن", 13);
        final Button later = Ui.button(this, "لاحقًا", 13);
        final Button skip = Ui.button(this, "تخطي هذا الإصدار", 13);
        final Button cancelDownload = Ui.button(this, "إلغاء التنزيل", 13);
        cancelDownload.setVisibility(View.GONE);
        final Button openInstallSettings = Ui.button(this, "فتح إعداد السماح بالتثبيت", 13);
        openInstallSettings.setVisibility(View.GONE);

        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.snooze(MainActivity.this, info.versionCode);
                if (updateDialog != null) updateDialog.dismiss();
            }
        });
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.setSkippedVersion(MainActivity.this, info.versionCode);
                toast("لن تظهر نافذة هذا الإصدار تلقائيًا؛ يمكنك التحقق يدويًا من الإعدادات");
                if (updateDialog != null) updateDialog.dismiss();
            }
        });
        cancelDownload.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { updateDownloadCancelled.set(true); }
        });
        openInstallSettings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(Updater.unknownSourcesSettingsIntent(MainActivity.this)); }
                catch (Exception e) { toast("تعذّر فتح إعداد التثبيت على هذا الرسيفر"); }
            }
        });
        updateNow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (updateDownloading) return;
                if (!Updater.canInstall(MainActivity.this)) {
                    progressText.setVisibility(View.VISIBLE);
                    progressText.setText("يلزم السماح لهذا التطبيق بتثبيت التطبيقات: افتح الإعداد، فعّل السماح، ثم ارجع واضغط «تحديث الآن»");
                    openInstallSettings.setVisibility(View.VISIBLE);
                    openInstallSettings.requestFocus();
                    return;
                }
                startUpdateDownload(info, updateNow, later, skip,
                        cancelDownload, progressBar, progressText);
            }
        });
        // RTL row: «تحديث الآن» first (right), then لاحقًا / تخطي.
        buttons.addView(updateNow, new LinearLayout.LayoutParams(Ui.dp(this, 200), Ui.dp(this, 54)));
        if (!info.mandatory) {
            LinearLayout.LayoutParams laterLp = new LinearLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 54));
            laterLp.setMargins(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            buttons.addView(later, laterLp);
        }
        if (!info.mandatory)
            buttons.addView(skip, new LinearLayout.LayoutParams(Ui.dp(this, 210), Ui.dp(this, 54)));
        col.addView(buttons);
        LinearLayout extra = Ui.row(this);
        extra.setGravity(Gravity.CENTER);
        extra.addView(cancelDownload, new LinearLayout.LayoutParams(Ui.dp(this, 220), Ui.dp(this, 50)));
        extra.addView(openInstallSettings, new LinearLayout.LayoutParams(Ui.dp(this, 300), Ui.dp(this, 50)));
        col.addView(extra);

        frame.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        frame.addView(new PopupBorderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        updateDialog = new Dialog(this);
        updateDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        updateDialog.setContentView(frame);
        updateDialog.setCancelable(!info.mandatory);
        updateDialog.setCanceledOnTouchOutside(false);
        if (updateDialog.getWindow() != null) {
            updateDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            updateDialog.getWindow().setDimAmount(0.72f);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(Ui.dp(this, 760), (int) (screenW * 0.88f));
            updateDialog.getWindow().setLayout(width,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
        }
        updateDialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_BACK
                        || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
                    if (info.mandatory) {
                        if (updateDownloading) updateDownloadCancelled.set(true);
                        return true;
                    }
                    if (updateDownloading) updateDownloadCancelled.set(true);
                    else Updater.snooze(MainActivity.this, info.versionCode);
                    d.dismiss();
                    return true;
                }
                return false;
            }
        });
        updateDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                updateDialog = null;
                if (!exiting && previouslyFocused != null) previouslyFocused.requestFocus();
            }
        });
        updateDialog.show();
        updateNow.requestFocus();
    }

    private void startUpdateDownload(final Updater.Info info, final Button updateNow,
                                     final Button later, final Button skip,
                                     final Button cancelDownload, final ProgressBar progressBar,
                                     final TextView progressText) {
        updateDownloading = true;
        updateDownloadCancelled.set(false);
        updateNow.setEnabled(false); later.setEnabled(false); skip.setEnabled(false);
        cancelDownload.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        progressText.setVisibility(View.VISIBLE);
        progressText.setText("جارٍ تنزيل التحديث... 0%");
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    final java.io.File apk = Updater.cachedMatches(MainActivity.this, info)
                            ? Updater.updateFile(MainActivity.this)
                            : Updater.download(MainActivity.this, info,
                                    new Updater.ProgressListener() {
                                        @Override public void onProgress(final int percent,
                                                                         long done, long total) {
                                            ui.post(new Runnable() {
                                                @Override public void run() {
                                                    progressBar.setProgress(percent);
                                                    progressText.setText("جارٍ تنزيل التحديث... " + percent + "%");
                                                }
                                            });
                                        }
                                    }, updateDownloadCancelled);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateDownloading = false;
                            progressBar.setProgress(100);
                            progressText.setText("اكتمل التنزيل والتحقق؛ سيفتح مثبّت أندرويد الآن");
                            cancelDownload.setVisibility(View.GONE);
                            try {
                                Player.stopAll();
                                PopupAudio.stop();
                                Updater.launchInstaller(MainActivity.this, apk);
                                if (updateDialog != null) updateDialog.dismiss();
                            } catch (Exception e) {
                                progressText.setText("تعذّر فتح مثبّت التطبيقات على هذا الرسيفر");
                                updateNow.setEnabled(true); later.setEnabled(true); skip.setEnabled(true);
                            }
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateDownloading = false;
                            cancelDownload.setVisibility(View.GONE);
                            updateNow.setEnabled(true); later.setEnabled(true); skip.setEnabled(true);
                            if ("cancelled".equals(e.getMessage())) {
                                progressText.setText("أُلغي تنزيل التحديث");
                            } else {
                                progressText.setText("تعذّر تنزيل التحديث؛ تحقق من اتصال الإنترنت وحاول مجددًا");
                            }
                        }
                    });
                }
            }
        });
    }

    private LinearLayout timeRow(String label, final String hourKey, final String minKey, final int hour, final int minute) {
        LinearLayout row = Ui.row(this);
        TextView name = Ui.text(this, label, 15, Ui.TEXT, true);
        final TextView val = Ui.text(this, Prayer.formatClock(hour, minute), 16, Ui.GOLD, true);
        val.setGravity(Gravity.CENTER);
        Button minus = Ui.button(this, "- 30 دقيقة", 13);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adjustTime(hourKey, minKey, hour, minute, -30, val); }
        });
        Button plus = Ui.button(this, "+ 30 دقيقة", 13);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adjustTime(hourKey, minKey, hour, minute, 30, val); }
        });
        row.addView(name, Ui.weightLp(2, Ui.dp(this, 6)));
        row.addView(minus, Ui.weightLp(1, Ui.dp(this, 6)));
        row.addView(val, Ui.weightLp(1, Ui.dp(this, 6)));
        row.addView(plus, Ui.weightLp(1, Ui.dp(this, 6)));
        return row;
    }
    private void adjustTime(String hourKey, String minKey, int defHour, int defMin, int deltaMin, TextView val) {
        int h = Prefs.sp(this).getInt(hourKey, defHour);
        int m = Prefs.sp(this).getInt(minKey, defMin);
        int total = ((h * 60 + m + deltaMin) % 1440 + 1440) % 1440;
        Prefs.setInt(this, hourKey, total / 60);
        Prefs.setInt(this, minKey, total % 60);
        val.setText(Prayer.formatClock(total / 60, total % 60));
        Scheduler.scheduleAll(this);
    }
}
