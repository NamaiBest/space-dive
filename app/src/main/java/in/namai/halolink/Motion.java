// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.animation.TimeInterpolator;
import android.view.View;
import android.view.animation.PathInterpolator;

/**
 * Every curve and duration in the app, in one place. Things arrive fast and settle, leave a little
 * faster than they came, and answer a finger at once. Loops are linear and only mean "working".
 * With Android's "Remove animations" on, all of it happens instantly.
 */
final class Motion {
    /** Arriving, leaving and answering a touch. */
    static final TimeInterpolator OUT = new PathInterpolator(.23f, 1, .32f, 1);
    /** The pill opening and closing like a sheet. */
    static final TimeInterpolator SHEET = new PathInterpolator(.32f, .72f, 0, 1);
    /** Something already on screen changing shape. */
    static final TimeInterpolator MOVE = new PathInterpolator(.77f, 0, .175f, 1);
    static final int PRESS = 120, SWAP = 160, LEAVE = 180, SHRINK = 200, GROW = 260, ARRIVE = 280;
    private static final float PRESSED = .97f;

    private Motion() { }

    /** The control gives a little under the finger. It can be let go at any moment. */
    static void press(View v) {
        StateListAnimator s = new StateListAnimator();
        s.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, scale(PRESSED, PRESS));
        s.addState(new int[0], scale(1, SWAP));
        v.setStateListAnimator(s);
    }

    private static AnimatorSet scale(float to, int time) {
        AnimatorSet both = new AnimatorSet();
        // No target yet: the list gives each animator its view.
        both.playTogether(ObjectAnimator.ofFloat(null, View.SCALE_X, to), ObjectAnimator.ofFloat(null, View.SCALE_Y, to));
        both.setDuration(time);
        both.setInterpolator(OUT);
        return both;
    }
}
