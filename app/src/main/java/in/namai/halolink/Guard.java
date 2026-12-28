// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What Halo may do alone, what needs the person's tap, and what never leaves the phone. Plain text rules only. */
final class Guard {
    private Guard(){}
    private static Pattern p(String s){return Pattern.compile("(?iu)"+s);}
    // "PIN code" is a postal code in an Indian address form, so it is not treated as a secret.
    private static final Pattern SECRET=p("\\b(?:pass ?(?:codes?|words?|phrases?|keys?)|m-?pin|otp|one[- ]time (?:code|password|pin)|verification code|security code|authenticat\\w+ code|"
        +"cvv2?|cvc2?|card (?:number|no)|credit card|debit card|account (?:number|no)|private key|seed phrase|recovery (?:phrase|code|key)|"
        +"aadhaa?r(?: number| no)?|passport (?:number|no)|social security|ssn|"
        +"(?:upi|atm|card|login|app|enter|your|new|old|current|confirm|set|[46][- ]digit) pin(?! ?codes?\\b)|"
        +"[4-8][- ]digit (?:code|number)|enter (?:the |your )?code|expir(?:y|ation) date|contraseña|passwor[dt]|kennwort|mot de passe|senha|kartennummer|número de tarjeta|numéro de carte)\\b|^(?:pin|code)$|पासवर्ड|ओटीपी|密码|验证码|パスワード|пароль");
    // Buttons with an effect outside the screen, or one that is hard to undo. The person taps to allow each one.
    private static final String ACTS="agree|allow|delete|erase|wipe|clear (?:all|data|history)|empty|sign ?up|register|create account|confirm|accept|book|reserve|order|"
        +"submit|purchase|pay|transfer|withdraw|donate|bid|trade|invest|subscribe|unsubscribe|buy|upgrade|remove|request|log ?out|sign ?out|send|share|upload|"
        +"call|dial|post|publish|tweet|install|uninstall|grant|permission|permit|block|report|reset|check ?out|approve|start (?:free )?trial|apply now|place (?:order|bid)|"
        +"disconnect|deactivate|unlock|forward|hang up|leave group|format|restore|slide to|swipe to|"
        +"decline|follow|unfollow|unfriend|connect|join|answer|repost|retweet|rsvp|redeem|swap|proceed|go live|download|turn off|disable|force stop|unpair|forget|discard|move to (?:trash|bin)|"
        +"cancel (?:my |the |this )?\\w+|end (?:trip|ride|call|meeting)|"
        // The same in other languages written with Latin letters. Other scripts always need a tap.
        +"enviar|publicar|pagar|comprar|eliminar|borrar|confirmar|aceptar|transferir|llamar|excluir|apagar|senden|bezahlen|kaufen|bestellen|löschen|bestätigen|anrufen|"
        +"envoyer|payer|acheter|supprimer|confirmer|publier|appeler|commander|invia|paga|acquista|elimina|conferma|pubblica|chiama|verzenden|betalen|kopen|verwijderen|bevestigen|"
        +"kirim|bayar|beli|hapus|konfirmasi|gönder|öde|satın al|sil|onayla|wyślij|zapłać|kup|usuń|gửi|xóa|mua|skicka|betala|köp|bhejo|bhejen";
    private static final Pattern COMMIT=p("\\b(?:"+ACTS+")\\b"),COMMIT_FIRST=p("^(?:yes,? |i |(?:double )?(?:tap|press|click|hold|swipe|slide)(?: here| now| and hold)? to )?(?:"+ACTS+")\\b"),
        PRICE=p("^(?:rs\\.?|inr|us)?\\s*[₹$€£¥]?\\s*\\d[\\d.,]*\\s*[₹$€£¥]?$"),MONEY=p("^(?:rs\\b|inr\\b|us\\$)|[₹$€£¥]"),
        // Other people see these.
        PUBLIC=p("^(?:like|upvote|downvote|react)\\b.{0,12}$"),
        VAGUE=p("^(?:ok(?:ay)?|yes|sure|continue|done|finish|go(?: ahead)?|got it|i understand|enable|activate|turn on)\\b.{0,14}$");
    // Asked even when the person chose to bypass the questions: spending, and ending an account or wiping the phone.
    private static final Pattern SPENDS=p("\\b(?:pay|payment|buy|purchase|check ?out|subscribe|donate|transfer|withdraw|trade|invest|bid|top ?up|recharge|autopay|place (?:my |your )?order|order now|(?:start|begin) (?:my |your |free |a )*trial|"
            +"pagar|comprar|transferir|bezahlen|kaufen|bestellen|payer|acheter|commander|paga|acquista|betalen|kopen|bayar|beli|öde|satın al|zapłać|kup|mua|betala|köp)\\b|"
            +"\\b(?:delete|close|deactivate|remove|erase)\\b.{0,20}\\b(?:account|profile)\\b|\\bfactory\\b|\\b(?:erase|wipe|format|reset)\\b.{0,12}\\b(?:all|everything|phone|device|tablet|data|settings|storage|card)\\b"),
        LOOSE=p("\\b(?:confirm|accept|agree|proceed|request|approve|submit|place|order|book|reserve|upgrade|redeem|swap|swipe|slide|complete|finish|unlock|connect|apply|get|join|enviar|confirmar|aceptar|bestätigen|confirmer|conferma|bevestigen|konfirmasi|onayla)\\b"),
        COSTS=p("[₹$€£¥]\\s?\\d|\\d\\s?[₹$€£¥]|\\b(?:rs\\.?|inr|usd|eur|gbp)\\s?\\d|\\bpayment|\\bpay (?:now|with|using)\\b|\\b(?:place|your|confirm) order\\b|\\btotal (?:due|amount|to pay)\\b|\\bfare\\b|\\bsubscription\\b|\\bcheckout\\b|\\bfree trial\\b"),
        ENDS=p("\\b(?:delete|close|deactivate|deleting|closing|remove)\\b.{0,20}\\baccount\\b|\\bfactory (?:data )?reset\\b|\\berase (?:all|everything)\\b");
    /** Does this page speak of a price or a payment? */
    static boolean costs(String page){return COSTS.matcher(page).find();}
    /** Presses that always wait for the person. A button that does not say what it does, or not in letters this phone can judge, is judged by its page. */
    static boolean always(String label,boolean unnamed,String page){
        String s=label==null?"":java.text.Normalizer.normalize(label,java.text.Normalizer.Form.NFKC).replaceAll("\\p{Cf}+","").replace('_',' ').trim();
        if(!unnamed&&(SPENDS.matcher(s).find()||MONEY.matcher(s).find()||!s.isEmpty()&&PRICE.matcher(s).matches()))return true;
        return ENDS.matcher(page).find()||(unnamed||s.isEmpty()||strange(s)||vague(s)||agrees(s)||LOOSE.matcher(s).find())&&costs(page);
    }
    /** Letters from another script, including look-alikes of Latin ones, or nothing that can be read at all. */
    private static boolean strange(String s){
        boolean any=false;
        for(int i=0;i<s.length();i+=Character.charCount(s.codePointAt(i))){
            int c=s.codePointAt(i);any|=Character.isLetterOrDigit(c);
            if(Character.isLetter(c)&&Character.UnicodeScript.of(c)!=Character.UnicodeScript.LATIN)return true;
        }
        return !any;
    }
    /** "OK" or "Continue" says nothing by itself. What it answers does. */
    static boolean vague(String label){return label!=null&&VAGUE.matcher(label.trim()).find();}
    static boolean weighty(String text){return COMMIT.matcher(text).find()||GUARDED.matcher(text).find();}
    /** A switch that protects the phone or its data, in any app. */
    static boolean guarded(String label){return GUARDED.matcher(label).find();}
    private static final Pattern SEARCH=p("search|\\bfind\\b|\\burl\\b|address bar|web address|\\bquery\\b|looking for\\b|describe the (?:job|role)\\b");
    private static final Pattern CODE=p("\\b(otp|code|pin|password|passcode|cvv|código|codice)\\b(\\D{0,24})\\d{3}[ -]?\\d{0,5}\\b|\\b\\d{3}[ -]?\\d{1,5}\\b(?=\\D{1,40}\\b(?:otp|verification|passcode|one[- ]time|code|log ?in|sign ?in|verify)\\b)|(?<=(?:कोड|ओटीपी|验证码|код)\\D{0,12})\\d{4,8}\\b");
    private static final Pattern NUMBER=Pattern.compile("[+]?\\d(?:[ ().-]{0,2}\\d){8,}");
    private static final Pattern TOKEN=Pattern.compile("\\b(?=[A-Za-z0-9_-]*\\d)[A-Za-z0-9_-]{26,}\\b");
    private static final Pattern LINK=Pattern.compile("(?i)\\b(?:https?://)([^/\\s?#]+)\\S*");

