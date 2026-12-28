// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.text.SpannableString;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.util.Random;

/**
 * The look of every page: a dive through space, and frosted glass in front of it. White is for what can be
 * done, and color is only for a state: green is on, amber is waiting. The logo keeps its own colors.
 */
final class Glass {
    static final int TEXT = 0xfff6f7f9, SOFT = 0xffc6ccd6, FAINT = 0xffa3abb8, INK = 0xff0b0d12;
    static final int GO = 0xff7fe3a1, WAIT = 0xffffc776;
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, FIT = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Glass() { }

    static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    // ---- Behind the glass

    /** A dive through space: stars stream past from one point, with soft rays of violet light behind them. */
    static final class Scene extends Drawable {
        private static final int[] TINT = {0xffeaf2ff, 0xff8fd3ff, 0xffc9a8ff};
        private static final int RAYS = 57;
        /** level: where the point is, from 0 at the top to 1 at the bottom, or in pixels from the top. power: how bright the stars are. */
        private float level;
        private final float power;
        /** The stars: direction, moment, brightness, color, and how far they have come at the start. */
        private final float[][] stars = new float[190][4];
        private final LinearGradient[] streak = new LinearGradient[3];
        private final Paint live = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private Motion.Again again;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), grain = new Paint();
        private Bitmap sharp, soft;
        BitmapShader frost;

        Scene(float level, float power) {
            this.level = level;
            this.power = power;
            Random sky = new Random(41);
            for (float[] s : stars) {
                s[0] = 360 * sky.nextFloat();
                s[1] = sky.nextFloat();
                s[2] = .3f + .7f * sky.nextFloat();
                s[3] = sky.nextFloat();
            }
            for (int i = 0; i < 3; i++) streak[i] = new LinearGradient(0, 0, 1, 0, TINT[i] & 0xffffff, TINT[i], Shader.TileMode.CLAMP);
        }

        /** Moves the point the stars come from. In pixels from the top. */
        void from(float y) {
            if (y <= 1 || Math.abs(y - level) < 2) return;
            level = y;
            sharp = null;
            invalidateSelf();
        }
        private float center(int h) { return level <= 1 ? h * level : level; }

        /** It rests when the page is not shown, and stands still with animations off. */
        private void alive(Canvas c, Rect b) {
            boolean move = android.animation.ValueAnimator.areAnimatorsEnabled();
            double t = (move ? android.os.SystemClock.uptimeMillis() : 4000) / 1000d;
            int w = b.width(), h = b.height();
            float d = Math.max(1, Math.min(w, h) / 360f), y = center(h), far = Math.max(w, h) * .95f;
            live.setStyle(Paint.Style.STROKE);
            for (float[] s : stars) {
                float z = (float) ((s[1] + t * (.045 + .05 * s[2])) % 1), at = (float) Math.pow(z, 2.3) * far + 58 * d, size = (2 + z * z * 62) * d * (.4f + s[2]);
                float light = Math.min(1, z * 4) * (z < .8f ? 1 : (1 - z) / .2f) * s[2] * power;
                // Fainter low on the page, where there is more to read.
                if (y + (float) Math.sin(Math.toRadians(s[0])) * at > h * .55f) light *= .35f;
                live.setShader(streak[s[3] > .75f ? 2 : s[3] > .45f ? 1 : 0]);
                live.setAlpha(Math.round(255 * light));
                live.setStrokeWidth((.5f + 1.3f * z) * d);
                c.save();
                c.translate(b.left + w / 2f, b.top + y);
                c.rotate(s[0]);
                c.translate(at, 0);
                c.scale(size, 1);
                c.drawLine(0, 0, 1, 0, live);
                c.restore();
            }
            if (!move || !isVisible() || !(getCallback() instanceof View)) return;
            // Through the view, like everything else that moves, so it all lands in the same frame.
            if (again == null) again = new Motion.Again((View) getCallback());
            again.soon();
        }
        @Override public boolean setVisible(boolean on, boolean again) {
            boolean changed = super.setVisible(on, again);
            if (on && changed) invalidateSelf();
            return changed;
        }

