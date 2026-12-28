// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.*;
import java.util.function.Consumer;

/**
 * Skydive: hear one request, then look at the screen, ask the planner, act, and look again until it is done.
 * The planner only proposes. This class finds the control again right before using it, and it alone
 * decides which presses need the person's tap. Main thread only, apart from the planner call.
 */
final class ScreenEngine {
    private static final int MAX_THINKS=60;
    private static final long TASK=600000,MEMORY=300000,PAUSE=450,FOLLOW=1800000,WARM=180000,AWAKE=300000;
    private final ChatLinkService service;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Ear ear=new Ear();
    private HaloOverlay overlay;
    private int epoch,thinks,still,refused,failures;
    private long deadline,spoke,open,warm;
    /** Heard while waiting after a result, with no tap. It may be someone talking in the room. */
    private boolean overheard;
    private String lastTitle="",lastBody;
    private boolean active;
    /** The control the person is asked about or has to use, and what to do with it. */
    private AccessibilityNodeInfo mark;
    private String markTag="";
    /** What the planner worked out so far in this task, in its own words. */
    private String memo="";
    /** hunt: what Halo last typed into a search field, and where. Some apps drop the field's name once it holds text. */
    private String goal,said,before,hunt="",app="none";
    private final StringBuilder history=new StringBuilder();
    private final Handler air=new Handler(Looper.getMainLooper());
    private int asides;
    /** A change heard during a task and not yet passed to the planner. */
    private String pending;
    private final Deque<HaloPlanner.Step> queue=new ArrayDeque<>();
    private final Map<String,Integer> opened=new HashMap<>(),seen=new HashMap<>();
    private ScreenFrame origin;
    private RideGoal ride;
    private boolean tapped;
    Thread inference;
    /** For the status dump: a fixed word, never what was said or shown. */
    String phase="idle";
    int heard,tasks,steps;
    private int began;

    // ---- What this task teaches. Fixed words, app names and developer IDs only, never what was said, typed or shown.
    private final StringBuilder trail=new StringBuilder(),typed=new StringBuilder();
    private final Map<String,String> visited=new LinkedHashMap<>();
    private final Set<Lessons.Lesson> hinted=new HashSet<>();
    /** Apps in which this task pressed or typed something. Only their lessons are judged by how it ends. */
    private final Set<String> worked=new HashSet<>();
    private String place="",fault="",lesson="",about="",hoped="";
    private int slips;
    private boolean redo;
    /** Banking, payment and password apps are never named in the file. */
    private static String alias(PhoneCatalog a){return Guard.closed(a.pkg+" "+a.name)?"a private app":a.name;}
    private void track(String step){if(trail.length()<900)trail.append(trail.length()==0?"":", ").append(step);}
    private void slipped(String step){slips++;track(step);}
    /** The task failed in a way worth learning from. A missing connection or an unanswered question is not. */
    private void fail(String why,String text){fault=why;finish("Stopped",text);}
    private void review(boolean done){
        String why=fault;fault="";
        if(!LessonBook.on(service)||place.isEmpty()&&why.isEmpty())return;
        hinted.removeIf(l->!worked.contains(l.pkg));
        Lessons book=LessonBook.get(service);boolean bad=!why.isEmpty(),kept=false;
        if(!hinted.isEmpty()&&(bad||done&&slips==0)){Lessons.judge(hinted,!bad);kept=true;}
        if(!lesson.isEmpty()&&(slips>0||redo||bad)){
            String pkg=place;for(Map.Entry<String,String> v:visited.entrySet())if(v.getValue().equalsIgnoreCase(about.trim()))pkg=v.getKey();
            // Any web page could write the words behind a lesson about a browser, so none is kept.
            String ok=pkg.isEmpty()||PhoneCatalog.browser(service,pkg)?null:Lessons.accept(lesson,typed.toString(),said,visited.values());
            if(ok!=null)kept|=book.learn(pkg,visited.get(pkg),LessonBook.version(service,pkg),ok);
        }
        if(bad||slips>=2){write(book,bad?why:"finished after "+slips+" wrong turns");kept=true;}
        if(kept)LessonBook.save(service);
    }
    private void write(Lessons book,String what){
        String app=visited.get(place);
        book.slip(new java.text.SimpleDateFormat("d MMM yyyy",Locale.ENGLISH).format(new Date()),app==null?"no app":app,app==null?"":LessonBook.version(service,place),what,trail.toString());
    }
    /** "That's wrong", said about the last result. */
    private void wrong(){
        Memory.wrong(service);
        if(!LessonBook.on(service)||trail.length()==0)return;
        Lessons book=LessonBook.get(service);Lessons.judge(hinted,false);write(book,"the user said the result was wrong");LessonBook.save(service);
    }

    private static String report;
    private static long recorded;
    static String recent(){return SystemClock.elapsedRealtime()-recorded<MEMORY?report:null;}
    static void forget(){report=null;}

    ScreenEngine(ChatLinkService s){service=s;}
    boolean active(){return active;}

