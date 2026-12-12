package com.voicekhata.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Backup file format: one JSON document the shopkeeper can keep anywhere
 * (file manager, WhatsApp, email) and bring back with import.
 *
 * {"app":"voice-khata","version":1,"entries":[{...}, ...]}
 *
 * Written and read by hand instead of org.json so the round-trip can be
 * unit-tested on a desktop JVM. The reader is forgiving about whitespace
 * and field order, and also accepts a bare entries array.
 */
public final class Backup {

    private Backup() {
    }

    public static String export(List<Entry> entries) {
        StringBuilder out = new StringBuilder();
        out.append("{\"app\":\"voice-khata\",\"version\":1,\"entries\":[");
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (i > 0) out.append(',');
            out.append("\n{\"id\":").append(e.id)
                    .append(",\"time\":").append(e.time)
                    .append(",\"name\":").append(quote(e.name))
                    .append(",\"amount\":").append(Money.trim(e.amount))
                    .append(",\"type\":").append(quote(e.type.name()))
                    .append(",\"note\":").append(quote(e.note))
                    .append('}');
        }
        if (!entries.isEmpty()) out.append('\n');
        out.append("]}\n");
        return out.toString();
    }

    /**
     * Parses a backup file back into entries.
     *
     * @throws IllegalArgumentException if the text is not a khata backup
     */
    public static List<Entry> parse(String text) {
        if (text == null) throw new IllegalArgumentException("empty backup");
        Reader r = new Reader(text);
        List<Entry> entries = new ArrayList<>();
        r.skipSpace();
        if (r.peek() == '[') {
            readEntries(r, entries);
        } else if (r.peek() == '{') {
            r.expect('{');
            boolean foundEntries = false;
            r.skipSpace();
            if (r.peek() != '}') {
                while (true) {
                    String key = r.readString();
                    r.expect(':');
                    if ("entries".equals(key)) {
                        readEntries(r, entries);
                        foundEntries = true;
                    } else {
                        r.skipValue();
                    }
                    r.skipSpace();
                    if (r.peek() == ',') {
                        r.next();
                    } else {
                        break;
                    }
                }
            }
            r.expect('}');
            if (!foundEntries) {
                throw new IllegalArgumentException("no entries in backup");
            }
        } else {
            throw new IllegalArgumentException("not a backup file");
        }
        return entries;
    }

    private static void readEntries(Reader r, List<Entry> entries) {
        r.expect('[');
        r.skipSpace();
        if (r.peek() == ']') {
            r.next();
            return;
        }
        while (true) {
            entries.add(readEntry(r));
            r.skipSpace();
            if (r.peek() == ',') {
                r.next();
            } else {
                break;
            }
        }
        r.expect(']');
    }

    private static Entry readEntry(Reader r) {
        Entry e = new Entry();
        r.expect('{');
        r.skipSpace();
        if (r.peek() != '}') {
            while (true) {
                String key = r.readString();
                r.expect(':');
                switch (key) {
                    case "id": e.id = (long) r.readNumber(); break;
                    case "time": e.time = (long) r.readNumber(); break;
                    case "amount": e.amount = r.readNumber(); break;
                    case "name": e.name = r.readString(); break;
                    case "note": e.note = r.readString(); break;
                    case "type":
                        try {
                            e.type = KhataParser.Type.valueOf(r.readString());
                        } catch (IllegalArgumentException unknown) {
                            e.type = KhataParser.Type.BIKRI;
                        }
                        break;
                    default: r.skipValue(); break;
                }
                r.skipSpace();
                if (r.peek() == ',') {
                    r.next();
                } else {
                    break;
                }
            }
        }
        r.expect('}');
        if (e.name == null) e.name = "";
        if (e.note == null) e.note = "";
        return e;
    }

    private static String quote(String s) {
        if (s == null) s = "";
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
            }
        }
        return out.append('"').toString();
    }

    /** Minimal JSON reader: just enough for the backup format. */
    private static final class Reader {
        private final String text;
        private int pos;

        Reader(String text) {
            this.text = text;
        }

        void skipSpace() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
        }

        char peek() {
            skipSpace();
            if (pos >= text.length()) throw new IllegalArgumentException("unexpected end");
            return text.charAt(pos);
        }

        char next() {
            char c = peek();
            pos++;
            return c;
        }

        void expect(char c) {
            if (next() != c) throw new IllegalArgumentException("expected " + c);
        }

        String readString() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') return out.toString();
                if (c != '\\') {
                    out.append(c);
                    continue;
                }
                if (pos >= text.length()) break;
                char esc = text.charAt(pos++);
                switch (esc) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'u':
                        if (pos + 4 > text.length()) {
                            throw new IllegalArgumentException("bad unicode escape");
                        }
                        out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                        pos += 4;
                        break;
                    default: out.append(esc); break;
                }
            }
            throw new IllegalArgumentException("unterminated string");
        }

        double readNumber() {
            skipSpace();
            int start = pos;
            while (pos < text.length()
                    && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0) {
                pos++;
            }
            if (start == pos) throw new IllegalArgumentException("expected a number");
            try {
                return Double.parseDouble(text.substring(start, pos));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("bad number");
            }
        }

        void skipValue() {
            char c = peek();
            if (c == '"') {
                readString();
            } else if (c == '{' || c == '[') {
                char close = c == '{' ? '}' : ']';
                next();
                skipSpace();
                if (peek() == close) {
                    next();
                    return;
                }
                while (true) {
                    if (c == '{') {
                        readString();
                        expect(':');
                    }
                    skipValue();
                    skipSpace();
                    if (peek() == ',') {
                        next();
                    } else {
                        break;
                    }
                }
                expect(close);
            } else {
                // number, true, false, null: read up to the next separator
                while (pos < text.length()
                        && ",}] \t\n\r".indexOf(text.charAt(pos)) < 0) {
                    pos++;
                }
            }
        }
    }
}
