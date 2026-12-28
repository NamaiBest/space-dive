// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Collections;

/** Starts Skydive and gets out of the way. If something is missing, shows the one next setup step. */
public final class SkydiveActivity extends Activity {
    private static final String START="in.namai.halolink.SKYDIVE",ID="halo-skydive";
    /** Set when the power button was held, so the light starts from there. */
    static final String POWER="power";
    private LinearLayout stack,buttons;
    private TextView count,title,hint;
    private Guide picture;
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
                .setActivity(new ComponentName(c,MainActivity.class)).setIcon(android.graphics.drawable.Icon.createWithResource(c,R.drawable.halo))
                .setIntent(compose(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).build();
            for(ShortcutInfo s:m.getDynamicShortcuts())
                if(ID.equals(s.getId())&&"Start".contentEquals(s.getShortLabel())&&s.getIntent()!=null&&START.equals(s.getIntent().getAction()))return;
            m.addDynamicShortcuts(Collections.singletonList(info));m.updateShortcuts(Collections.singletonList(info));
        }catch(RuntimeException unavailable){/* Some launchers omit app shortcuts. */}
    }

    /** Everything a first task needs. */
    static boolean ready(Context c){return ChatLinkService.available()&&Planner.ready(c)&&Ear.allowed(c)&&Ear.available(c);}
    private int dp(int v){return Glass.dp(this,v);}
    private void card(){
        if(stack!=null)return;
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        stack=Glass.stack(this);stack.setPadding(dp(20),dp(22),dp(20),dp(16));
        scroll.addView(stack,new ScrollView.LayoutParams(-1,-2));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(new HaloMark(this),new LinearLayout.LayoutParams(dp(26),dp(26)));
        count=Glass.text(this,"",14,Glass.SOFT,true);count.setPadding(dp(10),0,0,0);
        top.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        stack.addView(top);
        title=Glass.text(this,"",25,Glass.TEXT,true);Glass.add(stack,title,18);
        hint=Glass.text(this,"",15,Glass.SOFT,false);hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Glass.add(stack,hint,10);
        buttons=Glass.stack(this);Glass.add(stack,buttons,22);
        setContentView(scroll);
        scroll.setBackground(Glass.sheet(this,Glass.lift(getWindow())));scroll.setClipToOutline(true);
    }
    /** n: which of the three setup steps this is, or 0. */
    private void step(int n,String name,String message,String label,Runnable action){
        card();count.setText(n==0?"Space Dive":"Step "+n+" of 3");title.setText(name);hint.setText(message);
        if(picture!=null){stack.removeView(picture);picture=null;}
        buttons.removeAllViews();
        buttons.addView(Glass.primary(this,label,v->{if(!locked())action.run();}),new LinearLayout.LayoutParams(-1,-2));
        Glass.add(buttons,Glass.plain(this,"Not now",v->finish()),6);
    }
    /** Shows what to tap before Android's own page opens. The same picture then floats above that page. */
    private void show(String what){
        // On a short screen or with very large text, the button matters more. The floating guide still shows it all.
        android.content.res.Configuration c=getResources().getConfiguration();if(c.screenHeightDp<600||c.fontScale>1.5f)return;
        picture=new Guide(this,what);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(212));p.topMargin=dp(18);
        stack.addView(picture,stack.indexOfChild(buttons),p);
    }
    private boolean locked(){return getSystemService(KeyguardManager.class).isKeyguardLocked();}
    private void guide(String what){
        // Turning it on must not start the microphone by itself. The person taps Start for that.
        wanted=false;Guide.open(this,what);
    }
    private void open(Intent i){try{startActivity(i);}catch(RuntimeException e){PhoneExecutor.toast(this,"Open Settings to continue.");}}

    /** One missing thing at a time, in the order a new phone needs them. */
    private void advance(){
        if(!resumed||done||isFinishing())return;
        if(locked()){finish();return;}
        if(!Ear.available(this)){step(0,"Not supported","Space Dive needs on-device speech recognition, which this phone doesn’t have.","Close",this::finish);return;}
        if(!ChatLinkService.available()){
            boolean held=Guide.held(this);
            step(1,"Turn on accessibility",held?"Android holds this back for apps installed from a file. Allow it once, then turn on Space Dive.":"This lets Space Dive see and use the app on your screen while it works. A small guide stays on screen to show you what to tap.",
                held?"Allow restricted settings":"Open settings",()->guide(held?Guide.RESTRICTED:Guide.ACCESS));
            show(held?Guide.RESTRICTED:Guide.ACCESS);
            // The way around, for when Android and this page disagree.
            if(android.os.Build.VERSION.SDK_INT>=33)Glass.insert(buttons,Glass.plain(this,held?"I’ve already allowed it":"The switch is greyed out",v->guide(held?Guide.ACCESS:Guide.RESTRICTED)),1);
            return;
        }
        if(!ChatLinkService.enabled()){step(0,"Space Dive is paused","It won’t listen or use your phone until you resume.","Resume",()->{ChatLinkService.pauseLink(false);advance();});return;}
        if(!Planner.ready(this)){
            step(2,"Connect your account","Space Dive uses your own ChatGPT account or Claude API key to plan each task. You only do this once.","Continue",()->open(new Intent(this,ScreenSettings.class)));return;
        }
        if(!Ear.allowed(this)){
            step(3,"Allow the microphone","Space Dive listens from when you start it until you stop it, lock your phone, or make no request for 30 minutes. You can mute it at any time.\n\nSpeech becomes text on your phone. That text, which can include people nearby, and the words on your screen during a task are sent to "+Planner.company(this)+".",
                "Continue",()->requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1));return;
        }
        if(!wanted){step(0,"Space Dive is ready","Tap Start and speak.","Start",()->{wanted=true;advance();});return;}
        done=true;
        HaloOverlay.fromPower=getIntent().getBooleanExtra(POWER,false);
        ChatLinkService.instance().skydive();
        finish();
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(Ear.allowed(this)){wanted=true;advance();return;}
        if(!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))
            step(3,"Microphone is off","Turn it on in Permissions, then Microphone.","Open app settings",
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
    @Override protected void onResume(){super.onResume();GuideActivity.leave();resumed=true;advance();}
    @Override protected void onPause(){resumed=false;super.onPause();}
}
