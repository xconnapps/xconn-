package com.xconn.noorqurantv;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Small wide top strip for reminders (v1.3): black/gold strip framed by an
 * animated Islamic ornamental border (PopupBorderView), small xconn logo,
 * compact title/body and compact controls. Auto-dismiss is handled by the
 * caller (20 seconds by default).
 * Shared by OverlayService and PopupActivity so both look identical.
 */
public final class PopupStrip {
    private PopupStrip() {}

    public interface Actions {
        void onClose();
        void onSnooze();
        void onOpen(); // may be null label -> button hidden
    }

    public static FrameLayout build(Context ctx, String title, String body,
                                    String openLabel, final Actions actions) {
        FrameLayout frame = new FrameLayout(ctx);
        frame.setBackgroundResource(R.drawable.hero_bg);
        // Popup transparency setting: background/border fade, text stays readable.
        int opacity = Prefs.popupOpacity(ctx);
        if (frame.getBackground() != null) {
            android.graphics.drawable.Drawable bg = frame.getBackground().mutate();
            bg.setAlpha(opacity * 255 / 100);
            frame.setBackground(bg);
        }
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        OrnamentView orn = new OrnamentView(ctx);
        orn.setAlpha(Math.max(0.35f, opacity / 100f));
        frame.addView(orn, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout row = Ui.row(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(ctx, 20), Ui.dp(ctx, 13), Ui.dp(ctx, 20), Ui.dp(ctx, 13));

        row.addView(Ui.logoMark(ctx, 52));

        LinearLayout texts = Ui.column(ctx);
        texts.setPadding(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 12), 0);
        TextView t = Ui.text(ctx, title, 17, Ui.GOLD, true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(t);
        TextView b = Ui.text(ctx, body, 15, Ui.TEXT, false);
        b.setMaxLines(2);
        b.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(b);
        row.addView(texts, Ui.weightLp(1, 0));

        if (openLabel != null && !openLabel.isEmpty()) {
            Button open = Ui.button(ctx, openLabel, 14);
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { actions.onOpen(); }
            });
            row.addView(open, new LinearLayout.LayoutParams(Ui.dp(ctx, 150), Ui.dp(ctx, 46)));
        }
        Button snooze = Ui.button(ctx, "بعد 10 دقائق", 14);
        snooze.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onSnooze(); }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.dp(ctx, 150), Ui.dp(ctx, 46));
        sp.setMargins(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6), 0);
        row.addView(snooze, sp);

        Button close = Ui.button(ctx, "إغلاق", 14);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onClose(); }
        });
        row.addView(close, new LinearLayout.LayoutParams(Ui.dp(ctx, 120), Ui.dp(ctx, 46)));

        frame.addView(row, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        // Animated ornamental border above everything (non-clickable).
        PopupBorderView border = new PopupBorderView(ctx);
        border.setAlpha(Math.max(0.55f, opacity / 100f));
        frame.addView(border, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return frame;
    }
}
