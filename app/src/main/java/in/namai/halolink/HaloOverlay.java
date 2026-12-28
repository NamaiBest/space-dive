// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;

import static android.view.WindowManager.LayoutParams;

/**
 * What the person sees while Halo works: a glow around the whole screen, and a slim pill that
 * uses the space on both sides of the camera. The current step is on the left, what it is about
 * on the right, then a microphone button and a red stop button. The pill grows downwards only for a question or a result.
 * One band of color goes slowly around the screen: softer when ready, full while working, amber when the
 * person is needed. Then it also outlines the field or button that is meant.
 */
final class HaloOverlay {
    private static final int[] SPECTRUM = {
        0xff38edff, 0xff2580ff, 0xff6842ff, 0xffb05aff, 0xffff62bc,
        0xffffb758, 0xffff5f8c, 0xff974bff, 0xff386aff, 0xff38edff
    };
    private static final int[] AMBER = {0xffffb84d, 0xffff8a3c, 0xffffd27a, 0xffff9f45, 0xffffb84d};
    static final int READY = 0, WORK = 1, YOURS = 2;
    private int mode;
    private final Context ui;
    private final WindowManager wm;
    private final float density;
    private final Edge edge;
    private final Island island;
    private final LayoutParams edgeParams, islandParams;
    private boolean edgeAdded, islandAdded, acting, muted;
    private Runnable onTap, onMute, onStop;
    private Rect camera;
    private int row, words;
    /** Sizes only, for the status page. */
    static String shape = "not shown yet";
    private final Runnable place = this::reflow;
    private final ArgbEvaluator mix = new ArgbEvaluator();
    /** The power button was held, so the light comes from there. Otherwise it comes from the camera, where the pill opens. */
    static boolean fromPower;

    HaloOverlay(Context service) {
        ui = service;
        wm = ui.getSystemService(WindowManager.class);
        density = ui.getResources().getDisplayMetrics().density;
        edgeParams = window("Space Dive light", LayoutParams.FLAG_NOT_TOUCHABLE);
        islandParams = window("Space Dive controls", 0);
        edge = new Edge();
        island = new Island();
    }

