// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.*;

/** The models an account offers, with names people know and the older ones kept apart. No Android classes. */
final class Models {
    static final class Item {
        final String id, name, note;
        boolean older;
        Item(String id, String name, String note) {
            this.id = id;
            // GPT-6 Sol, however the service spells it.
            this.name = clean(name, 48).isEmpty() ? pretty(id) : clean(name, 48).replaceFirst("^(GPT-[0-9.]+)-", "$1 ");
            this.note = clean(note, 110);
            older = this.note.matches("(?i)(previous|legacy|older)\\b.*");
        }
    }
    private Models() { }

    static boolean valid(String id) { return id != null && id.matches("[A-Za-z0-9._-]{1,100}"); }

    private static String clean(String s, int most) {
        s = s == null || s.equals("null") ? "" : s.replaceAll("[\\p{Cc}\\p{Cf}\\s]+", " ").trim();
        return s.length() > most ? s.substring(0, most - 1).trim() + "…" : s;
    }

    /** claude-opus-5-6 is Claude Opus 5.6, and gpt-5.5-mini is GPT-5.5 Mini. */
    static String pretty(String id) {
        String s = id.replaceFirst("-(20\\d{6}|latest)$", "").replaceAll("(?<=[-a-z]\\d{1,2})-(?=\\d{1,2}(-|$))", ".");
        StringBuilder b = new StringBuilder();
        for (String part : s.split("-")) {
            if (part.isEmpty()) continue;
            boolean gpt = part.equalsIgnoreCase("gpt");
            if (b.length() > 0) b.append(b.toString().equals("GPT") ? "-" : " ");
            b.append(gpt ? "GPT" : Character.toUpperCase(part.charAt(0)) + part.substring(1));
        }
        return b.toString();
    }

    private static final String[] FAMILIES = {"opus", "sonnet", "haiku", "fable"};
    private static final String[] NOTES = {"Careful with long tasks", "Faster, and costs less", "Fastest, and costs the least", "Most capable, and costs the most"};

    static String family(String id) {
        for (String f : FAMILIES) if (id.contains(f)) return f;
        return "";
    }
    static String note(String id) {
        for (int i = 0; i < FAMILIES.length; i++) if (id.contains(FAMILIES[i])) return NOTES[i];
        return "";
    }

    /** Anthropic lists every version, newest first. The newest of each family leads, and the rest are older. */
    static List<Item> claude(List<Item> all) {
        List<Item> lead = new ArrayList<>(), rest = new ArrayList<>();
        for (String f : FAMILIES) for (Item i : all) if (family(i.id).equals(f)) { lead.add(i); break; }
        for (Item i : all) if (!lead.contains(i)) { i.older = true; rest.add(i); }
        // An account with none of these still has a list to choose from.
        if (lead.isEmpty()) for (Item i : rest) i.older = false;
        lead.addAll(rest);
        return lead;
    }
}
