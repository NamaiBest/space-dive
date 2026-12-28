// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** The mark's five shapes, their order, and the promise that it never jumps or shows a dot in the middle. */
final class MarkTest {
    private static int checks;
    private static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }

    public static void main(String[] args) {
        for (int a = 0; a < MarkShape.COUNT; a++) for (int s = 0; s <= 20; s++) {
            MarkShape m = new MarkShape();
            m.between(MarkShape.of(a), MarkShape.of((a + 1) % MarkShape.COUNT), s / 20f);
            boolean fits = true, sane = true;
            for (int i = 0; i < MarkShape.POINTS; i++) {
                fits &= m.outer[i] <= 10.41f;
                sane &= m.inner[i] >= 0 && m.inner[i] <= m.outer[i] + .001f;
            }
            check(fits, "shape " + a + " leaves its square at " + s);
            check(sane, "shape " + a + " turns inside out at " + s);
            check(Math.hypot(m.x - 12, m.y - 12) + Math.max(m.wide, m.tall) + m.line / 2 <= 10.41, "the second ring leaves the body");
            // A small opening on its own in the middle would be the dot again.
            float hole = 0;
            for (float r : m.inner) hole = Math.max(hole, r);
            double off = Math.hypot(m.innerX - 12, m.innerY - 12);
            check(hole > 3.5 || hole == 0 || off > 1.5, "a dot in the middle, shape " + a + " at " + s);
        }
        MarkShape.Cycle c = new MarkShape.Cycle();
        for (long t = 0; t < 5000; t += 16) check(c.at(t, false) == 0 && c.from == MarkShape.ORBIT && !c.changing(), "it moves at rest");
        StringBuilder order = new StringBuilder("0");
        int seen = 0;
        float last = 0;
        for (long t = 5000; t < 5000 + 5 * (MarkShape.Cycle.REST + MarkShape.Cycle.MORPH) + 400; t += 16) {
            float p = c.at(t, true);
            check(p >= 0 && p < 1, "progress out of range");
            if (c.to == seen) check(p >= last || !c.changing(), "it runs backwards");
            if (c.to != seen) { seen = c.to; order.append(c.to); }
            last = p;
        }
        check(order.toString().equals("012340"), "order was " + order);
        c.reset();
        long t = 0;
        while (c.to != MarkShape.CRESCENT) c.at(t += 16, true);
        c.at(t += 100, false);
        check(c.to == MarkShape.CRESCENT, "a change was cut short");
        while (c.changing() && c.to != MarkShape.ORBIT) c.at(t += 16, false);
        check(c.from == MarkShape.CRESCENT && c.to == MarkShape.ORBIT, "it does not go straight home");
        c.at(t += MarkShape.Cycle.MORPH + 16, false);
        check(c.from == MarkShape.ORBIT && !c.changing(), "it does not reach home");
        c.at(t += 60000, true);
        c.at(t += 16, true);
        check(!c.changing(), "a new task skips Orbit");
        while (!c.changing()) c.at(t += 16, true);
        c.at(t += 30000, true);
        check(c.from == MarkShape.HALO && !c.changing(), "a late frame skips a shape");
        System.out.println("PASS mark: " + checks + " checks.");
    }
}
