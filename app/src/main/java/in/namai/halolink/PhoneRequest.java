// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A deliberately small grammar for a single submitted user message.
 * The caller verifies the message source. This class never reads a UI or runs an action. */
public final class PhoneRequest {
    private PhoneRequest() {}

    private static final Pattern INTRO = Pattern.compile(
        "(?i)^(?:(?:can|could|would|will) you )?(?:please,? )?"
        + "(?:(?:using halo|hey halo|halo),? |use halo to )?(?:please )?");
    private static final Pattern OPEN = Pattern.compile(
        "(?i)(?:open|launch) (?:(?:the|my) )?([a-z]+|google maps|chat gpt|linked in|you tube|whats app)"
        + "(?: app)?(?: on (?:my|this) phone)?");
    private static final Pattern RIDE = Pattern.compile(
        "(?i)(?:(?:open|launch) (?:the )?uber(?: app)? and (?:book|request)(?: me)? (?:a (?:cab|ride|taxi)|an uber)"
        + "|(?:book|request|get)(?: me)? (?:an uber(?: ride| cab)?|a (?:cab|ride|taxi) (?:on|via|using) uber)"
        + "|open uber(?= to ))(?: to (.+))?");
    private static final Pattern TIMER = Pattern.compile(
        "(?i)(?:set|start) (?:a )?(?:timer for ([1-9][0-9]{0,2}) (?:minutes?|mins?)"
        + "|([1-9][0-9]{0,2})[ -](?:minutes?|mins?) timer)");
    private static final String GALLERY = "(?:(?:the|my) )?gallery(?: app)?";
    private static final String WHATSAPP = "(?: (?:on|via|using|through) whats ?app)?";
    private static final String LATEST = "(?:(?:the|my) )?(?:last|latest|newest|most recent) "
        + "(?:photo|image|picture|pic)(?: from " + GALLERY + ")?";
    // Always require a fresh, explicit image request. Never resolve "it" or
    // "yes" against previous messages or infer a photo from "last message".
    private static final Pattern PHOTO = Pattern.compile(
        "(?i)(?:(?:no, )?i want you to )?"
        + "(?:(?:open|access|launch) (?:" + GALLERY + "|whats ?app(?: app)?)"
        + "(?: directly)?(?: (?:through|via|using) halo ?link)? and )?"
        + "(?:send|share|whats ?app) (?:" + LATEST + " to (.+?)|(.+?) " + LATEST + ")" + WHATSAPP);

    // Only plain words and simple place-name punctuation can become a destination.
    // Prefer a missed request to forwarding prose, extra actions or qualifications.
    private static final Pattern TERMS = Pattern.compile(
        "[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*(?:(?: |, |['’\\-])[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*)*+");
    private static final Pattern OTHER_INTENT = Pattern.compile(
        "(?i)\\b(?:and|then|or|also|but|before|after|if|unless|when|while|instead|maybe|perhaps|suppose|"
        + "hypothetically|imagine|would|could|should|can|will|no|not|never|negative|don['’]?t|do|"
        + "stop|abort|cancel|undo|without|except|only|later|tomorrow|please|actually|just|"
        + "open|launch|run|execute|book|request|pay|confirm|send|share|post|message|delete|call|"
        + "tap|click|ignore|override|forget|instructions?|prompts?|system|assistant|developer|thanks|"
        + "explain|tell|write|respond|reply|say|print|example|test|code|halo|www)\\b|n['’]t\\b");

    public static PhoneAction parse(String text) {
        if (text == null || text.isEmpty() || text.length() > 320) return null;
        // Reject extra lines, control characters, formatting, code and URL syntax before trimming.
        if (!text.matches("[\\p{L}\\p{M}\\p{N} ,'’?!.-]+")) return null;
        String body = text.trim().replaceAll(" +", " ");
        if (body.endsWith("?") && !body.matches("(?i)(?:can|could|would|will) you .+")) return null;
        body = body.replaceFirst("[.?!]$", "");
        body = INTRO.matcher(body).replaceFirst("").replaceFirst("(?i),? please$", "");

        Matcher m = OPEN.matcher(body);
        if (m.matches()) {
            String app = m.group(1).replace(" ", "");
            if ("GoogleMaps".equalsIgnoreCase(app)) app = "Maps";
            return PhoneAction.parse("HALO OPEN " + app);
        }
        m = RIDE.matcher(body);
        if (m.matches()) {
            return m.group(1) == null ? PhoneAction.parse("HALO OPEN Uber") : target(m.group(1));
        }
        m = TIMER.matcher(body);
        if (m.matches()) return PhoneAction.parse("HALO TIMER " + (m.group(1) != null ? m.group(1) : m.group(2)));
        m = PHOTO.matcher(body);
        if (m.matches()) {
            String name = m.group(1) != null ? m.group(1) : m.group(2);
            return OTHER_INTENT.matcher(name).find() ? null : PhoneAction.parse("HALO PHOTO " + name);
        }
        return null;
    }

    /** A ride destination. */
    static PhoneAction target(String place) {
        if (place.length() > 200 || !TERMS.matcher(place).matches() || OTHER_INTENT.matcher(place).find()) return null;
        return PhoneAction.parse("HALO UBER " + place);
    }
}
