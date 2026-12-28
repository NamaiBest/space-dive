// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/**
 * The start sound, made here and nowhere else. It rises softly from below with a breath of air above it and rings out
 * in a soft room. A phone's speaker cannot play the lowest notes, so quieter ones above them carry the depth there.
 */
final class Boom {
    static final int RATE = 48000;
    private static final double TURN = 2 * Math.PI;
    private static final int[][] ECHO = {{1349, 1544, 1800, 2106, 2400, 2698}, {1378, 1583, 1834, 2146, 2448, 2746}};
    private static final int[] BLUR = {241, 563, 1051};
    private Boom() { }

    private static double smooth(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    /** A soft voice whose overtones fade first. from: how much higher it begins. Two copies a hair apart on each side make it wide. */
    private static void note(double[][] mix, double at, double hz, double loud, double rise, double fall, double bright, double from) {
        int start = (int) (at * RATE), n = mix[0].length;
        for (int side = 0; side < 2; side++) {
            double apart = side == 0 ? .0016 : .0021, a = 0, b = 0;
            for (int i = start; i < n; i++) {
                double t = (i - start) / (double) RATE, level = smooth(t / rise) * Math.exp(-Math.max(0, t - rise) / fall);
                if (t > rise && level < 1e-4) break;
                double step = TURN * hz * (1 + (from - 1) * Math.exp(-t * 9)) / RATE, two = bright * .42 * Math.exp(-t * 2.2), three = bright * .18 * Math.exp(-t * 4), five = bright * .06 * Math.exp(-t * 7);
                a += step * (1 - apart);
                b += step * (1 + apart);
                mix[side][i] += loud * level * .5 * (Math.sin(a) + Math.sin(b) + two * (Math.sin(2 * a) + Math.sin(2 * b)) + three * (Math.sin(3 * a) + Math.sin(3 * b)) + five * (Math.sin(5 * a) + Math.sin(5 * b)));
            }
        }
    }

    /** Soft noise that opens and closes, like air passing. */
    private static void air(double[][] mix, double length, double loud) {
        java.util.Random random = new java.util.Random(3);
        for (int side = 0; side < 2; side++) {
            double low = 0, band = 0;
            for (int i = 0; i < length * RATE; i++) {
                double t = i / (length * RATE), open = Math.sin(Math.PI * Math.pow(t, .7)), f = 2 * Math.sin(Math.PI * (200 + 1300 * Math.sin(Math.PI * t)) / RATE);
                low += f * band;
                band += f * (random.nextGaussian() - low - 1.1 * band);
                mix[side][i] += loud * open * open * low;
            }
        }
    }

    /** One echo of the room. It loses its edge each time it repeats. */
    private static void echo(double[] out, double[] near, double[] far, int length) {
        double[] line = new double[length];
        double dull = 0;
        for (int i = 0; i < near.length; i++) {
            double y = line[i % length];
            dull += .28 * (y - dull);
            line[i % length] = near[i] * .5 + far[i] * .2 + dull * .8;
            out[i] += y / 6;
        }
    }

    /** 16-bit stereo, left and right in turn. */
    static short[] make() {
        int n = RATE * 11 / 10;
        double[][] dry = new double[2][n], wet = new double[2][];
        note(dry, 0, 73.4, .34, .07, .21, .9, 1);
        note(dry, 0, 146.8, .46, .085, .225, .7, 1);
        note(dry, .03, 220, .36, .125, .24, .4, 1);
        note(dry, .07, 329.6, .20, .155, .24, .3, 1);
        note(dry, .125, 587.3, .07, .17, .25, .2, 1);
        note(dry, .17, 880, .035, .18, .25, .1, 1);
        air(dry, .63, .10);
        double top = 0;
        int tail = RATE / 5;
        for (int side = 0; side < 2; side++) {
            double[] w = new double[n];
            for (int length : ECHO[side]) echo(w, dry[side], dry[1 - side], length);
            for (int length : BLUR) {
                double[] line = new double[length];
                for (int i = 0; i < n; i++) {
                    double y = line[i % length], x = w[i] + .6 * y;
                    line[i % length] = x;
                    w[i] = y - .6 * x;
                }
            }
            for (int i = 0; i < n; i++) {
                w[i] = (dry[side][i] + .55 * w[i]) * (i > n - tail ? smooth((n - 1 - i) / (double) tail) : 1);
                top = Math.max(top, Math.abs(w[i]));
            }
            wet[side] = w;
        }
        short[] out = new short[n * 2];
        for (int i = 0; i < n; i++) for (int side = 0; side < 2; side++) out[i * 2 + side] = (short) Math.round(wet[side][i] / top * .72 * 32767);
        return out;
    }
}
