// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/**
 * OpenAI's voice model, for people who add an OpenAI API key. OpenAI does not take sound with a ChatGPT plan in other
 * apps. The phone still listens and decides what is a request. Only the sound of that request is sent, only to
 * api.openai.com, to get its words right. If that fails or takes too long, the phone's own words count.
 */
final class Voice {
    private Voice() { }
    static final String MODEL = "gpt-transcribe";
    /** After this long the phone's own words are used. */
    private static final int PATIENCE = 4000;
    /** Names a phone assistant hears often. Hints for the model, not a list of what is installed. */
    private static final String[] NAMES = {"WhatsApp", "Instagram", "YouTube", "LinkedIn", "Gmail", "Spotify", "Uber", "Ola", "Swiggy", "Zomato", "Blinkit", "Flipkart", "Paytm", "PhonePe", "Telegram", "Space Dive"};
    private static final ExecutorService line = Executors.newSingleThreadExecutor(r -> new Thread(r, "Halo-voice"));
    private static final Handler main = new Handler(Looper.getMainLooper());

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("Halo.voice.v1", Context.MODE_PRIVATE); }
    static boolean saved(Context c) { return prefs(c).contains("key"); }
    /** Only beside ChatGPT. Someone who plans with Claude sends nothing to OpenAI. */
    static boolean on(Context c) { return saved(c) && !Planner.claude(c); }
    static void disconnect(Context c) { prefs(c).edit().remove("key").apply(); }
    /** An ordinary or project key. Admin keys can change an organization, and Anthropic's belong elsewhere. */
    static boolean valid(String key) { return key.matches("sk-(?!ant-|admin-)[A-Za-z0-9_-]{20,300}"); }

    /** Tries the key on half a second of silence before keeping it. Not on the main thread. */
    static void connect(Context c, String key) throws Exception {
        if (!valid(key)) throw new HaloPlanner.Trouble("That isn’t an OpenAI API key. It starts with sk-.", false);
        send(key, new byte[Mic.RATE], "");
        if (!prefs(c).edit().putString("key", PlanAuth.seal(key)).commit()) throw new IOException();
    }

    /** heard: the phone's own words. then: gets the better ones, or the same again, once and on the main thread. */
    static void better(Context c, byte[] pcm, String app, String heard, Consumer<String> then) {
        boolean[] done = {false};
        Runnable late = () -> { if (!done[0]) { done[0] = true; then.accept(heard); } };
        main.postDelayed(late, PATIENCE);
        line.execute(() -> {
            String words = heard;
            if (!done[0]) try { words = Clip.choose(heard, send(PlanAuth.unseal(prefs(c).getString("key", "")), pcm, app)); }
            catch (Exception offline) { /* The phone's own words will do. */ }
            String best = words;
            main.post(() -> { if (!done[0]) { done[0] = true; main.removeCallbacks(late); then.accept(best); } });
        });
    }

    private static String send(String key, byte[] pcm, String app) throws Exception {
        String edge = "dive" + UUID.randomUUID().toString().replace("-", "");
        List<String> fields = new ArrayList<>(Arrays.asList("model", MODEL, "response_format", "json", "languages[]", "en",
                "prompt", "A short spoken request to an assistant that operates an Android phone." + (app.isEmpty() ? "" : " The app in front is " + app + ".")));
        for (String name : NAMES) { fields.add("keywords[]"); fields.add(name); }
        byte[] body = Clip.form(edge, fields, Clip.wav(pcm, Mic.RATE));
        HttpsURLConnection h = (HttpsURLConnection) new URL("https://api.openai.com/v1/audio/transcriptions").openConnection();
        try {
            h.setInstanceFollowRedirects(false);
            h.setUseCaches(false);
            h.setConnectTimeout(4000);
            h.setReadTimeout(10000);
            h.setDoOutput(true);
            h.setRequestMethod("POST");
            h.setRequestProperty("Authorization", "Bearer " + key);
            h.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + edge);
            h.setFixedLengthStreamingMode(body.length);
            try (OutputStream out = h.getOutputStream()) { out.write(body); }
            int code = h.getResponseCode();
            if (code != 200) throw failure(code, HaloPlanner.read(h.getErrorStream(), 20000));
            return new JSONObject(HaloPlanner.read(h.getInputStream(), 100000)).getString("text");
        } finally { h.disconnect(); }
    }
    static HaloPlanner.Trouble failure(int code, String text) {
        if (code == 401) return new HaloPlanner.Trouble("OpenAI didn’t accept this key.", false);
        if (code == 429 && text.contains("insufficient_quota")) return new HaloPlanner.Trouble("This OpenAI account has no API credit. Add some on platform.openai.com.", false);
        if (code == 429) return new HaloPlanner.Trouble("OpenAI is limiting this key right now. Try again later.", false);
        if (code == 403 || code == 404) return new HaloPlanner.Trouble("This key isn’t allowed to use OpenAI’s voice model.", false);
        return new HaloPlanner.Trouble("OpenAI didn’t respond (code " + code + ").", code >= 500);
    }
}
