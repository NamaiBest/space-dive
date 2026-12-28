// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.animation.ValueAnimator;
import android.app.AppOpsManager;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;

/** A small moving picture of what to tap in Android's settings. It is drawn, and does not show or read the real screen. */
final class Guide extends View {
    private final Motion.Again again = new Motion.Again(this);
    static final String ACCESS = "access", ASSISTANT = "assistant", RESTRICTED = "restricted";
    private static final int LIST = 0, SWITCH = 1, ASK = 2, MENU = 3, RADIO = 4;
    private static final int EACH = 2800;

    private static final class Step {
        final String say, page;
        final int kind, target;
        final String[] rows;
        Step(String say, String page, int kind, int target, String... rows) { this.say = say; this.page = page; this.kind = kind; this.target = target; this.rows = rows; }
    }

    private static boolean samsung() { return "samsung".equalsIgnoreCase(Build.MANUFACTURER); }

    private static Step[] steps(String what) {
        String app = "Space Dive";
        if (what.equals(ASSISTANT)) return new Step[]{
            new Step("Tap Space Dive", "Digital assistant", RADIO, 1, "Google", app),
            new Step("Tap OK", "Digital assistant", ASK, 1, "Use " + app + "?", "Cancel", "OK")};
        if (what.equals(RESTRICTED)) return new Step[]{
            new Step("Tap the three dots", "App info", MENU, -1),
            new Step("Allow restricted settings", "App info", MENU, 0, "Allow restricted…")};
        Step turn = new Step("Turn on the switch", app, SWITCH, 0, samsung() ? "Off" : "Use " + app),
            allow = new Step("Tap Allow", app, ASK, 1, "Allow " + app + "?", "Deny", "Allow");
        return samsung() ? new Step[]{new Step("Tap Installed apps", "Accessibility", LIST, 1, "Accessibility shortcuts", "Installed apps"),
                new Step("Tap Space Dive", "Installed apps", LIST, 1, "Another app", app), turn, allow}
            : new Step[]{new Step("Find Space Dive", "Accessibility", LIST, 1, "Downloaded apps", app), turn, allow};
    }

    /** The same steps in words, for a screen reader and for a phone that cannot float a window. */
    static String words(String what) {
        StringBuilder b = new StringBuilder();
        for (Step s : steps(what)) b.append(b.length() == 0 ? "" : what.equals(RESTRICTED) ? ", then " : ". ").append(b.length() > 0 && what.equals(RESTRICTED) ? "tap " : "").append(s.say);
        return b.append('.').toString();
    }