    void cancel(){
        if(active&&steps>began&&trail.length()>0&&phase.matches("starting|thinking|acting|yours")){fault=phase.equals("yours")?"handed a step to the user, then stopped":"stopped before it was finished";review(false);}
        trail.setLength(0);typed.setLength(0);visited.clear();hinted.clear();worked.clear();place=fault=lesson=about="";slips=0;redo=false;
        epoch++;fold++;dives++;active=false;main.removeCallbacksAndMessages(null);air.removeCallbacksAndMessages(null);SplitActivity.stop();ear.stop();quote=barBody=pending=null;under="";
        used=rest=memo="";chained=muted=insist=hidden=false;ahead=null;line.clear();sore=lost=0;mark=null;
        if(inference!=null){inference.interrupt();inference=null;}
        if(overlay!=null){overlay.close();overlay=null;}
        service.watch(false);
        goal=said=before=null;hunt="";origin=null;ride=null;app="none";queue.clear();opened.clear();seen.clear();history.setLength(0);
        thinks=still=refused=failures=0;tapped=overheard=false;phase="idle";
    }
    /** Replace whatever was pending with a new phase. Older callbacks see a different epoch and stop. */
    private void enter(String name){
        epoch++;phase=name;main.removeCallbacksAndMessages(null);unmark();tune();
    }
    // ---- Where the person is needed, shown on the screen itself
    private void unmark(){mark=null;if(overlay!=null)overlay.point(null,"");}
    private void point(ScreenFrame.Item i,String tag){if(i!=null)point(i.node,tag);}
    private void point(AccessibilityNodeInfo n,String tag){
        if(n==null||overlay==null)return;
        mark=n;markTag=tag;follow();
    }
    /** The control may scroll, or the keyboard may push it up. Only its position is read. */
    private void follow(){
        AccessibilityNodeInfo n=mark;
        if(n==null||overlay==null)return;
        Rect at=null;
        if(n.refresh()&&n.isVisibleToUser()){
            String pkg=owner(n);boolean there=pkg.equals(owner(front()));
            if(!there)for(AccessibilityNodeInfo b:beside(front()))there|=pkg.equals(owner(b));
            if(there){at=new Rect();n.getBoundsInScreen(at);}
        }
        overlay.point(at,markTag);
        later(250,this::follow);
    }
    /** Android's own question. What it says is hidden from Space Dive, but not where it is. */
    private void frame(String tag){
        if(overlay==null)return;
        for(AccessibilityWindowInfo w:service.getWindows())if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&w.isFocused()){
            Rect at=new Rect(),all=new Rect();w.getBoundsInScreen(at);
            AccessibilityNodeInfo root=w.getRoot();
            if(root!=null&&root.getChildCount()==1&&root.getChild(0)!=null){root.getChild(0).getBoundsInScreen(all);if(!all.isEmpty())at=all;}
            overlay.point(at,tag);return;
        }
        overlay.point(null,"");
    }
    private int mode(){
        if(phase.equals("result")||phase.equals("listening")&&goal==null)return HaloOverlay.READY;
        return phase.matches("listening|asking|yours|waiting")?HaloOverlay.YOURS:HaloOverlay.WORK;
    }
    private void later(long delay,Runnable task){
        int mine=epoch;
        main.postDelayed(()->{
            if(!active||mine!=epoch)return;
            if(!service.allowed()){cancel();return;}
            if(goal!=null&&SystemClock.elapsedRealtime()>deadline&&!phase.equals("result")){fail("took more than ten minutes","This took more than ten minutes. Check your screen.");return;}
            try{task.run();}catch(RuntimeException e){fail("this screen could not be read","This screen couldn’t be read.");}
        },delay);
    }
    /** side: a few words beside the camera, or null to say whether Halo is listening. body: text below, only when the person has something to read. */
    private void show(boolean acting,String title,String side,String body,Runnable tap){
        int mine=epoch;
        barActing=acting;barTitle=title;barSide=side;barBody=body;barTap=()->{if(active&&mine==epoch&&tap!=null)tap.run();};
        draw();
    }
    private void draw(){
        if(!active||hidden)return;
        String said=quote,below=barBody==null?said:said==null?barBody:barBody+"\n"+said;
        try{
            if(overlay==null)overlay=new HaloOverlay(service);
            overlay.mode(mode());
            overlay.show(barActing,lit=awake(),barTitle,drawn=side(),below,muted,barTap,this::mute,this::cancel);
        }catch(RuntimeException noWindow){cancel();}
    }
    private String side(){
        // The microphone button already shows whether it listens, so waiting requests may take these words' place.
        if(barSide==null&&!line.isEmpty())return "+"+line.size()+" next";
        String s=barSide!=null?barSide:muted?"Muted":ear.open()?"Listening":lost!=0?"One moment":noisy()?"On hold":"Tap to talk";
        return line.isEmpty()?s:(s+"  +"+line.size()).trim();
    }
    /** A screen that turns off locks the phone and ends listening, so it stays on for a while after each request. */
    private boolean awake(){return barActing||phase.equals("asking")||idle()&&now()<open-FOLLOW+AWAKE;}
    private String drawn="";
    private boolean lit;
    private boolean barActing,hidden;
    private String barTitle="",barSide="",barBody,quote;
    private Runnable barTap;
    private int fold;
    /** The pill opens to show every word the person says, stays long enough to read, and closes again. */
    private void saying(String text){quote="“"+text.replaceAll("\\s+"," ").trim()+"”";draw();close(quote,2500,()->quote=null);}
    private void close(String text,long least,Runnable then){
        int mine=++fold;
        air.postDelayed(()->{if(active&&mine==fold){then.run();draw();}},Math.max(least,Math.min(9000,1500+55L*text.length())));
    }

    // ---- Listening

    /** Gets the first request, or the answer to a question. */
    private Consumer<String> answer;
    private String asked;
    private boolean muted;
    /** The person tapped to talk, so music or a video does not hold listening back. */
    private boolean insist;
    /** used: letters of this stretch of speech that were already acted on. rest: the words after that, still being said. */
    private String used="",rest="";
    private int breath;
    /** The words before these were a finished command, so these are the next one. */
    private boolean chained;
    private long sore;
    /** Since when listening has been failing, or 0. It is tried again and again before the person is asked for a tap. */
    private long lost;
    /** Opened while the person was still talking. */
    private PhoneCatalog ahead;
    /** Asked for during a task. Done one by one, in this order. */
    private final Deque<String> line=new ArrayDeque<>();

    private static long now(){return SystemClock.elapsedRealtime();}
    /** The person tapped Skydive. */
    void skydive(){
        cancel();
        if(!service.allowed())return;
        PhoneCatalog.warm(service);
        Tone.play(service);
        wake();listen();
    }
    private void wake(){active=true;air.postDelayed(this::beat,1000);}
    private void listen(){goal=null;insist=true;open=now()+FOLLOW;warm=now()+WARM;hear("Ready",null,this::run);}
    /** A call is on, or something has been playing since well after the last request. Space Dive would only hear that. */
    private boolean noisy(){
        AudioManager a=service.getSystemService(AudioManager.class);
        return a!=null&&(a.getMode()!=AudioManager.MODE_NORMAL||a.isMusicActive()&&now()>warm);
    }
    /** Something is playing, so words may come from it. Then only what is clearly a request counts. */
    private boolean playing(){
        AudioManager a=service.getSystemService(AudioManager.class);
        return !insist&&a!=null&&a.isMusicActive();
    }
    private void hear(String title,String body,Consumer<String> then){
        answer=then;asked=body;sore=lost=0;quote=null;
        barTitle=title;enter("listening");
        if(!phase.equals("listening"))return;
        show(true,title,null,body,this::finished);
        // The glow rests after a while. Listening does not.
        if(goal==null)later(WARM,()->show(false,title,null,body,this::finished));else later(300000,this::cancel);
    }
    /** Once a second: close when the phone is locked, pause for music and calls, and end after a long time without a request. */
    private void beat(){
        if(!active)return;
        if(!service.allowed()){cancel();return;}
        tune();
        if(now()>open&&(now()-spoke>4000||now()>open+30000)&&(phase.equals("result")||phase.equals("listening")&&goal==null)){cancel();return;}
        if(lost!=0&&ear.open()&&now()-sore>4000){lost=0;if(phase.equals("listening"))barBody=asked;draw();}
        if(!side().equals(drawn)||awake()!=lit)draw();
        air.postDelayed(this::beat,1000);
    }
    /** The microphone stays open through every step. It is closed while the person may be typing or saying a password. */
    private void tune(){
        boolean want=active&&!muted&&now()>=sore&&(insist||!noisy())&&phase.matches("listening|starting|thinking|acting|asking|between|result");
        if(!want){
            String had=rest;PhoneCatalog a=ahead;
            ear.stop();used=rest="";breath++;
            // The app just opened may itself start playing. What was asked for still counts.
            if(a!=null&&active&&idle())run(had.isEmpty()?"open "+a.name:had);
            return;
        }
        if(ear.open())return;
        used=rest="";split=false;opens++;doubt=new ArrayList<>();
        ear.start(service,new Ear.Heard(){
            @Override public void words(String text,boolean ended){ScreenEngine.this.words(text,ended);}
            @Override public void guesses(List<String> others){ScreenEngine.this.doubt=others;}
            @Override public void trouble(String problem){ScreenEngine.this.trouble(problem);}
            @Override public void loud(float level){if(overlay!=null)overlay.hear(level);}
        });
    }
    private void trouble(String problem){
        if(!active)return;
        if(!service.allowed()){cancel();return;}
        if(!rest.isEmpty()){take(rest,rest);if(!active)return;}
        if(lost==0)lost=now();
        boolean once=now()-lost<4000,over=now()-lost>WARM||!Ear.allowed(service)||!Ear.available(service);
        sore=now()+(once?700:over?5000:2500);
        if(once)air.postDelayed(()->{if(active)tune();},750);
        if(!phase.equals("listening")){draw();return;}
        // A short fault is not worth a word.
        if(!over){if(!once)barBody=problem;draw();return;}
        String title=barTitle,body=asked;Consumer<String> then=answer;boolean first=goal==null;
        enter("waiting");
        show(false,first?"Ready":title,"Tap to talk",first?problem:body,()->{insist=true;hear(title,body,then);});
        later(first?9000:60000,this::cancel);
    }
    /** Other ways the last sentence was understood, and those that belong to the task in hand. */
    private List<String> doubt=new ArrayList<>();
    private String perhaps="";
    /** "Order from svigdi" may have been "order from swiggy". If only a later guess names an app on this phone, that is what was said. */
    private String likely(String said){
        if(PhoneCatalog.find(service,said,false)==null)for(String s:doubt)if(PhoneCatalog.find(service,s,false)!=null)return s;
        return said;
    }
    /** The planner sees the other guesses too, and picks what makes sense. */
    private void doubts(){
        if(!doubt.isEmpty()&&perhaps.length()<600)perhaps+=(perhaps.isEmpty()?"":" or ")+"“"+String.join("” or “",doubt)+"”";
        doubt=new ArrayList<>();
    }
    /** Called again and again while the person speaks, each time with the whole sentence so far. */
    private void words(String text,boolean ended){
        if(!active)return;
        if(!service.allowed()){cancel();return;}
        if(!insist&&noisy()){tune();return;}
        if(Speech.fresh(used,text))used="";
        String said=Speech.after(used,text);
        // The recognizer may rewrite its last word at the end: "7 pm" becomes "seven p.m.". That is not something new.
        if(ended&&rest.isEmpty()&&!used.isEmpty()&&said.indexOf(' ')<0&&!Route.halt(said))said="";
        if(said.isEmpty()){
            rest="";breath++;
            // The whole sentence was already taken. Its other guesses still help the task it started.
            if(ended){if(!used.isEmpty()&&goal!=null&&phase.matches("starting|thinking|acting"))doubts();used="";split=false;}
            return;
        }
        if(ended&&used.isEmpty())said=likely(said);
        boolean same=said.equals(rest);
        if(rest.isEmpty())ear.begin();
        rest=said;spoke=now();
        // Long after the last request, talk in the room is not shown either.
        if(!same&&(!idle()||now()<warm||Route.wanted(said)||Route.end(said)))saying(said);
        String head=Speech.head(said);
        if(head!=null){
            take(Speech.bare(head),head);
            split=true;if(active){chained=true;words(text,ended);}
            return;
        }
        if(ended){complete(said);used="";split=false;return;}
        if(same)return;
        int mine=++breath;
        PhoneCatalog.Lead lead=ahead==null&&idle()?PhoneCatalog.lead(service,said):null;
        if(lead!=null){if(lead.wait==0)advance(lead.app);else air.postDelayed(()->{if(active&&mine==breath)advance(lead.app);},lead.wait);}
        long wait=phase.equals("listening")&&goal!=null&&!Route.halt(said)?Math.max(1200,Speech.pause(said)):Speech.pause(said);
        air.postDelayed(()->{if(active&&mine==breath&&!rest.isEmpty())complete(rest);},wait);
    }
    /** A tap on the pill while speaking: that was all. */
    private void finished(){
        if(!rest.isEmpty())complete(rest);
        else if(!ear.open()&&!muted){insist=true;sore=0;tune();draw();}
    }
    private boolean idle(){return phase.equals("result")||phase.equals("listening")&&goal==null;}
    /** "Open Uber" happens as soon as it is said. What to do there may still be coming. */
    private void advance(PhoneCatalog a){
        if(ahead!=null||!idle()||playing())return;
        if(!service.allowed()){cancel();return;}
        String was=owner(front());
        if(a.launch(service)){ahead=a;under=was;barBody=null;show(true,"Opening",a.name,null,null);}
    }
    /** Part of what is being said was already done, so its sound no longer matches the rest. */
    private boolean split;
    /** Which visit of the pill, and which opening of the microphone, this is. */
    private int dives,opens;
    /** One whole request. If the person uses OpenAI's voice model, its sound is sent for better words, but only if the words would be used. */
    private void complete(String words){
        byte[] sound=split?null:ear.clip();
        String w=Speech.whole(words);
        if(sound==null||!Voice.on(service)||alone(w)||!meant(w)){take(words,words);return;}
        int mine=tasks,visit=dives;
        if(!phase.matches("listening|result")){
            // A correction counts at once. Better words replace it when they come.
            take(words,words);
            Voice.better(service,sound,app,w,b->{
                if(b.equals(w)||!active||visit!=dives)return;
                if(mine==tasks&&goal!=null)goal=goal.replace("(heard while working) "+w,"(heard while working) "+b);
                List<String> all=new ArrayList<>(line);int at=all.indexOf(w);
                if(at>=0){all.set(at,b);line.clear();line.addAll(all);}
            });
            return;
        }
        breath++;rest="";used+=Speech.plain(words);saying(w);spoke=now();
        Voice.better(service,sound,idle()?"":app,w,b->{
            if(!active||visit!=dives)return;
            if(!service.allowed()){cancel();return;}
            // Someone may already be speaking again. That stays as it is.
            String now=rest,was=used;int same=opens;
            if(!b.equals(w))doubt=new ArrayList<>();
            saying(b);take(b,b);
            if(active&&ear.open()&&same==opens){rest=now;used=was;}
        });
    }
    /** The phone does these without a planner, so their sound stays here. */
    private boolean alone(String w){
        if(Route.halt(w)||Route.end(w)||Route.dismiss(w)||Route.local(w)!=null||Control.heard(w)!=null)return true;
        String name=PhoneCatalog.direct(w);
        return name!=null&&PhoneCatalog.heard(service,name)!=null;
    }
    /** Would these words be used at all? The same rules as in take and followed. */
    private boolean meant(String w){
        if(w.isEmpty()||playing()&&!phase.equals("listening")&&!Route.wanted(w))return false;
        if(phase.equals("listening"))return goal!=null||now()<=warm||Route.request(w)&&Route.wanted(w);
        if(phase.equals("result"))return Route.request(w)&&(now()<=warm||Route.wanted(w)||Route.wrong(w));
        return !phase.matches("waiting|yours|idle")&&!Route.consent(w)&&Route.request(w);
    }
    /** These words are complete. What follows in the same breath is separate. */
    private void take(String words,String from){
        breath++;rest="";used+=Speech.plain(from);words=Speech.whole(words);
        if(words.isEmpty())return;
        if(playing()&&!phase.equals("listening")&&!Route.wanted(words)&&!Route.halt(words)&&!Route.end(words))return;
        if(phase.equals("listening")){
            // Long after the tap, talk in the room is not a request.
            if(goal==null&&now()>warm&&!(Route.request(words)&&Route.wanted(words))&&!Route.end(words))return;
            heard++;answer.accept(words);
        }
        else if(phase.equals("result"))followed(words);
        else if(!phase.matches("waiting|yours|idle"))aside(words);
    }
    private void followed(String text){
        heard++;
        if(Route.end(text)){cancel();return;}
        // Right after a result anything may be a follow-up. Later on, only words that sound like a request leave the phone.
        if(Route.dismiss(text)||!Route.request(text)||now()>warm&&!Route.wanted(text)&&!Route.wrong(text))return;
        boolean again=Route.wrong(text);if(again)wrong();
        run(text,true);redo=again&&active;
    }
    /** That was not meant for Halo. Go back to the result and use up the rest of the same waiting time. */
    private void resume(){
        if(inference!=null){inference.interrupt();inference=null;}
        overheard=false;
        if(!line.isEmpty()){next();return;}
        enter("result");service.watch(false);
        settled(null);
    }
    private void settled(String body){
        show(false,lastTitle,null,body,this::reopen);
        if(body!=null){quote=null;draw();close(body,4500,()->barBody=null);}
    }
    /** The next request in line. Words that were clearly a request need no second thought. */
    private void next(){String text=line.poll();run(text,!Route.wanted(text));}
    /** Requests that will not be done after all are named, not dropped in silence. */
    private String dropped(){
        if(line.isEmpty())return "";
        StringBuilder b=new StringBuilder(" Not done: ");
        for(String s:line)b.append(b.length()>11?", ":"").append("“").append(brief(s,60)).append("”");
        line.clear();return b.append('.').toString();
    }
    /** A tap shows the result again. If nothing is listening, it starts listening. */
    private void reopen(){
        if(side().startsWith("Tap to talk")){listen();return;}
        if(lastBody!=null){barBody=lastBody;draw();close(lastBody,4500,()->barBody=null);}
    }
    /** The person's button beside stop. Work goes on, but nothing is heard. */
    private void mute(){
        if(!active)return;
        muted=!muted;sore=lost=0;
        if(muted){quote=null;rest="";}
        tune();
        draw();
    }
    /** Said during a task: stop, something to do next, or a change to what is being done. It never counts as approval, which stays a tap. */
    private void aside(String text){
        heard++;
        boolean next=chained;chained=false;
        if(Route.halt(text)){cancel();return;}
        if(Route.consent(text)||!Route.request(text))return;
        if(next||phase.equals("between")||Route.later(text)||elsewhere(text)){
            boolean room=line.size()<6;if(room)line.add(text);
            quote=room?"Next: “"+text+"”":"That’s enough for now. Ask again in a moment.";draw();close(quote,2500,()->quote=null);
            return;
        }
        if(asides>=8)return;
        asides++;saying(text);pending=text;track("the request was changed");
        goal=goal.length()<2500?goal+"\n(heard while working) "+text:goal;doubts();
        queue.clear();extend();
        if(phase.equals("thinking")||phase.equals("asking")){
            if(inference!=null){inference.interrupt();inference=null;}
            enter("starting");show(true,"Got it","",null,null);look(100);
        }
    }
    /** A request that names an app this task has nothing to do with. */
    private boolean elsewhere(String text){
        if(Route.change(text)||!Route.wanted(text))return false;
        PhoneCatalog a=PhoneCatalog.find(service,text,false);
        return a!=null&&!a.pkg.equals(place)&&!(origin!=null&&origin.other!=null&&a.pkg.equals(origin.other.pkg))&&!a.pkg.equals(hoped)&&!opened.containsKey(a.pkg)&&!goal.toLowerCase(Locale.ROOT).contains(a.name.toLowerCase(Locale.ROOT));
    }

    // ---- A task

    /** One spoken request. */
    void run(String request){run(request,false);}
    private void run(String request,boolean untapped){
        if(!active){if(!service.allowed())return;wake();}
        PhoneCatalog went=ahead;ahead=null;insist=chained=false;
        // "Open Uber... no, stop": the app is open, and that is all.
        String more=went==null||Speech.opening(request)==null?"":Speech.after(Speech.plain(went.name),Speech.opening(request));
        if(Route.end(request)||Route.dismiss(request)||Route.halt(more)){cancel();return;}
        overheard=untapped;pending=null;asides=0;enter("starting");saying(request);service.watch(true);
        warm=Math.max(warm,now()+WARM);memo="";
        trail.setLength(0);typed.setLength(0);visited.clear();hinted.clear();worked.clear();place=fault=lesson=about=hoped="";slips=0;redo=false;
        perhaps="";doubts();
        goal=said=request;deadline=SystemClock.elapsedRealtime()+TASK;tasks++;began=steps;
        thinks=still=refused=failures=0;history.setLength(0);queue.clear();opened.clear();seen.clear();before=null;hunt=named=outcome="";web=false;origin=null;ride=null;tapped=false;
        context=Memory.tell(service);
        PhoneAction local=Route.local(request);
        if(local!=null){
            show(true,local.kind.equals("PHOTO")?"Photo":"Timer",local.kind.equals("PHOTO")?"":local.value+" min",null,null);
            later(300,()->{
                boolean ok=PhoneExecutor.run(service,local);
                if(local.kind.equals("PHOTO"))cancel();
                else finish(ok?"Timer":"Stopped",ok?"Asked the clock app for a "+local.value+" minute timer.":"The clock app did not accept the timer.");
            });
            return;
        }
        RideGoal trip=RideGoal.parse(request);
        if(trip!=null&&trip.destination!=null){
            PhoneAction a=PhoneAction.parse("HALO UBER "+trip.destination);
            if(a!=null){
                ride=trip;show(true,"Checking Uber","Fares only",null,null);
                long begun=SystemClock.elapsedRealtime();
                later(700,()->{if(PhoneExecutor.run(service,a))later(500,()->fares(begun));else fail("Uber did not open","Uber could not be opened.");});
                return;
            }
        }
        String command=Control.heard(request);
        if(command!=null&&!(command.startsWith("split ")&&pair(command)==null)){show(true,Control.title(command),"",null,null);later(100,()->control(command,true));return;}
        String name=PhoneCatalog.direct(request);
        PhoneCatalog only=name==null?null:PhoneCatalog.heard(service,name);
        if(only!=null){
            show(true,"Opening",only.name,null,null);
            later(went!=null&&went.pkg.equals(only.pkg)?0:100,()->{if(went!=null&&went.pkg.equals(only.pkg)||only.launch(service))arrived(only,SystemClock.elapsedRealtime());else fail(alias(only)+" did not open",only.name+" could not be opened.");});
            return;
        }
        if(!Planner.ready(service)){
            enter("waiting");
            show(false,"Connect "+Planner.name(service),"Set up","Tap to set up. Space Dive uses your "+Planner.account(service)+" to plan each task.",()->{
                cancel();service.startActivity(new Intent(service,ScreenSettings.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));});
            later(15000,this::cancel);return;
        }
        PhoneCatalog spoken=PhoneCatalog.find(service,request,false);
        named=spoken==null||PhoneCatalog.browser(service,spoken.pkg)?"":spoken.name;hoped=named.isEmpty()?"":spoken.pkg;
        web=WEB.matcher(request).find();
        // "Open LinkedIn and look for jobs" can start opening while the rest is worked out.
        String lead=PhoneCatalog.first(request);
        PhoneCatalog begin=lead==null?null:PhoneCatalog.installed(service,lead);
        if(went!=null){
            opened.merge(went.pkg,1,Integer::sum);track("open "+alias(went));steps++;note("Opened "+went.name+".");
            if(begin==null||begin.pkg.equals(went.pkg)){show(true,"On it",went.name,null,null);look(350);return;}
        }
        if(begin!=null){opened.merge(begin.pkg,1,Integer::sum);start(begin);return;}
        show(!untapped,"On it","",null,null);
        look(250);
    }
    private static final java.util.regex.Pattern WEB=java.util.regex.Pattern.compile("(?iu)\\b(?:web ?(?:site|page)?|browser|online|internet|url|link|google|search the)\\b|\\w\\.(?:com|org|net|in|io|gov|edu)\\b|\\bdot com\\b");
    /** named: an installed app the person seems to have mentioned. web: they asked for a website. */
    private String named="",outcome="";
    private boolean web;
    private void start(PhoneCatalog next){
        enter("acting");show(true,"Opening",next.name,null,null);
        later(100,()->{
            before=signature();
            if(next.launch(service)){track("open "+alias(next));did("Opened "+next.name+".");}else{before=null;refuse(next.name+" could not be opened.");}
        });
    }
    /** Something the phone itself does. alone: it is the whole task, so its own result is the answer. */
    private void control(String command,boolean alone){
        int key;
        if(command.startsWith("split ")){split(command,alone);return;}
        switch(command){
            case "previous app":previous(alone);return;
            case "leave split":unsplit(alone);return;
            case "home":key=AccessibilityService.GLOBAL_ACTION_HOME;break;
            case "back":key=AccessibilityService.GLOBAL_ACTION_BACK;break;
            case "recents":key=AccessibilityService.GLOBAL_ACTION_RECENTS;break;
            case "notifications":key=AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS;break;
            case "quick settings":key=AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS;break;
            case "lock":cancel();service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);return;
            case "screenshot":
                // Halo leaves the picture first.
                hidden=true;if(overlay!=null){overlay.close();overlay=null;}
                later(500,()->{boolean ok=service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT);later(1300,()->{hidden=false;controlled(ok?"Asked Android for a screenshot.":null,alone);});});
                return;
            default:controlled(PhoneExecutor.control(service,command),alone);return;
        }
        controlled(service.performGlobalAction(key)?command.equals("back")?"Went back.":command.equals("home")?"Went to the home screen.":"Opened "+command+".":null,alone);
    }
    /** Opening the app switcher twice goes to the app used before, as pressing its button twice does. */
    private void previous(boolean alone){
        String was=owner(front());
        if(!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)){controlled(null,alone);return;}
        later(450,()->{
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS);
            later(900,()->{
                String now=owner(front());
                if(now.isEmpty()||service.outside(now))controlled("Opened the app switcher. Choose an app there.",alone);
                else controlled(now.equals(was)?null:shut(now)?"Switched to the previous app.":"Switched to "+called(now)+".",alone);
            });
        });
    }
    /** The two apps to show side by side, or null. One name goes beside the app in front. */
    private PhoneCatalog[] pair(String command){
        String[] names=command.substring(6).split(" [+] ");
        PhoneCatalog last=chosen(names[names.length-1]),first;
        if(names.length==2)first=chosen(names[0]);
        else{
            String pkg=owner(front());
            // "Open Notes" already happened while "in split screen" was still being said.
            if(last!=null&&last.pkg.equals(pkg))pkg=under;
            first=pkg.isEmpty()||service.outside(pkg)?null:PhoneCatalog.owner(service,pkg);
        }
        return first==null||last==null||first.pkg.equals(last.pkg)?null:new PhoneCatalog[]{first,last};
    }
    private PhoneCatalog chosen(String name){PhoneCatalog a=PhoneCatalog.heard(service,name);return a!=null?a:PhoneCatalog.named(service,name);}
    private String under="";
    private void split(String command,boolean alone){
        PhoneCatalog[] two=pair(command);
        if(two==null){
            if(alone)fail("no two apps to show","Name two installed apps to see side by side.");
            else refuse("Name two different installed apps, such as split Notes + Chrome. One name alone goes beside the app in front, and there must be one.");
            return;
        }
        if(!SplitActivity.open(service,two[0],two[1])){controlled(null,alone);return;}
        long begun=now();later(1300,()->halved(two,begun,alone));
    }
    private void halved(PhoneCatalog[] two,long begun,boolean alone){
        AccessibilityNodeInfo root=front();String pkg=owner(root),want=pkg.equals(two[0].pkg)?two[1].pkg:pkg.equals(two[1].pkg)?two[0].pkg:null;
        boolean both=false;if(want!=null)for(AccessibilityNodeInfo r:beside(root))both|=want.equals(owner(r));
        if(both){
            for(PhoneCatalog a:two)opened.merge(a.pkg,1,Integer::sum);
            controlled(two[0].name+" and "+two[1].name+" are side by side.",alone);return;
        }
        if(now()-begun<7000){later(250,()->halved(two,begun,alone));return;}
        if(alone)fail("the screen did not split","Your phone didn’t show both apps side by side. One of them may not allow it.");
        else refuse("The screen did not split. One of the apps may not allow it. Use one app at a time.");
    }
    /** From the home screen an app opens on the whole screen again. */
    private void unsplit(boolean alone){
        AccessibilityNodeInfo root=front();PhoneCatalog stay=PhoneCatalog.owner(service,owner(root));
        if(stay==null||beside(root).isEmpty()){controlled("The screen is not split.",alone);return;}
        if(!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)){controlled(null,alone);return;}
        later(700,()->{
            if(!stay.launch(service)){controlled(null,alone);return;}
            later(900,()->{
                AccessibilityNodeInfo now=front();
                controlled(stay.pkg.equals(owner(now))&&beside(now).isEmpty()?stay.name+" has the whole screen.":null,alone);
            });
        });
    }
    private void controlled(String result,boolean alone){
        if(result!=null)outcome=(outcome+" "+result).trim();
        track(result==null?"phone command refused":"phone command");
        if(alone){steps+=result==null?0:1;if(result==null)fail("the phone refused a command","Your phone didn’t allow that.");else finish("Done",outcome);}
        else if(result==null)refuse("The phone did not accept that command.");
        else{refused=0;did(result);}
    }
    private String context="";
    private void note(String event){
        history.append(event).append('\n');
        if(history.length()>3500)history.delete(0,history.length()-3500);
    }
    private AccessibilityNodeInfo front(){
        for(AccessibilityWindowInfo w:service.getWindows())if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&w.isFocused()){
            AccessibilityNodeInfo root=w.getRoot();if(root!=null)return root;
        }
        return service.getRootInActiveWindow();
    }
    private static String owner(AccessibilityNodeInfo n){return n==null||n.getPackageName()==null?"":n.getPackageName().toString();}
    private String called(String pkg){PhoneCatalog a=PhoneCatalog.owner(service,pkg);return a==null?"a system panel":a.name;}
    /** Banking, payment and password apps. */
    private boolean shut(String pkg){PhoneCatalog a=PhoneCatalog.owner(service,pkg);return Guard.closed(pkg+" "+(a==null?"":a.name));}
    /** Other apps that lie beside the one in front, not over or under it. Only their package names are looked at here. */
    private List<AccessibilityNodeInfo> beside(AccessibilityNodeInfo root){
        List<AccessibilityNodeInfo> out=new ArrayList<>();String pkg=owner(root);
        if(pkg.isEmpty()||service.outside(pkg))return out;
        for(AccessibilityWindowInfo w:service.getWindows())if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&!w.isFocused()&&!w.isInPictureInPictureMode()){
            AccessibilityNodeInfo r=w.getRoot();String p=owner(r);
            if(!p.isEmpty()&&!p.equals(pkg)&&!service.outside(p)&&ScreenFrame.apart(root,r))out.add(r);
        }
        return out;
    }
    /** The app in front and, on a split screen, the one beside it. A private half is never read, only noted as there. */
    private ScreenFrame read(AccessibilityNodeInfo root,String pkg){
        ScreenFrame f=new ScreenFrame(root,pkg);f.name=called(pkg);
        for(AccessibilityNodeInfo r:beside(root)){
            String p=owner(r);
            if(Guard.system(p)||shut(p))f.hidden=true;
            else if(f.other==null){f.other=new ScreenFrame(r,p);f.other.name=called(p);}
        }
        return f;
    }
    private void arrived(PhoneCatalog target,long begun){
        if(target.pkg.equals(owner(front()))){finish(target.name+" is open","");return;}
        if(SystemClock.elapsedRealtime()-begun>6000){finish("Not sure",target.name+" may not have opened. Check your screen.");return;}
        later(200,()->arrived(target,begun));
    }
    private void fares(long begun){
        long waited=SystemClock.elapsedRealtime()-begun;
        AccessibilityNodeInfo root=front();
        RideScreen q=RideScreen.PKG.equals(owner(root))?RideScreen.read(root,ride.destination):null;
        if(q==null||!q.ready()){
            // Anything unexpected in Uber is ordinary work for the planner.
            if(waited>15000){ride=null;note("Uber was opened with the destination filled in.");look(0);}else later(330,()->fares(begun));
            return;
        }
        RideScreen.Card row=q.find(ride.tier);
        if(ride.tier!=null&&!q.selected(row)&&waited<19000){
            if(row!=null&&!row.selected&&!tapped)tapped=q.select(row);
            later(400,()->fares(begun));return;
        }
        finish(ride.tier==null?"Uber fares":q.selected(row)?row.name+" selected":"Check "+ride.tier,q.summary(ride.destination,ride.tier));
    }

    /** Wait for the front app to stop changing, then continue from what it shows. */
    private void look(long delay){long begun=SystemClock.elapsedRealtime();String[] last={null};later(delay,()->settle(last,begun));}
    private void settle(String[] last,long begun){
        AccessibilityNodeInfo root=front();String pkg=owner(root);long waited=SystemClock.elapsedRealtime()-begun;
        if(asking()){
            // A window that is still opening also has nothing to read for a moment.
            if(root==null&&waited<1500)later(250,()->settle(last,begun));else permission();
            return;
        }
        if(pkg.isEmpty()&&waited<4000){later(250,()->settle(last,begun));return;}
        boolean home=pkg.isEmpty()||service.outside(pkg);
        PhoneCatalog known=home?null:PhoneCatalog.owner(service,pkg);
        if(!home&&Guard.closed(pkg+" "+(known==null?"":known.name))){finish("Over to you","For your security, Space Dive doesn’t work inside "+(known==null?"this app":known.name)+".");return;}
        ScreenFrame frame=home?null:read(root,pkg);
        String sign=home?"home":frame.signature();
        boolean bare=frame!=null&&frame.usable()==0;
        if(waited<(bare&&frame.items.isEmpty()?5000:2600)&&(bare||!sign.equals(last[0]))){last[0]=sign;later(260,()->settle(last,begun));return;}
        app=home?"none":known==null?"a system panel":known.name;
        if(known!=null){place=pkg;visited.put(pkg,known.name);}
        if(frame!=null&&frame.other!=null&&PhoneCatalog.owner(service,frame.other.pkg)!=null)visited.put(frame.other.pkg,frame.other.name);
        ready(frame,sign);
    }
    private void ready(ScreenFrame frame,String sign){
        if(before!=null){
            boolean changed=!before.equals(sign);
            note(changed?"The screen changed.":"Nothing visible changed.");if(!changed)slipped("no effect");
            still=changed?0:still+1;before=null;
            int times=seen.merge(sign,1,Integer::sum);
            if(changed&&times>2)note("This exact screen has come up "+times+" times. Try another way, or finish with what is known.");
            if(!changed)queue.clear();
            if(still>=5){fail("several steps had no effect","The last few steps had no effect. Check your screen.");return;}
        }
        HaloPlanner.Step next=queue.poll();
        if(next==null){think(frame);return;}
        act(frame,next);
    }
    private void think(ScreenFrame frame){
        if(++thinks>MAX_THINKS){fail("too many steps","This is taking too many steps. Check your screen.");return;}
        pending=null;enter("thinking");origin=frame;int mine=epoch;
        boolean unsure=overheard&&!redo&&thinks==1;
        show(!unsure,"Thinking",frame==null?"":app,null,null);
        String g=perhaps.isEmpty()?goal:goal+"\n(the recognizer’s other guesses at these words: "+perhaps+")",name=frame!=null&&frame.other!=null?app+" and "+frame.other.name+", side by side":app,mentioned=named,h=(memo.isEmpty()?"":"Your note: "+memo+"\n")+(history.length()==0?"Nothing has been done in this task yet.":history.toString()),c=context;
        String screen=frame==null?"The phone’s home screen, or Space Dive itself, is in front. For privacy its contents are not read, so nothing is listed. That is normal. Open an app to work. If the person asks what is on it, say Space Dive doesn’t read the home screen.":frame.describe();
        List<String> near=new ArrayList<>();if(frame!=null)near.add(frame.pkg);if(frame!=null&&frame.other!=null)near.add(frame.other.pkg);if(!hoped.isEmpty())near.add(hoped);
        String notes=LessonBook.on(service)?LessonBook.get(service).hints(near,hinted):"";
        String who=Planner.name(service);
        Thread t=new Thread(()->{
            try{
                List<HaloPlanner.Step> plan=HaloPlanner.next(service,g,name,Form.hide(screen,Details.get(service)),h,c,unsure,mentioned,notes);
                main.post(()->{if(active&&mine==epoch){inference=null;failures=0;queue.clear();if(!plan.get(0).note.isEmpty())memo=brief(plan.get(0).note,400);queue.addAll(plan);if(service.allowed())act(frame,queue.poll());else cancel();}});
            }catch(Exception e){
                HaloPlanner.Trouble known=e instanceof HaloPlanner.Trouble?(HaloPlanner.Trouble)e:null;
                String why=known!=null||e instanceof PlanAuthProtocol.Problem?e.getMessage():"Can’t reach "+who+". Check your internet connection.";
                boolean retry=known!=null?known.retry:!(e instanceof PlanAuthProtocol.Problem);
                main.post(()->{if(active&&mine==epoch){inference=null;if(retry&&++failures<3){note("The last answer was lost.");look(600L*failures);}else finish("Stopped",why+dropped());}});
            }
        },"Halo-planning");
        inference=t;t.start();
        later(100000,()->finish("Stopped",who+" took too long to respond."));
    }
    /** The proposal is untrusted. Every branch checks it. */
    private void act(ScreenFrame frame,HaloPlanner.Step s){
        switch(s.verb){
            case "ignore":if(overheard&&steps==began)resume();else refuse("There is a request to carry out.");return;
            case "done":lesson=s.lesson;about=s.about;finish("Done",s.value);return;
            case "stop":lesson=s.lesson;about=s.about;fail("no way found to finish",s.value);return;
            case "ask":{
                if(Guard.secret(s.value)||s.value.matches("(?iu).*\\b(?:pin(?! ?code)|password|passcode)\\b.*")){refuse("Space Dive never asks for passwords, codes or card numbers. Use yours.");return;}
                queue.clear();
                hear("Question",brief(s.value,150),text->{
                    if(Route.dismiss(text)&&!text.trim().matches("(?i)(no|nope|nothing|none)[.!]?")){cancel();return;}
                    note("Space Dive asked: "+s.value+"\nThe user answered: "+text);said+=" "+text;
                    goal=goal.length()<2500?goal+"\n(asked: "+brief(s.value,160)+") "+text:goal;
                    extend();enter("starting");saying(text);show(true,"Got it","",null,null);look(150);
                });
                if(active&&phase.equals("listening"))point(at(frame,s.index),"About this");
                return;
            }
            case "yours":handover(s.value,at(frame,s.index),frame);return;
            case "wait":perform("Waiting",app,()->{note("Waited.");look(1500);});return;
            case "home":case "back":{
                boolean back=s.verb.equals("back");
                perform(back?"Going back":"Going home","",()->{
                    // Back works on the half in use, which may have changed since the screen was read.
                    if(back&&frame!=null&&!frame.pkg.equals(owner(front()))){refuse("Another app came to the front before going back.");return;}
                    before=signature();
                    service.performGlobalAction(back?AccessibilityService.GLOBAL_ACTION_BACK:AccessibilityService.GLOBAL_ACTION_HOME);
                    track(back?"back":"home");did(back?"Went back.":"Went to the home screen.");
                });
                return;
            }
            case "open":{
                PhoneCatalog next=PhoneCatalog.named(service,s.value);
                if(next==null){
                    String near=PhoneCatalog.similar(service,s.value);
                    refuse("No single installed app is called "+Guard.clean(s.value)+"."+(near.isEmpty()?"":" Similar installed apps: "+Guard.clean(near)+"."));return;
                }
                if(!named.isEmpty()&&!web&&PhoneCatalog.browser(service,next.pkg)&&!said.toLowerCase(Locale.ROOT).contains(next.name.toLowerCase(Locale.ROOT))){
                    // Said once. If the app cannot do it, the planner may still choose the browser.
                    String use=named;named="";refuse(use+" is installed on this phone. Open the app, not its website.");return;
                }
                int times=opened.merge(next.pkg,1,Integer::sum);
                if(times>5){fail("the same app kept reopening",next.name+" kept reopening without finishing the task.");return;}
                start(next);return;
            }
            case "phone":{
                String command=Control.valid(s.value);
                if(command==null||!Control.spoken(command,said)){refuse("“"+Guard.clean(brief(s.value,40))+"” is not a command this phone has.");return;}
                HaloPlanner.Step then=queue.peek();
                enter("acting");show(true,Control.title(command),"",null,null);later(PAUSE,()->control(command,then!=null&&then.verb.equals("done")));
                return;
            }
        }
        boolean touch=s.verb.matches(TOUCH);
        ScreenFrame.Item item=origin==null?null:s.index<0&&s.verb.matches("swipe|zoom")?origin.whole:origin.get(s.index);
        String kind=s.verb.equals("enter")?"type":s.verb;
        if(item!=null&&item.kind.equals("secret")){handover("Fill in “"+brief(item.label,60)+"” yourself.",item,frame);return;}
        if(item==null||(touch?item.kind.equals("off"):!item.kind.equals(kind))){refuse("Item "+s.index+" cannot be used for "+s.verb+".");return;}
        if(frame==null||frame.match(item)==null){refuse("“"+Guard.clean(item.label)+"” is no longer on the screen.");return;}
        // Such a check asks for a person. Space Dive is not one.
        if(Guard.person(item.label)||s.verb.matches("hold|drag|swipe|slide")&&Guard.person(page(frame,item))){handover("This page checks that you are a person. Do this part yourself.",item,frame);return;}
        aim=s.verb.equals("drag")?origin.get(Integer.parseInt(s.value)):null;
        if(s.verb.equals("drag")&&(aim==null||aim==item||!aim.pkg.equals(item.pkg)||frame.match(aim)==null)){refuse("Item "+s.value+" is not a place to drop “"+Guard.clean(item.label)+"”.");return;}
        if(s.verb.equals("type")&&Form.asks(s.value)){
            String full=Form.fill(s.value,Details.get(service));
            if(full==null){refuse("That detail is not saved in Space Dive. If the form requires it, ask the user.");return;}
            HaloPlanner.Step filled=new HaloPlanner.Step(s.verb,s.index,full);filled.note=s.note;fill(frame,item,filled);return;
        }
        fill(frame,item,s);
    }
    private void fill(ScreenFrame frame,ScreenFrame.Item item,HaloPlanner.Step s){
        String label=brief(item.label,60),in=called(item.pkg);
        boolean enter=s.verb.equals("enter");
        String title=s.verb.equals("tap")?"Tapping":s.verb.equals("type")?"Typing":enter?"Entering":s.verb.equals("hold")?"Holding":s.verb.equals("double")?"Double tapping":s.verb.equals("swipe")?"Swiping "+s.value:s.verb.equals("drag")?"Dragging":s.verb.equals("slide")?"Setting":s.verb.equals("zoom")?"Zooming "+s.value:"up".equals(s.value)?"Scrolling up":"Scrolling",
            about=item.kind.equals("whole")||s.verb.equals("zoom")?in:s.verb.matches("tap|type|hold|double|swipe|drag|slide")?item.unnamed?"a button":label:enter?brief(typed(frame,item),40):in;
        Runnable go=()->use(item,s);
        if(!needsYou(frame,item,s)){perform(title,about,go);return;}
        enter("asking");extend();
        long asked=now();String agreed=frame.around(item);
        show(false,"Confirm","Allow",enter?"Send “"+brief(typed(frame,item),300)+"” in "+in+"?":s.verb.equals("type")?"Type “"+brief(s.value,300)+"” in “"+label+"” in "+in+"?":phrase(s,"Press ","Hold ","Double tap ","Swipe ","Drag ","Set ",item.unnamed||item.kind.equals("whole")?label:"“"+label+"”")+" in "+in+"?",()->{
            // A tap that was already on its way was not an answer to this.
            if(now()-asked<600)return;
            AccessibilityNodeInfo root=front();String pkg=owner(root);
            if(pkg.isEmpty()||service.outside(pkg)||Guard.system(pkg)||shut(pkg)||!read(root,pkg).around(item).equals(agreed)){enter("acting");refuse("The screen changed before the user answered. Look again.");return;}
            enter("acting");extend();note("The user approved this press.");go.run();
        });
        later(120000,()->finish("Not pressed","“"+label+"” was left for you."));
        point(item.node,"Waiting for your OK");
    }
    /** Gestures that are touches on the screen, not presses a control offers by itself. */
    private static final String TOUCH="hold|double|swipe|drag|zoom";
    /** Where the item being dragged is to be dropped. */
    private ScreenFrame.Item aim;
    private String phrase(HaloPlanner.Step s,String tap,String hold,String twice,String swipe,String drag,String set,String what){
        switch(s.verb){
            case "hold":return hold+what;
            case "double":return twice+what;
            case "swipe":return swipe+s.value+" on "+what;
            case "drag":return drag+what+" to “"+(aim==null?"":brief(Guard.clean(aim.label),60))+"”";
            case "slide":return set+what+" to "+s.value+"%";
            default:return tap+what;
        }
    }
    private static String page(ScreenFrame frame,ScreenFrame.Item item){
        StringBuilder page=new StringBuilder();
        for(ScreenFrame.Item i:frame.of(item).items)page.append(i.label).append('\n');
        return page.toString();
    }
    /** A touch lands on whatever is there, so everything under the finger counts, and the place where something is dropped. */
    private List<ScreenFrame.Item> touched(ScreenFrame frame,ScreenFrame.Item item,HaloPlanner.Step s){
        ScreenFrame.Item at=frame.match(item);Rect b=(at==null?item:at).bounds;int x=b.centerX(),y=b.centerY();
        if(s.verb.equals("swipe")){
            if(s.value.matches("left|right"))x+=(s.value.equals("left")?1:-1)*b.width()*3/10;else y+=(s.value.equals("up")?1:-1)*b.height()*3/10;
        }
        List<ScreenFrame.Item> all=frame.of(item).under(x,y);
        all.add(item);if(s.verb.equals("drag")&&aim!=null)all.add(aim);
        return all;
    }
    /** The control the planner means, looked up again on the screen as it is now. */
    private ScreenFrame.Item at(ScreenFrame frame,int id){
        ScreenFrame.Item i=origin==null||id<0?null:origin.get(id);
        return i==null||frame==null?null:frame.match(i);
    }
    /** Google's own sheets, among them the one that turns location on for an app. */
    private static final String GOOGLE="com.google.android.gms";
    /** Consequences belong to the person: one tap on Halo's own bar, which no app or planner can press. */
    private boolean needsYou(ScreenFrame frame,ScreenFrame.Item item,HaloPlanner.Step s){return weighs(frame,item,s)&&(Approval.asked(service)||always(frame,item,s));}
    /** With the questions bypassed, these still wait: money, ending an account or wiping the phone, and switches that protect it. */
    private boolean always(ScreenFrame frame,ScreenFrame.Item item,HaloPlanner.Step s){
        if(s.verb.equals("type"))return false;
        String page=page(frame,item);
        if(s.verb.equals("enter"))return frame.web(item)&&Guard.costs(page);
        if(!s.verb.matches(TOUCH))return lasting(frame,item,page);
        for(ScreenFrame.Item i:touched(frame,item,s))if(lasting(frame,i,page))return true;
        return false;
    }
    private static boolean lasting(ScreenFrame frame,ScreenFrame.Item item,String page){
        boolean settings=Guard.settings(item.pkg)&&!item.pkg.equals(GOOGLE);
        if((item.toggle||settings)&&Guard.guarded(item.label)||settings&&Guard.agrees(item.label)&&weighty(frame,item))return true;
        // On a page with a price, a swipe over no control in particular could still move a slider that pays.
        return Guard.always(item.label,item.unnamed||item.kind.equals("whole"),page);
    }
    private boolean weighs(ScreenFrame frame,ScreenFrame.Item item,HaloPlanner.Step s){
        if(s.verb.equals("enter")){
            String text=typed(frame,item);
            return !((Guard.search(item.label+" "+item.id)||hunt.equals(item.pkg+"\n"+text.trim()))&&Guard.says(said,text));
        }
        if(s.verb.equals("type")){
            // A page can read a field while it is being filled, so typing there is already sending.
            if((frame.web(item)||PhoneCatalog.browser(service,item.pkg))&&!s.value.trim().isEmpty()&&!Guard.says(said,s.value))return true;
            // Replacing something long that Space Dive did not write would lose it.
            String old=typed(frame,item);
            return old.length()>40&&!s.value.contains(old)&&typed.indexOf(old)<0&&!Guard.search(item.label+" "+item.id);
        }
        if(s.verb.matches("scroll|zoom"))return false;
        if(s.verb.matches(TOUCH)){
            boolean across=s.verb.equals("swipe")&&s.value.matches("left|right");
            for(ScreenFrame.Item i:touched(frame,item,s)){
                // Up and down only scrolls, unless the control itself says that a swipe does something.
                if(s.verb.equals("swipe")&&!across?Guard.moves("swipe",i.label)&&Guard.commits(i.label):heavy(frame,i))return true;
            }
            // A row swiped aside may be archived or deleted, and a double tap is often a like. Neither says so on the screen.
            // Asking for the movement is not agreeing to pay with it.
            return (across&&!frame.sideways(item)||s.verb.matches("drag|double"))&&!Guard.moves(s.verb,said)||(across||!s.verb.equals("swipe"))&&always(frame,item,s);
        }
        return !(s.verb.equals("tap")&&answers(frame,item))&&heavy(frame,item);
    }
    /** Would using this have an effect that is hard to undo, or that others see? */
    private static boolean heavy(ScreenFrame frame,ScreenFrame.Item item){
        return item.unnamed||Guard.commits(item.label)||Guard.settings(item.pkg)&&(item.toggle||Guard.agrees(item.label))
            ||item.toggle&&(Guard.guarded(item.label)||item.flip&&!frame.web(item))||Guard.vague(item.label)&&weighty(frame,item);
    }
    /** Does the page around a button such as "OK" speak of something with consequences? */
    private static boolean weighty(ScreenFrame frame,ScreenFrame.Item item){
        for(ScreenFrame.Item i:frame.of(item).items)if(i.kind.equals("read")&&Guard.weighty(i.label))return true;
        return false;
    }
    /** Presses Halo makes alone although their words are weighty: a permission the task needs, a refusal of one, and a switch the person named. */
    private boolean answers(ScreenFrame frame,ScreenFrame.Item item){
        if(item.unnamed)return false;
        if(Guard.settings(item.pkg)&&!item.pkg.equals(GOOGLE))return item.toggle&&Guard.named(said,item.label);
        if(item.toggle)return item.flip&&!frame.web(item)&&!Guard.commits(item.label)&&Guard.named(said,item.label);
        if(frame.web(item))return false;
        StringBuilder question=new StringBuilder();boolean choice=false;
        for(ScreenFrame.Item i:frame.of(item).items){
            if(i.kind.equals("read"))question.append(i.label).append('\n');
            else if(i.kind.equals("tap")&&!i.same(item)&&Guard.refusal(i.label))choice=true;
        }
        return Guard.refusal(item.label)?Guard.asks(question.toString()):choice&&Guard.grant(item.label,question.toString());
    }
    private String typed(ScreenFrame frame,ScreenFrame.Item item){
        ScreenFrame.Item now=frame==null?null:frame.match(item);
        if(now==null||!now.node.refresh()||now.node.isPassword()||now.node.isShowingHintText())return "";
        CharSequence t=now.node.getText();return t==null?"":t.toString();
    }
    private void use(ScreenFrame.Item item,HaloPlanner.Step s){
        // Look again at what is on the screen now. The control must still be in its own app, in front or beside it.
        AccessibilityNodeInfo root=front();String pkg=owner(root);
        ScreenFrame now=item.node==null||pkg.isEmpty()||service.outside(pkg)||Guard.system(pkg)||shut(pkg)?null:read(root,pkg);
        ScreenFrame.Item fresh=now==null?null:now.match(item);
        String label=Guard.clean(item.label);
        if(fresh==null){refuse("“"+label+"” was gone before Space Dive could use it.");return;}
        before=now.signature();
        String value=s.value;
        // To see what is on the right, the finger moves to the left.
        boolean across=s.verb.equals("scroll")&&value.matches("left|right")&&now.sideways(fresh);
        if(s.verb.matches(TOUCH)||across){
            if(!s.verb.matches("hold|scroll")||!now.apply(fresh,s.verb,value)){touch(now,fresh,s,across?value.equals("left")?"right":"left":value);return;}
        }else if(!now.apply(fresh,s.verb,s.value)){before=null;refuse("“"+label+"” did not accept "+s.verb+".");return;}
        used(item,s);
    }
    /** A real touch. Android tells afterwards whether it was completed, and only then does it count as done. */
    private void touch(ScreenFrame now,ScreenFrame.Item item,HaloPlanner.Step s,String value){
        String label=Guard.clean(item.label);
        ScreenFrame.Item end=s.verb.equals("drag")&&aim!=null?now.match(aim):null;
        Rect on=now.spot(item),to=end==null?null:now.spot(end);
        if(on==null||s.verb.equals("drag")&&to==null){before=null;refuse("“"+label+"” moved before Space Dive could use it.");return;}
        int turn=epoch;
        Runnable lost=()->{before=null;refuse("Android did not complete the "+s.verb+" on “"+label+"”. It had no confirmed effect.");};
        boolean made=Gesture.make(service,now.of(item).window,s.verb,value,on,to,()->turn==epoch&&service.allowed(),done->{
            if(turn!=epoch)return;
            if(done)used(item,s);else lost.run();
        });
        if(!made){before=null;refuse("There is no free room for a "+s.verb+" on “"+label+"”: something covers it, or it is too small or at the edge.");return;}
        later(5000,lost);
    }
    private void used(ScreenFrame.Item item,HaloPlanner.Step s){
        String label=Guard.clean(item.label);
        refused=0;
        worked.add(item.pkg);track(s.verb+" "+(PhoneCatalog.browser(service,item.pkg)?"on a page":Lessons.part(item.id)));
        if(s.verb.equals("type")){typed.append(s.value).append(' ');}
        if(s.verb.equals("type"))hunt=Guard.search(item.label+" "+item.id)?item.pkg+"\n"+s.value.trim():"";
        did(s.verb.matches("tap|slide|"+TOUCH)&&!s.verb.equals("zoom")?phrase(s,"Tapped ","Held ","Double tapped ","Swiped ","Dragged ","Set ","“"+label+"”")+".":s.verb.equals("zoom")?"Zoomed "+s.value+".":s.verb.equals("type")?"Typed in “"+label+"”.":s.verb.equals("enter")?"Pressed enter in “"+label+"”.":"Scrolled "+(s.value.matches("up|left|right")?s.value:"down")+".");
    }
    private String signature(){
        AccessibilityNodeInfo root=front();String pkg=owner(root);
        return pkg.isEmpty()||service.outside(pkg)||shut(pkg)?"home":read(root,pkg).signature();
    }
    private void did(String event){steps++;note(event);look(350);}
    private void refuse(String why){
        queue.clear();note(why);slipped("could not use a control");
        if(++refused>=6)fail("controls not found","Couldn’t find the right controls on this screen.");else look(300);
    }
    /** Name the step first, so there is always a moment to stop it. */
    private void perform(String title,String about,Runnable act){enter("acting");show(true,title,about,null,null);later(PAUSE,act);}
    private void handover(String what,ScreenFrame.Item item,ScreenFrame frame){
        queue.clear();enter("yours");extend();
        boolean question=asked();
        show(false,question?"Your tap":"Your turn",question?"":"I’m done",brief(what,130),()->back("The user took a turn: "+what));
        if(question)later(700,()->watch(what));
        later(300000,()->finish("Stopped","No response, so this task was stopped."));
        // Without a control from the planner, a password or code field is the likely place.
        if(item==null&&frame!=null&&!question)for(ScreenFrame.Item i:frame.items)if(i.kind.equals("secret")){item=i;break;}
        if(item!=null)point(item.node,item.kind.matches("secret|type")?"Fill this in":item.kind.equals("tap")?"Tap here":"Look here");
    }
    /** Android wants an answer, for example about location. The person gives it, and Halo notices when they have. */
    private void permission(){
        queue.clear();enter("yours");extend();
        show(false,"Your tap","","Choose an answer below. Space Dive will carry on after that.",null);
        later(350,()->frame("Choose here"));
        later(500,()->answered(0));later(300000,()->finish("Stopped","No response, so this task was stopped."));
    }
    private static final String DECIDED="It may have been allowed or refused. If it was refused or is blocked, that is the user's decision: do not ask again or change it, and finish with what is possible.";
    /** Android's own question is in front. Its content is hidden from Halo, so often there is only a window with nothing in it. */
    private boolean asking(){
        for(AccessibilityWindowInfo w:service.getWindows())if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&w.isFocused()){
            AccessibilityNodeInfo root=w.getRoot();String pkg=owner(root);
            if(root==null||Guard.system(pkg)||pkg.equals("com.android.systemui"))return true;
            // An app asks from its own window, and it has an icon. A question from anything else is the phone's, whatever its maker calls it.
            return !service.outside(pkg)&&!pkg.equals(GOOGLE)&&PhoneCatalog.owner(service,pkg)==null&&asks(root,pkg);
        }
        return false;
    }
    private void back(String event){extend();note(event);enter("starting");show(true,"Carrying on","",null,null);look(150);}
    /** Is the app itself showing a permission question, as browsers do for a website? */
    private boolean asked(){
        AccessibilityNodeInfo root=front();String pkg=owner(root);
        if(pkg.isEmpty()||service.outside(pkg)||Guard.system(pkg)||Guard.closed(pkg))return false;
        return asks(root,pkg);
    }
    private static boolean asks(AccessibilityNodeInfo root,String pkg){
        for(ScreenFrame.Item i:new ScreenFrame(root,pkg).items)if(i.kind.equals("read")&&Guard.asks(i.label))return true;
        return false;
    }
    private void watch(String what){
        // A website's question can be followed by Android's own.
        if(asked()||asking())later(500,()->watch(what));else back("The permission question is gone. "+DECIDED);
    }
    private void answered(int clear){
        if(asking()){later(400,()->answered(0));return;}
        if(clear<1){later(400,()->answered(clear+1));return;}
        back("Android asked the user for a permission or a choice, and the user answered it. "+DECIDED);
    }
    private void extend(){deadline=SystemClock.elapsedRealtime()+TASK;}
    private static String brief(String s,int max){s=s.replaceAll("\\s+"," ").trim();return s.length()<=max?s:s.substring(0,max-1).trim()+"…";}
    private void finish(String title,String text){
        enter("result");
        if(inference!=null){inference.interrupt();inference=null;}
        if(!title.equals("Over to you"))review(title.equals("Done"));
        queue.clear();service.watch(false);
        report=text.isEmpty()?title:text;recorded=SystemClock.elapsedRealtime();
        // Nothing about a private app is kept.
        if(!title.equals("Over to you")&&goal!=null)Memory.add(service,goal,title.equals("Done")?report:title+": "+report);
        if(title.equals("Over to you"))text+=dropped();
        String body=text.isEmpty()?null:brief(text,400);
        lastTitle=title;lastBody=body;
        // Banking and similar screens: Halo leaves completely, microphone included.
        if(title.equals("Over to you")){quote=null;enter("waiting");show(false,title,"Tap to talk",body,this::listen);later(12000,this::cancel);return;}
        // A change came after the last look at the screen. It is the next request.
        if(pending!=null){String next=pending;pending=null;run(next,true);return;}
        if(!line.isEmpty()){
            quote=null;enter("between");show(true,title,"",body,null);
            later(body==null?300:Math.min(3500,700+40L*body.length()),this::next);return;
        }
        quote=null;
        open=SystemClock.elapsedRealtime()+FOLLOW;warm=SystemClock.elapsedRealtime()+WARM;
        spoke=0;settled(body);
    }
}
