// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Plays the start sound once, when the person starts Space Dive. Never at a pause, and never on silent or vibrate. */
final class Tone {
    private Tone() { }
    private static AudioTrack last;

    static boolean on(Context c) { return ScreenSettings.prefs(c).getBoolean("sound", true); }
    static void turn(Context c, boolean on) { ScreenSettings.prefs(c).edit().putBoolean("sound", on).apply(); }

    static void play(Context c) {
        AudioManager m = c.getSystemService(AudioManager.class);
        if (!on(c) || m == null || m.getRingerMode() != AudioManager.RINGER_MODE_NORMAL || m.getMode() != AudioManager.MODE_NORMAL) return;
        new Thread(Tone::sound, "Halo-sound").start();
    }
    private static synchronized void sound() {
        try {
            if (last != null) { last.release(); last = null; }
            short[] wave = Boom.make();
            AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Boom.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(wave.length * 2).build();
            t.write(wave, 0, wave.length);
            t.play();
            last = t;
        } catch (RuntimeException noSound) { /* Starting matters more than its sound. */ }
    }
}