    static Intent page(Context c, String what) {
        Intent i = new Intent(what.equals(ACCESS) ? Settings.ACTION_ACCESSIBILITY_SETTINGS : what.equals(ASSISTANT) ? Settings.ACTION_VOICE_INPUT_SETTINGS : Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        if (what.equals(RESTRICTED)) i.setData(Uri.parse("package:" + c.getPackageName()));
        if (what.equals(ACCESS)) {
            // Many phones scroll to this row and light it up. The others ignore it.
            String row = new ComponentName(c, ChatLinkService.class).flattenToString();
            android.os.Bundle b = new android.os.Bundle();
            b.putString(":settings:fragment_args_key", row);
            i.putExtra(":settings:fragment_args_key", row).putExtra(":settings:show_fragment_args", b);
        }
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    static boolean done(Context c, String what) { return what.equals(ACCESS) ? ChatLinkService.available() : what.equals(ASSISTANT) && Assist.chosen(c); }

    /** Android 13 and later hold back accessibility for apps installed from a file, until the person allows it. */
    static boolean held(Context c) {
        if (Build.VERSION.SDK_INT < 33) return false;
        try {
            int mode = c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow("android:access_restricted_settings", Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ERRORED || mode == AppOpsManager.MODE_IGNORED;
        } catch (RuntimeException unknown) { return false; }
    }

    static void open(Context c, String what) { c.startActivity(new Intent(c, GuideActivity.class).putExtra("what", what).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); }

    // ---- The picture

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private final Path tick = new Path();
    private final RectF box = new RectF();
    private final Mark mark = new Mark();
    private final Step[] steps;
    private final long began = SystemClock.uptimeMillis();
    private boolean finished;

    Guide(Context c, String what) {
        super(c);
        steps = steps(what);
        setContentDescription(words(what));
    }

    void finished() { finished = true; setContentDescription("Done"); invalidate(); }

    private void round(Canvas c, float l, float t, float r, float b, float corner, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRoundRect(l, t, r, b, corner, corner, p);
    }
    private void words(Canvas c, String s, float x, float y, float size, int color, boolean medium, float room) {
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(medium ? Glass.MEDIUM : Typeface.DEFAULT);
        p.setTextSize(size);
        p.setColor(color);
        float wide = p.measureText(s);
        if (wide > room) p.setTextSize(size * room / wide);
        c.drawText(s, x, y, p);
    }
    private static float ease(float t) { return Motion.OUT.getInterpolation(Math.max(0, Math.min(1, t))); }

    /** Everything is drawn on a sheet of 100 by 92 units. */
    @Override protected void onDraw(Canvas c) {
        float u = Math.min(getWidth() / 100f, getHeight() / 92f);
        c.translate((getWidth() - 100 * u) / 2, (getHeight() - 92 * u) / 2);
        c.scale(u, u);
        if (finished) { finish(c); return; }
        boolean move = ValueAnimator.areAnimatorsEnabled();
        long now = SystemClock.uptimeMillis() - began;
        int n = (int) (now / EACH % steps.length);
        float t = move ? now % EACH / (float) EACH : .3f;
        Step s = steps[n];
        // What to do, with its number.
        round(c, 3, 3, 14, 14, 5.5f, 0xffffffff);
        p.setTextAlign(Paint.Align.CENTER);
        words(c, "" + (n + 1), 8.5f, 11.3f, 7.6f, Glass.INK, true, 9);
        p.setTextAlign(Paint.Align.LEFT);
        words(c, s.say, 18, 11.5f, 8.4f, 0xffffffff, true, 79);
        // A piece of the settings page.
        round(c, 3, 20, 97, 89, 9, 0xff12161d);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(.5f);
        p.setColor(0x33ffffff);
        c.drawRoundRect(3.2f, 20.2f, 96.8f, 88.8f, 9, 9, p);
        // Android puts this question at the bottom of the screen, where the guide floats.
        words(c, s.kind == ASK ? "Drag this box if it’s in the way" : s.page, 10, 32.5f, 6.6f, 0xffc6ccd6, true, 80);
        float press = move ? ease((t - .42f) / .1f) * (1 - ease((t - .6f) / .12f)) : 0, after = move ? ease((t - .55f) / .14f) : 0;
        float x = 78, y = 74;
        if (s.kind == LIST || s.kind == RADIO) {
            for (int i = 0; i < s.rows.length; i++) {
                float top = 39 + i * 24;
                row(c, top, i == s.target, s.rows[i], i == s.target && s.kind == RADIO || s.kind == RADIO, s.kind == RADIO && (i == s.target ? after > .5f : after <= .5f));
            }
            y = 39 + s.target * 24 + 13;
        } else if (s.kind == SWITCH) {
            row(c, 45, true, after > .5f && samsung() ? "On" : s.rows[0], false, false);
            float on = after, sx = 72;
            round(c, sx, 50, sx + 18, 60, 5, blend(0xff59616e, Glass.GO, on));
            p.setColor(0xffffffff);
            c.drawCircle(sx + 5 + 8 * on, 55, 3.8f, p);
            x = 81; y = 57;
        } else if (s.kind == ASK) {
            round(c, 9, 40, 91, 83, 8, 0xff262c36);
            words(c, s.rows[0], 15, 53, 6.8f, 0xffffffff, true, 70);
            words(c, s.rows[1], 20, 73, 7, 0xffa3abb8, true, 26);
            round(c, 52, 64, 87, 78, 7, 0xffffffff);
            p.setTextAlign(Paint.Align.CENTER);
            words(c, s.rows[2], 69.5f, 73.5f, 7, Glass.INK, true, 30);
            p.setTextAlign(Paint.Align.LEFT);
            ring(c, 52, 64, 87, 78, 7, t);
            x = 69.5f; y = 73;
        } else {
            p.setColor(0xffffffff);
            for (int i = 0; i < 3; i++) c.drawCircle(88, 27 + i * 3, 1.1f, p);
            if (s.target < 0) { ring(c, 82, 23, 94, 37, 5, t); round(c, 10, 42, 24, 56, 4, 0xff2a313c); mark.still(c, 17, 49, 10); words(c, "Space Dive", 29, 52, 7, 0xffffffff, true, 50); x = 88; y = 31; }
            else { round(c, 26, 40, 93, 58, 6, 0xff303744); words(c, s.rows[0], 32, 51.4f, 6.6f, 0xffffffff, true, 56); ring(c, 26, 40, 93, 58, 6, t); x = 74; y = 52; }
        }
        if (move) {
            // A fingertip comes in, presses and leaves.
            float in = ease((t - .18f) / .22f), out = ease((t - .72f) / .16f), size = 6.4f - 1.6f * press;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(Math.round(150 * in * (1 - out)), 255, 255, 255));
            c.drawCircle(x + 6 * (1 - in), y + 14 * (1 - in), size, p);
            if (after > 0 && after < 1) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1);
                p.setColor(Color.argb(Math.round(130 * (1 - after)), 255, 255, 255));
                c.drawCircle(x, y, 5 + 8 * after, p);
            }
        }
        if (move) postInvalidateOnAnimation(); else again.in(EACH);
    }

    private void row(Canvas c, float top, boolean lit, String name, boolean radio, boolean chosen) {
        round(c, 8, top, 92, top + 20, 6, lit ? 0xff39414f : 0xff1d222b);
        float left = 14;
        if (radio) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.1f);
            p.setColor(chosen ? 0xffffffff : 0xff7b8492);
            c.drawCircle(17, top + 10, 3, p);
            p.setStyle(Paint.Style.FILL);
            if (chosen) c.drawCircle(17, top + 10, 1.6f, p);
            left = 25;
        }
        if (name.equals("Space Dive")) { mark.still(c, left + 5, top + 10, 11); left += 14; }
        words(c, name, left, top + 12.6f, 7, lit ? 0xffffffff : 0xff8b94a2, lit, 88 - left);
        if (lit) ring(c, 8, top, 92, top + 20, 6, 0);
    }

    private void ring(Canvas c, float l, float t, float r, float b, float corner, float at) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.1f);
        p.setColor(0xffffffff);
        c.drawRoundRect(l - .9f, t - .9f, r + .9f, b + .9f, corner + .9f, corner + .9f, p);
    }

    private static int blend(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private void finish(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Glass.GO);
        c.drawCircle(50, 38, 18, p);
        tick.reset();
        tick.moveTo(41.5f, 38.5f);
        tick.lineTo(47.8f, 44.6f);
        tick.lineTo(59, 32);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Glass.INK);
        c.drawPath(tick, p);
        p.setTextAlign(Paint.Align.CENTER);
        words(c, "Done", 50, 74, 10, 0xffffffff, true, 90);
        p.setTextAlign(Paint.Align.LEFT);
    }
}
