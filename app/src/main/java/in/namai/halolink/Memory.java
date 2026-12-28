// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Keeps recent requests on this phone, encrypted with a key that cannot leave it. Main thread only, apart from the saving. */
final class Memory {
    private Memory() { }
    private static Recall all;
    private static final ExecutorService disk = Executors.newSingleThreadExecutor(r -> new Thread(r, "Halo-memory"));

    private static SharedPreferences file(Context c) { return c.getSharedPreferences("memory", Context.MODE_PRIVATE); }
    static boolean on(Context c) { return file(c).getBoolean("on", true); }
    static void turn(Context c, boolean on) {
        file(c).edit().putBoolean("on", on).apply();
        if (!on) clear(c);
    }
    private static Recall get(Context c) {
        if (all == null) {
            String saved = file(c).getString("turns", "");
            try { all = Recall.load(saved.isEmpty() ? "" : PlanAuth.unseal(saved)); }
            catch (Exception unreadable) { all = new Recall(); }
        }
        return all;
    }
    private static void save(Context c) {
        String text = get(c).save();
        Context app = c.getApplicationContext();
        disk.execute(() -> {
            try { file(app).edit().putString("turns", PlanAuth.seal(text)).commit(); }
            catch (Exception noKey) { file(app).edit().remove("turns").commit(); }
        });
    }
    static void add(Context c, String asked, String result) {
        if (on(c) && get(c).add(System.currentTimeMillis(), asked, result)) save(c);
    }
    static void wrong(Context c) { if (on(c)) { get(c).wrong(); save(c); } }
    static String tell(Context c) { return on(c) ? get(c).tell(System.currentTimeMillis()) : ""; }
    static int size(Context c) { return on(c) ? get(c).size(System.currentTimeMillis()) : 0; }
    static void clear(Context c) {
        all = new Recall();
        Context app = c.getApplicationContext();
        disk.execute(() -> file(app).edit().remove("turns").commit());
    }
}
