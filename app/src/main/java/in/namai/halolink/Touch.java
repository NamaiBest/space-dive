// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.ArrayList;
import java.util.List;

/** Where the fingers go in a gesture, and when. Only geometry, in pixels and milliseconds. */
final class Touch {
    static final int LEFT = 0, TOP = 1, RIGHT = 2, BOTTOM = 3;
    /** One finger, from here to there. rest: how long it stays before it moves. */
    final long at, rest, time;
    final int x, y, toX, toY;
    private Touch(long at, long rest, long time, int x, int y, int toX, int toY) {
        this.at = at; this.rest = rest; this.time = time; this.x = x; this.y = y; this.toX = toX; this.toY = toY;
    }

    /**
     * The gesture on this part of the screen. Null if there is no room for it.
     * to: where a drag ends. safe: the screen without the strips along its edges, where Android has gestures of its own.
     * dp: pixels in one dp. hold: how long this phone takes to notice a long press.
     */
    static List<Touch> of(String verb, String value, int[] box, int[] to, int[] safe, float dp, int hold) {
        int[] b = inside(box, safe);
        if (b == null) return null;
        List<Touch> out = new ArrayList<>();
        int x = (b[LEFT] + b[RIGHT]) / 2, y = (b[TOP] + b[BOTTOM]) / 2, w = b[RIGHT] - b[LEFT], h = b[BOTTOM] - b[TOP];
        switch (verb) {
            case "hold": out.add(new Touch(0, 0, hold + 300, x, y, x, y)); return out;
            case "double":
                out.add(new Touch(0, 0, 50, x, y, x, y));
                out.add(new Touch(150, 0, 50, x, y, x, y));
                return out;
            case "drag": {
                int[] t = to == null ? null : inside(to, safe);
                if (t == null) return null;
                out.add(new Touch(0, hold + 200, 700, x, y, (t[LEFT] + t[RIGHT]) / 2, (t[TOP] + t[BOTTOM]) / 2));
                return out;
            }
            case "swipe": case "scroll": {
                boolean side = value.matches("left|right"), back = value.matches("left|up");
                int size = side ? w : h, from = side ? x : y, way = Math.max(size * 3 / 5, Math.round(160 * dp));
                // Starts on the far side of the item, so there is room to move.
                from += (back ? 1 : -1) * size * 3 / 10;
                int end = from + (back ? -way : way), least = side ? safe[LEFT] : safe[TOP], most = side ? safe[RIGHT] : safe[BOTTOM];
                end = Math.max(least, Math.min(most, end));
                if (Math.abs(end - from) < 48 * dp) return null;
                out.add(side ? new Touch(0, 0, 260, from, y, end, y) : new Touch(0, 0, 260, x, from, x, end));
                return out;
            }
            case "zoom": {
                int near = Math.round(28 * dp), far = Math.min(w, h) * 2 / 5;
                if (far < near + 24 * dp) return null;
                boolean in = !value.equals("out");
                for (int s = -1; s < 2; s += 2) {
                    int c = s * near * 7 / 10, d = s * far * 7 / 10;
                    out.add(in ? new Touch(0, 0, 420, x + c, y + c, x + d, y + d) : new Touch(0, 0, 420, x + d, y + d, x + c, y + c));
                }
                return out;
            }
            default: return null;
        }
    }
    private static int[] inside(int[] a, int[] b) {
        int[] r = {Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.min(a[2], b[2]), Math.min(a[3], b[3])};
        return r[2] - r[0] < 4 || r[3] - r[1] < 4 ? null : r;
    }
    /** Points along the way, to check what lies there. */
    int[][] path() {
        int[][] p = new int[9][];
        for (int i = 0; i < p.length; i++) p[i] = new int[]{x + (toX - x) * i / 8, y + (toY - y) * i / 8};
        return p;
    }
}
