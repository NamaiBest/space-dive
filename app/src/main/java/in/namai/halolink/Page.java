// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.view.*;
import android.widget.*;

/** The frame shared by the pages behind the home screen. */
abstract class Page extends Activity {
    LinearLayout body;
    int dp(int n) { return Glass.dp(this, n); }
    void add(View v, int top) { Glass.add(body, v, top); }
    TextView label(CharSequence text, int size, int color, int gap) {
        TextView l = Glass.text(this, text, size, color, size >= 18);
        add(l, gap);
        return l;
    }
    Button button(String text, View.OnClickListener f) { Button b = Glass.button(this, text, f); add(b, 12); return b; }
    /** A titled sheet of glass. */
    LinearLayout group(String title) {
        if (title != null) add(Glass.heading(this, title), 28);
        LinearLayout rows = Glass.pane(this);
        add(rows, title == null ? 20 : 10);
        return rows;
    }
    void page(String title) {
        body = Glass.page(this, .095f, .5f);
        ImageButton back = new ImageButton(this);
        back.setImageDrawable(new Icon(this, "back", 22));
        back.setContentDescription("Back");
        back.setBackground(Glass.ripple(new Glass.Pane(back, 0, 30)));
        back.setPadding(0, 0, 0, 0);
        Motion.press(back);
        back.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(48), dp(48));
        body.addView(back, p);
        label(title, 30, Glass.TEXT, 26);
    }
}
