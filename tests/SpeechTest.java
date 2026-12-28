// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** Words that are still being spoken. */
public class SpeechTest {
    static int count;
    static void is(Object got,Object want,String why){count++;if(!java.util.Objects.equals(got,want))throw new AssertionError(why+": wanted "+want+", got "+got);}
    public static void main(String[] a){
        is(Speech.language("en-US,en-IN","IN"),"en-IN","The English of the SIM's country");
        is(Speech.language("en-US","IN"),"en-US","Only if the phone lists it");
        is(Speech.language("hi-IN,en-IN","IN"),"hi-IN","The first language stays");
        is(Speech.language("en-GB,hi-IN","IN"),"en-GB","Another language is not taken");
        is(Speech.language("en-US,en-IN",""),"en-US","No SIM");
        is(Speech.after("","  open   Uber "),"open Uber","Nothing used yet");
        is(Speech.after(Speech.plain("open linked in"),"Open LinkedIn and find jobs"),"and find jobs","Joined words");
        is(Speech.after(Speech.plain("open LinkedIn"),"open linked in"),"","Split words");
        is(Speech.after(Speech.plain("turn it on"),"Turn it on."),"","Punctuation");
        is(Speech.after(Speech.plain("वाई-फाई खोलो"),"वाई-फाई खोलो और बंद करो"),"और बंद करो","Hindi");
        for(String[] s:new String[][]{{"open LinkedIn and look for design jobs","open clock"},{"open LinkedIn and look for design jobs","play some jazz on Spotify tonight please"},{"find a table for two","open the calculator"},{"open Uber","turn the volume up"}})is(Speech.fresh(Speech.plain(s[0]),s[1]),true,"Started again: "+s[1]);
        for(String[] s:new String[][]{{"open linked in and","open LinkedIn and look for jobs"},{"find a table at 7 pm","Find a table at 7:00 p.m."},{"find a table at 7 pm","find a table at seven"},{"fine a table for too","Find a table for two tonight"},{"open Uber","open Uber"},{"open Uber and","open Uber"}})is(Speech.fresh(Speech.plain(s[0]),s[1]),false,"The same words: "+s[1]);
        is(Speech.head("turn on the flashlight and open Spotify"),"turn on the flashlight and","A finished command, then another");
        is(Speech.bare("turn on the flashlight and"),"turn on the flashlight","Without the and");is(Speech.bare("volume up, and then"),"volume up","Without and then");
        is(Speech.head("set a timer for 5 minutes and then open Maps"),"set a timer for 5 minutes and then","Timer first");
        for(String s:new String[]{"open Uber and book a ride","turn on the flashlight","turn on the flashlight and","turn on the flashlight and my friend laughed","search for salt and turn on the light","take a screenshot and send it to Asha","go back and open the second one","volume up please"})is(Speech.head(s),null,"One request: "+s);
        is(Speech.opening("hey can you open the Uber app and"),"Uber app and","Opening");is(Speech.opening("I opened Uber"),null,"Not opening");
        for(String s:new String[]{"and","then","to","app","please","for"})is(Speech.follows(s),true,"Follows an app name: "+s);for(String s:new String[]{"eats","of","website","Lite"})is(Speech.follows(s),false,"Part of something else: "+s);
        is(Speech.whole("open Uber and"),"open Uber","Dangling and");is(Speech.whole("open Uber, and then"),"open Uber","Dangling and then");is(Speech.whole("and"),"","Only and");is(Speech.whole("find rock and roll"),"find rock and roll","An and inside");is(Speech.whole("play Then"),"play","Accepted loss");
        is(Speech.pause("stop")<=300,true,"Stop is quick");is(Speech.pause("turn on the flashlight")<=500,true,"A complete command is quick");is(Speech.pause("send a message to")>=2000,true,"A dangling word waits");is(Speech.pause("find a table for two tonight"),1000L,"Anything else");
        // Said during a task.
        for(String s:new String[]{"open Spotify","then turn the volume up","and then open the settings","after that check the weather","also find a cafe","play some jazz","set a timer for 5 minutes","text Asha I am late","what's the time"})is(Route.later(s),true,"Afterwards: "+s);
        for(String s:new String[]{"to the airport","make it cheaper","no open the other one","actually search for shoes","under fifty dollars","scroll down","the second one","send it to Asha instead","change it to Friday","wait","type hello"})is(Route.later(s),false,"Part of the task: "+s);
        for(String s:new String[]{"stop","stop listening","that's all","that's all, thanks","never mind","goodbye","okay I'm done"})is(Route.end(s),true,"Ends listening: "+s);
        for(String s:new String[]{"thanks","no","okay","stop the music","nothing","cancel my order"})is(Route.end(s),false,"Does not end listening: "+s);
        System.out.println(count+" mid-sentence checks passed");
    }
}
