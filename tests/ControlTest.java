// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** Phone commands: what is understood without a planner, and what a planner may propose. */
public class ControlTest {
    static int count;
    static void heard(String said,String want){count++;String got=Control.heard(said);if(want==null?got!=null:!want.equals(got))throw new AssertionError(said+" -> "+got);}
    static void valid(String s,String want){count++;String got=Control.valid(s);if(want==null?got!=null:!want.equals(got))throw new AssertionError(s+" => "+got);}
    public static void main(String[] a){
        heard("turn on the flashlight","flashlight on");heard("Hey, can you please turn the torch off?","flashlight off");heard("Torch on.","flashlight on");heard("switch on my flash light please","flashlight on");
        heard("volume up","volume up");heard("turn down the music","volume down");heard("Turn the volume up","volume up");heard("set the volume to 40%","volume 40");heard("set volume to 100 percent","volume 100");heard("make it louder","volume up");
        heard("mute the sound","volume mute");heard("turn off the sound","volume mute");heard("turn the sound off","volume mute");heard("unmute the phone",null);heard("put my phone on vibrate","ringer vibrate");
        heard("pause the music","media pause");heard("stop the song","media pause");heard("next song","media next");heard("skip this track","media next");heard("play the previous song","media previous");heard("resume the podcast","media play");
        heard("go home","home");heard("go to the home screen","home");heard("go back","back");heard("show recent apps","recents");heard("open my notifications","notifications");heard("check notifications","notifications");heard("open quick settings","quick settings");
        heard("take a screenshot","screenshot");heard("lock my phone","lock");heard("open Wi-Fi settings","settings wifi");heard("go to the bluetooth settings","settings bluetooth");
        for(String s:new String[]{"open linkedin","play the next song by Arijit Singh","turn on the bedroom light","turn on bluetooth","set the volume to 400","take a screenshot and send it to mom","go home and order food","lock the front door","open notifications settings for LinkedIn","mute the family group","stop the timer","take me home by uber","turn the sound"})heard(s,null);
        heard("open the app switcher","recents");heard("switch to the previous app","previous app");heard("go back to the last app","previous app");heard("Leave split screen.","leave split");heard("exit split screen mode","leave split");
        heard("open Notes and Chrome side by side","split notes + chrome");heard("open the Clock app and the Calculator app in split screen","split clock + calculator");heard("put YouTube next to Notes in split screen","split youtube + notes");heard("split the screen between Maps and Uber","split maps + uber");
        heard("split screen with YouTube","split youtube");heard("open YouTube in split screen","split youtube");heard("open Notes beside this","split notes");
        for(String s:new String[]{"open notes and chrome","open the notes side","close the app","split the bill with Asha","open Notes and Chrome side by side and copy the address","make it full screen"})heard(s,null);
        valid("split Notes + Chrome","split notes + chrome");valid("split Disney+ + Notes","split disney+ + notes");valid("split",null);valid("split a + b + c",null);valid("split notes; rm",null);valid("Previous App","previous app");
        valid("Flashlight ON","flashlight on");valid("volume 40%","volume 40");valid("volume 101",null);valid("alarm 7:05","alarm 07:05");valid("alarm 07:30 Gym","alarm 07:30 gym");valid("alarm 25:00",null);valid("alarm 07:30 x;y",null);
        valid("dial +91 98765-43210","dial +919876543210");valid("dial mom",null);valid("settings display","settings display");valid("settings all","settings all");valid("settings developer options",null);valid("settings accessibility",null);valid("shut down",null);valid("",null);valid(null,null);
        valid("media play","media play");valid("ringer silent",null);valid("home","home");
        count+=3;if(!Control.spoken("dial 100","call 100")||Control.spoken("dial 9876543210","call mom")||!Control.spoken("volume up","x"))throw new AssertionError("spoken");
        count+=2;if(!Control.title("settings wifi").equals("Wifi settings")||!Control.title("flashlight on").equals("Flashlight on"))throw new AssertionError("title");
        System.out.println(count+" phone command checks passed");
    }
}
