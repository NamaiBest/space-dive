// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;

/** Whether Space Dive waits for a tap before presses with consequences. On, until the person picks the bypass mode in the app. */
final class Approval {
    private Approval() { }
    static boolean asked(Context c) { return ScreenSettings.prefs(c).getBoolean("asks", true); }
    static void turn(Context c, boolean on) { ScreenSettings.prefs(c).edit().putBoolean("asks", on).apply(); }
}
