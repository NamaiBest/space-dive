// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.ArrayList;
import java.util.List;

/**
 * What was asked lately and how each request ended, so that "do that again" or "send it to her instead" makes
 * sense. Text only: Memory decides where it is kept. Anything that speaks of a password or a code is left out.
 */
final class Recall {
    static final int KEEP = 20, SENT = 8, MOST = 2600;
    static final long LIFE = 7 * 86400000L;

    /** Stricter than on a screen, where "pin code" may be a postcode: leaving one of those out costs nothing. */
    private static final java.util.regex.Pattern PRIVATE = java.util.regex.Pattern.compile("(?iu)\\bpin\\b|\\bcodes?\\b.*\\d{3}|\\d{3}.*\\bcodes?\\b|(?:\\d[ -]?){12,}");
    private static boolean secret(String s) { return Guard.secret(s) || PRIVATE.matcher(s).find(); }

    static final class Turn {
        final long at;
        final String asked, result;
        boolean wrong;
        Turn(long at, String asked, String result) { this.at = at; this.asked = asked; this.result = result; }
    }
    private final List<Turn> all = new ArrayList<>();

    /** One line, so that a result can never look like another request. */
    private static String line(String s, int max) {
        s = s == null ? "" : s.replaceAll("[\\p{Cntrl}\\p{Cf}\\p{Zl}\\p{Zp}\\s]+", " ").trim();
        return s.length() <= max ? s : s.substring(0, max - 1).trim() + "…";
    }

    boolean add(long now, String asked, String result) {
        asked = line(asked, 400);
        result = line(result, 300);
        if (asked.isEmpty() || secret(asked) || secret(result)) return false;
        all.add(new Turn(now, asked, result));
        while (all.size() > KEEP) all.remove(0);
        return true;
    }
    /** The person said that the last result was not what they wanted. */
    void wrong() { if (!all.isEmpty()) all.get(all.size() - 1).wrong = true; }
    void clear() { all.clear(); }
    int size(long now) { age(now); return all.size(); }
    /** Also drops entries from the future, which appear when the clock is set back. */
    private void age(long now) { all.removeIf(t -> now - t.at > LIFE || t.at > now + 60000); }

    private static String ago(long ms) {
        long m = ms / 60000, h = m / 60, d = h / 24;
        return m < 1 ? "just now" : m < 60 ? m + " min ago" : h < 24 ? h + (h == 1 ? " hour ago" : " hours ago") : d + (d == 1 ? " day ago" : " days ago");
    }

    /** For the planner: the newest requests that fit, oldest first. */
    String tell(long now) {
        age(now);
        StringBuilder out = new StringBuilder();
        for (int i = all.size() - 1, n = 0; i >= 0 && n < SENT; i--, n++) {
            Turn t = all.get(i);
            String one = "[" + ago(now - t.at) + "] goal: " + t.asked + "\nresult: " + t.result + (t.wrong ? " (the user said this was wrong)" : "") + "\n";
            if (out.length() + one.length() > MOST) break;
            out.insert(0, one);
        }
        return out.toString().trim();
    }

    String save() {
        StringBuilder out = new StringBuilder();
        for (Turn t : all) out.append(t.at).append('\t').append(t.wrong ? 1 : 0).append('\t').append(t.asked).append('\t').append(t.result).append('\n');
        return out.toString();
    }
    static Recall load(String saved) {
        Recall r = new Recall();
        for (String row : saved.split("\n")) {
            String[] f = row.split("\t", -1);
            if (f.length != 4 || !f[0].matches("\\d{1,15}")) continue;
            if (r.add(Long.parseLong(f[0]), f[2], f[3])) r.all.get(r.all.size() - 1).wrong = f[1].equals("1");
        }
        return r;
    }
}
