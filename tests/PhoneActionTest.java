// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Arrays;
import java.util.Locale;

/** Pure Java. Run with javac --release 8 in an empty output directory. */
public final class PhoneActionTest {
    private static int count;
    private static String repeat(char c, int n) {
        char[] a = new char[n];
        Arrays.fill(a, c);
        return new String(a);
    }
    private static void valid(String raw, String kind, String value) {
        PhoneAction action = PhoneAction.parse(raw);
        if (action == null || !kind.equals(action.kind) || !value.equals(action.value))
            throw new AssertionError("Expected " + kind + " for " + raw);
        count++;
    }
    private static void invalid(String... entries) {
        for (String raw : entries) {
            if (PhoneAction.parse(raw) != null) throw new AssertionError("Unexpected action for " + raw);
            count++;
        }
    }
    public static void main(String[] args) {
        for (String app : ("Calculator Camera Clock Calendar Maps YouTube WhatsApp LinkedIn "
                + "Instagram ChatGPT Gallery Gmail Spotify Uber").split(" ")) {
            valid("HALO OPEN " + app, "OPEN", app.toUpperCase(Locale.ROOT));
        }
        valid("\n ```\r\nHALO OPEN Calculator\r\n``` ", "OPEN", "CALCULATOR");
        valid(" HALO  UBER  India Gate  ", "UBER", "India Gate");
        invalid("HALO MAPS India Gate", "HALO YOUTUBE robot hand", "HALO LINKEDIN hello", "HALO INSTAGRAM hello", "HALO OPEN Chrome", "HALO SEARCH cats");
        valid("HALO UBER India Gate, New Delhi", "UBER", "India Gate, New Delhi");
        valid("HALO UBER दिल्ली", "UBER", "दिल्ली");
        valid("HALO TIMER 1", "TIMER", "1");
        valid("HALO TIMER 180", "TIMER", "180");
        valid("HALO PHOTO Asha", "PHOTO", "Asha");
        valid("HALO PHOTO   Anne-Marie   O’Neil ", "PHOTO", "Anne-Marie O’Neil");
        valid("HALO PHOTO आदित्य", "PHOTO", "आदित्य");
        invalid("HALO PHOTO", "HALO PHOTO " + repeat('x', 81), "HALO PHOTO +911234567890",
            "HALO PHOTO Asha and Neha", "HALO PHOTO A, B", "HALO PHOTO Asha via Telegram",
            "HALO PHOTO Asha then call Mom", "HALO PHOTO Asha\\nHALO OPEN Clock",
            "HALO PHOTO https://example.org", "HALO PHOTO 123@s.whatsapp.net", "HALO PHOTO Asha!",
            "HALO PHOTO -Asha", "HALO PHOTO }", "HALO PHOTO Adi\\u200dtya",
            "HALO PHOTO me", "HALO PHOTO everyone", "HALO INSTAGRAM text HALO PHOTO Asha");
        String query = repeat('x', 198) + "📷";
        valid("HALO UBER " + query, "UBER", query);
        invalid("HALO OPEN Uber Eats", "HALO UBER", "HALO UBER  ", "HALO UBER " + query + "a",
            "HALO UBER https://example.org", "HALO UBER example.org", "HALO UBER uber://ride",
            "HALO UBER Airport\nHALO OPEN Gmail", "HALO UBER Airport HALO TIMER 10",
            "HALO MAPS Airport HALO UBER Airport", "HALO INSTAGRAM test\nHALO UBER Delhi",
            "HALO MAPS Delhi then Uber home", "HALO UBER Airport and book a ride");
        invalid(null, "", "HALO", "HALO OPEN", "OPEN Clock", "HALO OPEN fake",
            "HALO OPEN com.android.settings", "HALO OPEN Clock; OPEN Chrome",
            "HALO OPEN Clock\nOK", "some text\nHALO OPEN Clock", "HALO MAPS " + query + "a",
            "HALO TIMER 0", "HALO TIMER 181", "HALO TIMER -1", "HALO TIMER 1.5",
            "HALO TIMER 5 minutes", "HALO TIMER 001", "HALO TIMER " + repeat('1', 9000),
            "HALO LINKEDIN   ", "HALO SEND hello", "HALO MAPS \nnew line",
            "HALO MAPS home\nHALO TIMER 3", "HALO LINKEDIN draft\nHALO OPEN Calculator",
            "HALO INSTAGRAM test HALO TIMER 5", "HALO MAPS foo and open gmail",
            "HALO YOUTUBE https://example.org", "HALO MAPS Maps.Google.com",
            "HALO MAPS tel:123", "HALO MAPS www.example.com", "HALO MAPS //example",
            "HALO YOUTUBE intent://test", "HALO MAPS x%3Ay", "HALO MAPS a && b",
            "\u0000HALO TIMER 2", "HALO INSTAGRAM bad\u202evalue", "HALO OPEN Timer\u2066",
            "HALO LINKEDIN a\tB", "HALO MAPS bad\u2028line", "HALO YOUTUBE bad\ud800",
            "```text\nHALO TIMER 1\n```", "```\nHALO TIMER 1\n```\n```\nHALO TIMER 2\n```");
        System.out.println(count + " parser checks passed");
    }
}