    private LayoutParams window(String label, int moreFlags) {
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT,
                LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                moreFlags | LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | LayoutParams.FLAG_LAYOUT_IN_SCREEN | LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        p.setTitle(label);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.softInputMode = LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        if (Build.VERSION.SDK_INT >= 30) {
            p.setFitInsetsTypes(0);
            p.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else p.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    /** What the light says from the next show() on. */
    void mode(int now) { mode = now; }

    /** Outlines the place on the screen where the person is needed. at: in screen coordinates, or null for none. tag: a few words beside it. */
    void point(Rect at, String tag) { edge.point(at, tag); }

    /** acting: the edge glows. awake: the screen stays on. side: a few words. body: a sentence below the row, or null for the slim pill. */
    void show(boolean acting, boolean awake, String title, String side, String body, boolean muted, Runnable tap, Runnable mute, Runnable stop) {
        this.acting = acting;
        island.mic.mute(muted);
        onTap = tap;
        onMute = mute;
        onStop = stop;
        island.render(title, side, body);
        int on = awake ? LayoutParams.FLAG_KEEP_SCREEN_ON : 0;
        islandParams.flags = islandParams.flags & ~LayoutParams.FLAG_KEEP_SCREEN_ON | on;
        try {
            if (!edgeAdded) {
                wm.addView(edge, edgeParams);
                edgeAdded = true;
                edge.begin();
            }
            reflow();
            if (!islandAdded) {
                wm.addView(island, islandParams);
                islandAdded = true;
                island.open();
                edge.post(place);
            } else wm.updateViewLayout(island, islandParams);
            edge.light();
        } catch (RuntimeException failure) {
            remove();
            throw failure;
        }
    }

    /** The pill folds back into the camera and the glow goes out. Touches pass through at once. */
    void close() {
        onTap = onMute = onStop = null;
        if (!islandAdded || !ValueAnimator.areAnimatorsEnabled()) { remove(); return; }
        islandParams.flags = (islandParams.flags | LayoutParams.FLAG_NOT_TOUCHABLE) & ~LayoutParams.FLAG_KEEP_SCREEN_ON;
        try { wm.updateViewLayout(island, islandParams); }
        catch (IllegalArgumentException gone) { remove(); return; }
        edge.out();
        island.leave();
    }

    /** How loud the voice is, from 0 to 1. The light answers it. */
    void hear(float loud) {
        if (muted || !islandAdded) return;
        edge.hear(loud);
        if (!acting || mode == READY) island.invalidate();
        if (loud > .05f) island.mic.invalidate();
    }

    private void remove() {
        edge.removeCallbacks(place);
        edge.halt();
        island.halt();
        if (islandAdded) {
            islandAdded = false;
            try { wm.removeViewImmediate(island); } catch (IllegalArgumentException ignored) { }
        }
        if (edgeAdded) {
            edgeAdded = false;
            try { wm.removeViewImmediate(edge); } catch (IllegalArgumentException ignored) { }
        }
    }

    private int dp(float n) { return Math.round(density * n); }

    /** Centre the row on a camera hole at the top centre, or hang it just below the status bar. */
    @SuppressWarnings("deprecation")
    private void reflow() {
        if (!edgeAdded) return;
        Point size = new Point();
        if (Build.VERSION.SDK_INT >= 30) {
            Rect all = wm.getMaximumWindowMetrics().getBounds();
            size.set(all.width(), all.height());
        } else wm.getDefaultDisplay().getRealSize(size);
        if (edge.getWidth() > 0) size.set(edge.getWidth(), edge.getHeight());
        WindowInsets insets = edge.getRootWindowInsets();
        if (insets == null && Build.VERSION.SDK_INT >= 30) insets = wm.getMaximumWindowMetrics().getWindowInsets();
        DisplayCutout cutout = insets == null ? null : insets.getDisplayCutout();
        camera = null;
        if (cutout != null) for (Rect r : cutout.getBoundingRects())
            if (r.top <= 0 && Math.abs(r.centerX() - size.x / 2) < size.x / 6) camera = r;
        int bar = insets == null ? dp(28) : insets.getStableInsetTop();
        float glass = corner(ui, insets, 0, size.x, size.y, density);
        PillShape at = new PillShape(size.x, size.y, density, glass,
                camera == null ? null : new int[]{camera.left, camera.top, camera.right, camera.bottom}, bar);
        row = at.row;
        words = at.words;
        int top = at.y, width = at.width;
        shape = size.x + "x" + size.y + " density=" + density + " corner=" + Math.round(glass) + " camera=" + camera
                + " pill=" + at.x + "," + at.y + " " + at.width + "x" + at.row + " text<=" + at.words;
        islandParams.x = at.x;
        // The window reaches a little past the pill, so the buttons are easier to hit.
        islandParams.y = Math.max(0, top - dp(4));
        islandParams.width = width;
        islandParams.height = island.arrange(top - islandParams.y, width, islandParams.x);
        if (islandAdded) wm.updateViewLayout(island, islandParams);
    }

    /** The curve of the glass, in pixels. */
    static float corner(Context ui, WindowInsets insets, int i, int width, int height, float density) {
        if (Build.VERSION.SDK_INT >= 31 && insets != null) {
            RoundedCorner corner = insets.getRoundedCorner(i);
            if (corner != null && corner.getRadius() > 0) {
                if (!"samsung".equalsIgnoreCase(Build.MANUFACTURER)) return corner.getRadius();
                int panel = 0;
                Display screen = ui.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
                if (screen != null) for (Display.Mode m : screen.getSupportedModes())
                    panel = Math.max(panel, Math.min(m.getPhysicalWidth(), m.getPhysicalHeight()));
                return PillShape.glass(corner.getRadius(), Math.round(density * 160), android.util.DisplayMetrics.DENSITY_DEVICE_STABLE,
                        Math.min(width, height), panel);
            }
        }
        return 26f * density;
    }

    // A single continuous contour in screen coordinates, parallel to the edge of the glass.
    static void contour(Context ui, Path path, RectF rect, WindowInsets insets, int width, int height, float density) {
        float inset = 1.5f*density;
        rect.set(inset, inset, width-inset, height-inset);
        float[] radii = new float[8];
        for (int i=0; i<4; i++) {
            radii[2*i]=radii[2*i+1]=Math.max(0,corner(ui,insets,i,width,height,density)-inset);
        }
        path.reset();
        path.addRoundRect(rect, radii, Path.Direction.CW);
    }

    /**
     * Light around the edge of the glass. At the start it runs out from one point in both directions, meets on the
     * far side and settles. Then it moves with the voice, rests in silence, and stays lit while Space Dive works.
     */
    private final class Edge extends View {
        private final Motion.Again again = new Motion.Again(this);
        private static final long REST = 2200;
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG), filament = new Paint(Paint.ANTI_ALIAS_FLAG), wave = new Paint();
        private final SweepGradient spectrum = new SweepGradient(0, 0, SPECTRUM, null);
        private final RadialGradient ripple = new RadialGradient(0, 0, 1, new int[]{0, 0, 0x1f4f7dff, 0x4d9b7bff, 0x59ff86cf, 0x1fffb27a, 0},
                new float[]{0, .38f, .66f, .82f, .90f, .96f, 1}, Shader.TileMode.CLAMP);
        private final Matrix transform = new Matrix(), spread = new Matrix();
        private final RectF rim = new RectF();
        // Many thin, faint layers, so the falloff reads as light and not as bands.
        private final float[] widths = new float[18];
        private final int[] alphas = new int[18];
        private final Path outline = new Path(), lit = new Path();
        private final PathMeasure round = new PathMeasure();
        /** strength: how bright now. voice: how loud, smoothed. run: how far the start has come, from 0 to 1. */
        private float strength, voice, target, run = 1, from;
        private float startX, startY;
        private long frame, heard;
        private boolean leaving;
        private ValueAnimator surge;
        private final SweepGradient amber = new SweepGradient(0, 0, AMBER, null);
        /** How much of the light says "you are needed", from 0 to 1. */
        private float need;
        /** The outlined place, on its way to where it should be. seen: how visible it is. */
        private final RectF spot = new RectF(), wantedSpot = new RectF(), hole = new RectF();
        private boolean pointing;
        private float seen;
        private String tag = "";
        private final Path around = new Path();
        private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), words = new Paint(Paint.ANTI_ALIAS_FLAG);

        Edge() {
            super(ui);
            setVisibility(INVISIBLE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            glow.setStyle(Paint.Style.STROKE);
            glow.setStrokeCap(Paint.Cap.ROUND);
            glow.setShader(spectrum);
            filament.setStyle(Paint.Style.STROKE);
            filament.setColor(0x88ffffff);
            filament.setStrokeWidth(.85f * density);
            wave.setShader(ripple);
            line.setStrokeCap(Paint.Cap.ROUND);
            words.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            words.setTextSize(13.5f * density);
            for (int i = 0; i < widths.length; i++) {
                float t = i / (widths.length - 1f);
                widths[i] = density * (float) (96 * Math.pow(3 / 96d, t));
                alphas[i] = Math.round(4 + 100 * (float) Math.pow(t, 2.6));
            }
            alphas[widths.length - 1] = 255;
        }

        private void trace(WindowInsets insets, int w, int h) {
            contour(ui, outline, rim, insets, w, h, density);
            round.setPath(outline, false);
            aim();
        }
        /** The point on the edge where the light starts. */
        private void aim() {
            boolean upright = getHeight() >= getWidth();
            startX = fromPower && upright ? getWidth() : getWidth() / 2f;
            // The power button is on the right, a little above the middle, on nearly every phone.
            startY = fromPower && upright ? getHeight() * .40f : 0;
            float[] at = new float[2];
            float best = Float.MAX_VALUE, all = round.getLength();
            for (int i = 0; i < 240 && all > 0; i++) {
                round.getPosTan(all * i / 240, at, null);
                float dx = at[0] - startX, dy = at[1] - startY, far = dx * dx + dy * dy;
                if (far < best) { best = far; from = all * i / 240; }
            }
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            trace(getRootWindowInsets(), w, h);
            post(place);
        }

        void begin() {
            leaving = false;
            heard = SystemClock.uptimeMillis();
            strength = voice = target = 0;
            aim();
            if (!ValueAnimator.areAnimatorsEnabled()) { run = 1; return; }
            run = 0;
            surge = ValueAnimator.ofFloat(0, 1).setDuration(Motion.SURGE);
            surge.setInterpolator(Motion.SWEEP);
            surge.addUpdateListener(a -> { run = (float) a.getAnimatedValue(); invalidate(); });
            surge.start();
        }

        void light() {
            leaving = false;
            if (acting) heard = SystemClock.uptimeMillis();
            wake();
        }
        void out() { leaving = true; wake(); }
        void hear(float loud) {
            target = Math.max(0, Math.min(1, loud));
            if (target > .18f) { heard = SystemClock.uptimeMillis(); if (getVisibility() != VISIBLE) wake(); }
        }
        void point(Rect at, String name) {
            boolean on = at != null && !at.isEmpty() && at.height() < getHeight() * .8f;
            if (!on && !pointing) return;
            if (on) {
                float out = 6 * density, side = 5 * density;
                wantedSpot.set(Math.max(side, at.left - out), Math.max(side, at.top - out), Math.min(getWidth() - side, at.right + out), Math.min(getHeight() - side, at.bottom + out));
                // The first one appears in place. After that it glides along.
                if (!pointing && seen < .02f) { spot.set(wantedSpot); spot.inset(-14 * density, -14 * density); }
                tag = name;
            }
            pointing = on;
            wake();
        }
        private void wake() {
            if (pointing || seen > 0 || wanted() > 0 || strength > 0) { if (getVisibility() != VISIBLE) { frame = 0; setVisibility(VISIBLE); } invalidate(); }
        }
        private float wanted() {
            if (leaving) return 0;
            if (acting) return mode == READY ? .8f : 1;
            if (pointing) return .7f;
            return !muted && SystemClock.uptimeMillis() - heard < REST ? .6f : 0;
        }

        void halt() {
            if (surge != null) surge.cancel();
            surge = null;
            run = 1;
            strength = voice = target = need = seen = 0;
            pointing = false;
        }

        @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            trace(insets, getWidth(), getHeight());
            post(place);
            invalidate();
            return insets;
        }

        @Override protected void onDraw(Canvas canvas) {
            if (!edgeAdded || rim.isEmpty()) return;
            boolean animate = ValueAnimator.areAnimatorsEnabled();
            long now = SystemClock.uptimeMillis();
            float passed = frame == 0 ? .016f : Math.min(.1f, (now - frame) / 1000f), goal = wanted();
            frame = now;
            if (animate) {
                // It comes up quickly and goes down slowly, so speech reads as one movement.
                strength += (goal - strength) * (1 - (float) Math.exp(-passed * (leaving ? 14 : goal > strength ? 9 : 3)));
                voice += (target - voice) * (1 - (float) Math.exp(-passed * (target > voice ? 7 : 2.5f)));
                target *= (float) Math.exp(-passed * 3);
                need += ((mode == YOURS ? 1 : 0) - need) * (1 - (float) Math.exp(-passed * 4));
                seen += ((pointing && !leaving ? 1 : 0) - seen) * (1 - (float) Math.exp(-passed * (pointing ? 9 : 14)));
                float glide = 1 - (float) Math.exp(-passed * 14);
                spot.set(spot.left + (wantedSpot.left - spot.left) * glide, spot.top + (wantedSpot.top - spot.top) * glide,
                        spot.right + (wantedSpot.right - spot.right) * glide, spot.bottom + (wantedSpot.bottom - spot.bottom) * glide);
            } else { strength = goal; voice = 0; need = mode == YOURS ? 1 : 0; seen = pointing ? 1 : 0; spot.set(wantedSpot); }
            if (goal == 0 && strength < .012f && seen < .012f) {
                strength = seen = 0;
                // A dark glow costs nothing: its window goes away until it is needed again.
                post(() -> { if (wanted() == 0 && strength == 0 && !pointing) setVisibility(INVISIBLE); });
                return;
            }
            aim(spectrum, animate ? (now % Motion.AROUND) * (360f / Motion.AROUND) : 0);
            float start = 1 - run, bright = Math.min(1, strength + .9f * voice * strength + .85f * start), wide = .72f + .28f * strength + .6f * voice * (leaving ? strength : 1) + 1.1f * start;
            Path path = outline;
            if (run < 1) {
                float all = round.getLength(), reach = all * run / 2, a = from - reach, b = from + reach;
                lit.rewind();
                if (a < 0) { round.getSegment(a + all, all, lit, true); round.getSegment(0, b, lit, true); }
                else if (b > all) { round.getSegment(a, all, lit, true); round.getSegment(0, b - all, lit, true); }
                else round.getSegment(a, b, lit, true);
                path = lit;
                // One soft ring crosses the screen with it.
                float far = (float) Math.hypot(getWidth(), getHeight()) * 1.15f * run;
                if (far > 1) {
                    spread.setScale(far, far);
                    spread.postTranslate(startX, startY);
                    ripple.setLocalMatrix(spread);
                    wave.setAlpha(Math.round(255 * Math.min(1, start * 1.6f)));
                    canvas.drawRect(0, 0, getWidth(), getHeight(), wave);
                }
            }
            ring(canvas, path, spectrum, bright * (start + run * (1 - need)), wide);
            if (need > .02f) {
                aim(amber, animate ? (now % Motion.AROUND) * (360f / Motion.AROUND) : 0);
                ring(canvas, path, amber, bright * need * run, wide);
            }
            filament.setAlpha(Math.round(135 * bright));
            canvas.drawPath(path, filament);
            if (seen > .012f) spot(canvas, now, animate);
            if (!animate) { if (!acting && goal > 0 && !pointing) again.in(REST); }
            else if (run < 1 || voice > .03f || Math.abs(goal - strength) > .02f || seen > .012f && seen < .98f) postInvalidateOnAnimation();
            else again.soon();
        }

        /** Turns a sweep of color. Scaled to the display aspect ratio, so that it moves evenly along the long sides too. */
        private void aim(SweepGradient light, float degrees) {
            transform.setRotate(degrees);
            transform.postScale(getWidth() / (float) getHeight(), 1f);
            transform.postTranslate(rim.centerX(), rim.centerY());
            light.setLocalMatrix(transform);
        }
        private void ring(Canvas canvas, Path path, Shader light, float bright, float wide) {
            if (bright < .01f) return;
            glow.setShader(light);
            for (int i = 0; i < widths.length; i++) {
                glow.setStrokeWidth(widths[i] * (i == widths.length - 1 ? 1 : wide));
                glow.setAlpha(Math.round(alphas[i] * Math.min(1, bright)));
                canvas.drawPath(path, glow);
            }
        }
        /** The rest of the screen steps back a little. The place itself stays clear, with a line drawn under it and a few words beside it. */
        private void spot(Canvas canvas, long now, boolean animate) {
            float d = density, r = Math.min(18 * d, spot.height() / 2), swell = animate ? .5f - .5f * (float) Math.cos(now % 5000L / 5000d * Math.PI * 2) : .5f;
            around.rewind();
            around.setFillType(Path.FillType.EVEN_ODD);
            around.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
            around.addRoundRect(spot, r, r, Path.Direction.CW);
            shade.setStyle(Paint.Style.FILL);
            shade.setColor(Color.argb(Math.round(92 * seen), 4, 6, 12));
            canvas.drawPath(around, shade);
            line.setStyle(Paint.Style.STROKE);
            for (int i = 5; i >= 0; i--) {
                line.setColor(Color.argb(Math.round((i == 0 ? 255 : 34) * seen), 255, 190, 92));
                line.setStrokeWidth((i == 0 ? 2.2f : 2.2f + i * (2.4f + 1.6f * swell)) * d);
                canvas.drawRoundRect(spot, r, r, line);
            }
            // The underline is drawn from the left, stays, and is drawn again.
            float t = animate ? now % 5000L / 5000f : 1, reach = 1 - (float) Math.pow(1 - Math.min(1, t / .26f), 3), left = spot.left + r, right = spot.right - r;
            boolean below = spot.bottom + 40 * d < getHeight();
            float y = below ? spot.bottom + 8 * d : spot.top - 8 * d;
            line.setStrokeWidth(4 * d);
            line.setColor(Color.argb(Math.round(255 * seen * (t > .9f ? (1 - t) / .1f : 1)), 255, 214, 140));
            if (!animate) line.setAlpha(255);
            if (right > left) canvas.drawLine(left, y, left + (right - left) * reach, y, line);
            if (tag.isEmpty()) return;
            float wide = words.measureText(tag) + 26 * d, tall = 30 * d, x = Math.max(10 * d, Math.min(getWidth() - wide - 10 * d, spot.centerX() - wide / 2));
            float top = below ? y + 9 * d : y - 9 * d - tall;
            hole.set(x, top, x + wide, top + tall);
            shade.setColor(Color.argb(Math.round(255 * seen), 255, 200, 112));
            canvas.drawRoundRect(hole, tall / 2, tall / 2, shade);
            words.setColor(Color.argb(Math.round(255 * seen), 20, 14, 4));
            canvas.drawText(tag, x + 13 * d, top + tall / 2 + 4.8f * d, words);
        }
    }

