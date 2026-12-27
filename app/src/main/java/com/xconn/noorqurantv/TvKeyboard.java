package com.xconn.noorqurantv;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

/**
 * In-app D-pad keyboard (v1.10): Arabic + English layouts for remote control,
 * black/gold styling via Ui buttons with clear focus. Used in search fields
 * instead of (or alongside) the system keyboard.
 */
public final class TvKeyboard {
    private TvKeyboard() {}

    private static final String[][] AR = {
        {"١","٢","٣","٤","٥","٦","٧","٨","٩","٠"},
        {"ض","ص","ث","ق","ف","غ","ع","ه","خ","ح","ج","د"},
        {"ش","س","ي","ب","ل","ا","ت","ن","م","ك","ط"},
        {"ئ","ء","ؤ","ر","لا","ى","ة","و","ز","ظ","ذ"},
    };
    private static final String[][] EN = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l"},
        {"z","x","c","v","b","n","m","-","'"},
    };

    /** Builds the keyboard panel bound to {@code box}; confirm runs on بحث/تأكيد. */
    public static LinearLayout create(final Activity act, final EditText box, final Runnable confirm) {
        final LinearLayout panel = Ui.panel(act, false);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        final boolean[] arabic = {Lang.rtl(act)};
        final boolean[] caps = {false};
        final LinearLayout keysHolder = Ui.column(act);
        keysHolder.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        panel.addView(keysHolder);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = new Runnable() {
            @Override public void run() {
                keysHolder.removeAllViews();
                String[][] rows = arabic[0] ? AR : EN;
                for (String[] rowKeys : rows) {
                    LinearLayout row = Ui.row(act);
                    row.setLayoutDirection(arabic[0] ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                    for (final String k : rowKeys) {
                        final String label = (!arabic[0] && caps[0]) ? k.toUpperCase() : k;
                        Button b = Ui.button(act, label, 15);
                        b.setMinHeight(Ui.dp(act, 40));
                        b.setMinimumHeight(Ui.dp(act, 40));
                        b.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { insert(box, label); }
                        });
                        row.addView(b, Ui.weightLp(1, Ui.dp(act, 2)));
                    }
                    keysHolder.addView(row);
                }
                // Control row
                LinearLayout ctrl = Ui.row(act);
                ctrl.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                ctrl.addView(ctrlBtn(act, arabic[0] ? "English" : "عربي", new View.OnClickListener() {
                    @Override public void onClick(View v) { arabic[0] = !arabic[0]; rebuild[0].run(); }
                }), Ui.weightLp(2, Ui.dp(act, 2)));
                if (!arabic[0]) {
                    ctrl.addView(ctrlBtn(act, caps[0] ? "abc" : "ABC", new View.OnClickListener() {
                        @Override public void onClick(View v) { caps[0] = !caps[0]; rebuild[0].run(); }
                    }), Ui.weightLp(1, Ui.dp(act, 2)));
                }
                ctrl.addView(ctrlBtn(act, "مسافة", new View.OnClickListener() {
                    @Override public void onClick(View v) { insert(box, " "); }
                }), Ui.weightLp(3, Ui.dp(act, 2)));
                ctrl.addView(ctrlBtn(act, "حذف ⌫", new View.OnClickListener() {
                    @Override public void onClick(View v) { backspace(box); }
                }), Ui.weightLp(2, Ui.dp(act, 2)));
                ctrl.addView(ctrlBtn(act, "مسح", new View.OnClickListener() {
                    @Override public void onClick(View v) { box.setText(""); }
                }), Ui.weightLp(1, Ui.dp(act, 2)));
                ctrl.addView(ctrlBtn(act, "بحث ✓", new View.OnClickListener() {
                    @Override public void onClick(View v) { if (confirm != null) confirm.run(); }
                }), Ui.weightLp(2, Ui.dp(act, 2)));
                ctrl.addView(ctrlBtn(act, "كيبورد النظام", new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        box.setShowSoftInputOnFocus(true);
                        box.requestFocus();
                        InputMethodManager imm = (InputMethodManager)
                                act.getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.showSoftInput(box, InputMethodManager.SHOW_IMPLICIT);
                    }
                }), Ui.weightLp(2, Ui.dp(act, 2)));
                ctrl.addView(ctrlBtn(act, "إغلاق", new View.OnClickListener() {
                    @Override public void onClick(View v) { panel.setVisibility(View.GONE); }
                }), Ui.weightLp(1, Ui.dp(act, 2)));
                keysHolder.addView(ctrl);
            }
        };
        rebuild[0].run();
        return panel;
    }

    private static Button ctrlBtn(Activity act, String label, View.OnClickListener l) {
        Button b = Ui.button(act, label, 13);
        b.setMinHeight(Ui.dp(act, 40));
        b.setMinimumHeight(Ui.dp(act, 40));
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(l);
        return b;
    }

    private static void insert(EditText box, String s) {
        int start = Math.max(0, box.getSelectionStart());
        int end = Math.max(start, box.getSelectionEnd());
        box.getText().replace(start, end, s);
        box.setSelection(start + s.length());
    }

    private static void backspace(EditText box) {
        int start = Math.max(0, box.getSelectionStart());
        int end = Math.max(start, box.getSelectionEnd());
        if (end > start) {
            box.getText().delete(start, end);
            box.setSelection(start);
        } else if (start > 0) {
            box.getText().delete(start - 1, start);
            box.setSelection(start - 1);
        }
    }
}
