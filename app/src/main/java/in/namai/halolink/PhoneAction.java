// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The fixed set of local actions and their value rules. No web, search or posting action exists. */
public final class PhoneAction {
    private static final String VERBS = "OPEN|TIMER|UBER|PHOTO";
    private static final Pattern HEADER = Pattern.compile("HALO +(" + VERBS + ") +");
    private static final Pattern ANOTHER = Pattern.compile(
        "(?i)\\bHALO +(?:" + VERBS + ")\\b");
    private static final Pattern APP = Pattern.compile(
        "(?i)CALCULATOR|CAMERA|CLOCK|CALENDAR|MAPS|YOUTUBE|WHATSAPP|LINKEDIN|"
        + "INSTAGRAM|CHATGPT|GALLERY|GMAIL|SPOTIFY|UBER");
    // A photo recipient is one contact name. Reject numbers, URI syntax,
    // multiple recipients, alternative channels, and instructions in the name.
    private static final String NAME_PART = "\\p{L}[\\p{L}\\p{M}]*+(?:['’-]\\p{L}[\\p{L}\\p{M}]*+)*+";
    private static final Pattern NAME = Pattern.compile(NAME_PART + "(?: " + NAME_PART + "){0,4}");
    private static final Pattern NOT_A_NAME = Pattern.compile(
        "(?i)\\b(?:and|or|then|also|but|with|for|to|via|on|using|through|from|in|instead|"
        + "after|before|when|while|if|unless|only|except|without|don['’]?t|never|not|no|do|"
        + "my|the|a|an|our|his|their|your|all|anyone|everyone|group|contacts?|him|her|them|it|me|whatsapp|caption|"
        + "open|launch|send|share|forward|call|message|post|delete|pay|confirm|"
        + "now|later|tomorrow|please|cancel|stop|ignore|halo)\\b");
    // Destinations are plain place names, never URI syntax or multiple commands.
    private static final Pattern UNSAFE_QUERY = Pattern.compile(
        "[:;|<>@\\\\]|//|&&|%[a-fA-F0-9]{2}|[\\p{L}\\p{N}][.。．｡][\\p{L}\\p{N}]"
        + "|(?i)\\b(?:then|and) +(?:open|launch|set|search|send|post|run|uber|book|request|confirm|pay)\\b");

    public final String kind, value;

    private PhoneAction(String kind, String value) {
        this.kind = kind;
        this.value = value;
    }

    public static PhoneAction parse(String input) {
        if (input == null || input.length() > 8192) return null;
        String text = input.replace("\r\n", "\n");
        // Check before trimming so a hidden control at either edge cannot disappear.
        for (int i = 0; i < text.length();) {
            int c = text.codePointAt(i);
            int type = Character.getType(c);
            if ((type == Character.CONTROL && c != '\n')
                || (type == Character.FORMAT && c != 0x200c && c != 0x200d)
                || type == Character.SURROGATE || type == Character.LINE_SEPARATOR
                || type == Character.PARAGRAPH_SEPARATOR) return null;
            i += Character.charCount(c);
        }
        text = text.trim();
        if (text.startsWith("```\n") && text.endsWith("\n```") && text.length() >= 8) {
            text = text.substring(4, text.length() - 4).trim();
        }
        if (text.contains("```")) return null;
        Matcher header = HEADER.matcher(text);
        if (!header.lookingAt()) return null;
        String kind = header.group(1);
        String value = text.substring(header.end()).trim();
        if (value.isEmpty() || ANOTHER.matcher(value).find()) return null;

        if (text.indexOf('\n') >= 0) return null;
        switch (kind) {
            case "OPEN":
                if (!APP.matcher(value).matches()) return null;
                value = value.toUpperCase(Locale.ROOT);
                break;
            case "TIMER":
                if (!value.matches("[1-9][0-9]{0,2}") || Integer.parseInt(value) > 180) return null;
                break;
            case "PHOTO":
                if (value.length() > 80) return null;
                value = value.replaceAll(" +", " ");
                if (!NAME.matcher(value).matches() || NOT_A_NAME.matcher(value).find()) return null;
                break;
            case "UBER":
                if (value.length() > 200 || UNSAFE_QUERY.matcher(value).find()) return null;
                break;
            default:
                return null;
        }
        return new PhoneAction(kind, value);
    }
}
