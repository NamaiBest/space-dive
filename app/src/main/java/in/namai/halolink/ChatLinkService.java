// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.*;
import android.view.accessibility.AccessibilityEvent;
import java.io.FileDescriptor;
import java.io.PrintWriter;

/**
 * Lets Skydive see and use the app in front, only while a task the person started is running.
 * Between tasks it receives nothing from other apps. The class name is from an older version and
 * stays, because Android ties the person's accessibility choice to it.
 */
public final class ChatLinkService extends AccessibilityService {
    private static ChatLinkService current;
    private static final String PREF="chat-link";
    final ScreenEngine screen=new ScreenEngine(this);
    private boolean paused,listening;
    private final java.util.Set<String> homes=new java.util.HashSet<>();

    static ChatLinkService instance(){return current;}
    static boolean available(){return current!=null;}
    static boolean enabled(){return current!=null&&!current.paused;}
    static void pauseLink(boolean value){
        if(current==null)return;
        current.paused=value;
        current.getSharedPreferences(PREF,MODE_PRIVATE).edit().putBoolean("paused",value).apply();
        current.reset();
    }
    private final BroadcastReceiver lock=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){reset();}};
    private void reset(){screen.cancel();ScreenEngine.forget();}

    /** While working, Android needs events from the app in front to keep Halo's view of it current. Otherwise no app sends any.
     * The event list itself never changes: browsers use it to decide how much of a page to describe. */
    void watch(boolean working){
        AccessibilityServiceInfo i=getServiceInfo();
        if(i==null)return;
        if(working)homes();
        i.packageNames=working?null:new String[]{getPackageName()};
        try{setServiceInfo(i);}catch(RuntimeException ignored){}
    }
    /** Every launcher, not only the one in use: the app switcher stays with the maker's own. Settings also answers here, for the moment before one is ready. */
    private void homes(){
        homes.clear();
        for(ResolveInfo r:getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY))
            if(r.activityInfo!=null&&!r.activityInfo.packageName.equals("com.android.settings"))homes.add(r.activityInfo.packageName);
    }
    /** The home screen, the notification shade and Halo itself are never read. */
    boolean outside(String pkg){return homes.contains(pkg)||pkg.equals(getPackageName())||pkg.equals("com.android.systemui");}

    @Override protected void onServiceConnected(){
        super.onServiceConnected();
        paused=getSharedPreferences(PREF,MODE_PRIVATE).getBoolean("paused",false);
        homes();current=this;watch(false);
        if(!listening){registerReceiver(lock,new IntentFilter(Intent.ACTION_SCREEN_OFF));listening=true;}
    }
    private void unlink(){
        if(current==this)current=null;
        if(listening){listening=false;try{unregisterReceiver(lock);}catch(RuntimeException ignored){}}
        reset();
    }
    @Override public void onDestroy(){unlink();super.onDestroy();}
    @Override public boolean onUnbind(Intent i){unlink();return super.onUnbind(i);}
    @Override public void onInterrupt(){screen.cancel();}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){}

    boolean allowed(){
        return enabled()&&getSystemService(PowerManager.class).isInteractive()&&!getSystemService(KeyguardManager.class).isKeyguardLocked();
    }
    /** The only way in: the person tapped Skydive in Halo, its shortcut or its tile. */
    boolean skydive(){
        if(!allowed())return false;
        screen.skydive();return true;
    }

    /** adb shell dumpsys activity service: states and counters only, never words. */
    @Override protected void dump(FileDescriptor fd,PrintWriter out,String[] args){
        out.println("Halo status");
        out.println("paused="+paused+" allowed="+allowed()+" phase="+screen.phase);
        out.println("microphone="+Ear.allowed(this)+" speech="+Ear.available(this)+" lastSpeechError="+Ear.lastError+" planner="+Planner.name(this)+" connected="+Planner.ready(this)+" chatgpt="+PlanAuth.connected(this)+" claude="+Claude.connected(this));
        out.println("heard="+screen.heard+" tasks="+screen.tasks+" steps="+screen.steps);
        out.println("screen="+HaloOverlay.shape);
    }
}
