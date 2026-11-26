package com.priyankatech.payments.validation;

import java.math.BigInteger;
import java.util.Locale;
import java.util.Map;

/**
 * IBAN check using the ISO 13616 mod-97 algorithm, with country-specific lengths
 * for the markets this demo cares about (UAE, Gulf, India-corridor partners, Europe).
 */
public final class Iban {

    private static final Map<String, Integer> LENGTHS = Map.ofEntries(
            Map.entry("AE", 23), // United Arab Emirates
            Map.entry("SA", 24), // Saudi Arabia
            Map.entry("QA", 29), // Qatar
            Map.entry("BH", 22), // Bahrain
            Map.entry("KW", 30), // Kuwait
            Map.entry("OM", 23), // Oman
            Map.entry("GB", 22),
            Map.entry("DE", 22),
            Map.entry("FR", 27),
            Map.entry("NL", 18),
            Map.entry("CH", 21));

    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);

    private Iban() {
    }

    public static String normalize(String iban) {
        return iban == null ? null : iban.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    public static boolean isValid(String raw) {
        String iban = normalize(raw);
        if (iban == null || iban.length() < 15 || iban.length() > 34) {
            return false;
        }
        if (!iban.matches("[A-Z]{2}[0-9]{2}[A-Z0-9]+")) {
            return false;
        }
        Integer expected = LENGTHS.get(iban.substring(0, 2));
        if (expected != null && iban.length() != expected) {
            return false;
        }
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        StringBuilder digits = new StringBuilder(rearranged.length() * 2);
        for (char c : rearranged.toCharArray()) {
            digits.append(Character.isDigit(c) ? String.valueOf(c) : String.valueOf(c - 'A' + 10));
        }
        return new BigInteger(digits.toString()).mod(NINETY_SEVEN).intValue() == 1;
    }
}
