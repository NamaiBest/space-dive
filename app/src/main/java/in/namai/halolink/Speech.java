// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Works with words while they are still being spoken. The recognizer keeps sending the whole sentence so far and
 * corrects earlier words as it goes, so everything here compares letters and never counts words. Text rules only.
 */
final class Speech {
    private Speech(){}
    /**
     * The language to listen for: the phone's first one, or the same language as spoken in the SIM's country if the phone
     * lists that too. US English comes first on many phones in India, but its model mishears Indian names and accents.
     * tags: the phone's languages in order, such as "en-US,en-IN".
     */
    static String language(String tags,String country){
        String[] all=tags.split(",");String first=all[0],spoken=first.split("-")[0];
        for(String t:all)if(t.split("-")[0].equals(spoken)&&t.toUpperCase(Locale.ROOT).endsWith("-"+country.toUpperCase(Locale.ROOT)))return t;
        return first;
    }
    /** Letters and digits only, so "linked in" is "LinkedIn". */
    static String plain(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+","");}
    /** Some recognizers start again from nothing after a pause without saying so. Then the text no longer begins with the part acted on. */
    static boolean fresh(String used,String text){
        String now=plain(text);int n=used.length();
        if(n==0||now.isEmpty()||now.startsWith(used)||used.startsWith(now))return false;
        if(now.length()<n*.6)return true;
        // Corrected words stay mostly the same. Count the letters that would have to change.
        String head=now.substring(0,Math.min(n,now.length()));int[] row=new int[head.length()+1];
        for(int j=0;j<row.length;j++)row[j]=j;
        for(int i=1;i<=n;i++){
            int corner=row[0];row[0]=i;
            for(int j=1;j<row.length;j++){int up=row[j];row[j]=Math.min(Math.min(up,row[j-1])+1,corner+(used.charAt(i-1)==head.charAt(j-1)?0:1));corner=up;}
        }
        return row[row.length-1]>n*.55;
    }
    /** What comes after the part that was already acted on. */
    static String after(String used,String text){
        text=text.replaceAll("\\s+"," ").trim();
        if(used.isEmpty())return text;
        int gone=0;
        String[] words=text.split(" ");
        for(int i=0;i<words.length;i++){
            if(gone>=used.length()){
                StringBuilder b=new StringBuilder();
                for(int j=i;j<words.length;j++)b.append(j==i?"":" ").append(words[j]);
                return b.toString();
            }
            gone+=plain(words[i]).length();
        }
        return "";
    }
    private static final Pattern JOIN=Pattern.compile("(?iu)(?:,|[.;])? (?:and then |then |and |after that )?");
    /**
     * A command the phone can do alone, at the start of a longer sentence: "turn on the flashlight" in
     * "turn on the flashlight and open Spotify". Null unless what follows is clearly another request.
     */
    static String head(String text){
        Matcher m=JOIN.matcher(text);
        while(m.find()){
            if(m.group().equals(" "))continue;
            String first=text.substring(0,m.start()),rest=text.substring(m.end());
            if(!alone(first)||!Route.wanted(rest))continue;
            return text.substring(0,m.end()).trim();
        }
        return null;
    }
    /** The same without the "and then" at its end. */
    static String bare(String head){return head.replaceAll("(?iu)(?:[,.;]| (?:and|then|after that))+$","").trim();}
    /** The guesses after the first that differ in more than capitals, spaces and punctuation. Four at most. */
    static java.util.List<String> others(java.util.List<String> all){
        java.util.List<String> out=new java.util.ArrayList<>();java.util.Set<String> seen=new java.util.HashSet<>();
        for(String s:all){
            if(s==null||s.trim().isEmpty())continue;
            boolean first=seen.isEmpty();
            if(seen.add(s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+",""))&&!first&&out.size()<4)out.add(s.trim());
        }
        return out;
    }
    /** Words said so far, without an "and" that nothing followed. */
    static String whole(String s){return s.replaceAll("(?iu)(?:(?:^|[ ,]+)(?:and|then|after that))+[.,]?$","").trim();}
    private static boolean alone(String s){
        String c=Control.heard(s);
        // A photo, a screenshot or two apps side by side are often what the next words are about.
        if(c!=null)return !c.matches("screenshot|lock|home|back|recents|previous app|leave split|split .*");
        PhoneAction a=Route.local(s);
        return a!=null&&"TIMER".equals(a.kind);
    }
    private static final Pattern HANGING=Pattern.compile("(?iu)(?:^|.* )(?:and|then|to|for|the|a|an|with|in|on|at|of|my|your|from|by|or|but|saying|that|if|about|is|are|please|can you|could you|i want|um+|uh+|it's|called|named)$");
    /** How long the words must stay the same before they are taken as finished, in milliseconds. */
    static long pause(String text){
        String s=text.trim();
        if(Route.halt(s))return 300;
        if(HANGING.matcher(s).matches())return 2600;
        if(Control.heard(s)!=null||Route.dismiss(s))return 500;
        String open=opening(s);
        if(Route.local(s)!=null||open!=null&&open.split(" ").length<4)return 800;
        return 1000;
    }
    private static final Pattern OPEN=Pattern.compile("(?iu)"+Control.LEAD+"(?:launch|open(?: up)?|start|bring up|pull up|go to|switch to|take me to) (?:the |my )?(\\S.*)");
    /** The words after "open", when that is how the sentence starts. */
    static String opening(String text){
        Matcher m=OPEN.matcher(text.replaceAll("\\s+"," ").trim());
        return m.matches()?m.group(1):null;
    }
    private static final Pattern NEXT=Pattern.compile("(?iu)^(?:app|and|then|to|for|please|now|quickly|after|so|i|can|could)$");
    /** Can this word follow a complete app name? "Open Photos of Asha" and "open Uber website" do not simply open an app. */
    static boolean follows(String word){return NEXT.matcher(word.replaceAll("[^\\p{L}]+$","")).matches();}
}
