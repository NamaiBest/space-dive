// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.List;

/** Gestures stay on the screen, away from its edges, and go the way they say. */
public class TouchTest {
    static int count;
    static void check(boolean ok, String why) { count++; if (!ok) throw new AssertionError(why); }
    public static void main(String[] a) {
        String[] ways = {"left", "right", "up", "down"};
        for (int[] size : new int[][]{{1080, 2340, 3}, {1440, 3120, 4}, {720, 1600, 2}, {2340, 1080, 3}, {1812, 2176, 3}}) {
            int w = size[0], h = size[1]; float dp = size[2];
            int[] safe = {(int) (32 * dp), (int) (48 * dp), w - (int) (32 * dp), h - (int) (48 * dp)};
            int[][] boxes = {{0, 0, w, h}, {0, h / 2, w, h / 2 + (int) (72 * dp)}, {w - (int) (90 * dp), h / 3, w, h / 3 + (int) (48 * dp)}, {0, 0, (int) (60 * dp), (int) (60 * dp)}};
            for (int[] box : boxes) for (String verb : new String[]{"hold", "double", "swipe", "zoom", "drag", "scroll"}) for (String way : ways) {
                String value = verb.equals("zoom") ? way.equals("left") ? "in" : "out" : way;
                List<Touch> all = Touch.of(verb, value, box, boxes[1], safe, dp, 400);
                if (all == null) continue;
                for (Touch t : all) {
                    for (int[] p : t.path()) check(p[0] >= safe[0] && p[0] <= safe[2] && p[1] >= safe[1] && p[1] <= safe[3], verb + " " + way + " leaves the safe area");
                    check(t.x >= box[0] && t.x <= box[2] && t.y >= box[1] && t.y <= box[3], verb + " " + way + " starts on another item");
                    check(t.time > 0 && t.time + t.rest + t.at < 3000, "Short");
                    if (verb.matches("swipe|scroll")) check(way.equals("left") ? t.toX < t.x && t.toY == t.y : way.equals("right") ? t.toX > t.x && t.toY == t.y : way.equals("up") ? t.toY < t.y && t.toX == t.x : t.toY > t.y && t.toX == t.x, verb + " " + way + " goes elsewhere");
                }
            }
            int[] all = boxes[0];
            for (String way : ways) check(Touch.of("swipe", way, all, null, safe, dp, 400) != null, "The whole screen has room to swipe " + way);
            List<Touch> in = Touch.of("zoom", "in", all, null, safe, dp, 400), out = Touch.of("zoom", "out", all, null, safe, dp, 400);
            check(in.size() == 2 && gap(in, false) < gap(in, true) && gap(out, false) > gap(out, true), "Two fingers, apart or together");
        }
        int[] safe = {96, 144, 984, 2196}, row = {0, 600, 1080, 780};
        check(Touch.of("hold", "", row, null, safe, 3, 1500).get(0).time > 1500, "Holds as long as this phone asks for");
        List<Touch> twice = Touch.of("double", "", row, null, safe, 3, 400);
        check(twice.size() == 2 && twice.get(1).at - twice.get(0).at - twice.get(0).time >= 40 && twice.get(1).at < 300, "Two taps, neither one nor too late");
        check(Touch.of("hold", "", new int[]{0, 0, 1080, 100}, null, safe, 3, 400) == null, "Nothing along the edge");
        check(Touch.of("drag", "", row, null, safe, 3, 400) == null, "A drag needs an end");
        check(Touch.of("zoom", "in", new int[]{200, 600, 260, 660}, null, safe, 3, 400) == null, "Too small for two fingers");
        check(Touch.of("fly", "", row, null, safe, 3, 400) == null, "Unknown");
        for (String s : new String[]{"swipe left", "zoom in", "drag 12", "slide 0", "slide 100", "hold ", "tap x"}) check(Control.way(s.split(" ")[0], s.substring(s.indexOf(' ') + 1)), s);
        for (String s : new String[]{"swipe ", "swipe sideways", "zoom 5", "drag Milk", "drag -1", "slide 101", "slide half"}) check(!Control.way(s.split(" ")[0], s.substring(s.indexOf(' ') + 1)), s);
        for (String s : new String[]{"I'm not a robot", "Solve the CAPTCHA", "Verify you are human", "Slide to complete the puzzle", "Drag the slider to verify"}) check(Guard.person(s), s);
        for (String s : new String[]{"Slide to pay", "Robot vacuum", "Puzzle games", "Human resources", "Drag to reorder"}) check(!Guard.person(s), s);
        System.out.println(count + " gesture checks passed");
    }
    static double gap(List<Touch> two, boolean end) {
        Touch a = two.get(0), b = two.get(1);
        return end ? Math.hypot(a.toX - b.toX, a.toY - b.toY) : Math.hypot(a.x - b.x, a.y - b.y);
    }
}
