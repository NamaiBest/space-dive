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
    /** The light running around the screen when Space Dive starts: away at once, then gently home. */
    static final TimeInterpolator SWEEP = new PathInterpolator(.3f, .1f, .2f, 1);
    static final int SURGE = 850;
    /** One turn of the color around the edge of the screen. Slow, so it stays in the corner of the eye. */
    static final long AROUND = 9000;
    static final int PRESS = 120, SWAP = 160, LEAVE = 180, SHRINK = 200, GROW = 260, ARRIVE = 280;
    private static final float PRESSED = .97f;

    private Motion() { }

    /** The moment of the next slow frame, about thirty in a second. Everything that moves slowly shares it, so it is drawn together. */
    static final int FRAME = 33;
    static long next(long now) { return (now / FRAME + 1) * FRAME; }

    /** Draws a view again later. Asking twice still means once, so extra redraws never start a second loop. */
    static final class Again implements Runnable {
        private final View view;
        Again(View v) { view = v; }
        void soon() { long now = android.os.SystemClock.uptimeMillis(); in(next(now) - now); }
        void in(long time) { view.removeCallbacks(this); view.postDelayed(this, time); }
        @Override public void run() { view.invalidate(); }
    }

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
