// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;

/** Which of the person's own accounts plans the tasks. Only the chosen one is ever sent anything. */
final class Planner {
    private Planner(){}
    static boolean claude(Context c){return "claude".equals(ScreenSettings.prefs(c).getString("planner",""));}
    static void choose(Context c,boolean claude){ScreenSettings.prefs(c).edit().putString("planner",claude?"claude":"chatgpt").apply();}
    static String name(Context c){return claude(c)?"Claude":"ChatGPT";}
    static String company(Context c){return claude(c)?"Anthropic":"OpenAI";}
    static String account(Context c){return claude(c)?"Claude API key":"ChatGPT account";}
    static boolean ready(Context c){return claude(c)?Claude.connected(c):PlanAuth.connected(c);}
    /** Where the chosen model is kept. Each account has its own. */
    static String model(Context c){return claude(c)?"claude-model":"model";}
}