    private TextView label(float size, boolean fixed, String face, int color) {
        TextView text = new TextView(ui);
        text.setTextSize(fixed ? TypedValue.COMPLEX_UNIT_DIP : TypedValue.COMPLEX_UNIT_SP, size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create(face, Typeface.NORMAL));
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setIncludeFontPadding(false);
        text.setGravity(Gravity.CENTER_VERTICAL);
        return text;
    }

    /** Opens from the camera cutout. The mark rests as Orbit and changes shape only while there is work. */
    private final class Island extends FrameLayout {
        private final Motion.Again again = new Motion.Again(this);
        // The row has a fixed height, so its text does too. The sentence below follows the person's font size.
        private final TextView title = label(14, true, "sans-serif-medium", 0xffffffff);
        private final TextView side = label(13.5f, true, "sans-serif", 0xffe4e9f5);
        private final TextView body = label(14, false, "sans-serif", 0xfff1f4fb);
        private final Round stop = new Round(true), mic = new Round(false);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), border = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Mark mark = new Mark();
        private final RectF pill = new RectF();
        private final Matrix turn = new Matrix();
        private final SweepGradient ring = new SweepGradient(0, 0, SPECTRUM, null);
        private ValueAnimator growth;
        private ValueAnimator stretch;
        /** bottom: where the pill should end. shown: where it ends right now, while it opens or closes. */
        private float grown = 1, bottom, shown;
        private boolean leaving;
        private int inset;

