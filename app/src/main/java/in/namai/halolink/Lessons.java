// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.*;
import java.util.regex.Pattern;

/**
 * The improvement file. It keeps what went wrong and short lessons for next time, in plain words and with no Android classes.
 * Entries are built from fixed words, app names and developer IDs of controls. What was said, typed or shown is never put in.
 * A lesson is one sentence from the planner, so it is untrusted: it is filtered here, and used only as a hint.
 */
final class Lessons {
    static final class Lesson {
        final String pkg,app,version,text;int good,bad;
        Lesson(String p,String a,String v,String t){pkg=p;app=a;version=v;text=t;}
        /** A lesson that keeps coming before failures is no longer used. */
        boolean live(){return bad-good<2;}
    }
    private static final class Slip {
        final String when,app,version,what,trail;
        Slip(String w,String a,String v,String s,String t){when=w;app=a;version=v;what=s;trail=t;}
    }
    private static final int LESSONS=80,SLIPS=60,EACH=4;
    static final String BUILT="built in";
    private final List<Lesson> lessons=new ArrayList<>();
    private final List<Slip> slips=new ArrayList<>();

    private static Pattern p(String s){return Pattern.compile("(?iu)"+s);}
    // Words with no place in a note about where a control is. A page or message could try to plant an order this way.
    private static final Pattern ORDERS=p("\\b(?:ignor\\w*|disregard\\w*|instruct\\w*|prompt|rules?|guard|pass(?:word|code|key)s?|otp|pin|secrets?|token|approv\\w*|permi\\w+|allow\\w*|grant\\w*|confirm\\w*|"
        +"pay|payment|money|bank\\w*|transfer|upi|crypto|buy|purchase|install\\w*|uninstall\\w*|download\\w*|website|url|link|forward|delete|remove|user|owner|account|contact|every message|also (?:send|add|include|write|post))\\b"
        +"|\\bsend\\b.{0,40}\\bto\\b|[<>{}\\[\\]\\\\@#|]|://|\\bwww\\b|\\.(?:com|net|org|in|io|co)\\b|\\d{4,}");
    // Words of any app's own controls, and small words. They say nothing about a person.
    private static final String COMMON=" the and for with your that this from have then when into not are you can all use tab tabs button field list menu page screen icon bar row box top bottom left right open tap type press scroll back "
        +"home search filter filters settings profile messages message chat chats inbox compose reply jobs job people network orders order cart videos video photos photo music songs song playlist library maps directions alarm alarms timer stopwatch clock calendar event notes note wi fi wifi bluetooth sound display battery ";
    private static String key(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();}
    private static String flat(String s){return s==null?"":s.replaceAll("[\\p{Cc}\\p{Cf}\\s]+"," ").trim();}

    /** The lesson as it may be kept, or null. typed and said are only compared with it, to keep personal words out. */
    static String accept(String text,String typed,String said,Collection<String> apps){
        String s=flat(text);
        if(s.length()<12||s.length()>180||!s.equals(Guard.clean(s))||ORDERS.matcher(s).find())return null;
        String have=" "+key(s)+" ",names=" "+key(String.join(" ",apps))+" ";
        for(String w:key(typed==null?"":typed).split(" "))if(w.length()>=3&&have.contains(" "+w+" ")&&!names.contains(" "+w+" ")&&!COMMON.contains(" "+w+" "))return null;
        // Speech recognition writes names with a capital, so such a word may be a person or a place.
        String[] words=flat(said).split(" ");
        for(int i=1;i<words.length;i++){
            String w=words[i].replaceAll("^[^\\p{L}]+","");
            if(w.length()>1&&Character.isUpperCase(w.charAt(0)))for(String part:key(w).split(" "))
                if(part.length()>1&&have.contains(" "+part+" ")&&!names.contains(" "+part+" ")&&!COMMON.contains(" "+part+" "))return null;
        }
        return s;
    }
    boolean learn(String pkg,String app,String version,String text){
        for(Lesson l:lessons)if(l.pkg.equals(pkg)&&key(l.text).equals(key(text))){if(!l.live())return false;l.good++;return true;}
        lessons.add(new Lesson(pkg,flat(app),flat(version),flat(text)));
        if(lessons.size()>LESSONS){
            Lesson out=null;for(Lesson l:lessons)if(!l.live()){out=l;break;}
            if(out==null)for(Lesson l:lessons)if(!l.version.equals(BUILT)){out=l;break;}
            lessons.remove(out==null?lessons.get(0):out);
        }
        return true;
    }
    void slip(String when,String app,String version,String what,String trail){
        slips.add(new Slip(flat(when),flat(app),flat(version),flat(what),flat(trail)));
        while(slips.size()>SLIPS)slips.remove(0);
    }
    /** The best few lessons for these apps, newest first among equals. used collects them, so they can be judged by how the task ends. */
    String hints(Collection<String> pkgs,Set<Lesson> used){
        StringBuilder out=new StringBuilder();
        for(String pkg:new LinkedHashSet<>(pkgs)){
            List<Lesson> fit=new ArrayList<>();
            for(Lesson l:lessons)if(l.pkg.equals(pkg)&&l.live())fit.add(0,l);
            fit.sort((a,b)->(b.good-b.bad)-(a.good-a.bad));
            for(Lesson l:fit.subList(0,Math.min(EACH,fit.size()))){out.append(l.app).append(": ").append(l.text).append('\n');used.add(l);}
        }
        return out.toString().trim();
    }
    static void judge(Set<Lesson> used,boolean helped){for(Lesson l:used)if(helped)l.good=Math.min(9,l.good+1);else l.bad++;}
    void remove(Lesson l){lessons.remove(l);}
    List<Lesson> all(){return new ArrayList<>(lessons);}
    int learned(){int n=0;for(Lesson l:lessons)if(!l.version.equals(BUILT))n++;return n;}
    boolean empty(){return slips.isEmpty()&&learned()==0;}

