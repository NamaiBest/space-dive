// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.telephony.TelephonyManager;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** One foreground lookup. The caller reviews the results and chooses a recipient. */
final class PhotoContacts {
    private PhotoContacts() {}

    static final class Match {
        final String name, digits;
        Match(String name, String digits) { this.name = name; this.digits = digits; }
    }

    static String country(Context context) {
        try {
            TelephonyManager tm = context.getSystemService(TelephonyManager.class);
            String iso = tm == null ? null : tm.getSimCountryIso();
            if (iso != null && iso.length() == 2) return iso.toUpperCase(Locale.ROOT);
        } catch (SecurityException | UnsupportedOperationException ignored) {}
        return Locale.getDefault().getCountry();
    }

    private static String fold(String name) {
        if (name == null) return "";
        return Normalizer.normalize(name, Normalizer.Form.NFKC)
                .replaceAll("[\\p{Z}\\s]+", " ").trim().toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
    }

    static boolean matches(String name, String displayName) {
        String target = fold(name);
        String label = fold(displayName);
        return !target.isEmpty() && (label.equals(target)
                || (target.indexOf(' ') < 0 && label.startsWith(target + " ")));
    }

    // Run off the UI thread. Never request the complete phone book or search by number.
    static List<Match> find(Context context, String name) {
        if (name == null || name.length() > 160 || fold(name).isEmpty()
                || context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) return Collections.emptyList();
        Uri uri = Phone.CONTENT_FILTER_URI.buildUpon().appendPath(name.trim())
                .appendQueryParameter(Phone.SEARCH_DISPLAY_NAME_KEY, "1")
                .appendQueryParameter(Phone.SEARCH_PHONE_NUMBER_KEY, "0").build();
        String[] columns = {Phone.DISPLAY_NAME, Phone.NUMBER, Phone.NORMALIZED_NUMBER};
        String iso = country(context);
        LinkedHashMap<String, Match> found = new LinkedHashMap<>();
        try (Cursor c = context.getContentResolver().query(uri, columns, null, null, null)) {
            if (c == null) return Collections.emptyList();
            while (c.moveToNext()) {
                String label = c.getString(0);
                if (!matches(name, label)) continue;
                String digits = number(c.getString(1), c.getString(2), iso);
                if (digits == null) continue;
                // Duplicate provider rows for one number are one WhatsApp recipient.
                // Keep all distinct numbers, even when one label is an exact match.
                if (!found.containsKey(digits) || fold(label).equals(fold(name)))
                    found.put(digits, new Match(label, digits));
            }
        } catch (RuntimeException unavailable) {
            // Permission revocation or a closed provider must discard any partial results.
            return Collections.emptyList();
        }
        return new ArrayList<>(found.values());
    }

    private static String compact(String input) {
        if (input == null || input.length() > 96) return null;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < input.length();) {
            int ch = input.codePointAt(i);
            i += Character.charCount(ch);
            int digit = Character.digit(ch, 10);
            if (digit >= 0) out.append((char) ('0' + digit));
            else if (ch == '+' && out.length() == 0) out.append('+');
            else if (!Character.isSpaceChar(ch) && "().-‐‑–".indexOf(ch) < 0) return null;
        }
        return out.toString();
    }

    private static String international(String value) {
        if (value == null) return null;
        if (value.startsWith("+")) value = value.substring(1);
        else if (value.startsWith("00")) value = value.substring(2);
        else return null;
        if (!value.matches("[1-9][0-9]{6,14}")) return null;
        if (value.startsWith("91") && !value.matches("91[1-9][0-9]{9}")) return null;
        return value;
    }

    /** Return international digits only. Reject extensions, service codes and conflicting numbers. */
    static String number(String raw, String normalized, String countryIso) {
        String known = international(compact(normalized));
        if (raw == null || raw.trim().isEmpty()) return known;
        String dial = compact(raw);
        if (dial == null || dial.isEmpty()) return null;
        String digits = international(dial);
        if (digits == null && !dial.startsWith("+") && !dial.startsWith("00")) {
            if ("IN".equalsIgnoreCase(countryIso) && dial.matches("(?:0|91)?[6-9][0-9]{9}"))
                digits = "91" + dial.substring(dial.length() - 10);
            else if (known != null && dial.length() >= 7
                    && known.endsWith(dial.startsWith("0") ? dial.substring(1) : dial))
                digits = known;
        }
        return known == null || known.equals(digits) ? digits : null;
    }
}