        Island() {
            super(ui);
            setWillNotDraw(false);
            setLayoutDirection(LAYOUT_DIRECTION_LTR);
            setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
            // Without this, Android draws a grey focus rectangle over the window and squares off the pill.
            setFocusable(false);
            setDefaultFocusHighlightEnabled(false);
            for (Round b : new Round[]{mic, stop}) {
                b.setFocusable(false);
                b.setDefaultFocusHighlightEnabled(false);
            }
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(density * 1.2f);
            title.setSingleLine(true);
            side.setSingleLine(true);
            body.setEllipsize(null);
            body.setLineSpacing(0, 1.12f);
            // If the words do not all fit, the newest stay in view.
            body.setGravity(Gravity.BOTTOM);
            addView(title);
            addView(side);
            addView(body);
            addView(mic);
            addView(stop);
            setOnClickListener(v -> { if (onTap != null) onTap.run(); });
        }

        void render(String left, String right, String below) {
            title.setText(left);
            side.setText(right);
            // Green words are something the person can do.
            side.setTextColor(muted ? Glass.SOFT : mode == YOURS && acting ? Glass.WAIT : acting && mode == WORK ? 0xffe4e9f5 : Glass.GO);
            boolean text = below != null && !below.isEmpty(), was = body.getVisibility() == VISIBLE && !leaving;
            if (text) {
                leaving = false;
                body.setText(below);
                body.setVisibility(VISIBLE);
                body.animate().cancel();
                if (!was && ValueAnimator.areAnimatorsEnabled()) {
                    body.setAlpha(0);
                    body.animate().alpha(1).setDuration(Motion.SWAP).setInterpolator(Motion.OUT).start();
                } else body.setAlpha(1);
            } else if (was) {
                // The words stay while the pill closes over them.
                leaving = true;
                if (ValueAnimator.areAnimatorsEnabled()) body.animate().alpha(0).setDuration(Motion.PRESS).setInterpolator(Motion.OUT).start();
            }
            stop.setContentDescription(acting ? "Stop" : "Close");
            mic.setContentDescription(muted ? "Unmute microphone" : "Mute microphone");
            mic.invalidate();
            invalidate();
        }

