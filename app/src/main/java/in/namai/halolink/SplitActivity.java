// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** A blank step on the way to two apps side by side. Android splits the screen only for a request from an activity, not from a
 * service. This one opens the second app beside itself, then the first app in its own half, and is gone. Not open to other apps. */
public final class SplitActivity extends Activity {
    private static final String FIRST="first",SECOND="second";
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean begun;
    /** Cleared by the stop button, so nothing opens after it. */
    private static boolean wanted;
    static void stop(){wanted=false;}
    /** first and second are installed apps that Space Dive already checked. */
    static boolean open(Context c,PhoneCatalog first,PhoneCatalog second){
        try{
            c.startActivity(new Intent(c,SplitActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(FIRST,first.component).putExtra(SECOND,second.component));
            wanted=true;
            return true;
        }catch(RuntimeException unavailable){return false;}
    }
    @Override protected void onResume(){
        super.onResume();
        if(begun)return;
        begun=true;
        main.postDelayed(()->go(SECOND,Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT),150);
        // If the phone did not split, the first app simply opens on the whole screen.
        main.postDelayed(()->go(FIRST,0),1100);
        main.postDelayed(this::finishAndRemoveTask,2000);
    }
    private void go(String which,int flags){
        android.content.ComponentName app=getIntent().getParcelableExtra(which);
        if(app==null||!wanted){finishAndRemoveTask();return;}
        try{startActivity(Intent.makeMainActivity(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|flags));}catch(RuntimeException unavailable){finishAndRemoveTask();}
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putBoolean("begun",begun);}
    @Override protected void onCreate(Bundle saved){super.onCreate(saved);begun=saved!=null&&saved.getBoolean("begun");}
    @Override protected void onDestroy(){main.removeCallbacksAndMessages(null);super.onDestroy();}
}