        private void make(int w, int h) {
            int sw = Math.max(1, w / 2), sh = Math.max(1, h / 2);
            if (sharp != null && sharp.getWidth() == sw && sharp.getHeight() == sh) return;
            sharp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            paint(new Canvas(sharp), sw, sh);
            soft = Bitmap.createScaledBitmap(sharp, Math.max(2, sw / 6), Math.max(2, sh / 6), true);
            soft = blur(Bitmap.createScaledBitmap(soft, Math.max(2, sw / 20), Math.max(2, sh / 20), true));
            frost = new BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            // A little grain, so the dark gradients do not show bands.
            int n = 96, dots[] = new int[n * n];
            Random r = new Random(5);
            for (int i = 0; i < dots.length; i++) dots[i] = (r.nextInt(9) << 24) | (r.nextBoolean() ? 0xffffff : 0);
            grain.setShader(new BitmapShader(Bitmap.createBitmap(dots, n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }

        private static Bitmap blur(Bitmap from) {
            int w = from.getWidth(), h = from.getHeight();
            int[] a = new int[w * h], b = new int[w * h];
            from.getPixels(a, 0, w, 0, 0, w, h);
            for (int pass = 0; pass < 3; pass++) {
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                    int red = 0, green = 0, blue = 0;
                    for (int j = -1; j < 2; j++) for (int i = -1; i < 2; i++) {
                        int c = a[Math.max(0, Math.min(h - 1, y + j)) * w + Math.max(0, Math.min(w - 1, x + i))];
                        red += c >> 16 & 255; green += c >> 8 & 255; blue += c & 255;
                    }
                    b[y * w + x] = Color.rgb(red / 9, green / 9, blue / 9);
                }
                int[] t = a; a = b; b = t;
            }
            return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888);
        }

        /** The still part: light that comes from the same point as the stars, in uneven rays. Small, then stretched, so it stays soft. */
        private void paint(Canvas c, int w, int h) {
            float unit = Math.min(w, h), y0 = center(h * 2) / 2;
            int across = Math.max(2, Math.round(180 * w / unit)), down = Math.max(2, Math.round(180 * h / unit)), all[] = new int[across * down];
            for (int y = 0; y < down; y++) for (int x = 0; x < across; x++) {
                float dx = (x + .5f) / 180 - w / unit / 2, dy = (y + .5f) / 180 - y0 / unit, far = (float) Math.hypot(dx, dy);
                float light = (float) Math.exp(-far * 3.1) * (.4f + .6f * noise((float) (Math.atan2(dy, dx) / Math.PI / 2 + .5) * RAYS, far * 1.2f));
                all[y * across + x] = Color.rgb(4 + Math.round(78 * light), 6 + Math.round(60 * light), 14 + Math.round(170 * light));
            }
            c.drawBitmap(Bitmap.createBitmap(all, across, down, Bitmap.Config.ARGB_8888), null, new Rect(0, 0, w, h), paint);
        }
        /** Smooth noise that closes on itself after a full turn. */
        private static float noise(float x, float y) {
            int i = (int) Math.floor(x), j = (int) Math.floor(y);
            float u = x - i, v = y - j;
            u = u * u * (3 - 2 * u);
            v = v * v * (3 - 2 * v);
            return (dot(i, j) * (1 - u) + dot(i + 1, j) * u) * (1 - v) + (dot(i, j + 1) * (1 - u) + dot(i + 1, j + 1) * u) * v;
        }
        private static float dot(int x, int y) {
            int n = x % RAYS * 374761393 + y * 668265263 + 5 * 1274126177;
            n = (n ^ n >>> 13) * 1274126177;
            return ((n ^ n >>> 16) & 0xffff) / 65535f;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            make(b.width(), b.height());
            c.drawBitmap(sharp, null, b, paint);
            alive(c, b);
            c.drawRect(b, grain);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ---- The glass

    /** Frosted glass. It shows the scene behind it, blurred, with light along its upper edge. */
    static final class Pane extends Drawable {
        private final View host;
        private final float round, d;
        private final int tint;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final RectF box = new RectF();
        private final Matrix place = new Matrix();

        /** round: the corner in dp, or 0 for a capsule. tint: how much white is in the glass, from 0 to 255. */
        Pane(View host, float round, int tint) {
            this.host = host;
            this.round = round;
            this.tint = tint;
            d = host.getResources().getDisplayMetrics().density;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            box.set(b);
            float r = round == 0 ? box.height() / 2 : Math.min(round * d, box.height() / 2);
            float x = 0, y = 0;
            Scene scene = null;
            for (View v = host; v != null; ) {
                if (v.getBackground() instanceof Scene) { scene = (Scene) v.getBackground(); break; }
                x += v.getLeft() + v.getTranslationX();
                y += v.getTop() + v.getTranslationY();
                ViewParent up = v.getParent();
                if (!(up instanceof View)) break;
                v = (View) up;
                x -= v.getScrollX();
                y -= v.getScrollY();
            }
            p.setStyle(Paint.Style.FILL);
            if (scene != null && scene.frost != null) {
                Rect all = scene.getBounds();
                place.setScale(all.width() / (float) scene.soft.getWidth(), all.height() / (float) scene.soft.getHeight());
                place.postTranslate(-x, -y);
                scene.frost.setLocalMatrix(place);
                p.setShader(scene.frost);
                p.setAlpha(255);
                c.drawRoundRect(box, r, r, p);
                // Text has to stay readable where the glass is over the brightest light.
                p.setShader(null);
                p.setColor(0x730b111c);
                c.drawRoundRect(box, r, r, p);
            } else {
                p.setShader(null);
                p.setColor(0xf0141820);
                c.drawRoundRect(box, r, r, p);
            }
            p.setShader(new LinearGradient(0, box.top, 0, box.bottom, Color.argb(Math.min(255, tint * 3 / 2), 255, 255, 255), Color.argb(tint * 3 / 5, 255, 255, 255), Shader.TileMode.CLAMP));
            p.setAlpha(255);
            c.drawRoundRect(box, r, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(d);
            box.inset(d / 2, d / 2);
            p.setShader(new LinearGradient(0, box.top, 0, box.bottom, new int[]{0x70ffffff, 0x1cffffff, 0x12ffffff, 0x2effffff},
                    new float[]{0, Math.min(.4f, 26 * d / Math.max(1, box.height())), .8f, 1}, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, r - d / 2, r - d / 2, p);
        }
        @Override public void getOutline(Outline o) {
            Rect b = getBounds();
            o.setRoundRect(b, round == 0 ? b.height() / 2f : Math.min(round * d, b.height() / 2f));
            o.setAlpha(0);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** A dark sheet above another app. With blur behind it, more of the app shows through. */
    static Drawable sheet(Context c, boolean blurred) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                blurred ? new int[]{0xd61c212b, 0xe0101319} : new int[]{0xff1c212b, 0xff101319});
        g.setCornerRadius(dp(c, 32));
        g.setStroke(Math.max(1, dp(c, 1)), 0x2effffff);
        return g;
    }

    /** Turns a floating window into a sheet at the bottom of the screen. Returns true if what is behind it is blurred. */
    static boolean lift(Window w) {
        Context c = w.getContext();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(Math.min(dp(c, 448), c.getResources().getDisplayMetrics().widthPixels - dp(c, 20)), FIT);
        WindowManager.LayoutParams p = w.getAttributes();
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        p.y = dp(c, 10);
        p.dimAmount = .5f;
        boolean blur = Build.VERSION.SDK_INT >= 31 && w.getWindowManager() != null && w.getWindowManager().isCrossWindowBlurEnabled();
        if (blur) {
            p.setBlurBehindRadius(dp(c, 22));
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        }
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setAttributes(p);
        return blur;
    }

    // ---- Pages

    /** A page that scrolls in front of the scene, clear of the bars, the camera and the keyboard. Returns its column. */
    static LinearLayout page(Activity a, float level, float power) {
        Window w = a.getWindow();
        if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(new Scene(level, power));
        LinearLayout column = stack(a);
        scroll.addView(column, new ScrollView.LayoutParams(MATCH, FIT));
        scroll.setOnApplyWindowInsetsListener((v, i) -> {
            Insets in = Build.VERSION.SDK_INT >= 30 ? i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()) : i.getSystemWindowInsets();
            int wide = v.getWidth() - in.left - in.right, side = Math.max(dp(a, wide < dp(a, 360) ? 16 : 20), (wide - dp(a, 500)) / 2);
            column.setPadding(in.left + side, in.top + dp(a, 16), in.right + side, in.bottom + dp(a, 28));
            return i;
        });
        // The first insets arrive before the page has a width to limit.
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (r - l != or - ol) v.post(v::requestApplyInsets); });
        // What is behind the glass changes as the glass moves.
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> refresh(column));
        a.setContentView(scroll);
        return column;
    }

