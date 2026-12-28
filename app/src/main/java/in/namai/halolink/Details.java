// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONObject;

/** What the person wants filled into forms, encrypted on this phone. Only its placeholders go to the planner. */
final class Details {
    private Details() { }
    private static SharedPreferences file(Context c) { return c.getSharedPreferences("details", Context.MODE_PRIVATE); }
    static Map<String, String> get(Context c) {
        Map<String, String> all = new LinkedHashMap<>();
        String saved = file(c).getString("all", "");
        if (saved.isEmpty()) return all;
        try {
            JSONObject o = new JSONObject(PlanAuth.unseal(saved));
            for (String key : Form.KEYS) if (!o.optString(key).isEmpty()) all.put(key, o.optString(key));
        } catch (Exception unreadable) { file(c).edit().clear().apply(); }
        return all;
    }
    /** False if the phone could not encrypt them. Then nothing is kept. */
    static boolean save(Context c, Map<String, String> all) {
        try {
            JSONObject o = new JSONObject();
            for (String key : Form.KEYS) if (all.get(key) != null && !all.get(key).trim().isEmpty()) o.put(key, all.get(key).trim());
            if (o.length() == 0) file(c).edit().clear().apply();
            else file(c).edit().putString("all", PlanAuth.seal(o.toString())).apply();
            return true;
        } catch (Exception noKey) { return false; }
    }
}
