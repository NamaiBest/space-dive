// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Things the phone itself can do, such as its flashlight or volume, written as short fixed commands. Text rules only. */
final class Control {
    /** Is this value one the gesture knows? */
    static boolean way(String verb,String value){
        switch(verb){
            case "swipe":return value.matches("left|right|up|down");
            case "zoom":return value.matches("in|out");
            case "drag":return value.matches("\\d{1,3}");
            case "slide":return value.matches("\\d{1,3}")&&Integer.parseInt(value)<=100;
            default:return true;
        }
    }
    private Control(){}
    static final String PAGES="wifi|bluetooth|mobile network|airplane mode|display|sound|battery|location|storage|apps|notifications|date and time|language|keyboard|nfc|about phone|do not disturb|all";
    private static final String APP="[\\p{L}\\p{M}\\p{N}](?:[\\p{L}\\p{M}\\p{N}.&:!'’+-]| (?!\\+ )){0,40}";
    private static final Pattern VALID=Pattern.compile("flashlight (?:on|off)|volume (?:up|down|mute|unmute|100|[1-9]?\\d)|ringer (?:sound|vibrate)|media (?:play|pause|next|previous)"
        +"|home|back|recents|previous app|leave split|split "+APP+"(?: \\+ "+APP+")?|notifications|quick settings|screenshot|lock|settings (?:"+PAGES+")|alarm (?:[01]\\d|2[0-3]):[0-5]\\d(?: [\\p{L}\\p{M}\\p{N} '’-]{1,40})?|dial [+]?[0-9*#]{2,16}");
    /** The command if it is one of these, or null. */
    static String valid(String s){
        if(s==null)return null;
        s=s.trim().replaceAll("\\s+"," ");
        String low=s.toLowerCase(Locale.ROOT).replaceFirst("%$","");
        if(low.matches("alarm \\d:.*"))low="alarm 0"+low.substring(6);
        if(low.startsWith("dial "))low="dial "+low.substring(5).replaceAll("[ ().-]","");
        return VALID.matcher(low).matches()?low:null;
    }
    static final String LEAD="^(?:(?:hey|hi|hello|halo|ok(?:ay)?|alright|so|um+|uh+|now|and|then),? )*(?:(?:can|could|would|will) you )?(?:(?:please|just|quickly),? )*(?:i want (?:you )?to )?";
    static final String TAIL="(?:,? (?:please|for me|right now|now))*[.!?]?$";
    private static final Object[][] SPOKEN={
        {"(?:turn|switch|put) (on|off) (?:the |my )?(?:flash ?light|torch|torque)","flashlight $1"},
        {"(?:turn|switch|put) (?:the |my )?(?:flash ?light|torch|torque) (on|off)","flashlight $1"},
        {"(?:flash ?light|torch|torque) (on|off)","flashlight $1"},
        {"(?:turn )?(?:the |my )?(?:volume|sound|music) (up|down)","volume $1"},
        {"turn (up|down) (?:the |my )?(?:volume|sound|music)","volume $1"},
        {"(?:increase|raise) (?:the |my )?volume|make it louder|louder please","volume up"},
        {"(?:decrease|lower|reduce) (?:the |my )?volume|make it (?:quieter|softer)","volume down"},
        {"(?:set|turn|change|put) (?:the |my )?volume (?:to|at) (100|[1-9]?\\d) ?(?:%|percent)?","volume $1"},
        {"mute (?:the |my )?(?:volume|sound|music|video|media)|(?:turn|switch) (?:off (?:the |my )?(?:sound|volume)|(?:the |my )?(?:sound|volume) off)","volume mute"},
        {"unmute (?:the |my )?(?:volume|sound|music|video|media)","volume unmute"},
        {"(?:put|set|turn|switch) (?:the |my )?(?:phone|ringer) (?:on|to) vibrate(?: mode)?","ringer vibrate"},
        {"(?:pause|stop) (?:the |this |my )?(?:music|song|video|track|playback|podcast)","media pause"},
        {"(?:resume|continue|unpause) (?:the |this |my )?(?:music|song|video|track|playback|podcast)","media play"},
        {"(?:play |skip to )?(?:the )?next (?:song|track|one)|skip (?:this|the) (?:song|track)","media next"},
        {"(?:play |go back to )?(?:the )?(?:previous|last) (?:song|track)","media previous"},
        {"go (?:to )?(?:the |my )?home(?: ?screen)?|(?:show|open) (?:the |my )?home ?screen","home"},
        {"go back","back"},
        {"(?:open|show)(?: me)? (?:the |my |all )?(?:recents|(?:recent|open|running) apps|app switcher)","recents"},
        {"(?:switch|go|change|get)(?: back)? to (?:the |my )?(?:previous|last|other) app|(?:open|show) (?:the |my )?(?:previous|last) app","previous app"},
        {"(?:leave|exit|close|end|stop|quit|get out of|turn off) (?:the |this )?split(?:[ -]?screen)?(?: (?:mode|view))?","leave split"},
        {"(?:open|put|show|run|launch|start)(?: me| up)? (?:the |my )?("+APP+"?)(?: app)? (?:and|with|next to|beside|alongside) (?:open )?(?:the |my )?("+APP+"?)(?: app)? (?:side by side|(?:in|on|as|with)(?: an?| the)? split[ -]?screen(?: (?:mode|view))?|(?:next to|beside) each other)","split $1 + $2"},
        {"split (?:the |my )?screen (?:between|with|for|into) (?:the |my )?("+APP+"?)(?: app)? and (?:the |my )?("+APP+"?)(?: app)?","split $1 + $2"},
        {"(?:open|put|show|launch|start)(?: up)? (?:the |my )?("+APP+"?)(?: app)? (?:(?:in|on)(?: an?| the)? split[ -]?screen(?: (?:mode|view))?|side by side|(?:next to|beside|alongside|side by side with) (?:this|it)(?: app)?)|(?:split|use split)(?: the| my)?[ -]?screen with (?:the |my )?("+APP+"?)(?: app)?","split $1"},
        {"(?:open|show|check|pull down)(?: me)? (?:the |my |all )?notifications?(?: (?:panel|shade))?","notifications"},
        {"(?:open|show|pull down)(?: me)? (?:the |my )?(?:quick settings|quick panel|control cent(?:er|re))","quick settings"},
        {"(?:take|grab|capture) (?:a |the )?screen ?shot(?: of this)?|screen ?shot this","screenshot"},
        {"lock (?:the |my )?(?:phone|screen)","lock"},
        {"(?:open|show|go to)(?: me)? (?:the |my )?(wi-?fi|bluetooth|display|sound|battery|location|storage) settings","settings $1"},
    };
    private static final Pattern[] FORMS=new Pattern[SPOKEN.length];
    static{for(int i=0;i<FORMS.length;i++)FORMS[i]=Pattern.compile("(?iu)"+LEAD+"(?:"+SPOKEN[i][0]+")"+TAIL);}
    /** A whole request that is just one of these. Anything longer goes to the planner. */
    static String heard(String said){
        said=said.trim().replaceAll("\\s+"," ");
        for(int i=0;i<FORMS.length;i++){
            Matcher m=FORMS[i].matcher(said);
            if(!m.matches())continue;
            String s=(String)SPOKEN[i][1];
            if(!s.startsWith("split"))return valid(s.replace("$1",m.groupCount()>0&&m.group(1)!=null?m.group(1).replace("-",""):""));
            String one=m.group(1)==null?m.group(2):m.group(1);
            return valid(s.contains("$2")?"split "+one+" + "+m.group(2):"split "+one);
        }
        return null;
    }
    /** A number is only dialled if the person said it. */
    static boolean spoken(String command,String said){
        if(command.equals("screenshot"))return said.matches("(?iu).*(?:screen ?shot|capture|screen ?grab).*");
        if(command.equals("lock"))return said.matches("(?iu).*\\block\\b.*");
        if(command.matches("dial .*[*#].*")&&!said.matches("(?iu).*(?:[*#]|\\b(?:star|hash|pound)\\b).*"))return false;
        return !command.startsWith("dial ")||said.replaceAll("[^0-9]","").contains(command.substring(5).replaceAll("[^0-9]",""));
    }
    static String title(String command){
        if(command.startsWith("split "))return "Side by side";
        String s=command.startsWith("settings all")?"settings":command.startsWith("settings ")?command.substring(9)+" settings":command;
        return s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1);
    }
}
