// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** Requests handled on the phone without a planner. */
public class RouteTest {
    static int count;
    static void local(String said,String want){
        count++;PhoneAction a=Route.local(said);String got=a==null?null:a.kind+(a.value==null||a.value.isEmpty()?"":" "+a.value);
        if(want==null?got!=null:got==null||!got.startsWith(want))throw new AssertionError(said+" -> "+got);
    }
    static void dismiss(String said,boolean want){count++;if(Route.dismiss(said)!=want)throw new AssertionError("dismiss "+said);}
    static void yes(boolean b,String why){count++;if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        local("set a timer for 5 minutes","TIMER 5");local("Set a five minute timer","TIMER 5");local("set a timer for forty five minutes","TIMER 45");local("start a 10 minute timer","TIMER 10");
        for(String s:new String[]{"open clock","set a timer for 5 minutes and then open Maps","tell me how timers work","fill in the form","order a pizza for ten people","call mom"})local(s,null);
        for(String s:new String[]{"never mind","Nevermind.","cancel","stop","Stop it","forget it","no thanks","nothing","that's all","cancel please","thanks","okay thank you","I'm done"})dismiss(s,true);
        for(String s:new String[]{"stop the music","cancel my order","nothing phone reviews","no onions please order it","open Clock","thank you card ideas"})dismiss(s,false);
        for(String s:new String[]{"stop","Stop it.","please stop","cancel that","no wait, stop","never mind","okay stop now","Space Dive, stop"})yes(Route.halt(s),"halt "+s);
        for(String s:new String[]{"stop the music","cancel my order","no","thanks","stop at the second result","nothing"})yes(!Route.halt(s),"not halt "+s);
        for(String s:new String[]{"yes","go ahead","yes please","okay send it","sure, do it","looks good"})yes(Route.consent(s),"consent "+s);
        for(String s:new String[]{"yes but change the city","send it to Asha","ok and add my name"})yes(!Route.consent(s),"not consent "+s);
        for(String s:new String[]{"open Gmail","hey can you find a cafe","what's my battery level","how much storage is left","Space Dive, go back","reply to him"})yes(Route.wanted(s),"wanted "+s);
        for(String s:new String[]{"did you see the match","I told her yesterday","that was so funny","he opened the door","yeah we should go"})yes(!Route.wanted(s),"not wanted "+s);
        System.out.println(count+" local request checks passed");
    }
}
