package com.xconn.noorqurantv;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * News-ticker popup (v1.8.1): a thin, very faint full-width bar pinned
 * to the very top of the screen, like a TV news channel ticker.
 * Right end: small xconn logo + category chip (e.g. «حصن المسلم»).
 * Middle: the dua/verse text scrolling horizontally (TickerTextView).
 * Left end: tiny «إغلاق» (+ «فتح»/«مشاهدة الصلاة» where relevant).
 * Thin gold ornamental lines top and bottom. Shared by OverlayService
 * and PopupActivity so both look identical.
 */
public final class PopupStrip {
    private PopupStrip() {}

    public interface Actions {
        void onClose();
        void onOpen(); // may be null label -> button hidden
    }

    public static final int HEIGHT_DP = 52;

    public static FrameLayout build(Context ctx, String title, String body,
                                    String openLabel, final Actions actions) {
        return build(ctx, title, body, openLabel, actions, false);
    }

    /** lightweight=true for the overlay over other apps (receiver
     *  channels): no animated ornament layer above the video. */
    public static FrameLayout build(Context ctx, String title, String body,
                                    String openLabel, final Actions actions,
                                    boolean lightweight) {
        int opacity = Prefs.popupOpacity(ctx); // 30..100, default 55 (very faint)
        FrameLayout frame = new FrameLayout(ctx);
        Lang.code(ctx);
        frame.setLayoutDirection(Lang.rtl(ctx) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        frame.setBackgroundColor(Color.argb(opacity * 255 / 100, 4, 4, 4));
        frame.setMinimumHeight(Ui.dp(ctx, HEIGHT_DP));

        LinearLayout col = Ui.column(ctx);
        col.addView(goldLine(ctx, opacity));
        LinearLayout row = Ui.row(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 3), Ui.dp(ctx, 8), Ui.dp(ctx, 3));

        // Category chip: logo + title.
        LinearLayout chip = Ui.row(ctx);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setBackgroundColor(Color.argb(170, 36, 28, 14));
        chip.setPadding(Ui.dp(ctx, 7), Ui.dp(ctx, 3), Ui.dp(ctx, 7), Ui.dp(ctx, 3));
        chip.addView(Ui.logoMark(ctx, 24));
        TextView t = Ui.text(ctx, title, 11, Ui.GOLD, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setMaxWidth(Ui.dp(ctx, 230));
        t.setPadding(Ui.dp(ctx, 5), 0, Ui.dp(ctx, 2), 0);
        chip.addView(t);
        row.addView(chip);

        // Scrolling ticker text. v1.10.6 (Ali): smaller font, 12sp
        // (was 15) so the strip reads finer while staying legible on TV.
        TickerTextView ticker = new TickerTextView(ctx, 12, Ui.TEXT);
        ticker.setSpeedDpPerSec(Prefs.tickerSpeedDp(ctx));
        String text = body == null || body.trim().isEmpty() ? title : body;
        ticker.setTickerText(text);
        LinearLayout.LayoutParams tickerLp = new LinearLayout.LayoutParams(
                0, Ui.dp(ctx, HEIGHT_DP - 14), 1f);
        tickerLp.setMargins(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6), 0);
        row.addView(ticker, tickerLp);

        if (openLabel != null && !openLabel.isEmpty()) {
            Button open = tinyButton(ctx, openLabel);
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { actions.onOpen(); }
            });
            row.addView(open);
        }
        Button close = tinyButton(ctx, Lang.t(ctx, "close"));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onClose(); }
        });
        row.addView(close);

        col.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, HEIGHT_DP - 4)));
        col.addView(goldLine(ctx, opacity));
        frame.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, HEIGHT_DP)));
        // Shape-1 frame (Ali): lattice bands top/bottom and a sun
        // medallion at each end turning in place while the strip is
        // shown. Pure overlay: never blocks the buttons/ticker.
        if (!lightweight) {
            frame.addView(new OrnamentFrames.FrameView(ctx, OrnamentFrames.SHAPE1, false),
                    new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, HEIGHT_DP)));
        }
        return frame;
    }

    private static View goldLine(Context ctx, int opacity) {
        View line = new View(ctx);
        line.setBackgroundColor(Color.argb(Math.min(255, 90 + opacity * 3 / 2), 232, 201, 122));
        line.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(2, Ui.dp(ctx, 2))));
        return line;
    }

    private static Button tinyButton(Context ctx, String label) {
        Button b = Ui.button(ctx, label, 10);
        b.setMinHeight(Ui.dp(ctx, 30));
        b.setMinimumHeight(Ui.dp(ctx, 30));
        b.setPadding(Ui.dp(ctx, 9), Ui.dp(ctx, 1), Ui.dp(ctx, 9), Ui.dp(ctx, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(ctx, 32));
        lp.setMargins(Ui.dp(ctx, 2), 0, Ui.dp(ctx, 2), 0);
        b.setLayoutParams(lp);
        return b;
    }

    /** Open/watch button label for a popup action, or null for close-only. */
    public static String openLabelFor(Context ctx, String action) {
        if (action == null || action.isEmpty()) return null;
        if (action.startsWith("live")) return Lang.t(ctx, "watch_prayer");
        if ("ramadan".equals(action)) return Lang.s("فتح العد التنازلي");
        if (action.startsWith("hisn")) return Lang.t(ctx, "open_hisn");
        return Lang.t(ctx, "open_adhkar");
    }
}
