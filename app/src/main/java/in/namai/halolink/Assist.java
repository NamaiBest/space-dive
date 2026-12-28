// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.role.RoleManager;
import android.content.Context;
import android.service.voice.VoiceInteractionService;
import android.service.voice.VoiceInteractionSession;

/**
 * Lets the person choose Space Dive as the phone's digital assistant, so holding the power button starts it.
 * Only Android can start it this way. It never listens for a wake word, and it refuses the screen contents
 * that Android offers to an assistant.
 */
public final class Assist extends VoiceInteractionService {
    static boolean offered(Context c) {
        RoleManager m = c.getSystemService(RoleManager.class);
        return m != null && m.isRoleAvailable(RoleManager.ROLE_ASSISTANT);
    }
    static boolean chosen(Context c) {
        RoleManager m = c.getSystemService(RoleManager.class);
        return m != null && m.isRoleHeld(RoleManager.ROLE_ASSISTANT);
    }
    @Override public void onReady() {
        super.onReady();
        setDisabledShowContext(VoiceInteractionSession.SHOW_WITH_ASSIST | VoiceInteractionSession.SHOW_WITH_SCREENSHOT);
    }
}
