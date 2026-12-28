// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Intent;
import android.speech.RecognitionService;

/** Android asks every assistant to name one of these. Space Dive does not offer speech to other apps, so this only declines. */
public final class AssistSpeech extends RecognitionService {
    @Override protected void onStartListening(Intent i, Callback c) {
        try { c.error(5); } catch (android.os.RemoteException gone) { /* The caller left. */ }
    }
    @Override protected void onCancel(Callback c) { }
    @Override protected void onStopListening(Callback c) { }
}
