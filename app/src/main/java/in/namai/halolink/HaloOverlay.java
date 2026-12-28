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
 * The glow never takes touches. Both are accessibility overlays, so they sit above the
 * status bar and disappear with the service. UI thread only.
 */
final class HaloOverlay {
    private static final int[] SPECTRUM = {
        0xff38edff, 0xff2580ff, 0xff6842ff, 0xffb05aff, 0xffff62bc,
        0xffffb758, 0xffff5f8c, 0xff974bff, 0xff386aff, 0xff38edff
    };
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
            }
            reflow();
            if (!islandAdded) {
                wm.addView(island, islandParams);
                islandAdded = true;
                island.open();
                edge.post(place);
            } else wm.updateViewLayout(island, islandParams);
            edge.light(acting);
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
        edge.light(false);
        island.leave();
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

    /** Only the perimeter is drawn. Layered, GPU-friendly strokes approximate a soft bloom. */
    private final class Edge extends View {
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint filament = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SweepGradient spectrum = new SweepGradient(0, 0, SPECTRUM, null);
        private final Matrix transform = new Matrix();
        private final RectF rim = new RectF();
        // Many thin, faint layers, so the falloff reads as light and not as bands.
        private final float[] widths = new float[18];
        private final int[] alphas = new int[18];
        private final Path outline = new Path();
        /** 0 is dark, 1 is fully lit. */
        private float lit;
        private boolean on;
        private ValueAnimator fade;

        Edge() {
            super(ui);
            setVisibility(INVISIBLE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            glow.setStyle(Paint.Style.STROKE);
            glow.setShader(spectrum);
            filament.setStyle(Paint.Style.STROKE);
            filament.setColor(0x88ffffff);
            filament.setStrokeWidth(.85f * density);
            for (int i = 0; i < widths.length; i++) {
                float t = i / (widths.length - 1f);
                widths[i] = density * (float) (96 * Math.pow(3 / 96d, t));
                alphas[i] = Math.round(4 + 100 * (float) Math.pow(t, 2.6));
            }
            alphas[widths.length - 1] = 255;
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            contour(ui, outline, rim, getRootWindowInsets(), w, h, density);
            post(place);
        }

        void light(boolean want) {
            if (want == on) return;
            on = want;
            if (fade != null) fade.cancel();
            // From wherever the light is now, so a quick change of mind never jumps.
            fade = ValueAnimator.ofFloat(lit, want ? 1 : 0).setDuration(want ? Motion.ARRIVE : Motion.LEAVE);
            fade.setInterpolator(Motion.OUT);
            fade.addUpdateListener(a -> { lit = (float) a.getAnimatedValue(); invalidate(); });
            // A dark glow costs nothing: its window goes away until it is needed again.
            fade.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator done) { if (!on && lit <= 0) setVisibility(INVISIBLE); }
            });
            if (want) setVisibility(VISIBLE);
            fade.start();
            invalidate();
        }

        void halt() {
            if (fade != null) fade.cancel();
            fade = null;
            on = false;
            lit = 0;
        }

        @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            contour(ui, outline, rim, insets, getWidth(), getHeight(), density);
            post(place);
            invalidate();
            return insets;
        }

        @Override protected void onDraw(Canvas canvas) {
            if (lit <= 0 || !edgeAdded || rim.isEmpty()) return;
            boolean animate = ValueAnimator.areAnimatorsEnabled();
            long t = animate ? SystemClock.uptimeMillis() : 0L;
            float phase = (t % 9000L) * (360f / 9000f);
            // Scale the sweep to the display aspect ratio to keep color motion balanced.
            transform.setRotate(phase);
            transform.postScale(getWidth() / (float) getHeight(), 1f);
            transform.postTranslate(rim.centerX(), rim.centerY());
            spectrum.setLocalMatrix(transform);
            for (int i = 0; i < widths.length; i++) {
                glow.setStrokeWidth(widths[i]);
                glow.setAlpha(Math.round(alphas[i] * lit));
                canvas.drawPath(outline, glow);
            }
            filament.setAlpha(Math.round(135 * lit));
            canvas.drawPath(outline, filament);
            if (animate) postInvalidateDelayed(32);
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
            side.setTextColor(acting ? 0xffe4e9f5 : 0xff8df3dc);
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
            long t = acting && ValueAnimator.areAnimatorsEnabled() ? SystemClock.uptimeMillis() : 0;
            // The rim keeps pace with the glow around the screen. The mark has its own rhythm.
            turn.setRotate((t % 9000L) * (360f / 9000f));
            turn.postTranslate(w * .5f, (inset + end) * .5f);
            ring.setLocalMatrix(turn);
            border.setShader(acting ? ring : null);
            border.setColor(0x4dd5def5);
            if (acting) border.setAlpha(150);
            pill.inset(.6f * d, .6f * d);
            canvas.drawRoundRect(pill, r, r, border);
            // Orbit at rest. While it works, the mark moves through its other shapes and then comes home.
            boolean changing = mark.draw(canvas, 21 * d, inset + row * .5f, 22 * d, Math.max(0, (grown - .45f) / .55f),
                    SystemClock.uptimeMillis(), acting, ValueAnimator.areAnimatorsEnabled());
            if (changing) postInvalidateOnAnimation();
            else if (t != 0) postInvalidateDelayed(32);
        }
    }

    /** The two buttons at the end of the row: mute, then stop. */
    private final class Round extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cup = new RectF(-4.7f, -5.4f, 4.7f, 3.6f);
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
            ink.setColor(red ? 0xffe03546 : blend(0xff39415a, 0xffffffff));
            canvas.drawCircle(0, 0, 13.5f, ink);
            if (red) {
                ink.setColor(0xffffffff);
                canvas.drawRoundRect(-4.6f, -4.6f, 4.6f, 4.6f, 1.6f, 1.6f, ink);
            } else microphone(canvas);
            canvas.restore();
        }

        /** Muted is white with a line through it, so it is easy to tell apart at a glance. */
        private void microphone(Canvas canvas) {
            int color = blend(0xffffffff, 0xff10131f);
            ink.setColor(color);
            canvas.drawRoundRect(-2.5f, -7.4f, 2.5f, 1.4f, 2.5f, 2.5f, ink);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(1.4f);
            canvas.drawArc(cup, 0, 180, false, ink);
            canvas.drawLine(0, 3.8f, 0, 6.6f, ink);
            if (off <= 0) return;
            // The line is drawn across the microphone, and taken back the same way.
            float x = -6.2f + 12.4f * off, y = -6.6f + 12.8f * off;
            ink.setColor(0xffffffff);
            ink.setStrokeWidth(4);
            canvas.drawLine(-6.2f, -6.6f, x, y, ink);
            ink.setColor(0xffe03546);
            ink.setStrokeWidth(1.8f);
            canvas.drawLine(-6.2f, -6.6f, x, y, ink);
        }
    }
}
