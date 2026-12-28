// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.List;

/** The sound of one request, kept in memory only until its words are known. */
final class Clip {
    /** 30 seconds of 60 ms pieces, and how much before the first heard word belongs to it. */
    private static final int MOST = 500, LEAD = 34;
    private final ArrayDeque<byte[]> kept = new ArrayDeque<>();
    /** Pieces since the start, where the current request begins, and where the last one ended. */
    private long count, from, last;

    synchronized void add(byte[] piece) {
        kept.add(piece);
        count++;
        if (kept.size() > MOST) kept.poll();
    }
    /** The first word of a request was just heard. The recognizer is a little behind the voice. */
    synchronized void begin() { from = Math.max(last, count - LEAD); }
    /** Everything since then. Null if its beginning is no longer here. */
    synchronized byte[] take() {
        long skip = kept.size() - (count - from);
        last = count;
        if (skip < 0 || count == from) { kept.clear(); return null; }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] piece : kept) if (skip-- <= 0) out.write(piece, 0, piece.length);
        kept.clear();
        return out.toByteArray();
    }

    /** The same sound as a WAV file: 16-bit, one channel. */
    static byte[] wav(byte[] pcm, int rate) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + pcm.length).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put(ascii("RIFF")).putInt(36 + pcm.length).put(ascii("WAVEfmt ")).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16).put(ascii("data")).putInt(pcm.length).put(pcm);
        return b.array();
    }
    /** A form with text fields, given as name and value in turn, and the sound. */
    static byte[] form(String edge, List<String> fields, byte[] wav) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < fields.size(); i += 2)
            out.write(("--" + edge + "\r\nContent-Disposition: form-data; name=\"" + fields.get(i) + "\"\r\n\r\n" + fields.get(i + 1).replaceAll("[\\r\\n<>]+", " ") + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(ascii("--" + edge + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"request.wav\"\r\nContent-Type: audio/wav\r\n\r\n"));
        out.write(wav);
        out.write(ascii("\r\n--" + edge + "--\r\n"));
        return out.toByteArray();
    }
    private static byte[] ascii(String s) { return s.getBytes(StandardCharsets.US_ASCII); }

    /** The better words, or what the phone heard if the answer cannot be the same request. */
    static String choose(String heard, String better) {
        better = better == null ? "" : better.replaceAll("\\s+", " ").trim().replaceAll("[.。]+$", "");
        int is = better.length(), was = heard.length();
        return is == 0 || is > 2000 || is > was * 3 + 40 || is * 4 < was ? heard : better;
    }
}