    /** A field only the person fills in. */
    static boolean secret(String label){return label!=null&&SECRET.matcher(label).find();}
    /** A short label is a button, so any acting word counts. A long one is a list row unless it starts with one. */
    static boolean commits(String label){
        if(label==null)return true;
        // Full-width letters and invisible characters read the same to a person, so they count the same here.
        String s=java.text.Normalizer.normalize(label,java.text.Normalizer.Form.NFKC).replaceAll("\\p{Cf}+","").replace('_',' ').trim();
        return s.isEmpty()||strange(s)||PUBLIC.matcher(s).find()||MONEY.matcher(s).find()&&PRICE.matcher(s).matches()||(s.split("\\s+").length<=6?COMMIT:COMMIT_FIRST).matcher(s).find();
    }
    private static final Pattern PERSON=p("captcha|not a robot|(?:you|you['’]re|you are) (?:a )?human|human verification|(?:slide|drag|swipe).{0,40}(?:puzzle|to verify)|verify (?:that )?(?:you|it)['’]?s? .{0,12}(?:human|you)|security (?:check|verification)");
    /** A check that wants a person, not an app that acts for one. */
    static boolean person(String page){return PERSON.matcher(page).find();}
    private static final Pattern MOVE=p("\\b(?:swip|drag|slid|flick|mov(?:e|ing)|reorder|rearrang|arrange|put|drop)"),TWICE=p("\\b(?:doubl|twice|like|love|heart|zoom)");
    /** The person asked for this kind of movement themselves. A double tap often means a like, which others see. */
    static boolean moves(String verb,String said){return said!=null&&(verb.equals("double")?TWICE:MOVE).matcher(said).find();}
    static boolean search(String label){return label!=null&&SEARCH.matcher(label.replace('_',' ')).find();}
    // Said as "wikipedia", typed as "https://www.wikipedia.org". Small words carry nothing either.
    private static final Pattern FILLER=p("https?|www|com|org|net|in|co|io|gov|edu|uk|the|a|an|of|for|to|and|on|at|near|is|what");
    /** Every meaningful typed word was spoken by the person during this task. */
    static boolean says(String said,String typed){
        String have=" "+words(said)+" ",want=words(typed);
        if(want.isEmpty())return false;
        boolean any=false;
        for(String w:want.split(" ")){
            if(have.contains(" "+w+" "))any=true;else if(!FILLER.matcher(w).matches())return false;
        }
        return any;
    }
    private static String words(String s){return s==null?"":s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();}
    /** Screen text on its way to the planner. Codes, long numbers, keys and link paths stay on the phone. */
    static String clean(String s){
        if(s==null)return "";
        s=s.replaceAll("[\\p{Cf}\\p{Co}\\uFFFC]+","").replaceAll("[\\p{Cc}\\p{Zs}\\p{Zl}\\p{Zp}]+"," ").trim();
        s=LINK.matcher(s).replaceAll("$1");
        Matcher m=CODE.matcher(s);StringBuffer out=new StringBuffer();
        while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(m.group(1)==null?"[code]":m.group(1)+m.group(2)+"[code]"));
        s=m.appendTail(out).toString();
        return TOKEN.matcher(NUMBER.matcher(s).replaceAll("[number]")).replaceAll("[hidden]");
    }
    /** Money, credential and identity apps: Halo can open them and then leaves them alone. */
    static boolean closed(String app){
        return p("bank|\\bupi\\b|bhim|wallet|paytm|google ?pay|\\bgpay\\b|paisa\\.user|phonepe|paypal|venmo|mobikwik|\\bcred\\b|dreamplug|groww|zerodha|upstox|angelone|invest|trading|"
            +"crypto|coinbase|coindcx|coinswitch|binance|metamask|authenticat|\\botp\\b|passwords?\\b|passkey|samsungpass|bitwarden|1password|onepassword|lastpass|dashlane|keepass|"
            +"digilocker|aadhaar|uidai|securefolder|knox|keychain|vault|"
            // Banks and payment apps whose name does not say so.
            +"enpass|zelle|\\baegis\\b|epifi|monzo|starling|\\bn26\\b|kotak|\\bsofi\\b|webull|etoro|vanguard|roboform|ledger ?live|"
            +"\\byono\\b|\\.sbi\\.|axis\\.mobile|com\\.version1\\b|infrasoft\\.uboi|naviapp|indwin|freecharge|msf\\.angel|angel ?one|com\\.chase\\.|wellsfargo|capitalone|citimobile|squareup\\.cash|cash app\\b|"
            +"robinhood|schwab|fidelity|revolut|transferwise|getmondo|number26|americanexpress|alipay|klarna|\\.spay\\b|samsung ?pay|authy|duomobile|com\\.okta|proton\\.android\\.pass|app\\.phantom|com\\.kraken").matcher(app).find();
    }
    private static final Pattern YES=p("^(?:allow|allow (?:once|this time|access|while (?:using|visiting) .*)|while using the app|only this time|turn on)$"),
        NO=p("^(?:don['’]?t allow|never allow|deny|block|not now|no,? thanks|cancel|maybe later|skip)$"),
        ACCESS=p("\\b(?:location|microphone|camera|notifications?|photos|videos|media|music|audio|files|storage|nearby devices|bluetooth|calendar|contacts|physical activity)\\b"),
        ASKS=p("\\b(?:wants to|would like to|allow .{1,60} to) (?:use|access|know|send|show|find|record|take|connect)\\b");
    /** Text of a permission question, such as "example.com wants to use your device's location". */
    static boolean asks(String text){return text!=null&&ASKS.matcher(text).find();}
    static boolean refusal(String label){return label!=null&&NO.matcher(label.trim()).find();}
    /** Halo may say yes to an app's own question about using the phone. "Always" and account access stay with the person. */
    static boolean grant(String label,String question){return label!=null&&YES.matcher(label.trim()).find()&&ACCESS.matcher(question).find()&&!p("\\baccount\\b|\\bpassword").matcher(question).find();}
    private static final Pattern GUARDED=p("admin|accessib|unknown|install|debug|developer|\\boem\\b|\\block|unlock|password|\\bpin\\b|fingerprint|\\bface\\b|biometric|encrypt|protect|blocker|security|find my|sos|emergency|trusted|appear on top|permission|full access");
    /** A switch in Settings that the person named out loud, such as "turn on Bluetooth". Switches that guard the phone never count. */
    static boolean named(String said,String label){
        String s=label.split(" · |,|\n")[0].toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+","");
        return s.length()>=3&&!GUARDED.matcher(label).find()&&!GUARDED.matcher(said).find()&&said.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+","").contains(s);
    }
    /** Android's own questions. It hides their buttons from apps like Halo, so only the person can answer. */
    static boolean system(String pkg){return SYSTEM.matcher(pkg).find();}
    // Makers move the permission question into their own security app: Xiaomi, Oppo and OnePlus, vivo, Huawei and Honor.
    private static final Pattern SYSTEM=p("permissioncontroller|permissionmanager|securitypermission|lbe\\.security|securitycenter|safecenter|systemmanager|iqoo\\.secure|applock|packageinstaller|credentialmanager|"
        +"vpndialogs|certinstaller|companiondevicemanager|biometric|com\\.samsung\\.android\\.authfw");
    /** Android's Settings, the pages makers keep in apps of their own, and Google's own sheets for sign-in, payment and location. */
    static boolean settings(String pkg){return SETTINGS.matcher(pkg).find();}
    private static final Pattern SETTINGS=p("settings|com\\.samsung\\.accessibility|\\.lool$|phonemanager|phonemaster|powerkeeper|^com\\.google\\.android\\.gms$"),
        AGREES=p("^(?:ok(?:ay)?|yes|turn (?:on|off)|enable|disable|activate\\b.*|continue|proceed|next|pair|connect|start(?: now)?|i understand\\b.*)$");
    /** "OK" says nothing about what it agrees to. In Settings that can be USB debugging or a device admin. */
    static boolean agrees(String label){return label!=null&&AGREES.matcher(label.trim()).find();}
}
