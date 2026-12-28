// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/**
 * The five shapes of the Space Dive mark on a 24-unit square, described the same way so that any one
 * can melt into any other: a round body with an inner edge, a second ring, and a cut across the middle.
 * Orbit is the logo. The others only appear while it works. No Android code, so it can be tested.
 */
final class MarkShape {
    static final int ORBIT = 0, HALO = 1, CRESCENT = 2, DEPTH = 3, PLANET = 4, COUNT = 5, POINTS = 360;
    static final float MIDDLE = 12, TILT = -35;
    /** Distance from the middle to the body's outer and inner edge, all the way round. */
    final float[] outer = new float[POINTS], inner = new float[POINTS];
    /** The middle of the inner edge. */
    float innerX = MIDDLE, innerY = MIDDLE;
    /** The second ring: centre, two radii, line width. */
    float x = MIDDLE, y = MIDDLE, wide = 9.2f, tall = 9.2f, line;
    /** How far the cut is open, 0 to 1. */
    float cut;

    static MarkShape of(int which) {
        MarkShape m = new MarkShape();
        for (int i = 0; i < POINTS; i++) {
            m.outer[i] = 10.2f;
            m.inner[i] = 8.2f;
        }
        switch (which) {
            case ORBIT: m.tall = 4.6f; m.line = 2; break;
            case HALO: m.halo(); break;
            case CRESCENT:
                for (int i = 0; i < POINTS; i++) m.inner[i] = reach(degrees(i), 1.9, -48, 7.4, true);
                break;
            case DEPTH:
                for (int i = 0; i < POINTS; i++) { m.outer[i] = 10.4f; m.inner[i] = 8.4f; }
                m.x += (float) (4.4 * Math.cos(Math.toRadians(58)));
                m.y += (float) (4.4 * Math.sin(Math.toRadians(58)));
                m.wide = m.tall = 5;
                m.line = 2;
                break;
            case PLANET:
                // The opening closes into the cut, not into a dot in the middle.
                java.util.Arrays.fill(m.inner, 0);
                m.innerX += (float) (2.8 * Math.sin(Math.toRadians(-TILT)));
                m.innerY += (float) (2.8 * Math.cos(Math.toRadians(-TILT)));
                m.tall = 3;
                m.cut = 1;
                break;
            default: throw new IllegalArgumentException();
        }
        return m;
    }

    /** A hairline at 62 degrees that swells clockwise to a round head at 40. */
    private void halo() {
        for (int i = 0; i < POINTS; i++) {
            double a = degrees(i), along = (a - 62 + 360) % 360, past = along - 338, edge = Math.toDegrees(Math.asin(1.5 / 8.7));
            if (past <= 0) inner[i] = (float) (10.2 - 3 * (.1 + .9 * along / 338));
            else if (past < edge) {
                outer[i] = reach(a, 8.7, 40, 1.5, true);
                inner[i] = reach(a, 8.7, 40, 1.5, false);
            } else outer[i] = inner[i] = (float) (8.57 + 1.5 * (past - edge) / (22 - edge));
        }
    }

    static double degrees(int i) { return i * 360d / POINTS; }

    /** How far a ray from the middle travels to the far or near side of a circle centred `off` away at angle `at`. */
    private static float reach(double ray, double off, double at, double radius, boolean far) {
        double turn = Math.toRadians(ray - at), side = off * Math.sin(turn), half = Math.sqrt(Math.max(0, radius * radius - side * side));
        return (float) (off * Math.cos(turn) + (far ? half : -half));
    }

    /** This shape becomes the one `t` of the way from a to b. */
    void between(MarkShape a, MarkShape b, float t) {
        for (int i = 0; i < POINTS; i++) {
            outer[i] = mix(a.outer[i], b.outer[i], t);
            inner[i] = mix(a.inner[i], b.inner[i], t);
        }
        innerX = mix(a.innerX, b.innerX, t);
        innerY = mix(a.innerY, b.innerY, t);
        x = mix(a.x, b.x, t);
        y = mix(a.y, b.y, t);
        wide = mix(a.wide, b.wide, t);
        tall = mix(a.tall, b.tall, t);
        line = mix(a.line, b.line, t);
        cut = mix(a.cut, b.cut, t);
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** Orbit, Halo, Crescent, Depth, Planet, and round again while there is work. Otherwise home to Orbit. */
    static final class Cycle {
        static final int REST = 800, MORPH = 620;
        int from = ORBIT, to = ORBIT;
        private long since = -1;

        /** Call for every frame. Returns 0 to 1, the progress from `from` to `to` before easing. */
        float at(long now, boolean working) {
            if (from != to) {
                float t = (now - since) / (float) MORPH;
                if (t < 1) return Math.max(0, t);
                from = to;
                // Late frames never make it skip a shape.
                since = now;
            }
            if (!working && from == ORBIT) { since = -1; return 0; }
            if (since < 0) since = now;
            // A change that has started always finishes, so the mark never jumps.
            if (!working || now - since >= REST) {
                to = working ? (from + 1) % COUNT : ORBIT;
                since = now;
            }
            return 0;
        }

        boolean changing() { return from != to; }

        void reset() { from = to = ORBIT; since = -1; }
    }
}
