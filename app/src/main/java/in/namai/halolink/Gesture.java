// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Real touches, for what a control does not offer by itself. Unlike a press, a touch lands on whatever is there. So it
 * is only made where the app's own window is on top all the way, never on Space Dive's bar, the keyboard or a prompt.
 */
final class Gesture {
    private Gesture() { }

    /** Makes the gesture and tells whether it was completed. False at once if it may not or cannot be made. */
    static boolean make(AccessibilityService s, int window, String verb, String value, Rect on, Rect to, BooleanSupplier still, Consumer<Boolean> then) {
        Rect all = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        float dp = s.getResources().getDisplayMetrics().density;
        int side = Math.round(32 * dp), end = Math.round(48 * dp);
        int[] safe = {all.left + side, all.top + end, all.right - side, all.bottom - end};
        List<Touch> fingers = Touch.of(verb, value, box(on), to == null ? null : box(to), safe, dp, ViewConfiguration.getLongPressTimeout());
        if (fingers == null || !clear(s, window, fingers)) return false;
        GestureDescription.Builder now = new GestureDescription.Builder();
        for (Touch t : fingers) {
            if (t.rest > 0) return drag(s, window, t, fingers, still, then);
            now.addStroke(new GestureDescription.StrokeDescription(line(t), t.at, t.time));
        }
        return s.dispatchGesture(now.build(), new Result(then), null);
    }
    /** Pick up, look once more at what is in front, then move and let go. */
    private static boolean drag(AccessibilityService s, int window, Touch t, List<Touch> fingers, BooleanSupplier still, Consumer<Boolean> then) {
        // Android looks at the finger every 100 ms, and ends this part when it no longer moves. Two pixels to and fro keep it down.
        Path rest = new Path(), here = new Path(), way = new Path();
        int looks = (int) (t.rest + 99) / 100, end = t.x + looks % 2 * 2;
        rest.moveTo(t.x, t.y);
        for (int i = 1; i <= looks; i++) rest.lineTo(t.x + i % 2 * 2, t.y);
        here.moveTo(end, t.y);
        way.moveTo(end, t.y);
        way.lineTo(t.toX, t.toY);
        GestureDescription.StrokeDescription pick = new GestureDescription.StrokeDescription(rest, 0, looks * 100L, true);
        return s.dispatchGesture(new GestureDescription.Builder().addStroke(pick).build(), new Result(held -> {
            boolean go = held && still.getAsBoolean() && clear(s, window, fingers);
            // Without a way there, it is put back where it was.
            if (held) {
                GestureDescription.StrokeDescription move = pick.continueStroke(go ? way : here, 0, go ? t.time : 50, false);
                if (s.dispatchGesture(new GestureDescription.Builder().addStroke(move).build(), new Result(done -> then.accept(go && done)), null)) return;
            }
            then.accept(false);
        }), null);
    }
    private static Path line(Touch t) {
        Path p = new Path();
        p.moveTo(t.x, t.y);
        if (t.x != t.toX || t.y != t.toY) p.lineTo(t.toX, t.toY);
        return p;
    }
    private static int[] box(Rect r) { return new int[]{r.left, r.top, r.right, r.bottom}; }
    /** Is this app's window the first one at every point? The list has the topmost window first. */
    private static boolean clear(AccessibilityService s, int window, List<Touch> fingers) {
        List<AccessibilityWindowInfo> windows = s.getWindows();
        Rect r = new Rect();
        for (Touch t : fingers) for (int[] p : t.path()) {
            boolean ours = false;
            for (AccessibilityWindowInfo w : windows) {
                w.getBoundsInScreen(r);
                if (r.contains(p[0], p[1])) { ours = w.getId() == window; break; }
            }
            if (!ours) return false;
        }
        return true;
    }
    private static final class Result extends AccessibilityService.GestureResultCallback {
        private final Consumer<Boolean> then;
        Result(Consumer<Boolean> then) { this.then = then; }
        @Override public void onCompleted(GestureDescription g) { then.accept(true); }
        @Override public void onCancelled(GestureDescription g) { then.accept(false); }
    }
}
