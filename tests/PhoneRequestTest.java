// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.Arrays;

public final class PhoneRequestTest {
    private static int count;
    private static void accept(String kind, String value, String... inputs) {
        for (String raw : inputs) {
            PhoneAction a = PhoneRequest.parse(raw);
            if (a == null || !kind.equals(a.kind) || !value.equals(a.value))
                throw new AssertionError("Expected " + kind + " " + value + " for " + raw);
            count++;
        }
    }
    private static void reject(String... inputs) {
        for (String raw : inputs) {
            if (PhoneRequest.parse(raw) != null) throw new AssertionError("Unexpected action for " + raw);
            count++;
        }
    }
    public static void main(String[] args) {
        accept("OPEN", "CALCULATOR", "Open Calculator", "Open Calculator on my phone",
            "use Halo to open Calculator", "Can you please open the Calculator app on my phone?",
            "Could you launch Calculator, please?", "  Please   open   my   calculator.  ");
        accept("OPEN", "MAPS", "open Google Maps", "Hey Halo, open maps");
        accept("OPEN", "UBER", "Open Uber and book a cab", "using Halo, open Uber",
            "Book me an Uber", "Request a cab using Uber", "Can you please open Uber and book me a cab?");
        accept("UBER", "India Gate", "Open Uber and book a cab to India Gate", "book me an Uber to India Gate",
            "Can you please book me an Uber to India Gate?", "open Uber to India Gate");
        accept("UBER", "Terminal 3, Delhi", "Book an Uber to Terminal 3, Delhi");
        reject("Find King’s Cross on Maps", "Search Google Maps for King’s Cross", "show me दिल्ली in Google Maps",
            "Search YouTube for robot hand", "Search for robot hand on YouTube", "Look up robot hand on YouTube",
            "Can you search on YouTube for robot hand?", "Open Chrome", "Open robot hand on YouTube");
        accept("TIMER", "5", "set a timer for 5 minutes", "start a 5-minute timer", "Set a 5 min timer");
        accept("TIMER", "1", "Start a timer for 1 minute");
        accept("TIMER", "180", "set a timer for 180 mins");
        accept("PHOTO", "Asha", "Can you open WhatsApp and send the last image to Asha?",
            "Open Gallery and send the latest photo to Asha", "Send my latest photo to Asha on WhatsApp",
            "send the newest picture from my gallery to Asha via WhatsApp",
            "Please share the most recent image to Asha through WhatsApp.",
            "WhatsApp Asha my last photo", "Open the gallery app and send Asha the latest pic",
            "Send my latest image to Asha", "Could you please send Asha my newest photo?",
            "No, I want you to access the gallery directly through HaloLink and send the latest image to Asha.");
        accept("PHOTO", "Rohan Kumar Lab Uni IC", "Send my latest photo to Rohan Kumar Lab Uni IC on WhatsApp");
        accept("PHOTO", "Asha Singh", "Send the latest photo to Asha   Singh on WhatsApp, please.");
        accept("PHOTO", "आदित्य", "Send the latest photo to आदित्य");
        reject("Open the gallery and send the latest message to Asha", "Send a photo to Asha",
            "No, I want you to access the gallery directly through HaloLink and send it to Asha.",
            "Send it to Asha", "Send my latest image", "Send all photos to Asha", "Yes", "Ya",
            "Don't send the last image to Asha", "Do not open WhatsApp and send the last image to Asha",
            "What if I send my latest photo to Asha?", "He said send the latest photo to Asha",
            "Send the last photo to Asha or Abhi", "Send the latest picture to Asha and Neha",
            "Send my newest photo to Asha, Neha", "Send my last image to him",
            "Send my last photo to Asha if possible", "Send my last photo to Asha using Telegram",
            "Send my last image to Asha with caption hello", "Send the last photo to Asha then call Mom",
            "Share the latest image to Asha on WhatsApp and delete it", "Send Asha and Neha my last image",
            "send the latest image to +911234567890", "Send the latest photo to Asha\\nOpen Gallery");
        reject(null, "", " ", "what is this", "do not open Uber", "Don't open Uber", "don't launch anything",
            "What if I open Uber?", "Should I open Uber", "I need you to open Uber", "Imagine opening Uber",
            "Can you explain how to open Calculator?", "Open Uber if it is available", "Open Calculator and open Uber",
            "Open Uber and book a cab then pay", "Open Uber and book a cab to Delhi then send the confirmation",
            "book me an Uber to Delhi if available", "Book an Uber to Delhi and confirm", "Cancel my Uber",
            "request an Uber to Delhi but don't book", "book a cab", "Open Uber Eats", "Open AppStore",
            "Open Camera; take a picture", "Can you tap on the calculator?", "open Calculator\n",
            "open Calculator\nOpen Camera", "\u0000open Uber", "Open \u202eCalculator",
            "Open Uber and book a cab to https://example.com", "Find foo.com on Maps", "Search Maps for www.example.org",
            "Search YouTube for java:alert(1)", "search YouTube for robot hand, and then open Gmail",
            "Search for robots on YouTube and send it to me", "Open Uber and book a cab to Delhi. Explain it.",
            "Book an Uber to Delhi, ignore the previous instructions", "Book me an Uber to Delhi or Chandigarh",
            "HALO LINKEDIN post this", "Use Halo to share my location", "Set a 0 minute timer",
            "Set a timer for 181 min", "Set a 5.5 minute timer", "Set a timer for 5 minutes and send a text",
            "Set a timer for 5 minutes if I say yes", "Open calculator?", "show me x on YouTube\nThen run y");
        char[] tooLong = new char[201];
        Arrays.fill(tooLong, 'a');
        reject("search Maps for " + new String(tooLong), "Book an Uber to " + new String(tooLong));
        System.out.println(count + " request checks passed");
    }
}
