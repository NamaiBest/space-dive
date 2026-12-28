// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Small line drawings, all from one pen. */
final class Icon extends Drawable {
    private final String name;
    private final float size;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int color = Glass.TEXT;

    Icon(Context c, String name) { this(c, name, name.equals("next") ? 18 : name.startsWith("step") || name.equals("done") ? 28 : 23); }

    Icon(Context c, String name, float dp) {
        this.name = name;
        size = Glass.dp(c, dp);
        setBounds(0, 0, Math.round(size), Math.round(size));
    }

    Icon tint(int color) { this.color = color; return this; }

    private void pen(float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(width);
    }

    @Override public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        path.reset();
        p.setColor(color);
        pen(1.6f);
        switch (name) {
            case "account":
                c.drawCircle(12, 8, 4, p);
                path.moveTo(4.5f, 20.5f); path.cubicTo(5.5f, 12.8f, 18.5f, 12.8f, 19.5f, 20.5f); break;
            case "model":
                c.drawRoundRect(6, 6, 18, 18, 3, 3, p);
                c.drawRoundRect(9.7f, 9.7f, 14.3f, 14.3f, 1, 1, p);
                for (float x = 9; x < 16; x += 6) { c.drawLine(x, 3, x, 6, p); c.drawLine(x, 18, x, 21, p); c.drawLine(3, x, 6, x, p); c.drawLine(18, x, 21, x, p); } break;
            case "power":
                c.drawArc(4, 4.5f, 20, 20.5f, -58, 296, false, p); c.drawLine(12, 2.8f, 12, 11, p); break;
            case "lessons":
                c.drawRoundRect(5, 3, 19, 21, 2.6f, 2.6f, p);
                c.drawLine(8.7f, 8.2f, 15.3f, 8.2f, p); c.drawLine(8.7f, 12, 15.3f, 12, p); c.drawLine(8.7f, 15.8f, 12.4f, 15.8f, p); break;
            case "bolt":
                path.moveTo(13.2f, 2.8f); path.lineTo(5.2f, 13.4f); path.lineTo(11, 13.4f); path.lineTo(10.2f, 21.2f); path.lineTo(18.6f, 10.2f); path.lineTo(12.6f, 10.2f); path.close(); break;
            case "card":
                c.drawRoundRect(2.8f, 4.8f, 21.2f, 19.2f, 3, 3, p); c.drawCircle(8.4f, 10.4f, 1.9f, p); c.drawArc(5.4f, 13.4f, 11.4f, 18.4f, 180, 180, false, p); c.drawLine(14.4f, 10, 18, 10, p); c.drawLine(14.4f, 14, 18, 14, p); break;
            case "ask":
                path.moveTo(7, 3.6f); path.lineTo(17, 3.6f); path.quadTo(20.6f, 3.6f, 20.6f, 7.2f); path.lineTo(20.6f, 13); path.quadTo(20.6f, 16.6f, 17, 16.6f); path.lineTo(12, 16.6f); path.lineTo(7.6f, 20.6f); path.lineTo(7.6f, 16.6f); path.lineTo(7, 16.6f);
                path.quadTo(3.4f, 16.6f, 3.4f, 13); path.lineTo(3.4f, 7.2f); path.quadTo(3.4f, 3.6f, 7, 3.6f); path.close(); path.moveTo(8.6f, 10.2f); path.lineTo(11, 12.6f); path.lineTo(15.5f, 7.9f); break;
            case "shield":
                path.moveTo(12, 2.6f); path.lineTo(19.6f, 5.6f); path.lineTo(19.6f, 11); path.quadTo(19.2f, 18, 12, 21.6f); path.quadTo(4.8f, 18, 4.4f, 11); path.lineTo(4.4f, 5.6f); path.close();
                path.moveTo(8.6f, 11.9f); path.lineTo(11, 14.3f); path.lineTo(15.5f, 9.6f); break;
            case "access":
                c.drawCircle(12, 4.6f, 1.9f, p); c.drawLine(4.5f, 9, 19.5f, 9, p); c.drawLine(12, 9, 12, 14.5f, p);
                path.moveTo(8, 21); path.lineTo(12, 14.5f); path.lineTo(16, 21); break;
            case "widget":
                c.drawRoundRect(3.4f, 3.4f, 20.6f, 20.6f, 4.6f, 4.6f, p); c.drawRoundRect(7, 12.4f, 17, 17, 2.3f, 2.3f, p); c.drawLine(7.4f, 8, 11, 8, p); break;
            case "sound":
                path.moveTo(3.6f, 9.4f); path.lineTo(7, 9.4f); path.lineTo(11.6f, 5.4f); path.lineTo(11.6f, 18.6f); path.lineTo(7, 14.6f); path.lineTo(3.6f, 14.6f); path.close();
                c.drawArc(11, 8.4f, 18.2f, 15.6f, -58, 116, false, p); c.drawArc(9.4f, 5, 23.4f - 2, 19, -56, 112, false, p); break;
            case "memory":
                c.drawArc(3.8f, 3.8f, 20.2f, 20.2f, -150, 300, false, p); path.moveTo(3.4f, 4.4f); path.lineTo(4.6f, 8.6f); path.lineTo(8.8f, 7.6f); c.drawLine(12, 7.6f, 12, 12.4f, p); c.drawLine(12, 12.4f, 15.2f, 14.4f, p); break;
            case "pause":
                c.drawCircle(12, 12, 9, p); c.drawLine(9.8f, 9, 9.8f, 15, p); c.drawLine(14.2f, 9, 14.2f, 15, p); break;
            case "mic":
                c.drawRoundRect(8.6f, 2.8f, 15.4f, 14, 3.4f, 3.4f, p); c.drawArc(5.2f, 5, 18.8f, 17.8f, 0, 180, false, p); c.drawLine(12, 17.8f, 12, 21.2f, p); break;
            case "key":
                c.drawCircle(8, 15.6f, 4.4f, p); c.drawLine(11.2f, 12.4f, 20, 3.8f, p); c.drawLine(16.4f, 7.4f, 19, 10, p); break;
            case "send":
                path.moveTo(3, 10.4f); path.lineTo(21, 3); path.lineTo(14.6f, 21); path.lineTo(10.6f, 13.8f); path.close(); break;
            case "phone":
                c.drawRoundRect(6, 2.6f, 18, 21.4f, 3, 3, p); c.drawLine(10.4f, 18.4f, 13.6f, 18.4f, p); break;
            case "hidden":
                path.moveTo(3, 12); path.quadTo(12, 1.8f, 21, 12); path.quadTo(12, 22.2f, 3, 12); c.drawCircle(12, 12, 2.6f, p); c.drawLine(5, 20, 19, 4, p); break;
            case "bank":
                path.moveTo(3.4f, 9); path.lineTo(12, 3.4f); path.lineTo(20.6f, 9); path.close(); for (float x = 6.4f; x < 19; x += 5.6f) c.drawLine(x, 12, x, 17, p); c.drawLine(3.6f, 20.4f, 20.4f, 20.4f, p); break;
            case "back":
                pen(1.9f); path.moveTo(14.5f, 5); path.lineTo(7.5f, 12); path.lineTo(14.5f, 19); break;
            case "next":
                pen(2); path.moveTo(9, 5); path.lineTo(16, 12); path.lineTo(9, 19); break;
            case "more":
                pen(2); path.moveTo(5, 9); path.lineTo(12, 16); path.lineTo(19, 9); break;
            case "chosen":
                pen(2.1f); path.moveTo(4.5f, 12.8f); path.lineTo(9.8f, 18); path.lineTo(19.5f, 6.6f); break;
            case "empty": break;
            case "done":
                p.setStyle(Paint.Style.FILL); p.setColor(Glass.GO); c.drawCircle(12, 12, 11, p);
                p.setColor(Glass.INK); pen(2.2f); path.moveTo(7, 12.4f); path.lineTo(10.6f, 16); path.lineTo(17.2f, 8.6f); break;
            default: // step1 is the one to do now, step1- comes later.
                boolean later = name.endsWith("-");
                p.setStyle(later ? Paint.Style.STROKE : Paint.Style.FILL); p.setStrokeWidth(1.2f); p.setColor(later ? 0x66ffffff : 0xffffffff); c.drawCircle(12, 12, later ? 10.4f : 11, p);
                p.setStyle(Paint.Style.FILL); p.setColor(later ? Glass.FAINT : Glass.INK); p.setTypeface(Glass.MEDIUM); p.setTextSize(12); p.setTextAlign(Paint.Align.CENTER);
                c.drawText(name.substring(4, 5), 12, 16.2f, p);
        }
        c.drawPath(path, p);
        c.restore();
    }
    @Override public int getIntrinsicWidth() { return Math.round(size); }
    @Override public int getIntrinsicHeight() { return Math.round(size); }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
