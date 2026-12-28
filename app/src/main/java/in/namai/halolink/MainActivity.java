// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Home: start, status and settings. It can be closed while Space Dive is on. */
public final class MainActivity extends Activity {
    private static final int SETUP = 1, PAUSED = 2, ON = 3;
    private static final String[] SAY = {"Open LinkedIn and look for design jobs", "Set an alarm for 7 tomorrow morning", "Reply to Mom that I’m on my way", "Turn on the torch"};
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override public void run() { render(); main.postDelayed(this, 700); }
    };
    private LinearLayout page, hero, steps, result;
    private TextView badge, state, detail, last, idea;
    private Button enable, account, power, widget, sound, memory, details, normal, bypass, lessons, access, pause;
    private View pauseLine;
    private String shown = "";
    private int said;
    private long turned;

    private int dp(float v) { return Glass.dp(this, v); }

    private LinearLayout section(String title) {
        TextView label = Glass.heading(this, title);
        Glass.add(page, label, 28);
        LinearLayout rows = Glass.pane(this);
        rows.setTag(label);
        Glass.add(page, rows, 10);
        return rows;
    }
    private Button row(LinearLayout rows, String title, String icon, View.OnClickListener click) {
        if (rows.getChildCount() > 0) Glass.divider(rows, 53);
        return Glass.row(rows, title, new Icon(this, icon), new Icon(this, "next").tint(Glass.FAINT), click);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        SkydiveActivity.installShortcut(this);
        page = Glass.page(this, dp(288), 1);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(new HaloMark(this), new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView brand = Glass.text(this, "Space Dive", 18, Glass.TEXT, true);
        brand.setPadding(dp(10), 0, dp(8), 0);
        // A name and a label, not reading text: they stop growing before they push each other apart.
        float grow = Math.min(1.3f, getResources().getConfiguration().fontScale);
        brand.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 18 * grow);
        top.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        badge = Glass.text(this, "", 13, Glass.TEXT, true);
        badge.setPadding(dp(12), dp(8), dp(13), dp(8));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 13 * grow);
        badge.setCompoundDrawablePadding(dp(8));
        badge.setBackground(new Glass.Pane(badge, 0, 30));
        badge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        top.addView(badge);
        Glass.add(page, top, 0);

        state = Glass.text(this, "", 32, Glass.TEXT, true);
        Glass.add(page, state, 38);
        detail = Glass.text(this, "", 16, Glass.SOFT, false);
        Glass.add(page, detail, 10);

        steps = Glass.pane(this);
        Glass.add(page, steps, 26);

        hero = Glass.stack(this);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.addView(new Start(), new LinearLayout.LayoutParams(dp(208), dp(208)));
        TextView start = Glass.text(this, "Tap and speak", 19, Glass.TEXT, true);
        start.setGravity(Gravity.CENTER);
        start.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        Glass.add(hero, start, 6);
        idea = Glass.text(this, "", 15, Glass.SOFT, false);
        idea.setGravity(Gravity.CENTER);
        idea.setMinHeight(dp(44));
        Glass.add(hero, idea, 4);
        Glass.add(page, hero, 14);
        enable = Glass.primary(this, "", v -> configure());
        Glass.add(page, enable, 22);

        result = section("Last result");
        last = Glass.text(this, "", 15, Glass.TEXT, false);
        last.setPadding(dp(18), dp(16), dp(18), dp(16));
        last.setTextIsSelectable(true);
        Glass.add(result, last, 0);

        LinearLayout modes = section("Permission mode");
        normal = Glass.row(modes, "Default", new Icon(this, "ask"), null, v -> { Approval.turn(this, true); values(); });
        Glass.divider(modes, 53);
        bypass = Glass.row(modes, "Dangerously bypass all permissions", new Icon(this, "bolt"), null, v -> bypass());

        LinearLayout ways = section("Ways to start");
        if (Assist.offered(this)) power = row(ways, "Power button", "power", v -> assistant());
        widget = row(ways, "Home screen widget", "widget", v -> SpaceWidget.offer(this));
        Glass.divider(ways, 53);
        sound = Glass.row(ways, "Start sound", new Icon(this, "sound"), null, v -> {
            Tone.turn(this, !Tone.on(this));
            if (Tone.on(this)) Tone.play(this);
            values();
        });

        LinearLayout more = section("Settings");
        account = row(more, "Account", "account", v -> startActivity(new Intent(this, ScreenSettings.class)));
        details = row(more, "Your details", "card", v -> details());
        memory = row(more, "Memory", "memory", v -> memory());
        lessons = row(more, "Improvement file", "lessons", v -> startActivity(new Intent(this, LessonsActivity.class)));
        access = row(more, "Accessibility access", "access", v -> {
            if (!ChatLinkService.available()) { Guide.open(this, Guide.ACCESS); return; }
            open(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Open Settings, Accessibility, Installed apps.");
        });
        row(more, "App permissions", "shield", v -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
            catch (RuntimeException e) { PhoneExecutor.toast(this, "Open Settings, Apps, Space Dive, Permissions."); }
        });
        Glass.divider(more, 53);
        pauseLine = more.getChildAt(more.getChildCount() - 1);
        pause = Glass.row(more, "Pause Space Dive", new Icon(this, "pause"), null, v -> configure());
        render();
    }

    /** The dangerous mode is explained first. Going back to the default is one tap. */
    private void bypass() {
        if (!Approval.asked(this)) return;
        new Sheet(this, "Bypass all permissions?", "Space Dive will do whatever finishes the task: send, post, call, install, share, delete and fill in your details, without asking. If it mishears you, or a web page or message misleads it, you may not be able to undo what it did.\n\n"
            + "It still stops for passwords, PINs, codes and card numbers, before it spends money, and before it closes an account, wipes the phone or lowers its security. Android’s own prompts need you too.")
            .then("Bypass permissions", () -> { Approval.turn(this, false); values(); }).show();
    }
    private void details() {
        java.util.Map<String, String> saved = Details.get(this);
        Sheet s = new Sheet(this, "Your details", "Space Dive fills these into forms for you. They are encrypted on this phone. " + Planner.name(this) + " is told only which ones you saved. Leave out passwords and card numbers.").hidden();
        String[] hints = {"Full name", "Email", "Phone with country code", "Date of birth, DD/MM/YYYY", "Address"};
        int text = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        int[] types = {text | android.text.InputType.TYPE_TEXT_VARIATION_PERSON_NAME, text | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, android.text.InputType.TYPE_CLASS_PHONE, android.text.InputType.TYPE_CLASS_DATETIME | android.text.InputType.TYPE_DATETIME_VARIATION_DATE, text | android.text.InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS};
        EditText[] fields = new EditText[Form.KEYS.length];
        for (int i = 0; i < fields.length; i++) {
            fields[i] = Glass.field(this, hints[i], types[i]);
            fields[i].setContentDescription(hints[i]);
            fields[i].setText(saved.get(Form.KEYS[i]));
            Glass.add(s.body, fields[i], i == 0 ? 18 : 10);
        }
        s.then("Save", () -> {
            java.util.Map<String, String> now = new java.util.HashMap<>();
            for (int i = 0; i < fields.length; i++) now.put(Form.KEYS[i], fields[i].getText().toString());
            if (!Details.save(this, now)) PhoneExecutor.toast(this, "This phone couldn’t encrypt your details, so they were not saved.");
            values();
        });
        s.show();
    }
    private void memory() {
        boolean on = Memory.on(this);
        int n = Memory.size(this);
        String words = on ? "Space Dive remembers your last " + Recall.KEEP + " requests and how they ended, for up to a week. So you can say “do that again” or “send it to her instead”.\n\nThey are stored encrypted on this phone, and the recent ones go to " + Planner.company(this) + " with each new task. It can’t read your chats in the ChatGPT or Claude app."
            : "Each request starts from nothing. Turn this on to say things like “do that again”.";
        Sheet s = new Sheet(this, "Memory", words);
        if (on && n > 0) s.then(n == 1 ? "Forget 1 request" : "Forget " + n + " requests", () -> { Memory.clear(this); values(); });
        else if (!on) s.then("Turn on", () -> { Memory.turn(this, true); values(); });
        if (on) Glass.insert(s.body, Glass.button(this, "Turn off and forget", v -> { s.close(); Memory.turn(this, false); values(); }), n > 0 ? 3 : 2);
        s.show();
    }
    private void open(String page, String words) {
        try { startActivity(new Intent(page)); }
        catch (RuntimeException e) { PhoneExecutor.toast(this, words); }
    }
    private void configure() {
        if (!ChatLinkService.available() || !SkydiveActivity.ready(this)) SkydiveActivity.launch(this);
        else { ChatLinkService.pauseLink(ChatLinkService.enabled()); render(); }
    }
    /** The person chooses this in Android's settings. No app can choose it for them. */
    private void assistant() {
        boolean on = Assist.chosen(this);
        new Sheet(this, on ? "The power button starts Space Dive" : "Start with the power button",
            on ? "Hold the power button to start. To go back to another assistant, choose it in Android’s settings."
                : "Make Space Dive your digital assistant in place of Gemini or another one. Then hold the power button in any app and speak.\n\nIf your phone shows the power menu instead, look for the side or power button in Android’s settings and set a long press to the digital assistant.")
            .then(on ? "Change assistant" : "Choose Space Dive", () -> {
                if (on) open(Settings.ACTION_VOICE_INPUT_SETTINGS, "Open Settings, Apps, Default apps, Digital assistant.");
                else Guide.open(this, Guide.ASSISTANT);
            }).show();
    }

    private void status(String words, int color) {
        badge.setText(words);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(color);
        dot.setBounds(0, 0, dp(8), dp(8));
        badge.setCompoundDrawablesRelative(dot, null, null, null);
    }
    private void step(int n, boolean done, boolean now, String title, String below) {
        if (n > 1) Glass.divider(steps, 58);
        Button b = Glass.row(steps, Glass.two(title, done ? "Done" : below, done ? Glass.GO : now ? Glass.SOFT : Glass.FAINT), new Icon(this, done ? "done" : "step" + n + (now ? "" : "-")),
            now ? new Icon(this, "next").tint(Glass.TEXT) : null, v -> SkydiveActivity.launch(this));
        b.setEnabled(now);
        if (now) { b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x26ffffff), new ColorDrawable(0x1fffffff), null)); b.setTypeface(Glass.MEDIUM); }
        else if (!done) b.setTextColor(Glass.SOFT);
    }
    private void render() {
        boolean bound = ChatLinkService.available(), planner = Planner.ready(this), mic = Ear.allowed(this);
        int mode = !bound || !planner || !mic ? SETUP : ChatLinkService.enabled() ? ON : PAUSED;
        String now = mode + " " + bound + planner + mic + Planner.name(this);
        if (!now.equals(shown)) {
            shown = now;
            steps.removeAllViews();
            if (mode == SETUP) {
                int done = (bound ? 1 : 0) + (planner ? 1 : 0) + (mic ? 1 : 0);
                status(done + " of 3 done", Glass.WAIT);
                state.setText(done == 0 ? "Set up Space Dive" : "Almost ready");
                detail.setText(done == 0 ? "Three steps to use your phone by voice." : "Finish setup to use your phone by voice.");
                step(1, bound, !bound, "Accessibility access", "Lets it use your apps for you");
                step(2, planner, bound && !planner, "Your account", "ChatGPT or Claude plans each task");
                step(3, mic, bound && planner, "Microphone", "Only on after you start it");
                enable.setText(done == 0 ? "Set up" : "Continue setup");
            } else if (mode == PAUSED) {
                status("Paused", Glass.WAIT);
                state.setText("Space Dive is paused");
                detail.setText("It won’t listen or use your phone until you resume.");
                enable.setText("Resume");
            } else {
                status("On", Glass.GO);
                state.setText("Your phone, by voice");
                detail.setText("Ask for anything you’d do by hand.");
            }
            steps.setVisibility(mode == SETUP ? View.VISIBLE : View.GONE);
            hero.setVisibility(mode == ON ? View.VISIBLE : View.GONE);
            enable.setVisibility(mode == ON ? View.GONE : View.VISIBLE);
            pause.setVisibility(mode == ON ? View.VISIBLE : View.GONE);
            pauseLine.setVisibility(pause.getVisibility());
            access.setText(Glass.two("Accessibility access", bound ? "On" : "Off", Glass.SOFT));
        }
        if (mode == ON) suggest();
        String heard = ScreenEngine.recent();
        heard = heard == null ? "" : heard;
        if (!heard.contentEquals(last.getText())) last.setText(heard);
        ((View) result.getTag()).setVisibility(heard.isEmpty() ? View.GONE : View.VISIBLE);
        result.setVisibility(heard.isEmpty() ? View.GONE : View.VISIBLE);
    }
    /** One example at a time, slow enough to read. */
    private void suggest() {
        long now = SystemClock.uptimeMillis();
        if (idea.length() > 0 && now - turned < 5000) return;
        String next = "Try “" + SAY[said++ % SAY.length] + "”";
        boolean first = idea.length() == 0;
        turned = now;
        if (first || !ValueAnimator.areAnimatorsEnabled()) { idea.setText(next); return; }
        idea.animate().alpha(0).setDuration(Motion.LEAVE).setInterpolator(Motion.OUT).withEndAction(() -> {
            idea.setText(next);
            idea.animate().alpha(1).setDuration(Motion.ARRIVE).setInterpolator(Motion.OUT).start();
        }).start();
    }
    @Override protected void onResume() {
        super.onResume();
        GuideActivity.leave();
        refresh.run();
        values();
    }
    private void mode(Button row, boolean on, CharSequence words) {
        row.setText(words);
        Drawable[] now = row.getCompoundDrawablesRelative();
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(now[0], null, new Icon(this, on ? "chosen" : "empty"), null);
        row.setSelected(on);
        row.setContentDescription(words + (on ? ". Chosen" : ""));
    }
    /** What each row is set to. */
    private void values() {
        account.setText(Glass.two("Account", Planner.name(this) + (Planner.ready(this) ? " connected" : " not connected"), Glass.SOFT));
        if (power != null) power.setText(Glass.two("Power button", Assist.chosen(this) ? "Hold it to start Space Dive" : "Set it to start Space Dive", Glass.SOFT));
        widget.setText(Glass.two("Home screen widget", SpaceWidget.placed(this) ? "On your home screen" : "One tap to start", Glass.SOFT));
        sound.setText(Glass.two("Start sound", Tone.on(this) ? "On" : "Off", Glass.SOFT));
        boolean asked = Approval.asked(this);
        mode(normal, asked, Glass.two("Default", "Asks before it sends, installs or deletes", Glass.SOFT));
        mode(bypass, !asked, Glass.two("Dangerously bypass all permissions", "Finishes the task without asking", asked ? Glass.SOFT : Glass.WAIT));
        int filled = Details.get(this).size();
        details.setText(Glass.two("Your details", filled == 0 ? "Name, email and more, for forms" : filled == 1 ? "1 saved" : filled + " saved", Glass.SOFT));
        int kept = Memory.size(this), n = LessonBook.get(this).learned();
        memory.setText(Glass.two("Memory", !Memory.on(this) ? "Off" : kept == 0 ? "Remembers your recent requests" : kept == 1 ? "1 recent request" : kept + " recent requests", Glass.SOFT));
        lessons.setText(Glass.two("Improvement file", !LessonBook.on(this) ? "Off" : n == 0 ? "Learns from mistakes" : n == 1 ? "1 lesson" : n + " lessons", Glass.SOFT));
    }
    @Override protected void onPause() { main.removeCallbacks(refresh); super.onPause(); }

    /** The one main control: a disc of dark glass with a voice in it. It keeps still; only the stars behind it move. */
    private final class Start extends View {
        private final int[] tones = {0xfff3b6ff, 0xffcfb2ff, 0xffa9b1ff, 0xff95d4ff, 0xff8af6fa};
        private final float[] tall = {9, 16, 24, 16, 9};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Shader halo = new RadialGradient(0, 0, 100, new int[]{0x00a3aaff, 0x00a3aaff, 0x59a3aaff, 0x1f78f3f7, 0x00a3aaff}, new float[]{0, .60f, .63f, .78f, 1}, Shader.TileMode.CLAMP),
            glass = new LinearGradient(0, -64, 0, 64, 0xd62a2f4c, 0xe60c0e1b, Shader.TileMode.CLAMP),
            low = new RadialGradient(0, 70, 92, 0x4d8f7bff, 0x008f7bff, Shader.TileMode.CLAMP),
            rim = new LinearGradient(-45, -60, 45, 60, new int[]{0xfff0b0ff, 0x66a3aaff, 0xd978f3f7}, null, Shader.TileMode.CLAMP);

        Start() {
            super(MainActivity.this);
            setContentDescription("Start. Tap and speak");
            setClickable(true);
            setFocusable(true);
            setDefaultFocusHighlightEnabled(false);
            Motion.press(this);
            setOnClickListener(v -> { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); SkydiveActivity.launch(MainActivity.this); });
        }
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.Button"); }

        /** The stars come from behind the button, wherever the layout puts it. */
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            float y = getHeight() / 2f;
            for (View v = this; v.getParent() instanceof View; v = (View) v.getParent()) {
                if (v.getBackground() instanceof Glass.Scene) { ((Glass.Scene) v.getBackground()).from(y); return; }
                y += v.getTop();
            }
        }
        @Override protected void onDraw(Canvas c) {
            c.translate(getWidth() / 2f, getHeight() / 2f);
            c.scale(getWidth() / 208f, getWidth() / 208f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffffffff);
            p.setShader(halo);
            p.setAlpha(210);
            c.drawCircle(0, 0, 100, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f);
            p.setColor(0x4ccdd6ff);
            c.drawCircle(0, 0, 74, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffffffff);
            p.setShader(glass);
            c.drawCircle(0, 0, 64, p);
            p.setShader(low);
            c.drawCircle(0, 0, 64, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(isFocused() ? 4 : 1.6f);
            p.setShader(rim);
            c.drawCircle(0, 0, 63.2f, p);
            p.setShader(null);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(6.2f);
            for (int i = 0; i < 5; i++) {
                float x = (i - 2) * 12.5f;
                p.setColor(tones[i]);
                c.drawLine(x, -tall[i], x, tall[i], p);
            }
        }
    }
}
