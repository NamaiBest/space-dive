// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** The logo inside the app: Orbit, standing still. */
final class HaloMark extends View {
    private final Mark mark = new Mark();

    HaloMark(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        mark.still(canvas, getWidth() * .5f, getHeight() * .5f, Math.min(getWidth(), getHeight()));
    }
}
