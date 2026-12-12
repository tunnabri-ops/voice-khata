package com.voicekhata.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses a spoken Bangla khata (account book) sentence into an entry.
 *
 * Examples:
 *   "রহিম বাকি ৫০০ টাকা"        -> name=রহিম, type=BAKI,   amount=500
 *   "আজ বিক্রি ২০০০"            -> name="",   type=BIKRI,  amount=2000
 *   "করিমকে ৩০০ টাকা ধার দিলাম"  -> name=করিম, type=BAKI,   amount=300
 *   "দোকান খরচ পাঁচশো টাকা"     -> name="",   type=KHOROCH, amount=500
 *   "সালাম জমা ১ হাজার"         -> name=সালাম, type=JOMA,  amount=1000
 *
 * Pure Java (no Android imports) so it can be unit-tested on any JVM.
 */
public final class KhataParser {

    public enum Type {
        BAKI,    // বাকি — credit given to a customer
        BIKRI,   // বিক্রি — sale
        KHOROCH, // খরচ — expense
        JOMA     // জমা — payment received
    }

    public static final class Result {
        public final String name;      // may be ""
        public final Type type;        // may be null if no keyword was heard
        public final double amount;    // 0 if no amount was heard
        public final String raw;       // original sentence

        Result(String name, Type type, double amount, String raw) {
            this.name = name;
            this.type = type;
            this.amount = amount;
            this.raw = raw;
        }

        public boolean hasAmount() {
            return amount > 0;
        }
    }

    private static final Map<String, Type> TYPE_KEYWORDS = new HashMap<>();
    static {
        for (String w : new String[]{"বাকি", "ধার", "উধার", "baki", "dhar"}) {
            TYPE_KEYWORDS.put(w, Type.BAKI);
        }
        for (String w : new String[]{"বিক্রি", "বিক্রয়", "বেচা", "বেচলাম", "bikri", "sale", "sold"}) {
            TYPE_KEYWORDS.put(w, Type.BIKRI);
        }
        for (String w : new String[]{"খরচ", "কেনা", "কিনলাম", "কিনেছি", "khoroch", "expense", "cost"}) {
            TYPE_KEYWORDS.put(w, Type.KHOROCH);
        }
        for (String w : new String[]{"জমা", "পরিশোধ", "ফেরত", "পেলাম", "পেয়েছি", "joma", "deposit", "paid"}) {
            TYPE_KEYWORDS.put(w, Type.JOMA);
        }
    }

    /** Words that carry no name/amount meaning and are dropped. */
    private static final java.util.Set<String> FILLER = new java.util.HashSet<>();
    static {
        for (String w : new String[]{
                "টাকা", "টাকার", "আজ", "আজকে", "এখন", "দিলাম", "দিয়েছি", "নিলাম",
                "হলো", "হয়েছে", "করে", "এর", "কে", "টা", "টি", "মোট", "সব",
                "দোকান", "দোকানে", "দোকানের", "taka", "tk", "today"}) {
            FILLER.add(w);
        }
    }

    /** Bangla number words (values below 100) used in speech. */
    private static final Map<String, Double> NUMBER_WORDS = new HashMap<>();
    static {
        Object[][] words = {
                {"এক", 1}, {"দুই", 2}, {"তিন", 3}, {"চার", 4}, {"পাঁচ", 5},
                {"ছয়", 6}, {"সাত", 7}, {"আট", 8}, {"নয়", 9}, {"দশ", 10},
                {"এগারো", 11}, {"বারো", 12}, {"তেরো", 13}, {"চৌদ্দ", 14}, {"পনেরো", 15},
                {"ষোলো", 16}, {"সতেরো", 17}, {"আঠারো", 18}, {"উনিশ", 19}, {"বিশ", 20},
                {"ত্রিশ", 30}, {"চল্লিশ", 40}, {"পঞ্চাশ", 50}, {"ষাট", 60},
                {"সত্তর", 70}, {"আশি", 80}, {"নব্বই", 90},
                {"আড়াই", 2.5}, {"দেড়", 1.5}, {"সাড়ে", 0.5},
        };
        for (Object[] w : words) {
            NUMBER_WORDS.put((String) w[0], ((Number) w[1]).doubleValue());
        }
    }

