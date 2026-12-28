// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Requests that need no planner: a timer, a photo preview, or changing your mind. */
final class Route {
    private Route(){}
    private static final Pattern DISMISS=Pattern.compile("(?iu)^(?:no,? )?(?:never ?mind|cancel|stop|nothing|no|nope|forget it|go away|that['’]?s all|that is all|(?:ok(?:ay)?,? )?(?:thanks|thank you)|i['’]?m done|all done)(?: (?:it|halo|please|thanks|thank you))?[.!]?$");
    private static final Pattern END=Pattern.compile("(?iu)^(?:(?:no|ok(?:ay)?|thanks|thank you),? )*(?:never ?mind|cancel|stop(?: listening)?|forget it|go away|that['’]?s (?:all|it)|that is all|i['’]?m done|all done|goodbye|bye)(?:,? (?:it|now|for now|halo|space dive|please|thanks|thank you))*[.!]?$");
    /** Said between tasks: stop listening. "Thanks" and "no" are not that. */
    static boolean end(String said){return END.matcher(said.trim()).matches();}
    private static final Pattern NUMBER=Pattern.compile("(?iu)\\b(one|a|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty|forty[ -]five|sixty)(?=[ -]min)");
    private static final List<String> WORDS=Arrays.asList("one","two","three","four","five","six","seven","eight","nine","ten");
    static boolean dismiss(String said){return DISMISS.matcher(said.trim()).matches();}
    /** Words heard without a tap must at least be able to be a request. One stray word is not. */
    static boolean request(String said){return said.trim().split("\\s+").length>1;}
    private static final Pattern HALT=Pattern.compile("(?iu)^(?:(?:no|okay|ok|hey|please|halo|space dive|wait),? )*(?:stop|cancel|abort|never ?mind|forget)(?: (?:it|this|that|now|the task|everything|halo|space dive|please|right now))*[.!]?$");
    /** Said while Halo works: stop now. "Stop the music" is not that. */
    static boolean halt(String said){return HALT.matcher(said.trim()).matches();}
    private static final Pattern CONSENT=Pattern.compile("(?iu)^(?:(?:yes|yeah|yep|ok(?:ay)?|sure|please|thanks|thank you|go ahead|do it|send it|allow(?: it)?|that['’]?s (?:fine|right|good)|sounds good|looks good),? ?)+[.!]?$");
    static boolean consent(String said){return CONSENT.matcher(said.trim()).matches();}
    private static final Pattern WRONG=Pattern.compile("(?iu)^(?:(?:no|hey|sorry|wait|but|halo|space dive),? )*(?:(?:that|this|it)(?:['’]?s| is| was) (?:wrong|incorrect|not (?:right|correct|it|what i\\b.*))|that['’]?s not .*\\b(?:asked|wanted|meant|said)|(?:that|this|it) (?:didn['’]?t|did not) work|not what i (?:asked|wanted|meant|said)|you (?:got|did) (?:it|that) wrong|(?:that['’]?s |it['’]?s )?the wrong \\w+|wrong (?:app|one|person|page|screen|chat|song|place))\\b.*");
    /** The person says the last result was a mistake. */
    static boolean wrong(String said){return WRONG.matcher(said.trim()).matches();}
    private static final Pattern WANTED=Pattern.compile(Control.LEAD.replace("^","(?iu)^")+"(?:halo|space dive|open|launch|start|show|go|take|turn|switch|set|put|play|pause|resume|skip|stop|split|leave|exit|mute|unmute|call|dial|text|message|send|write|reply|email|mail|post|share|search|find|look|check|read|book|order|get|add|create|make|remind|note|scroll|tap|press|click|type|fill|close|save|copy|navigate|translate|"
        +"what(?:['’]?s| is| are)|how (?:much|many|far|long)|when(?:['’]?s| is)|where(?:['’]?s| is))\\b.*");
    /** Sounds like something asked of a phone, not like people talking. */
    static boolean wanted(String said){return WANTED.matcher(said.trim()).matches();}
    private static final Pattern CHANGE=Pattern.compile("(?iu)^(?:(?:no|nope|not|wait|actually|sorry|oh|i mean|i meant|rather|instead|don['’]?t|do not)\\b.*|.*\\b(?:instead|rather)[.!]?$|(?:"+Control.LEAD.substring(1)+")\\w+ (?:it|that|this|them|him|her|those|these|one)\\b.*)");
    private static final Pattern AFTER=Pattern.compile("(?iu)^(?:and |ok(?:ay)?,? |so )*(?:then|after that|afterwards|next|also|once (?:that|you|it)['’]?(?:s| is|re| are)? done|when (?:that|you|it)['’]?(?:s| is|re| are)? done),? (.+)$");
    private static final Pattern NEW=Pattern.compile(Control.LEAD.replace("^","(?iu)^")+"(?:open|launch|play|call|dial|text|message|email|book|order|remind|navigate|translate|set (?:a|an|my|the) (?:\\S+ ){0,3}?(?:alarm|timer|reminder)|turn (?:on|off)|take a|start a|what(?:['’]?s| is) the (?:time|weather|date))\\b.*");
    static boolean change(String said){return CHANGE.matcher(said.trim()).matches();}
    /** Said while Halo works: something to do afterwards, and not a change to the task at hand. */
    static boolean later(String said){
        String s=said.trim();
        Matcher m=AFTER.matcher(s);
        if(m.matches()&&wanted(m.group(1)))return true;
        if(CHANGE.matcher(s).matches())return false;
        return Control.heard(s)!=null||local(s)!=null||NEW.matcher(s).matches();
    }
    static PhoneAction local(String said){
        PhoneAction a=PhoneRequest.parse(digits(said));
        return a!=null&&("TIMER".equals(a.kind)||"PHOTO".equals(a.kind))?a:null;
    }
    private static String digits(String text){
        Matcher m=NUMBER.matcher(text);
        if(!m.find())return text;
        String word=m.group(1).toLowerCase(Locale.ROOT).replace('-',' ');
        int n=word.equals("a")?1:WORDS.indexOf(word)+1;
        if(n==0)n=word.equals("fifteen")?15:word.equals("twenty")?20:word.equals("thirty")?30:word.equals("sixty")?60:45;
        return m.replaceFirst(String.valueOf(n));
    }
}
