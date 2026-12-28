// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayDeque;

/**
 * One unbroken recording, from open to close, that is passed on to the phone's speech recognizer.
 * The recognizer may end and begin again as often as it likes: the microphone does not, so nothing said in
 * between is lost and no start or stop sound is played. Nothing is written to storage. If the person uses OpenAI's
 * voice model, the last half minute also waits in memory, so that the sound of a request can be sent for its words.
 */
final class Mic {
    static final int RATE = 16000;
    interface Owner {
        /** How loud it is, from 0 to 1. */
        void loud(float level);
        /** The microphone could not be opened, stopped, or gives nothing but silence because Android keeps it from this app. */
        void lost();
    }
    private static final int FRAME = RATE * 2 * 60 / 1000;
    /** Up to 12 seconds wait here while a recognizer gets ready. */
    private static final int MOST = 200;
    /** A real microphone always has some noise. Only zeros for this many frames means that it is held back. */
    private static final int DEAD = 45;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<byte[]> waiting = new ArrayDeque<>();
    private final Owner owner;
    private boolean open = true;
    private Line line;

    /** The sound of the current request, only if the person uses OpenAI's voice model. */
    final Clip clip;

    Mic(Context c, boolean keep, Owner owner) {
        this.owner = owner;
        clip = keep ? new Clip() : null;
        new Thread(() -> record(c), "Halo-microphone").start();
    }

    private boolean on() { synchronized (waiting) { return open; } }

    private void record(Context c) {
        AudioRecord in = null;
        boolean fine = false;
        try {
            int least = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            in = new AudioRecord.Builder().setContext(c).setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(Math.max(least, FRAME * 8)).build();
            if (!on()) return;
            in.startRecording();
            int dead = 0;
            while (on()) {
                byte[] frame = new byte[FRAME];
                int got = 0;
                while (got < FRAME) {
                    int n = in.read(frame, got, FRAME - got);
                    if (n <= 0) return;
                    got += n;
                }
                float level = level(frame);
                dead = level < 0 ? dead + 1 : 0;
                if (dead > DEAD) return;
                synchronized (waiting) {
                    if (!open) break;
                    waiting.add(frame);
                    if (clip != null) clip.add(frame);
                    if (waiting.size() > MOST) waiting.poll();
                    waiting.notifyAll();
                }
                main.post(() -> { if (on()) owner.loud(Math.max(0, level)); });
            }
            fine = true;
        } catch (RuntimeException refused) {
            // Reported below.
        } finally {
            if (in != null) {
                try { in.stop(); } catch (IllegalStateException neverStarted) { }
                in.release();
            }
            if (!fine) main.post(() -> { if (on()) owner.lost(); });
        }
    }

    /** From 0 for a quiet room to 1 for a voice close by, or -1 when every sample is zero. */
    static float level(byte[] frame) {
        double sum = 0;
        for (int i = 0; i + 1 < frame.length; i += 2) {
            int s = (short) (frame[i] & 255 | frame[i + 1] << 8);
            sum += s * (double) s;
        }
        if (sum == 0) return -1;
        double loud = 10 * Math.log10(sum / (frame.length / 2) / (32768d * 32768d));
        return (float) Math.max(0, Math.min(1, (loud + 48) / 32));
    }

    /** The sound from here on, for a new recognizer. Whatever was still waiting comes first. */
    ParcelFileDescriptor connect() throws IOException {
        disconnect();
        ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
        line = new Line(new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]));
        line.start();
        return pipe[0];
    }
    void disconnect() {
        Line l = line;
        line = null;
        if (l != null) synchronized (waiting) { l.over = true; waiting.notifyAll(); }
    }
    void close() {
        disconnect();
        synchronized (waiting) { open = false; waiting.clear(); waiting.notifyAll(); }
    }

    private final class Line extends Thread {
        private final OutputStream out;
        private boolean over;
        Line(OutputStream out) { super("Halo-speech"); this.out = out; }
        @Override public void run() {
            byte[] frame = null;
            try (OutputStream to = out) {
                while (true) {
                    synchronized (waiting) {
                        while (open && !over && waiting.isEmpty()) waiting.wait();
                        if (!open || over) return;
                        frame = waiting.poll();
                    }
                    to.write(frame);
                }
            } catch (IOException closed) {
                // This recognizer is done. The next one gets the piece it did not take.
                synchronized (waiting) { if (open && frame != null) waiting.addFirst(frame); }
            } catch (InterruptedException stopped) { }
        }
    }
}
