package com.voicekhata.app;

import java.util.Locale;

/** Taka formatting shared by the screen and the reminder notification. */
public final class Money {

    private Money() {
    }

    /** "৳১,৫০০" style: taka sign, grouped, Bangla digits. */
    public static String taka(double amount) {
        String grouped = String.format(Locale.US, "%,.0f", amount);
        StringBuilder out = new StringBuilder("৳");
        for (int i = 0; i < grouped.length(); i++) {
            char c = grouped.charAt(i);
            out.append(c >= '0' && c <= '9' ? (char) ('০' + (c - '0')) : c);
        }
        return out.toString();
    }

    /** Plain number without a trailing ".0", for form fields and CSV. */
    public static String trim(double amount) {
        if (amount == Math.floor(amount)) return String.valueOf((long) amount);
        return String.valueOf(amount);
    }
}
