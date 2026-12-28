// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.service.voice.VoiceInteractionSessionService;
import android.widget.Toast;

/** The power button was held. This opens the same start as the button in the app, with every check that has. */
public final class AssistSession extends VoiceInteractionSessionService {
    @Override public VoiceInteractionSession onNewSession(Bundle args) {
        return new VoiceInteractionSession(this) {
            @Override public void onPrepareShow(Bundle args, int flags) { super.onPrepareShow(args, flags); setUiEnabled(false); }
            @Override public void onShow(Bundle args, int flags) {
                super.onShow(args, flags);
                if (getSystemService(KeyguardManager.class).isKeyguardLocked()) Toast.makeText(AssistSession.this, "Unlock your phone first.", Toast.LENGTH_SHORT).show();
                else startAssistantActivity(SkydiveActivity.compose(AssistSession.this).putExtra(SkydiveActivity.POWER, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                hide();
            }
        };
    }
}