    /** Multipliers: শো/শত = 100, হাজার = 1000, লাখ = 100000, কোটি = 10000000. */
    private static final Map<String, Double> MULTIPLIERS = new HashMap<>();
    static {
        MULTIPLIERS.put("শো", 100.0);
        MULTIPLIERS.put("শত", 100.0);
        MULTIPLIERS.put("হাজার", 1000.0);
        MULTIPLIERS.put("লাখ", 100000.0);
        MULTIPLIERS.put("লক্ষ", 100000.0);
        MULTIPLIERS.put("কোটি", 10000000.0);
        MULTIPLIERS.put("hundred", 100.0);
        MULTIPLIERS.put("thousand", 1000.0);
        MULTIPLIERS.put("lakh", 100000.0);
    }

    private KhataParser() {
    }

    /** Converts Bangla digits (০-৯) to ASCII digits. */
    public static String normalizeDigits(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '০' && c <= '৯') {
                out.append((char) ('0' + (c - '০')));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static Result parse(String sentence) {
        String raw = sentence == null ? "" : sentence.trim();
        String normalized = normalizeDigits(raw)
                .replace(",", "")
                .replace("।", " ")
                .replace(".", " ")
                .toLowerCase();
        String[] tokens = normalized.split("\\s+");

        Type type = null;
        List<String> nameTokens = new ArrayList<>();
        double amount = 0;
        double pending = 0;      // last plain number seen, awaiting a multiplier
        boolean havePending = false;

        for (String token : tokens) {
            if (token.isEmpty()) continue;

            Type t = TYPE_KEYWORDS.get(token);
            if (t != null) {
                if (type == null) type = t;
                continue;
            }
            if (FILLER.contains(token)) continue;

            Double multiplier = MULTIPLIERS.get(token);
            if (multiplier != null) {
                double base = havePending ? pending : 1;
                amount += base * multiplier;
                pending = 0;
                havePending = false;
                continue;
            }

            Double wordNumber = numberWordValue(token);
            if (wordNumber != null) {
                if (havePending) amount += pending;
                pending = wordNumber;
                havePending = true;
                continue;
            }

            Double digitNumber = digitValue(token);
            if (digitNumber != null) {
                if (havePending) amount += pending;
                pending = digitNumber;
                havePending = true;
                continue;
            }

            // Anything else is treated as (part of) a name.
            nameTokens.add(stripNameSuffix(token));
        }
        if (havePending) amount += pending;

        StringBuilder name = new StringBuilder();
        for (String n : nameTokens) {
            if (n.isEmpty()) continue;
            if (name.length() > 0) name.append(' ');
            name.append(n);
        }
        return new Result(name.toString(), type, amount, raw);
    }

    /**
     * Value of a Bangla number word, including fused forms like পাঁচশো (500)
     * and দুইহাজার (2000). Returns null when the token is not a number word.
     */
    private static Double numberWordValue(String token) {
        Double direct = NUMBER_WORDS.get(token);
        if (direct != null) return direct;
        for (Map.Entry<String, Double> m : MULTIPLIERS.entrySet()) {
            String suffix = m.getKey();
            if (token.length() > suffix.length() && token.endsWith(suffix)) {
                String head = token.substring(0, token.length() - suffix.length());
                Double headValue = NUMBER_WORDS.get(head);
                if (headValue != null) return headValue * m.getValue();
                Double headDigits = digitValue(head);
                if (headDigits != null) return headDigits * m.getValue();
            }
        }
        return null;
    }

    /** Parses a pure digit token like "500" or "1500"; null otherwise. */
    private static Double digitValue(String token) {
        if (token.isEmpty()) return null;
        for (int i = 0; i < token.length(); i++) {
            if (!Character.isDigit(token.charAt(i))) return null;
        }
        try {
            return Double.parseDouble(token);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** "করিমকে" -> "করিম", "রহিমের" -> "রহিম" (only for reasonably long names). */
    private static String stripNameSuffix(String token) {
        if (token.length() > 4 && token.endsWith("কে")) {
            return token.substring(0, token.length() - 2);
        }
        if (token.length() > 4 && token.endsWith("এর")) {
            return token.substring(0, token.length() - 2);
        }
        return token;
    }

    /** Bangla label for a type, e.g. BAKI -> "বাকি". */
    public static String label(Type type) {
        if (type == null) return "";
        switch (type) {
            case BAKI: return "বাকি";
            case BIKRI: return "বিক্রি";
            case KHOROCH: return "খরচ";
            case JOMA: return "জমা";
            default: return "";
        }
    }
}
