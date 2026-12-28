// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import java.util.Locale;
import java.util.regex.*;

/** Extract a quote destination and, optionally, one product. Never represents a booking. */
final class RideGoal {
    final String destination,tier;
    private RideGoal(String dest,String product){destination=dest;tier=product;}
    private static final String PRODUCT="(?:uber ?)?(?:go sedan|sedan|xl|premier(?: ac)?|go(?: ac)?|auto|moto|green|go priority)";
    private static final Pattern GOAL=Pattern.compile(
        "(?i)^(?:(?:can|could|would|will) you )?(?:please )?(?:using halo,? )?"
        +"(?:(?:open|launch) (?:the )?uber(?: app)?(?: and (?:(?:book|request|get|show|find)(?: me)? (?:a |an )?(?:cabs?|rides?|taxis?|uber|fares|prices|options)|take me))?"
        +"|(?:book|get|request|find|show)(?: me)? (?:a |an )?(?:uber(?: ride| cab)?|(?:cab|ride|taxi) (?:on|via|using) uber)"
        +"|(?:check|show|find|compare)(?: me)? (?:the )?uber (?:prices|fares|options|cabs|rides))"
        +"(?: ("+PRODUCT+"))? (?:to|till|until) (.+?)"
        +"(?:[.,]? (?:and then |and |then )?(?:please )?(?:select|pick|choose|use) (?:an? |the )?("+PRODUCT+")(?: option)?)?$");
    private static final Pattern END=Pattern.compile(
        "(?i)[.,]? (?:and |but )?(?:(?:just )?(?:wait|stop|pause)(?: before (?:you (?:go ahead with )?)?(?:the )?(?:final )?(?:booking|book|confirm|confirming))?|(?:do not|don['’]?t|without) (?:book|confirm|booking|confirming)(?: (?:it|the ride|the booking))?)$");
    // A ride service may be named after the destination instead of before it.
    private static final Pattern SERVICE_LAST=Pattern.compile(
        "(?i)^(?:book|get|request|find|show)(?: me)? (?:a )?(?:cab|ride|taxi) (?:to|till|until) (.+?) (?:on|via|using|in) uber$");
    private static final Pattern EXTRA=Pattern.compile(
        "(?i)\\b(?:select|choose|pick|sedan|uber|wait|via|from|drop|plus|return|use|taxi|reserve|avoid|change|booking|ride|cancel|unless|whenever|dont|skip|delay|schedule|confirming|finalize|tomorrow)\\b");
    static RideGoal parse(String prompt){
        if(prompt==null||prompt.length()>320||!prompt.matches("[\\p{L}\\p{M}\\p{N} ,'’?!.-]+"))return null;
        String text=prompt.trim().replaceAll(" +"," ").replaceFirst("[.?!]$","");
        text=END.matcher(text).replaceFirst("");
        Matcher last=SERVICE_LAST.matcher(text);
        if(last.matches())text="Get an Uber to "+last.group(1);
        Matcher m=GOAL.matcher(text);
        if(!m.matches() || (m.group(1)!=null && m.group(3)!=null))return null;
        String dest=m.group(2);
        PhoneAction normalized=PhoneRequest.target(dest);
        if(normalized==null||EXTRA.matcher(dest).find())return null;
        String t=m.group(1)!=null?m.group(1):m.group(3);
        if(t!=null){
            switch(t.toLowerCase(Locale.ROOT).replaceFirst("^uber ?","").replaceFirst(" ac$","")){
                case "sedan": case "go sedan": t="Go Sedan";break;
                case "xl":t="UberXL";break;
                case "go":t="Uber Go";break;
                case "premier":t="Premier";break;
                case "moto":t="Uber Moto";break;
                case "auto":t="Uber Auto";break;
                case "green":t="Uber Green";break;
                case "go priority":t="Go Priority";break;
                default:return null;
            }
        }
        return new RideGoal(normalized.value,t);
    }
}
