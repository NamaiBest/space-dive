// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Collections;

/** Starts Skydive and gets out of the way. If something is missing, shows the one next setup step. */
public final class SkydiveActivity extends Activity {
    private static final int MATCH=-1,FIT=-2;
    private static final int WHITE=0xfff6f7ff,SOFT=0xffbecae2;
    private static final String START="in.namai.halolink.SKYDIVE",ID="halo-skydive";
    private TextView hint,title;
    private Button next;
    private boolean resumed,wanted,done;

    static Intent compose(Context c){
        return new Intent(c,SkydiveActivity.class).setAction(START).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    static void launch(Context c){
        Intent intent=compose(c);
        if(!(c instanceof Activity))intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(intent);
    }
    /** Keep the shortcut ID, so one already on the home screen starts the new Skydive. */
    static void installShortcut(Context c){
        try{
            ShortcutManager m=c.getSystemService(ShortcutManager.class);
            if(m==null)return;
            ShortcutInfo info=new ShortcutInfo.Builder(c,ID).setShortLabel("Start").setLongLabel("Start Space Dive")
                .setActivity(new ComponentName(c,MainActivity.class)).setIcon(Icon.createWithResource(c,R.drawable.halo))
                .setIntent(compose(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).build();
            for(ShortcutInfo s:m.getDynamicShortcuts())
                if(ID.equals(s.getId())&&"Start".contentEquals(s.getShortLabel())&&s.getIntent()!=null&&START.equals(s.getIntent().getAction()))return;
            m.addDynamicShortcuts(Collections.singletonList(info));m.updateShortcuts(Collections.singletonList(info));
        }catch(RuntimeException unavailable){/* Some launchers omit app shortcuts. */}
    }

    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable panel(int radius,int line,int... colors){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);
        g.setCornerRadius(dp(radius));if(line!=0)g.setStroke(dp(1),line);return g;
    }
    private Button button(String label,View.OnClickListener action){
        Button b=new Button(this);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setAllCaps(false);b.setLetterSpacing(0);b.setTextSize(16);
        b.setTextColor(SOFT);b.setText(label);b.setBackgroundTintList(null);Motion.press(b);
        b.setBackgroundColor(Color.TRANSPARENT);b.setPadding(dp(8),dp(10),dp(8),dp(10));
        b.setOnClickListener(action);b.setFilterTouchesWhenObscured(true);return b;
    }
    private void card(){
        if(hint!=null)return;
        Window w=getWindow();w.setDimAmount(.44f);
        ScrollView scroll=new ScrollView(this);
        LinearLayout stack=new LinearLayout(this);stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(dp(19),dp(13),dp(19),dp(19));
        stack.setBackground(panel(26,0x51b7c8ff,0xf733315a,0xf7111c33,0xf71b3545));
        scroll.addView(stack,new ScrollView.LayoutParams(MATCH,FIT));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        HaloMark mark=new HaloMark(this);
        top.addView(mark,new LinearLayout.LayoutParams(dp(31),dp(31)));
        title=new TextView(this);title.setTextSize(20);title.setTextColor(WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setPadding(dp(9),0,0,0);
        top.addView(title,new LinearLayout.LayoutParams(0,FIT,1));
        Button cancel=button("Not now",v->finish());cancel.setTextSize(14);
        // With very large text, the title needs the whole row.
        boolean large=getResources().getConfiguration().fontScale>1.3f;
        if(!large)top.addView(cancel,new LinearLayout.LayoutParams(FIT,FIT));
        stack.addView(top);
        hint=new TextView(this);hint.setTextSize(15);hint.setTextColor(SOFT);hint.setLineSpacing(dp(3),1);
        hint.setPadding(dp(2),dp(9),dp(2),dp(17));hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        stack.addView(hint);
        next=button("",null);
        next.setTextColor(0xff0e192e);next.setMinHeight(dp(54));
        next.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x40ffffff),
            panel(17,0,0xffc7baff,0xffa6dbff,0xff88f2df),null));
        stack.addView(next,new LinearLayout.LayoutParams(MATCH,FIT));
        if(large)stack.addView(cancel,new LinearLayout.LayoutParams(MATCH,FIT));
        setContentView(scroll);
        w.setLayout(Math.min(dp(448),getResources().getDisplayMetrics().widthPixels-dp(26)),FIT);
    }
    private void step(String name,String message,String label,Runnable action){
        card();title.setText(name);hint.setText(message);next.setText(label);
        next.setOnClickListener(v->{if(!locked())action.run();});
    }
    private boolean locked(){return getSystemService(KeyguardManager.class).isKeyguardLocked();}
    private void open(Intent i){try{startActivity(i);}catch(RuntimeException e){PhoneExecutor.toast(this,"Open Settings to continue.");}}

    /** One missing thing at a time, in the order a new phone needs them. */
    private void advance(){
        if(!resumed||done||isFinishing())return;
        if(locked()){finish();return;}
        if(!Ear.available(this)){step("Not supported","Space Dive needs on-device speech recognition, which this phone doesn’t have.","Close",this::finish);return;}
        if(!ChatLinkService.available()){
            step("Turn on Space Dive","In Accessibility, open Installed apps and turn on Space Dive. This lets it see and use the app on your screen while it works."
                +(android.os.Build.VERSION.SDK_INT>=33?" If the switch is greyed out, open Settings, Apps, Space Dive, then the menu at the top, and choose Allow restricted settings.":""),"Open Accessibility",
                ()->open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));return;
        }
        if(!ChatLinkService.enabled()){step("Paused","Space Dive is paused.","Resume",()->{ChatLinkService.pauseLink(false);advance();});return;}
        if(!Planner.ready(this)){
            step("Connect an account","Space Dive uses your ChatGPT account or your Claude API key to plan each task. You only need to do this once.","Continue",()->open(new Intent(this,ScreenSettings.class)));return;
        }
        if(!Ear.allowed(this)){
            step("Allow the microphone","Space Dive listens from when you tap Start until you stop it, lock your phone, or make no request for 30 minutes. You can mute it at any time. Speech becomes text on your phone. That text, which can include people nearby, and the words on your screen during a task are sent to "+Planner.company(this)+".",
                "Continue",()->requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1));return;
        }
        if(!wanted){step("Ready","Tap Start and speak.","Start",()->{wanted=true;advance();});return;}
        done=true;
        ChatLinkService.instance().skydive();
        finish();
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(Ear.allowed(this)){wanted=true;advance();return;}
        if(!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))
            step("Microphone is off","Turn it on in Permissions, then Microphone.","Open app settings",
                ()->open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
    }
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        Window w=getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(0);
        setFinishOnTouchOutside(true);
        setContentView(new View(this),new ViewGroup.LayoutParams(1,1));
        // Reopening from recents or after a rebuild must not start the microphone by itself.
        wanted=saved==null&&asked(getIntent());
    }
    private static boolean asked(Intent i){return i!=null&&START.equals(i.getAction())&&(i.getFlags()&Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)==0;}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(asked(i)){wanted=true;done=false;}}
    @Override protected void onResume(){super.onResume();resumed=true;advance();}
    @Override protected void onPause(){resumed=false;super.onPause();}
}
