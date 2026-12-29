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
import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.AudioManager;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.RelativeSizeSpan;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.HorizontalScrollView;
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
    private static final int REQ_RECORD_AUDIO_TRACK = 43;
    // v1.10.25 test (Ali): voice-recognition tracking, extra beside
    // timing tracking. Listens only while the player screen is open
    // and audio is actually playing; stops on pause/leave/destroy.
    private VoiceTracker voiceTracker;
    private int voiceAyah = -1, voiceWord = -1;
    private long voiceAtMs = 0;
    private boolean voiceListeningToastShown = false;
    private boolean voiceUnavailableSession = false;
    private long voiceNotPlayingSinceMs = 0;
    private String voiceFlatKey = "";
    private List<String> voiceFlatWords;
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
    private TextView trackText, trackStatus, trackAyahLabel, audioStatus;
    private ScrollView trackScroll;
    private FrameLayout playerPanelFrame;
    private String trackKey = "";
    private int trackSurah = 0;
    private List<Api.Word> trackWords;
    // v1.10.12: words indexed by ayah once at load — rendering and
    // the mini-player used to scan every word of the surah on
    // every word change / every second during long playback.
    private java.util.Map<Integer, List<Api.Word>> trackWordsByAyah;
    private int lastMiniAyah = -1;
    // v1.10.40 (Ali): dim option removed entirely.
    private FrameLayout playerFsOverlay;
    private TextView playerFsText, playerFsLabel, playerFsTrans;
    private LinearLayout playerFsControls;
    private Button playerFsPlayBtn;
    private VideoView playerFsVideo;
    private ImageView playerFsBgImg;
    private int fsBgIndex = 0;
    private int fsBgErrors = 0;
    // v1.10.51/52 (Ali): varied Pexels nature backgrounds,
    // nature only with no human in any scene (every clip and
    // photo checked frame by frame): 10 videos and 30 photos.
    // Videos advance to the next at each clip end and repeat
    // forever while fullscreen is open; photos rotate every
    // 12 seconds.
    private static final int[] FS_BG_VIDEOS = {
            R.raw.nature_pine, R.raw.nature_ocean, R.raw.nature_falls,
            R.raw.nature_alpine, R.raw.nature_desert, R.raw.nature_river,
            R.raw.nature_coast, R.raw.nature_autumn_falls,
            R.raw.nature_snow_river, R.raw.nature_rainbow_beach};
    private static final int[] FS_BG_PHOTOS = {
            R.drawable.nature_photo_falls, R.drawable.nature_photo_lake,
            R.drawable.nature_photo_desert, R.drawable.nature_photo_ocean,
            R.drawable.nature_photo_mountains, R.drawable.nature_photo_greenlake,
            R.drawable.nature_photo_07, R.drawable.nature_photo_08,
            R.drawable.nature_photo_09, R.drawable.nature_photo_10,
            R.drawable.nature_photo_11, R.drawable.nature_photo_12,
            R.drawable.nature_photo_13, R.drawable.nature_photo_14,
            R.drawable.nature_photo_15, R.drawable.nature_photo_16,
            R.drawable.nature_photo_17, R.drawable.nature_photo_18,
            R.drawable.nature_photo_19, R.drawable.nature_photo_20,
            R.drawable.nature_photo_21, R.drawable.nature_photo_22,
            R.drawable.nature_photo_23, R.drawable.nature_photo_24,
            R.drawable.nature_photo_25, R.drawable.nature_photo_26,
            R.drawable.nature_photo_27, R.drawable.nature_photo_28,
            R.drawable.nature_photo_29, R.drawable.nature_photo_30};
    private final Runnable fsBgPhotoRotate = new Runnable() {
        @Override public void run() {
            try {
                if (playerFsOverlay == null || playerFsBgImg == null) return;
                fsBgIndex = (fsBgIndex + 1) % FS_BG_PHOTOS.length;
                final ImageView img = playerFsBgImg;
                img.animate().alpha(0.25f).setDuration(600)
                        .withEndAction(new Runnable() {
                    @Override public void run() {
                        try {
                            if (playerFsBgImg == img)
                                img.setImageResource(
                                        FS_BG_PHOTOS[fsBgIndex]);
                            img.animate().alpha(1f).setDuration(600).start();
                        } catch (Throwable ignored) {}
                    }
                }).start();
                ui.postDelayed(this, 12000);
            } catch (Throwable ignored) {}
        }
    };
    private void playFsBgVideo() {
        try {
            if (playerFsOverlay == null || playerFsVideo == null) return;
            final VideoView bgVid = playerFsVideo;
            bgVid.setVideoURI(Uri.parse("android.resource://"
                    + getPackageName() + "/"
                    + FS_BG_VIDEOS[fsBgIndex % FS_BG_VIDEOS.length]));
            bgVid.setOnPreparedListener(
                    new android.media.MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(
                        android.media.MediaPlayer mp) {
                    try {
                        mp.setVolume(0f, 0f);
                        mp.setLooping(false);
                        float vw = mp.getVideoWidth();
                        float vh = mp.getVideoHeight();
                        if (vw > 0 && vh > 0 && bgVid.getWidth() > 0
                                && bgVid.getHeight() > 0) {
                            float scale = Math.max(bgVid.getWidth() / vw,
                                    bgVid.getHeight() / vh);
                            android.view.ViewGroup.LayoutParams lp =
                                    bgVid.getLayoutParams();
                            lp.width = (int) (vw * scale);
                            lp.height = (int) (vh * scale);
                            bgVid.setLayoutParams(lp);
                        }
                    } catch (Throwable ignored) {}
                    try { bgVid.start(); } catch (Throwable ignored) {}
                }
            });
            bgVid.setOnCompletionListener(
                    new android.media.MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(
                        android.media.MediaPlayer mp) {
                    // Never stops while fullscreen is open: next
                    // scene, and after the last it repeats from
                    // the first, forever.
                    fsBgErrors = 0;
                    fsBgIndex = (fsBgIndex + 1) % FS_BG_VIDEOS.length;
                    if (playerFsBgImg != null) {
                        try { playerFsBgImg.setImageResource(
                                FS_BG_PHOTOS[fsBgIndex % FS_BG_PHOTOS.length]);
                        } catch (Throwable ignored) {}
                    }
                    playFsBgVideo();
                }
            });
            bgVid.setOnErrorListener(
                    new android.media.MediaPlayer.OnErrorListener() {
                @Override public boolean onError(
                        android.media.MediaPlayer mp, int what, int extra) {
                    // A clip this receiver cannot decode is
                    // skipped to the next; if none decode, the
                    // rotating photos take over quietly. The
                    // recitation and tracking never stop.
                    fsBgErrors++;
                    if (fsBgErrors >= FS_BG_VIDEOS.length * 2) {
                        try {
                            bgVid.setVisibility(View.GONE);
                            ui.removeCallbacks(fsBgPhotoRotate);
                            ui.postDelayed(fsBgPhotoRotate, 12000);
                        } catch (Throwable ignored) {}
                        return true;
                    }
                    fsBgIndex = (fsBgIndex + 1) % FS_BG_VIDEOS.length;
                    playFsBgVideo();
                    return true;
                }
            });
        } catch (Throwable ignored) {}
    }
    private final Runnable hidePlayerFsControls = new Runnable() {
        @Override public void run() {
            try {
                if (playerFsOverlay == null || playerFsControls == null) return;
                boolean hadFocus = playerFsControls.findFocus() != null;
                playerFsControls.setVisibility(View.GONE);
                if (hadFocus && !phoneMode) {
                    playerFsOverlay.setFocusable(true);
                    playerFsOverlay.requestFocus();
                }
            } catch (Throwable ignored) {}
        }
    };
    private String lastMiniKey = "";
    private List<Api.Timing> trackTimings;
    private boolean trackWordLevel = false;
    // v1.10.26: true only when word timings fit this recording
    // closely; wide-scaled/estimated tracking lets a fresh voice
    // match override it (voice fills the gap, Ali).
    private boolean trackExact = false;
    private int lastTrackIndex = -2;
    private int shownAyah = -1, shownWord = -1, shownWordOffset = -1;
    // v1.10.29 (Ali: audio stops every second while tracking):
    // the ayah's coloured text is built ONCE per ayah and only
    // the gold highlight spans move word to word. Rebuilding the
    // whole spannable + tajweed parse + setTextSize + setText
    // (full re-layout) + smooth-scroll on every word (~every
    // second) saturated weak receivers and cut the audio.
    // v1.10.31 (Ali: verses fetch fine now, but it does not
    // highlight/track the ayah being read): ROOT CAUSE in the
    // v1.10.29 light-render change. TextView.setText(ssb,
    // SPANNABLE) does NOT display ssb itself — Android copies it
    // (Spannable.Factory.newSpannable = new
    // SpannableStringBuilder(source)). The gold highlight spans
    // were then moved on the original builder, which is not on
    // screen, so no word ever lit gold; and the identity check
    // trackText.getText() == renderedSsb was always false, so
    // the whole ayah was rebuilt/re-laid-out on every word
    // anyway (the audio cutting). Fix: keep a pristine base
    // builder, capture the ACTUAL displayed copy from getText()
    // for the panel and for fullscreen separately, and move
    // separate highlight spans on those displayed copies only.
    private SpannableStringBuilder renderedBaseSsb;
    private SpannableStringBuilder renderedSsb;
    private SpannableStringBuilder renderedFsSsb;
    private TextView renderedForView;
    private int renderedSurah = -1, renderedAyah = -1;
    private boolean renderedTajweed;
    private final java.util.Map<Integer, int[]> renderedWordSpans =
            new java.util.HashMap<>();
    private Object[] highlightSpans;
    private Object[] highlightSpansFs;
    private boolean trackPolling = false;
    // v1.10.20 test (Ali found it: normal player does not work,
    // mini-player works immediately): tracking load is scheduled
    // only once audio is actually playing, like the mini-player
    // which never triggers a tracking load at all.
    private String trackingScheduledKey = "";
    // v1.10.27 (Ali: tracking never works for some reciters and
    // ayah display is wrong for others): a failed tracking load
    // used to mark the key loaded forever, so it never retried;
    // loads also queued on the single shared io thread behind
    // catalogue/detail fetches and could take minutes. Tracking
    // now has its own executor and retries while playing.
    private final ExecutorService trackIo =
            Executors.newFixedThreadPool(2);
    private volatile long trackLoadAttemptMs = 0;
    private volatile boolean trackLoadInFlight = false;
    private volatile boolean trackLoadFailed = false;
    private String trackRiwayah = "", trackStyle = "";
    private String playbackUiModeKey = "";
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
    // v1.10.8: automatic update prompt on the home screen (Ali's
    // request) instead of having to open Settings and check manually.
    private Updater.Info pendingUpdateInfo;
    private int updatePromptedVersionSession = 0;
    private long lastAutoUpdateAttemptMs = 0;
    private boolean activityResumed = false;
    /** v1.10.27 (Ali): true while the app itself is open in the
     *  foreground. v1.10.38 clarification: by "home" Ali means
     *  the RECEIVER's home page and all its sections OUTSIDE
     *  our app — the popup and its sound work there and over
     *  channels, and stop inside the app while the Qur'an is
     *  playing and reading, so they never affect recitation,
     *  reading or tracking. The adhan alone stays as it is. */
    public static volatile boolean appForeground = false;
    public static volatile String foregroundScreen = "home";
    public static boolean popupSuppressed() {
        // Inside the app: no popup strip/sound over it at all
        // (playing, reading, player, or any app section);
        // outside it — receiver home, its sections, channels —
        // the popup appears and sounds as scheduled.
        return appForeground;
    }
    private boolean firstResumeDone = false;
    private boolean updateDownloading = false;
    private final AtomicBoolean updateDownloadCancelled = new AtomicBoolean(false);
    private TextView updateStatusView;
    private LightProgressView lightProgress;
    private TextView translationText;
    private TickerTextView miniAyahText;
    private String liveChannel = "makkah";
    private VideoView liveVideo;
    private WebView liveWeb;
    // v1.10.6 live fullscreen + fill (Ali's second receiver photo:
    // black side bars, video did not fill the display rectangle).
    private FrameLayout shellFrame;
    private LinearLayout shellRoot;
    private View shellHeader, shellNavView;
    // v1.10.10 fullscreen fix: siblings hidden while the live
    // stage is expanded in place (never reparented — see below).
    private final List<View> liveFsHidden = new ArrayList<>();
    private FrameLayout liveStage;
    private Button liveFsBtn, liveFillBtn, liveExitFsBtn;
    private boolean liveFullscreen = false;
    private boolean readingFullscreen = false;
    private final java.util.List<TextView> readingBlocks = new ArrayList<>();
    // v1.10.9 (Ali): fullscreen exit rectangle auto-hides after 4s
    // so it does not cover the video; any remote key / touch shows
    // it again for 4s. Back always exits regardless.
    private final Runnable hideLiveExitFs = new Runnable() {
        @Override public void run() {
            try {
                if (!liveFullscreen || liveExitFsBtn == null) return;
                boolean hadFocus = liveExitFsBtn.hasFocus();
                liveExitFsBtn.setVisibility(View.GONE);
                if (hadFocus && !phoneMode) {
                    // Park focus on the video/stage so navigation is
                    // never lost; next key press re-shows the button.
                    View park = liveVideo != null ? liveVideo : liveStage;
                    if (park != null) { park.setFocusable(true); park.requestFocus(); }
                }
            } catch (Throwable ignored) {}
        }
    };
    private void showLiveExitFs() {
        try {
            if (!liveFullscreen || liveExitFsBtn == null) return;
            liveExitFsBtn.setVisibility(View.VISIBLE);
            if (!phoneMode) liveExitFsBtn.requestFocus();
            ui.removeCallbacks(hideLiveExitFs);
            ui.postDelayed(hideLiveExitFs, 4000);
        } catch (Throwable ignored) {}
    }
    private boolean liveFill = true; // cover-fill the stage by default
    private boolean liveIsYt = false;
    private int liveVideoW = 0, liveVideoH = 0;
    private int liveStageIndex = -1;
    private int resumeSaveTick = 0;
    private boolean clockTicking = false;
    private long lastHeaderMinute = -1;
    private long lastRamadanMinute = -1;
    // phone download QR + remote control (v1.10.4)
    private RemoteServer remoteServer;
    private TextView remoteStatusView;
    // v1.10.10: server start runs off the UI thread (binding a
    // ServerSocket on the main thread threw
    // NetworkOnMainThreadException and closed the app on the
    // receiver when the phone-control screen opened).
    private volatile boolean remoteStartInFlight = false;
    private volatile boolean remoteStartFailed = false;
    private String pendingRemoteSearch = null;
    // local phone↔TV link (v1.10.4): phone-side link screen state
    private TextView linkStatusView, linkNowView, linkAyahView, linkSyncView;
    private TextView linkRoleView;
    private Button linkPlayBtn, linkBackBtn, linkFwdBtn, linkChooseBtn, linkSyncBtn;
    // v1.10.27 multi-phone: first connected phone controls, later
    // phones follow recitation/tracking only; control passes to
    // the next phone when the controller disconnects.
    private String linkRole = "";
    // v1.10.22 test: choose reciter + surah on the phone, play on TV.
    private Api.Recitation linkRecitation;
    private int remotePlaySeq = 0, remotePlayDoneSeq = 0;
    private String trackNote = null;
    private final AtomicBoolean linkPollBusy = new AtomicBoolean(false);
    private boolean linkPolling = false;
    // v1.10.4 device mode: false = TV/receiver (layout untouched),
    // true = phone (portrait touch layout, same identity).
    private boolean phoneMode = false;
    // v1.10.9: top-nav tabs kept for selection marking + explicit
    // D-pad wiring (focus could never escape the content ScrollView
    // up to the tabs, so no gold selection was ever seen on them).
    private final List<Button> navButtons = new ArrayList<>();
    private final List<String> navScreens = new ArrayList<>();
    private int gridGen = 0; // phone chunked-list generation
    private java.util.List<String> transList;
    private int transSurah = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // v1.10.13: record last unexpected close/error for Settings.
        try { CrashLog.install(this); } catch (Throwable ignored) {}
        Lang.code(this);
        final long startNs = System.nanoTime();
        // v1.10.2: open to everyone on any device — no device lock,
        // no block screen. GateMonitor only clears legacy matching
        // diagnostics and records startup timing.
        GateMonitor.run(this, 0);
        phoneMode = DeviceMode.isPhone(this);
        setRequestedOrientation(phoneMode
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        ui.post(new Runnable() {
            @Override public void run() {
                GateMonitor.recordStartup(MainActivity.this,
                        (System.nanoTime() - startNs) / 1000000L);
            }
        });
        buildShell();
        Player.setListener(new Player.Listener() {
            @Override public void onStateChanged() { ui.post(new Runnable() { @Override public void run() {
                try { refreshPlayerBar(); } catch (Throwable ignored) {}
                try { refreshPlayerScreen(); } catch (Throwable ignored) {}
            } }); }
            @Override public void onError(final String m) { ui.post(new Runnable() { @Override public void run() {
                try {
                    // v1.10.16 (Ali, receiver photo): no error text
                    // and no retry button in the player UI; the
                    // technical detail stays in «آخر خطأ مسجل» only.
                    refreshPlayerBar(); refreshPlayerScreen();
                } catch (Throwable ignored) {}
            } }); }
        });
        // v1.10.13 startup sweep: alarm scheduling off the main
        // thread, no Hisn network prefetch at launch, and no
        // notification-permission prompt on a receiver.
        io.execute(new Runnable() {
            @Override public void run() {
                try { Scheduler.scheduleAll(MainActivity.this); }
                catch (Throwable ignored) {}
                // v1.10.49 (Ali): keep the chosen adhan voice
                // downloaded so the prayer adhan works offline.
                try { AdhanVoices.ensureCached(MainActivity.this); }
                catch (Throwable ignored) {}
                // v1.10.29 (Ali: only As-Saffat's text came, no
                // other surah): written text is bundled in the
                // APK now; delete every old per-surah text cache
                // entry on the device automatically so a
                // poisoned/partial entry can never serve again.
                try { Api.purgeStaleTextCaches(MainActivity.this); }
                catch (Throwable ignored) {}
            }
        });
        if (phoneMode && Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            try { requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7); } catch (Throwable ignored) {}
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
        // v1.10.13: the phone-link server does not auto-start at
        // launch by default; it starts when the user opens the
        // phone-control screen. v1.10.18: but when the user has
        // explicitly enabled "keep phone link enabled", start it
        // at launch as that option promises — otherwise the phone
        // app cannot link after the receiver app is reopened.
        try {
            if (Prefs.linkServerEnabled(this)) startRemoteServerAsync(false);
        } catch (Throwable ignored) {}
        // v1.10.8: automatic online update check at EVERY launch
        // (no 8-hour throttle anymore — that hid new releases until
        // the user checked manually in Settings). The dialog itself
        // is deferred to the home screen by maybeShowPendingUpdate().
        // Stamp the attempt now so the initial show("home") does not
        // fetch twice; returning home later re-checks (1-minute gap).
        lastAutoUpdateAttemptMs = System.currentTimeMillis();
        ui.postDelayed(new Runnable() {
            @Override public void run() { maybeAutoCheckUpdates(true); }
        }, 1500);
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

    @Override protected void onResume() {
        super.onResume();
        activityResumed = true;
        appForeground = true;
        // v1.10.38 (Ali, clarified): the popup works on the
        // receiver home and its sections outside the app;
        // opening the app dismisses any strip/banner so it
        // never affects playing/reading inside. Adhan stays.
        if (popupSuppressed()) {
            PopupAudio.stopNonPrayer();
            try {
                if (!OverlayService.prayerShowing)
                    stopService(new Intent(this, OverlayService.class));
            } catch (Throwable ignored) {}
            try {
                android.app.NotificationManager nm =
                        (android.app.NotificationManager)
                                getSystemService(NOTIFICATION_SERVICE);
                // v1.10.48: opening the app never cancels the
                // adhan banner before the adhan is complete.
                if (nm != null && !PopupAudio.adhanActive()) nm.cancel(8897);
            } catch (Throwable ignored) {}
        }
        try { if (ornamentView != null) ornamentView.setLifecyclePaused(false); }
        catch (Throwable ignored) {}
        try { if (liveWeb != null) liveWeb.onResume(); } catch (Throwable ignored) {}
        startClockTicker();
        if ("player".equals(currentScreen)) startTrackPolling();
        // Returning from system settings (e.g. display-over-apps):
        // refresh the permission status shown in Settings.
        if ("settings".equals(currentScreen) && firstResumeDone) {
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    try { if ("settings".equals(currentScreen)) show("settings", false); }
                    catch (Throwable ignored) {}
                }
            }, 300);
        }
        if (!firstResumeDone) { firstResumeDone = true; return; }
        // Returning to the app: re-check (1-minute gap) and surface a
        // pending update on the home screen without Settings.
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                maybeShowPendingUpdate();
                maybeAutoCheckUpdates(false);
            }
        }, 400);
    }

    @Override protected void onPause() {
        activityResumed = false;
        appForeground = false;
        stopVoiceTracking();
        // v1.10.11: hidden app must not keep animating/redrawing or
        // ticking every second — that steady drain on a low-RAM
        // receiver ends with the system killing the app after a
        // while (Ali: "closes by itself after some time").
        try { Player.savePosition(this); } catch (Throwable ignored) {}
        try { if (ornamentView != null) ornamentView.setLifecyclePaused(true); }
        catch (Throwable ignored) {}
        try { if (liveWeb != null) liveWeb.onPause(); } catch (Throwable ignored) {}
        try {
            if (getWindow() != null) {
                android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = -1f;
                getWindow().setAttributes(lp);
            }
        } catch (Throwable ignored) {}
        super.onPause();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // Shed the ~21MB city blob under memory pressure; it reloads
        // on demand in the city screen.
        try {
            if (level >= TRIM_MEMORY_RUNNING_LOW) Cities.release();
        } catch (Throwable ignored) {}
    }

    @Override protected void onDestroy() {
        try {
            if (getWindow() != null) getWindow().clearFlags(
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            OrnateButton.slowMode = false;
            OrnamentFrames.slowMode = false;
            OrnateButton.freezeAnimation = false;
            OrnamentFrames.freezeAnimation = false;
            PopupBorderView.freezeAnimation = false;
            exitPlayerFullscreen();
        } catch (Throwable ignored) {}
        clockTicking = false;
        trackPolling = false;
        linkPolling = false;
        if (speechRecognizer != null) { try { speechRecognizer.destroy(); } catch (Throwable ignored) {} speechRecognizer = null; }
        stopVoiceTracking();
        try { if (remoteServer != null) remoteServer.stop(); } catch (Throwable ignored) {}
        try { stopLive(); } catch (Throwable ignored) {}
        try { if (updateDialog != null) updateDialog.dismiss(); } catch (Throwable ignored) {}
        try { if (exitDialog != null) exitDialog.dismiss(); } catch (Throwable ignored) {}
        try { ui.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        try { Player.setListener(null); } catch (Throwable ignored) {}
        try { io.shutdownNow(); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceSearch();
            } else {
                toast(Lang.s("لم يتم منح إذن الميكروفون؛ يمكنك استخدام الكيبورد للبحث"));
            }
        } else if (requestCode == REQ_RECORD_AUDIO_TRACK) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            try {
                Prefs.setBool(this, "voice_tracking_on", granted);
                if (!granted) toast(Lang.s("لم يتم منح إذن الميكروفون؛ بقي التعرف على الصوت للتتبّع معطّلًا"));
                else if (!VoiceTracker.isAvailable(this))
                    toast(Lang.s("خدمة التعرف على الصوت غير متوفرة على هذا الجهاز؛ يبقى التتبّع بالتوقيتات كما هو"));
                if ("settings".equals(currentScreen)) show("settings", false);
            } catch (Throwable ignored) {}
        }
    }

    /** Voice + in-app keyboard buttons under a search field (v1.10).
     *  Phone: system keyboard (searchBox) + voice only, no TV keyboard. */
    private void addSearchTools(final EditText box, final Runnable confirm) {
        if (phoneMode) {
            box.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            box.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                    confirm.run();
                    return true;
                }
            });
            Button voiceOnly = Ui.button(this, Lang.s("🎤 بحث صوتي"), 13);
            voiceOnly.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    voiceTarget = box; voiceConfirm = confirm;
                    if (Build.VERSION.SDK_INT >= 23
                            && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        try { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO); }
                        catch (Exception e) { toast(Lang.s("تعذّر طلب إذن الميكروفون؛ استخدم الكيبورد للبحث")); }
                    } else startVoiceSearch();
                }
            });
            content.addView(voiceOnly, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
            return;
        }
        LinearLayout tools = Ui.row(this);
        Button voice = Ui.button(this, Lang.s("🎤 بحث صوتي"), 13);
        voice.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                voiceTarget = box; voiceConfirm = confirm;
                if (Build.VERSION.SDK_INT >= 23
                        && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    try { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO); }
                    catch (Exception e) { toast(Lang.s("تعذّر طلب إذن الميكروفون؛ استخدم الكيبورد للبحث")); }
                } else startVoiceSearch();
            }
        });
        final Button kb = Ui.button(this, Lang.s("⌨ كيبورد عربي / English"), 13);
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
            toast(Lang.s("خدمة التعرف على الصوت غير متوفرة على هذا الرسيفر؛ استخدم الكيبورد للبحث"));
            return;
        }
        try {
            if (speechRecognizer != null) { speechRecognizer.destroy(); speechRecognizer = null; }
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) { toast(Lang.s("تحدث الآن...")); }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onError(int error) {
                    String msg;
                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
                        msg = Lang.s("لم يتم منح إذن الميكروفون؛ يمكنك استخدام الكيبورد للبحث");
                    else if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        msg = Lang.s("لم أسمع كلمة واضحة؛ حاول مرة أخرى أو استخدم الكيبورد");
                    else if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
                        msg = Lang.s("تعذّر البحث الصوتي؛ تحقق من الإنترنت أو استخدم الكيبورد");
                    else
                        msg = Lang.s("خدمة التعرف على الصوت غير متاحة الآن؛ استخدم الكيبورد للبحث");
                    toast(msg);
                }
                @Override public void onResults(Bundle results) {
                    java.util.ArrayList<String> matches =
                            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty() && voiceTarget != null) {
                        voiceTarget.setText(matches.get(0));
                        voiceTarget.setSelection(voiceTarget.getText().length());
                        if (voiceConfirm != null) voiceConfirm.run();
                    } else toast(Lang.s("لم أسمع كلمة واضحة؛ حاول مرة أخرى أو استخدم الكيبورد"));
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
            toast(Lang.s("خدمة التعرف على الصوت غير متوفرة على هذا الرسيفر؛ استخدم الكيبورد للبحث"));
        }
    }

    // ---------- shell ----------
    private void buildShell() {
        FrameLayout frame = new FrameLayout(this);
        shellFrame = frame;
        frame.setBackgroundResource(R.drawable.bg_gradient);
        ornamentView = new OrnamentView(this);
        frame.addView(ornamentView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout root = Ui.column(this);
        shellRoot = root;
        if (phoneMode) root.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 2));
        else root.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));

        LinearLayout header = Ui.row(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(Ui.logo(this, phoneMode ? 60 : 104));
        if (!phoneMode) {
            LinearLayout brand = Ui.column(this);
            brand.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 14), 0);
            brand.addView(Ui.text(this, Lang.t(this, "tagline"), 11, Ui.MUTED, false));
            header.addView(brand, Ui.weightLp(1, 0));
        }
        headerSub = Ui.text(this, "", phoneMode ? 11 : 12, Ui.TEXT, true);
        headerSub.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        headerSub.setBackgroundResource(R.drawable.panel_bg);
        headerSub.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        header.addView(headerSub, Ui.weightLp(1, Ui.dp(this, 6)));
        shellHeader = header;
        root.addView(header);

        LinearLayout nav = Ui.row(this);
        if (phoneMode) nav.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        String[][] items = {
            {"home", "home"}, {"surahs", "surahs"}, {"reciters", "reciters"},
            {"search", "search"}, {"adhkar", "adhkar"}, {"prayer", "prayer"},
            {"live", "live"}, {"sources", "sources"}, {"settings", "settings"}
        };
        navButtons.clear(); navScreens.clear();
        for (final String[] it : items) {
            Button b = Ui.navButton(this, Lang.t(this, it[0]));
            b.setId(View.generateViewId());
            navButtons.add(b); navScreens.add(it[1]);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show(it[1], true); }
            });
            if (phoneMode) {
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48));
                nlp.setMargins(Ui.dp(this, 3), Ui.dp(this, 2), Ui.dp(this, 3), Ui.dp(this, 2));
                nav.addView(b, nlp);
            } else {
                // v1.10.6: fixed tab height so each of the nine tabs
                // is a clear box in one row, focus always visible.
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        0, Ui.dp(this, 46), 1);
                tlp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                nav.addView(b, tlp);
            }
        }
        if (!phoneMode) {
            // Explicit left/right between the nine tabs, RTL-aware:
            // in RTL home sits rightmost, so RIGHT moves to the
            // previous item and LEFT to the next; LTR is the reverse.
            boolean rtl = Lang.rtl(this);
            for (int i = 0; i < navButtons.size(); i++) {
                Button b = navButtons.get(i);
                int prev = Math.max(0, i - 1), next = Math.min(navButtons.size() - 1, i + 1);
                b.setNextFocusRightId(navButtons.get(rtl ? prev : next).getId());
                b.setNextFocusLeftId(navButtons.get(rtl ? next : prev).getId());
                b.setNextFocusUpId(b.getId());
            }
        }
        if (phoneMode) {
            HorizontalScrollView navScroll = new HorizontalScrollView(this);
            navScroll.setHorizontalScrollBarEnabled(false);
            navScroll.addView(nav);
            shellNavView = navScroll;
            root.addView(navScroll);
        } else { shellNavView = nav; root.addView(nav); }

        playerBar = Ui.row(this);
        playerBar.setVisibility(View.GONE);
        root.addView(playerBar);
        scroll = new ScrollView(this);
        scroll.setFillViewport(!phoneMode); // phone: content wraps, no stretched rectangle
        if (phoneMode) {
            scroll.setVerticalScrollBarEnabled(true);
            scroll.setSmoothScrollingEnabled(true);
        }
        // Pause the animated ornament while scrolling (phone touch
        // and fast remote navigation on TV, v1.10.15) so frames go
        // to focus movement, resume after.
        // v1.10.39 (Ali: the whole player page on ONE fixed
        // page, never scroll down; the shape stays fixed on
        // screen and only the ayat/tracking change): on the
        // player screen the outer scroller cannot be dragged
        // and shows no scrollbar; the panel is locked to the
        // exact viewport height in screenPlayer().
        scroll.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v,
                    android.view.MotionEvent e) {
                return "player".equals(currentScreen);
            }
        });
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int ox, int oy) {
                if (ornamentView != null) ornamentView.pauseForScroll();
            }
        });
        content = Ui.column(this);
        content.setPadding(0, Ui.dp(this, phoneMode ? 2 : 4), 0, Ui.dp(this, phoneMode ? 10 : 6));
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
            headerSub.setText(Lang.s(city.name) + "  •  " + Lang.s(Prayer.NAMES[idx]) + Lang.s(" بعد ") + countdown(diff));
        } catch (Exception e) { headerSub.setText(""); }
    }
    private String countdown(long ms) {
        if (ms < 0) ms = 0;
        long mins = ms / 60000;
        long h = mins / 60, m = mins % 60;
        if (h > 0) return h + Lang.s(" ساعة و") + m + Lang.s(" دقيقة");
        return m + Lang.s(" دقيقة");
    }
    private void startClockTicker() {
        if (clockTicking) return;
        clockTicking = true;
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                // v1.10.11: every sub-task is isolated — one failure
                // (prayer calc, player, remote idle, update check)
                // must never kill the loop or the app, and the loop
                // always reschedules while the activity lives.
                try {
                    long minute = System.currentTimeMillis() / 60000L;
                    if (activityResumed && minute != lastHeaderMinute) {
                        lastHeaderMinute = minute;
                        try { updateHeader(); } catch (Throwable ignored) {}
                    }
                    if (activityResumed && ++resumeSaveTick % 15 == 0
                            && Player.isPlaying()) {
                        try { Player.savePosition(MainActivity.this); }
                        catch (Throwable ignored) {}
                    }
                    try {
                        if (remoteServer != null && remoteServer.idleExpired()) {
                            remoteServer.stop();
                            toast(Lang.s("أُوقف الربط بالهاتف بعد ساعتين دون استخدام"));
                            if ("phone".equals(currentScreen)) show("phone", false);
                        }
                    } catch (Throwable ignored) {}
                    if (activityResumed) {
                        try {
                            // Player screen has its own poll;
                            // refreshing here too doubled the
                            // per-second main-thread work.
                            if ("player".equals(currentScreen)) { /* poll handles it */ }
                            else if (playerBar != null
                                    && playerBar.getVisibility() == View.VISIBLE
                                    && miniAyahText != null && Player.isPlaying()) {
                                // v1.10.12: rebuild the strip text
                                // only when the ayah actually changes.
                                int ay = currentTrackAyah();
                                if (ay != lastMiniAyah
                                        || !trackKey.equals(lastMiniKey)) {
                                    lastMiniAyah = ay;
                                    lastMiniKey = trackKey;
                                    miniAyahText.setTickerText(currentAyahPlainText());
        lastMiniAyah = currentTrackAyah();
        lastMiniKey = trackKey;
                                }
                            }
                        } catch (Throwable ignored) {}
                        try {
                            if ("ramadan".equals(currentScreen)
                                    && ramadanCountText != null
                                    && minute != lastRamadanMinute) {
                                lastRamadanMinute = minute;
                                ramadanCountText.setText(Ramadan.countdownText(
                                        Ramadan.info(MainActivity.this)));
                            }
                        } catch (Throwable ignored) {}
                        // v1.10.8: surface a deferred update once the
                        // home screen is free, re-check every 15 min.
                        try { maybeShowPendingUpdate(); } catch (Throwable ignored) {}
                        try {
                            if (Updater.autoOn(MainActivity.this)
                                    && System.currentTimeMillis()
                                            - lastAutoUpdateAttemptMs
                                            >= Updater.AUTO_CHECK_PERIODIC_MS)
                                maybeAutoCheckUpdates(false);
                        } catch (Throwable ignored) {}
                    }
                } catch (Throwable ignored) {
                } finally {
                    // v1.10.13: no 1s loop while hidden; onResume
                    // restarts it.
                    if (clockTicking && activityResumed && !exiting && !isFinishing())
                        ui.postDelayed(this, 1000);
                    else clockTicking = false;
                }
            }
        }, 1000);
    }

    /**
     * v1.10.12 long-playback: keep the screen on while the player
     * or live broadcast is visible (removed on leaving), and drop
     * ornament animation to ~7fps on the player screen while ayahs
     * play so hours of playback do not heat/drain the receiver.
     * Other screens keep their exact previous look and motion.
     */
    private void applyPlaybackUiMode() {
        try {
            // v1.10.20: called from the 150ms player refresh; only
            // touch window flags / ornament state when something
            // actually changed (screen or playing state), exactly
            // as the mini-player path does nothing repeatedly.
            String modeKey = currentScreen + "|" + Player.isPlaying();
            if (modeKey.equals(playbackUiModeKey)) return;
            playbackUiModeKey = modeKey;
            boolean keepOn = "player".equals(currentScreen)
                    || "live".equals(currentScreen);
            if (getWindow() != null) {
                if (keepOn) getWindow().addFlags(
                        android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(
                        android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            boolean slow = "player".equals(currentScreen) && Player.isPlaying();
            if (ornamentView != null) ornamentView.setSlowMode(slow);
            OrnateButton.slowMode = slow;
            OrnamentFrames.slowMode = slow;
            // v1.10.13: ornament animation completely static on the
            // player screen — audio first, nothing else moving.
            boolean freeze = "player".equals(currentScreen);
            if (ornamentView != null) ornamentView.setFrozen(freeze);
            OrnateButton.freezeAnimation = freeze;
            OrnamentFrames.freezeAnimation = freeze;
            PopupBorderView.freezeAnimation = freeze;
        } catch (Throwable ignored) {}
    }

    private void showPlayerFsControls() {
        try {
            if (playerFsOverlay == null || playerFsControls == null) return;
            playerFsControls.setVisibility(View.VISIBLE);
            if (playerFsPlayBtn != null) playerFsPlayBtn.setText(
                    Player.isPlaying() ? Lang.t(this, "pause") : Lang.t(this, "play"));
            if (!phoneMode && playerFsPlayBtn != null) playerFsPlayBtn.requestFocus();
            ui.removeCallbacks(hidePlayerFsControls);
            ui.postDelayed(hidePlayerFsControls, 4000);
        } catch (Throwable ignored) {}
    }
    /** v1.10.50 (Ali): fullscreen background choice label —
     *  off / nature image / nature video, saved in Prefs. */
    private String fsBgLabel() {
        int m = Prefs.fsBgMode(this);
        return Lang.s(m == 1 ? "صورة طبيعة" : m == 2 ? "فيديو طبيعة" : "إطفاء");
    }
    private void cycleFsBgMode() {
        Prefs.setFsBgMode(this, (Prefs.fsBgMode(this) + 1) % 3);
    }

    private void enterPlayerFullscreen() {
        try {
            if (playerFsOverlay != null || shellFrame == null) return;
            FrameLayout ov = new FrameLayout(this);
            ov.setBackgroundColor(Color.BLACK);
            // v1.10.50 (Ali): nature background behind the ayahs
            // in fullscreen — still image or silent high-quality
            // video (1920x1080 H.264, no audio track at all, so
            // it can never compete with or cut the recitation),
            // or off for the old black fullscreen. The ayah list
            // below sits over it with a transparent background.
            final int fsBg = Prefs.fsBgMode(this);
            if (fsBg != 0) {
                try {
                    // v1.10.51 (Ali): varied Pexels nature scenes,
                    // nature only, no human; a different scene
                    // each fullscreen entry, then rotating and
                    // repeating without ever stopping while
                    // fullscreen is open. Photos rotate every
                    // 12s; videos advance at each clip end.
                    fsBgIndex = Prefs.fsBgNextIndex(this,
                            FS_BG_PHOTOS.length);
                    fsBgErrors = 0;
                    ImageView bgImg = new ImageView(this);
                    bgImg.setImageResource(FS_BG_PHOTOS[
                            fsBgIndex % FS_BG_PHOTOS.length]);
                    bgImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    bgImg.setFocusable(false);
                    ov.addView(bgImg, new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT));
                    playerFsBgImg = bgImg;
                    if (fsBg == 1) {
                        ui.removeCallbacks(fsBgPhotoRotate);
                        ui.postDelayed(fsBgPhotoRotate, 12000);
                    } else {
                        VideoView bgVid = new VideoView(this);
                        bgVid.setFocusable(false);
                        FrameLayout.LayoutParams vlp =
                                new FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT);
                        vlp.gravity = Gravity.CENTER;
                        ov.addView(bgVid, vlp);
                        playerFsVideo = bgVid;
                        playFsBgVideo();
                    }
                } catch (Throwable ignored) {}
            }
            ov.setLayoutDirection(Lang.rtl(this)
                    ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            LinearLayout col = Ui.column(this);
            col.setGravity(Gravity.CENTER);
            // v1.10.38 (Ali: restore the old design): back to
            // the old fullscreen spacing; only the tiny legend
            // at the bottom is his explicit addition.
            col.setPadding(Ui.dp(this, 28), Ui.dp(this, 24),
                    Ui.dp(this, 28), Ui.dp(this, 24));
            // v1.10.50/51: over a nature background the ayah
            // list keeps a transparent background with only
            // the same light dimming Ali approved in the
            // preview (alpha 120) + text shadow, so the
            // ayat, tajweed colours and yellow stay clear
            // and are never affected by the background.
            if (fsBg != 0)
                col.setBackgroundColor(Color.argb(120, 0, 0, 0));
            playerFsLabel = Ui.text(this, "", 15, Ui.GOLD, true);
            playerFsLabel.setGravity(Gravity.CENTER);
            if (fsBg != 0) playerFsLabel.setShadowLayer(6f, 0f, 2f, Color.BLACK);
            col.addView(playerFsLabel);
            ScrollView fsScroll = new ScrollView(this);
            fsScroll.setFocusable(false);
            playerFsText = Ui.text(this, "", phoneMode ? 30 : 42,
                    Prefs.tajweedOn(this) ? Ui.TEXT : Color.WHITE, false);
            Fonts.applyQuran(playerFsText);
            playerFsText.setGravity(Gravity.CENTER);
            if (fsBg != 0) playerFsText.setShadowLayer(8f, 0f, 3f, Color.BLACK);
            playerFsText.setLineSpacing(0, 1.18f); // v1.10.44: yellow hugs the word, not a tall square
            fsScroll.addView(playerFsText, new ScrollView.LayoutParams(
                    ScrollView.LayoutParams.MATCH_PARENT,
                    ScrollView.LayoutParams.WRAP_CONTENT));
            col.addView(fsScroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
            playerFsTrans = Ui.text(this, "", 15, Ui.MUTED, false);
            playerFsTrans.setGravity(Gravity.CENTER);
            playerFsTrans.setVisibility(
                    Lang.translationId(this) > 0 ? View.VISIBLE : View.GONE);
            col.addView(playerFsTrans);
            // v1.10.37 (Ali): colour + name only, very small,
            // at the bottom inside the tracking area in
            // fullscreen too; no explanation, ayah never
            // overlapped; only while colouring is on.
            if (Prefs.tajweedOn(this))
                col.addView(tajweedLegendTiny(),
                        new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT));
            ov.addView(col, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            // Controls: auto-hide after 4s, any key/touch shows them.
            playerFsControls = Ui.row(this);
            playerFsControls.setBaselineAligned(false);
            playerFsControls.setGravity(Gravity.CENTER);
            playerFsControls.setBackgroundColor(Color.argb(190, 4, 4, 4));
            playerFsControls.setPadding(Ui.dp(this, 10), Ui.dp(this, 6),
                    Ui.dp(this, 10), Ui.dp(this, 6));
            Button prev = Ui.playerButton(this, Lang.t(this, "prev_surah"), phoneMode ? 12 : 11);
            prev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Player.savePosition(MainActivity.this);
                    Player.previous(MainActivity.this); showPlayerFsControls();
                }
            });
            playerFsPlayBtn = Ui.playerButton(this,
                    Player.isPlaying() ? Lang.t(this, "pause") : Lang.t(this, "play"), 14);
            playerFsPlayBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Player.savePosition(MainActivity.this);
                    Player.toggle(); showPlayerFsControls();
                }
            });
            Button next = Ui.playerButton(this, Lang.t(this, "next_surah"), phoneMode ? 12 : 11);
            next.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Player.savePosition(MainActivity.this);
                    Player.next(MainActivity.this); showPlayerFsControls();
                }
            });
            // v1.10.39 (Ali asked where the show/hide tajweed
            // colours option is): it is in the player control
            // row, and now also here in fullscreen controls.
            final Button fsTajweed = Ui.playerButton(this,
                    Lang.s("ألوان التجويد") + ": "
                            + (Prefs.tajweedOn(this)
                                    ? Lang.s("مفعّل") : Lang.s("معطّل")), 11);
            fsTajweed.setSingleLine(true);
            fsTajweed.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.setBool(MainActivity.this, "tajweed_on",
                            !Prefs.tajweedOn(MainActivity.this));
                    exitPlayerFullscreen();
                    shownAyah = -1;
                    show("player", false);
                    enterPlayerFullscreen();
                }
            });
            // v1.10.50 (Ali): background choice also here in
            // fullscreen controls — off / image / video.
            final Button fsBgBtn = Ui.playerButton(this,
                    Lang.s("خلفية") + ": " + fsBgLabel(), 11);
            fsBgBtn.setSingleLine(true);
            fsBgBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    cycleFsBgMode();
                    exitPlayerFullscreen();
                    shownAyah = -1;
                    enterPlayerFullscreen();
                }
            });
            Button exit = Ui.playerButton(this, Lang.s("الخروج من ملء الشاشة"), 12);
            exit.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exitPlayerFullscreen(); }
            });
            Button[] fsRow = {prev, playerFsPlayBtn, next, fsTajweed, fsBgBtn, exit};
            for (Button b : fsRow) {
                LinearLayout.LayoutParams blp = Ui.weightLp(1, Ui.dp(this, 3));
                blp.height = Ui.dp(this, phoneMode ? 48 : 40);
                b.setLayoutParams(blp);
                b.setSingleLine(true);
                playerFsControls.addView(b);
            }
            // v1.10.27: fullscreen focus trapped in its controls;
            // UP/DOWN stay, left/right walk the row — never the
            // hidden buttons behind the overlay.
            {
                Button[] fsBtns = {prev, playerFsPlayBtn, next, fsTajweed, fsBgBtn, exit};
                for (Button b : fsBtns)
                    if (b.getId() == View.NO_ID)
                        b.setId(View.generateViewId());
                for (int i = 0; i < fsBtns.length; i++) {
                    fsBtns[i].setNextFocusUpId(fsBtns[i].getId());
                    fsBtns[i].setNextFocusDownId(fsBtns[i].getId());
                    int li = Lang.rtl(this)
                            ? Math.min(fsBtns.length - 1, i + 1)
                            : Math.max(0, i - 1);
                    int ri = Lang.rtl(this) ? Math.max(0, i - 1)
                            : Math.min(fsBtns.length - 1, i + 1);
                    fsBtns[i].setNextFocusLeftId(fsBtns[li].getId());
                    fsBtns[i].setNextFocusRightId(fsBtns[ri].getId());
                }
            }
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT);
            clp.gravity = Gravity.BOTTOM;
            ov.addView(playerFsControls, clp);
            playerFsOverlay = ov;
            shellFrame.addView(ov, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            // Force a fresh render into both the panel and overlay.
            shownAyah = -1; shownWord = -1;
            updateHighlight();
            if (shownAyah < 0) renderCurrentAyah(firstTrackAyah(), 0);
            showPlayerFsControls();
            } catch (Throwable ignored) {}
    }
    private void exitPlayerFullscreen() {
        try {
            // v1.10.50: stop the silent nature video and free
            // the decoder as soon as fullscreen closes.
            ui.removeCallbacks(fsBgPhotoRotate);
            if (playerFsVideo != null) {
                try { playerFsVideo.stopPlayback(); } catch (Throwable ignored) {}
                playerFsVideo = null;
            }
            playerFsBgImg = null;
            ui.removeCallbacks(hidePlayerFsControls);
            if (playerFsOverlay != null && shellFrame != null)
                shellFrame.removeView(playerFsOverlay);
        } catch (Throwable ignored) {}
        playerFsOverlay = null; playerFsText = null;
        renderedFsSsb = null; highlightSpansFs = null;
        playerFsLabel = null; playerFsTrans = null;
        playerFsControls = null; playerFsPlayBtn = null;
        try { if (playButton != null && !phoneMode) playButton.requestFocus(); }
        catch (Throwable ignored) {}
    }

    private void show(String screen, boolean push) {
        // v1.10.12: the QR/link screen must ALWAYS appear. Guard
        // the whole navigation path (not just screenPhone itself):
        // any failure before/after it falls back to a minimal
        // in-screen message with the written link/PIN and retry.
        if ("phone".equals(screen)) {
            try { showInner(screen, push); }
            catch (Throwable t) {
                try { CrashLog.record(this, "فتح شاشة الهاتف", t); }
                catch (Throwable ignored) {}
                try { phoneFallbackScreen(); } catch (Throwable ignored) {}
            }
            return;
        }
        // v1.10.13 whole-app sweep: NO screen may close the app.
        // A screen-build failure records the cause and falls back
        // to a minimal message with a way home.
        try { showInner(screen, push); }
        catch (Throwable t) {
            try { CrashLog.record(this, "فتح شاشة " + screen, t); }
            catch (Throwable ignored) {}
            try {
                currentScreen = screen; foregroundScreen = screen;
                content.removeAllViews();
                content.addView(heading(Lang.s("تعذّر عرض هذه الشاشة")));
                content.addView(body(Lang.s("حدث خطأ أثناء عرض الشاشة وسُجّل في الإعدادات. الصوت إن كان يعمل لم يتوقف.")));
                Button homeBtn = Ui.button(this, Lang.t(this, "home"), 14);
                homeBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { show("home", false); }
                });
                content.addView(homeBtn, Ui.lp(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        Ui.dp(this, phoneMode ? 52 : 42), Ui.dp(this, 3)));
            } catch (Throwable ignored) {}
        }
    }
    private void phoneFallbackScreen() {
        currentScreen = "phone"; foregroundScreen = "phone";
        content.removeAllViews();
        content.addView(heading(Lang.s("التحكم والتحميل بالهاتف")));
        content.addView(body(Lang.s("تعذّر بدء خادم التحكم؛ تأكد أن الرسيفر متصل بالواي فاي ثم أعد فتح هذه الشاشة.")));
        content.addView(body(Lang.s("رابط التحميل: ") + DOWNLOAD_QR_URL));
        try {
            RemoteServer server = ensureRemoteServer();
            server.ensureCredentials();
            TextView pinText = Ui.text(this, Lang.s("رمز PIN: ") + "\u2066" + server.pin() + "\u2069", 20, Ui.GOLD, true);
            pinText.setGravity(Gravity.CENTER);
            content.addView(pinText);
        } catch (Throwable ignored) {}
        Button retryBtn = Ui.button(this, Lang.s("إعادة المحاولة"), 13);
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                remoteStartFailed = false;
                show("phone", false);
            }
        });
        content.addView(retryBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
    }
    private void showInner(String screen, boolean push) {
        // Leaving the phone screen before any phone paired stops the
        // remote server, unless the link is kept enabled; once paired
        // (or enabled) it stays active until explicit stop / exit /
        // 2-hour idle so the phone can control and sync with the app.
        if ("phone".equals(currentScreen) && !"phone".equals(screen)
                && remoteServer != null && remoteServer.isRunning()
                && remoteServer.lastClientIp().isEmpty()
                && !Prefs.linkServerEnabled(this)) remoteServer.stop();
        gridGen++; // cancels pending list batches (TV + phone)
        if (push && !screen.equals(currentScreen)) history.add(currentScreen);
        currentScreen = screen; foregroundScreen = screen;
        if ("player".equals(screen) || "reading".equals(screen)) {
            // v1.10.38 (Ali): popup and its sound stop on the
            // player and reading pages (they may appear on
            // home and the other sections); adhan stays.
            PopupAudio.stopNonPrayer();
            try {
                if (!OverlayService.prayerShowing)
                    stopService(new Intent(this, OverlayService.class));
            } catch (Throwable ignored) {}
            try {
                android.app.NotificationManager nm =
                        (android.app.NotificationManager)
                                getSystemService(NOTIFICATION_SERVICE);
                // v1.10.48: opening the app never cancels the
                // adhan banner before the adhan is complete.
                if (nm != null && !PopupAudio.adhanActive()) nm.cancel(8897);
            } catch (Throwable ignored) {}
        }
        if (!"player".equals(screen)) {
            exitPlayerFullscreen(); stopVoiceTracking();
            voiceUnavailableSession = false;
        }
        applyPlaybackUiMode();
        if (liveFullscreen) exitLiveFullscreen();
        content.removeAllViews();
        scroll.scrollTo(0, 0);
        scroll.setVerticalScrollBarEnabled(!"player".equals(screen));
        seekBar = null; playButton = null; playerPanelFrame = null; trackText = null; trackStatus = null; audioStatus = null; lightProgress = null; translationText = null; lastTrackIndex = -2; renderedBaseSsb = null; renderedSsb = null; renderedFsSsb = null; renderedForView = null; renderedAyah = -1; highlightSpans = null; highlightSpansFs = null; shownAyah = -1; shownWord = -1; stopLive();
        if ("setup".equals(screen)) screenSetup();
        else if ("home".equals(screen)) screenHome();
        else if ("surahs".equals(screen)) screenSurahs();
        else if ("reciters".equals(screen)) screenReciters("");
        else if ("search".equals(screen)) screenSearch();
        else if ("prayer".equals(screen)) screenPrayer();
        else if ("sources".equals(screen)) screenSources();
        else if ("settings".equals(screen)) screenSettings();
        else if ("phone".equals(screen)) {
            // v1.10.10: this screen must never close the app; any
            // unexpected failure shows a clear in-screen message.
            try { screenPhone(); }
            catch (Throwable t) {
                try {
                    content.removeAllViews();
                    content.addView(heading(Lang.s("التحكم والتحميل بالهاتف")));
                    content.addView(body(Lang.s("تعذّر بدء خادم التحكم؛ تأكد أن الرسيفر متصل بالواي فاي ثم أعد فتح هذه الشاشة.")));
                } catch (Throwable ignored) {}
            }
        }
        else if ("link".equals(screen)) screenLink();
        else if ("linkReciters".equals(screen)) screenLinkReciters("");
        else if ("linkSurahs".equals(screen)) screenLinkSurahs();
        else if ("city".equals(screen)) screenCity("");
        else if ("reading".equals(screen)) screenReading(selectedSurah);
        else if ("reciterSurahs".equals(screen)) screenReciterSurahs(selectedRecitation);
        else if ("player".equals(screen)) {
            // Player screen must never close the app seconds after
            // playback starts: fallback keeps the audio playing.
            try { screenPlayer(); }
            catch (Throwable t) {
                try {
                    content.removeAllViews();
                    content.addView(heading(Lang.s("القرآن")));
                    content.addView(body(Lang.s("الصوت يعمل. تعذّر عرض شاشة المشغّل كاملة على هذا الجهاز.")));
                    Button pp = Ui.button(this, Player.isPlaying()
                            ? Lang.t(this, "pause") : Lang.t(this, "play"), 14);
                    pp.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            try { Player.toggle(); } catch (Throwable ignored) {}
                            show("player", false);
                        }
                    });
                    content.addView(pp);
                } catch (Throwable ignored) {}
            }
        }
        else if ("ramadan".equals(screen)) screenRamadan();
        else if ("adhkar".equals(screen)) screenAdhkar();
        else if ("adhkarCategory".equals(screen)) screenAdhkarCategory(adhkarCategory);
        else if ("hisn".equals(screen)) screenHisn("");
        else if ("hisnChapter".equals(screen)) screenHisnChapter();
        else if ("live".equals(screen)) screenLive();
        try { refreshPlayerBar(); } catch (Throwable ignored) {}
        try { updateHeader(); } catch (Throwable ignored) {}
        if ("home".equals(screen)) {
            // v1.10.8: every return to the main interface re-checks
            // for a new release (1-minute anti-hammer gap) and shows
            // the update window here, not buried in Settings.
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    maybeShowPendingUpdate();
                    maybeAutoCheckUpdates(false);
                }
            }, 400);
        }
        updateNavSelection(screen);
        if (!phoneMode) content.post(new Runnable() {
            @Override public void run() {
              try {
                View f = "player".equals(screen) && playButton != null
                        ? playButton : findFirstFocusable(content);
                // DOWN from any tab lands on the first content item.
                if (f != null) {
                    if (f.getId() == View.NO_ID) f.setId(View.generateViewId());
                    for (Button nb : navButtons) nb.setNextFocusDownId(f.getId());
                }
                if ("home".equals(screen)) {
                    // v1.10.9: opening/returning home, focus starts
                    // on the clear gold home tab so the user sees
                    // exactly which option is selected.
                    Button home = navButtonFor("home");
                    if (home != null) { home.requestFocus(); return; }
                }
                if (f != null) f.requestFocus();
              } catch (Throwable t) {
                try { CrashLog.record(MainActivity.this, "تركيز الشاشة", t); }
                catch (Throwable ignored) {}
              }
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

    private Button navButtonFor(String screen) {
        int i = navScreens.indexOf(screen);
        return i >= 0 && i < navButtons.size() ? navButtons.get(i) : null;
    }
    private void updateNavSelection(String screen) {
        String mapped = screen;
        if ("reading".equals(screen) || "player".equals(screen)) mapped = "surahs";
        else if ("reciterSurahs".equals(screen)) mapped = "reciters";
        else if ("adhkarCategory".equals(screen) || "hisn".equals(screen)
                || "hisnChapter".equals(screen) || "ramadan".equals(screen)) mapped = "adhkar";
        else if ("city".equals(screen) || "phone".equals(screen)
                || "link".equals(screen) || "setup".equals(screen)) mapped = "settings";
        for (int i = 0; i < navButtons.size(); i++)
            navButtons.get(i).setSelected(navScreens.get(i).equals(mapped));
    }
    private boolean isDescendantOf(View v, ViewGroup parent) {
        // v1.10.14 (Ali found it himself): playing a surah, moving
        // focus up to the top menu («الرئيسية») killed the app.
        // Root cause: this climb cast every parent to View, but
        // the decor view's parent is ViewRootImpl (not a View).
        // With focus already OUTSIDE the scroll content (on a nav
        // tab), the next DPAD_UP — or key-repeat while holding Up
        // as focus lands on the tab — climbed past the decor view
        // and threw ClassCastException on the main thread, closing
        // the app. Climb only through real Views.
        while (v != null) {
            if (v == parent) return true;
            android.view.ViewParent up = v.getParent();
            v = up instanceof View ? (View) up : null;
        }
        return false;
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
            if (playerFsOverlay != null && playerFsControls != null) {
                boolean wasHidden = playerFsControls.getVisibility() != View.VISIBLE;
                showPlayerFsControls();
                if (wasHidden) return true;
            }
        }
        if (liveFullscreen && liveExitFsBtn != null
                && event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
            boolean wasHidden = liveExitFsBtn.getVisibility() != View.VISIBLE;
            showLiveExitFs();
            if (wasHidden) return true; // first tap only reveals it
        }
        return super.dispatchTouchEvent(event);
    }
    @Override public void onConfigurationChanged(
            android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // v1.10.39: keep the player locked to one page after
        // rotation/resize too.
        if ("player".equals(currentScreen) && playerPanelFrame != null
                && scroll != null) {
            final FrameLayout pf = playerPanelFrame;
            scroll.post(new Runnable() {
                @Override public void run() {
                    try {
                        if (!"player".equals(currentScreen)
                                || pf != playerPanelFrame
                                || scroll.getHeight() <= 0) return;
                        LinearLayout.LayoutParams lp =
                                (LinearLayout.LayoutParams)
                                        pf.getLayoutParams();
                        int h = scroll.getHeight()
                                - content.getPaddingTop()
                                - content.getPaddingBottom()
                                - lp.topMargin - lp.bottomMargin;
                        if (h > 0 && lp.height != h) {
                            lp.height = h; lp.weight = 0;
                            pf.setLayoutParams(lp);
                        }
                        scroll.scrollTo(0, 0);
                    } catch (Throwable ignored) {}
                }
            });
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() != KeyEvent.KEYCODE_BACK
                && event.getKeyCode() != KeyEvent.KEYCODE_ESCAPE) {
            int kc0 = event.getKeyCode();
            boolean pass0 = kc0 == KeyEvent.KEYCODE_VOLUME_UP
                    || kc0 == KeyEvent.KEYCODE_VOLUME_DOWN
                    || kc0 == KeyEvent.KEYCODE_VOLUME_MUTE
                    || kc0 == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                    || kc0 == KeyEvent.KEYCODE_MEDIA_PLAY
                    || kc0 == KeyEvent.KEYCODE_MEDIA_PAUSE;
            if (playerFsOverlay != null && playerFsControls != null) {
                boolean wasHidden = playerFsControls.getVisibility() != View.VISIBLE;
                showPlayerFsControls();
                if (wasHidden && !pass0) return true;
            }
        }
        if (liveFullscreen && liveExitFsBtn != null
                && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() != KeyEvent.KEYCODE_BACK
                && event.getKeyCode() != KeyEvent.KEYCODE_ESCAPE) {
            boolean wasHidden = liveExitFsBtn.getVisibility() != View.VISIBLE;
            showLiveExitFs();
            int kc = event.getKeyCode();
            boolean passThrough = kc == KeyEvent.KEYCODE_VOLUME_UP
                    || kc == KeyEvent.KEYCODE_VOLUME_DOWN
                    || kc == KeyEvent.KEYCODE_VOLUME_MUTE
                    || kc == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                    || kc == KeyEvent.KEYCODE_MEDIA_PLAY
                    || kc == KeyEvent.KEYCODE_MEDIA_PAUSE;
            // First press while hidden only reveals the exit
            // rectangle (so OK cannot exit sight-unseen); volume /
            // media keys still work. Back exits via onBackPressed.
            if (wasHidden && !passThrough) return true;
        }
        // v1.10.27 (Ali): pressing UP while tracking cut the audio
        // and broke the tracking position, so navigation was
        // trapped inside the player. v1.10.45 (Ali: with the
        // player running he cannot arrow to the main options
        // row and must press Back): UP now walks control row ->
        // seek line -> main options row directly, and DOWN
        // walks back the same way. It is focus only — no screen
        // rebuild, no show() — so playback and tracking are
        // never touched; choosing a tab with OK leaves the
        // recitation playing as before. Fullscreen stays
        // trapped in its overlay (Back exits it first).
        if (!phoneMode && "player".equals(currentScreen)
                && event.getAction() == KeyEvent.ACTION_DOWN
                && (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP
                    || event.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN)) {
            boolean up = event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP;
            try {
                if (playerFsOverlay != null) {
                    showPlayerFsControls();
                    View f = getCurrentFocus();
                    if (f == null || !isDescendantOf(f, playerFsControls)) {
                        if (playerFsPlayBtn != null)
                            playerFsPlayBtn.requestFocus();
                    }
                    return true;
                }
                View f = getCurrentFocus();
                boolean onNav = f != null && navButtons.contains(f);
                if (up) {
                    if (onNav) {
                        // Already on the main options row: stay
                        // (key-repeat must not bounce back down).
                    } else if (f == lightProgress) {
                        Button tab = navButtonFor("surahs");
                        if (tab == null) tab = navButtonFor("home");
                        if (tab != null) tab.requestFocus();
                    } else if (lightProgress != null) {
                        lightProgress.requestFocus();
                    }
                } else {
                    if (onNav || f == lightProgress) {
                        if (playButton != null) playButton.requestFocus();
                    }
                    // From the control row DOWN stays: the page
                    // is one fixed page, never scrolls.
                }
                return true;
            } catch (Throwable ignored) { return true; }
        }
        // v1.10.9 root-cause fix: content lives in a ScrollView,
        // whose arrow handling searches for focus only inside
        // itself, so DPAD_UP from the top content row could never
        // reach the top-nav tabs above it — the tabs therefore
        // never showed their gold focused state on a real receiver.
        // When nothing focusable remains above inside the content,
        // UP moves focus to the current screen's nav tab.
        if (!phoneMode && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP
                && scroll != null && content != null) {
            try {
                View focused = getCurrentFocus();
                // v1.10.15: FocusFinder scans every focusable in the
                // content (hundreds of cards); running it on every
                // repeated UP key saturated the main thread during
                // fast navigation. Only scan when the focused view
                // is near the top of the visible scroll area, where
                // "nothing above" is actually possible.
                boolean nearTop = false;
                if (focused != null) {
                    int[] fl = new int[2]; int[] sl = new int[2];
                    focused.getLocationOnScreen(fl);
                    scroll.getLocationOnScreen(sl);
                    nearTop = fl[1] - sl[1] < Ui.dp(this, 160);
                }
                if (nearTop && focused != null && isDescendantOf(focused, scroll)) {
                    View above = android.view.FocusFinder.getInstance()
                            .findNextFocus(scroll, focused, View.FOCUS_UP);
                    if (above == null) {
                        Button tab = navButtonFor(currentScreen);
                        if (tab == null) tab = navButtonFor("home");
                        if (tab != null && tab.requestFocus()) return true;
                    }
                }
            } catch (Throwable t) {
                // Focus navigation must never close the app
                // (v1.10.14); record and let the key fall through.
                try { CrashLog.record(this, "تنقل التركيز للأعلى", t); }
                catch (Throwable ignored) {}
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        if (readingFullscreen) { setReadingFullscreen(false); return; }
        if (playerFsOverlay != null) { exitPlayerFullscreen(); return; }
        if (liveFullscreen) { exitLiveFullscreen(); return; }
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
        frame.setLayoutDirection(Lang.rtl(this) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        frame.addView(new OrnamentView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        if (phoneMode) col.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));
        else col.setPadding(Ui.dp(this, 34), Ui.dp(this, 22), Ui.dp(this, 34), Ui.dp(this, 22));
        int exitLogoW = phoneMode ? 110 : 170;
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(
                Ui.dp(this, exitLogoW), Ui.dp(this, exitLogoW * 7 / 15));
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(Ui.logo(this, exitLogoW), logoLp);

        TextView title = Ui.text(this, Lang.s("هل تريد إغلاق التطبيق؟"), phoneMode ? 18 : 22, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        col.addView(title);

        TextView note = Ui.text(this,
                Lang.s("ستتوقف جميع الأصوات الحالية، وستستمر النوافذ المنبثقة في الظهور في مواعيدها مع صوتها إن كان مفعّلًا."),
                15, Ui.TEXT, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        col.addView(note);

        LinearLayout buttons = Ui.row(this);
        buttons.setGravity(Gravity.CENTER);
        final Button cancel = Ui.button(this, Lang.s("إلغاء"), 17);
        final Button ok = Ui.button(this, Lang.s("موافق"), 17);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (exitDialog != null) exitDialog.dismiss();
            }
        });
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmExit(); }
        });
        // RTL row: «إلغاء» on the right and focused first, «موافق» beside it.
        buttons.addView(cancel, new LinearLayout.LayoutParams(Ui.dp(this, phoneMode ? 118 : 190), Ui.dp(this, phoneMode ? 50 : 54)));
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(Ui.dp(this, phoneMode ? 118 : 190), Ui.dp(this, phoneMode ? 50 : 54));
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
        if (remoteServer != null) remoteServer.stop();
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
        if ("player".equals(currentScreen)
                && (keyCode == KeyEvent.KEYCODE_PAGE_DOWN
                        || keyCode == KeyEvent.KEYCODE_PAGE_UP
                        || keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN
                        || keyCode == KeyEvent.KEYCODE_CHANNEL_UP))
            return true; // one fixed page: never scroll down/up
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
        TextView t = Ui.text(this, s, phoneMode ? 16 : 15, Ui.GOLD, true);
        t.setPadding(0, Ui.dp(this, phoneMode ? 8 : 6), 0, Ui.dp(this, 4));
        return t;
    }
    private TextView body(String s) { return Ui.text(this, s, phoneMode ? 14 : 13, Ui.TEXT, false); }
    private TextView muted(String s) { return Ui.text(this, s, phoneMode ? 12.5f : 11.5f, Ui.MUTED, false); }
    /** v1.10.42 (Ali: the tajweed explanation in Settings
     *  looks bad and very big, taking much of the page — put
     *  it like the tiny colour guide, with detail): the 16
     *  SurahQuran rules as a compact two-column grid of small
     *  coordinated cells, each cell the coloured square, the
     *  Arabic rule name, the site's example and the detailed
     *  meaning (when the rule occurs, how it is pronounced
     *  and its measure) in small type with tight spacing —
     *  the same detail as before without the long paragraphs
     *  and blank lines that filled the Settings page. Rule
     *  names stay Arabic in every UI language; meanings are
     *  translated. Built once per screen, never during
     *  playback, not focusable. */
    private View tajweedLegendDetailed() {
        LinearLayout box = Ui.column(this);
        box.setFocusable(false);
        TextView title = Ui.text(this, Lang.s(
                "شرح تفصيلي لكل لون وحكمه وماذا يعمل، من مصحف التجويد الملوّن في سورة قرآن:"),
                phoneMode ? 11f : 10.5f, Ui.GOLD, true);
        title.setFocusable(false);
        title.setPadding(Ui.dp(this, 4), Ui.dp(this, 2),
                Ui.dp(this, 4), Ui.dp(this, 3));
        box.addView(title);
        int cols = 2;
        for (int r = 0; r < Tajweed.LEGEND.length / cols; r++) {
            LinearLayout row = Ui.row(this);
            row.setBaselineAligned(false);
            for (int c = 0; c < cols; c++) {
                String[] item = Tajweed.LEGEND[r * cols + c];
                SpannableStringBuilder cell = new SpannableStringBuilder();
                cell.append("\u25a0 ");
                cell.setSpan(new ForegroundColorSpan(
                        Tajweed.colorFor(item[0])), 0, 1,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                int nameSt = cell.length();
                cell.append(item[1]);
                cell.setSpan(new StyleSpan(Typeface.BOLD),
                        nameSt, cell.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                cell.setSpan(new RelativeSizeSpan(1.12f),
                        nameSt, cell.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                int exSt = cell.length();
                cell.append("  —  ").append(Lang.s("مثال"))
                        .append(": ").append(item[3]);
                cell.setSpan(new ForegroundColorSpan(Ui.GOLD),
                        exSt, cell.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                cell.append("\n");
                int meanSt = cell.length();
                cell.append(Lang.s(item[2]));
                cell.setSpan(new ForegroundColorSpan(Ui.MUTED),
                        meanSt, cell.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                TextView tv = Ui.text(this, "",
                        phoneMode ? 10.5f : 10f, Ui.TEXT, false);
                tv.setText(cell);
                tv.setFocusable(false);
                tv.setLineSpacing(0, 1.02f);
                tv.setBackgroundResource(R.drawable.card_bg);
                tv.setPadding(Ui.dp(this, 8), Ui.dp(this, 4),
                        Ui.dp(this, 8), Ui.dp(this, 4));
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(0,
                                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                int m = Ui.dp(this, 2);
                lp.setMargins(m, m, m, m);
                row.addView(tv, lp);
            }
            box.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        return box;
    }
    /** v1.10.37 (Ali saw the 1.10.36 preview: delete the
     *  explanation, each colour and its name only, very
     *  small, INSIDE the tracking rectangle, not affecting
     *  the ayat or overlapping them, same box shape as
     *  before): a tiny name-only strip pinned at the bottom
     *  inside the ayah box (8 columns x 2 rows on TV, 4 x 4
     *  on phone), no title and no meaning text. The ayah
     *  scroll area above it keeps its own space, so the
     *  strip never overlaps the writing. Built once per
     *  screen, never during playback, not focusable, so
     *  audio, buttons, tracking and the yellow highlight
     *  are untouched. */
    private View tajweedLegendTiny() {
        // v1.10.41 (Ali's device photo): the GridLayout legend
        // was effectively invisible on his receiver — 7.5sp
        // text coloured whole in dark rule colours on black.
        // Plain rows of weighted cells with an explicit
        // height instead: only the square carries the rule
        // colour, the name stays ivory and readable, centred
        // at the bottom of the rectangle clear of the corner
        // mandalas (8 x 2 on TV, 4 x 4 on phone).
        int cols = phoneMode ? 4 : 8;
        LinearLayout box = Ui.column(this);
        box.setFocusable(false);
        int sidePad = Ui.dp(this, phoneMode ? 26 : 46);
        // v1.10.44 (Ali's photo): legend was clipped at the
        // rectangle's bottom edge and unreadable; larger
        // type/rows and clear space above the bottom band.
        box.setPadding(sidePad, Ui.dp(this, 5), sidePad, Ui.dp(this, 10));
        for (int r = 0; r < Tajweed.LEGEND.length / cols; r++) {
            LinearLayout row = Ui.row(this);
            row.setBaselineAligned(false);
            row.setGravity(Gravity.CENTER);
            for (int c = 0; c < cols; c++) {
                String[] item = Tajweed.LEGEND[r * cols + c];
                SpannableStringBuilder cell = new SpannableStringBuilder();
                cell.append("\u25a0 ").append(item[1]);
                cell.setSpan(new ForegroundColorSpan(
                        Tajweed.colorFor(item[0])), 0, 1,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                TextView tv = Ui.text(this, "",
                        phoneMode ? 8.5f : 9.5f, Ui.TEXT, true);
                tv.setText(cell);
                tv.setGravity(Gravity.CENTER);
                tv.setSingleLine(true);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                tv.setFocusable(false);
                tv.setLineSpacing(0, 1f);
                tv.setPadding(Ui.dp(this, 1), 0, Ui.dp(this, 1), 0);
                row.addView(tv, new LinearLayout.LayoutParams(
                        0, Ui.dp(this, phoneMode ? 18 : 20), 1));
            }
            box.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        return box;
    }
    /** Shape-2 frame (corner mandalas + triangle bands) for ayah/dua rectangles. */
    private void ornament2(LinearLayout panel) {
        if (panel instanceof OrnamentFrames.PanelLayout)
            ((OrnamentFrames.PanelLayout) panel).setOrnamentStyle(OrnamentFrames.SHAPE2);
    }
    /**
     * v1.10.9 (Ali): ayah/dua-of-the-day text sits exactly in the middle
     * of its box — centred horizontally and vertically, TV and phone,
     * every language. The panel gets a minimum height and centre gravity
     * so the whole text block is vertically centred inside the ornate
     * frame; each line is full-width with centred text. Font sizes and
     * the ornament frame are untouched; long texts still grow the box.
     */
    private void centerInBox(LinearLayout panel, int minHeightDp) {
        panel.setGravity(Gravity.CENTER);
        panel.setMinimumHeight(Ui.dp(this, minHeightDp));
    }
    private TextView centeredLine(TextView t) {
        t.setGravity(Gravity.CENTER);
        t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return t;
    }

    /**
     * Layout params for a child of a row that becomes vertical on the
     * phone. Ui.weightLp is for horizontal rows: in a vertical
     * LinearLayout the weight distributes HEIGHT, so with the
     * ScrollView's fillViewport the child stretched into a very long
     * rectangle filling the phone screen (Ali's report on opening).
     * Phone: full width, wrap height, no weight. TV: unchanged.
     */
    private LinearLayout.LayoutParams stackLp(int margin) {
        if (!phoneMode) return Ui.weightLp(1, margin);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(margin, margin, margin, margin);
        return p;
    }
    private Button cardButton(String title, String sub, View.OnClickListener click) {
        return cardButton(title, sub, click, false);
    }
    /** Surah cards (v1.10.12, Ali's photo): 8 narrow columns made
     *  name + sub-line crowd the pointed plaque and clip. Smaller
     *  proportional type and a safe inset keep all writing inside
     *  the shape; columns and surah order unchanged. */
    private Button surahCardButton(String title, String sub, View.OnClickListener click) {
        return cardButton(title, sub, click, true);
    }
    private Button cardButton(String title, String sub, View.OnClickListener click,
                              boolean surahCard) {
        // v1.10.11 (Ali's receiver photo): the lower line ran over the
        // pointed plaque ends and side rosettes. Sub-line is now ~26%
        // smaller and the text area is inset past the points/rosettes
        // (plaque point is up to 20dp) so all writing stays inside the
        // shape, title size unchanged, nothing clipped.
        Button b;
        float baseSp = surahCard ? (phoneMode ? 11f : 10.5f)
                : (phoneMode ? 13 : 12.5f);
        if (sub == null || sub.isEmpty()) {
            b = Ui.button(this, title, baseSp);
        } else {
            SpannableStringBuilder sb = new SpannableStringBuilder(title + "\n" + sub);
            sb.setSpan(new RelativeSizeSpan(surahCard ? 0.78f : 0.74f),
                    title.length() + 1, sb.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            b = Ui.button(this, "", baseSp);
            b.setText(sb);
        }
        b.setSingleLine(false);
        b.setMaxLines(2);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        int side = Ui.dp(this, surahCard ? (phoneMode ? 20 : 22)
                : (phoneMode ? 27 : 31));
        b.setPadding(side, b.getPaddingTop(), side, b.getPaddingBottom());
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(click);
        return b;
    }
    /** Alphabetical sort key in the UI language: ignores tashkeel,
     *  hamza forms and a leading «ال», folds Latin accents/case. */
    private static String alphaKey(String name) {
        String k = Api.normalize(name == null ? "" : name);
        k = java.text.Normalizer.normalize(k, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        if (k.startsWith("\u0627\u0644") && k.length() > 4) k = k.substring(2);
        return k.trim();
    }
    private GridLayout grid(int cols) {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(DeviceMode.columns(this, cols));
        g.setLayoutDirection(Lang.rtl(this) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        return g;
    }
    private void addToGrid(GridLayout g, View v, int heightDp) {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = 0; p.height = Ui.dp(this, phoneMode ? Math.max(heightDp + 2, 52) : heightDp);
        p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        int gm = Ui.dp(this, phoneMode ? 2 : 3);
        p.setMargins(gm, gm, gm, gm);
        g.addView(v, p);
    }

    /** Long grids: TV adds all at once (unchanged). Phone adds in
     *  batches so the screen opens instantly and scroll stays smooth;
     *  leaving the screen cancels pending batches. */
    private void addGridItems(final GridLayout g, final java.util.List<View> items,
                              final int heightDp) {
        if (items.size() <= 36) {
            for (View v : items) addToGrid(g, v, heightDp);
            return;
        }
        final int gen = gridGen;
        final int[] next = {0};
        final Runnable batch = new Runnable() {
            @Override public void run() {
              try {
                if (gen != gridGen) return;
                int end = Math.min(items.size(), next[0] + 40);
                for (int i = next[0]; i < end; i++) addToGrid(g, items.get(i), heightDp);
                next[0] = end;
                if (end < items.size()) g.postDelayed(this, 30);
              } catch (Throwable t) {
                try { CrashLog.record(MainActivity.this, "بناء قائمة", t); }
                catch (Throwable ignored) {}
              }
            }
        };
        batch.run();
    }

    private void loadRecitations(final Runnable onReady) {
        if (recitations != null) { if (onReady != null) onReady.run(); return; }
        if (recitationsLoading) return;
        recitationsLoading = true; recitationsError = null;
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    final List<Api.Recitation> list = Api.recitations(MainActivity.this);
                    // v1.10.11: reciters alphabetical by name in the UI
                    // language (hamza/tashkeel/«ال» ignored); same name
                    // grouped, then riwayah, complete mushaf first.
                    Collections.sort(list, new Comparator<Api.Recitation>() {
                        @Override public int compare(Api.Recitation a, Api.Recitation b) {
                            int c = alphaKey(a.reciterName).compareTo(alphaKey(b.reciterName));
                            if (c != 0) return c;
                            // v1.10.26: the reciter's primary reading
                            // first, then all his Assabile readings
                            // (murattal, mujawwad, muallim, other,
                            // tarawih, translated last).
                            if (a.sortRank != b.sortRank)
                                return a.sortRank - b.sortRank;
                            c = alphaKey(a.riwayah).compareTo(alphaKey(b.riwayah));
                            if (c != 0) return c;
                            if (a.complete != b.complete) return a.complete ? -1 : 1;
                            return a.code.compareTo(b.code);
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
                            recitationsError = Lang.s("تعذّر تحميل قائمة القرّاء. تحقق من الإنترنت ثم أعد المحاولة.");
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
        if (phoneMode) setupRow.setOrientation(LinearLayout.VERTICAL);
        setupRow.setGravity(phoneMode ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        setupRow.addView(Ui.logo(this, phoneMode ? 108 : 188));
        LinearLayout setupText = Ui.column(this);
        setupText.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 18), 0);
        setupText.addView(Ui.text(this, Lang.s("أهلًا بك في xconn نور القرآن"), phoneMode ? 17 : 21, Ui.GOLD, true));
        setupText.addView(Ui.text(this, phoneMode ? Lang.s("رفيقك للقراءة والاستماع ومواقيت الصلاة") : Lang.s("رفيقك للقراءة والاستماع ومواقيت الصلاة على شاشة التلفاز"), 14, Ui.MUTED, false));
        setupRow.addView(setupText, stackLp(0));
        setupHero.addView(setupRow);
        content.addView(setupHero, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        content.addView(body(phoneMode ? Lang.s("يعمل التطبيق على هاتفك باللمس، وعلى الرسيفر والشاشة بالريموت بنفس الشكل.") : Lang.s("هذا التطبيق مصمم لجهاز Android TV Box ويعمل بالريموت.")));
        content.addView(body(Lang.s("لمدينة مواقيت الصلاة: حدّد مدينتك تلقائيًا من الإنترنت أو اخترها يدويًا، ويمكنك تعديلها لاحقًا من الإعدادات.")));
        content.addView(heading(Lang.s("المدينة المقترحة: ") + suggested.label()));
        LinearLayout row = Ui.row(this);
        Button confirm = Ui.button(this, Lang.s("تأكيد هذه المدينة"), 13);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setCity(MainActivity.this, suggested);
                Scheduler.scheduleAll(MainActivity.this);
                history.clear(); show("home", false);
            }
        });
        Button ipBtn = Ui.button(this, Lang.s("تحديد مدينتي تلقائيًا من الإنترنت"), 13);
        ipBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                toast(Lang.s("جارٍ تحديد المدينة من الإنترنت..."));
                io.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            final Api.IpCity r = Api.ipCity();
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    Prefs.setCity(MainActivity.this, r.city);
                                    Prefs.setCitySource(MainActivity.this,
                                            Lang.s("تم تحديد المدينة من الإنترنت: ") + r.city.label()
                                                    + Lang.s(" (المصدر: ") + r.source + ")");
                                    Scheduler.scheduleAll(MainActivity.this);
                                    history.clear(); show("home", false);
                                }
                            });
                        } catch (Exception e) {
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    toast(Lang.s("تعذّر التحديد من الإنترنت؛ أكّد المدينة المقترحة أو اختر يدويًا"));
                                }
                            });
                        }
                    }
                });
            }
        });
        content.addView(ipBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 42), Ui.dp(this, 4)));
        Button manual = Ui.button(this, Lang.s("اختيار مدينة أخرى يدويًا"), 13);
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
        if (phoneMode) heroRow.setOrientation(LinearLayout.VERTICAL);
        heroRow.setGravity(phoneMode ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        heroRow.addView(Ui.logo(this, phoneMode ? 92 : 120));
        LinearLayout heroText = Ui.column(this);
        if (phoneMode) heroText.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4), 0);
        else heroText.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 20), 0);
        heroText.addView(Ui.text(this, Lang.t(this, "next_prayer") + ": " + Lang.s(Prayer.NAMES[nextIdx]) + "  " + Prayer.format(times[nextIdx]), phoneMode ? 16 : 18, Ui.GOLD, true));
        heroText.addView(Ui.text(this, Lang.s("بعد ") + countdown(when[0].getTimeInMillis() - System.currentTimeMillis())
                + "  •  " + city.label() + " - " + Lang.s(Prayer.METHODS[Prefs.method(this)]), phoneMode ? 13 : 15, Ui.TEXT, false));
        heroRow.addView(heroText, stackLp(0));
        hero.addView(heroRow);
        content.addView(hero, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        GridLayout g = grid(6);
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            Button b = cardButton(Lang.s(Prayer.NAMES[i]), Prayer.format(times[i]), new View.OnClickListener() {
                @Override public void onClick(View v) { show("prayer", true); }
            });
            if (i == nextIdx) Ui.accent(b);
            addToGrid(g, b, 52);
        }
        content.addView(g);

        String[] verse = Scheduler.verseForToday();
        LinearLayout versePanel = Ui.panel(this, false);
        ornament2(versePanel);
        centerInBox(versePanel, phoneMode ? 104 : 112);
        versePanel.addView(centeredLine(Ui.text(this, Lang.s("آية اليوم"), phoneMode ? 15 : 17, Ui.GOLD, true)));
        TextView verseText = Ui.text(this, verse[0], phoneMode ? 16 : 17, Ui.TEXT, false);
        Fonts.applyQuran(verseText);
        versePanel.addView(centeredLine(verseText));
        versePanel.addView(centeredLine(muted(Lang.s(verse[1]))));
        content.addView(versePanel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));

        Ramadan.Info rInfo = Ramadan.info(this);
        Button ramadanCard = cardButton(Lang.s("العد التنازلي لرمضان"),
                rInfo.inRamadan ? Lang.s("رمضان مبارك - تقبّل الله منا ومنكم")
                        : Lang.s("بقي ") + rInfo.daysToStart() + Lang.s(" يومًا - ") + Ramadan.dateLabel(rInfo),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { show("ramadan", true); }
                });
        Ui.accent(ramadanCard);
        content.addView(ramadanCard, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 44), Ui.dp(this, 4)));

        // v1.10.6: prominent home entry to the QR screen (Ali could
        // not find it buried in Settings).
        Button qrCard = cardButton(Lang.s("التحكم والتحميل بالهاتف (باركود)"),
                Lang.s("امسح الباركود بهاتفك لتحميل التطبيق أو التحكم بالرسيفر"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { show("phone", true); }
                });
        Ui.accent(qrCard);
        content.addView(qrCard, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 56 : 48), Ui.dp(this, 4)));
        content.addView(heading(Lang.s("تصفح سريع")));
        GridLayout quick = grid(6);
        String[][] q = {{Lang.s("سور القرآن"), "surahs"}, {Lang.s("القرّاء والتلاوات"), "reciters"}, {Lang.s("بحث موحّد"), "search"}, {Lang.s("الأذكار والأدعية"), "adhkar"}, {Lang.s("مواقيت الصلاة"), "prayer"}, {Lang.s("بث مباشر"), "live"}};
        for (final String[] item : q) {
            addToGrid(quick, cardButton(item[0], "", new View.OnClickListener() {
                @Override public void onClick(View v) { show(item[1], true); }
            }), 46);
        }
        content.addView(quick);

        String[] recent = Prefs.recent(this);
        if (recent.length > 0) {
            content.addView(heading(Lang.s("آخر ما استمعت إليه")));
            for (String entry : recent) {
                String[] p = entry.split("\\|", -1);
                if (p.length < 3) continue;
                final String code = p[0];
                final int surahNum;
                try { surahNum = Integer.parseInt(p[1]); } catch (Exception e) { continue; }
                Button b = cardButton(Lang.s("سورة ") + Lang.surahName(surahNum), p[2], new View.OnClickListener() {
                    @Override public void onClick(View v) { playByCode(code, surahNum); }
                });
                content.addView(b, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
            }
        }
        java.util.Set<String> favs = Prefs.favorites(this);
        if (!favs.isEmpty()) {
            content.addView(heading(Lang.s("المفضلة")));
            for (final String key : favs) {
                if (key.startsWith("surah:")) {
                    final int n = Integer.parseInt(key.substring(6));
                    content.addView(cardButton(Lang.s("سورة ") + Lang.surahName(n), Lang.s("قراءة"), new View.OnClickListener() {
                        @Override public void onClick(View v) { selectedSurah = n; show("reading", true); }
                    }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
                } else if (key.startsWith("audio:")) {
                    String[] p = key.split(":");
                    if (p.length < 3) continue;
                    final String code = p[1];
                    final int n = Integer.parseInt(p[2]);
                    content.addView(cardButton(Lang.s("سورة ") + Lang.surahName(n), Lang.s("تلاوة مفضلة"), new View.OnClickListener() {
                        @Override public void onClick(View v) { playByCode(code, n); }
                    }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
                }
            }
        }
    }

    private void playByCode(final String code, final int surahNum) {
        loadRecitations(new Runnable() {
            @Override public void run() {
                Api.Recitation r = findRecitation(code);
                if (r == null) { toast(recitationsError != null ? recitationsError : Lang.s("لم يتم العثور على التلاوة")); return; }
                playWithResume(r, surahNum);
            }
        });
        if (recitations == null) toast(Lang.s("جارٍ تحميل التلاوات..."));
    }

    // ---------- surahs / reading ----------
    private void screenSurahs() {
        content.addView(heading(Lang.t(this, "surahs_title")));
        content.addView(muted(Lang.t(this, "choose_surah")));
        GridLayout g = grid(8);
        java.util.List<View> items = new ArrayList<>();
        for (int i = 1; i <= 114; i++) {
            final int n = i;
            items.add(surahCardButton(n + ". " + Lang.surahName(n),
                    Data.AYAH_COUNTS[n - 1] + Lang.s(" آية - ") + Data.revelationName(n),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { selectedSurah = n; show("reading", true); }
                    }));
        }
        addGridItems(g, items, 50);
        content.addView(g);
    }

    private void setReadingFullscreen(boolean on) {
        readingFullscreen = on;
        try {
            if (shellHeader != null) shellHeader.setVisibility(on ? View.GONE : View.VISIBLE);
            if (shellNavView != null) shellNavView.setVisibility(on ? View.GONE : View.VISIBLE);
        } catch (Throwable ignored) {}
    }

    private static String arabicDigits(int n) {
        String digits = "٠١٢٣٤٥٦٧٨٩";
        String s = String.valueOf(n);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) sb.append(digits.charAt(s.charAt(i) - '0'));
        return sb.toString();
    }


    /** Translation fetch capped at 3 seconds on its own thread:
     *  a slow translation endpoint must never hold the surah's
     *  written text or tracking hostage (v1.10.29). */
    private java.util.List<String> fetchTranslationCapped(
            final int surah, final int trId) {
        final java.util.List<String>[] box = new java.util.List[1];
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try { box[0] = Api.surahTranslation(
                        MainActivity.this, surah, trId); }
                catch (Throwable ignored) {}
            }
        });
        t.setDaemon(true);
        t.start();
        try { t.join(3000); } catch (Throwable ignored) {}
        return box[0];
    }

    private void screenReading(final int surah) {
        // v1.10.16 reading fix (Ali): the whole surah used to be
        // one giant non-focusable TextView — the remote could not
        // scroll it reliably, tashkeel clipped (font padding off,
        // tight spacing), translation broke the Arabic flow, and
        // there was no font-size or fullscreen control. Now ayahs
        // are focusable blocks (D-pad moves block to block and the
        // page scrolls with focus), comfortable line spacing with
        // font padding, gold Arabic-Indic ayah numbers, translation
        // in its own smaller block, saved font size, and a true
        // fullscreen reading mode (Back exits it first).
        readingBlocks.clear();
        final TextView headingView = heading(Lang.s("سورة ") + Lang.surahName(surah));
        content.addView(headingView);
        final TextView subView = muted(Data.AYAH_COUNTS[surah - 1] + Lang.s(" آية - ")
                + Data.revelationName(surah) + Lang.s(" - النص من Quran.com"));
        content.addView(subView);
        if (readingFullscreen) { headingView.setVisibility(View.GONE); subView.setVisibility(View.GONE); }
        LinearLayout row = Ui.row(this);
        Button listen = Ui.button(this, Lang.s("استماع"), 12);
        listen.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Api.Recitation last = Api.Recitation.parse(Prefs.lastRecitation(MainActivity.this));
                if (last != null && (last.surahs.isEmpty() || last.surahs.contains(surah))) {
                    playWithResume(last, surah);
                } else {
                    toast(Lang.s("اختر قارئًا أولًا"));
                    show("reciters", true);
                }
            }
        });
        final String favKey = "surah:" + surah;
        final Button fav = Ui.playerButton(this, Prefs.isFavorite(this, favKey) ? Lang.s("إزالة من المفضلة") : Lang.s("إضافة إلى المفضلة"), 12);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean added = Prefs.toggleFavorite(MainActivity.this, favKey);
                fav.setText(added ? Lang.s("إزالة من المفضلة") : Lang.s("إضافة إلى المفضلة"));
            }
        });
        Button choose = Ui.button(this, Lang.s("اختيار قارئ"), 12);
        choose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("reciters", true); }
        });
        final int[] fontSp = {Prefs.readingFontSp(this) > 0
                ? Prefs.readingFontSp(this) : (phoneMode ? 20 : 22)};
        Button fontMinus = Ui.button(this, Lang.s("خط -"), 12);
        Button fontPlus = Ui.button(this, Lang.s("خط +"), 12);
        View.OnClickListener fontClick = new View.OnClickListener() {
            @Override public void onClick(View v) {
                fontSp[0] = Math.max(16, Math.min(34,
                        fontSp[0] + (v.getTag() != null ? 2 : -2)));
                Prefs.setReadingFontSp(MainActivity.this, fontSp[0]);
                for (TextView b : readingBlocks)
                    b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, fontSp[0] * 1.12f);
            }
        };
        fontPlus.setTag("plus");
        fontMinus.setOnClickListener(fontClick);
        fontPlus.setOnClickListener(fontClick);
        final Button fsBtn = Ui.playerButton(this, Lang.s("ملء الشاشة"), 12);
        fsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !readingFullscreen;
                setReadingFullscreen(now);
                headingView.setVisibility(now ? View.GONE : View.VISIBLE);
                subView.setVisibility(now ? View.GONE : View.VISIBLE);
                fsBtn.setText(now ? Lang.s("خروج من ملء الشاشة") : Lang.s("ملء الشاشة"));
            }
        });
        if (readingFullscreen) fsBtn.setText(Lang.s("خروج من ملء الشاشة"));
        // v1.10.43 (Ali: this is the mujawwad Qur'an page, take
        // the ayat from it): SurahQuran's terms forbid copying
        // large sections of the site into another app and
        // automated bulk scraping, but welcome links. So this
        // button opens that surah's own coloured tajweed
        // mushaf page on the site itself; nothing is copied
        // into the app. Embedding its ayat/colour spans
        // needs the site's written permission (contact page).
        Button mujawwad = Ui.button(this, Lang.s("المصحف المجوّد"), 12);
        mujawwad.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openUrl("https://surahquran.com/mushaf-tajweed-"
                        + surah + ".html");
            }
        });
        Button[] ctrls = {listen, choose, fav, fontMinus, fontPlus, fsBtn, mujawwad};
        if (phoneMode) {
            LinearLayout row2 = Ui.row(this);
            for (int i = 0; i < ctrls.length; i++)
                (i < 3 ? row : row2).addView(ctrls[i], Ui.weightLp(1, Ui.dp(this, 3)));
            content.addView(row);
            content.addView(row2);
        } else {
            for (Button b : ctrls) {
                b.setMinHeight(Ui.dp(this, 30));
                b.setMinimumHeight(Ui.dp(this, 30));
                b.setSingleLine(true);
                row.addView(b, Ui.weightLp(1, Ui.dp(this, 3)));
            }
            content.addView(row);
        }

        final LinearLayout holder = Ui.column(this);
        final TextView loading = Ui.text(this, Lang.s("جارٍ تحميل نص السورة..."),
                phoneMode ? 17 : 18, Ui.TEXT, false);
        Fonts.applyQuran(loading);
        loading.setGravity(Gravity.CENTER);
        holder.addView(loading);
        content.addView(holder);
        // v1.10.29: text is bundled in the APK. v1.10.30: load
        // it on its OWN thread, never on the tracking pool —
        // both tracking threads can be busy for a long time
        // (timing fetches), and the reading page then never
        // appeared for Ali. Bundled text is instant; the page
        // must show immediately whatever tracking is doing.
        Thread readingThread = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    // v1.10.35: displayed text is ALWAYS the
                    // plain Uthmani text; tajweed markup only
                    // supplies colours mapped onto it.
                    List<String> verses = Api.surahText(
                            MainActivity.this, surah);
                    List<String> tajweedVerses = null;
                    if (Prefs.tajweedOn(MainActivity.this)) {
                        try {
                            tajweedVerses = Api.surahTajweedText(
                                    MainActivity.this, surah);
                        } catch (Exception ignored) { tajweedVerses = null; }
                    }
                    final List<String> fVerses = verses;
                    final List<String> fTajweed = tajweedVerses;
                    java.util.List<String> trans = null;
                    int trId = Lang.translationId(MainActivity.this);
                    if (trId > 0) trans = fetchTranslationCapped(surah, trId);
                    final java.util.List<String> fTrans = trans;
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (!"reading".equals(currentScreen) || selectedSurah != surah) return;
                            holder.removeAllViews();
                            readingBlocks.clear();
                            int perBlock = phoneMode ? 3 : 5;
                            for (int from = 0; from < fVerses.size(); from += perBlock) {
                                int to = Math.min(fVerses.size(), from + perBlock);
                                android.text.SpannableStringBuilder sb =
                                        new android.text.SpannableStringBuilder();
                                for (int i = from; i < to; i++) {
                                    if (fTajweed != null && i < fTajweed.size())
                                        Tajweed.appendPlain(sb,
                                                fVerses.get(i).trim(),
                                                fTajweed.get(i).trim());
                                    else sb.append(fVerses.get(i).trim());
                                    sb.append(" ");
                                    int markStart = sb.length();
                                    sb.append("﴿").append(arabicDigits(i + 1)).append("﴾");
                                    sb.setSpan(new android.text.style.ForegroundColorSpan(Ui.GOLD),
                                            markStart, sb.length(),
                                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                                    sb.setSpan(new android.text.style.RelativeSizeSpan(0.85f),
                                            markStart, sb.length(),
                                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                                    if (i < to - 1) sb.append("  ");
                                }
                                TextView block = Ui.text(MainActivity.this, "",
                                        fontSp[0], fTajweed != null ? Ui.TEXT
                                                : Color.WHITE, false);
                                Fonts.applyQuran(block);
                                block.setText(sb);
                                block.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                                block.setTextDirection(View.TEXT_DIRECTION_RTL);
                                block.setGravity(Gravity.RIGHT);
                                block.setIncludeFontPadding(true);
                                block.setLineSpacing(Ui.dp(MainActivity.this, 4), 1.45f);
                                block.setBackgroundResource(R.drawable.panel_bg);
                                block.setPadding(Ui.dp(MainActivity.this, phoneMode ? 14 : 20),
                                        Ui.dp(MainActivity.this, 10),
                                        Ui.dp(MainActivity.this, phoneMode ? 14 : 20),
                                        Ui.dp(MainActivity.this, 10));
                                if (!phoneMode) {
                                    block.setFocusable(true);
                                    block.setFocusableInTouchMode(false);
                                    block.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                                        @Override public void onFocusChange(View v, boolean has) {
                                            v.setBackgroundResource(has
                                                    ? R.drawable.hero_bg : R.drawable.panel_bg);
                                        }
                                    });
                                }
                                readingBlocks.add(block);
                                holder.addView(block, Ui.lp(
                                        LinearLayout.LayoutParams.MATCH_PARENT,
                                        LinearLayout.LayoutParams.WRAP_CONTENT,
                                        Ui.dp(MainActivity.this, 4)));
                                if (fTrans != null) {
                                    StringBuilder tb = new StringBuilder();
                                    for (int i = from; i < to && i < fTrans.size(); i++) {
                                        if (tb.length() > 0) tb.append("\n");
                                        tb.append(i + 1).append(". ").append(fTrans.get(i));
                                    }
                                    if (tb.length() > 0) {
                                        TextView tr = Ui.text(MainActivity.this, tb.toString(),
                                                phoneMode ? 13 : 12, Ui.MUTED, false);
                                        tr.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                                        tr.setGravity(Gravity.LEFT);
                                        tr.setLineSpacing(0, 1.25f);
                                        tr.setPadding(Ui.dp(MainActivity.this, 14),
                                                Ui.dp(MainActivity.this, 2),
                                                Ui.dp(MainActivity.this, 14),
                                                Ui.dp(MainActivity.this, 6));
                                        holder.addView(tr);
                                    }
                                }
                            }
                        }
                    });
                } catch (Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            loading.setText(Lang.s("تعذّر تحميل نص السورة. تحقق من اتصال الإنترنت ثم ارجع وحاول مرة أخرى."));
                        }
                    });
                }
            }
        });
        readingThread.setDaemon(true);
        readingThread.start();
    }

    // ---------- reciters / player ----------
    private void screenReciters(final String filter) {
        content.addView(heading(Lang.t(this, "reciters_title")));
        content.addView(muted(Lang.s("القرّاء من السبيل وسورة قرآن، وكل قراءات السبيل ورواياته تلاوات مستقلة - ابحث باسم القارئ أو الرواية")));
        final EditText search = searchBox(Lang.t(this, "search_reciter"));
        search.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, Lang.s("بحث"), 13);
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
        gridGen++;
        holder.removeAllViews();
        if (recitations == null) {
            holder.addView(body(recitationsError != null ? recitationsError : Lang.s("جارٍ تحميل قائمة القرّاء...")));
            if (recitationsError != null) {
                Button retry = Ui.button(this, Lang.s("إعادة المحاولة"), 13);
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
        java.util.List<View> items = new ArrayList<>();
        for (final Api.Recitation r : recitations) {
            if (!q.isEmpty() && !Api.normalize(r.searchText()).contains(q)) continue;
            shown++;
            items.add(cardButton(r.reciterName, r.subLabel(), new View.OnClickListener() {
                @Override public void onClick(View v) { selectedRecitation = r; show("reciterSurahs", true); }
            }));
        }
        addGridItems(g, items, 54);
        holder.addView(muted(Lang.t(this, "results") + ": " + shown + " / " + recitations.size()), 0);
        holder.addView(g);
    }

    private void screenReciterSurahs(final Api.Recitation r) {
        if (r == null) { show("reciters", false); return; }
        content.addView(heading(r.reciterName));
        content.addView(muted(r.subLabel()));
        if (!r.detailLoaded) {
            // Surahs/audio are read from the reciter's own page on
            // Assabile and/or SurahQuran (Ali's two sources only).
            content.addView(body(Lang.s("جارٍ جلب سور القارئ من مصدره...")));
            io.execute(new Runnable() {
                @Override public void run() {
                    try { Api.loadRecitationDetail(r); } catch (Throwable ignored) {}
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if ("reciterSurahs".equals(currentScreen)
                                    && selectedRecitation == r)
                                show("reciterSurahs", false);
                        }
                    });
                }
            });
            return;
        }
        if (r.surahs.isEmpty()) {
            content.addView(body(Lang.s("تعذّر جلب سور هذا القارئ من مصدره. تحقق من الإنترنت ثم ارجع وحاول مرة أخرى.")));
            return;
        }
        GridLayout g = grid(8);
        java.util.List<View> items = new ArrayList<>();
        for (final Integer n : r.surahs) {
            items.add(surahCardButton(n + ". " + Lang.surahName(n),
                    Data.AYAH_COUNTS[n - 1] + Lang.s(" آية"), new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            playWithResume(r, n);
                        }
                    }));
        }
        addGridItems(g, items, 50);
        content.addView(g);
    }

    /** Play with resume prompt if a saved position exists (v1.8). */
    private void playWithResume(final Api.Recitation r, final int surahNum) {
        selectedRecitation = r; selectedSurah = surahNum;
        if (!r.detailLoaded) {
            // Audio links live on the reciter's source page(s);
            // fetch them first, then play (failover between the
            // two sources happens inside Player).
            show("player", true);
            io.execute(new Runnable() {
                @Override public void run() {
                    try { Api.loadRecitationDetail(r); } catch (Throwable ignored) {}
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (selectedRecitation != r || selectedSurah != surahNum) return;
                            if (r.detailLoaded) playWithResume(r, surahNum);
                            else Player.play(MainActivity.this, r, surahNum);
                        }
                    });
                }
            });
            return;
        }
        Player.savePosition(this);
        final int saved = Prefs.resumePosition(this, r.code, surahNum);
        boolean samePlaying = Player.recitation() != null
                && r.code.equals(Player.recitation().code) && Player.surah() == surahNum
                && (Player.isPlaying() || Player.isPreparing());
        if (saved > 30000 && !samePlaying) {
            new AlertDialog.Builder(this)
                    .setTitle(Lang.t(this, "resume_title") + " - " + fmtTime(saved))
                    .setMessage(Lang.t(this, "resume_q") + "\n"
                            + Lang.surahName(surahNum) + " - " + r.reciterName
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
        if (r == null) { content.addView(body(Lang.s("اختر قارئًا وسورة للاستماع"))); return; }
        // Ornate player panel (v1.8): reciter on top, glowing light
        // progress toward the mushaf, current ayah at the bottom.
        FrameLayout panelFrame = new FrameLayout(this);
        playerPanelFrame = panelFrame;
        panelFrame.setBackgroundResource(R.drawable.hero_bg);
        LinearLayout panel = Ui.column(this);
        if (phoneMode) panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 8));
        else panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 5));
        // v1.10.15 (Ali, receiver photo): controls small at the top,
        // ayah/tracking box as large as possible below, everything
        // on one page with no scrolling down for tracking.
        TextView reciterTop = Ui.text(this, phoneMode
                ? r.reciterName + "  •  " + r.subLabel()
                : r.reciterName + "  •  " + r.subLabel() + "  •  "
                        + Lang.s("سورة ") + Lang.surahName(surah),
                phoneMode ? 14 : 13, Ui.GOLD, true);
        reciterTop.setGravity(Gravity.CENTER);
        reciterTop.setSingleLine(true);
        reciterTop.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // v1.10.41 (Ali's device photo): the reciter line sat
        // ON the panel's top ornament band and the writing
        // tangled with it. Clear space above it puts the
        // name below the band, fully readable.
        LinearLayout.LayoutParams recLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        recLp.setMargins(Ui.dp(this, 24), Ui.dp(this, phoneMode ? 8 : 13),
                Ui.dp(this, 24), Ui.dp(this, 2));
        panel.addView(reciterTop, recLp);
        if (phoneMode) {
            TextView surahTop = Ui.text(this, Lang.s("سورة ") + Lang.surahName(surah), 17, Ui.TEXT, true);
            surahTop.setGravity(Gravity.CENTER);
            surahTop.setSingleLine(true);
            panel.addView(surahTop);
        }

        lightProgress = new LightProgressView(this);
        lightProgress.setListener(new LightProgressView.Listener() {
            @Override public void onSeekFraction(float f) {
                if (Player.duration() > 0) Player.seekTo((int) (f * Player.duration()));
                lastTrackIndex = -2; shownAyah = -1; shownWord = -1;
            }
            @Override public void onTogglePlay() { Player.savePosition(MainActivity.this); Player.toggle(); }
        });
        panel.addView(lightProgress, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 40 : 20)));
        timeLabel = muted("0:00 / 0:00");
        timeLabel.setGravity(Gravity.CENTER);
        timeLabel.setSingleLine(true);
        panel.addView(timeLabel);

        LinearLayout row = Ui.row(this);
        // v1.10.41 (Ali: the tajweed button drops below the
        // row): LinearLayout aligns children by text baseline
        // by default, so the two-line tajweed button was
        // pushed down out of line. Baseline alignment off =
        // every rectangle on the same line, same height.
        row.setBaselineAligned(false);
        Button prev = Ui.playerButton(this, Lang.t(this, "prev_surah"), phoneMode ? 12 : 10);
        prev.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.previous(MainActivity.this); } });
        playButton = Ui.playerButton(this, Player.isPreparing() ? Lang.t(this, "loading") : (Player.isPlaying() ? Lang.t(this, "pause") : Lang.t(this, "play")), phoneMode ? 14 : 11);
        playButton.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.toggle(); } });
        Button next = Ui.playerButton(this, Lang.t(this, "next_surah"), phoneMode ? 12 : 10);
        next.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.next(MainActivity.this); } });
        final String favKey = "audio:" + r.code + ":" + surah;
        final Button fav = Ui.playerButton(this, Prefs.isFavorite(this, favKey) ? Lang.s("المفضلة") + " ★" : Lang.s("المفضلة") + " ☆", phoneMode ? 12 : 10);
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean added = Prefs.toggleFavorite(MainActivity.this, favKey);
                fav.setText(added ? Lang.s("المفضلة") + " ★" : Lang.s("المفضلة") + " ☆");
            }
        });
        Button read = Ui.playerButton(this, Lang.t(this, "read_surah"), phoneMode ? 12 : 10);
        read.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectedSurah = Player.surah() > 0 ? Player.surah() : selectedSurah; show("reading", true); }
        });
        row.addView(prev, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(playButton, Ui.weightLp(1, Ui.dp(this, 3)));
        row.addView(next, Ui.weightLp(1, Ui.dp(this, 3)));
        if (phoneMode) {
            LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            prLp.setMargins(Ui.dp(this, 5), Ui.dp(this, 2),
                    Ui.dp(this, 5), Ui.dp(this, 2));
            row.setLayoutParams(prLp);
            panel.addView(row);
            LinearLayout row2 = Ui.row(this);
            row2.setBaselineAligned(false);
            row2.addView(read, Ui.weightLp(1, Ui.dp(this, 3)));
            row2.addView(fav, Ui.weightLp(1, Ui.dp(this, 3)));
            LinearLayout.LayoutParams pr2Lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            pr2Lp.setMargins(Ui.dp(this, 5), Ui.dp(this, 2),
                    Ui.dp(this, 5), Ui.dp(this, 2));
            row2.setLayoutParams(pr2Lp);
            panel.addView(row2);
        } else {
            row.addView(read, Ui.weightLp(1, Ui.dp(this, 2)));
            // fav joins the single compact TV row below
        }

        LinearLayout row2 = Ui.row(this);
        row2.setBaselineAligned(false);
        final Button fsBtn = Ui.playerButton(this, Lang.s("ملء الشاشة") + ": "
                + (Prefs.playerFullscreenOn(this) ? Lang.s("مفعّل") : Lang.s("معطّل")), phoneMode ? 12 : 10);
        fsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !Prefs.playerFullscreenOn(MainActivity.this);
                Prefs.setBool(MainActivity.this, "player_fullscreen_on", now);
                fsBtn.setText(Lang.s("ملء الشاشة") + ": "
                        + (now ? Lang.s("مفعّل") : Lang.s("معطّل")));
                if (now) enterPlayerFullscreen();
            }
        });
        // v1.10.38 (Ali): a saved show/hide option for the
        // tajweed colours in the player itself (same option as
        // Settings): on = letter colours + the tiny legend at
        // the bottom of the tracking rectangle; off = all text
        // plain white and the legend gone. Tracking and the
        // yellow highlight are untouched either way.
        // v1.10.39 (Ali asked where the show/hide tajweed
        // colours option is): it lives HERE, in the player
        // control row above the ayah box — now wider and on
        // two clear lines so it cannot be missed, reachable
        // by remote left/right like every other control.
        // v1.10.41: one line like every other rectangle
        // ("ألوان التجويد: مفعّل"), never two lines dropping
        // below the row or taller than its neighbours.
        final Button tajweedBtn = Ui.playerButton(this,
                Lang.s("ألوان التجويد") + ": "
                        + (Prefs.tajweedOn(this) ? Lang.s("مفعّل") : Lang.s("معطّل")),
                phoneMode ? 12 : 9.5f);
        tajweedBtn.setSingleLine(true);
        tajweedBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tajweedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setBool(MainActivity.this, "tajweed_on",
                        !Prefs.tajweedOn(MainActivity.this));
                shownAyah = -1; // re-render ayah + legend at once
                show("player", false);
            }
        });
        // v1.10.40 (Ali): the rectangles are consistent —
        // every control rectangle the same colour, shape,
        // width and height, and the row starts exactly where
        // the ayah rectangle starts and ends exactly where
        // it ends (same side inset, button margins folded
        // in). The ayah rectangle itself is smaller now.
        final int rectInset = Ui.dp(this, phoneMode ? 8 : 36);
        if (phoneMode) {
            row2.addView(fsBtn, Ui.weightLp(1, Ui.dp(this, 3)));
            row2.addView(tajweedBtn, Ui.weightLp(1, Ui.dp(this, 3)));
            LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            r1Lp.setMargins(rectInset - Ui.dp(this, 3), Ui.dp(this, 2),
                    rectInset - Ui.dp(this, 3), Ui.dp(this, 2));
            row.setLayoutParams(r1Lp);
            LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            r2Lp.setMargins(rectInset - Ui.dp(this, 3), Ui.dp(this, 2),
                    rectInset - Ui.dp(this, 3), Ui.dp(this, 2));
            row2.setLayoutParams(r2Lp);
            panel.addView(row2);
        } else {
            // One small compact control row at the top on TV:
            // prev / play / next / read / fullscreen /
            // tajweed colours / fav — all equal rectangles.
            row.addView(fsBtn, Ui.weightLp(1, Ui.dp(this, 2)));
            row.addView(tajweedBtn, Ui.weightLp(1, Ui.dp(this, 2)));
            row.addView(fav, Ui.weightLp(1, Ui.dp(this, 2)));
            Button[] tvBtns = {prev, playButton, next, read, fsBtn, tajweedBtn, fav};
            for (Button b : tvBtns) {
                b.setMinHeight(Ui.dp(this, 40));
                b.setMinimumHeight(Ui.dp(this, 40));
                LinearLayout.LayoutParams blp = Ui.weightLp(1, Ui.dp(this, 2));
                blp.height = Ui.dp(this, 40);
                b.setLayoutParams(blp);
                b.setPadding(Ui.dp(this, 2), Ui.dp(this, 1), Ui.dp(this, 2), Ui.dp(this, 1));
                b.setSingleLine(true);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(rectInset - Ui.dp(this, 2), Ui.dp(this, 2),
                    rectInset - Ui.dp(this, 2), Ui.dp(this, 2));
            row.setLayoutParams(rowLp);
            panel.addView(row);
            // v1.10.27: explicit focus chain inside the player —
            // left/right walk the row, up goes to the seek line,
            // down stays; focus can never escape to the menu.
            for (int i = 0; i < tvBtns.length; i++) {
                if (tvBtns[i].getId() == View.NO_ID)
                    tvBtns[i].setId(View.generateViewId());
            }
            if (lightProgress.getId() == View.NO_ID)
                lightProgress.setId(View.generateViewId());
            for (int i = 0; i < tvBtns.length; i++) {
                Button b = tvBtns[i];
                b.setNextFocusUpId(lightProgress.getId());
                b.setNextFocusDownId(b.getId());
                int li = Lang.rtl(this) ? Math.min(tvBtns.length - 1, i + 1)
                        : Math.max(0, i - 1);
                int ri = Lang.rtl(this) ? Math.max(0, i - 1)
                        : Math.min(tvBtns.length - 1, i + 1);
                b.setNextFocusLeftId(tvBtns[li].getId());
                b.setNextFocusRightId(tvBtns[ri].getId());
            }
            // v1.10.45 (Ali): UP from the seek line reaches the
            // main options row directly, no Back needed.
            Button surahsTab = navButtonFor("surahs");
            lightProgress.setNextFocusUpId(surahsTab != null
                    ? surahsTab.getId() : lightProgress.getId());
            lightProgress.setNextFocusDownId(playButton.getId());
        }
        if (phoneMode) {
            Button[] phBtns = {prev, playButton, next, read, fav, fsBtn, tajweedBtn};
            for (Button b : phBtns) {
                LinearLayout.LayoutParams blp =
                        (LinearLayout.LayoutParams) b.getLayoutParams();
                if (blp != null) {
                    blp.height = Ui.dp(this, 48);
                    b.setLayoutParams(blp);
                }
                b.setSingleLine(true);
                b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
        }
        // v1.10.16 (Ali, receiver photo): no retry button and no
        // technical error text in the player UI (log only); the
        // freed height goes to the ayah/tracking box below.
        // v1.10.16: visible fetching status while audio attempts
        // (CDN/resolve/download/original, 12s watchdog each) run.
        // v1.10.39 one fixed page: both status lines reserve
        // their height (INVISIBLE, never GONE) and stay on
        // one line, so the shape never jumps or grows past
        // the screen when a status appears/disappears.
        audioStatus = Ui.text(this, Player.statusText(), phoneMode ? 14 : 12, Ui.GOLD, true);
        audioStatus.setGravity(Gravity.CENTER);
        audioStatus.setSingleLine(true);
        audioStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        audioStatus.setVisibility(Player.isPreparing() ? View.VISIBLE : View.INVISIBLE);
        panel.addView(audioStatus, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 18 : 15)));
        trackStatus = muted(Lang.s("جارٍ تحميل نص السورة..."));
        trackStatus.setGravity(Gravity.CENTER);
        trackStatus.setSingleLine(true);
        trackStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        trackStatus.setVisibility(View.INVISIBLE);
        panel.addView(trackStatus, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 18 : 15)));
        // v1.10.38 (Ali: restore the old design — why did you
        // change the whole shape?): the ayah box is back to
        // the old design as in his photo before the v1.10.36/
        // 37 shape changes — ornate panel with the corner
        // mandala circles and zigzag bands (shape-2 frame),
        // surah/ayah name and writing in their old places.
        // Only his explicit requests stay: letter-only
        // tajweed colours, the tiny colour+name legend inside
        // the bottom of the tracking rectangle, lit player
        // buttons, and the faster audio start.
        LinearLayout ayahCol = Ui.panel(this, false);
        ornament2(ayahCol);
        trackAyahLabel = Ui.text(this, Lang.t(this, "current_ayah"), phoneMode ? 13 : 11, Ui.GOLD, true);
        trackAyahLabel.setGravity(Gravity.CENTER);
        ayahCol.addView(trackAyahLabel);
        trackScroll = new ScrollView(this);
        trackScroll.setFocusable(false);
        // v1.10.41 (Ali's device photo): a short ayah sat at
        // the very top of a tall box with a vast empty space
        // under it. The writing now sits in the middle of
        // its area, so the rectangle looks balanced whatever
        // the ayah length; long ayahs still shrink to fit.
        trackScroll.setFillViewport(true);
        trackText = Ui.text(this, "", phoneMode ? 19 : 18,
                Prefs.tajweedOn(this) ? Ui.TEXT : Color.WHITE, false);
        Fonts.applyQuran(trackText);
        trackText.setGravity(Gravity.CENTER);
        trackText.setLineSpacing(0, 1.12f); // v1.10.44: yellow hugs the word, not a tall square
        trackText.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        trackScroll.addView(trackText, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        ayahCol.addView(trackScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        translationText = Ui.text(this, "", phoneMode ? 13 : 11, Ui.MUTED, false);
        translationText.setGravity(Gravity.CENTER);
        translationText.setMaxLines(2);
        translationText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        translationText.setVisibility(Lang.translationId(this) > 0 ? View.VISIBLE : View.GONE);
        ayahCol.addView(translationText, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 36 : 30)));
        // v1.10.37 (Ali): colour + name only, very small,
        // inside the tracking rectangle at its bottom; the
        // ayah scroll area above keeps its own space, so it
        // neither affects nor overlaps the ayat.
        if (Prefs.tajweedOn(this))
            ayahCol.addView(tajweedLegendTiny(),
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT));
        {
            // v1.10.40 (Ali): smaller ayah rectangle — inset
            // from both sides (the control row above starts
            // and ends with it) and capped in height, with
            // the leftover page height as quiet space below.
            // Long ayahs still shrink their type to fit
            // inside it; the page never scrolls.
            // v1.10.41: the old cap mixed pixels with dp
            // (52% of heightPixels compared against 300dp),
            // so on Ali's receiver the box came out far
            // taller than the preview promised. Height is
            // now a true share of the screen height in dp,
            // and the leftover page height is split evenly
            // above and below the rectangle instead of one
            // dead band under it.
            float density = getResources().getDisplayMetrics().density;
            float screenHdp = getResources().getDisplayMetrics().heightPixels
                    / Math.max(0.5f, density);
            int ayahHdp = phoneMode
                    ? Math.round(Math.min(340f, Math.max(230f, screenHdp * 0.42f)))
                    : Math.round(Math.min(220f, Math.max(150f, screenHdp * 0.40f)));
            View spacerTop = new View(this);
            panel.addView(spacerTop, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
            LinearLayout.LayoutParams afLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, ayahHdp));
            afLp.setMargins(rectInset, Ui.dp(this, 4),
                    rectInset, Ui.dp(this, 4));
            panel.addView(ayahCol, afLp);
            // v1.10.44 (Ali's photo: rectangle gone from the
            // bottom, rules not fully shown): the fixed box
            // height was guessed from screen height alone, so
            // on receivers reporting a high density (few dp of
            // height) the fixed children overflowed the panel
            // and the box bottom + legend were clipped off
            // screen. Now the box is fitted to the MEASURED
            // panel: never taller than the space left after
            // every fixed row, so its bottom border and the
            // whole legend always stay inside the one page.
            final LinearLayout fitPanel = panel;
            final LinearLayout fitBox = ayahCol;
            final int desiredPx = Ui.dp(this, ayahHdp);
            panel.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View v, int l, int t,
                        int r, int b, int ol, int ot, int orr, int ob) {
                    try {
                        if (fitPanel.getHeight() <= 0) return;
                        int used = fitPanel.getPaddingTop()
                                + fitPanel.getPaddingBottom();
                        for (int i = 0; i < fitPanel.getChildCount(); i++) {
                            View ch = fitPanel.getChildAt(i);
                            if (ch == fitBox || ch.getVisibility() == View.GONE)
                                continue;
                            LinearLayout.LayoutParams lp =
                                    (LinearLayout.LayoutParams) ch.getLayoutParams();
                            if (lp != null && lp.weight > 0) continue;
                            used += ch.getHeight() + (lp == null ? 0
                                    : lp.topMargin + lp.bottomMargin);
                        }
                        LinearLayout.LayoutParams blp =
                                (LinearLayout.LayoutParams) fitBox.getLayoutParams();
                        int avail = fitPanel.getHeight() - used
                                - blp.topMargin - blp.bottomMargin;
                        if (avail <= 0) return;
                        int target = Math.min(desiredPx, avail);
                        if (Math.abs(blp.height - target) > 2) {
                            blp.height = target;
                            fitBox.setLayoutParams(blp);
                        }
                    } catch (Throwable ignored) {}
                }
            });
            View spacer = new View(this);
            panel.addView(spacer, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        }
        panelFrame.addView(panel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        panelFrame.addView(new PopupBorderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        {
            // v1.10.39 (Ali: everything on ONE page, never
            // scroll down, this shape fixed on screen and
            // only the ayat/tracking change): the panel is
            // locked to the exact viewport height below the
            // header/nav, on TV and phone alike. The ayah
            // box flexes inside it; nothing can push the
            // page taller than the screen.
            final LinearLayout.LayoutParams pfLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
            pfLp.setMargins(Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2));
            content.addView(panelFrame, pfLp);
            final FrameLayout pf = panelFrame;
            content.post(new Runnable() {
                @Override public void run() {
                    try {
                        if (!"player".equals(currentScreen)
                                || pf != playerPanelFrame
                                || scroll == null || scroll.getHeight() <= 0)
                            return;
                        int h = scroll.getHeight()
                                - content.getPaddingTop()
                                - content.getPaddingBottom()
                                - pfLp.topMargin - pfLp.bottomMargin;
                        if (h > 0 && pfLp.height != h) {
                            pfLp.height = h;
                            pfLp.weight = 0;
                            pf.setLayoutParams(pfLp);
                        }
                        scroll.scrollTo(0, 0);
                    } catch (Throwable ignored) {}
                }
            });
        }
        // v1.10.20 test (Ali found the difference himself): the
        // normal player did not work, but switching away so the
        // mini-player strip shows worked immediately. Same Player
        // singleton in both — the difference is what THIS screen
        // did while audio was still fetching: refreshPlayerScreen
        // loaded tracking (surah words pages + timings +
        // translation over the network) immediately, bypassing
        // the intended 5s deferral, and polled every 150ms. The
        // mini-player never triggers a tracking load (v1.10.13)
        // and only updates on ayah change. So now the normal
        // player behaves exactly like the mini-player while audio
        // fetches: no tracking load and no fast polling until
        // playback is actually playing, then tracking loads.
        // Fullscreen tracking no longer auto-enters on this screen
        // (button only).
        scheduleTrackingWhenPlaying(r, surah);
        startTrackPolling();
        refreshPlayerScreen();
    }
    /** Load ayah tracking only after audio is really playing
     *  (plus a short grace), never while it is still fetching —
     *  the mini-player path that works for Ali loads nothing. */
    private void scheduleTrackingWhenPlaying(final Api.Recitation r,
                                             final int surah) {
        try {
            if (r == null || surah <= 0) return;
            final String key = r.code + "|" + surah;
            boolean loadedOk = key.equals(trackKey) && !trackLoadFailed
                    && trackWords != null && !trackWords.isEmpty();
            if (loadedOk || key.equals(trackingScheduledKey)
                    || trackLoadInFlight)
                return;
            trackingScheduledKey = key;
            try { CrashLog.appendMessage(this, "تشخيص الصوت",
                    "player screen: tracking deferred until playing, surah="
                            + surah); } catch (Throwable ignored) {}
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        if (!key.equals(trackingScheduledKey)) return;
                        if (!"player".equals(currentScreen)
                                || Player.recitation() != r
                                || Player.surah() != surah) {
                            trackingScheduledKey = "";
                            return;
                        }
                        if (!Player.isPlaying()) {
                            // Still fetching/preparing: wait quietly,
                            // exactly like the mini-player.
                            ui.postDelayed(this, 1000);
                            return;
                        }
                        if (trackLoadInFlight) return;
                        // Retry a failed load at most every 20s
                        // while playing (v1.10.27), never in a loop
                        // competing with the audio.
                        long sinceAttempt = System.currentTimeMillis()
                                - trackLoadAttemptMs;
                        if (key.equals(trackKey) && trackLoadFailed
                                && sinceAttempt < 20000) {
                            trackingScheduledKey = "";
                            ui.postDelayed(new Runnable() {
                                @Override public void run() {
                                    scheduleTrackingWhenPlaying(r, surah);
                                }
                            }, 20000 - sinceAttempt);
                            return;
                        }
                        trackingScheduledKey = "";
                        try { CrashLog.appendMessage(MainActivity.this,
                                "تشخيص الصوت",
                                "player screen: audio playing, loading tracking now");
                        } catch (Throwable ignored) {}
                        loadTracking(r, surah);
                    } catch (Throwable ignored) {}
                }
            }, 1000);
        } catch (Throwable ignored) {}
    }

    private void refreshPlayerScreen() {
        if (!"player".equals(currentScreen)) return;
        applyPlaybackUiMode();
        Api.Recitation cr = Player.recitation();
        int cs = Player.surah();
        if (cr != null && cs > 0 && trackText != null
                && (!(cr.code + "|" + cs).equals(trackKey)
                        || trackLoadFailed
                        || trackWords == null || trackWords.isEmpty())) {
            // v1.10.20: was loadTracking() immediately here, which
            // defeated the deferral and competed with the audio
            // fetch; the mini-player never does this.
            scheduleTrackingWhenPlaying(cr, cs);
        }
        if (playButton != null) {
            String t = Player.isPreparing() ? Lang.s("جارٍ جلب الصوت...")
                    : (Player.isPlaying() ? Lang.t(this, "pause")
                            : Lang.t(this, "play"));
            if (!t.equals(String.valueOf(playButton.getText())))
                playButton.setText(t);
        }
        if (audioStatus != null) {
            String t = Player.statusText();
            if (!t.equals(String.valueOf(audioStatus.getText())))
                audioStatus.setText(t);
            int vis = Player.isPreparing() ? View.VISIBLE : View.INVISIBLE;
            if (audioStatus.getVisibility() != vis)
                audioStatus.setVisibility(vis);
        }
        int dur = Player.duration(), pos = Player.position();
        if (lightProgress != null && dur > 0) lightProgress.setFraction(pos / (float) dur);
        if (timeLabel != null) {
            String t = fmtTime(pos) + " / " + fmtTime(dur);
            if (!t.equals(String.valueOf(timeLabel.getText())))
                timeLabel.setText(t);
        }
    }

    private void startTrackPolling() {
        if (trackPolling) return;
        trackPolling = true;
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (!"player".equals(currentScreen) || !activityResumed) {
                    trackPolling = false; return;
                }
                try {
                    refreshPlayerScreen();
                    // v1.10.20 (Ali, on his PHONE): while audio is
                    // still fetching, do nothing extra — no ayah
                    // highlight work, no 150ms churn — exactly
                    // like the mini-player strip, which works
                    // immediately for him. Fast polling resumes
                    // only once playback is actually playing.
                    // Cheap (index compare; renders only on
                    // change) and must also run while paused so
                    // seeking/pausing shows the ayah at the
                    // current position, not a stale one.
                    updateHighlight();
                    // v1.10.25: voice listening follows playback;
                    // stops itself when paused/fetching/leaving.
                    syncVoiceTracking();
                } catch (Throwable ignored) {}
                ui.postDelayed(this, Player.isPlaying() ? 150 : 1000);
            }
        }, 150);
    }


    // ---------- v1.10.25 voice-recognition tracking (extra) ----------
    private void stopVoiceTracking() {
        try {
            if (voiceTracker != null) { voiceTracker.stop(); voiceTracker = null; }
        } catch (Throwable ignored) {}
        // v1.10.45: release the player's transient-focus shield.
        Player.setVoiceTrackingActive(false);
        voiceNotPlayingSinceMs = 0;
        voiceAyah = -1; voiceWord = -1; voiceAtMs = 0;
        voiceListeningToastShown = false;
    }

    /** Start/stop listening to match the player state. Called from
     *  the player polling loop only; never while audio is fetching,
     *  so it cannot compete with the audio fetch (v1.10.20 lesson). */
    private void syncVoiceTracking() {
        try {
            // v1.10.45 (Ali: the recitation closes every second
            // with voice tracking on): exact word timings already
            // govern the highlight, so listening then only risks
            // disturbing playback for nothing — the microphone
            // runs only where it actually fills a gap.
            boolean hardWant = Prefs.voiceTrackingOn(this)
                    && !voiceUnavailableSession
                    && "player".equals(currentScreen) && activityResumed
                    && !trackExact
                    && trackWords != null && !trackWords.isEmpty()
                    && Player.surah() == trackSurah;
            if (!hardWant) {
                if (voiceTracker != null) stopVoiceTracking();
                return;
            }
            if (!Player.isPlaying()) {
                // A momentary not-playing flicker (focus grab,
                // buffering) must not tear the recognizer down
                // and rebuild it a second later — that rebuild
                // loop itself cut the recitation every second.
                // Only a real pause (3s) stops listening.
                if (voiceTracker != null) {
                    long now = System.currentTimeMillis();
                    if (voiceNotPlayingSinceMs == 0)
                        voiceNotPlayingSinceMs = now;
                    else if (now - voiceNotPlayingSinceMs > 3000)
                        stopVoiceTracking();
                }
                return;
            }
            voiceNotPlayingSinceMs = 0;
            if (Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                            != PackageManager.PERMISSION_GRANTED) {
                // Permission is asked only when enabling in Settings;
                // if it was revoked since, say so once and stay off.
                if (voiceTracker != null) stopVoiceTracking();
                if (!voiceListeningToastShown) {
                    voiceListeningToastShown = true;
                    toast(Lang.s("لم يتم منح إذن الميكروفون؛ بقي التعرف على الصوت للتتبّع معطّلًا"));
                }
                return;
            }
            if (voiceTracker == null) {
                voiceTracker = new VoiceTracker(this, new VoiceTracker.Listener() {
                    @Override public void onWords(List<String> alternatives) {
                        try { onVoiceWords(alternatives); }
                        catch (Throwable ignored) {}
                    }
                    @Override public void onUnavailable() {
                        try {
                            // Quiet stop (v1.10.45): no toast
                            // interrupting the reading; timing
                            // tracking carries on as it is.
                            diagTracking("voice tracking unavailable/stopped quietly on this device");
                            stopVoiceTracking();
                            voiceUnavailableSession = true; // do not retry-loop
                        } catch (Throwable ignored) {}
                    }
                    @Override public void onListening() {
                        try {
                            if (!voiceListeningToastShown) {
                                voiceListeningToastShown = true;
                                diagTracking("voice tracking listening");
                            }
                        } catch (Throwable ignored) {}
                    }
                });
                // Shield the recitation from the recognizer's
                // transient audio-focus grabs BEFORE it starts.
                Player.setVoiceTrackingActive(true);
                voiceTracker.start();
            }
        } catch (Throwable ignored) {}
    }

    private void onVoiceWords(List<String> alternatives) {
        if (trackWords == null || trackWords.isEmpty()) return;
        if (!Player.isPlaying() || Player.surah() != trackSurah) return;
        // Flat normalized word list, cached per loaded surah.
        if (!trackKey.equals(voiceFlatKey) || voiceFlatWords == null
                || voiceFlatWords.size() != trackWords.size()) {
            voiceFlatKey = trackKey;
            voiceFlatWords = new ArrayList<>(trackWords.size());
            for (Api.Word w : trackWords)
                voiceFlatWords.add(VoiceTracker.normalize(w.text));
        }
        // Anchor near what timing/estimated tracking currently shows.
        int anchor = 0;
        for (int i = 0; i < trackWords.size(); i++) {
            Api.Word w = trackWords.get(i);
            if (w.ayah == shownAyah && (shownWord <= 0 || w.position <= shownWord))
                anchor = i;
            if (w.ayah > shownAyah) break;
        }
        int best = -1;
        for (String alt : alternatives) {
            int idx = VoiceTracker.matchIndex(voiceFlatWords,
                    VoiceTracker.tokens(alt), anchor);
            if (idx >= 0) { best = idx; break; }
        }
        if (best < 0) return;
        Api.Word w = trackWords.get(best);
        voiceAyah = w.ayah; voiceWord = w.position;
        voiceAtMs = System.currentTimeMillis();
        diagTracking("voice match ayah=" + w.ayah + " word=" + w.position
                + " wordLevelTimings=" + trackWordLevel);
        // Exact word timings stay in charge when they exist; voice
        // fills the gap where tracking is ayah-only, estimated or
        // only wide-scaled to a different session (v1.10.26).
        if (!trackExact) renderCurrentAyah(voiceAyah, voiceWord);
    }

    private boolean voiceHighlightActive(int ayah, int wordPosition) {
        return voiceAyah == ayah && voiceWord == wordPosition
                && System.currentTimeMillis() - voiceAtMs < 8000;
    }

    private void diagTracking(String line) {
        try { CrashLog.appendMessage(this, "تشخيص الصوت", "tracking: " + line); }
        catch (Throwable ignored) {}
    }

    private static final class ValidatedTimings {
        List<Api.Timing> timings;
        double error;       // relative duration error after correction
        boolean corrected;  // basmala/scale correction applied
        String mode = "";
        // Transform applied, so word timings can reuse the exact
        // ayah-validated mapping (ayah correct before word, Ali):
        // mapped = audioAnchor + (t - timingAnchor) * scale.
        long timingAnchor, audioAnchor;
        double scale = 1.0;
        // v1.10.27: Al-Fatiha in Warsh/Qalun/Duri timings carries
        // the basmala as segment 0 and ayahs 1..7 after it (the
        // last Hafs ayah split in two), while the displayed Hafs
        // text counts the basmala as ayah 1. Without this mapping
        // every displayed ayah was one behind what was heard.
        boolean fatihaShift = false;
        int audioDur = 0;
        int displayAyahCount = 0;
    }

    /**
     * Validate a timing set against the words and the real audio
     * duration, correcting the basmala offset (Ali's diagnosis).
     *
     * v1.10.26 (Ali: tracking does not work for some reciters,
     * works for others, and for some is wrong even at ayah
     * level): the wide-scale branch used to GUESS a basmala
     * shift whenever durations differed a lot — shifting back
     * by the basmala span if audio was shorter, forward by up
     * to 12s if longer — so a merely faster/slower session of
     * the same reading was offset by a whole basmala and every
     * ayah showed early/late. Now:
     *  - the basmala segment (ayah 0, preserved by the parsers)
     *    is evidence, not a guess: timings including it are
     *    shifted only when the duration fits that explanation
     *    clearly better than no shift;
     *  - scaling is anchored at the first ayah's start, so ayah
     *    1 begins where the audio begins it and only the pace
     *    is stretched, never the whole surah offset;
     *  - coverage must reach the last ayah (a set missing the
     *    end tracked the wrong ayah there);
     *  - unknown audio duration rejects the set (estimated
     *    ayah tracking + voice fill the gap) instead of showing
     *    an unvalidated set confidently;
     *  - beyond 35% duration difference it is a different
     *    recording and is still rejected, never shown wrong.
     * Surah 9 has no basmala and in Al-Fatiha it is ayah 1
     * itself, so no basmala shift is ever applied there.
     */
    private ValidatedTimings validateTimings(List<Api.Timing> in,
            List<Api.Timing> ayahIn, List<Api.Word> words, int surah,
            int audioDur, boolean wordLevel) {
        try {
            if (in == null || in.isEmpty() || words == null || words.isEmpty())
                return null;
            if (audioDur <= 0) return null; // cannot validate: reject
            java.util.Map<Integer, Integer> wordsPerAyah =
                    new java.util.HashMap<>();
            int maxAyah = 0;
            for (Api.Word w : words) {
                Integer n = wordsPerAyah.get(w.ayah);
                wordsPerAyah.put(w.ayah, n == null ? 1 : n + 1);
                if (w.ayah > maxAyah) maxAyah = w.ayah;
            }
            int expectedAyahs = (surah >= 1 && surah <= 114)
                    ? Data.AYAH_COUNTS[surah - 1] : maxAyah;
            java.util.Set<Integer> seenAyahs = new java.util.HashSet<>();
            long firstStart = Long.MAX_VALUE, timingEnd = 0, prevStart = -1;
            int minAyah = Integer.MAX_VALUE, maxSeen = 0;
            int badWord = 0, total = 0;
            for (Api.Timing t : in) {
                if (t.ayah < 1) continue;
                // Madani/Basri counts can exceed the Hafs count
                // (e.g. Warsh At-Tawba 130 vs 129): clamp to the
                // last displayed ayah instead of dropping it and
                // later rendering a non-existent ayah (v1.10.27).
                int dispAyah = Math.min(t.ayah, expectedAyahs);
                seenAyahs.add(dispAyah);
                if (dispAyah < minAyah) minAyah = dispAyah;
                if (dispAyah > maxSeen) maxSeen = dispAyah;
                total++;
                if (t.startMs < firstStart) firstStart = t.startMs;
                if (t.endMs > timingEnd) timingEnd = t.endMs;
                if (t.startMs < prevStart - 2000) return null; // unsorted
                prevStart = Math.max(prevStart, t.startMs);
                if (wordLevel) {
                    Integer n = wordsPerAyah.get(
                            Math.min(t.ayah, expectedAyahs));
                    if (n == null || t.word > n + 3) badWord++;
                }
            }
            if (total == 0 || timingEnd <= 0 || firstStart == Long.MAX_VALUE)
                return null;
            // Cover (almost) every ayah, from the start to the
            // LAST ayah. 0.8, not 0.9: Al-Fatiha word timings may
            // legitimately start at ayah 2 (6/7 = 85%).
            if (seenAyahs.size() < Math.max(1,
                    (int) Math.ceil(expectedAyahs * 0.8)))
                return null;
            // Missing only the first or only the last ayah is
            // repaired in copyTimings; missing more is rejected.
            if (minAyah > 2 || maxSeen < expectedAyahs - 1) return null;
            if (wordLevel && badWord > total / 10) return null;
            // Basmala evidence from ayah timings (ayah 0 segment).
            boolean basmalaPossible = surah != 1 && surah != 9;
            long basmalaEnd = -1;
            if (ayahIn != null) for (Api.Timing t : ayahIn)
                if (t.ayah == 0) basmalaEnd = Math.max(basmalaEnd, t.endMs);
            boolean timingsHaveBasmala = basmalaPossible && basmalaEnd > 0;
            // First ayah start in the timings (after any basmala).
            long timingAnchor = firstStart;
            ValidatedTimings v = new ValidatedTimings();
            v.timingAnchor = timingAnchor;
            v.audioDur = audioDur;
            v.displayAyahCount = expectedAyahs;
            boolean riwayahMadani = trackRiwayah != null
                    && (trackRiwayah.contains("ورش")
                    || trackRiwayah.contains("قالون")
                    || trackRiwayah.contains("السوسي")
                    || (trackRiwayah.contains("الدوري")
                            && trackRiwayah.contains("عمرو")));
            v.fatihaShift = surah == 1 && maxSeen >= 7
                    && (basmalaEnd > 0 || (ayahIn == null && riwayahMadani));
            double rel = Math.abs(audioDur - timingEnd) / (double) audioDur;
            // 1) Exact fit: audio and timings agree on basmala.
            if (rel <= 0.02 || Math.abs(audioDur - timingEnd) <= 2500) {
                v.audioAnchor = timingAnchor; v.scale = 1.0;
                v.timings = copyTimings(in, v);
                v.error = rel; v.mode = "exact";
                return v;
            }
            // 2) Timings include the basmala, audio does not:
            //    removing exactly the basmala segment must fit
            //    clearly better than leaving it in.
            if (timingsHaveBasmala && basmalaEnd >= 1500
                    && basmalaEnd <= 25000 && audioDur < timingEnd) {
                long shiftedEnd = timingEnd - basmalaEnd;
                double rel2 = Math.abs(audioDur - shiftedEnd)
                        / (double) audioDur;
                if ((rel2 <= 0.02
                        || Math.abs(audioDur - shiftedEnd) <= 2500)
                        && rel2 < rel / 2) {
                    v.audioAnchor = 0; v.scale = 1.0;
                    v.timings = copyTimings(in, v);
                    v.error = rel2; v.corrected = true;
                    v.mode = "basmala-in-timings-not-audio anchor=0"
                            + " basmalaEnd=" + basmalaEnd;
                    return v;
                }
            }
            // 3) Timings exclude the basmala (ayah 1 near 0, no
            //    ayah 0), audio includes it: audio longer by a
            //    plausible basmala plus a short outro, and the
            //    excess is small relative to the surah.
            if (basmalaPossible && !timingsHaveBasmala
                    && firstStart <= 1500) {
                long excess = audioDur - timingEnd;
                if (excess >= 2500 && excess <= 16000
                        && excess <= audioDur * 0.25) {
                    v.audioAnchor = excess - 1000; v.scale = 1.0;
                    v.timings = copyTimings(in, v);
                    v.error = 1000.0 / audioDur; v.corrected = true;
                    v.mode = "basmala-in-audio-not-timings anchor="
                            + v.audioAnchor;
                    return v;
                }
            }
            // 4) Same reciter/riwayah/style (already matched by
            //    the caller), different session pace: scale the
            //    pace anchored at ayah 1's start. The audio
            //    anchor keeps ayah 1 where the audio starts it:
            //    with a basmala segment in the timings, ayah 1
            //    starts after it in both; without one, near 0.
            //    No guessed basmala shift here (v1.10.26).
            if (rel <= 0.35) {
                long audioAnchor = timingsHaveBasmala
                        ? Math.min(timingAnchor, 20000) : firstStart;
                double span = timingEnd - timingAnchor;
                if (span > 0 && audioDur > audioAnchor) {
                    double scale = (audioDur - audioAnchor) / span;
                    if (scale >= 0.65 && scale <= 1.5) {
                        v.audioAnchor = audioAnchor; v.scale = scale;
                        v.timings = copyTimings(in, v);
                        v.error = rel; v.corrected = true;
                        v.mode = (rel <= 0.08 ? "scaled" : "wide-scaled")
                                + " anchor=" + audioAnchor
                                + " x" + scale;
                        return v;
                    }
                }
            }
            return null; // does not fit this recording: reject
        } catch (Throwable t) {
            return null;
        }
    }

    private List<Api.Timing> copyTimings(List<Api.Timing> in,
            ValidatedTimings v) {
        List<Api.Timing> out = new ArrayList<>();
        for (Api.Timing t : in) {
            if (t.ayah < 0) continue;
            if (t.ayah == 0 && !v.fatihaShift) continue; // basmala
            Api.Timing n = new Api.Timing();
            if (v.fatihaShift) {
                // Segment 0 = basmala = displayed ayah 1; timing
                // ayahs 1..7 = displayed 2..7,7 (last split).
                n.ayah = t.ayah == 0 ? 1 : Math.min(7, t.ayah + 1);
                n.word = (t.ayah == 7 && t.word > 0) ? t.word + 4 : t.word;
            } else {
                n.ayah = v.displayAyahCount > 0
                        ? Math.min(t.ayah, v.displayAyahCount) : t.ayah;
                n.word = t.word;
            }
            n.occurrence = t.occurrence;
            n.startMs = Math.max(0, v.audioAnchor
                    + Math.round((t.startMs - v.timingAnchor) * v.scale));
            n.endMs = Math.max(n.startMs, v.audioAnchor
                    + Math.round((t.endMs - v.timingAnchor) * v.scale));
            out.add(n);
        }
        java.util.Collections.sort(out, new java.util.Comparator<Api.Timing>() {
            @Override public int compare(Api.Timing a, Api.Timing b) {
                return Long.compare(a.startMs, b.startMs);
            }
        });
        // Repair a missing first/last ayah (v1.10.27) so the
        // display never jumps to a wrong ayah at the edges.
        if (!out.isEmpty() && v.displayAyahCount > 0) {
            if (out.get(0).ayah > 1) {
                Api.Timing first = new Api.Timing();
                first.ayah = 1; first.word = 0;
                first.startMs = 0;
                first.endMs = out.get(0).startMs;
                out.add(0, first);
            }
            int maxAyah = 0;
            for (Api.Timing t : out) if (t.ayah > maxAyah) maxAyah = t.ayah;
            if (maxAyah == v.displayAyahCount - 1 && v.audioDur > 0) {
                Api.Timing last = new Api.Timing();
                last.ayah = v.displayAyahCount; last.word = 0;
                last.startMs = out.get(out.size() - 1).endMs;
                last.endMs = v.audioDur;
                if (last.startMs < v.audioDur) out.add(last);
            }
        }
        return out;
    }

    /**
     * Ayah correct before word (Ali, v1.10.26): validate the
     * ayah timings first; word timings are used only when they
     * also validate, and then with the AYAH mapping applied, so
     * the highlighted word can never sit in a different ayah
     * than the validated ayah boundaries say. When only word
     * timings exist they validate on their own.
     */
    private ValidatedTimings validateAyahFirst(List<Api.Timing> wordIn,
            List<Api.Timing> ayahIn, List<Api.Word> words, int surah,
            int audioDur, boolean[] wordLevelOut) {
        wordLevelOut[0] = false;
        ValidatedTimings ayahV = ayahIn == null ? null
                : validateTimings(ayahIn, ayahIn, words, surah,
                        audioDur, false);
        if (ayahV != null) {
            if (wordIn != null && !wordIn.isEmpty()) {
                ValidatedTimings wordV = validateTimings(wordIn, ayahIn,
                        words, surah, audioDur, true);
                if (wordV != null) {
                    ayahV.timings = copyTimings(wordIn, ayahV);
                    ayahV.mode = ayahV.mode + "+words";
                    wordLevelOut[0] = true;
                }
            }
            return ayahV;
        }
        if (wordIn != null && !wordIn.isEmpty()) {
            ValidatedTimings wordV = validateTimings(wordIn, ayahIn,
                    words, surah, audioDur, true);
            if (wordV != null) wordLevelOut[0] = true;
            return wordV;
        }
        return null;
    }

    private String trackingNote(ValidatedTimings v, boolean wordLevel) {
        if (v.mode != null && v.mode.startsWith("basmala"))
            return Lang.s("صُحّحت إزاحة البسملة في التتبّع ليتطابق مع الصوت");
        if (v.error > 0.08)
            return Lang.s("تتبّع مصحّح السرعة ليتطابق مع هذا التسجيل، وقد يختلف قليلًا");
        if (!wordLevel)
            return Lang.s("تظهر الآية الحالية فقط وتُستبدل مع انتقال القارئ (توقيت الكلمات غير متوفر لهذه التلاوة)");
        return null;
    }

    private void loadTracking(final Api.Recitation r, final int surah) {
        // v1.10.12: fully guarded — a tracking failure must never
        // close the app during playback, and a stale load (user
        // already moved to another surah/reciter) is abandoned at
        // the START of each fetch stage instead of doing all the
        // network/parse work and only then being discarded.
        try {
            final String key = r.code + "|" + surah;
            trackKey = key;
            trackSurah = surah;
            trackRiwayah = r.riwayah == null ? "" : r.riwayah;
            trackStyle = r.style == null ? "" : r.style;
            trackLoadAttemptMs = System.currentTimeMillis();
            trackLoadInFlight = true;
            trackLoadFailed = false;
            trackWords = null; trackWordsByAyah = null; trackTimings = null;
            trackExact = false;
            trackNote = null;
            lastTrackIndex = -2;
            shownAyah = -1; shownWord = -1; lastMiniAyah = -1;
            if (trackStatus != null) trackStatus.setText(Lang.s("جارٍ تحميل نص السورة وتوقيتات الكلمات..."));
            if (trackText != null) trackText.setText("");
            trackIo.execute(new Runnable() {
                @Override public void run() {
                    try {
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag // stale before any work
                        List<Api.Word> words = null;
                        List<Api.Timing> timings = null;
                        boolean wordLevel = false;
                        String note = null;
                        // v1.10.29 (Ali: only As-Saffat's written
                        // text came, no other surah; fix tracking):
                        // the surah's written text and words come
                        // from the text bundled in the APK first —
                        // instant, offline, validated for exactly
                        // this surah — instead of two Assabile page
                        // fetches that could fail, hang, or serve a
                        // poisoned cache and leave tracking with no
                        // text at all. Assabile text and the plain
                        // verse split remain only as fallbacks if
                        // the bundled asset were ever unreadable.
                        try { words = Api.surahWords(MainActivity.this, surah); }
                        catch (Throwable ignored) { words = null; }
                        if (words != null && !words.isEmpty())
                            diagTracking("ayah text bundled, words=" + words.size());
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                        if (words == null || words.isEmpty()) {
                            try {
                                java.util.Map<Integer, String> atext =
                                        Api.assabileSurahText(
                                                MainActivity.this, r, surah);
                                if (atext != null && !atext.isEmpty()) {
                                    words = new ArrayList<>();
                                    for (java.util.Map.Entry<Integer, String> e
                                            : atext.entrySet()) {
                                        String[] parts = e.getValue().trim()
                                                .split("\\s+");
                                        for (int j = 0; j < parts.length; j++) {
                                            Api.Word w = new Api.Word();
                                            w.ayah = e.getKey();
                                            w.position = j + 1;
                                            w.text = parts[j];
                                            words.add(w);
                                        }
                                    }
                                }
                            } catch (Throwable ignored) { words = null; }
                        }
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                        if (words == null || words.isEmpty()) {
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
                            } catch (Throwable ignored) {}
                        }
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                        // v1.10.31 (Ali: verses fetch fine, but no
                        // highlight/tracking of the ayah being
                        // read): publish the bundled words NOW with
                        // estimated ayah/word tracking so the
                        // highlight moves with the voice from the
                        // start, instead of showing nothing/static
                        // while timing candidates are fetched over
                        // the network (on a slow receiver that
                        // could outlast a short surah). Exact
                        // timings replace this when they arrive;
                        // the note says approximate until then.
                        if (words != null && !words.isEmpty()) {
                            try {
                                java.util.Map<Integer, List<Api.Word>> earlyByAyah =
                                        new java.util.HashMap<>();
                                for (Api.Word w : words) {
                                    List<Api.Word> l = earlyByAyah.get(w.ayah);
                                    if (l == null) { l = new ArrayList<>(); earlyByAyah.put(w.ayah, l); }
                                    l.add(w);
                                }
                                List<Api.Timing> earlyTimings = null;
                                boolean earlyWord = false;
                                int earlyDur = Player.duration();
                                String earlyUrl = Player.currentSourceUrl();
                                if (earlyDur > 0 && (earlyUrl == null
                                        || !earlyUrl.contains("hisb-"))) {
                                    List<Api.Timing> est = estimatedAyahTimings(
                                            words, surah, earlyDur);
                                    if (est != null && !est.isEmpty()) {
                                        List<Api.Timing> wt = synthesizeWordTimings(est, words);
                                        if (wt != null && !wt.isEmpty()) {
                                            earlyTimings = wt; earlyWord = true;
                                        } else earlyTimings = est;
                                    }
                                }
                                final List<Api.Word> eWords = words;
                                final java.util.Map<Integer, List<Api.Word>> eByAyah = earlyByAyah;
                                final List<Api.Timing> eTimings = earlyTimings;
                                final boolean eWord = earlyWord;
                                ui.post(new Runnable() {
                                    @Override public void run() {
                                        try {
                                            if (!key.equals(trackKey)) return;
                                            if (trackWords != null
                                                    && !trackWords.isEmpty()
                                                    && trackTimings != null
                                                    && !trackTimings.isEmpty()
                                                    && trackExact) return;
                                            trackWords = eWords;
                                            trackWordsByAyah = eByAyah;
                                            if (eTimings != null) {
                                                trackTimings = eTimings;
                                                trackWordLevel = eWord;
                                            }
                                            trackExact = false;
                                            trackNote = Lang.s("تتبّع تقريبي، وقد يختلف قليلًا عن المسموع");
                                            if (trackStatus != null) {
                                                trackStatus.setText(trackNote);
                                                trackStatus.setVisibility(View.VISIBLE);
                                            }
                                            lastTrackIndex = -2;
                                            shownAyah = -1; shownWord = -1;
                                            lastMiniAyah = -1;
                                            updateHighlight();
                                        } catch (Throwable ignored) {}
                                    }
                                });
                                diagTracking("early tracking published words="
                                        + words.size() + " timings="
                                        + (earlyTimings == null ? 0 : earlyTimings.size())
                                        + " word=" + earlyWord);
                            } catch (Throwable ignored) {}
                        }
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                        // v1.10.23 (Ali diagnosed it himself): in
                        // some surahs the audio starts with the
                        // basmala and in others it does not, and
                        // the ones starting with it tracked wrong.
                        // Timings may include the basmala segment
                        // (ayah 0) while the played file may not,
                        // or vice versa, shifting every highlight
                        // by the basmala length. So each candidate
                        // timing set (exact reciter/riwayah/style
                        // matches first) is validated against the
                        // REAL audio duration, the basmala offset
                        // is detected and corrected, and a timing
                        // set that does not fit this recording is
                        // rejected instead of shown confidently
                        // wrong. Surah 9 has no basmala and in
                        // Al-Fatiha it is ayah 1 itself, so no
                        // basmala shift is ever applied there.
                        int audioDur = Player.duration();
                        // Duration can still be unknown (-1) in the
                        // first moments of playback; validating
                        // against it rejected every exact set for
                        // the whole surah. Wait briefly for it on
                        // this background thread (audio untouched).
                        for (int waitTry = 0; audioDur <= 0 && waitTry < 20
                                && key.equals(trackKey); waitTry++) {
                            try { Thread.sleep(500); } catch (Throwable ignored) {}
                            audioDur = Player.duration();
                        }
                        String playingUrl = Player.currentSourceUrl();
                        // v1.10.26 (Ali: tracking must work for
                        // every reciter and every reading added,
                        // match the CORRECT ayah before the word,
                        // match the chosen reading/riwayah not
                        // another of the same reciter, correct the
                        // basmala offset, and reject what does not
                        // fit instead of showing it wrong):
                        //  - Assabile reader sets are Hafs murattal
                        //    unless labelled mujawwad/muallim and
                        //    are rejected for any other chosen
                        //    reading (Api.assabileTimingSetsFor);
                        //  - MP3Quran candidates must match the
                        //    chosen riwayah (composite riwayahs
                        //    distinguished) and style exactly;
                        //  - ayah timings are validated FIRST and
                        //    word timings reuse that exact mapping;
                        //  - timings made for the very file playing
                        //    (Assabile full-surah set URL, or the
                        //    MP3Quran fallback candidate whose audio
                        //    actually started) win over everything;
                        //  - all candidates compete on validated
                        //    duration error; none fitting means
                        //    estimated ayah tracking + voice, never
                        //    a confidently wrong ayah.
                        double bestErr = Double.MAX_VALUE;
                        boolean[] wlBox = new boolean[1];
                        // v1.10.28 radical fix: exact-file word
                        // timings first, unscaled. The player
                        // already preferred that exact file; if
                        // it is the one playing, its forced-
                        // aligned timings ARE the heard ayah/word.
                        try {
                            Api.ExactRecording ex = Api.exactRecording(
                                    MainActivity.this, r);
                            if (ex != null && playingUrl != null
                                    && playingUrl.startsWith(ex.audioFolder)
                                    && audioDur > 0) {
                                List<Api.Timing> et = Api.exactWordTimings(
                                        MainActivity.this, ex.slug, surah);
                                long lastEnd = 0;
                                for (Api.Timing t : et)
                                    if (t.endMs > lastEnd) lastEnd = t.endMs;
                                // Outro silence is normal; a last
                                // word far past the file end means
                                // the file changed under the timings.
                                if (lastEnd > 0 && lastEnd <= audioDur + 3000
                                        && lastEnd >= audioDur * 0.7) {
                                    boolean fatihaShift = surah == 1
                                            && !("hafs".equals(ex.riwayah)
                                            || "shubah".equals(ex.riwayah)
                                            || "bazzi".equals(ex.riwayah));
                                    int maxAyah = Data.AYAH_COUNTS[surah - 1];
                                    List<Api.Timing> mapped = new ArrayList<>();
                                    for (Api.Timing t : et) {
                                        Api.Timing n = new Api.Timing();
                                        if (fatihaShift) {
                                            n.ayah = Math.min(7, t.ayah + 1);
                                            n.word = t.ayah == 7
                                                    ? t.word + 4 : t.word;
                                        } else {
                                            n.ayah = Math.min(t.ayah, maxAyah);
                                            n.word = t.word;
                                        }
                                        n.startMs = t.startMs;
                                        n.endMs = t.endMs;
                                        n.occurrence = 1;
                                        mapped.add(n);
                                    }
                                    timings = mapped;
                                    wordLevel = true;
                                    bestErr = -2;
                                    note = null;
                                    diagTracking("exact-file timings slug="
                                            + ex.slug + " riwayah=" + ex.riwayah
                                            + " words=" + mapped.size()
                                            + " lastEnd=" + lastEnd
                                            + " audioDur=" + audioDur);
                                } else {
                                    diagTracking("exact-file timings rejected slug="
                                            + ex.slug + " lastEnd=" + lastEnd
                                            + " audioDur=" + audioDur);
                                }
                            }
                        } catch (Throwable ignored) {}
                        try {
                            // v1.10.33 (Ali approved): MP3Quran
                            // tracking is PRIMARY now, tried
                            // before Assabile sets; the player
                            // already preferred MP3Quran's own
                            // file, so these timings belong to
                            // the file heard. Exact-file timings
                            // above (also an MP3Quran file) still
                            // win. Assabile/estimated remain for
                            // whoever has no MP3Quran timings.
                            if (bestErr < -1)
                                throw new Exception("exact timings in charge");
                            java.util.List<Api.TimingCandidate> cands =
                                    Api.timingCandidates(MainActivity.this,
                                            r.reciterName, r.riwayah, r.style, surah);
                            for (Api.TimingCandidate cand : cands) {
                                if (bestErr < 0) break; // exact file already
                                if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                                try {
                                    List<Api.Timing> wt = null;
                                    try { wt = Api.wordTimingsForCode(
                                            MainActivity.this, cand.code, surah); }
                                    catch (Throwable ignored) {}
                                    List<Api.Timing> at = null;
                                    try { at = Api.ayahTimingsForCode(
                                            MainActivity.this, cand.code, surah); }
                                    catch (Throwable ignored) {}
                                    ValidatedTimings v = validateAyahFirst(
                                            wt, at, words, surah, audioDur,
                                            wlBox);
                                    boolean exactFile = playingUrl != null
                                            && (playingUrl.equals(Api.mp3CdnUrl(
                                                    cand.code, surah))
                                            || (cand.audioBase != null
                                            && !cand.audioBase.isEmpty()
                                            && playingUrl.startsWith(
                                                    cand.audioBase)));
                                    if (v != null && exactFile) v.error = -1;
                                    if (v != null && v.error < bestErr) {
                                        bestErr = v.error;
                                        timings = v.timings;
                                        wordLevel = wlBox[0];
                                        note = trackingNote(v, wordLevel);
                                        diagTracking("mp3quran timings accepted code="
                                                + cand.code + " riwayah=" + cand.riwayah
                                                + " style=" + cand.style
                                                + " word=" + wordLevel
                                                + " exactFile=" + exactFile
                                                + " audioDur=" + audioDur
                                                + " err=" + v.error
                                                + " mode=" + v.mode);
                                    } else {
                                        diagTracking("mp3quran timings rejected code="
                                                + cand.code + " audioDur=" + audioDur);
                                    }
                                } catch (Throwable ignored) {}
                                if (bestErr < 0) break;
                                if (wordLevel && bestErr <= 0.02) break;
                            }
                        } catch (Throwable ignored) {}
                        try {
                            // MP3Quran exact/near-exact word
                            // timings end the search; a merely
                            // scaled set still lets an Assabile
                            // exact-file set compete on error.
                            if (bestErr < 0 || (wordLevel && bestErr <= 0.02))
                                throw new Exception("mp3quran timings good enough");
                            for (Api.AssabileTimingSet set
                                    : Api.assabileTimingSetsFor(
                                            MainActivity.this,
                                            r.reciterName, r.riwayah,
                                            r.style)) {
                                if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                                try {
                                    Api.AssabileTimings at2 =
                                            Api.assabileTimings(
                                                    MainActivity.this,
                                                    set.set, surah);
                                    ValidatedTimings v = validateAyahFirst(
                                            at2.wordTimings, at2.ayahTimings,
                                            words, surah, audioDur, wlBox);
                                    boolean exactFile = at2.audioUrl != null
                                            && at2.audioUrl.equals(playingUrl);
                                    if (v != null && exactFile) v.error = -1;
                                    if (v != null && v.error < bestErr) {
                                        bestErr = v.error;
                                        timings = v.timings;
                                        wordLevel = wlBox[0];
                                        note = trackingNote(v, wordLevel);
                                        diagTracking("assabile timings accepted set="
                                                + set.set + " name=" + set.name
                                                + " word=" + wordLevel
                                                + " exactFile=" + exactFile
                                                + " audioDur=" + audioDur
                                                + " err=" + v.error
                                                + " mode=" + v.mode
                                                + " url=" + at2.audioUrl);
                                    } else {
                                        diagTracking("assabile timings rejected set="
                                                + set.set + " name=" + set.name
                                                + " audioDur=" + audioDur);
                                    }
                                } catch (Throwable ignored) {}
                                if (bestErr < 0) break; // exact file
                                // Near-exact word timings: stop
                                // fetching more sets (v1.10.27) —
                                // evaluating every candidate made
                                // tracking arrive minutes late.
                                if (wordLevel && bestErr <= 0.02) break;
                            }
                        } catch (Throwable ignored) {}
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                        // v1.10.29: words already carry the
                        // Quran.com segmentation word timings
                        // expect (bundled text, pause marks merged
                        // into their word), so no re-fetch/replace
                        // of the displayed text after timings.
                        // v1.10.28: non-exact timings are only a
                        // shape. Snap ayah boundaries to the real
                        // pauses in the downloaded file, and when
                        // only ayah timings exist, place words
                        // inside their (snapped) ayah by letter
                        // length so the word moves with the voice
                        // instead of not moving at all. Honest
                        // note either way; exact timings untouched.
                        // v1.10.29 (Ali: audio stops every second
                        // while tracking): decoding the whole file
                        // for pause-snapping competed with playback
                        // on weak receivers. Only APPROXIMATE
                        // timings (error > 8% or estimated) need
                        // it; exact/close timings are untouched
                        // and never trigger a decode.
                        if ((bestErr > 0.08 || timings == null)
                                && key.equals(trackKey)) {
                            try {
                                if (timings == null && words != null
                                        && !words.isEmpty() && audioDur > 0
                                        && (playingUrl == null
                                        || !playingUrl.contains("hisb-"))) {
                                    timings = estimatedAyahTimings(words,
                                            surah, audioDur);
                                    wordLevel = false;
                                    bestErr = 1.0;
                                }
                                if (timings != null && !timings.isEmpty()) {
                                    // v1.10.30 (Ali, 1.10.29: audio
                                    // stops a lot): pause-snapping
                                    // decoded the WHOLE file with a
                                    // second codec while the
                                    // recitation plays; on his
                                    // receiver that still cut the
                                    // audio even restricted and at
                                    // background priority. Removed
                                    // from the playback path entirely:
                                    // approximate timings stay as
                                    // they are, honestly labelled,
                                    // and nothing competes with the
                                    // playing audio. Audio first.
                                    diagTracking("pause-snap skipped: "
                                            + "no decode during playback");
                                    if (!wordLevel && words != null
                                            && !words.isEmpty()) {
                                        List<Api.Timing> wt2 =
                                                synthesizeWordTimings(
                                                        timings, words);
                                        if (wt2 != null && !wt2.isEmpty()) {
                                            timings = wt2;
                                            wordLevel = true;
                                        }
                                    }
                                    if (bestErr > 0.08)
                                        note = Lang.s("تتبّع تقريبي، وقد يختلف قليلًا عن المسموع");
                                }
                            } catch (Throwable ignored) {}
                        }
                        // Ayah-only timings that fit (exact file
                        // full-surah set / close ayah set) used to
                        // show the ayah with NO gold word at all.
                        // Place words inside their validated ayah
                        // boundaries so a word always lights; the
                        // ayah is exact, the word inside it is
                        // approximate and the note says so.
                        boolean realWordTimings = wordLevel;
                        if (timings != null && !timings.isEmpty()
                                && !wordLevel && words != null
                                && !words.isEmpty()) {
                            try {
                                List<Api.Timing> wt2 = synthesizeWordTimings(timings, words);
                                if (wt2 != null && !wt2.isEmpty()) {
                                    timings = wt2;
                                    wordLevel = true;
                                    if (note == null || note.equals(Lang.s(
                                            "تظهر الآية الحالية فقط وتُستبدل مع انتقال القارئ (توقيت الكلمات غير متوفر لهذه التلاوة)")))
                                        note = Lang.s("الآية دقيقة، وتحديد الكلمة داخلها تقريبي (لا توقيتات كلمات لهذه التلاوة)");
                                }
                            } catch (Throwable ignored) {}
                        }
                        final boolean fExact = realWordTimings && bestErr <= 0.08;
                        if (timings == null) note = Lang.s("تتبّع تقديري للآية فقط دون تحديد كلمة (لا توقيتات دقيقة مطابقة لهذا الصوت)");
                        java.util.List<String> translations = null;
                        int trId = Lang.translationId(MainActivity.this);
                        if (trId > 0 && key.equals(trackKey))
                            translations = fetchTranslationCapped(surah, trId);
                        if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                        // Index words by ayah once, off the UI thread.
                        java.util.Map<Integer, List<Api.Word>> byAyah = null;
                        if (words != null && !words.isEmpty()) {
                            byAyah = new java.util.HashMap<>();
                            for (Api.Word w : words) {
                                List<Api.Word> l = byAyah.get(w.ayah);
                                if (l == null) { l = new ArrayList<>(); byAyah.put(w.ayah, l); }
                                l.add(w);
                            }
                        }
                        final java.util.List<String> fTrans = translations;
                        final List<Api.Word> fWords = words;
                        final java.util.Map<Integer, List<Api.Word>> fByAyah = byAyah;
                        final List<Api.Timing> fTimings = timings;
                        final boolean fWordLevel = wordLevel;
                        final String fNote = note;
                        ui.post(new Runnable() {
                            @Override public void run() {
                                try {
                                    if (!key.equals(trackKey)) return; // stale; newer load owns the flag
                                    // v1.10.30: this flag was never
                                    // cleared on success, so after the
                                    // first load, tracking never
                                    // loaded again for any later
                                    // surah/reciter (Ali: no tracking).
                                    trackLoadInFlight = false;
                                    trackWords = fWords;
                                    trackWordsByAyah = fByAyah;
                                    trackTimings = fTimings;
                                    trackWordLevel = fWordLevel;
                                    trackExact = fExact;
                                    trackNote = fNote;
                                    transList = fTrans; transSurah = surah;
                                    lastTrackIndex = -2; shownAyah = -1; shownWord = -1;
                                    lastMiniAyah = -1;
                                    if (trackStatus != null) {
                                        if (fNote != null) {
                                            trackStatus.setText(fNote);
                                            trackStatus.setVisibility(View.VISIBLE);
                                        } else trackStatus.setVisibility(View.INVISIBLE);
                                    }
                                    renderCurrentAyah(firstTrackAyah(), 0);
                                    updateHighlight();
                                } catch (Throwable ignored) {}
                            }
                        });
                    } catch (Throwable ignored) {
                        if (key.equals(trackKey)) {
                            trackLoadInFlight = false;
                            trackLoadFailed = true;
                        }
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private int firstTrackAyah() {
        if (trackWords != null && !trackWords.isEmpty()) return trackWords.get(0).ayah;
        return 1;
    }

    /** Gold spans on a DISPLAYED spannable copy; returns them
     *  so they can be removed when the word moves. */
    private Object[] applyGoldHighlight(SpannableStringBuilder target,
                                        int[] hl) {
        if (target == null || hl == null || hl[1] > target.length())
            return null;
        Object bg = new BackgroundColorSpan(Color.parseColor("#FFD600"));
        Object fg = new ForegroundColorSpan(Color.parseColor("#000000"));
        Object bold = new StyleSpan(Typeface.BOLD);
        target.setSpan(bg, hl[0], hl[1],
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        target.setSpan(fg, hl[0], hl[1],
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        target.setSpan(bold, hl[0], hl[1],
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        return new Object[]{bg, fg, bold};
    }

    /** Show ONLY one ayah in the tracking box, highlighting the current word. */
    private void renderCurrentAyah(int ayah, int wordPosition) {
        try { renderCurrentAyahInner(ayah, wordPosition); }
        catch (Throwable ignored) {}
    }
    private void renderCurrentAyahInner(int ayah, int wordPosition) {
        if (trackText == null) return;
        if (ayah == shownAyah && wordPosition == shownWord) return;
        boolean ayahChanged = ayah != shownAyah;
        shownAyah = ayah; shownWord = wordPosition; shownWordOffset = -1;
        if (ayahChanged && trackAyahLabel != null) {
            trackAyahLabel.setText(Lang.s("سورة ") + Lang.surahName(Math.max(1, trackSurah))
                    + Lang.s(" - الآية ") + ayah);
        }
        if (ayahChanged && translationText != null) {
            if (transList != null && transSurah == trackSurah
                    && ayah >= 1 && ayah <= transList.size()) {
                translationText.setText(Lang.t(this, "translation") + ": " + transList.get(ayah - 1));
                translationText.setVisibility(View.VISIBLE);
            } else if (Lang.translationId(this) > 0) {
                translationText.setText("");
            }
        }
        if (trackWords == null || trackWords.isEmpty()) {
            trackText.setText(Lang.s("تعذّر تحميل نص السورة. تحقق من اتصال الإنترنت."));
            return;
        }
        List<Api.Word> words = trackWordsByAyah != null
                ? trackWordsByAyah.get(ayah) : null;
        if (words == null || words.isEmpty()) {
            // v1.10.27: timing ayah not in the displayed text
            // (other riwayah count / partial text) used to jump
            // back to ayah 1 — a plainly wrong display. Show the
            // nearest ayah that exists instead.
            int nearest = -1;
            if (trackWordsByAyah != null) {
                for (Integer a : trackWordsByAyah.keySet())
                    if (a <= ayah && a > nearest) nearest = a;
                if (nearest < 0)
                    for (Integer a : trackWordsByAyah.keySet())
                        if (nearest < 0 || a < nearest) nearest = a;
            }
            if (nearest > 0 && nearest != ayah) {
                shownAyah = -1;
                renderCurrentAyahInner(nearest, 0);
            }
            return;
        }
        boolean tajweed = Prefs.tajweedOn(this);
        boolean sameAyahRendered = renderedBaseSsb != null
                && renderedForView == trackText
                && renderedSurah == trackSurah && renderedAyah == ayah
                && renderedTajweed == tajweed;
        if (!sameAyahRendered) {
            // Smaller type for long ayahs so they fit/scroll
            // elegantly in the box. Set only on ayah change:
            // setTextSize forces a full re-layout.
            float sp = words.size() <= 12 ? 34f : words.size() <= 30 ? 30f
                    : words.size() <= 65 ? 25f : words.size() <= 100 ? 19f : 16f;
            if (phoneMode) sp -= 9f;
            // v1.10.39 one fixed page: shrink further (only on
            // ayah change, using the real box size) until the
            // whole ayah fits inside the box, so following the
            // tracking never needs scrolling down.
            try {
                if (trackScroll != null && trackScroll.getWidth() > 0
                        && trackScroll.getHeight() > 0) {
                    int chars = 0;
                    for (Api.Word w : words) chars += w.text.length() + 1;
                    float density = getResources().getDisplayMetrics().density;
                    float minSp = phoneMode ? 11f : 13f;
                    while (sp > minSp) {
                        float charsPerLine = Math.max(8f,
                                (trackScroll.getWidth() - Ui.dp(this, 24))
                                        / (sp * density * 0.62f));
                        float lines = (float) Math.ceil(chars / charsPerLine);
                        float needH = lines * sp * density * 1.3f
                                + Ui.dp(this, 12);
                        if (needH <= trackScroll.getHeight()) break;
                        sp -= 1f;
                    }
                }
            } catch (Throwable ignored) {}
            trackText.setTextSize(
                    android.util.TypedValue.COMPLEX_UNIT_SP, sp);
            SpannableStringBuilder ssb = new SpannableStringBuilder();
            renderedWordSpans.clear();
            for (int wi = 0; wi < words.size(); wi++) {
                Api.Word w = words.get(wi);
                if (ssb.length() > 0) ssb.append(' ');
                int start = ssb.length();
                if (tajweed && w.tajweed != null && !w.tajweed.isEmpty())
                    Tajweed.appendPlain(ssb, w.text, w.tajweed,
                            wi == words.size() - 1);
                else ssb.append(w.text);
                renderedWordSpans.put(w.position,
                        new int[]{start, ssb.length()});
            }
            ssb.append("  \ufd3f").append(String.valueOf(ayah)).append("\ufd3e");
            // Pristine base (highlight never applied to it);
            // each view displays Android's COPY of it, captured
            // back from getText() — that copy is the only object
            // whose spans are visible (v1.10.31 root cause).
            renderedBaseSsb = ssb;
            renderedForView = trackText;
            renderedSurah = trackSurah;
            renderedAyah = ayah;
            renderedTajweed = tajweed;
            highlightSpans = null;
            highlightSpansFs = null;
            renderedFsSsb = null;
            if (trackScroll != null) trackScroll.scrollTo(0, 0);
        }
        // v1.10.32 (Ali: ayah changing is excellent, but the
        // yellow tracking still never shows): mutating spans on
        // the displayed copy + invalidate() did not paint on his
        // device, and ayah-only timings left word=0 so nothing
        // was ever lit. Now the gold highlight is BAKED into a
        // fresh copy of the pristine base BEFORE setText (the
        // same pattern the linked phone uses, which paints),
        // a word inside the current ayah is ALWAYS lit (nearest
        // at/before, else the first word), and the colour is a
        // strong yellow #FFD600 with black bold text over the
        // tajweed colours. Copying one ayah per word change is
        // cheap; no tajweed re-parse, no setTextSize, no scroll
        // animation, so the audio is not competed with.
        int[] hl = wordPosition > 0
                ? renderedWordSpans.get(wordPosition) : null;
        if (hl == null) {
            int bestPos = -1;
            for (Integer posKey : renderedWordSpans.keySet())
                if (wordPosition > 0 && posKey <= wordPosition
                        && posKey > bestPos)
                    bestPos = posKey;
            if (bestPos < 0)
                for (Integer posKey : renderedWordSpans.keySet())
                    if (bestPos < 0 || posKey < bestPos) bestPos = posKey;
            if (bestPos > 0) hl = renderedWordSpans.get(bestPos);
        }
        if (hl != null && hl[1] > hl[0]) shownWordOffset = hl[0];
        SpannableStringBuilder shown =
                new SpannableStringBuilder(renderedBaseSsb);
        if (hl != null && hl[1] > hl[0])
            highlightSpans = applyGoldHighlight(shown, hl);
        renderedSsb = shown;
        trackText.setText(shown, TextView.BufferType.SPANNABLE);
        if (playerFsOverlay != null && playerFsText != null) {
            float fsp = words.size() <= 12 ? 46f : words.size() <= 30 ? 38f
                    : words.size() <= 65 ? 30f : words.size() <= 100 ? 24f : 20f;
            if (phoneMode) fsp -= 12f;
            if (ayahChanged || playerFsText.getTextSize()
                    != fsp * getResources().getDisplayMetrics().scaledDensity)
                playerFsText.setTextSize(
                        android.util.TypedValue.COMPLEX_UNIT_SP, fsp);
            SpannableStringBuilder shownFs =
                    new SpannableStringBuilder(renderedBaseSsb);
            if (hl != null && hl[1] > hl[0])
                highlightSpansFs = applyGoldHighlight(shownFs, hl);
            renderedFsSsb = shownFs;
            playerFsText.setText(shownFs,
                    TextView.BufferType.SPANNABLE);
            if (playerFsLabel != null) playerFsLabel.setText(
                    Lang.s("سورة ") + Lang.surahName(Math.max(1, trackSurah))
                    + Lang.s(" - الآية ") + ayah);
            if (playerFsTrans != null && translationText != null)
                playerFsTrans.setText(translationText.getText());
        }
        trackText.invalidate();
        if (playerFsOverlay != null && playerFsText != null)
            playerFsText.invalidate();
        // Keep the illuminated word visible: check the line only
        // when the highlight actually moved, and jump (no smooth
        // scroll animation competing with playback).
        if (trackScroll != null && shownWordOffset >= 0
                && trackText.getLayout() != null) {
            try {
                int line = trackText.getLayout()
                        .getLineForOffset(shownWordOffset);
                int top = trackText.getLayout().getLineTop(line)
                        + trackText.getPaddingTop();
                int target = Math.max(0, top - Ui.dp(this, 52));
                if (Math.abs(trackScroll.getScrollY() - target)
                        > Ui.dp(this, 30))
                    trackScroll.scrollTo(0, target);
            } catch (Throwable ignored) {}
        }
    }

    /** v1.10.21/23: when no exact timings fit this recording,
     *  distribute AYAHs over the real audio duration by length so
     *  the current ayah still moves with the sound, but never
     *  highlight a guessed word as if it were exact (Ali: do not
     *  show confidently wrong tracking). Built only after audio
     *  is playing (duration known), never while fetching. */
    // Juz' starts (surah, ayah), standard division.
    private static final int[][] JUZ_STARTS = {
        {1,1},{2,142},{2,253},{3,93},{4,24},{4,148},{5,82},{6,111},
        {7,88},{8,41},{9,93},{11,6},{12,53},{15,1},{17,1},{18,75},
        {21,1},{23,1},{25,21},{27,56},{29,46},{33,31},{36,28},
        {39,32},{41,47},{46,1},{51,31},{58,1},{67,1},{78,1}};

    /** Letter-length ayah estimate (shape only; pause-snapped
     *  by the caller against the real file, v1.10.28). */
    private List<Api.Timing> estimatedAyahTimings(List<Api.Word> words,
            int surah, int dur) {
        try {
            java.util.Map<Integer, Long> ayahLen = new java.util.TreeMap<>();
            long total = 0;
            for (Api.Word w : words) {
                long len = w.text.length() + 2;
                Long cur = ayahLen.get(w.ayah);
                ayahLen.put(w.ayah, (cur == null ? 0 : cur) + len);
                total += len;
            }
            if (total <= 0 || dur <= 0) return null;
            long basmalaLen = (surah != 1 && surah != 9) ? 24 : 0;
            long acc = basmalaLen;
            long grand = total + basmalaLen;
            List<Api.Timing> out = new ArrayList<>();
            for (java.util.Map.Entry<Integer, Long> e : ayahLen.entrySet()) {
                Api.Timing t = new Api.Timing();
                t.ayah = e.getKey(); t.word = 0;
                t.startMs = dur * acc / grand;
                acc += e.getValue();
                t.endMs = dur * acc / grand;
                out.add(t);
            }
            return out.isEmpty() ? null : out;
        } catch (Throwable t) { return null; }
    }

    /** Word places inside known ayah boundaries, by letter
     *  length (v1.10.28). Approximate inside the ayah, but the
     *  ayah itself is the snapped/prior boundary, so the word
     *  can never sit in a different ayah than displayed. */
    private List<Api.Timing> synthesizeWordTimings(
            List<Api.Timing> ayahTimings, List<Api.Word> words) {
        try {
            java.util.Map<Integer, List<Api.Word>> byAyah =
                    new java.util.HashMap<>();
            for (Api.Word w : words) {
                List<Api.Word> l = byAyah.get(w.ayah);
                if (l == null) { l = new ArrayList<>(); byAyah.put(w.ayah, l); }
                l.add(w);
            }
            List<Api.Timing> out = new ArrayList<>();
            for (Api.Timing at : ayahTimings) {
                if (at.word != 0) continue;
                List<Api.Word> ws = byAyah.get(at.ayah);
                if (ws == null || ws.isEmpty()) { out.add(at); continue; }
                long total = 0;
                for (Api.Word w : ws) total += w.text.length() + 2;
                long acc = 0;
                long span = Math.max(1, at.endMs - at.startMs);
                for (Api.Word w : ws) {
                    Api.Timing t = new Api.Timing();
                    t.ayah = at.ayah; t.word = w.position;
                    t.startMs = at.startMs + span * acc / total;
                    acc += w.text.length() + 2;
                    t.endMs = at.startMs + span * acc / total;
                    out.add(t);
                }
            }
            java.util.Collections.sort(out,
                    new java.util.Comparator<Api.Timing>() {
                @Override public int compare(Api.Timing a, Api.Timing b) {
                    return Long.compare(a.startMs, b.startMs);
                }
            });
            return out.isEmpty() ? null : out;
        } catch (Throwable t) { return null; }
    }

    private void ensureEstimatedTimings() {
        try {
            if (trackTimings != null && !trackTimings.isEmpty()) return;
            if (trackWords == null || trackWords.isEmpty()) return;
            int dur = Player.duration();
            if (dur <= 0 || Player.surah() != trackSurah) return;
            java.util.Map<Integer, Long> ayahLen = new java.util.TreeMap<>();
            long total = 0;
            for (Api.Word w : trackWords) {
                long len = w.text.length() + 2;
                Long cur = ayahLen.get(w.ayah);
                ayahLen.put(w.ayah, (cur == null ? 0 : cur) + len);
                total += len;
            }
            if (total <= 0) return;
            // v1.10.27: the basmala is heard before ayah 1 in
            // every surah except Al-Fatiha (it IS ayah 1) and
            // At-Tawba (none). Estimated tracking used to start
            // ayah 1 at 0, so short surahs tracked a whole
            // basmala early. Model it as a pseudo-ayah whose
            // length scales with this recording's pace/style
            // (muallim repeats and translated readings included).
            long basmalaLen = (trackSurah != 1 && trackSurah != 9) ? 24 : 0;
            // Ajza'-only reciter: the file is a whole juz'
            // containing many surahs. Offset the chosen surah
            // inside its juz' instead of spreading it over the
            // whole file (that displayed completely wrong ayahs).
            String playingUrl = Player.currentSourceUrl();
            int juz = 0;
            if (playingUrl != null) {
                java.util.regex.Matcher hm = java.util.regex.Pattern
                        .compile("hisb-(\\d+)-et-(\\d+)")
                        .matcher(playingUrl);
                if (hm.find()) juz = (Integer.parseInt(hm.group(1)) + 1) / 2;
            }
            java.util.List<Api.Timing> out = new ArrayList<>();
            if (juz >= 1 && juz <= 30) {
                int startSurah = JUZ_STARTS[juz - 1][0];
                int startAyah = JUZ_STARTS[juz - 1][1];
                int endSurah = juz < 30 ? JUZ_STARTS[juz][0] : 114;
                int endAyah = juz < 30 ? JUZ_STARTS[juz][1] - 1
                        : Data.AYAH_COUNTS[113];
                if (endAyah < 1) { endSurah--; endAyah = Data.AYAH_COUNTS[endSurah - 1]; }
                // Length units: chosen surah by its real ayah
                // lengths, other surahs by ayah count x average.
                long before = 0, segment = 0, juzTotal = 0;
                for (int sn = startSurah; sn <= endSurah; sn++) {
                    int a1 = sn == startSurah ? startAyah : 1;
                    int a2 = sn == endSurah ? endAyah
                            : Data.AYAH_COUNTS[sn - 1];
                    if (a2 < a1) continue;
                    long units;
                    if (sn == trackSurah) {
                        units = basmalaLen;
                        for (int a = a1; a <= a2; a++) {
                            Long l = ayahLen.get(a);
                            units += l == null ? 53 : l;
                        }
                        segment = units;
                    } else {
                        units = (long) (a2 - a1 + 1) * 53L
                                + (sn != 1 && sn != 9 ? 24 : 0);
                    }
                    if (sn < trackSurah) before += units;
                    juzTotal += units;
                }
                if (segment > 0 && juzTotal > 0) {
                    long acc = before + basmalaLen;
                    int a1 = trackSurah == startSurah ? startAyah : 1;
                    int a2 = trackSurah == endSurah ? endAyah
                            : Data.AYAH_COUNTS[trackSurah - 1];
                    for (int a = a1; a <= a2; a++) {
                        Long l = ayahLen.get(a);
                        long len = l == null ? 53 : l;
                        Api.Timing t = new Api.Timing();
                        t.ayah = a; t.word = 0;
                        t.startMs = dur * acc / juzTotal;
                        acc += len;
                        t.endMs = dur * acc / juzTotal;
                        out.add(t);
                    }
                    diagTracking("estimated ajza timings juz=" + juz
                            + " surah=" + trackSurah + " ayahs=" + out.size());
                }
            }
            if (out.isEmpty()) {
                long acc = basmalaLen;
                long grand = total + basmalaLen;
                for (java.util.Map.Entry<Integer, Long> e : ayahLen.entrySet()) {
                    Api.Timing t = new Api.Timing();
                    t.ayah = e.getKey(); t.word = 0;
                    t.startMs = dur * acc / grand;
                    acc += e.getValue();
                    t.endMs = dur * acc / grand;
                    out.add(t);
                }
            }
            // v1.10.32: estimated ayah-only timings left word=0
            // and no yellow ever showed; place words inside
            // their estimated ayahs (approximate, as labelled).
            List<Api.Timing> wt = synthesizeWordTimings(out, trackWords);
            if (wt != null && !wt.isEmpty()) {
                trackTimings = wt;
                trackWordLevel = true;
            } else {
                trackTimings = out;
                trackWordLevel = false;
            }
            lastTrackIndex = -2;
            diagTracking("estimated timings built, ayahs="
                    + out.size() + " durationMs=" + dur);
        } catch (Throwable ignored) {}
    }

    /** Word to light inside an ayah-only timing segment, by
     *  letter length over the segment's progress (v1.10.32:
     *  ayah-only/estimated timings used to leave word=0, so the
     *  yellow highlight never appeared at all). */
    private int wordInsideAyah(Api.Timing t, int pos) {
        try {
            if (t.word > 0) return t.word;
            List<Api.Word> ws = trackWordsByAyah != null
                    ? trackWordsByAyah.get(t.ayah) : null;
            if (ws == null || ws.isEmpty()) return 1;
            long span = Math.max(1, t.endMs - t.startMs);
            double frac = (pos - t.startMs) / (double) span;
            if (frac < 0) frac = 0;
            if (frac > 0.999) frac = 0.999;
            long total = 0;
            for (Api.Word w : ws) total += w.text.length() + 2;
            long target = (long) (total * frac), acc = 0;
            for (Api.Word w : ws) {
                acc += w.text.length() + 2;
                if (target < acc) return w.position;
            }
            return ws.get(ws.size() - 1).position;
        } catch (Throwable ignored) { return 1; }
    }

    private void updateHighlight() {
        try {
            if (trackText == null || trackWords == null || trackWords.isEmpty()) return;
            // v1.10.25: a fresh voice match drives the highlight
            // where there are no exact word timings; exact timings
            // stay in charge when they exist.
            if (!trackExact && voiceAyah > 0
                    && System.currentTimeMillis() - voiceAtMs < 5000) {
                renderCurrentAyah(voiceAyah, voiceWord);
                return;
            }
            if (trackTimings == null || trackTimings.isEmpty()) {
                ensureEstimatedTimings();
                if (trackTimings == null || trackTimings.isEmpty()) {
                    renderCurrentAyah(firstTrackAyah(), 0);
                    return;
                }
            }
            int pos = Player.position();
            int idx = Api.timingIndexAt(trackTimings, pos);
            if (idx < 0) { // before first timed ayah (intro/basmala): show first ayah
                if (lastTrackIndex != -1 || shownAyah != firstTrackAyah()) {
                    lastTrackIndex = -1;
                    renderCurrentAyah(firstTrackAyah(), 0);
                }
                return;
            }
            Api.Timing t = trackTimings.get(idx);
            int wantWord = wordInsideAyah(t, pos);
            if (idx == lastTrackIndex && shownAyah == t.ayah
                    && shownWord == wantWord) return;
            lastTrackIndex = idx;
            renderCurrentAyah(t.ayah, wantWord);
        } catch (Throwable ignored) {}
    }

    private String fmtTime(int ms) {
        if (ms < 0) ms = 0;
        int s = ms / 1000;
        return (s / 60) + ":" + String.format(java.util.Locale.US, "%02d", s % 60);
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
        // v1.10.13: mini-player never triggers a tracking load
        // (audio first); it shows the ayah only if already loaded.
        playerBar.setVisibility(View.VISIBLE);
        playerBar.setAlpha(0.72f);
        playerBar.setBackgroundColor(android.graphics.Color.argb(Prefs.popupOpacity(this) * 255 / 100, 4, 4, 4));
        playerBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        playerBar.removeAllViews();
        playerBar.addView(Ui.logoMark(this, 24));
        LinearLayout texts = Ui.column(this);
        TextView label = Ui.text(this, Lang.s("سورة ") + Lang.surahName(Player.surah())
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
        Button toggle = Ui.playerButton(this, Player.isPlaying() ? "⏸" : "▶", 13);
        toggle.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.savePosition(MainActivity.this); Player.toggle(); } });
        Button open = Ui.playerButton(this, Lang.s("المشغّل"), 11);
        open.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("player", true); } });
        Button close = Ui.playerButton(this, Lang.t(this, "close"), 11);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Player.savePosition(MainActivity.this);
                Player.stopAll();
                refreshPlayerBar();
            }
        });
        if (phoneMode) {
            toggle.setMinHeight(Ui.dp(this, 44)); toggle.setMinimumHeight(Ui.dp(this, 44));
            open.setMinHeight(Ui.dp(this, 44)); open.setMinimumHeight(Ui.dp(this, 44));
            close.setMinHeight(Ui.dp(this, 44)); close.setMinimumHeight(Ui.dp(this, 44));
        }
        playerBar.addView(toggle, Ui.weightLp(0.5f, Ui.dp(this, 2)));
        playerBar.addView(open, Ui.weightLp(0.8f, Ui.dp(this, 2)));
        playerBar.addView(close, Ui.weightLp(0.8f, Ui.dp(this, 2)));
    }

    /** Ayah currently being recited, from timings (mini-player). */
    private int currentTrackAyah() {
        try {
            ensureEstimatedTimings();
            if (trackTimings != null && !trackTimings.isEmpty()) {
                int idx = Api.timingIndexAt(trackTimings, Player.position());
                if (idx >= 0) return trackTimings.get(idx).ayah;
            }
        } catch (Throwable ignored) {}
        return firstTrackAyah();
    }

    /** Plain text of the ayah currently being recited (mini-player). */
    private String currentAyahPlainText() {
        try {
            if (trackWords == null || trackWords.isEmpty()
                    || trackWordsByAyah == null)
                return Lang.s("جارٍ تتبّع الآية...");
            int ayah = currentTrackAyah();
            List<Api.Word> words = trackWordsByAyah.get(ayah);
            if (words == null || words.isEmpty())
                return Lang.s("جارٍ تتبّع الآية...");
            StringBuilder sb = new StringBuilder();
            for (Api.Word w : words) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(w.text);
            }
            return sb.length() > 0 ? sb.toString() + " ﴿" + ayah + "﴾"
                    : Lang.s("جارٍ تتبّع الآية...");
        } catch (Throwable ignored) {
            return Lang.s("جارٍ تتبّع الآية...");
        }
    }

    // ---------- live broadcast (v1.8) ----------
    private void stopLive() {
        if (liveFullscreen) exitLiveFullscreen();
        stopLivePlayer();
    }
    /** Player teardown only, fullscreen state untouched — used
     *  when switching to the YouTube alternative inside the same
     *  stage so fullscreen survives the switch. */
    private void stopLivePlayer() {
        try { if (liveVideo != null) liveVideo.stopPlayback(); } catch (Throwable ignored) {}
        try { if (liveWeb != null) { liveWeb.loadUrl("about:blank"); liveWeb.destroy(); } } catch (Throwable ignored) {}
        liveVideo = null; liveWeb = null;
    }

    /** Scale the live view so the picture covers the whole stage
     *  rectangle (no black side bars, no distortion: uniform scale,
     *  overflow cropped by the stage), or back to contain. */
    private void applyLiveScale() {
        final View v = liveIsYt ? (View) liveWeb : (View) liveVideo;
        if (v == null || liveStage == null) return;
        v.post(new Runnable() {
            @Override public void run() {
                float sw = liveStage.getWidth(), sh = liveStage.getHeight();
                float vw = liveIsYt ? 16f : liveVideoW;
                float vh = liveIsYt ? 9f : liveVideoH;
                if (sw <= 0 || sh <= 0 || vw <= 0 || vh <= 0 || !liveFill) {
                    v.setScaleX(1f); v.setScaleY(1f); return;
                }
                float stageAr = sw / sh, videoAr = vw / vh;
                float f = Math.max(stageAr / videoAr, videoAr / stageAr);
                v.setScaleX(f); v.setScaleY(f);
            }
        });
    }
    // v1.10.10 fullscreen root-cause fix (Ali: entering fullscreen
    // turned the broadcast black and closed the app): the stage
    // used to be REMOVED from the content column and re-added to
    // the shell frame. VideoView is a SurfaceView — detaching it
    // destroys its surface, and VideoView's surfaceDestroyed
    // releases the MediaPlayer and clears the target state, so on
    // re-attach nothing restarted playback (black page), and on
    // the receiver the torn-down player/surface path could take
    // the app down with it. Fullscreen now expands the stage IN
    // PLACE: the stage is never detached, so its surface and the
    // running player (or the YouTube WebView) survive untouched
    // and picture+sound continue without a gap. Header, nav,
    // player bar and every sibling option row are hidden and all
    // padding removed, so the stage fills the whole screen; exit
    // restores everything and the small centred rectangle. The
    // whole path is Throwable-guarded: any failure rolls back to
    // the normal live page instead of closing the app.
    private void enterLiveFullscreen() {
        if (liveFullscreen || liveStage == null || content == null) return;
        try {
            liveFsHidden.clear();
            for (int i = 0; i < content.getChildCount(); i++) {
                View child = content.getChildAt(i);
                if (child != liveStage && child.getVisibility() == View.VISIBLE) {
                    child.setVisibility(View.GONE);
                    liveFsHidden.add(child);
                }
            }
            if (shellHeader != null) shellHeader.setVisibility(View.GONE);
            if (shellNavView != null) shellNavView.setVisibility(View.GONE);
            if (playerBar != null) playerBar.setVisibility(View.GONE);
            if (shellRoot != null) shellRoot.setPadding(0, 0, 0, 0);
            content.setPadding(0, 0, 0, 0);
            if (scroll != null) scroll.scrollTo(0, 0);
            liveStage.setBackgroundColor(Color.BLACK);
            int screenH = getResources().getDisplayMetrics().heightPixels;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, screenH);
            lp.setMargins(0, 0, 0, 0);
            liveStage.setLayoutParams(lp);
            liveFullscreen = true;
            if (liveFsBtn != null) liveFsBtn.setText(Lang.s("خروج من ملء الشاشة"));
            showLiveExitFs();
            applyLiveScale();
        } catch (Throwable t) {
            liveFullscreen = false;
            try { restoreLiveChrome(); } catch (Throwable ignored) {}
            try { applyLiveScale(); } catch (Throwable ignored) {}
        }
    }
    /** Undo the in-place fullscreen chrome changes. Safe to call
     *  from any state; every step is individually guarded. */
    private void restoreLiveChrome() {
        for (View v : liveFsHidden) {
            try { v.setVisibility(View.VISIBLE); } catch (Throwable ignored) {}
        }
        liveFsHidden.clear();
        try { if (shellHeader != null) shellHeader.setVisibility(View.VISIBLE); }
        catch (Throwable ignored) {}
        try { if (shellNavView != null) shellNavView.setVisibility(View.VISIBLE); }
        catch (Throwable ignored) {}
        try { refreshPlayerBar(); } catch (Throwable ignored) {}
        try {
            if (shellRoot != null) {
                if (phoneMode) shellRoot.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 2));
                else shellRoot.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
            }
            if (content != null)
                content.setPadding(0, Ui.dp(this, phoneMode ? 2 : 4), 0, Ui.dp(this, phoneMode ? 10 : 6));
            if (liveStage != null) {
                liveStage.setBackgroundResource(R.drawable.live_stage_bg);
                liveStage.setLayoutParams(liveStageLp());
            }
            if (scroll != null) scroll.scrollTo(0, 0);
        } catch (Throwable ignored) {}
    }
    private void exitLiveFullscreen() {
        if (!liveFullscreen) return;
        liveFullscreen = false;
        try { ui.removeCallbacks(hideLiveExitFs); } catch (Throwable ignored) {}
        try {
            if (liveExitFsBtn != null) liveExitFsBtn.setVisibility(View.GONE);
        } catch (Throwable ignored) {}
        try { restoreLiveChrome(); } catch (Throwable ignored) {}
        try {
            if (liveFsBtn != null) {
                liveFsBtn.setText(Lang.s("ملء الشاشة"));
                if (!phoneMode) liveFsBtn.requestFocus();
            }
        } catch (Throwable ignored) {}
        try { applyLiveScale(); } catch (Throwable ignored) {}
    }

    /** v1.10.10 (Ali): since fullscreen exists, the live rectangle
     *  is much smaller and centred, sized from the real screen so
     *  every live option fits on one page with no scrolling down.
     *  TV: height leaves room for header+nav+all option rows even
     *  on a 540dp-tall receiver; width follows 16:9. Phone: centred
     *  16:9 box narrower than the screen. */
    private LinearLayout.LayoutParams liveStageLp() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int screenW = (int) (dm.widthPixels / dm.density);
        int screenH = (int) (dm.heightPixels / dm.density);
        int stageW, stageH;
        if (phoneMode) {
            stageW = Math.min(screenW - 56, 360);
            stageH = stageW * 9 / 16;
            int maxH = Math.max(140, screenH * 30 / 100);
            if (stageH > maxH) { stageH = maxH; stageW = stageH * 16 / 9; }
        } else {
            stageH = Math.max(165, Math.min(285, screenH - 338));
            stageW = stageH * 16 / 9;
            int maxW = screenW * 72 / 100;
            if (stageW > maxW) { stageW = maxW; stageH = stageW * 9 / 16; }
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Ui.dp(this, stageW), Ui.dp(this, stageH));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        return lp;
    }
    /** Uniform live-option button: equal share of its row, fixed
     *  coordinated height, so all rows align on one page. */
    private LinearLayout.LayoutParams liveBtnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, Ui.dp(this, phoneMode ? 48 : 40), 1);
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        return lp;
    }

    private void screenLive() {
        Player.savePosition(this);
        // v1.10.10: no separate heading row (the nav tab + channel
        // title name the screen) — every row saved keeps all live
        // options on one page without scrolling.
        LinearLayout row = Ui.row(this);
        Button makkahBtn = Ui.button(this, Lang.s("الحرم المكي - قناة القرآن الكريم"), 12);
        makkahBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { liveChannel = "makkah"; show("live", false); }
        });
        Button madinahBtn = Ui.button(this, Lang.s("المسجد النبوي - قناة السنة النبوية"), 12);
        madinahBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { liveChannel = "madinah"; show("live", false); }
        });
        row.addView(makkahBtn, liveBtnLp());
        row.addView(madinahBtn, liveBtnLp());
        content.addView(row);
        final boolean makkah = !"madinah".equals(liveChannel);
        makkahBtn.setSelected(makkah);
        madinahBtn.setSelected(!makkah);
        // Channel title + status share one compact line.
        LinearLayout titleRow = Ui.row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView liveTitle = Ui.text(this,
                Lang.t(this, makkah ? "makkah_live" : "madinah_live"),
                phoneMode ? 13 : 13.5f, Ui.GOLD, true);
        liveTitle.setSingleLine(true);
        liveTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        final TextView status = muted(Lang.s("جارٍ الاتصال بالبث المباشر..."));
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setGravity(Lang.rtl(this) ? Gravity.LEFT : Gravity.RIGHT);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f);
        titleLp.setMargins(Ui.dp(this, 4), Ui.dp(this, 1), Ui.dp(this, 4), Ui.dp(this, 1));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        statusLp.setMargins(Ui.dp(this, 4), Ui.dp(this, 1), Ui.dp(this, 4), Ui.dp(this, 1));
        titleRow.addView(liveTitle, titleLp);
        titleRow.addView(status, statusLp);
        content.addView(titleRow);
        final FrameLayout stage = new FrameLayout(this);
        liveStage = stage;
        liveIsYt = false; liveVideoW = 0; liveVideoH = 0;
        stage.setBackgroundResource(R.drawable.live_stage_bg);
        stage.setClipChildren(true);
        stage.setFocusable(true);
        stage.setFocusableInTouchMode(false);
        content.addView(stage, liveStageLp());
        final String yt = makkah ? Guard.liveMakkahYt() : Guard.liveMadinahYt();
        // Official Aloula (SBA) stream: signed HLS URL is fetched fresh
        // from the official player API at play time; the previous stream
        // remains only as a silent fallback if the API is unreachable.
        liveVideo = new VideoView(this);
        {
            final VideoView vv = liveVideo;
            final String channelAtStart = liveChannel;
            new Thread(new Runnable() {
                @Override public void run() {
                    String hls = "";
                    try { hls = Api.liveStreamUrl(makkah); }
                    catch (Throwable ignored) { hls = ""; }
                    if (hls == null || hls.isEmpty())
                        hls = makkah ? Guard.liveMakkah() : Guard.liveMadinah();
                    final String url = hls;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (!"live".equals(currentScreen)
                                    || !channelAtStart.equals(liveChannel)
                                    || liveVideo != vv) return;
                            if (url != null && !url.isEmpty()) vv.setVideoURI(Uri.parse(url));
                            else status.setText(Lang.s("البث المباشر عبر يوتيوب الرسمي"));
                        }
                    });
                }
            }).start();
            liveVideo.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(android.media.MediaPlayer mp) {
                  try {
                    status.setText(Lang.s("البث المباشر يعمل الآن - زر الرجوع للخروج"));
                    liveVideoW = mp.getVideoWidth(); liveVideoH = mp.getVideoHeight();
                    mp.setOnVideoSizeChangedListener(new android.media.MediaPlayer.OnVideoSizeChangedListener() {
                        @Override public void onVideoSizeChanged(android.media.MediaPlayer m, int w, int h) {
                            liveVideoW = w; liveVideoH = h; applyLiveScale();
                        }
                    });
                    applyLiveScale();
                    liveVideo.start();
                  } catch (Throwable ignored) {}
                }
            });
            liveVideo.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                    try { status.setText(Lang.s("تعذّر تشغيل البث المباشر HLS؛ جرّب زر يوتيوب البديل أسفل الشاشة.")); }
                    catch (Throwable ignored) {}
                    return true;
                }
            });
            liveVideo.setFocusable(false);
            stage.addView(liveVideo, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        // Fullscreen + fill controls (v1.10.6), remote and touch.
        LinearLayout liveCtl = Ui.row(this);
        liveFsBtn = Ui.button(this, Lang.s("ملء الشاشة"), 12);
        liveFsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (liveFullscreen) exitLiveFullscreen(); else enterLiveFullscreen();
            }
        });
        liveFillBtn = Ui.button(this, Lang.s(liveFill
                ? "ملء مستطيل العرض ✓" : "احتواء الصورة كاملة"), 12);
        liveFillBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                liveFill = !liveFill;
                liveFillBtn.setText(Lang.s(liveFill
                        ? "ملء مستطيل العرض ✓" : "احتواء الصورة كاملة"));
                applyLiveScale();
            }
        });
        liveCtl.addView(liveFsBtn, liveBtnLp());
        liveCtl.addView(liveFillBtn, liveBtnLp());
        content.addView(liveCtl);
        // Exit-fullscreen button overlaid on the video itself.
        liveExitFsBtn = Ui.button(this, Lang.s("خروج من ملء الشاشة"), 12);
        liveExitFsBtn.setVisibility(View.GONE);
        liveExitFsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exitLiveFullscreen(); }
        });
        FrameLayout.LayoutParams exitLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, phoneMode ? 50 : 44));
        exitLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        exitLp.setMargins(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 14));
        stage.addView(liveExitFsBtn, exitLp);
        Button ytBtn = Ui.button(this, Lang.s("تشغيل عبر يوتيوب (بديل رسمي)"), 12);
        ytBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Keep fullscreen across the switch: tear down only
                // the player, never the stage or its chrome state.
                boolean wasFs = liveFullscreen;
                stopLivePlayer();
                stage.removeAllViews();
                liveIsYt = true;
                liveWeb = new WebView(MainActivity.this);
                WebSettings ws = liveWeb.getSettings();
                ws.setJavaScriptEnabled(true);
                ws.setMediaPlaybackRequiresUserGesture(false);
                ws.setDomStorageEnabled(true);
                ws.setLoadWithOverviewMode(true);
                ws.setUseWideViewPort(true);
                try {
                    android.webkit.CookieManager.getInstance()
                            .setAcceptThirdPartyCookies(liveWeb, true);
                } catch (Exception ignored) {}
                liveWeb.setWebChromeClient(new WebChromeClient());
                liveWeb.setWebViewClient(new android.webkit.WebViewClient() {
                    // v1.10.11: a dead WebView renderer (common after
                    // a while on old boxes) otherwise kills the whole
                    // app; tear the WebView down and stay alive.
                    @Override public boolean onRenderProcessGone(
                            WebView view,
                            android.webkit.RenderProcessGoneDetail detail) {
                        try {
                            if (liveWeb == view) liveWeb = null;
                            view.destroy();
                        } catch (Throwable ignored) {}
                        try { status.setText(Lang.s("تعذّر تحميل مشغّل يوتيوب داخل التطبيق؛ ")
                                + Lang.s("جرّب زر «فتح في تطبيق يوتيوب» أسفل الشاشة، ")
                                + Lang.s("أو ارجع للبث المباشر الأساسي.")); }
                        catch (Throwable ignored) {}
                        return true;
                    }
                    @Override public void onReceivedError(WebView view,
                            android.webkit.WebResourceRequest request,
                            android.webkit.WebResourceError error) {
                        if (request != null && request.isForMainFrame())
                            status.setText(Lang.s("تعذّر تحميل مشغّل يوتيوب داخل التطبيق؛ ")
                                    + Lang.s("جرّب زر «فتح في تطبيق يوتيوب» أسفل الشاشة، ")
                                    + Lang.s("أو ارجع للبث المباشر الأساسي."));
                    }
                });
                // Load the official embed directly (the old iframe in a
                // height-less page collapsed and unmuted autoplay is
                // blocked by YouTube): muted autoplay + inline play,
                // tap the speaker in the player for sound.
                String sep = yt.contains("?") ? "&" : "?";
                liveWeb.loadUrl(yt + sep + "mute=1&playsinline=1&rel=0");
                stage.addView(liveWeb, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                if (liveExitFsBtn != null) {
                    FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(MainActivity.this, phoneMode ? 50 : 44));
                    elp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                    elp.setMargins(Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 8),
                            Ui.dp(MainActivity.this, 8), Ui.dp(MainActivity.this, 14));
                    stage.addView(liveExitFsBtn, elp);
                }
                if (wasFs) showLiveExitFs(); else applyLiveScale();
                status.setText(Lang.s("البث عبر يوتيوب يبدأ صامتًا؛ اضغط أيقونة الصوت في المشغّل لتشغيل الصوت"));
            }
        });
        LinearLayout ytRow = Ui.row(this);
        ytRow.addView(ytBtn, liveBtnLp());
        Button ytAppBtn = Ui.button(this, Lang.s("فتح في تطبيق يوتيوب"), 12);
        ytAppBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String channel = null;
                try { channel = Uri.parse(yt).getQueryParameter("channel"); }
                catch (Exception ignored) {}
                String liveUrl = channel != null && !channel.isEmpty()
                        ? "https://www.youtube.com/channel/" + channel + "/live"
                        : yt;
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(liveUrl));
                    intent.setPackage("com.google.android.youtube");
                    startActivity(intent);
                } catch (Exception e1) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(liveUrl)));
                    } catch (Exception e2) {
                        toast(Lang.s("لا يوجد تطبيق يوتيوب أو متصفح على هذا الجهاز؛ استخدم البث المباشر الأساسي"));
                    }
                }
            }
        });
        ytRow.addView(ytAppBtn, liveBtnLp());
        content.addView(ytRow);
        if (!phoneMode) {
            // Explicit D-pad path: channels -> video -> fullscreen/
            // fill -> YouTube options, left/right inside each row
            // (RTL-aware), UP from the channels reaches the nav tab
            // via the dispatchKeyEvent fallback. The video stage
            // shows a bright gold frame while focused.
            View[] stops = {makkahBtn, madinahBtn, stage,
                    liveFsBtn, liveFillBtn, ytBtn, ytAppBtn};
            for (View v : stops) if (v.getId() == View.NO_ID)
                v.setId(View.generateViewId());
            boolean rtl = Lang.rtl(this);
            Button[][] pairs = {{makkahBtn, madinahBtn},
                    {liveFsBtn, liveFillBtn}, {ytBtn, ytAppBtn}};
            for (Button[] pair : pairs) {
                pair[0].setNextFocusLeftId((rtl ? pair[1] : pair[0]).getId());
                pair[0].setNextFocusRightId((rtl ? pair[0] : pair[1]).getId());
                pair[1].setNextFocusLeftId((rtl ? pair[1] : pair[0]).getId());
                pair[1].setNextFocusRightId((rtl ? pair[0] : pair[1]).getId());
            }
            makkahBtn.setNextFocusDownId(stage.getId());
            madinahBtn.setNextFocusDownId(stage.getId());
            stage.setNextFocusUpId((makkah ? makkahBtn : madinahBtn).getId());
            stage.setNextFocusDownId(liveFsBtn.getId());
            liveFsBtn.setNextFocusUpId(stage.getId());
            liveFillBtn.setNextFocusUpId(stage.getId());
            liveFsBtn.setNextFocusDownId(ytBtn.getId());
            liveFillBtn.setNextFocusDownId(ytAppBtn.getId());
            ytBtn.setNextFocusUpId(liveFsBtn.getId());
            ytAppBtn.setNextFocusUpId(liveFillBtn.getId());
        }
        TextView liveAttr = muted(Lang.s("مصدر البث: هيئة الإذاعة والتلفزيون السعودية – منصة الأولى (قناة القرآن الكريم من مكة المكرمة / قناة السنة النبوية من المدينة المنورة). جميع حقوق البث محفوظة لهيئة الإذاعة والتلفزيون السعودية."));
        liveAttr.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, phoneMode ? 10.5f : 10f);
        liveAttr.setGravity(Gravity.CENTER);
        liveAttr.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        content.addView(liveAttr);
    }

    // ---------- search ----------
    private EditText searchBox(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(phoneMode ? 15 : 16);
        e.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF0A0700, Ui.TEXT}));
        e.setHintTextColor(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF4A3808, Ui.MUTED}));
        e.setTypeface(Fonts.bold(this)); e.setIncludeFontPadding(false);
        e.setBackgroundResource(R.drawable.card_bg);
        e.setLayoutDirection(Lang.rtl(this) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        e.setGravity((Lang.rtl(this) ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        e.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        e.setSingleLine(true);
        // TV: in-app keyboard, system keyboard never auto-opens.
        // Phone: tapping the field opens the system keyboard.
        e.setShowSoftInputOnFocus(phoneMode);
        if (phoneMode) e.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        return e;
    }
    private void screenSearch() {
        content.addView(heading(Lang.s("بحث موحّد")));
        content.addView(muted(Lang.s("ابحث باسم سورة أو قارئ أو كلمة من آية")));
        final EditText box = searchBox(Lang.s("اكتب كلمة البحث..."));
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, Lang.s("بحث"), 13);
        row.addView(box, Ui.weightLp(3, Ui.dp(this, 6)));
        row.addView(go, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        final LinearLayout results = Ui.column(this);
        final Runnable doSearch = new Runnable() {
            @Override public void run() { runSearch(box.getText().toString().trim(), results); }
        };
        addSearchTools(box, doSearch);
        content.addView(results);
        if (pendingRemoteSearch != null && !pendingRemoteSearch.isEmpty()) {
            box.setText(pendingRemoteSearch);
            pendingRemoteSearch = null;
            box.post(new Runnable() { @Override public void run() { doSearch.run(); } });
        }
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doSearch.run(); }
        });
        loadRecitations(null);
    }
    private void runSearch(final String query, final LinearLayout results) {
        results.removeAllViews();
        if (query.isEmpty()) { results.addView(muted(Lang.s("اكتب كلمة للبحث"))); return; }
        String q = Api.normalize(query);
        boolean any = false;
        results.addView(heading(Lang.s("السور")));
        for (int i = 1; i <= 114; i++) {
            if (Api.normalize(Data.SURAH_NAMES[i - 1]).contains(q) || Api.normalize(Lang.surahName(i)).contains(q) || String.valueOf(i).equals(query)) {
                any = true;
                final int n = i;
                results.addView(surahCardButton(n + ". " + Lang.surahName(n), Data.AYAH_COUNTS[n - 1] + Lang.s(" آية"),
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { selectedSurah = n; show("reading", true); }
                        }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 48), Ui.dp(this, 5)));
            }
        }
        results.addView(heading(Lang.s("القرّاء")));
        if (recitations == null) {
            results.addView(muted(recitationsError != null ? recitationsError : Lang.s("جارٍ تحميل القرّاء... أعد البحث بعد لحظات")));
            loadRecitations(null);
        } else {
            int shown = 0;
            for (final Api.Recitation r : recitations) {
                if (shown >= 30) break;
                if (Api.normalize(r.searchText()).contains(q)) {
                    any = true; shown++;
                    results.addView(cardButton(r.reciterName, r.subLabel(), new View.OnClickListener() {
                        @Override public void onClick(View v) { selectedRecitation = r; show("reciterSurahs", true); }
                    }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 52), Ui.dp(this, 5)));
                }
            }
            if (shown == 0) results.addView(muted(Lang.s("لا قرّاء مطابقين")));
        }
        results.addView(heading(Lang.s("نتائج من الآيات - Quran.com")));
        final LinearLayout verseHolder = Ui.column(this);
        verseHolder.addView(muted(Lang.s("جارٍ البحث في الآيات...")));
        results.addView(verseHolder);
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    final List<Api.VerseHit> hits = Api.searchVerses(query);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            verseHolder.removeAllViews();
                            if (hits.isEmpty()) { verseHolder.addView(muted(Lang.s("لا نتائج آيات"))); return; }
                            for (final Api.VerseHit h : hits) {
                                String label = (h.surah >= 1 && h.surah <= 114)
                                        ? Lang.s("سورة ") + Lang.surahName(h.surah) + Lang.s(" - آية ") + h.ayah : h.verseKey;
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
                            verseHolder.addView(muted(Lang.s("تعذّر بحث الآيات الآن. تحقق من الإنترنت.")));
                        }
                    });
                }
            }
        });
        if (!any) results.addView(muted(Lang.s("قد تظهر نتائج الآيات أعلاه بعد التحميل")));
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
            return Lang.s("حصن المسلم") + (hisnChapterTitle.isEmpty() ? "" : " - " + Lang.hisnTitle(hisnChapterId, hisnChapterTitle));
        for (String[] c : ADHKAR_CATS) if (c[0].equals(key)) return Lang.s(c[1]);
        return Lang.s("الأذكار والأدعية");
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
        content.addView(heading(Lang.s("الأذكار والأدعية")));
        content.addView(muted(Lang.s("نص وصوت من حصن المسلم - اختر قسمًا للقراءة والاستماع")));
        Button hisnCard = cardButton(Lang.s("حصن المسلم كاملًا"),
                Lang.s("132 بابًا - 267 ذكرًا ودعاءً - نص وصوت وبحث في الأبواب"),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { show("hisn", true); }
                });
        Ui.accent(hisnCard);
        content.addView(hisnCard, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 46), Ui.dp(this, 4)));
        GridLayout g = grid(4);
        for (final String[] c : ADHKAR_CATS) {
            addToGrid(g, cardButton(Lang.s(c[1]), Lang.s("قراءة واستماع"), new View.OnClickListener() {
                @Override public void onClick(View v) { adhkarCategory = c[0]; show("adhkarCategory", true); }
            }), 46);
        }
        content.addView(g);
        content.addView(heading(Lang.s("استماع مباشر - إذاعة الأذكار")));
        LinearLayout row = Ui.row(this);
        Button sabah = Ui.button(this, Lang.s("إذاعة أذكار الصباح"), 13);
        sabah.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Player.playUrl(MainActivity.this, Lang.s("إذاعة أذكار الصباح"),
                        Guard.radioBase() + "/athkar_sabah", null);
                refreshPlayerBar();
            }
        });
        Button masa = Ui.button(this, Lang.s("إذاعة أذكار المساء"), 13);
        masa.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Player.playUrl(MainActivity.this, Lang.s("إذاعة أذكار المساء"),
                        Guard.radioBase() + "/athkar_masa", null);
                refreshPlayerBar();
            }
        });
        row.addView(sabah, Ui.weightLp(1, Ui.dp(this, 5)));
        row.addView(masa, Ui.weightLp(1, Ui.dp(this, 5)));
        content.addView(row);
        content.addView(muted(Lang.s("المصدر: حصن المسلم للشيخ سعيد بن علي بن وهف القحطاني (نص وصوت)، وإذاعتا الأذكار من MP3Quran.")));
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
                    Lang.s("أدعية من القرآن الكريم مع مراجعها - النص فقط في هذا القسم، والصوت في بقية الأقسام وإذاعتي الأذكار."));
            return;
        }
        holder.addView(body(Lang.s("جارٍ تحميل الأذكار...")));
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
                    } catch (Exception e) { error = Lang.s("تعذّر تحميل بعض الأذكار. تحقق من الإنترنت ثم أعد المحاولة."); }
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
                            holder.addView(body(fError != null ? fError : Lang.s("لا توجد أذكار متاحة الآن.")));
                            Button retry = Ui.button(MainActivity.this, Lang.s("إعادة المحاولة"), 16);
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
        if (Lang.FR.equals(Lang.code(this))) {
            boolean anyTr = false;
            for (Api.AdhkarItem it : items) if (it.translation != null && !it.translation.isEmpty()) anyTr = true;
            if (anyTr) holder.addView(muted("Traduction des adhkar en anglais : la source officielle Hisn al-Muslim ne publie pas de version française, le texte arabe reste la référence."));
        }
        int withAudio = 0;
        for (Api.AdhkarItem it : items) if (it.audioUrl != null && !it.audioUrl.isEmpty()) withAudio++;
        LinearLayout row = Ui.row(this);
        Button playAll = Ui.button(this, Lang.s("تشغيل الكل صوتيًا (") + withAudio + ")", 13);
        playAll.setEnabled(withAudio > 0);
        playAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playAdhkarFrom(0); }
        });
        Button stop = Ui.button(this, Lang.s("إيقاف الصوت"), 13);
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
            ornament2(panel);
            String meta = (it.chapterId > 0 ? Lang.s("ذكر رقم ") + it.number : String.valueOf(idx + 1))
                    + Lang.s(" - التكرار: ") + it.repeat
                    + (it.audioUrl != null && !it.audioUrl.isEmpty() ? Lang.s(" - يوجد صوت") : Lang.s(" - نص فقط"));
            panel.addView(Ui.text(this, meta, 13, Ui.GOLD, true));
            TextView adhkarText = Ui.text(this, it.text, 17, Ui.TEXT, false);
            Fonts.applyQuran(adhkarText);
            panel.addView(adhkarText);
            if (it.translation != null && !it.translation.isEmpty()) {
                TextView tr = Ui.text(this, it.translation, 12.5f, Ui.MUTED, false);
                tr.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                tr.setGravity(Gravity.LEFT);
                panel.addView(tr);
            }
            if (it.reference != null && !it.reference.isEmpty()) {
                TextView ref = muted(Lang.s(it.reference));
                ref.setMaxLines(3);
                ref.setEllipsize(android.text.TextUtils.TruncateAt.END);
                panel.addView(ref);
            }
            if (it.audioUrl != null && !it.audioUrl.isEmpty()) {
                Button play = Ui.button(this, Lang.s("استماع"), 13);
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
            toast(Lang.s("انتهى تشغيل أذكار هذا القسم"));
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
        content.addView(heading(Lang.s("حصن المسلم")));
        content.addView(muted(Lang.s("حصن المسلم من أذكار الكتاب والسنة للشيخ سعيد بن علي بن وهف القحطاني - ")
                + Lang.s("132 بابًا و267 ذكرًا ودعاءً، نصًا وصوتًا من الموقع الرسمي hisnmuslim.com. ")
                + Lang.s("الصوت يُبث من المصدر ولا يُعاد استضافته، والنص يُخزَّن مؤقتًا على الجهاز.")));
        final EditText box = searchBox(Lang.s("ابحث برقم الباب أو كلمة من عنوانه..."));
        box.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, Lang.s("بحث"), 13);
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
        holder.addView(body(Lang.s("جارٍ تحميل أبواب حصن المسلم...")));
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
                            holder.addView(body(Lang.s("تعذّر تحميل أبواب حصن المسلم. تحقق من الإنترنت ثم أعد المحاولة.")));
                            Button retry = Ui.button(MainActivity.this, Lang.s("إعادة المحاولة"), 16);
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
        java.util.List<View> items = new ArrayList<>();
        for (final Api.HisnChapter ch : hisnChapters) {
            if (!q.isEmpty() && !Api.normalize(ch.title + " " + Lang.hisnTitle(ch.id, ch.title) + " " + ch.id).contains(q)) continue;
            shown++;
            items.add(cardButton(Lang.s("الباب ") + ch.id, Lang.hisnTitle(ch.id, ch.title), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    hisnChapterId = ch.id;
                    hisnChapterTitle = ch.title;
                    hisnFocusItem = 0;
                    adhkarCategory = "hisn:" + ch.id;
                    show("hisnChapter", true);
                }
            }));
        }
        addGridItems(g, items, 52);
        holder.addView(g);
        if (shown == 0) holder.addView(muted(Lang.s("لا توجد أبواب مطابقة لبحثك.")));
        else holder.addView(muted(Lang.s("المعروض: ") + shown + Lang.s(" بابًا من 132 - المصدر الرسمي: hisnmuslim.com")));
    }

    private void screenHisnChapter() {
        adhkarCategory = "hisn:" + hisnChapterId;
        content.addView(heading(Lang.s("حصن المسلم - الباب ") + hisnChapterId
                + (hisnChapterTitle.isEmpty() ? "" : ": " + Lang.hisnTitle(hisnChapterId, hisnChapterTitle))));
        final LinearLayout holder = Ui.column(this);
        content.addView(holder);
        holder.addView(body(Lang.s("جارٍ تحميل أذكار هذا الباب...")));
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
                            holder.addView(body(Lang.s("تعذّر تحميل هذا الباب. تحقق من الإنترنت ثم أعد المحاولة.")));
                            Button retry = Ui.button(MainActivity.this, Lang.s("إعادة المحاولة"), 16);
                            retry.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) { screenHisnChapter(); }
                            });
                            holder.addView(retry);
                            return;
                        }
                        if (!fItems.isEmpty()) hisnChapterTitle = fItems.get(0).chapterTitle;
                        adhkarItems = fItems;
                        fillAdhkar(holder, "hisn:" + chapterId, fItems,
                                Lang.s("المصدر: حصن المسلم (hisnmuslim.com) - النص وعدد التكرار والصوت لكل ذكر حيث توفر."));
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
        content.addView(heading(Lang.s("مواقيت الصلاة - ") + city.label()));
        content.addView(body(Lang.s("الصلاة القادمة: ") + Lang.s(Prayer.NAMES[nextIdx]) + " " + Prayer.format(times[nextIdx])
                + Lang.s(" - بعد ") + countdown(when[0].getTimeInMillis() - System.currentTimeMillis())));
        content.addView(muted(Lang.s("طريقة الحساب: ") + Lang.s(Prayer.METHODS[Prefs.method(this)])
                + (Prefs.hanafi(this) ? Lang.s(" - عصر حنفي") : Lang.s(" - عصر قياسي"))));
        for (int i = 0; i < 6; i++) {
            Button b = cardButton(Lang.s(Prayer.NAMES[i]), Prayer.format(times[i]), null);
            if (i == nextIdx) Ui.accent(b);
            content.addView(b, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        }
        LinearLayout row = Ui.row(this);
        Button changeCity = Ui.button(this, Lang.s("تغيير المدينة"), 13);
        changeCity.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("city", true); } });
        Button settings = Ui.button(this, Lang.s("إعدادات المواقيت والتنبيهات"), 13);
        settings.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("settings", true); } });
        row.addView(changeCity, Ui.weightLp(1, Ui.dp(this, 6)));
        row.addView(settings, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        content.addView(muted(Lang.s("تُحسب المواقيت محليًا من إحداثيات المدينة. قارنها بمسجدك المحلي وعدّل الدقائق من الإعدادات عند الحاجة.")));
    }

    private void screenSources() {
        content.addView(heading(Lang.s("المصادر")));
        content.addView(body(Lang.s("يجمع التطبيق المحتوى في فهرس موحّد دون نسخ المواقع أو إعادة استضافة الصوتيات. قائمة القرّاء من السبيل وسورة قرآن، وMP3Quran هو مصدر التتبّع الأساسي: توقيتات الآيات والكلمات منه، ويُشغَّل ملفه نفسه أولًا عند وجود توقيتات له حتى يطابق التتبّع المسموع، والسبيل وسورة قرآن بديلان للصوت والتتبّع لمن لا توقيتات له عند MP3Quran، ونص الآيات من مجمع الملك فهد لطباعة المصحف الشريف (المدينة المنورة) حرفًا بحرف مرسومًا بخط أميري القرآني، وبحث الآيات من Quran.com، وألوان التجويد ودليلها من مصحف التجويد الملوّن في سورة قرآن، وعلامات مواضع حروفها من Quran.com، والأذكار والأدعية من حصن المسلم. جميع الحقوق محفوظة لأصحابها، والروابط أدناه للمصادر المستخدمة فعلًا.")
                + " " + Lang.s("نص الآيات من مجمع الملك فهد لطباعة المصحف الشريف كما هو حرفًا بحرف، ويُرسم بخط أميري القرآني لوضوح العلامات على الرسيفرات، وألوان التجويد ودليلها من مصحف التجويد الملوّن في سورة قرآن، وعلامات مواضع حروفها من Quran.com تُرسم فوق النص دون تغيير حرف منه، وتظهر في القراءة والمشغّل والتتبّع، وتحديد الكلمة الذهبي يبقى مميزًا فوقها.")));
        String[][] sources = {
            {Lang.s("مجمع الملك فهد لطباعة المصحف الشريف - نص القرآن وخطه (رواية حفص)"), "https://qurancomplex.gov.sa/quran-developer-platform"},
            {Lang.s("السبيل - Assabile (585 قارئًا)"), "https://ar.assabile.com/quran"},
            {Lang.s("سورة قرآن - SurahQuran (جميع القراء)"), "https://surahquran.com/qura.html"},
            {Lang.s("سورة قرآن - مصحف التجويد الملوّن (ألوان التجويد ودليلها)"), "https://surahquran.com/mushaf-tajweed-index.html"},
            {Lang.s("MP3Quran - مصدر التتبّع الأساسي (توقيتات الآيات والكلمات وصوتها)"), "https://mp3quran.net/"},
            {Lang.s("quran-word-align - توقيتات كلمات دقيقة لملفات بعينها (CC BY 4.0)"), "https://github.com/voltarostudio/quran-word-align"},
            {Lang.s("eQuran - الاستماع إلى القرآن"), Guard.s("Mqhds01Q/t5JFUyOQButMM/jVbpdDu+JSBlF")},
            {Lang.s("Quran.com - القراءة والدراسة"), Guard.s("Mqhds01Q/t5dEUudT1vgMsfjWKE=")},
            {Lang.s("قرآننا - OurQuraan"), Guard.s("Mqhds01Q/t5DEUuNVAfiPMTiWrxDVQ==")},
            {Lang.s("حصن المسلم - الأذكار والأدعية نصًا وصوتًا"), Guard.s("Mqhds01Q/t5bE07SSRzwM8e5Sr9HF++CUxkG")},
            {Lang.s("Mumin - بيانات الأذكار والمراجع"), Guard.s("Mqhds01Q/t5BEVSVT1vsM8alV7YBG7GI")},
            {Lang.s("الأولى - بث قناة القرآن الكريم (هيئة الإذاعة والتلفزيون السعودية)"), Guard.aloulaQuranPage()},
            {Lang.s("الأولى - بث قناة السنة النبوية (هيئة الإذاعة والتلفزيون السعودية)"), Guard.aloulaSunnaPage()},
            {Lang.s("السبيل - أصوات الأذان"), "https://ar.assabile.com/adhan-call-prayer"},
            {Lang.s("أذان الحرم المكي - ويكيميديا كومنز (CC BY 3.0)"), "https://commons.wikimedia.org/wiki/File:Adhan,_Great_Mosque_of_Mecca_-_Jan_21,_2013.webm"},
            {"Pexels - Majestic Winter Pine Forest View (Robert Dan)", "https://www.pexels.com/video/majestic-winter-pine-forest-view-41417444/"},
            {"Pexels - Aerial View Of Ocean Waves (ArtHouse Studio)", "https://www.pexels.com/video/aerial-view-of-ocean-waves-4631568/"},
            {"Pexels - A Footage of Cascading Waterfalls (Owen Casey)", "https://www.pexels.com/video/a-footage-of-cascading-waterfalls-9067867/"},
            {"Pexels - Moody Winter Landscape Over Alpine Lake (Ahmet Yüksek)", "https://www.pexels.com/video/moody-winter-landscape-over-alpine-lake-35002098/"},
            {"Pexels - Rippled Sand In The Desert With View Of Sunset (Adrien JACTA)", "https://www.pexels.com/video/rippled-sand-in-the-desert-with-view-of-sunset-4361415/"},
            {"Pexels - A river flowing through a forest with rocks (Alex Moliski)", "https://www.pexels.com/video/a-river-flowing-through-a-forest-with-rocks-27117907/"},
            {"Pexels - Aerial Shot of a Landscape (Taryn Elliott)", "https://www.pexels.com/video/aerial-shot-of-a-landscape-8820216/"},
            {"Pexels - Mini Falls Of A River Stream Cascading Through Bed Of Rocks (Aric Shelby)", "https://www.pexels.com/video/mini-falls-of-a-river-stream-cascading-through-bed-of-rocks-3173398/"},
            {"Pexels - Descending Drone Shot of a Forest River in the Winter Season (Serg Alesenko)", "https://www.pexels.com/video/descending-drone-shot-of-a-forest-river-in-the-winter-season-11555886/"},
            {"Pexels - Sea Waves Coming to the Exotic Rainbow Beach (Peter Bekkers)", "https://www.pexels.com/video/sea-waves-coming-to-the-exotic-rainbow-beach-5119475/"},
            {"Pexels - River falling into water between green trees (Quang Nguyen Vinh)", "https://www.pexels.com/photo/river-falling-into-water-between-green-trees-6136121/"},
            {"Pexels - Lake in Mountains under Clouds (Jonathan Cooper)", "https://www.pexels.com/photo/lake-in-mountains-under-clouds-9651387/"},
            {"Pexels - Desert Sand during Golden Hour (Francesco Ungaro)", "https://www.pexels.com/photo/desert-sand-during-golden-hour-998631/"},
            {"Pexels - Dramatic Aerial View of Ocean Waves on Dark Beach (Pok Rie)", "https://www.pexels.com/photo/dramatic-aerial-view-of-ocean-waves-on-dark-beach-37361135/"},
            {"Pexels - Blue Sky and White Clouds over Mountains (Francesco Ungaro)", "https://www.pexels.com/photo/blue-sky-and-white-clouds-over-mountains-12780599/"},
            {"Pexels - Lake Surrounded by Green Grass and Mountains (Bob Krustev)", "https://www.pexels.com/photo/lake-surrounded-by-green-grass-and-mountains-11760735/"},
            {"Pexels - Banff National Park (Tobias Waibl)", "https://www.pexels.com/photo/banff-national-park-7066980/"},
            {"Pexels - Ocean Waves Splashing over Rocks at Sunset (Ray Bilcliff)", "https://www.pexels.com/photo/ocean-waves-splashing-over-rocks-at-sunset-4821226/"},
            {"Pexels - Captivating Dubai Desert Sunset Landscape (Sergey Guk)", "https://www.pexels.com/photo/captivating-dubai-desert-sunset-landscape-28448971/"},
            {"Pexels - Takakkaw Falls Under Cloudy Sky (Anthony Desrochers)", "https://www.pexels.com/photo/takakkaw-falls-under-cloudy-sky-3969563/"},
            {"Pexels - Landscape of Evergreen Forest in Mount Rainier (William Jacobs)", "https://www.pexels.com/photo/landscape-of-evergreen-forest-in-mount-rainier-24288926/"},
            {"Pexels - Sunrise over Beach (Ray Bilcliff)", "https://www.pexels.com/photo/sunrise-over-beach-5085126/"},
            {"Pexels - Silhouette of Mountain during Sunset (Tom Fournier)", "https://www.pexels.com/photo/silhouette-of-mountain-during-sunset-11732516/"},
            {"Pexels - Fast foamy waterfall in greenery mountains with forest (AVICHAL LODHI)", "https://www.pexels.com/photo/fast-foamy-waterfall-in-greenery-mountains-with-forest-4230178/"},
            {"Pexels - Mountains and Coniferous Forest near a River (Lukas Feldmann)", "https://www.pexels.com/photo/mountains-and-coniferous-forest-near-a-river-5965106/"},
            {"Pexels - Raglan Beach Sunset in New Zealand's Waikato Region (Petra Reid)", "https://www.pexels.com/photo/raglan-beach-sunset-in-new-zealand-s-waikato-region-37817540/"},
            {"Pexels - Rocky Hills in the Desert (Francesco Ungaro)", "https://www.pexels.com/photo/a-desert-landscape-with-sand-dunes-and-blue-sky-27331744/"},
            {"Pexels - Waterfalls in the Middle of the Forest (Matt Waters)", "https://www.pexels.com/photo/waterfalls-in-the-middle-of-the-forest-10532307/"},
            {"Pexels - Lake in Mountains (Pavan Chandra)", "https://www.pexels.com/photo/lake-in-mountains-14712126/"},
            {"Pexels - Ocean Waves Crashing on Shore (Ray Bilcliff)", "https://www.pexels.com/photo/ocean-waves-crashing-on-shore-5138930/"},
            {"Pexels - Desert Landscape at Sunset with Vibrant Sky (Stephen Leonardi)", "https://www.pexels.com/photo/desert-landscape-at-sunset-with-vibrant-sky-28638984/"},
            {"Pexels - Green Forest (Tyler Lastovich)", "https://www.pexels.com/photo/green-forest-594969/"},
            {"Pexels - Calm Seashore at Sunset (Ray Bilcliff)", "https://www.pexels.com/photo/calm-seashore-at-sunset-23833519/"},
            {"Pexels - Rocky cliff washed by rippling lake in highland (Francesco Ungaro)", "https://www.pexels.com/photo/rocky-cliff-washed-by-rippling-lake-in-highland-6349721/"},
            {"Pexels - Waterfall Falling into Lake (Rodrigo Araya)", "https://www.pexels.com/photo/waterfall-falling-into-lake-15567116/"},
            {"Pexels - Sahara Desert Sunset View (Ray Bilcliff)", "https://www.pexels.com/photo/sahara-desert-sunset-view-10945703/"},
            {"Pexels - Waterfall in Wild Forest Landscape (Thuanny Gantuss)", "https://www.pexels.com/photo/waterfall-in-wild-forest-landscape-8867788/"},
            {"Pexels - Landscape with Lake and Mountains and Overcast in Sky (Isaac Mitchell)", "https://www.pexels.com/photo/landscape-with-lake-and-mountains-and-overcast-in-sky-13736375/"},
            {"Pexels - Landscape with a Mountain Covered with Forest (Alfo Medeiros)", "https://www.pexels.com/photo/landscape-with-a-mountain-covered-with-forest-18774531/"},
            {"Pexels - Scenic View of a Lake, a Forest and Mountains (Tommes Frites)", "https://www.pexels.com/photo/scenic-view-of-a-lake-a-forest-and-mountains-23891503/"},
            {Lang.s("رخصة Pexels"), "https://www.pexels.com/license/"},
            {Lang.s("GeoNames - قاعدة بيانات المدن (CC BY 4.0)"), "https://www.geonames.org/"},
            {Lang.s("خط أميري - Amiri (رخصة SIL OFL 1.1)"), "https://github.com/aliftype/amiri"}
        };
        for (final String[] s : sources) {
            content.addView(cardButton(s[0], s[1], new View.OnClickListener() {
                @Override public void onClick(View v) { openUrl(s[1]); }
            }), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 6)));
        }
        content.addView(muted(Lang.s("البث المباشر لقناتي القرآن الكريم والسنة النبوية من هيئة الإذاعة والتلفزيون السعودية عبر منصة الأولى، وجميع حقوقه محفوظة للهيئة.")));
        content.addView(muted(Lang.s("أذان الحرم المكي: تسجيل «Adhan, Great Mosque of Mecca - Jan 21, 2013» بصوت Seyfula Islam من ويكيميديا كومنز، برخصة المشاع الإبداعي CC BY 3.0، استُخرج الصوت من الفيديو وقُصّت أول 8 ثوانٍ ووُحّد مستوى الصوت. المصدر: ")
                + "https://commons.wikimedia.org/wiki/File:Adhan,_Great_Mosque_of_Mecca_-_Jan_21,_2013.webm"
                + " - https://creativecommons.org/licenses/by/3.0/"));
        content.addView(muted(Lang.s("تشغيل القرآن والتتبّع: MP3Quran مصدر التتبّع الأساسي، فعند وجود توقيتات آيات وكلمات عنده لنفس القارئ والرواية والأسلوب يُشغَّل ملفه نفسه أولًا وتتبّعه هو الأساسي، فإن تعذّر انتقل المشغّل إلى السبيل ثم سورة قرآن لنفس القارئ والسورة، وتتبّع السبيل أو التقديري لمن لا توقيتات له عند MP3Quran. قائمة القرّاء مدمجة من السبيل وسورة قرآن دون تكرار. تنبيه: روابط سورة قرآن الصوتية تحوّل إلى خوادم خارجية عند التشغيل، فهي ليست استضافة مباشرة خاصة بالموقع. جميع حقوق التلاوات والتوقيتات محفوظة لأصحابها ومصادرها.")));
        content.addView(muted(Lang.s("زر «المصحف المجوّد» في صفحة قراءة كل سورة يفتح صفحة السورة نفسها في مصحف التجويد الملوّن بموقع سورة قرآن، لأن شروط الموقع ترحّب بالروابط وتمنع نسخ أقسامه الكبيرة إلى تطبيق آخر والسحب الآلي المكثف؛ فلا تُنسخ آياته الملوّنة داخل التطبيق إلا بإذن كتابي من الموقع.")));
        content.addView(muted(Lang.s("أصوات الأذان من صفحة الأذان في موقع السبيل، تُشغَّل من مصدرها ويُنزَّل الصوت المختار فقط إلى ذاكرة الجهاز، بلا تكرار وبأفضل جودة متاحة لكل مؤذن، وجميع حقوقها لأصحابها ومصدرها. المصدر: ")
                + "https://ar.assabile.com/adhan-call-prayer"));
        content.addView(muted(Lang.s("خلفيات الطبيعة في ملء الشاشة: 10 فيديوهات و30 صورة طبيعة فقط بلا أي إنسان من Pexels، تتبدل وتتكرر بلا توقف ما دام ملء الشاشة مفتوحًا، الفيديوهات بجودة عالية 1920×1080 وبلا صوت حتى لا تنافس التلاوة، وتعتيم خفيف جدًا فوقها حتى تبقى الآيات واضحة تمامًا. رخصة Pexels تجيز الاستعمال والتعديل مجانًا حتى تجاريًا دون إلزام بذكر المصدر، ولا تجيز بيع النسخ كما هي أو إعادة توزيعها على منصات صور أخرى؛ ونذكر المصادر وأصحابها هنا لحقوق الملكية. الروابط أعلاه لكل فيديو وصورة، والرخصة: ")
                + "https://www.pexels.com/license/"));
        content.addView(muted(Lang.s("إذا لم يوجد متصفح في الرسيفر، افتح الرابط من هاتفك أو حاسوبك.")));
    }
    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(i);
        } catch (Exception e) { toast(Lang.s("لا يوجد متصفح متاح على هذا الرسيفر لفتح الرابط")); }
    }

    // ---------- city / settings ----------
    private void screenCity(String filter) {
        gridGen++; // cancel stale city search/batches from prior query
        content.addView(heading(Lang.s("اختيار مدينة مواقيت الصلاة")));
        content.addView(muted(Lang.s("المدينة الحالية: ") + Prefs.city(this).label() + Lang.s(" - اختيارك اليدوي يبقى محفوظًا ويتقدّم على الاقتراح التلقائي.")));
        final EditText box = searchBox(Lang.s("ابحث عن مدينة أو دولة..."));
        box.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, Lang.s("بحث"), 13);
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
        final GridLayout g = grid(5);
        content.addView(g);
        final String q = Cities.norm(filter);
        if (q.isEmpty()) {
            // Quick picks first; the full offline database (about
            // 300k places in 245 countries) is searched by name.
            content.addView(muted(Lang.s("ابحث بالعربية أو الإنجليزية في نحو 300 ألف مدينة وبلدة وقرية في 245 دولة، أو اختر من المدن الشائعة:")));
            java.util.List<View> items = new ArrayList<>();
            for (final Data.City c : Data.cities()) items.add(cityCard(c));
            addGridItems(g, items, 52);
            // v1.10.13: no 21MB database warm-up just for opening
            // this screen; it loads only on an actual search.
            return;
        }
        final TextView loading = muted(Lang.s("جارٍ البحث في قاعدة المدن..."));
        content.addView(loading);
        final int gen = gridGen;
        io.execute(new Runnable() {
            @Override public void run() {
              try {
                if (gen != gridGen) return; // superseded search: skip work
                Cities.load(MainActivity.this);
                final java.util.List<Data.City> found = new ArrayList<>();
                // Curated cities first (exact known names), then database.
                for (Data.City c : Data.cities()) {
                    if (Cities.norm(c.name + " " + c.country).contains(q)
                            || Cities.norm(Lang.s(c.name)).contains(q)) found.add(c);
                }
                for (Data.City c : Cities.search(filter, 120)) {
                    boolean dup = false;
                    for (Data.City e : found) {
                        if (Math.abs(e.lat - c.lat) < 0.05
                                && Math.abs(e.lon - c.lon) < 0.05) { dup = true; break; }
                    }
                    if (!dup) found.add(c);
                    if (found.size() >= 120) break;
                }
                ui.post(new Runnable() {
                    @Override public void run() {
                      try {
                        if (!"city".equals(currentScreen) || gen != gridGen) return;
                        loading.setText(found.isEmpty()
                                ? Lang.s("لا نتائج. جرّب اسمًا آخر أو اسم الدولة.")
                                : Lang.s("النتائج: ") + found.size()
                                  + (found.size() >= 120
                                     ? Lang.s(" (الأقرب والأكبر أولًا، دقّق البحث لنتائج أدق)") : ""));
                        // Create + add cards in small batches so the
                        // UI thread never builds 100+ ornate cards in
                        // one frame (ANR / memory spike on receivers).
                        final int[] next = {0};
                        final Runnable batch = new Runnable() {
                            @Override public void run() {
                              try {
                                if (gen != gridGen || !"city".equals(currentScreen)) return;
                                int end = Math.min(found.size(), next[0] + 40);
                                for (int i = next[0]; i < end; i++)
                                    addToGrid(g, cityCard(found.get(i)), 52);
                                next[0] = end;
                                if (end < found.size()) g.postDelayed(this, 30);
                              } catch (Throwable ignored) {}
                            }
                        };
                        batch.run();
                      } catch (Throwable ignored) {}
                    }
                });
              } catch (Throwable ignored) {
                // City search failure must never kill the app.
              }
            }
        });
    }

    private Button cityCard(final Data.City c) {
        String sub = c.displayCountry();
        if (c.admin != null && !c.admin.isEmpty()) sub = c.admin + " - " + sub;
        return cardButton(c.displayName(), sub, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setCity(MainActivity.this, c);
                Scheduler.scheduleAll(MainActivity.this);
                toast(Lang.s("تم اختيار ") + c.label());
                history.clear(); show("home", false);
            }
        });
    }

    private Button toggleButton(final String label, boolean value, final String prefKey) {
        final boolean[] state = {value};
        final Button b = Ui.button(this, label + ": " + (value ? Lang.s("مفعّل") : Lang.s("معطّل")), 13);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !state[0];
                state[0] = now;
                Prefs.setBool(MainActivity.this, prefKey, now);
                b.setText(label + ": " + (now ? Lang.s("مفعّل") : Lang.s("معطّل")));
                Scheduler.scheduleAll(MainActivity.this);
            }
        });
        return b;
    }


    /** Per-type popup controls (Ali v1.10.40): on/off,
     *  appearance interval and display duration for ONE
     *  popup type alone, each saved separately. */
    private void addPopupTypeControls(LinearLayout content, String key,
                                      String label, boolean on,
                                      String onPrefKey, boolean withInterval) {
        content.addView(toggleButton(label, on, onPrefKey),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                        Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        if (withInterval) {
            final int[] intervals = {10, 15, 30, 40, 60, 120};
            final String[] labels = new String[intervals.length];
            for (int i = 0; i < intervals.length; i++)
                labels[i] = Lang.s("كل ") + intervals[i] + Lang.s(" دقيقة");
            int idx = 3;
            for (int i = 0; i < intervals.length; i++)
                if (intervals[i] == Prefs.popupIntervalMin(this, key)) idx = i;
            final Button btn = Ui.button(this, label + " - "
                    + Lang.s("وقت الظهور: ") + labels[idx], 13);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(label + " - " + Lang.s("وقت الظهور"))
                            .setItems(labels, new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int which) {
                                    Prefs.setInt(MainActivity.this,
                                            "popup_interval_" + key, intervals[which]);
                                    btn.setText(label + " - " + Lang.s("وقت الظهور: ")
                                            + labels[which]);
                                    Scheduler.resetPopupType(MainActivity.this, key);
                                    Scheduler.scheduleAll(MainActivity.this);
                                }
                            }).show();
                }
            });
            content.addView(btn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        }
        final int[] durations = {10, 20, 30, 60};
        final String[] dLabels = new String[durations.length];
        for (int i = 0; i < durations.length; i++)
            dLabels[i] = durations[i] + Lang.s(" ثانية");
        int dIdx = 1;
        for (int i = 0; i < durations.length; i++)
            if (durations[i] == Prefs.popupDurationSecType(this, key)) dIdx = i;
        final Button dBtn = Ui.button(this, label + " - "
                + Lang.s("مدة الظهور: ") + dLabels[dIdx], 13);
        dBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(label + " - " + Lang.s("مدة الظهور"))
                        .setItems(dLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this,
                                        "popup_duration_" + key, durations[which]);
                                dBtn.setText(label + " - " + Lang.s("مدة الظهور: ")
                                        + dLabels[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(dBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
    }

    private void screenRamadan() {
        Ramadan.Info inf = Ramadan.info(this);
        content.addView(heading(Lang.s("العد التنازلي لرمضان")));
        LinearLayout panel = Ui.panel(this, true);
        panel.addView(Ui.text(this, inf.inRamadan ? Lang.s("شهر رمضان المبارك") : Lang.s("المتبقي على رمضان"), 18, Ui.GOLD, true));
        ramadanCountText = Ui.text(this, Ramadan.countdownText(inf), 30, Ui.TEXT, true);
        ramadanCountText.setGravity(Gravity.CENTER);
        panel.addView(ramadanCountText);
        panel.addView(Ui.text(this, Lang.s("الموعد المتوقع: ") + Ramadan.dateLabel(inf), 16, Ui.GOLD, false));
        panel.addView(muted(Lang.s("التاريخ متوقع وفق تقويم أم القرى وقد يختلف بيوم حسب رؤية الهلال وإعلان الجهة الرسمية في بلدك. يمكنك تعديله بيوم واحد من الإعدادات.")));
        int pct = Ramadan.progressPercent(inf);
        panel.addView(Ui.text(this, Lang.s("تقدّم العام الهجري نحو رمضان: ") + pct + "%", 15, Ui.TEXT, false));
        SeekBar progress = new SeekBar(this);
        progress.setMax(100); progress.setProgress(pct); progress.setEnabled(false);
        panel.addView(progress);
        content.addView(panel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        String[] dua = Ramadan.duaForToday();
        LinearLayout duaPanel = Ui.panel(this, false);
        ornament2(duaPanel);
        centerInBox(duaPanel, phoneMode ? 104 : 112);
        duaPanel.addView(centeredLine(Ui.text(this, Lang.s("دعاء وتشجيع اليوم"), 17, Ui.GOLD, true)));
        ramadanDuaText = Ui.text(this, dua[0], 19, Ui.TEXT, false);
        duaPanel.addView(centeredLine(ramadanDuaText));
        duaPanel.addView(centeredLine(muted(Lang.s(dua[1]))));
        content.addView(duaPanel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 6)));
        content.addView(muted(Lang.s("تكرار نوافذ العد التنازلي قابل للتحكم من الإعدادات: تلقائي (الافتراضي: أسبوعيًا مساء الجمعة 20:00، ويوميًا 20:00 قبل رمضان بـ30 يومًا)، ")
                + Lang.s("أو كل يوم في ساعة محددة، أو كل 10/15/30 دقيقة أو كل ساعة، أو إيقاف. كل ظهور يتضمن دعاءً لرمضان وحثًّا على فعل الخير والصدقات.")));
        Button adhkarBtn = Ui.button(this, Lang.s("فتح الأذكار والأدعية"), 13);
        adhkarBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("adhkar", true); }
        });
        content.addView(adhkarBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
    }


    // ---------- phone download QR + remote control (v1.10.4) ----------
    private static final String DOWNLOAD_QR_URL =
            "https://github.com/xconnapps/xconn-/releases/latest/download/XconnNoorQuranTV.apk";

    /**
     * QR panel, generated IMMEDIATELY and shown big (v1.10.13).
     * v1.10.12 moved generation onto the single background io
     * thread; when that thread was busy (recitations/city/
     * tracking/update fetch) the barcode simply never appeared
     * and only text showed — Ali: "why did you delete the
     * barcode?". Encoding a 37-module QR is tiny work, so it is
     * done synchronously here with size retries; any failure is
     * recorded (CrashLog) and the written link/code stays BELOW
     * the barcode, never instead of it.
     */
    private View qrPanel(final String content, int sizeDp, final String fallbackText) {
        LinearLayout holder = Ui.column(this);
        holder.setGravity(Gravity.CENTER_HORIZONTAL);
        // v1.10.15 (Ali: barcode does not show — put a barcode
        // generator): QrView draws the QR modules directly on
        // canvas, no Bitmap/ImageView path that silently failed
        // to appear on his receiver. Large, always visible; the
        // written link/code stays BELOW it, never instead of it.
        QrView qr = new QrView(this, content);
        qr.setContentDescription(Lang.s("باركود"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Ui.dp(this, sizeDp), Ui.dp(this, sizeDp));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        qr.setLayoutParams(lp);
        holder.addView(qr);
        if (qr.failed()) {
            TextView err = body(Lang.s("تعذّر توليد الباركود؛ استخدم الرابط أو الرمز المكتوب بدلًا منه."));
            err.setGravity(Gravity.CENTER);
            holder.addView(err);
        }
        TextView fallback = muted(fallbackText);
        fallback.setGravity(Gravity.CENTER);
        holder.addView(fallback);
        return holder;
    }

    private RemoteServer ensureRemoteServer() {
        if (remoteServer == null) {
            remoteServer = new RemoteServer(new RemoteServer.Listener() {
                @Override public String onStateRequest() { return buildStatePayload(); }
                @Override public String onSyncRequest(String payload) {
                    return handleSyncRequest(payload);
                }
                @Override public void onCommand(final String action, final String arg) {
                    ui.post(new Runnable() {
                        @Override public void run() { handleRemoteCommand(action, arg); }
                    });
                }
                @Override public void onClient(final String ip) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (remoteStatusView != null && "phone".equals(currentScreen)
                                    && remoteServer != null)
                                remoteStatusView.setText(Lang.s("الحالة: جوالات مرتبطة: ")
                                        + remoteServer.clientCount()
                                        + Lang.s(" — التحكم عند أول جوال مرتبط (")
                                        + remoteServer.controllerIp()
                                        + Lang.s(") والباقي يتابعون التلاوة والتتبّع فقط، وينتقل التحكم لمن بعده إن انفصل."));
                        }
                    });
                }
            }, Prefs.linkServerToken(this), Prefs.linkServerPin(this));
        }
        return remoteServer;
    }

    /**
     * Start the link/remote server on a background thread and persist
     * its credentials (v1.10.10 root fix). Binding the ServerSocket
     * and enumerating network interfaces are network operations:
     * doing them on the UI thread threw NetworkOnMainThreadException
     * (uncaught, since only IOException was handled) and closed the
     * app as soon as «التحكم والتحميل بالهاتف» opened on the
     * receiver. This never throws; failure is reported in-screen.
     */
    private void startRemoteServerAsync(final boolean refreshPhoneScreen) {
        final RemoteServer server;
        try { server = ensureRemoteServer(); }
        catch (Throwable t) { remoteStartFailed = true; return; }
        if (server.isRunning()) { remoteStartFailed = false; return; }
        if (remoteStartInFlight) return;
        remoteStartInFlight = true;
        remoteStartFailed = false;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try { ok = server.isRunning() || server.start(); }
                catch (Throwable ignored) { ok = false; }
                final boolean started = ok;
                ui.post(new Runnable() {
                    @Override public void run() {
                      try {
                        remoteStartInFlight = false;
                        remoteStartFailed = !started;
                        if (started) {
                            try { Prefs.setLinkServerCredentials(
                                    MainActivity.this, server.token(), server.pin()); }
                            catch (Throwable ignored) {}
                            // User left before pairing and link is not
                            // kept enabled: do not leave it running.
                            if (!"phone".equals(currentScreen)
                                    && server.lastClientIp().isEmpty()
                                    && !Prefs.linkServerEnabled(MainActivity.this))
                                server.stop();
                        }
                        if (refreshPhoneScreen && "phone".equals(currentScreen))
                            show("phone", false);
                      } catch (Throwable ignored) {
                        remoteStartInFlight = false;
                      }
                    }
                });
            }
        }, "xconn-remote-start");
        t.setDaemon(true);
        try { t.start(); }
        catch (Throwable e) { remoteStartInFlight = false; remoteStartFailed = true; }
    }

    /** Playback state for the paired phone app (v1.10.4 local link). */
    private String buildStatePayload() {
        StringBuilder sb = new StringBuilder();
        Api.Recitation r = Player.recitation();
        int surah = Player.surah();
        sb.append("playing=").append(Player.isPlaying() ? 1 : 0).append('\n');
        sb.append("preparing=").append(Player.isPreparing() ? 1 : 0).append('\n');
        sb.append("pos=").append(Player.position()).append('\n');
        sb.append("dur=").append(Player.duration()).append('\n');
        if (r != null && surah >= 1 && surah <= 114) {
            sb.append("surah=").append(surah).append('\n');
            sb.append("surah_name=").append(SyncData.enc(Data.SURAH_NAMES[surah - 1])).append('\n');
            sb.append("reciter=").append(SyncData.enc(r.reciterName)).append('\n');
            sb.append("code=").append(SyncData.enc(r.code)).append('\n');
            final String key = r.code + "|" + surah;
            // v1.10.22: phone polling must never start a tracking
            // load while audio is still fetching (v1.10.20 fix);
            // once audio is actually playing it may load, so the
            // phone still gets ayah tracking.
            if (!key.equals(trackKey) && Player.isPlaying()) {
                final Api.Recitation fr = r;
                final int fs = surah;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (!key.equals(trackKey) && Player.isPlaying())
                            loadTracking(fr, fs);
                    }
                });
            }
            boolean trackReady = key.equals(trackKey)
                    && trackWords != null && !trackWords.isEmpty();
            sb.append("track=").append(trackReady ? "ready"
                    : Player.isPlaying() ? "loading" : "waiting").append('\n');
            if (trackReady && trackNote != null)
                sb.append("track_note=").append(SyncData.enc(trackNote)).append('\n');
            int ayah = 0, word = 0;
            if (key.equals(trackKey) && trackWords != null && !trackWords.isEmpty()) {
                ayah = firstTrackAyah();
                if (trackTimings != null && !trackTimings.isEmpty()) {
                    int idx = Api.timingIndexAt(trackTimings, Player.position());
                    if (idx >= 0) {
                        ayah = trackTimings.get(idx).ayah;
                        word = wordInsideAyah(trackTimings.get(idx),
                                Player.position());
                    }
                }
                StringBuilder words = new StringBuilder();
                StringBuilder positions = new StringBuilder();
                for (Api.Word w : trackWords) {
                    if (w.ayah != ayah) continue;
                    if (words.length() > 0) { words.append('\u0001'); positions.append(','); }
                    words.append(w.text).append('\u0002')
                            .append(w.tajweed == null ? "" : w.tajweed);
                    positions.append(w.position);
                }
                if (words.length() == 0) ayah = 0;
                else {
                    sb.append("words=").append(SyncData.enc(words.toString())).append('\n');
                    sb.append("positions=").append(positions).append('\n');
                }
            }
            sb.append("ayah=").append(ayah).append('\n');
            sb.append("word=").append(word).append('\n');
        } else if (Player.isGeneric() && Player.genericTitle() != null) {
            sb.append("title=").append(SyncData.enc(Player.genericTitle())).append('\n');
        }
        return sb.toString();
    }

    /** Merge a phone sync payload into this device; return merged. */
    private String handleSyncRequest(String payload) {
        SyncData.Payload phone = SyncData.decode(payload);
        SyncData.Payload tv = Prefs.syncPayload(this);
        SyncData.Payload merged = SyncData.merge(phone, tv);
        Prefs.applySyncPayload(this, merged);
        ui.post(new Runnable() {
            @Override public void run() {
                updateHeader();
                try { Scheduler.scheduleAll(MainActivity.this); } catch (Exception ignored) {}
            }
        });
        return SyncData.encode(merged);
    }

    private void handleRemoteCommand(String action, String arg) {
        if (action == null) return;
        int key = -1;
        if ("up".equals(action)) key = KeyEvent.KEYCODE_DPAD_UP;
        else if ("down".equals(action)) key = KeyEvent.KEYCODE_DPAD_DOWN;
        else if ("left".equals(action)) key = KeyEvent.KEYCODE_DPAD_LEFT;
        else if ("right".equals(action)) key = KeyEvent.KEYCODE_DPAD_RIGHT;
        else if ("ok".equals(action)) key = KeyEvent.KEYCODE_DPAD_CENTER;
        else if ("back".equals(action)) key = KeyEvent.KEYCODE_BACK;
        if (key >= 0) {
            dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
        } else if ("playpause".equals(action)) {
            Player.savePosition(this);
            Player.toggle();
        } else if ("seekfwd".equals(action)) {
            int dur = Player.duration();
            int target = Player.position() + 10000;
            Player.seekTo(dur > 0 ? Math.min(target, dur) : target);
            lastTrackIndex = -2;
        } else if ("seekback".equals(action)) {
            Player.seekTo(Math.max(0, Player.position() - 10000));
            lastTrackIndex = -2;
        } else if ("volup".equals(action) || "voldown".equals(action)) {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    "volup".equals(action) ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI);
        } else if ("search".equals(action) && arg != null && !arg.trim().isEmpty()) {
            pendingRemoteSearch = arg.trim();
            show("search", true);
        } else if ("play".equals(action)) {
            // v1.10.22 test: phone chose reciter + surah directly.
            remotePlay(arg, ++remotePlaySeq, 0);
        }
    }

    /** Play a reciter/surah chosen on the paired phone, immediately
     *  and through the same working playback path as choosing it on
     *  this screen (detail fetch if needed, then Player.play, then
     *  the player screen whose tracking loads only after audio is
     *  actually playing). No resume dialog: the phone choice is a
     *  direct play order. Token protection is in RemoteServer. */
    private void remotePlay(final String arg, final int seq, final int attempt) {
        try {
            if (arg == null || seq == remotePlayDoneSeq) return;
            int sep = arg.lastIndexOf('|');
            if (sep <= 0) return;
            final String code = arg.substring(0, sep);
            final int surah = parseIntSafe(arg.substring(sep + 1));
            if (surah < 1 || surah > 114) return;
            if (recitations == null) {
                // Catalogue not loaded yet on this screen: load it,
                // then play. Both the callback and the delayed retry
                // funnel through remotePlayDoneSeq, so the choice
                // can never start twice.
                loadRecitations(new Runnable() {
                    @Override public void run() { remotePlay(arg, seq, attempt + 1); }
                });
                if (attempt < 8) ui.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (recitations != null) remotePlay(arg, seq, attempt + 1);
                    }
                }, 1500);
                return;
            }
            final Api.Recitation r = findRecitation(code);
            if (r == null) {
                try { CrashLog.appendMessage(this, "الربط بالهاتف",
                        "remote play: reciter not found, surah=" + surah); }
                catch (Throwable ignored) {}
                return;
            }
            remotePlayDoneSeq = seq;
            selectedRecitation = r; selectedSurah = surah;
            Player.savePosition(this);
            if (!r.detailLoaded) {
                show("player", true);
                io.execute(new Runnable() {
                    @Override public void run() {
                        try { Api.loadRecitationDetail(r); } catch (Throwable ignored) {}
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (selectedRecitation != r
                                        || selectedSurah != surah) return;
                                Player.play(MainActivity.this, r, surah);
                                show("player", false);
                            }
                        });
                    }
                });
                return;
            }
            Player.play(this, r, surah);
            show("player", true);
        } catch (Throwable t) {
            try { CrashLog.record(this, "تشغيل من الهاتف", t); }
            catch (Throwable ignored) {}
        }
    }

    private void screenPhone() {
        content.addView(heading(Lang.s("التحكم والتحميل بالهاتف")));
        content.addView(muted(Lang.s("يجب أن يكون الهاتف والرسيفر على نفس شبكة الواي فاي للتحكم. الباركودان يُولّدان داخل التطبيق دون إنترنت.")));
        RemoteServer server = ensureRemoteServer();
        try { server.ensureCredentials(); } catch (Throwable ignored) {}
        if (!server.isRunning() && !remoteStartFailed)
            startRemoteServerAsync(true);
        boolean started = server.isRunning();
        boolean starting = !started && remoteStartInFlight;
        LinearLayout row = Ui.row(this);
        if (phoneMode) row.setOrientation(LinearLayout.VERTICAL);
        // Download QR panel
        LinearLayout dl = Ui.panel(this, false);
        TextView dlTitle = Ui.text(this, Lang.s("تحميل التطبيق على الهاتف"), 14, Ui.GOLD, true);
        dlTitle.setGravity(Gravity.CENTER);
        dl.addView(dlTitle);
        dl.addView(qrPanel(DOWNLOAD_QR_URL, phoneMode ? 176 : 240,
                Lang.s("رابط التحميل: ") + DOWNLOAD_QR_URL));
        TextView dlText = body(Lang.s("امسح الباركود بكاميرا هاتفك لتحميل أحدث نسخة من التطبيق على هاتف أندرويد مباشرة، ثم ثبّتها."));
        dlText.setGravity(Gravity.CENTER);
        dl.addView(dlText);
        TextView dlUrl = muted(Lang.s("رابط التحميل: ") + DOWNLOAD_QR_URL);
        dlUrl.setGravity(Gravity.CENTER);
        dl.addView(dlUrl);
        row.addView(dl, stackLp(Ui.dp(this, 4)));
        // Pairing / remote panel
        LinearLayout rc = Ui.panel(this, false);
        TextView rcTitle = Ui.text(this, Lang.s("التحكم بالرسيفر من الهاتف"), 14, Ui.GOLD, true);
        rcTitle.setGravity(Gravity.CENTER);
        rc.addView(rcTitle);
        if (started) {
            rc.addView(qrPanel(server.pairingUrl(), phoneMode ? 176 : 240,
                    server.manualUrl() + "  PIN: \u2066" + server.pin() + "\u2069"));
            TextView pinText = Ui.text(this, Lang.s("رمز PIN: ") + "\u2066" + server.pin() + "\u2069", 20, Ui.GOLD, true);
            pinText.setGravity(Gravity.CENTER);
            rc.addView(pinText);
            TextView addr = body(Lang.s("امسح الباركود بهاتفك لفتح صفحة التحكم (أسهم، OK، رجوع، تشغيل/إيقاف، صوت، بحث) دون تثبيت أي تطبيق. أو افتح في متصفح الهاتف: ")
                    + server.manualUrl() + Lang.s(" وأدخل رمز PIN أعلاه.\n")
                    + Lang.s("لربط تطبيق الهاتف بهذه الشاشة (تتبّع الآية والمزامنة): افتح في تطبيق الهاتف الإعدادات ← الربط بالشاشة، وأدخل عنوان IP: ")
                    + "\u2066" + server.localIp() + "\u2069" + Lang.s(" ورمز PIN أعلاه."));
            addr.setGravity(Gravity.CENTER);
            rc.addView(addr);
            remoteStatusView = muted(server.clientCount() == 0
                    ? Lang.s("الحالة: بانتظار اقتران الهاتف — عنوان الرسيفر على الشبكة: ") + "\u2066" + server.localIp() + "\u2069"
                    : Lang.s("الحالة: جوالات مرتبطة: ") + server.clientCount()
                            + Lang.s(" — التحكم عند أول جوال مرتبط (")
                            + server.controllerIp()
                            + Lang.s(") والباقي يتابعون التلاوة والتتبّع فقط، وينتقل التحكم لمن بعده إن انفصل."));
            remoteStatusView.setGravity(Gravity.CENTER);
            rc.addView(remoteStatusView);
        } else if (starting) {
            TextView pinText = Ui.text(this, Lang.s("رمز PIN: ") + "\u2066" + server.pin() + "\u2069", 20, Ui.GOLD, true);
            pinText.setGravity(Gravity.CENTER);
            rc.addView(pinText);
            remoteStatusView = body(Lang.s("جارٍ بدء خادم التحكم بالهاتف..."));
            remoteStatusView.setGravity(Gravity.CENTER);
            rc.addView(remoteStatusView);
        } else {
            remoteStatusView = body(Lang.s("تعذّر بدء خادم التحكم؛ تأكد أن الرسيفر متصل بالواي فاي ثم أعد فتح هذه الشاشة."));
            rc.addView(remoteStatusView);
            Button retryBtn = Ui.button(this, Lang.s("إعادة المحاولة"), 13);
            retryBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    remoteStartFailed = false;
                    show("phone", false);
                }
            });
            rc.addView(retryBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    Ui.dp(MainActivity.this, phoneMode ? 50 : 40), Ui.dp(MainActivity.this, 3)));
        }
        row.addView(rc, stackLp(Ui.dp(this, 4)));
        content.addView(row);
        if (started) {
            final Button keepBtn = Ui.button(this,
                    Lang.s("إبقاء الربط بالهاتف مفعّلًا أثناء فتح التطبيق: ")
                            + (Prefs.linkServerEnabled(this) ? Lang.s("مفعّل") : Lang.s("معطّل")), 13);
            keepBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean on = !Prefs.linkServerEnabled(MainActivity.this);
                    Prefs.setLinkServerEnabled(MainActivity.this, on);
                    if (on) startRemoteServerAsync(true);
                    keepBtn.setText(Lang.s("إبقاء الربط بالهاتف مفعّلًا أثناء فتح التطبيق: ")
                            + (on ? Lang.s("مفعّل") : Lang.s("معطّل")));
                    toast(on ? Lang.s("سيبقى الربط يعمل أثناء فتح التطبيق حتى توقفه")
                            : Lang.s("سيتوقف الربط عند مغادرة هذه الشاشة قبل اقتران هاتف"));
                }
            });
            content.addView(keepBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
            Button stopBtn = Ui.button(this, Lang.s("إيقاف الربط والتحكم من الهاتف"), 13);
            stopBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (remoteServer != null) remoteServer.stop(true);
                    Prefs.clearLinkServerCredentials(MainActivity.this);
                    Prefs.setLinkServerEnabled(MainActivity.this, false);
                    remoteServer = null;
                    remoteStartFailed = false;
                    toast(Lang.s("أُوقف الربط بالهاتف وأُلغي اقتران الهواتف السابقة"));
                    show("phone", false);
                }
            });
            content.addView(stopBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
            content.addView(muted(Lang.s("الأمان: لا بيانات ولا أوامر دون رمز الاقتران العشوائي داخل الباركود أو رمز PIN (يُقفل إدخال PIN دقيقة بعد 5 محاولات خاطئة). يتوقف الخادم عند الضغط على إيقاف (ويلغي اقتران الهواتف السابقة) أو الخروج من التطبيق أو بعد ساعتين دون أي استخدام. إذا فعّلت إبقاء الربط يبقى يعمل أثناء فتح التطبيق وتنقّلك فيه، ويبدأ تلقائيًا عند فتح التطبيق.")));
        }
    }

    // ---------- local phone↔TV link: phone side (v1.10.4) ----------
    private void screenLink() {
        content.addView(heading(Lang.s("الربط بالشاشة")));
        final String ip = Prefs.linkIp(this);
        final String token = Prefs.linkToken(this);
        if (token.isEmpty()) {
            content.addView(body(Lang.s("اربط هاتفك بالرسيفر وهو على نفس شبكة الواي فاي لتتبّع الآية الجارية على الشاشة والتحكم بالتلاوة ومزامنة المفضلة ومواضع المتابعة والمدينة وطريقة حساب المواقيت. بدون حساب وبدون خادم خارجي.")));
            content.addView(muted(Lang.s("على الرسيفر افتح: الإعدادات ← التحكم والتحميل بالهاتف، وفعّل «إبقاء الربط بالهاتف مفعّلًا»، ثم أدخل هنا عنوان IP ورمز PIN الظاهرين على الشاشة.")));
            final EditText ipBox = searchBox(Lang.s("عنوان IP الرسيفر (مثال 192.168.1.10)"));
            ipBox.setText(ip);
            ipBox.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
            content.addView(ipBox, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 4)));
            final EditText pinBox = searchBox(Lang.s("رمز PIN الظاهر على الشاشة"));
            pinBox.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            content.addView(pinBox, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 4)));
            linkStatusView = muted("");
            content.addView(linkStatusView);
            Button pairBtn = Ui.button(this, Lang.s("اقتران بالشاشة"), 14);
            pairBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    final String ipIn = ipBox.getText().toString().trim();
                    final String pinIn = pinBox.getText().toString().trim();
                    if (ipIn.isEmpty() || pinIn.isEmpty()) {
                        toast(Lang.s("أدخل عنوان IP ورمز PIN الظاهرين على الشاشة"));
                        return;
                    }
                    if (linkStatusView != null) linkStatusView.setText(Lang.s("جارٍ الاقتران بالشاشة..."));
                    new Thread(new Runnable() {
                        @Override public void run() {
                            try {
                                String tk = LinkClient.pair(ipIn, pinIn,
                                        Prefs.linkClientId(MainActivity.this));
                                Prefs.setLink(MainActivity.this, ipIn, tk);
                                linkRole = LinkClient.pairRole();
                                final String result = "viewer".equals(linkRole)
                                        ? Lang.s("أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل")
                                        : doLinkSync(ipIn, tk);
                                ui.post(new Runnable() {
                                    @Override public void run() {
                                        toast(Lang.s("تم الاقتران بالشاشة"));
                                        show("link", false);
                                        if (linkSyncView != null) linkSyncView.setText(result);
                                    }
                                });
                            } catch (final LinkClient.LinkException e) {
                                ui.post(new Runnable() {
                                    @Override public void run() {
                                        if (linkStatusView != null)
                                            linkStatusView.setText(linkErrorText(e));
                                    }
                                });
                            } catch (Throwable ignored) {}
                        }
                    }).start();
                }
            });
            content.addView(pairBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 56), Ui.dp(this, 4)));
            return;
        }
        linkStatusView = body(Lang.s("مرتبط بالشاشة على العنوان: ") + ip);
        content.addView(linkStatusView);
        linkRoleView = body(Lang.s("يمكن ارتباط أكثر من جوال بنفس الشاشة للمتابعة معًا؛ التحكم عند أول جوال مرتبط، والباقي يتابعون التلاوة والتتبّع فقط، وينتقل التحكم لمن بعده إن انفصل."));
        content.addView(linkRoleView);
        content.addView(heading(Lang.s("الآن على الشاشة")));
        linkNowView = body(Lang.s("جارٍ جلب حالة الشاشة..."));
        content.addView(linkNowView);
        linkAyahView = Ui.text(this, "", 21,
                Prefs.tajweedOn(this) ? Ui.TEXT : Color.WHITE, false);
        Fonts.applyQuran(linkAyahView);
        linkAyahView.setGravity(Gravity.CENTER);
        linkAyahView.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        linkAyahView.setBackgroundResource(R.drawable.panel_bg);
        content.addView(linkAyahView, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 4)));
        LinearLayout ctl = Ui.row(this);
        Button back10 = Ui.button(this, Lang.s("ترجيع 10 ثوانٍ"), 13);
        linkBackBtn = back10;
        back10.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendLinkCommand("seekback"); }
        });
        linkPlayBtn = Ui.button(this, Lang.s("تشغيل / إيقاف"), 14);
        linkPlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendLinkCommand("playpause"); }
        });
        Button fwd10 = Ui.button(this, Lang.s("تقديم 10 ثوانٍ"), 13);
        linkFwdBtn = fwd10;
        fwd10.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendLinkCommand("seekfwd"); }
        });
        ctl.addView(back10, Ui.weightLp(1, Ui.dp(this, 3)));
        ctl.addView(linkPlayBtn, Ui.weightLp(1, Ui.dp(this, 3)));
        ctl.addView(fwd10, Ui.weightLp(1, Ui.dp(this, 3)));
        content.addView(ctl);
        // v1.10.22 test (Ali): change reciter and surah directly
        // from the phone; the screen plays the choice immediately.
        // Current reciter/surah and tracking state are shown above
        // in «الآن على الشاشة» and the ayah box.
        content.addView(heading(Lang.s("تشغيل على الشاشة من الجوال")));
        content.addView(muted(Lang.s("اختر قارئًا وسورة وسيتم تشغيلها على الشاشة فورًا.")));
        Button chooseBtn = Ui.button(this,
                Lang.s("اختر القارئ والسورة للتشغيل على الشاشة"), 14);
        linkChooseBtn = chooseBtn;
        chooseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("linkReciters", true); }
        });
        content.addView(chooseBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, 56), Ui.dp(this, 4)));
        content.addView(heading(Lang.s("المزامنة")));
        content.addView(muted(Lang.s("المفضلة: اتحاد الهاتف والشاشة دون حذف. مواضع المتابعة: الأحدث يفوز. المدينة وطريقة الحساب والعصر: آخر تعديل يفوز، وعند التعادل تفوز الشاشة.")));
        linkSyncView = muted("");
        content.addView(linkSyncView);
        Button syncBtn = Ui.button(this, Lang.s("مزامنة الآن"), 14);
        linkSyncBtn = syncBtn;
        syncBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runLinkSync(true); }
        });
        content.addView(syncBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 56), Ui.dp(this, 4)));
        Button unlinkBtn = Ui.button(this, Lang.s("قطع الربط بالشاشة"), 13);
        unlinkBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.clearLink(MainActivity.this);
                toast(Lang.s("قُطع الربط بالشاشة"));
                show("link", false);
            }
        });
        content.addView(unlinkBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 56), Ui.dp(this, 4)));
        runLinkSync(false);
        startLinkPolling();
    }

    /** Phone: pick a reciter to play on the linked screen. */
    private void screenLinkReciters(final String filter) {
        content.addView(heading(Lang.s("اختر قارئًا للتشغيل على الشاشة")));
        content.addView(muted(Lang.s("القرّاء من السبيل وسورة قرآن، وكل قراءات السبيل ورواياته تلاوات مستقلة - ابحث باسم القارئ أو الرواية")));
        final EditText search = searchBox(Lang.t(this, "search_reciter"));
        search.setText(filter);
        LinearLayout row = Ui.row(this);
        Button go = Ui.button(this, Lang.s("بحث"), 13);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                currentScreen = "linkReciters";
                content.removeAllViews();
                screenLinkReciters(search.getText().toString());
            }
        });
        row.addView(search, Ui.weightLp(3, Ui.dp(this, 6)));
        row.addView(go, Ui.weightLp(1, Ui.dp(this, 6)));
        content.addView(row);
        addSearchTools(search, new Runnable() {
            @Override public void run() {
                currentScreen = "linkReciters";
                content.removeAllViews();
                screenLinkReciters(search.getText().toString());
            }
        });
        final LinearLayout holder = Ui.column(this);
        content.addView(holder);
        fillLinkReciters(holder, filter);
    }

    private void fillLinkReciters(final LinearLayout holder, final String filter) {
        gridGen++;
        holder.removeAllViews();
        if (recitations == null) {
            holder.addView(body(recitationsError != null ? recitationsError
                    : Lang.s("جارٍ تحميل قائمة القرّاء...")));
            if (recitationsError != null) {
                Button retry = Ui.button(this, Lang.s("إعادة المحاولة"), 13);
                retry.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        recitationsError = null;
                        loadRecitations(new Runnable() {
                            @Override public void run() { fillLinkReciters(holder, filter); }
                        });
                        fillLinkReciters(holder, filter);
                    }
                });
                holder.addView(retry);
            } else {
                loadRecitations(new Runnable() {
                    @Override public void run() {
                        if ("linkReciters".equals(currentScreen))
                            fillLinkReciters(holder, filter);
                    }
                });
            }
            return;
        }
        String q = Api.normalize(filter);
        GridLayout g = grid(5);
        int shown = 0;
        java.util.List<View> items = new ArrayList<>();
        for (final Api.Recitation r : recitations) {
            if (!q.isEmpty() && !Api.normalize(r.searchText()).contains(q)) continue;
            shown++;
            items.add(cardButton(r.reciterName, r.subLabel(), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    linkRecitation = r;
                    show("linkSurahs", true);
                }
            }));
        }
        addGridItems(g, items, 54);
        holder.addView(muted(Lang.t(this, "results") + ": " + shown
                + " / " + recitations.size()), 0);
        holder.addView(g);
    }

    /** Phone: pick a surah of the chosen reciter; tapping it sends
     *  the choice to the linked screen, which plays it at once. */
    private void screenLinkSurahs() {
        final Api.Recitation r = linkRecitation;
        if (r == null) { show("linkReciters", false); return; }
        content.addView(heading(Lang.s("اختر سورة للتشغيل على الشاشة")));
        content.addView(heading(r.reciterName));
        content.addView(muted(r.subLabel()));
        if (!r.detailLoaded) {
            content.addView(body(Lang.s("جارٍ جلب سور القارئ من مصدره...")));
            io.execute(new Runnable() {
                @Override public void run() {
                    try { Api.loadRecitationDetail(r); } catch (Throwable ignored) {}
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if ("linkSurahs".equals(currentScreen)
                                    && linkRecitation == r)
                                show("linkSurahs", false);
                        }
                    });
                }
            });
            return;
        }
        if (r.surahs.isEmpty()) {
            content.addView(body(Lang.s("تعذّر جلب سور هذا القارئ من مصدره. تحقق من الإنترنت ثم ارجع وحاول مرة أخرى.")));
            return;
        }
        GridLayout g = grid(8);
        java.util.List<View> items = new ArrayList<>();
        for (final Integer n : r.surahs) {
            items.add(surahCardButton(n + ". " + Lang.surahName(n),
                    Data.AYAH_COUNTS[n - 1] + Lang.s(" آية"), new View.OnClickListener() {
                        @Override public void onClick(View v) { sendLinkPlay(r, n); }
                    }));
        }
        addGridItems(g, items, 50);
        content.addView(g);
    }

    /** Send the phone's reciter+surah choice to the linked screen
     *  over the existing token-protected command channel, then
     *  return to the link screen where the current reciter, surah
     *  and tracking state keep updating every second. */
    private void sendLinkPlay(final Api.Recitation r, final int surah) {
        final String ip = Prefs.linkIp(this);
        final String token = Prefs.linkToken(this);
        if (token.isEmpty()) {
            toast(Lang.s("اربط هاتفك بالشاشة أولًا"));
            show("link", false);
            return;
        }
        if ("viewer".equals(linkRole)) {
            toast(Lang.s("أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل"));
            show("link", false);
            return;
        }
        toast(Lang.s("جارٍ إرسال الاختيار إلى الشاشة..."));
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinkClient.command(ip, token, "play", r.code + "|" + surah,
                            Prefs.linkClientId(MainActivity.this));
                    ui.post(new Runnable() {
                        @Override public void run() {
                            toast(Lang.s("تم إرسال الاختيار إلى الشاشة") + ": "
                                    + Lang.surahName(surah) + " — " + r.reciterName);
                            show("link", false);
                        }
                    });
                } catch (final LinkClient.LinkException e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            toast(linkErrorText(e));
                            show("link", false);
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }).start();
    }

    private String linkErrorText(LinkClient.LinkException e) {
        if (e.getMessage() != null && e.getMessage().contains("viewer"))
            return Lang.s("أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل");
        if (e.status == 403) return Lang.s("رفضت الشاشة الاقتران: تأكد من رمز PIN، أو أعد الاقتران إذا أُوقف الربط من الشاشة.");
        if (e.status == 429) return Lang.s("محاولات كثيرة خاطئة؛ انتظر دقيقة ثم حاول مجددًا.");
        return Lang.s("تعذّر الوصول للشاشة؛ تأكد أن الهاتف والرسيفر على نفس الواي فاي وأن الربط مفعّل على الشاشة وأن عنوان IP صحيح.");
    }

    /** Sync now (blocking; call off the UI thread). Returns Arabic result. */
    private String doLinkSync(String ip, String token) throws LinkClient.LinkException {
        SyncData.Payload mine = Prefs.syncPayload(this);
        String mergedText = LinkClient.sync(ip, token, SyncData.encode(mine),
                Prefs.linkClientId(this));
        SyncData.Payload merged = SyncData.decode(mergedText);
        Prefs.applySyncPayload(this, merged);
        int resumeCount = 0;
        for (SyncData.Resume r : merged.resume.values()) if (r.ms >= 0) resumeCount++;
        String source = "phone".equals(merged.settingsSource)
                ? Lang.s("المدينة وطريقة الحساب من الهاتف (آخر تعديل)")
                : Lang.s("المدينة وطريقة الحساب من الشاشة");
        return Lang.s("تمت المزامنة: المفضلة ") + merged.favorites.size()
                + Lang.s("، مواضع المتابعة ") + resumeCount + Lang.s("، ") + source + ".";
    }

    private void runLinkSync(final boolean announce) {
        final String ip = Prefs.linkIp(this);
        final String token = Prefs.linkToken(this);
        if (token.isEmpty()) return;
        if ("viewer".equals(linkRole)) {
            if (linkSyncView != null) linkSyncView.setText(
                    Lang.s("أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل"));
            return;
        }
        if (linkSyncView != null) linkSyncView.setText(Lang.s("جارٍ المزامنة مع الشاشة..."));
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final String result = doLinkSync(ip, token);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (linkSyncView != null) linkSyncView.setText(result);
                            updateHeader();
                            try { Scheduler.scheduleAll(MainActivity.this); }
                            catch (Exception ignored) {}
                            if (announce) toast(Lang.s("تمت المزامنة مع الشاشة"));
                        }
                    });
                } catch (final LinkClient.LinkException e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (linkSyncView != null)
                                linkSyncView.setText(Lang.s("فشلت المزامنة: ") + linkErrorText(e));
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }).start();
    }

    private void sendLinkCommand(final String action) {
        final String ip = Prefs.linkIp(this);
        final String token = Prefs.linkToken(this);
        if (token.isEmpty()) return;
        if ("viewer".equals(linkRole)) {
            toast(Lang.s("أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل"));
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    LinkClient.command(ip, token, action, "",
                            Prefs.linkClientId(MainActivity.this));
                    pollLinkStateOnce();
                } catch (final LinkClient.LinkException e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (linkStatusView != null)
                                linkStatusView.setText(linkErrorText(e));
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }).start();
    }

    private void startLinkPolling() {
        if (linkPolling) return;
        linkPolling = true;
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (!"link".equals(currentScreen) || !activityResumed) {
                    linkPolling = false; return;
                }
                try {
                    if (activityResumed) {
                        new Thread(new Runnable() {
                            @Override public void run() {
                                try { pollLinkStateOnce(); }
                                catch (Throwable ignored) {}
                            }
                        }).start();
                    }
                } catch (Throwable ignored) {}
                ui.postDelayed(this, 1000);
            }
        }, 300);
    }

    private void pollLinkStateOnce() {
        if (!linkPollBusy.compareAndSet(false, true)) return;
        try {
            String ip = Prefs.linkIp(this);
            String token = Prefs.linkToken(this);
            if (token.isEmpty()) return;
            final String state = LinkClient.state(ip, token,
                    Prefs.linkClientId(this));
            ui.post(new Runnable() {
                @Override public void run() { renderLinkState(state); }
            });
        } catch (final LinkClient.LinkException e) {
            ui.post(new Runnable() {
                @Override public void run() {
                    if ("link".equals(currentScreen) && linkNowView != null)
                        linkNowView.setText(linkErrorText(e));
                }
            });
        } catch (Throwable ignored) {
        } finally {
            linkPollBusy.set(false);
        }
    }

    private void renderLinkState(String state) {
        if (!"link".equals(currentScreen) || linkNowView == null) return;
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (String line : state.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) m.put(line.substring(0, eq), line.substring(eq + 1));
        }
        // Multi-phone role (v1.10.27): update banner + controls.
        String role = m.get("role");
        if (role != null && !role.isEmpty()) {
            boolean becameController = "controller".equals(role)
                    && "viewer".equals(linkRole);
            linkRole = role;
            boolean viewer = "viewer".equals(role);
            if (linkRoleView != null) {
                int clients = parseIntSafe(m.get("clients"));
                linkRoleView.setText(viewer
                        ? Lang.s("أنت تتابع فقط؛ التحكم عند أول جوال مرتبط وينتقل إليك إن انفصل")
                                + (clients > 1 ? " (" + clients + ")" : "")
                        : Lang.s("أنت المتحكم بالشاشة الآن")
                                + (clients > 1
                                        ? Lang.s(" — وهناك جوالات أخرى تتابع معك") + " (" + clients + ")"
                                        : ""));
            }
            if (linkPlayBtn != null) linkPlayBtn.setEnabled(!viewer);
            if (linkBackBtn != null) linkBackBtn.setEnabled(!viewer);
            if (linkFwdBtn != null) linkFwdBtn.setEnabled(!viewer);
            if (linkChooseBtn != null) linkChooseBtn.setEnabled(!viewer);
            if (linkSyncBtn != null) linkSyncBtn.setEnabled(!viewer);
            if (becameController)
                toast(Lang.s("أنت المتحكم بالشاشة الآن"));
        }
        boolean playing = "1".equals(m.get("playing"));
        boolean preparing = "1".equals(m.get("preparing"));
        int pos = parseIntSafe(m.get("pos")), dur = parseIntSafe(m.get("dur"));
        if (linkPlayBtn != null)
            linkPlayBtn.setText(preparing ? Lang.s("جارٍ التحميل...") : playing ? Lang.s("إيقاف") : Lang.s("تشغيل"));
        String surahName = SyncData.dec(m.get("surah_name"));
        if (!surahName.isEmpty()) {
            int surahNum = parseIntSafe(m.get("surah"));
            String trackState = m.get("track");
            String trackLine = "ready".equals(trackState)
                    ? Lang.s("التتبّع يعمل")
                    : "loading".equals(trackState)
                    ? Lang.s("جارٍ تحميل التتبّع")
                    : Lang.s("التتبّع يبدأ بعد عمل الصوت");
            String trackNoteText = SyncData.dec(m.get("track_note"));
            if (!trackNoteText.isEmpty()) trackLine += " — " + trackNoteText;
            linkNowView.setText(Lang.s("سورة ") + (surahNum >= 1 && surahNum <= 114 ? Lang.surahName(surahNum) : surahName) + " — " + SyncData.dec(m.get("reciter"))
                    + "\n" + (playing ? Lang.s("يعمل الآن") : preparing ? Lang.s("جارٍ التحميل") : Lang.s("متوقف"))
                    + "  •  " + fmtTime(pos) + " / " + fmtTime(dur)
                    + "\n" + trackLine);
            int ayah = parseIntSafe(m.get("ayah"));
            int word = parseIntSafe(m.get("word"));
            String wordsRaw = SyncData.dec(m.get("words"));
            if (ayah > 0 && !wordsRaw.isEmpty() && linkAyahView != null) {
                String[] words = wordsRaw.split("\u0001", -1);
                String[] positions = m.get("positions") == null
                        ? new String[0] : m.get("positions").split(",", -1);
                SpannableStringBuilder ssb = new SpannableStringBuilder();
                int hlStart = -1, hlEnd = -1;
                boolean tajweed = Prefs.tajweedOn(this);
                for (int i = 0; i < words.length; i++) {
                    if (ssb.length() > 0) ssb.append(' ');
                    int start = ssb.length();
                    String[] parts = words[i].split("\u0002", -1);
                    if (tajweed && parts.length > 1 && !parts[1].isEmpty())
                        Tajweed.appendPlain(ssb, parts[0], parts[1],
                                i == words.length - 1);
                    else ssb.append(parts[0]);
                    if (word > 0 && i < positions.length
                            && parseIntSafe(positions[i]) == word) {
                        hlStart = start; hlEnd = ssb.length();
                    }
                }
                ssb.append("  ﴿").append(String.valueOf(ayah)).append("﴾");
                if (hlStart >= 0 && hlEnd > hlStart) {
                    ssb.setSpan(new BackgroundColorSpan(Color.parseColor("#FFD600")),
                            hlStart, hlEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#000000")),
                            hlStart, hlEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ssb.setSpan(new StyleSpan(Typeface.BOLD), hlStart, hlEnd,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                linkAyahView.setText(ssb);
            } else if (linkAyahView != null) {
                linkAyahView.setText(Lang.s("جارٍ تحميل تتبّع الآية من الشاشة..."));
            }
        } else if (m.get("title") != null && !m.get("title").isEmpty()) {
            linkNowView.setText(SyncData.dec(m.get("title")) + "\n"
                    + (playing ? Lang.s("يعمل الآن") : Lang.s("متوقف"))
                    + "  •  " + fmtTime(pos) + " / " + fmtTime(dur));
            if (linkAyahView != null) linkAyahView.setText("");
        } else {
            linkNowView.setText(Lang.s("لا تلاوة تعمل على الشاشة الآن. شغّل سورة على الرسيفر وستظهر هنا مع تتبّع الآية."));
            if (linkAyahView != null) linkAyahView.setText("");
        }
    }

    private int parseIntSafe(String s) {
        try { return s == null ? 0 : Integer.parseInt(s.trim()); }
        catch (Exception e) { return 0; }
    }

    private void screenSettings() {
        content.addView(heading(Lang.t(this, "settings")));
        // v1.10.6: QR entry first in Settings, no hidden scrolling.
        Button phoneTopBtn = Ui.button(this, Lang.s("التحكم والتحميل بالهاتف (باركود)"), 14);
        Ui.accent(phoneTopBtn);
        phoneTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show("phone", true); }
        });
        content.addView(phoneTopBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 56 : 48), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("امسح الباركود بهاتفك لتحميل التطبيق على هاتف أندرويد، أو للتحكم بالرسيفر من الهاتف وهو على نفس شبكة الواي فاي.")));
        // v1.10.47 (Ali): default follows the device language
        // automatically; a manual choice stays saved and wins.
        final String[] langCodes = {"auto", "ar", "en", "fr"};
        final String[] langLabels = {Lang.s("حسب لغة الجهاز (تلقائي)"),
                "العربية", "English", "Français"};
        final Button langBtn = Ui.button(this,
                Lang.t(this, "language") + ": " + (Lang.isAuto(this)
                        ? Lang.s("حسب لغة الجهاز (تلقائي)") + " (" + Lang.name(Lang.code(this)) + ")"
                        : Lang.name(Lang.code(this))), 13);
        langBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.t(MainActivity.this, "language"))
                        .setItems(langLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Lang.setChoice(MainActivity.this, langCodes[which]);
                                history.clear();
                                Lang.code(MainActivity.this);
                                recitations = null; recitationsError = null;
                                try { Scheduler.scheduleAll(MainActivity.this); } catch (Exception ignored) {}
                                buildShell();
                                show("settings", false);
                            }
                        }).show();
            }
        });
        content.addView(langBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("لغة التطبيق تتبع لغة الجهاز تلقائيًا، واختيارك اليدوي هنا يبقى محفوظًا ويتقدّم عليها. اللغات المتاحة: العربية والإنجليزية والفرنسية.")));
        content.addView(muted(Lang.s("عند اختيار الإنجليزية أو الفرنسية تظهر ترجمة الآية أثناء التلاوة والقراءة، وترجمة الأذكار بجانب النص العربي حيث توفرت.")));
        final Button animBtn = Ui.button(this,
                Lang.s("الزخارف الذهبية المتحركة: ") + (Prefs.animationOn(this) ? Lang.s("مفعّلة") : Lang.s("معطّلة")), 16);
        animBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Prefs.animationOn(MainActivity.this);
                Prefs.setBool(MainActivity.this, "animation_on", on);
                animBtn.setText(Lang.s("الزخارف الذهبية المتحركة: ") + (on ? Lang.s("مفعّلة") : Lang.s("معطّلة")));
                if (ornamentView != null) ornamentView.refreshAnimation();
                toast(on ? Lang.s("تم تفعيل حركة الزخارف") : Lang.s("تم إيقاف حركة الزخارف"));
            }
        });
        content.addView(animBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("حركة بطيئة خفيفة للزخارف الإسلامية الذهبية على الخلفية السوداء؛ عطّلها إن لاحظت بطئًا على الرسيفر.")));
        content.addView(heading(Lang.s("معلومات التطبيق")));
        TextView sadaqah = Ui.text(this, Lang.s("صدقة جارية عن أبي وأمي وإخوتي"), 17, Ui.GOLD, true);
        sadaqah.setGravity(Gravity.CENTER);
        content.addView(sadaqah);
        content.addView(body(GateMonitor.summaryArabic(this)));
        // v1.10.27 (Ali): «آخر خطأ مسجل» removed from Settings /
        // app info — it annoyed him. Silent internal logging
        // (CrashLog) stays for later diagnosis if ever needed.
        content.addView(muted(Lang.s("التطبيق متاح للجميع ويعمل على جميع الأجهزة دون حصر على جهاز معين.")));
        if (phoneMode) {
            Button linkBtn = Ui.button(this, Lang.s("الربط بالشاشة (تتبّع ومزامنة)"), 13);
            linkBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { show("link", true); }
            });
            content.addView(linkBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 56), Ui.dp(this, 3)));
            content.addView(muted(Lang.s("اربط هاتفك بالرسيفر على نفس الواي فاي: تتبّع الآية الجارية على الشاشة، وتحكّم بالتلاوة، ومزامنة المفضلة ومواضع المتابعة والمدينة وطريقة الحساب.")));
        }
        content.addView(heading(Lang.s("التحديثات")));
        content.addView(body(Lang.s("الإصدار الحالي: ") + Updater.currentVersionName(this)
                + " (" + Updater.currentVersionCode(this) + ")"));
        final Button updateAutoBtn = Ui.button(this,
                Lang.s("التحقق التلقائي من التحديثات: ") + (Updater.autoOn(this) ? Lang.s("مفعّل") : Lang.s("معطّل")), 15);
        updateAutoBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Updater.autoOn(MainActivity.this);
                Updater.setAutoOn(MainActivity.this, on);
                updateAutoBtn.setText(Lang.s("التحقق التلقائي من التحديثات: ") + (on ? Lang.s("مفعّل") : Lang.s("معطّل")));
                toast(on ? Lang.s("سيتحقق التطبيق من التحديثات تلقائيًا عند التشغيل وفي الواجهة الرئيسية")
                        : Lang.s("أُوقف التحقق التلقائي؛ يمكنك التحقق يدويًا في أي وقت"));
            }
        });
        content.addView(updateAutoBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        Button updateCheckBtn = Ui.button(this, Lang.s("التحقق من التحديثات الآن"), 13);
        updateCheckBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { checkForUpdates(true); }
        });
        content.addView(updateCheckBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        updateStatusView = muted(updateStatusText());
        content.addView(updateStatusView);
        content.addView(muted(Lang.s("يتحقق التطبيق عبر الإنترنت من مستودع GitHub الرسمي (xconnapps/xconn-) ")
                + Lang.s("عند كل تشغيل وعند العودة للواجهة الرئيسية وكل 15 دقيقة أثناء فتح التطبيق إن كان التحقق التلقائي مفعّلًا، وتظهر نافذة التحديث في الواجهة الرئيسية تلقائيًا. ")
                + Lang.s("عند توفر إصدار جديد تظهر نافذة بجميع إضافاته ومميزاته، ويمكنك تنزيله وتثبيته من داخل التطبيق مباشرة.")));
        content.addView(heading(Lang.s("المدينة ومواقيت الصلاة")));
        Button cityBtn = Ui.button(this, Lang.s("المدينة: ") + Prefs.city(this).label() + Lang.s("  (تعديل يدوي)"), 13);
        cityBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { show("city", true); } });
        content.addView(cityBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        final TextView ipCityStatus = muted(Prefs.citySource(this).isEmpty()
                ? Lang.s("تحديد المدينة تلقائيًا من عنوان IP لاتصال الإنترنت (قد يخطئ مع VPN أو مزوّد الإنترنت؛ التعديل اليدوي يبقى متاحًا دائمًا).")
                : Prefs.citySource(this));
        Button ipCityBtn = Ui.button(this, Lang.s("تحديد المدينة تلقائيًا من الإنترنت"), 13);
        ipCityBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ipCityStatus.setText(Lang.s("جارٍ تحديد المدينة من الإنترنت..."));
                io.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            final Api.IpCity r = Api.ipCity();
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    Prefs.setCity(MainActivity.this, r.city);
                                    String src = Lang.s("تم تحديد المدينة من الإنترنت: ") + r.city.label()
                                            + Lang.s(" (المصدر: ") + r.source + ")";
                                    Prefs.setCitySource(MainActivity.this, src);
                                    ipCityStatus.setText(src);
                                    Scheduler.scheduleAll(MainActivity.this);
                                    updateHeader();
                                    toast(Lang.s("المدينة: ") + r.city.label());
                                }
                            });
                        } catch (final Exception e) {
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    ipCityStatus.setText(Lang.s("تعذّر تحديد المدينة من الإنترنت؛ تحقق من الاتصال أو اختر يدويًا."));
                                }
                            });
                        }
                    }
                });
            }
        });
        content.addView(ipCityBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(ipCityStatus);
        final Button methodBtn = Ui.button(this, Lang.s("طريقة الحساب: ") + Lang.s(Prayer.METHODS[Prefs.method(this)]), 13);
        methodBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("طريقة حساب مواقيت الصلاة"))
                        .setItems(Lang.methods(), new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setMethod(MainActivity.this, which);
                                methodBtn.setText(Lang.s("طريقة الحساب: ") + Lang.s(Prayer.METHODS[which]));
                                Scheduler.scheduleAll(MainActivity.this);
                                updateHeader();
                            }
                        }).show();
            }
        });
        content.addView(methodBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));

        final Button asrBtn = Ui.button(this, Lang.s("العصر: ") + (Prefs.hanafi(this) ? Lang.s("حنفي") : Lang.s("قياسي (الجمهور)")), 13);
        asrBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean h = !Prefs.hanafi(MainActivity.this);
                Prefs.setHanafi(MainActivity.this, h);
                asrBtn.setText(Lang.s("العصر: ") + (h ? Lang.s("حنفي") : Lang.s("قياسي (الجمهور)")));
                Scheduler.scheduleAll(MainActivity.this);
            }
        });
        content.addView(asrBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));

        content.addView(body(Lang.s("تعديل كل وقت بالدقائق (+ / -):")));
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout row = Ui.row(this);
            TextView name = Ui.text(this, Lang.s(Prayer.NAMES[i]), 15, Ui.TEXT, true);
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

        content.addView(heading(Lang.s("النوافذ المنبثقة والتنبيهات")));
        content.addView(muted(Lang.s("النافذة المنبثقة وصوتها يعملان على صفحة هوم الرسيفر وجميع أقسامه خارج التطبيق، ويتوقفان داخل التطبيق أثناء تشغيل القرآن والقراءة حتى لا يؤثرا عليها، والأذان يبقى، بمواعيدها وخياراتها كما هي.")));
        content.addView(muted(Lang.s("محتوى النافذة المنبثقة يتناوب بالتساوي دون أن يطغى نوع على الباقي: تذكير رمضان بالعد التنازلي وفضل رمضان وأدعيته، وآيات مختارة لأمور الحياة، وأدعية متنوعة، وأدعية حصن المسلم بالصوت، وتذكير الصلاة بالصوت في وقته، ولكل منها خياره في الإعدادات هنا.")));
        final String[] tickerSpeedLabels = {Lang.s("بطيئة"), Lang.s("متوسطة"), Lang.s("سريعة")};
        final Button tickerSpeedBtn = Ui.button(this,
                Lang.s("سرعة شريط الأخبار المنبثق: ") + tickerSpeedLabels[Prefs.tickerSpeedMode(this)], 13);
        tickerSpeedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int now = (Prefs.tickerSpeedMode(MainActivity.this) + 1) % 3;
                Prefs.setInt(MainActivity.this, "ticker_speed_mode", now);
                tickerSpeedBtn.setText(Lang.s("سرعة شريط الأخبار المنبثق: ") + tickerSpeedLabels[now]);
            }
        });
        content.addView(tickerSpeedBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("النافذة شريط أخبار رفيع وضعيف الشفافية في أعلى الشاشة يمرّ فيه الدعاء أو الآية متحركًا ولا يحجب المشاهدة، وفيه زر إغلاق فقط (وفتح/مشاهدة عند الحاجة).")));
        content.addView(toggleButton(Lang.s("النافذة المصغّرة لتتبّع الآية أثناء التصفح"), Prefs.miniPlayerOn(this), "mini_player_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(toggleButton(Lang.s("ملء الشاشة لتتبّع الآية"), Prefs.playerFullscreenOn(this), "player_fullscreen_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        // v1.10.50 (Ali): fullscreen background choice in
        // Settings — off / nature image / nature video, saved.
        final Button fsBgSetBtn = Ui.button(this,
                Lang.s("خلفية ملء الشاشة") + ": " + fsBgLabel(), 13);
        fsBgSetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                cycleFsBgMode();
                fsBgSetBtn.setText(Lang.s("خلفية ملء الشاشة")
                        + ": " + fsBgLabel());
            }
        });
        content.addView(fsBgSetBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("عند التكبير صفحة كاملة تظهر الآيات في قائمة بخلفية شفافة فوق صور أو فيديوهات طبيعة وبحار فقط بلا أي إنسان من Pexels تتبدل وتتكرر بلا توقف، مع تعتيم خفيف جدًا حتى لا تتأثر الآيات أبدًا، أو تُطفأ فتبقى الخلفية السوداء كما هي. التحديد فيديو أو صور أو بلا يظهر أيضًا بالأسفل في ملء الشاشة.")));
        // v1.10.27 (Ali): tajweed-coloured Qur'an text, saved
        // toggle + short colour legend.
        content.addView(toggleButton(
                Lang.s("تلوين أحكام التجويد في نص القرآن"),
                Prefs.tajweedOn(this), "tajweed_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                        Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        {
            // v1.10.39 detailed explanation beside the on/off
            // option; v1.10.42 (Ali: it looked bad and very big
            // in Settings, taking much of the page) compact
            // two-column grid like the tiny colour guide, with
            // the detail kept, and the source note small too.
            content.addView(tajweedLegendDetailed());
            TextView tajweedSource = Ui.text(this, Lang.s(
                    "نص الآيات من مجمع الملك فهد لطباعة المصحف الشريف كما هو حرفًا بحرف، ويُرسم بخط أميري القرآني لوضوح العلامات على الرسيفرات، وألوان التجويد ودليلها من مصحف التجويد الملوّن في سورة قرآن، وعلامات مواضع حروفها من Quran.com تُرسم فوق النص دون تغيير حرف منه، وتظهر في القراءة والمشغّل والتتبّع، وتحديد الكلمة الذهبي يبقى مميزًا فوقها."),
                    phoneMode ? 10.5f : 10f, Ui.MUTED, false);
            tajweedSource.setFocusable(false);
            tajweedSource.setPadding(Ui.dp(this, 4), Ui.dp(this, 2),
                    Ui.dp(this, 4), Ui.dp(this, 2));
            content.addView(tajweedSource);
        }
        // v1.10.25 test (Ali): voice-recognition tracking. Mic
        // permission is requested only here, when enabling it.
        final Button voiceTrackBtn = Ui.button(this,
                Lang.s("التعرف على الصوت لتتبّع الكلمة (استماع للتلاوة)") + ": "
                        + (Prefs.voiceTrackingOn(this) ? Lang.s("مفعّل") : Lang.s("معطّل")), 13);
        voiceTrackBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    if (Prefs.voiceTrackingOn(MainActivity.this)) {
                        Prefs.setBool(MainActivity.this, "voice_tracking_on", false);
                        stopVoiceTracking();
                        voiceTrackBtn.setText(Lang.s("التعرف على الصوت لتتبّع الكلمة (استماع للتلاوة)")
                                + ": " + Lang.s("معطّل"));
                        return;
                    }
                    if (!VoiceTracker.isAvailable(MainActivity.this)) {
                        toast(Lang.s("خدمة التعرف على الصوت غير متوفرة على هذا الجهاز؛ يبقى التتبّع بالتوقيتات كما هو"));
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= 23
                            && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                                    != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                                REQ_RECORD_AUDIO_TRACK);
                        return;
                    }
                    Prefs.setBool(MainActivity.this, "voice_tracking_on", true);
                    voiceTrackBtn.setText(Lang.s("التعرف على الصوت لتتبّع الكلمة (استماع للتلاوة)")
                            + ": " + Lang.s("مفعّل"));
                } catch (Throwable t) {
                    toast(Lang.s("خدمة التعرف على الصوت غير متوفرة على هذا الجهاز؛ يبقى التتبّع بالتوقيتات كما هو"));
                }
            }
        });
        content.addView(voiceTrackBtn,
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("خيار إضافي بجانب التتبّع بالتوقيتات: يستمع التطبيق بالميكروفون لصوت التلاوة الجارية ويتعرف على الكلمات ويحدد الكلمة الجارية، ويعمل فقط عند غياب توقيتات كلمات دقيقة حتى لا يزعج التشغيل أبدًا، وإن تعذّر على الجهاز توقف بهدوء وبقي التتبّع بالتوقيتات. دقته تعتمد على خدمة التعرف الصوتي في الجهاز وقرب الميكروفون من الصوت، وقد لا تتوفر الخدمة على كل رسيفر.")));
        content.addView(heading(Lang.s("تنبيهات مكة والمدينة والبث المباشر")));
        content.addView(toggleButton(Lang.s("تذكير بوقت الصلاة في مكة المكرمة (ثابت)"), Prefs.makkahOn(this), "makkah_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(toggleButton(Lang.s("تذكير بوقت الصلاة في المدينة المنورة (ثابت)"), Prefs.madinahOn(this), "madinah_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("عند دخول وقت الصلاة في مكة تظهر نافذة فيها «إغلاق» و«مشاهدة الصلاة» تفتح قسم البث المباشر من الحرم المكي (قناة القرآن الكريم السعودية).")));
        Button liveBtn = Ui.button(this, Lang.t(this, "live") + Lang.s(" - الحرم المكي"), 13);
        liveBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { liveChannel = "makkah"; show("live", true); }
        });
        content.addView(liveBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        content.addView(toggleButton(Lang.s("نافذة آية اليوم"), Prefs.verseOn(this), "verse_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(timeRow(Lang.s("وقت آية اليوم"), "verse_h", "verse_m", Prefs.verseHour(this), Prefs.verseMin(this)));
        content.addView(toggleButton(Lang.s("نافذة الدعاء والذكر"), Prefs.duaOn(this), "dua_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(timeRow(Lang.s("وقت الدعاء والذكر"), "dua_h", "dua_m", Prefs.duaHour(this), Prefs.duaMin(this)));
        final String[] duaModes = {Lang.s("في ساعة محددة (الوقت أعلاه)"), Lang.s("كل فترة زمنية (تكرار)")};
        final Button duaModeBtn = Ui.button(this,
                Lang.s("طريقة ظهور الأدعية والأذكار: ") + duaModes[Prefs.duaMode(this)], 15);
        duaModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("طريقة ظهور نوافذ الأدعية والأذكار"))
                        .setItems(duaModes, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "dua_mode", which);
                                if (which == 1) Scheduler.resetDuaInterval(MainActivity.this);
                                duaModeBtn.setText(Lang.s("طريقة ظهور الأدعية والأذكار: ") + duaModes[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(duaModeBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        final int[] duaIntervals = {5, 10, 15, 30, 60};
        final String[] duaIntervalLabels = {Lang.s("كل 5 دقائق"), Lang.s("كل 10 دقائق"), Lang.s("كل 15 دقيقة"), Lang.s("كل 30 دقيقة"), Lang.s("كل ساعة")};
        final Button duaIntervalBtn = Ui.button(this,
                Lang.s("تكرار الأدعية والأذكار: ") + duaIntervalLabels[java.util.Arrays.binarySearch(duaIntervals, Prefs.duaIntervalMin(this)) < 0
                        ? 1 : java.util.Arrays.binarySearch(duaIntervals, Prefs.duaIntervalMin(this))], 15);
        duaIntervalBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("تكرار نوافذ الأدعية والأذكار"))
                        .setItems(duaIntervalLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "dua_interval_min", duaIntervals[which]);
                                Prefs.setInt(MainActivity.this, "dua_mode", 1);
                                duaModeBtn.setText(Lang.s("طريقة ظهور الأدعية والأذكار: ") + duaModes[1]);
                                duaIntervalBtn.setText(Lang.s("تكرار الأدعية والأذكار: ") + duaIntervalLabels[which]);
                                Scheduler.resetDuaInterval(MainActivity.this);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(duaIntervalBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        // v1.10.40 (Ali): control every popup type alone —
        // on/off, appearance time and display duration for
        // each, saved separately. Defaults equal (every
        // 40 minutes staggered, 20 seconds) so no type
        // dominates the rotation.
        content.addView(heading(Lang.s("التحكم بكل نافذة منبثقة لوحدها")));
        content.addView(muted(Lang.s("لكل نوع لوحده: تشغيل أو إطفاء، ووقت ظهوره، ومدة ظهوره. الافتراضي متساوٍ حتى لا يطغى نوع على الباقي: كل نوع كل 40 دقيقة بالتناوب ومدة ظهوره 20 ثانية، وتستطيع تغيير أي نوع وحده.")));
        addPopupTypeControls(content, "ramadan",
                Lang.s("تذكير رمضان: العد التنازلي وفضل رمضان وأدعيته"),
                Prefs.ramadanOn(this), "ramadan_popup_on", true);
        addPopupTypeControls(content, "verse",
                Lang.s("آيات مختارة تدل على التفاؤل والخير وكل أمور الحياة في النافذة المنبثقة"),
                Prefs.verseDuaPopupOn(this), "verse_dua_popup_on", true);
        addPopupTypeControls(content, "dua",
                Lang.s("أدعية متنوعة في النافذة المنبثقة"),
                Prefs.duaVariedOn(this), "dua_varied_on", true);
        addPopupTypeControls(content, "hisn",
                Lang.s("أدعية حصن المسلم في النافذة المنبثقة"),
                Prefs.hisnPopupOn(this), "hisn_popup_on", true);
        addPopupTypeControls(content, "prayer",
                Lang.s("تذكير الصلاة بالصوت في النافذة المنبثقة"),
                Prefs.prayerOn(this), "prayer_on", false);
        {
            final int[] preMins = {5, 10, 15, 30};
            final String[] preLabels = new String[preMins.length];
            for (int i = 0; i < preMins.length; i++)
                preLabels[i] = Lang.s("قبل الصلاة بـ") + preMins[i] + Lang.s(" دقيقة");
            int pIdx = 1;
            for (int i = 0; i < preMins.length; i++)
                if (preMins[i] == Prefs.prayerPreMin(this)) pIdx = i;
            final Button preBtn = Ui.button(this,
                    Lang.s("وقت ظهور تذكير الصلاة: ") + preLabels[pIdx], 13);
            preBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(Lang.s("وقت ظهور تذكير الصلاة"))
                            .setItems(preLabels, new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int which) {
                                    Prefs.setInt(MainActivity.this,
                                            "prayer_pre_min", preMins[which]);
                                    preBtn.setText(Lang.s("وقت ظهور تذكير الصلاة: ")
                                            + preLabels[which]);
                                    Scheduler.scheduleAll(MainActivity.this);
                                }
                            }).show();
                }
            });
            content.addView(preBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        }
        content.addView(muted(Lang.s("عند التفعيل (الافتراضي) تتناوب أدعية وأذكار حصن المسلم في نافذة الدعاء: ")
                + Lang.s("ذكر مختلف في كل ظهور بترتيب الكتاب، مع عنوان الباب وزر يفتح الباب والذكر نفسه. ")
                + Lang.s("الافتراضي: كل 10 دقائق بالتناوب المتساوي بين الأدعية المتنوعة وحصن المسلم بالصوت والآيات المختارة وتذكير رمضان، ويستطيع المستخدم تبديل الخيارات بنفسه. ")
                + Lang.s("عند التعطيل تعود الأدعية القرآنية وأدعية الصلاة المدمجة.")));
        content.addView(muted(Lang.s("عند التفعيل (الافتراضي) تتناوب في النافذة المنبثقة آيات مختارة تدل على التفاؤل والخير وكل أمور الحياة: فرج ورزق وتوكل وشفاء وشكر وصبر وبر وإحسان، مع الأدعية المتنوعة وحصن المسلم.")));
        final TextView hisnTestStatus = muted("");
        Button hisnTest = Ui.button(this, Lang.s("تجربة نافذة حصن المسلم الآن (مع فحص الصوت)"), 13);
        hisnTest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hisnTestStatus.setText(Lang.s("جارٍ فحص صوت حصن المسلم..."));
                io.execute(new Runnable() {
                    @Override public void run() {
                        String status;
                        try {
                            java.util.List<Api.AdhkarItem> items =
                                    Api.hisnChapterItems(MainActivity.this, Prefs.hisnChapter(MainActivity.this));
                            Api.AdhkarItem it = items.get(Math.min(Prefs.hisnItemIndex(MainActivity.this), items.size() - 1));
                            status = Lang.s("رابط الصوت: ") + it.audioUrl + Lang.s("\nحالة الرابط: ")
                                    + Api.audioStatus(it.audioUrl)
                                    + Lang.s("\nالصوت مفعّل: ") + (Prefs.popupAudioOn(MainActivity.this) ? Lang.s("نعم") : Lang.s("لا"))
                                    + Lang.s(" - القوة: ") + Prefs.popupVolumePercent(MainActivity.this) + "%";
                        } catch (Exception e) {
                            status = Lang.s("تعذّر فحص الصوت: ") + e.getMessage();
                        }
                        final String fStatus = status;
                        ui.post(new Runnable() {
                            @Override public void run() { hisnTestStatus.setText(fStatus); }
                        });
                    }
                });
                Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                i.putExtra("type", Scheduler.TYPE_DUA);
                i.putExtra("title", Lang.s("حصن المسلم - تجربة"));
                i.putExtra("body", Lang.s("جارٍ جلب ذكر من حصن المسلم..."));
                i.putExtra("action", "hisn");
                i.putExtra("force_hisn", true);
                i.putExtra("force_show", true); // test only, as above
                sendBroadcast(i);
            }
        });
        content.addView(hisnTest, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        final Button popupAudioBtn = Ui.button(this,
                Lang.s("صوت النافذة المنبثقة: ") + (Prefs.popupAudioOn(this) ? Lang.s("مفعّل") : Lang.s("معطّل")), 15);
        popupAudioBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean on = !Prefs.popupAudioOn(MainActivity.this);
                Prefs.setBool(MainActivity.this, "popup_audio_on", on);
                popupAudioBtn.setText(Lang.s("صوت النافذة المنبثقة: ") + (on ? Lang.s("مفعّل") : Lang.s("معطّل")));
                if (!on) PopupAudio.stop();
            }
        });
        content.addView(popupAudioBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        final int[] popupVolumes = {100, 65, 35, 15, 0};
        final String[] popupVolumeLabels = {Lang.s("عالي 100%"), Lang.s("متوسط 65% (افتراضي)"), Lang.s("ضعيف 35%"), Lang.s("ضعيف جدًا 15%"), Lang.s("كتم 0%")};
        int volIdx = 1;
        for (int i = 0; i < popupVolumes.length; i++)
            if (popupVolumes[i] == Prefs.popupVolumePercent(this)) volIdx = i;
        final Button popupVolumeBtn = Ui.button(this,
                Lang.s("قوة صوت النافذة: ") + popupVolumeLabels[volIdx], 15);
        popupVolumeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("قوة صوت النافذة المنبثقة"))
                        .setItems(popupVolumeLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "popup_volume_percent", popupVolumes[which]);
                                popupVolumeBtn.setText(Lang.s("قوة صوت النافذة: ") + popupVolumeLabels[which]);
                                PopupAudio.applyVolume(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(popupVolumeBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("عند ظهور نافذة حصن المسلم يُشغَّل صوت الذكر من المصدر الرسمي مع النافذة ")
                + Lang.s("(مفعّل افتراضيًا بقوة متوسطة 65% بناءً على طلبك). القوة نسبية لصوت النافذة فقط ولا تغيّر صوت الجهاز. ")
                + Lang.s("يتوقف الصوت عند اختفاء النافذة أو إغلاقها أو فتحها أو تأجيلها، ولا يتداخل مع نافذة أخرى. ")
                + Lang.s("إن لم يوجد صوت للذكر في المصدر يُستخدم نطق عربي من الجهاز إن توفر، وإلا ظهر النص صامتًا. ")
                + Lang.s("جرّب المستوى بزر «تجربة نافذة حصن المسلم الآن» أو زر تجربة النافذة أسفل الإعدادات.")));
        final int[] popupDurations = {10, 20, 30, 60};
        final String[] popupDurationLabels = {Lang.s("10 ثوانٍ"), Lang.s("20 ثانية (افتراضي)"), Lang.s("30 ثانية"), Lang.s("60 ثانية")};
        final Button popupDurationBtn = Ui.button(this,
                Lang.s("مدة ظهور النافذة المنبثقة: ") + popupDurationLabels[java.util.Arrays.binarySearch(popupDurations, Prefs.popupDurationSec(this)) < 0
                        ? 1 : java.util.Arrays.binarySearch(popupDurations, Prefs.popupDurationSec(this))], 15);
        popupDurationBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("مدة ظهور النافذة المنبثقة ثم اختفائها"))
                        .setItems(popupDurationLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "popup_duration_sec", popupDurations[which]);
                                popupDurationBtn.setText(Lang.s("مدة ظهور النافذة المنبثقة: ") + popupDurationLabels[which]);
                            }
                        }).show();
            }
        });
        content.addView(popupDurationBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("افتراضيًا تظهر الأدعية في الساعة المحددة وتختفي النافذة بعد 20 ثانية. اختر «كل فترة زمنية» لتكرارها كل 10 أو 15 أو 30 دقيقة أو كل ساعة، دون التأثير في تنبيهات الصلاة وأذكار الصباح والمساء.")));
        final TextView opacityLabel = Ui.text(this, Lang.s("شفافية شريط الأخبار المنبثق: ") + Prefs.popupOpacity(this) + Lang.s("% (30% ضعيفة جدًا - 100% معتمة)"), 15, Ui.TEXT, true);
        content.addView(opacityLabel);
        SeekBar opacityBar = new SeekBar(this);
        opacityBar.setMax(70);
        opacityBar.setProgress(Prefs.popupOpacity(this) - 30);
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int v = 30 + progress;
                Prefs.setInt(MainActivity.this, "popup_opacity_v2", v);
                opacityLabel.setText(Lang.s("شفافية شريط الأخبار المنبثق: ") + v + Lang.s("% (30% ضعيفة جدًا - 100% معتمة)"));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        content.addView(opacityBar);
        content.addView(muted(Lang.s("الافتراضي 55% ضعيف جدًا حتى لا يحجب الشريط المشاهدة، مع بقاء النص واضحًا. جرّبه بزر «تجربة النافذة المنبثقة الآن» أسفل الإعدادات.")));
        content.addView(heading(Lang.s("العد التنازلي لرمضان")));
        final String[] ramadanFreqLabels = {
                Lang.s("تلقائي (أسبوعيًا الجمعة 20:00، ويوميًا قبل رمضان بـ30 يومًا)"),
                Lang.s("كل يوم في ساعة محددة"), Lang.s("كل فترة زمنية (تكرار)"), Lang.s("إيقاف")};
        final Button ramadanFreqBtn = Ui.button(this,
                Lang.s("تكرار نافذة العد التنازلي لرمضان: ") + ramadanFreqLabels[Prefs.ramadanFreqMode(this)], 15);
        ramadanFreqBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("تكرار نافذة العد التنازلي لرمضان"))
                        .setItems(ramadanFreqLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "ramadan_freq_mode", which);
                                Prefs.setBool(MainActivity.this, "ramadan_on", which != 3);
                                if (which == 2) Scheduler.resetRamadanInterval(MainActivity.this);
                                ramadanFreqBtn.setText(Lang.s("تكرار نافذة العد التنازلي لرمضان: ") + ramadanFreqLabels[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(ramadanFreqBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(timeRow(Lang.s("وقت نافذة رمضان اليومية"), "ramadan_daily_h", "ramadan_daily_m",
                Prefs.ramadanDailyHour(this), Prefs.ramadanDailyMin(this)));
        final int[] ramadanIntervals = {10, 15, 30, 60};
        final String[] ramadanIntervalLabels = {Lang.s("كل 10 دقائق"), Lang.s("كل 15 دقيقة"), Lang.s("كل 30 دقيقة"), Lang.s("كل ساعة")};
        final Button ramadanIntervalBtn = Ui.button(this,
                Lang.s("فترة تكرار نافذة رمضان: ") + ramadanIntervalLabels[java.util.Arrays.binarySearch(ramadanIntervals, Prefs.ramadanIntervalMin(this)) < 0
                        ? 0 : java.util.Arrays.binarySearch(ramadanIntervals, Prefs.ramadanIntervalMin(this))], 15);
        ramadanIntervalBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("فترة تكرار نافذة العد التنازلي لرمضان"))
                        .setItems(ramadanIntervalLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "ramadan_interval_min", ramadanIntervals[which]);
                                Prefs.setInt(MainActivity.this, "ramadan_freq_mode", 2);
                                Prefs.setBool(MainActivity.this, "ramadan_on", true);
                                ramadanFreqBtn.setText(Lang.s("تكرار نافذة العد التنازلي لرمضان: ") + ramadanFreqLabels[2]);
                                ramadanIntervalBtn.setText(Lang.s("فترة تكرار نافذة رمضان: ") + ramadanIntervalLabels[which]);
                                Scheduler.resetRamadanInterval(MainActivity.this);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(ramadanIntervalBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        final String[] ramadanAdjustLabels = {Lang.s("قبل يوم (-1)"), Lang.s("كما هو متوقع (0)"), Lang.s("بعد يوم (+1)")};
        final Button ramadanAdjustBtn = Ui.button(this,
                Lang.s("تعديل موعد رمضان المتوقع: ") + ramadanAdjustLabels[Prefs.ramadanAdjust(this) + 1], 15);
        ramadanAdjustBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("تعديل موعد رمضان المتوقع حسب رؤية الهلال"))
                        .setItems(ramadanAdjustLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "ramadan_adjust", which - 1);
                                ramadanAdjustBtn.setText(Lang.s("تعديل موعد رمضان المتوقع: ") + ramadanAdjustLabels[which]);
                                Scheduler.scheduleAll(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(ramadanAdjustBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("الافتراضي «تلقائي» حتى لا تفاجئك النوافذ بعد الترقية: أسبوعيًا مساء الجمعة 20:00 عندما يكون رمضان بعيدًا، ")
                + Lang.s("ويوميًا 20:00 قبل رمضان بـ30 يومًا، وتشجيع أقوى على الخير والصدقة في آخر 7 أيام. ")
                + Lang.s("أو اختر كل يوم في ساعة محددة (الافتراضي 20:00)، أو التكرار كل 10/15/30 دقيقة أو كل ساعة، أو الإيقاف. ")
                + Lang.s("كل نافذة تتضمن العدّ ودعاءً لرمضان وحثًّا على الصدقة، وتختفي بعد مدة النافذة المضبوطة أعلاه (20 ثانية افتراضيًا). الموعد: ")
                + Ramadan.dateLabel(Ramadan.info(this))));
        content.addView(toggleButton(Lang.s("نافذة أذكار الصباح"), Prefs.adhkarMorningOn(this), "adhkar_morning_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(timeRow(Lang.s("وقت أذكار الصباح"), "adhkar_morning_h", "adhkar_morning_m",
                Prefs.adhkarMorningHour(this), Prefs.adhkarMorningMin(this)));
        content.addView(toggleButton(Lang.s("نافذة أذكار المساء"), Prefs.adhkarEveningOn(this), "adhkar_evening_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(timeRow(Lang.s("وقت أذكار المساء"), "adhkar_evening_h", "adhkar_evening_m",
                Prefs.adhkarEveningHour(this), Prefs.adhkarEveningMin(this)));
        content.addView(toggleButton(Lang.s("تذكير قبل الصلاة"), Prefs.prayerPreOn(this), "prayer_pre_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        // v1.10.16 (Ali): Makkah adhan + spoken approach, own sound
        // options like Hisn (enable/disable + volume, saved).
        content.addView(toggleButton(Lang.s("صوت أذان الحرم المكي عند دخول وقت الصلاة"), Prefs.adhanAudioOn(this), "adhan_audio_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(toggleButton(Lang.s("صوت اقتربت الصلاة قبلها بـ10 دقائق"), Prefs.prayerPreVoiceOn(this), "prayer_pre_voice_on"),
                Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        // v1.10.49 (Ali): adhan voice choice from Assabile's
        // adhan page, de-duplicated, best quality per muezzin,
        // saved; the test button below plays the chosen voice.
        final Button adhanVoiceBtn = Ui.button(this,
                Lang.s("صوت الأذان: ") + AdhanVoices.selectedLabel(this), 15);
        adhanVoiceBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final java.util.List<AdhanVoices.Voice> voices = AdhanVoices.catalog(MainActivity.this);
                String[] labels = new String[voices.size() + 1];
                labels[0] = Lang.s("أذان الحرم المكي (المدمج)");
                for (int i = 0; i < voices.size(); i++) labels[i + 1] = voices.get(i).label();
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("اختيار صوت الأذان"))
                        .setItems(labels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setAdhanVoiceId(MainActivity.this,
                                        which == 0 ? AdhanVoices.BUNDLED : voices.get(which - 1).id);
                                adhanVoiceBtn.setText(Lang.s("صوت الأذان: ")
                                        + AdhanVoices.selectedLabel(MainActivity.this));
                                AdhanVoices.ensureCached(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(adhanVoiceBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        content.addView(muted(Lang.s("أصوات الأذان من صفحة الأذان في السبيل، بلا تكرار وبأفضل جودة متاحة لكل مؤذن، ويُنزَّل الصوت المختار إلى الجهاز ليعمل الأذان دون إنترنت، فإن تعذّر صوتٌ مختار رُفع أذان الحرم المكي المدمج. جرّب الصوت المختار بزر تجربة الأذان.")));
        final int[] prayerVolumes = {100, 65, 35, 15, 0};
        final String[] prayerVolumeLabels = {Lang.s("عالي 100%"), Lang.s("متوسط 65% (افتراضي)"), Lang.s("ضعيف 35%"), Lang.s("ضعيف جدًا 15%"), Lang.s("كتم 0%")};
        int pVolIdx = 1;
        for (int i = 0; i < prayerVolumes.length; i++)
            if (prayerVolumes[i] == Prefs.prayerAudioVolumePercent(this)) pVolIdx = i;
        final Button prayerVolumeBtn = Ui.button(this,
                Lang.s("قوة صوت الأذان وتنبيه الصلاة: ") + prayerVolumeLabels[pVolIdx], 15);
        prayerVolumeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(Lang.s("قوة صوت الأذان وتنبيه الصلاة"))
                        .setItems(prayerVolumeLabels, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                Prefs.setInt(MainActivity.this, "prayer_audio_volume_percent", prayerVolumes[which]);
                                prayerVolumeBtn.setText(Lang.s("قوة صوت الأذان وتنبيه الصلاة: ") + prayerVolumeLabels[which]);
                                PopupAudio.applyPrayerVolume(MainActivity.this);
                            }
                        }).show();
            }
        });
        content.addView(prayerVolumeBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        final Button adhanTest = Ui.button(this, Lang.s("تجربة الأذان الآن"), 13);
        adhanTest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (PopupAudio.adhanPlaying()) {
                    PopupAudio.stop();
                    adhanTest.setText(Lang.s("تجربة الأذان الآن"));
                } else {
                    PopupAudio.playPrayer(MainActivity.this, "adhan", null);
                    adhanTest.setText(Lang.s("إيقاف الأذان"));
                }
            }
        });
        content.addView(adhanTest, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));
        Button preVoiceTest = Ui.button(this, Lang.s("تجربة صوت اقتربت الصلاة الآن"), 13);
        preVoiceTest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                PopupAudio.playPrayer(MainActivity.this, "prayer_pre_voice",
                        Scheduler.prayerApproachPhrase(MainActivity.this, 0));
            }
        });
        content.addView(preVoiceTest, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 38), Ui.dp(this, 3)));

        content.addView(heading(Lang.s("صلاحيات الظهور فوق التطبيقات")));
        boolean overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        content.addView(body(Lang.s("الظهور فوق التطبيقات الأخرى: ") + (overlay ? Lang.s("مسموح") : Lang.s("غير مسموح - ستظهر التنبيهات كشريط إشعار أعلى الشاشة بدلًا من الشريط فوق المشاهدة، فعّله من الزر التالي لظهور الشريط نفسه"))));
        if (!overlay) content.addView(muted(Lang.s("لتفعيله: اضغط الزر التالي، ثم فعّل مفتاح «السماح بالظهور فوق التطبيقات الأخرى» لهذا التطبيق، ثم ارجع هنا وستتحدث الحالة تلقائيًا. إن كان المفتاح رماديًا أو رفض الهاتف: افتح إعدادات الهاتف ← التطبيقات ← xconn نور القرآن ← النقاط الثلاث ← السماح بالإعدادات المقيدة إن وجدت، ثم الإعدادات ← التطبيقات ← الوصول الخاص ← الظهور فوق التطبيقات الأخرى ← فعّل التطبيق.")));
        Button overlayBtn = Ui.button(this, Lang.s("فتح إعداد الظهور فوق التطبيقات"), 13);
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= 23) {
                    // Standard special-access flow: per-app overlay
                    // settings first, then the general list, then
                    // this app's details page (some phones, e.g.
                    // Honor/MagicOS, hide or grey the direct page
                    // for sideloaded apps until restricted
                    // settings are allowed from app info).
                    try {
                        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) {
                        try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); }
                        catch (Exception e2) {
                            try {
                                Intent d = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + getPackageName()));
                                startActivity(d);
                                toast(Lang.s("من صفحة التطبيق: النقاط الثلاث ← السماح بالإعدادات المقيدة إن وجدت، ثم الوصول الخاص ← الظهور فوق التطبيقات الأخرى"));
                            } catch (Exception e3) {
                                toast(Lang.s("تعذّر فتح إعداد الظهور فوق التطبيقات على هذا الجهاز"));
                            }
                        }
                    }
                } else toast(Lang.s("لا حاجة لهذا الإذن في إصدار أندرويد هذا"));
            }
        });
        content.addView(overlayBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));

        if (Build.VERSION.SDK_INT >= 31) {
            Button exactBtn = Ui.button(this, Lang.s("إعداد المنبّهات الدقيقة لمواقيت الصلاة"), 13);
            exactBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        Intent i = new Intent("android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) { toast(Lang.s("تعذّر فتح إعداد المنبّهات الدقيقة على هذا الرسيفر")); }
                }
            });
            content.addView(exactBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, phoneMode ? 50 : 40), Ui.dp(this, 3)));
        }
        Button test = Ui.button(this, Lang.s("تجربة النافذة المنبثقة الآن"), 13);
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                String[] verse = Scheduler.verseForToday();
                i.putExtra("type", Scheduler.TYPE_VERSE);
                i.putExtra("title", Lang.s("آية اليوم - تجربة"));
                i.putExtra("body", verse[0] + "\n" + verse[1]);
                i.putExtra("tts_text", verse[0]);
                // Test only: show the strip even over the open
                // app so it can be verified (v1.10.38); scheduled
                // popups still never appear over the open app.
                i.putExtra("force_show", true);
                sendBroadcast(i);
            }
        });
        content.addView(test, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 54), Ui.dp(this, 6)));
        content.addView(muted(Lang.s("xconn نور القرآن - إصدار ") + Updater.currentVersionName(this) + Lang.s(" لأجهزة Android TV Box")));
    }

    // ---------- in-app online update (v1.6) ----------
    private String updateStatusText() {
        String st = Lang.s(Updater.lastStatus(this));
        return Lang.s("آخر تحقق: ") + Updater.lastCheckLabel(this)
                + (st == null || st.isEmpty() ? "" : "\n" + st);
    }
    private void refreshUpdateStatusView() {
        if (updateStatusView != null && "settings".equals(currentScreen))
            updateStatusView.setText(updateStatusText());
    }

    /**
     * v1.10.8 automatic check entry point. forceLaunch=true at every
     * app launch (ignores the gap); otherwise (returning home,
     * resuming, 15-minute periodic tick) at most one fetch per minute
     * so navigation cannot hammer the network. Respects the
     * automatic-check toggle in Settings.
     */
    private void maybeAutoCheckUpdates(boolean forceLaunch) {
        try { maybeAutoCheckUpdatesInner(forceLaunch); } catch (Throwable ignored) {}
    }
    private void maybeAutoCheckUpdatesInner(boolean forceLaunch) {
        if (exiting || isFinishing() || updateChecking) return;
        // v1.10.13: no update fetch while audio is starting/playing.
        if (Player.isPlaying() || Player.isPreparing()) return;
        if (!Updater.autoOn(this)) return;
        long now = System.currentTimeMillis();
        if (!forceLaunch && now - lastAutoUpdateAttemptMs < Updater.AUTO_CHECK_MIN_GAP_MS)
            return;
        lastAutoUpdateAttemptMs = now;
        checkForUpdates(false);
    }

    /**
     * Show a discovered update on the MAIN interface only: never over
     * live fullscreen, and an optional update never interrupts active
     * playback or the live/player screens — it waits for the home
     * screen. A mandatory update shows on home/startup even if audio
     * is playing. Optional prompts appear at most once per session
     * per version (later/skip snoozing still applies across sessions).
     */
    private void maybeShowPendingUpdate() {
        try { maybeShowPendingUpdateInner(); } catch (Throwable ignored) {}
    }
    private void maybeShowPendingUpdateInner() {
        Updater.Info info = pendingUpdateInfo;
        if (info == null || exiting || isFinishing()) return;
        if (updateDialog != null && updateDialog.isShowing()) return;
        if (liveFullscreen) return;
        if (!"home".equals(currentScreen)) return;
        if (!info.mandatory && (Player.isPlaying() || Player.isPreparing())) return;
        if (!info.mandatory && updatePromptedVersionSession == info.versionCode) return;
        pendingUpdateInfo = null;
        updatePromptedVersionSession = info.versionCode;
        showUpdateDialog(info);
    }

    /**
     * Check GitHub update.json. Manual checks always report a result;
     * automatic checks stay silent unless a new, non-suppressed
     * version is available, which is then shown on the home screen
     * (deferred by maybeShowPendingUpdate when busy elsewhere).
     */
    private void checkForUpdates(final boolean manual) {
        if (updateChecking || exiting || isFinishing()) return;
        updateChecking = true;
        if (manual) toast(Lang.s("جارٍ التحقق من التحديثات..."));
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
                                        Lang.s("يتوفر تحديث جديد: إصدار ") + info.versionName
                                                + (info.releaseDate.isEmpty() ? "" : " (" + info.releaseDate + ")"));
                                refreshUpdateStatusView();
                                if (manual) {
                                    pendingUpdateInfo = null;
                                    updatePromptedVersionSession = info.versionCode;
                                    showUpdateDialog(info);
                                } else if (!Updater.isSuppressed(MainActivity.this, info)) {
                                    pendingUpdateInfo = info;
                                    maybeShowPendingUpdate();
                                }
                            } else {
                                pendingUpdateInfo = null;
                                Updater.recordCheck(MainActivity.this,
                                        Lang.s("أنت على أحدث إصدار (") + Updater.currentVersionName(MainActivity.this) + ")");
                                refreshUpdateStatusView();
                                if (manual) toast(Lang.s("أنت على أحدث إصدار: ")
                                        + Updater.currentVersionName(MainActivity.this));
                            }
                        }
                    });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateChecking = false;
                            try { Updater.recordCheck(MainActivity.this,
                                    Lang.s("تعذّر التحقق من التحديثات؛ تحقق من اتصال الإنترنت وحاول مجددًا")); }
                            catch (Throwable ignored) {}
                            refreshUpdateStatusView();
                            if (manual && !exiting)
                                toast(Lang.s("تعذّر التحقق من التحديثات؛ تحقق من اتصال الإنترنت وحاول مجددًا"));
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
        frame.setLayoutDirection(Lang.rtl(this) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        frame.addView(new OrnamentView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        if (phoneMode) col.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        else col.setPadding(Ui.dp(this, 34), Ui.dp(this, 18), Ui.dp(this, 34), Ui.dp(this, 18));
        int updLogoW = phoneMode ? 104 : 150;
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(
                Ui.dp(this, updLogoW), Ui.dp(this, updLogoW * 7 / 15));
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(Ui.logo(this, updLogoW), logoLp);

        TextView title = Ui.text(this, Lang.s("يتوفر تحديث جديد"), phoneMode ? 18 : 22, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        col.addView(title);

        StringBuilder sub = new StringBuilder();
        sub.append(Lang.s("إصدار ")).append(info.versionName)
           .append(Lang.s("  •  إصدارك الحالي ")).append(Updater.currentVersionName(this));
        if (!info.releaseDate.isEmpty()) sub.append("  •  ").append(info.releaseDate);
        if (info.mandatory) sub.append(Lang.s("\nهذا تحديث حماية إجباري: حدّث الآن للاستمرار"));
        TextView subView = Ui.text(this, sub.toString(), 15, Ui.TEXT, true);
        subView.setGravity(Gravity.CENTER);
        col.addView(subView);

        // v1.10.9: notes + changelog live inside ONE bounded scroll area
        // that takes all leftover height (weight), while progress and the
        // action buttons are pinned below it. However long the additions
        // are, they scroll inside their area and can never push
        // «تحديث الآن» (or later/skip) off the bottom of the window.
        ScrollView changesScroll = new ScrollView(this);
        changesScroll.setId(View.generateViewId());
        changesScroll.setBackgroundResource(R.drawable.scroll_focus_bg);
        changesScroll.setFocusable(true);
        changesScroll.setFocusableInTouchMode(!phoneMode);
        LinearLayout changes = Ui.column(this);
        if (info.notes() != null && !info.notes().isEmpty()) {
            TextView notes = Ui.text(this, info.notes(), 14, Ui.MUTED, false);
            notes.setGravity(Gravity.CENTER);
            notes.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
            changes.addView(notes);
        }
        TextView changesTitle = Ui.text(this, Lang.s("جميع الإضافات والمميزات في هذا التحديث:"), 15, Ui.GOLD, true);
        changesTitle.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        changes.addView(changesTitle);
        if (info.changelog().isEmpty()) {
            changes.addView(Ui.text(this, Lang.s("• تحسينات وإصلاحات عامة"), 14, Ui.TEXT, false));
        } else {
            for (String item : info.changelog()) {
                TextView t = Ui.text(this, "• " + item, 14, Ui.TEXT, false);
                t.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
                changes.addView(t);
            }
        }
        changesScroll.addView(changes);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.setMargins(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        col.addView(changesScroll, scrollLp);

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
        final Button updateNow = Ui.button(this, Lang.s("تحديث الآن"), 13);
        final Button later = Ui.button(this, Lang.s("لاحقًا"), 13);
        final Button skip = Ui.button(this, Lang.s("تخطي هذا الإصدار"), 13);
        final Button cancelDownload = Ui.button(this, Lang.s("إلغاء التنزيل"), 13);
        cancelDownload.setVisibility(View.GONE);
        final Button openInstallSettings = Ui.button(this, Lang.s("فتح إعداد السماح بالتثبيت"), 13);
        openInstallSettings.setVisibility(View.GONE);
        // D-pad path is explicit: down from the additions scroll lands on
        // «تحديث الآن», up from any action button returns to the scroll.
        updateNow.setId(View.generateViewId());
        changesScroll.setNextFocusDownId(updateNow.getId());
        updateNow.setNextFocusUpId(changesScroll.getId());
        later.setNextFocusUpId(changesScroll.getId());
        skip.setNextFocusUpId(changesScroll.getId());

        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.snooze(MainActivity.this, info.versionCode);
                if (updateDialog != null) updateDialog.dismiss();
            }
        });
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Updater.setSkippedVersion(MainActivity.this, info.versionCode);
                toast(Lang.s("لن تظهر نافذة هذا الإصدار تلقائيًا؛ يمكنك التحقق يدويًا من الإعدادات"));
                if (updateDialog != null) updateDialog.dismiss();
            }
        });
        cancelDownload.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { updateDownloadCancelled.set(true); }
        });
        openInstallSettings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(Updater.unknownSourcesSettingsIntent(MainActivity.this)); }
                catch (Exception e) { toast(Lang.s("تعذّر فتح إعداد التثبيت على هذا الرسيفر")); }
            }
        });
        updateNow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (updateDownloading) return;
                if (!Updater.canInstall(MainActivity.this)) {
                    progressText.setVisibility(View.VISIBLE);
                    progressText.setText(Lang.s("يلزم السماح لهذا التطبيق بتثبيت التطبيقات: افتح الإعداد، فعّل السماح، ثم ارجع واضغط «تحديث الآن»"));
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
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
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
            int screenH = getResources().getDisplayMetrics().heightPixels;
            int width = Math.min(Ui.dp(this, 760), (int) (screenW * 0.88f));
            // Fixed window height (v1.10.9): the additions scroll inside
            // the leftover space and the buttons stay pinned at the same
            // place at the bottom, however many additions there are.
            int height = (int) (screenH * (phoneMode ? 0.94f : 0.92f));
            updateDialog.getWindow().setLayout(width, height);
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
        progressText.setText(Lang.s("جارٍ تنزيل التحديث... 0%"));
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
                                                    progressText.setText(Lang.s("جارٍ تنزيل التحديث... ") + percent + "%");
                                                }
                                            });
                                        }
                                    }, updateDownloadCancelled);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateDownloading = false;
                            progressBar.setProgress(100);
                            progressText.setText(Lang.s("اكتمل التنزيل والتحقق؛ سيفتح مثبّت أندرويد الآن"));
                            cancelDownload.setVisibility(View.GONE);
                            try {
                                Player.stopAll();
                                PopupAudio.stop();
                                Updater.launchInstaller(MainActivity.this, apk);
                                if (updateDialog != null) updateDialog.dismiss();
                            } catch (Exception e) {
                                progressText.setText(Lang.s("تعذّر فتح مثبّت التطبيقات على هذا الرسيفر"));
                                updateNow.setEnabled(true); later.setEnabled(true); skip.setEnabled(true);
                            }
                        }
                    });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            updateDownloading = false;
                            cancelDownload.setVisibility(View.GONE);
                            updateNow.setEnabled(true); later.setEnabled(true); skip.setEnabled(true);
                            if ("cancelled".equals(e.getMessage())) {
                                progressText.setText(Lang.s("أُلغي تنزيل التحديث"));
                            } else {
                                progressText.setText(Lang.s("تعذّر تنزيل التحديث؛ تحقق من اتصال الإنترنت وحاول مجددًا"));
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
        Button minus = Ui.button(this, Lang.s("- 30 دقيقة"), 13);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adjustTime(hourKey, minKey, hour, minute, -30, val); }
        });
        Button plus = Ui.button(this, Lang.s("+ 30 دقيقة"), 13);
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
