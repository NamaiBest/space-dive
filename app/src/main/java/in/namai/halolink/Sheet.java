// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.app.Dialog;
import android.view.*;
import android.widget.*;

/** A choice or a question, in a sheet at the bottom of the screen. */
final class Sheet {
    private final Activity on;
    private final Dialog dialog;
    final LinearLayout body;

    Sheet(Activity a, String title, String message) {
        on = a;
        dialog = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
        body = content(a, title, message);
    }

    static LinearLayout content(Activity a, String title, String message) {
        LinearLayout l = Glass.stack(a);
        l.setPadding(Glass.dp(a, 20), Glass.dp(a, 24), Glass.dp(a, 20), Glass.dp(a, 18));
        TextView t = Glass.text(a, title, 21, Glass.TEXT, true);
        t.setPadding(Glass.dp(a, 4), 0, Glass.dp(a, 4), 0);
        Glass.add(l, t, 0);
        if (message != null) {
            TextView m = Glass.text(a, message, 15, Glass.SOFT, false);
            m.setPadding(Glass.dp(a, 4), 0, Glass.dp(a, 4), 0);
            Glass.add(l, m, 10);
        }
        return l;
    }

    Sheet then(String words, Runnable act) {
        Glass.add(body, Glass.primary(on, words, v -> { close(); act.run(); }), 22);
        Glass.add(body, Glass.plain(on, "Cancel", v -> close()), 6);
        return this;
    }

    /** For typing in: kept out of screenshots and the list of recent apps, and it shrinks to stay above the keyboard. */
    Sheet hidden() {
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return this;
    }

    void close() { if (dialog.isShowing()) dialog.dismiss(); }

    void show() {
        if (on.isFinishing() || on.isDestroyed()) return;
        ScrollView scroll = new ScrollView(on);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body);
        dialog.setContentView(scroll);
        scroll.setBackground(Glass.sheet(on, Glass.lift(dialog.getWindow())));
        scroll.setClipToOutline(true);
        scroll.setTranslationY(Glass.dp(on, 60));
        scroll.setAlpha(0);
        dialog.show();
        scroll.animate().translationY(0).alpha(1).setDuration(Motion.ARRIVE).setInterpolator(Motion.OUT).start();
    }
}