    private static void refresh(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            Drawable b = v.getBackground();
            if (b instanceof RippleDrawable && ((RippleDrawable) b).getNumberOfLayers() > 0) b = ((RippleDrawable) b).getDrawable(0);
            if (b instanceof Pane) v.invalidate();
            if (v instanceof ViewGroup) refresh((ViewGroup) v);
        }
    }

    static LinearLayout stack(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static void add(LinearLayout parent, View v, int gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, FIT);
        p.topMargin = dp(parent.getContext(), gap);
        parent.addView(v, p);
    }

    static void insert(LinearLayout parent, View v, int at) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, FIT);
        p.topMargin = dp(parent.getContext(), 6);
        parent.addView(v, at, p);
    }

    static TextView text(Context c, CharSequence words, float size, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setText(words);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, size >= 24 ? 1.08f : 1.22f);
        if (size >= 24) t.setLetterSpacing(-.015f);
        if (medium) t.setTypeface(MEDIUM);
        return t;
    }

    /** A group of rows on one sheet of glass. */
    static LinearLayout pane(Context c) {
        LinearLayout l = stack(c);
        l.setBackground(new Pane(l, 26, 26));
        l.setClipToOutline(true);
        return l;
    }

    static void divider(LinearLayout rows, int left) {
        Context c = rows.getContext();
        View line = new View(c);
        line.setBackgroundColor(0x1fffffff);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(c, 1) / 2));
        p.leftMargin = dp(c, left);
        p.rightMargin = dp(c, 18);
        rows.addView(line, p);
    }

    /** A field with its name above it. A hint alone is gone once something is typed. */
    static EditText field(LinearLayout into, String name, String hint, int type, int gap) {
        TextView label = text(into.getContext(), name, 14, SOFT, true);
        label.setPadding(dp(into.getContext(), 4), 0, 0, 0);
        add(into, label, gap);
        EditText e = field(into.getContext(), hint, type);
        e.setId(View.generateViewId());
        label.setLabelFor(e.getId());
        add(into, e, 6);
        return e;
    }
    /** One line of text. The keyboard does not learn from it and nothing saves it on the way. */
    static EditText field(Context c, String hint, int type) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(FAINT);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setSaveEnabled(false);
        android.graphics.drawable.StateListDrawable look = new android.graphics.drawable.StateListDrawable();
        for (boolean used : new boolean[]{true, false}) {
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(c, 18));
            d.setColor(0x66000000);
            d.setStroke(dp(c, 1), used ? 0xccffffff : 0x33ffffff);
            look.addState(used ? new int[]{android.R.attr.state_focused} : new int[0], d);
        }
        e.setBackground(look);
        e.setMinHeight(dp(c, 54));
        e.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        return e;
    }
    /** Every button in the app comes from here. Another app's window over it blocks the tap. */
    static Button button(Context c, CharSequence words, View.OnClickListener click) {
        Button b = new Button(c);
        b.setFilterTouchesWhenObscured(true);
        b.setText(words);
        b.setTextSize(16);
        b.setTextColor(TEXT);
        b.setTypeface(MEDIUM);
        b.setAllCaps(false);
        b.setLetterSpacing(0);
        b.setIncludeFontPadding(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(c, 54));
        b.setMinimumHeight(dp(c, 54));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14));
        b.setBackgroundTintList(null);
        b.setBackground(ripple(new Pane(b, 27, 34)));
        Motion.press(b);
        b.setOnClickListener(click);
        return b;
    }

    /** The one thing to do next: solid white. */
    static Button primary(Context c, CharSequence words, View.OnClickListener click) {
        Button b = button(c, words, click);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xffffffff, 0xffe3e7ee});
        g.setCornerRadius(dp(c, 27));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), g, null));
        b.setTextColor(INK);
        return b;
    }

    /** A quiet choice without a shape of its own. */
    static Button plain(Context c, CharSequence words, View.OnClickListener click) {
        Button b = button(c, words, click);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(c, 24));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26ffffff), null, mask));
        b.setTextSize(15);
        b.setTextColor(SOFT);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        return b;
    }

    static Drawable ripple(Drawable under) { return new RippleDrawable(ColorStateList.valueOf(0x26ffffff), under, null); }

    /** One line in a pane: an icon, a title with its value below, and what happens on a tap at the end. */
    static Button row(LinearLayout rows, CharSequence words, Drawable icon, Drawable end, View.OnClickListener click) {
        Context c = rows.getContext();
        Button b = button(c, words, click);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1fffffff), null, new ColorDrawable(Color.WHITE)));
        b.setCompoundDrawablesRelative(icon, null, end, null);
        b.setCompoundDrawablePadding(dp(c, 14));
        // A row as wide as the page only ripples. Shrinking it would move the whole list.
        b.setStateListAnimator(null);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        b.setMinHeight(dp(c, 62));
        b.setMinimumHeight(dp(c, 62));
        b.setPadding(dp(c, 16), dp(c, 12), dp(c, 14), dp(c, 12));
        b.setLineSpacing(0, 1.18f);
        add(rows, b, 0);
        return b;
    }

    /** A title with a smaller, quieter line below it. */
    static CharSequence two(String title, String below, int color) {
        SpannableString t = new SpannableString(title + "\n" + below);
        t.setSpan(new RelativeSizeSpan(.86f), title.length() + 1, t.length(), 0);
        t.setSpan(new ForegroundColorSpan(color), title.length() + 1, t.length(), 0);
        return t;
    }

    static TextView heading(Context c, String words) {
        TextView t = text(c, words, 14, SOFT, true);
        t.setPadding(dp(c, 6), 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

}