        private void put(View v, int left, int top, int width, int height) {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.max(0, width), height);
            p.leftMargin = left;
            p.topMargin = top;
            v.setLayoutParams(p);
        }

        /** A slightly smaller word is better than half a word. */
        private void fit(TextView t, float size, int room) {
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
            float need = t.getPaint().measureText(t.getText().toString()) + dp(2);
            if (need > room) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, Math.max(10f, size * room / need));
        }

        /** Place everything around the camera and return the window height. */
        int arrange(int top, int width, int x) {
            inset = top;
            int ring = dp(40), gap = dp(3), red = width - dp(PillShape.STOP), grey = red - dp(PillShape.MUTE);
            int from = ring, to = grey, middle = width / 2;
            int leftEnd = camera == null ? middle : camera.left - x - gap, rightStart = camera == null ? middle : camera.right - x + gap;
            // With nothing on the right and no camera in the way, the left side may use the whole row.
            if (side.length() == 0 && camera == null) leftEnd = to;
            put(title, from, top, leftEnd - from, row);
            // The mute button has an empty margin at its left.
            int sideRoom = to + dp(4) - rightStart;
            put(side, rightStart, top, sideRoom, row);
            fit(title, 14, leftEnd - from);
            fit(side, 13.5f, sideRoom);
            side.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            put(mic, grey, 0, red - grey, row + top + dp(4));
            put(stop, red, 0, width - red, row + top + dp(4));
            bottom = top + row;
            if (body.getVisibility() == VISIBLE && !leaving) {
                int margin = dp(18), wide = width - margin * 2;
                // An approval has to show everything it is about, so large text gives way before any words do.
                float size = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14, getResources().getDisplayMetrics()), least = 11 * density;
                int all;
                while (true) {
                    body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
                    body.measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                    all = body.getMeasuredHeight();
                    if (all <= words || size <= least) break;
                    size = Math.max(least, size * .92f);
                }
                int tall = Math.min(all, words);
                put(body, margin, top + row + dp(3), wide, tall);
                bottom += dp(3) + tall + dp(15);
            }
            stretch();
            invalidate();
            return Math.round(Math.max(bottom, shown)) + dp(4);
        }

        private void stretch() {
            if (stretch != null) {
                if ((float) stretch.getAnimatedFraction() < 1 && aim == bottom) return;
                stretch.cancel();
            }
            aim = bottom;
            if (shown == 0 || shown == bottom || !ValueAnimator.areAnimatorsEnabled()) {
                shown = bottom;
                stretch = null;
                if (leaving) { leaving = false; body.setVisibility(GONE); }
                return;
            }
            ValueAnimator a = ValueAnimator.ofFloat(shown, bottom).setDuration(bottom > shown ? Motion.GROW : Motion.SHRINK);
            a.setInterpolator(Motion.SHEET);
            a.addUpdateListener(v -> { shown = (float) v.getAnimatedValue(); invalidate(); });
            a.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator done) {
                    if (stretch != a) return;
                    stretch = null;
                    if (leaving) { leaving = false; body.setVisibility(GONE); }
                    // Give the space below back to the app underneath.
                    edge.post(place);
                }
            });
            stretch = a;
            a.start();
        }
        private float aim;

        /** The words never show outside the pill while it moves. */
        @Override protected boolean drawChild(Canvas canvas, View child, long time) {
            if (child != body) return super.drawChild(canvas, child, time);
            canvas.save();
            canvas.clipRect(0, inset + row, getWidth(), Math.max(inset + row, shown - dp(6)));
            boolean more = super.drawChild(canvas, child, time);
            canvas.restore();
            return more;
        }

        void open() {
            if (!ValueAnimator.areAnimatorsEnabled()) return;
            growth = ValueAnimator.ofFloat(0f, 1f).setDuration(Motion.ARRIVE);
            growth.setInterpolator(Motion.OUT);
            growth.addUpdateListener(a -> size((float) a.getAnimatedValue()));
            size(0f);
            growth.start();
        }

        void leave() {
            if (growth != null) growth.cancel();
            if (stretch != null) { ValueAnimator s = stretch; stretch = null; s.cancel(); }
            ValueAnimator a = growth = ValueAnimator.ofFloat(grown, 0f).setDuration(Motion.SHRINK);
            a.setInterpolator(Motion.SHEET);
            a.addUpdateListener(v -> { size((float) v.getAnimatedValue()); setAlpha(Math.min(1, grown * 2)); });
            a.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator done) { if (growth == a) remove(); }
            });
            a.start();
        }

        void halt() {
            ValueAnimator last = growth;
            growth = null;
            if (last != null) last.cancel();
            if (stretch != null) { ValueAnimator s = stretch; stretch = null; s.cancel(); }
            body.animate().cancel();
        }

        private void size(float value) {
            grown = value;
            float ink = Math.max(0, (value - .45f) / .55f);
            title.setAlpha(ink);
            side.setAlpha(ink);
            mic.setAlpha(ink);
            stop.setAlpha(ink);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float d = density, w = getWidth();
            float small = row * .5f, half = small + (w * .5f - d - small) * grown;
            float end = inset + row + (shown - inset - row) * grown;
            pill.set(w * .5f - half, inset, w * .5f + half, end);
            float r = Math.min(pill.height() * .5f, 28 * d);
            // Mostly solid behind the row, where the clock and battery would otherwise show through the words.
            fill.setShader(new LinearGradient(0, inset, 0, Math.max(end, inset + row * 2), 0xf00a0c14, 0xd80a0c14, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(pill, r, r, fill);
            boolean animate = ValueAnimator.areAnimatorsEnabled(), working = mode == WORK && acting;
            long t = animate && working ? SystemClock.uptimeMillis() : 0;
            // The rim keeps pace with the glow around the screen. The mark has its own rhythm.
            turn.setRotate((t % Motion.AROUND) * (360f / Motion.AROUND));
            turn.postTranslate(w * .5f, (inset + end) * .5f);
            ring.setLocalMatrix(turn);
            border.setShader(working ? ring : null);
            border.setStrokeWidth(density * (mode == YOURS ? 1.6f : 1.2f));
            border.setColor(mode == YOURS ? 0xffffc05c : 0x4dd5def5);
            if (working) border.setAlpha(150);
            else if (mode == YOURS) border.setAlpha(220);
            else if (edge.voice > .02f) border.setAlpha(Math.round(77 + 178 * edge.voice));
            pill.inset(.6f * d, .6f * d);
            canvas.drawRoundRect(pill, r, r, border);
            // Orbit at rest. While it works, the mark moves through its other shapes and then comes home.
            boolean changing = mark.draw(canvas, 21 * d, inset + row * .5f, 22 * d, Math.max(0, (grown - .45f) / .55f),
                    SystemClock.uptimeMillis(), working, ValueAnimator.areAnimatorsEnabled());
            if (changing) postInvalidateOnAnimation();
            else if (t != 0) again.soon();
        }
    }

    /** The two buttons at the end of the row: mute, then stop. */
    private final class Round extends View {
        private final Motion.Again again = new Motion.Again(this);
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cup = new RectF(-4.3f, -4.9f, 4.3f, 3.7f);
        private final boolean red;
        /** 0 is listening, 1 is muted. */
        private float off;
        private ValueAnimator swap;

        Round(boolean red) {
            super(ui);
            this.red = red;
            ink.setStrokeCap(Paint.Cap.ROUND);
            Motion.press(this);
            setOnClickListener(v -> { Runnable r = red ? onStop : onMute; if (r != null) r.run(); });
            setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN)
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                return false;
            });
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.Button");
        }

        /** The circle, not the larger touch area, is what gives under the finger. */
        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            setPivotX(w - (red ? 23 : 16.5f) * density);
            setPivotY(island.inset + row * .5f);
        }

        void mute(boolean want) {
            if (want == muted) return;
            muted = want;
            if (swap != null) swap.cancel();
            // Before the pill is on screen there is nothing to change from.
            if (!islandAdded) { off = want ? 1 : 0; return; }
            swap = ValueAnimator.ofFloat(off, want ? 1 : 0).setDuration(Motion.SWAP);
            swap.setInterpolator(Motion.OUT);
            swap.addUpdateListener(a -> { off = (float) a.getAnimatedValue(); invalidate(); });
            swap.start();
        }

        private int blend(int from, int to) { return (int) mix.evaluate(off, from, to); }

        @Override protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.translate(getWidth() - (red ? 23 : 16.5f) * density, island.inset + row * .5f);
            canvas.scale(density, density);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(red ? 0xffe03546 : blend(0xff232a40, 0xffffffff));
            canvas.drawCircle(0, 0, 13.5f, ink);
            if (red) {
                ink.setColor(0xffffffff);
                canvas.drawRoundRect(-4.6f, -4.6f, 4.6f, 4.6f, 1.6f, 1.6f, ink);
            } else {
                if (off < 1) bars(canvas);
                if (off > 0) microphone(canvas);
            }
            canvas.restore();
        }

        /** Listening: a voice line that moves with what is heard. */
        private void bars(Canvas canvas) {
            boolean move = ValueAnimator.areAnimatorsEnabled() && edge.getVisibility() == VISIBLE;
            float time = move ? SystemClock.uptimeMillis() % 100000L / 1000f : .4f;
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(2);
            for (int i = 0; i < 5; i++) {
                float middle = 1 - Math.abs(i - 2) * .27f, sway = .5f + .5f * (float) Math.sin(time * (3.1f + i * .37f) + i * 1.9f);
                float half = (1.1f + 1.5f * sway * middle + 5.2f * edge.voice * middle * (.55f + .45f * sway)) * (1 - off), x = (i - 2) * 3.5f;
                ink.setColor((int) mix.evaluate(i / 4f, 0xfff3b6ff, 0xff8af6fa));
                ink.setAlpha(Math.round(255 * (1 - off)));
                canvas.drawLine(x, -half, x, half, ink);
            }
            if (move && off < 1) again.soon();
        }

        /** Muted: a white button with the microphone crossed out, so it is easy to tell apart at a glance. */
        private void microphone(Canvas canvas) {
            int level = Math.round(255 * off);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(0xff10131f);
            ink.setAlpha(level);
            canvas.drawRoundRect(-2.3f, -6.6f, 2.3f, 1.5f, 2.3f, 2.3f, ink);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(1.3f);
            canvas.drawArc(cup, 8, 164, false, ink);
            canvas.drawLine(0, 3.7f, 0, 6.2f, ink);
            // The line is drawn across the microphone, and taken back the same way.
            float x = -5.8f + 11.6f * off, y = -6 + 11.8f * off;
            ink.setColor(0xffffffff);
            ink.setStrokeWidth(3.8f);
            canvas.drawLine(-5.8f, -6, x, y, ink);
            ink.setColor(0xffe03546);
            ink.setStrokeWidth(1.7f);
            canvas.drawLine(-5.8f, -6, x, y, ink);
        }
    }
}
