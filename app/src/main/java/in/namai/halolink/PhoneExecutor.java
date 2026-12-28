// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.app.Activity;
import android.content.Context;
import android.app.KeyguardManager;
import android.content.Intent;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;

/** Fixed Android intents for the few requests that need no planner. */
final class PhoneExecutor {
    static final String CHAT="com.openai.chatgpt";
    private static String[] packages(String name) {
        switch(name) {
            case "UBER":return new String[]{"com.ubercab"};
            case "CALCULATOR":return new String[]{"com.sec.android.app.popupcalculator","com.google.android.calculator"};
            case "CAMERA":return new String[]{"com.sec.android.app.camera","com.google.android.GoogleCamera"};
            case "CLOCK":return new String[]{"com.sec.android.app.clockpackage","com.google.android.deskclock"};
            case "CALENDAR":return new String[]{"com.samsung.android.calendar","com.google.android.calendar"};
            case "MAPS":return new String[]{"com.google.android.apps.maps"};
            case "YOUTUBE":return new String[]{"com.google.android.youtube"};
            case "WHATSAPP":return new String[]{"com.whatsapp"};
            case "LINKEDIN":return new String[]{"com.linkedin.android"};
            case "INSTAGRAM":return new String[]{"com.instagram.android"};
            case "CHATGPT":return new String[]{CHAT};
            case "GALLERY":return new String[]{"com.sec.android.gallery3d","com.google.android.apps.photos"};
            case "GMAIL":return new String[]{"com.google.android.gm"};
            case "SPOTIFY":return new String[]{"com.spotify.music"};
            default:return new String[0];
        }
    }
    static String name(String app) {
        switch(app) {
            case "YOUTUBE":return "YouTube";
            case "CHATGPT":return "ChatGPT";
            case "LINKEDIN":return "LinkedIn";
            case "WHATSAPP":return "WhatsApp";
            case "GMAIL":return "Gmail";
            default:return app.substring(0,1)+app.substring(1).toLowerCase(java.util.Locale.ROOT);
        }
    }
    static String title(PhoneAction a) {
        switch(a.kind) {
            case "OPEN":return "Open "+name(a.value);
            case "UBER":return "Prepare Uber ride";
            case "PHOTO":return "Photo for "+a.value;
            case "TIMER":return "Set a "+a.value+" minute timer";
            default:return name(a.kind);
        }
    }
    static boolean open(Context activity,String key) {
        for(String pkg:packages(key)) {
            Intent target=activity.getPackageManager().getLaunchIntentForPackage(pkg);
            if(target!=null && target.getComponent()!=null && pkg.equals(target.getComponent().getPackageName())) {
                try {activity.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}catch(RuntimeException ignored){}
            }
        }
        toast(activity, name(key)+" is unavailable in this profile.");
        return false;
    }
    static void toast(Context a,String s){ Toast.makeText(a,s,Toast.LENGTH_LONG).show(); }
    static void photo(Context activity,PhoneAction action){
        if(activity.getSystemService(KeyguardManager.class).isKeyguardLocked())return;
        activity.startActivity(new Intent(activity,PhotoActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("name",action.value));
    }
    private static final String[][] PAGES={{"wifi",Settings.ACTION_WIFI_SETTINGS},{"bluetooth",Settings.ACTION_BLUETOOTH_SETTINGS},{"mobile network",Settings.ACTION_NETWORK_OPERATOR_SETTINGS},{"airplane mode",Settings.ACTION_AIRPLANE_MODE_SETTINGS},
        {"display",Settings.ACTION_DISPLAY_SETTINGS},{"sound",Settings.ACTION_SOUND_SETTINGS},{"battery",Intent.ACTION_POWER_USAGE_SUMMARY},{"location",Settings.ACTION_LOCATION_SOURCE_SETTINGS},{"storage",Settings.ACTION_INTERNAL_STORAGE_SETTINGS},
        {"apps",Settings.ACTION_APPLICATION_SETTINGS},{"notifications","android.settings.ALL_APPS_NOTIFICATION_SETTINGS"},{"date and time",Settings.ACTION_DATE_SETTINGS},{"language",Settings.ACTION_LOCALE_SETTINGS},{"keyboard",Settings.ACTION_INPUT_METHOD_SETTINGS},
        {"nfc",Settings.ACTION_NFC_SETTINGS},{"about phone",Settings.ACTION_DEVICE_INFO_SETTINGS},{"do not disturb","android.settings.ZEN_MODE_SETTINGS"},{"all",Settings.ACTION_SETTINGS}};
    /** Runs a checked Control command that needs no accessibility action. Returns what happened, read back where Android allows it, or null. */
    static String control(Context c,String command){
        String[] w=command.split(" ",2);
        try{
            AudioManager sound=c.getSystemService(AudioManager.class);
            switch(w[0]){
                case "flashlight":{
                    CameraManager cams=c.getSystemService(CameraManager.class);
                    for(String id:cams.getCameraIdList()){
                        CameraCharacteristics k=cams.getCameraCharacteristics(id);
                        if(!Boolean.TRUE.equals(k.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))||!Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(k.get(CameraCharacteristics.LENS_FACING)))continue;
                        cams.setTorchMode(id,w[1].equals("on"));return "Flashlight "+w[1]+".";
                    }
                    return null;
                }
                case "volume":{
                    int s=AudioManager.STREAM_MUSIC,max=sound.getStreamMaxVolume(s),was=sound.getStreamVolume(s),step=Math.max(1,Math.round(max/8f));
                    int want=w[1].equals("up")?Math.min(max,was+step):w[1].equals("down")?Math.max(0,was-step):w[1].endsWith("mute")?was:Math.round(max*Integer.parseInt(w[1])/100f);
                    if(w[1].endsWith("mute"))sound.adjustStreamVolume(s,w[1].equals("mute")?AudioManager.ADJUST_MUTE:AudioManager.ADJUST_UNMUTE,AudioManager.FLAG_SHOW_UI);
                    else sound.setStreamVolume(s,want,AudioManager.FLAG_SHOW_UI);
                    // From Android 17 a change from the background can be ignored without an error.
                    if(w[1].endsWith("mute")?sound.isStreamMute(s)!=w[1].equals("mute"):want!=was&&sound.getStreamVolume(s)==was)return null;
                    return sound.isStreamMute(s)?"Media sound is muted.":"Media volume is "+Math.round(sound.getStreamVolume(s)*100f/max)+"%.";
                }
                case "ringer":
                    sound.setRingerMode(w[1].equals("vibrate")?AudioManager.RINGER_MODE_VIBRATE:AudioManager.RINGER_MODE_NORMAL);
                    if((sound.getRingerMode()==AudioManager.RINGER_MODE_VIBRATE)!=w[1].equals("vibrate"))return null;
                    return sound.getRingerMode()==AudioManager.RINGER_MODE_VIBRATE?"The phone is on vibrate.":sound.getRingerMode()==AudioManager.RINGER_MODE_NORMAL?"The ringer is on.":"The phone is silent.";
                case "media":{
                    if(w[1].equals("pause")&&!sound.isMusicActive())return "Nothing is playing.";
                    int key=w[1].equals("play")?KeyEvent.KEYCODE_MEDIA_PLAY:w[1].equals("pause")?KeyEvent.KEYCODE_MEDIA_PAUSE:w[1].equals("next")?KeyEvent.KEYCODE_MEDIA_NEXT:KeyEvent.KEYCODE_MEDIA_PREVIOUS;
                    sound.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));sound.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));
                    return "Pressed "+w[1]+" for the media player.";
                }
                case "alarm":{
                    Intent i=new Intent(AlarmClock.ACTION_SET_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(AlarmClock.EXTRA_HOUR,Integer.parseInt(w[1].substring(0,2)))
                        .putExtra(AlarmClock.EXTRA_MINUTES,Integer.parseInt(w[1].substring(3,5))).putExtra(AlarmClock.EXTRA_SKIP_UI,true);
                    if(w[1].length()>6)i.putExtra(AlarmClock.EXTRA_MESSAGE,w[1].substring(6));
                    c.startActivity(i);return "Asked the clock app for an alarm at "+w[1].substring(0,5)+".";
                }
                case "dial":
                    c.startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",w[1],null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return "The number is in the dialler. Press call yourself.";
                case "settings":
                    for(String[] p:PAGES)if(p[0].equals(w[1])){c.startActivity(new Intent(p[1]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return "Opened "+(w[1].equals("all")?"Settings":"the "+w[1]+" settings")+".";}
                    return null;
                default:return null;
            }
        }catch(RuntimeException|CameraAccessException refused){return null;}
    }
    static boolean run(Context activity, PhoneAction action) {
        if (activity.getSystemService(KeyguardManager.class).isKeyguardLocked()) return false;
        try {
            switch(action.kind) {
                case "OPEN": return open(activity,action.value);
                case "PHOTO":photo(activity,action);return true;
                case "UBER":
                    Uri ride=Uri.parse("uber://riderequest").buildUpon()
                        .appendQueryParameter("action","setPickup").appendQueryParameter("pickup","my_location")
                        .appendQueryParameter("dropoff[formatted_address]",action.value)
                        .appendQueryParameter("dropoff[nickname]",action.value).build();
                    activity.startActivity(new Intent(Intent.ACTION_VIEW,ride).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .setPackage("com.ubercab"));return true;
                case "TIMER":
                    activity.startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            .putExtra(AlarmClock.EXTRA_LENGTH,Integer.parseInt(action.value)*60)
                            .putExtra(AlarmClock.EXTRA_SKIP_UI,false));return true;
                default:return false;
            }
        } catch(RuntimeException e) {toast(activity,"This app or action is unavailable. No fallback was opened.");return false;}
    }
}
