// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.graphics.*;

/** Draws the Space Dive mark, still or on its way from one shape to the next. */
final class Mark {
    private static final int LILAC = 0xffefa8ff, BLUE = 0xffa3aaff, CYAN = 0xff78f3f7, NIGHT = 0xff0a0c14;
    private static final MarkShape[] SHAPES = new MarkShape[MarkShape.COUNT];
    static { for (int i = 0; i < SHAPES.length; i++) SHAPES[i] = MarkShape.of(i); }

    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final MarkShape now = new MarkShape();
    private final Path body = new Path(), ring = new Path(), cut = new Path();
    private final RectF box = new RectF();
    private final Matrix tilt = new Matrix();
    private final Shader light = new LinearGradient(4, 4, 20, 20, new int[]{LILAC, BLUE, CYAN}, null, Shader.TileMode.CLAMP);
    private final Shader trail = trail();
    private final MarkShape.Cycle cycle = new MarkShape.Cycle();

    /** Halo's light runs along the ring, from almost dark at the tail to cyan at the head. */
    private static Shader trail() {
        int n = 24;
        int[] colors = new int[n + 2];
        float[] stops = new float[n + 2];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            int hue = t < .5f ? mix(LILAC, BLUE, t * 2) : mix(BLUE, CYAN, t * 2 - 1);
            colors[i] = mix(NIGHT, hue, Math.min(1, .25f + 1.25f * t));
            stops[i] = t * 338 / 360;
        }
        colors[n + 1] = CYAN;
        stops[n + 1] = 1;
        SweepGradient s = new SweepGradient(MarkShape.MIDDLE, MarkShape.MIDDLE, colors, stops);
        Matrix start = new Matrix();
        start.setRotate(62, MarkShape.MIDDLE, MarkShape.MIDDLE);
        s.setLocalMatrix(start);
        return s;
    }

    private static int mix(int a, int b, float t) {
        int c = 0xff;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int x = a >> shift & 255, y = b >> shift & 255;
            c = c << 8 | Math.round(x + (y - x) * t);
        }
        return c;
    }

    /** The logo, still. */
    void still(Canvas canvas, float x, float y, float size) {
        now.between(SHAPES[0], SHAPES[0], 0);
        paint(canvas, x, y, size, 1, 0, 0, 0);
    }

    /** Centred on x, y. Returns true while a change is under way and needs the next frame. */
    boolean draw(Canvas canvas, float x, float y, float size, float alpha, long time, boolean working, boolean animate) {
        float t = 0;
        if (animate) t = Motion.MOVE.getInterpolation(cycle.at(time, working));
        else cycle.reset();
        now.between(SHAPES[cycle.from], SHAPES[cycle.to], t);
        paint(canvas, x, y, size, alpha, cycle.from, cycle.to, t);
        return cycle.changing();
    }

    private void paint(Canvas canvas, float x, float y, float size, float alpha, int from, int to, float t) {
        if (alpha <= 0) return;
        build();
        int level = canvas.save();
        canvas.translate(x, y);
        canvas.scale(size / 24, size / 24);
        canvas.translate(-MarkShape.MIDDLE, -MarkShape.MIDDLE);
        if (alpha < 1) canvas.saveLayerAlpha(0, 0, 24, 24, Math.round(alpha * 255));
        // The old light stays underneath while the new one comes up over it.
        layer(canvas, from, 255);
        if (t > 0) layer(canvas, to, Math.round(t * 255));
        canvas.restoreToCount(level);
    }

    private void layer(Canvas canvas, int shape, int alpha) {
        boolean depth = shape == MarkShape.DEPTH;
        color(depth ? null : shape == MarkShape.HALO ? trail : light, LILAC, alpha);
        canvas.drawPath(body, ink);
        color(depth ? null : light, CYAN, alpha);
        canvas.drawPath(ring, ink);
    }

    private void color(Shader shader, int flat, int alpha) {
        ink.setColor(flat);
        ink.setShader(shader);
        ink.setAlpha(alpha);
    }

    private void build() {
        body.rewind();
        body.setFillType(Path.FillType.EVEN_ODD);
        trace(now.outer, MarkShape.MIDDLE, MarkShape.MIDDLE);
        trace(now.inner, now.innerX, now.innerY);
        ring.rewind();
        ring.setFillType(Path.FillType.EVEN_ODD);
        if (now.line > .02f) {
            oval(now.line / 2);
            oval(-now.line / 2);
            tilt.setRotate(MarkShape.TILT, now.x, now.y);
            ring.transform(tilt);
        }
        if (now.cut <= .01f) return;
        // A lens across the body, wider as it opens.
        float q = 13.2f, low = 3.8f + 1.8f * now.cut, high = 3.8f - 1.8f * now.cut;
        cut.rewind();
        box.set(-q, -1 - low, q, -1 + low);
        cut.arcTo(box, 180, -180, true);
        box.set(-q, -1 - high, q, -1 + high);
        cut.arcTo(box, 0, 180, false);
        cut.close();
        tilt.setRotate(MarkShape.TILT);
        tilt.postTranslate(MarkShape.MIDDLE, MarkShape.MIDDLE);
        cut.transform(tilt);
        body.op(cut, Path.Op.DIFFERENCE);
        if (!ring.isEmpty()) ring.op(cut, Path.Op.DIFFERENCE);
    }

    private void oval(float grow) {
        float w = Math.max(0, now.wide + grow), h = Math.max(0, now.tall + grow);
        box.set(now.x - w, now.y - h, now.x + w, now.y + h);
        ring.addOval(box, Path.Direction.CW);
    }

    private void trace(float[] edge, float cx, float cy) {
        for (int i = 0; i < edge.length; i++) {
            double a = Math.toRadians(MarkShape.degrees(i));
            float x = cx + edge[i] * (float) Math.cos(a), y = cy + edge[i] * (float) Math.sin(a);
            if (i == 0) body.moveTo(x, y); else body.lineTo(x, y);
        }
        body.close();
    }
}