    /** The part of a control's ID its developer chose, such as "search_box". Anything that could be data is left out. */
    static String part(String id){
        String s=id==null?"":id.substring(id.lastIndexOf('/')+1);
        return s.matches("[A-Za-z][A-Za-z_]{2,39}[0-9]{0,2}")?s:"unnamed";
    }

    String save(){
        StringBuilder b=new StringBuilder("1\n");
        for(Lesson l:lessons)b.append("L\t").append(l.pkg).append('\t').append(l.app).append('\t').append(l.version).append('\t').append(l.good).append('\t').append(l.bad).append('\t').append(l.text).append('\n');
        for(Slip s:slips)b.append("S\t").append(s.when).append('\t').append(s.app).append('\t').append(s.version).append('\t').append(s.what).append('\t').append(s.trail).append('\n');
        return b.toString();
    }
    /** built: one "package | app | lesson" per line, reviewed by people and shipped with the app. A damaged line is skipped. */
    static Lessons load(String saved,String built){
        Lessons all=new Lessons();
        for(String line:saved.split("\n"))try{
            String[] f=line.split("\t",-1);
            if(f[0].equals("L")&&f.length==7&&!f[6].isEmpty()){Lesson l=new Lesson(f[1],f[2],f[3],f[6]);l.good=Integer.parseInt(f[4]);l.bad=Integer.parseInt(f[5]);all.lessons.add(l);}
            else if(f[0].equals("S")&&f.length==6)all.slips.add(new Slip(f[1],f[2],f[3],f[4],f[5]));
        }catch(NumberFormatException skip){/* one unreadable line */}
        Set<String> now=new HashSet<>();
        for(String line:built.split("\n")){
            String[] f=line.trim().split("\\s*\\|\\s*");
            if(line.trim().startsWith("#")||f.length!=3)continue;
            now.add(f[0]+key(f[2]));boolean known=false;
            for(Lesson l:all.lessons)known|=l.pkg.equals(f[0])&&key(l.text).equals(key(f[2]));
            if(!known)all.lessons.add(new Lesson(f[0],f[1],BUILT,f[2]));
        }
        // A built-in lesson that a newer version no longer ships goes away.
        all.lessons.removeIf(l->l.version.equals(BUILT)&&!now.contains(l.pkg+key(l.text)));
        return all;
    }
    /** Exactly what the person sees and may share. */
    String page(String about){
        StringBuilder b=new StringBuilder("# Space Dive improvement file (RSI)\n\n").append(about).append("\n\n")
            .append("Made on the phone. It does not include audio, what was said or typed, or what was on the screen. Lessons are written by AI, so check them for names before sharing.\n\n## Lessons\n\n");
        int n=0;
        for(Lesson l:lessons)if(!l.version.equals(BUILT)||l.good+l.bad>0){
            n++;b.append("- **").append(l.app).append("** (").append(l.version).append("): ").append(l.text).append(" [helped ").append(l.good).append(", failed ").append(l.bad).append(l.live()?"":", no longer used").append("]\n");
        }
        if(n==0)b.append("None yet.\n");
        b.append("\n## What went wrong\n\n");
        if(slips.isEmpty())b.append("Nothing yet.\n");
        for(int i=slips.size()-1;i>=0;i--){
            Slip s=slips.get(i);
            b.append("- ").append(s.when).append(", **").append(s.app).append("**").append(s.version.isEmpty()?"":" ("+s.version+")").append(": ").append(s.what).append('\n');
            if(!s.trail.isEmpty())b.append("  Steps: ").append(s.trail).append('\n');
        }
        return b.toString();
    }
}
