// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.*;
import android.util.Rational;
import android.view.Gravity;
import android.widget.*;

/**
 * Opens the right page of Android's settings and floats the guide above it, in a picture-in-picture window.
 * That needs no permission. It only ever checks whether Space Dive itself has been turned on, and then returns to setup.
 */
public final class GuideActivity extends Activity {
    private final Handler clock = new Handler(Looper.getMainLooper());
    private String what = Guide.ACCESS;
    private Guide picture;
    private boolean asked, floating;
    private static GuideActivity up;
    private long opened;
    private final Runnable look = this::look;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        up = this;
        String wanted = getIntent().getStringExtra("what");
        if (Guide.ASSISTANT.equals(wanted) || Guide.RESTRICTED.equals(wanted)) what = wanted;
        small();
    }
    /** What the floating window shows: the picture and nothing else. */
    private void small() {
        picture = new Guide(this, what);
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(0xff0b0d12);
        int edge = Glass.dp(this, 3);
        f.setPadding(edge, edge, edge, edge);
        f.addView(picture);
        setContentView(f);
    }
    /** What it shows if the person makes it fill the screen. */
    private void large() {
        LinearLayout column = Glass.page(this, .2f, .6f);
        picture = new Guide(this, what);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Glass.dp(this, 330));
        p.topMargin = Glass.dp(this, 40);
        column.addView(picture, p);
        TextView t = Glass.text(this, Guide.words(what), 16, Glass.SOFT, false);
        t.setGravity(Gravity.CENTER);
        Glass.add(column, t, 24);
        Glass.add(column, Glass.primary(this, "Open settings", v -> { asked = false; lift(); }), 28);
        Glass.add(column, Glass.plain(this, "Not now", v -> finishAndRemoveTask()), 6);
    }
    @Override protected void onPostResume() {
        super.onPostResume();
        clock.removeCallbacks(look);
        clock.post(look);
        if (!asked) clock.post(this::lift);
    }
    private void lift() {
        if (asked || isFinishing()) return;
        asked = true;
        boolean up = false;
        if (getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) try {
            PictureInPictureParams.Builder b = new PictureInPictureParams.Builder().setAspectRatio(new Rational(100, 94));
            if (Build.VERSION.SDK_INT >= 31) b.setSeamlessResizeEnabled(false);
            up = enterPictureInPictureMode(b.build());
        } catch (RuntimeException refused) { /* Turned off for this app, or not on this phone. */ }
        if (!up) { settings(); Toast.makeText(getApplicationContext(), Guide.words(what), Toast.LENGTH_LONG).show(); finishAndRemoveTask(); }
    }
    /** The person came back to Space Dive by themselves, so the guide has nothing left to show. */
    static void leave() {
        // Android brings the home screen up for a moment while the guide shrinks. That is not coming back.
        if (up != null && up.floating && SystemClock.uptimeMillis() - up.opened > 1500) up.finishAndRemoveTask();
    }
    private void settings() {
        opened = SystemClock.uptimeMillis();
        try { startActivity(Guide.page(this, what)); }
        catch (RuntimeException e) { PhoneExecutor.toast(this, "Open Settings to continue."); }
    }
    @Override public void onPictureInPictureModeChanged(boolean on, Configuration c) {
        super.onPictureInPictureModeChanged(on, c);
        boolean first = on && !floating;
        floating = on;
        if (first) { small(); settings(); } else if (!on) large();
    }
    private void look() {
        clock.removeCallbacks(look);
        if (isFinishing()) return;
        if (!Guide.done(this, what)) { clock.postDelayed(look, 400); return; }
        picture.finished();
        clock.postDelayed(this::back, floating ? 1100 : 300);
    }
    /** Back to where the person came from. This never starts listening. */
    private void back() {
        if (isFinishing()) return;
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        if (what.equals(Guide.ACCESS) && !SkydiveActivity.ready(this)) startActivity(new Intent(this, SkydiveActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finishAndRemoveTask();
    }
    /** Closed with its own cross, or left behind. */
    @Override protected void onStop() {
        super.onStop();
        if (asked && !isInPictureInPictureMode() && !isChangingConfigurations()) finishAndRemoveTask();
    }
    @Override protected void onDestroy() { if (up == this) up = null; clock.removeCallbacksAndMessages(null); super.onDestroy(); }
}
