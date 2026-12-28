// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The person's own details as placeholders. The planner writes {email}; the phone puts the address in. */
final class Form {
    private Form() { }
    static final String NAME = "name", EMAIL = "email", PHONE = "phone", BIRTHDAY = "birthday", ADDRESS = "address";
    static final String[] KEYS = {NAME, EMAIL, PHONE, BIRTHDAY, ADDRESS};
    private static final Pattern SLOT = Pattern.compile("\\{(name|first_name|last_name|email|phone|phone_short|birthday|birth_day|birth_month|birth_year|address)\\}");
    private static final Pattern DATE = Pattern.compile("(\\d{1,2})[/. -](\\d{1,2})[/. -](\\d{4})");

    /** Everything that can be filled in, by placeholder. saved: what the person entered, by key. */
    static Map<String, String> slots(Map<String, String> saved) {
        Map<String, String> all = new LinkedHashMap<>();
        for (String key : KEYS) {
            String s = saved.get(key);
            if (s != null && !s.trim().isEmpty()) all.put(key, s.trim());
        }
        String name = all.get(NAME), phone = all.get(PHONE), born = all.get(BIRTHDAY);
        if (name != null) {
            int cut = name.lastIndexOf(' ');
            all.put("first_name", cut < 0 ? name : name.substring(0, cut).trim());
            if (cut > 0) all.put("last_name", name.substring(cut + 1));
        }
        if (phone != null) {
            String digits = phone.replaceAll("\\D", "");
            all.put("phone_short", digits.length() > 10 ? digits.substring(digits.length() - 10) : digits);
        }
        Matcher m = born == null ? null : DATE.matcher(born);
        if (m != null && m.matches()) {
            all.put("birth_day", m.group(1));
            all.put("birth_month", m.group(2));
            all.put("birth_year", m.group(3));
        }
        return all;
    }
    static boolean asks(String text) { return SLOT.matcher(text).find(); }
    /** Puts the details in, or returns null if one of them is not saved. */
    static String fill(String text, Map<String, String> saved) {
        Map<String, String> all = slots(saved);
        Matcher m = SLOT.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String s = all.get(m.group(1));
            if (s == null) return null;
            m.appendReplacement(out, Matcher.quoteReplacement(s));
        }
        return m.appendTail(out).toString();
    }
    /** Takes them out of screen text again before it leaves the phone. A name is too ordinary a word for that. */
    static String hide(String text, Map<String, String> saved) {
        for (String key : new String[]{EMAIL, PHONE, BIRTHDAY, ADDRESS}) {
            String s = saved.get(key);
            if (s != null && s.trim().length() >= 6) text = Pattern.compile(Pattern.quote(s.trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).replaceAll(Matcher.quoteReplacement("{" + key + "}"));
        }
        return text;
    }
}
