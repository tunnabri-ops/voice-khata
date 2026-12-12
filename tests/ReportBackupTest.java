import com.voicekhata.app.Backup;
import com.voicekhata.app.Entry;
import com.voicekhata.app.KhataParser.Type;
import com.voicekhata.app.Money;
import com.voicekhata.app.Report;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * Unit tests for the monthly report, outstanding dues, backup round-trip
 * and taka formatting. Plain main() runner, same style as KhataParserTest.
 * Run with ./run-tests.sh
 */
public class ReportBackupTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String label, boolean ok) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + label);
        }
    }

    private static void checkAmount(String label, double actual, double expected) {
        check(label + " (got " + actual + ", want " + expected + ")",
                Math.abs(actual - expected) < 0.001);
    }

    private static Entry entry(long id, int year, int month, int day,
                               String name, Type type, double amount, String note) {
        Entry e = new Entry();
        e.id = id;
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month, day, 12, 0);
        e.time = c.getTimeInMillis();
        e.name = name;
        e.type = type;
        e.amount = amount;
        e.note = note;
        return e;
    }

    public static void main(String[] args) {
        List<Entry> entries = new ArrayList<>();
        // December 2026
        entries.add(entry(1, 2026, Calendar.DECEMBER, 1, "", Type.BIKRI, 2000, ""));
        entries.add(entry(2, 2026, Calendar.DECEMBER, 2, "রহিম", Type.BAKI, 500, ""));
        entries.add(entry(3, 2026, Calendar.DECEMBER, 3, "রহিম", Type.JOMA, 200, ""));
        entries.add(entry(4, 2026, Calendar.DECEMBER, 31, "", Type.KHOROCH, 750, "চাল"));
        entries.add(entry(5, 2026, Calendar.DECEMBER, 5, "করিম", Type.BAKI, 1000, ""));
        entries.add(entry(6, 2026, Calendar.DECEMBER, 6, "করিম", Type.JOMA, 1000, ""));
        // November 2026 and January 2027 must not leak into December
        entries.add(entry(7, 2026, Calendar.NOVEMBER, 30, "", Type.BIKRI, 999, ""));
        entries.add(entry(8, 2027, Calendar.JANUARY, 1, "", Type.BIKRI, 888, ""));
        // A due carried from an earlier month still counts as owing
        entries.add(entry(9, 2026, Calendar.NOVEMBER, 15, "সালাম", Type.BAKI, 300, ""));

        Report.Month dec = Report.month(entries, 2026, Calendar.DECEMBER);
        checkAmount("dec bikri", dec.bikri, 2000);
        checkAmount("dec baki", dec.baki, 1500);
        checkAmount("dec joma", dec.joma, 1200);
        checkAmount("dec khoroch", dec.khoroch, 750);
        check("dec count", dec.count == 6);
        checkAmount("dec largest", dec.largest(), 2000);

        Report.Month empty = Report.month(entries, 2025, Calendar.JUNE);
        check("empty month", empty.count == 0 && empty.largest() == 0);

        // Month boundary: last instant of Dec in, first instant of Jan out
        List<Entry> edge = new ArrayList<>();
        Entry last = entry(10, 2026, Calendar.DECEMBER, 31, "", Type.BIKRI, 10, "");
        last.time = Report.monthStart(2027, Calendar.JANUARY) - 1;
        Entry first = entry(11, 2027, Calendar.JANUARY, 1, "", Type.BIKRI, 20, "");
        first.time = Report.monthStart(2027, Calendar.JANUARY);
        edge.add(last);
        edge.add(first);
        checkAmount("month edge", Report.month(edge, 2026, Calendar.DECEMBER).bikri, 10);

        // Dues: Rahim owes 300, Salam 300, Karim settled; biggest first
        Map<String, Double> dues = Report.dues(entries);
        check("dues size", dues.size() == 2);
        checkAmount("rahim due", dues.getOrDefault("রহিম", -1.0), 300);
        checkAmount("salam due", dues.getOrDefault("সালাম", -1.0), 300);
        check("karim settled", !dues.containsKey("করিম"));

        List<Entry> owing = new ArrayList<>();
        owing.add(entry(20, 2026, Calendar.DECEMBER, 1, "ছোট", Type.BAKI, 100, ""));
        owing.add(entry(21, 2026, Calendar.DECEMBER, 1, "বড়", Type.BAKI, 900, ""));
        owing.add(entry(22, 2026, Calendar.DECEMBER, 1, "", Type.BAKI, 5000, ""));
        Map<String, Double> sorted = Report.dues(owing);
        check("dues sorted biggest first",
                "বড়".equals(sorted.keySet().iterator().next()));
        check("nameless baki left out of dues", sorted.size() == 2);

        // Backup round-trip, including awkward text
        List<Entry> original = new ArrayList<>();
        original.add(entry(101, 2026, Calendar.DECEMBER, 12, "রহিম \"দোকানদার\"",
                Type.BAKI, 500.5, "নোট\nদুই লাইন \\ ব্যাকস্ল্যাশ"));
        original.add(entry(102, 2026, Calendar.DECEMBER, 12, "", Type.BIKRI, 2000, ""));
        original.add(entry(103, 2026, Calendar.DECEMBER, 11, "করিম", Type.JOMA, 0.25, "tab\there"));

        String file = Backup.export(original);
        List<Entry> back = Backup.parse(file);
        check("round-trip count", back.size() == 3);
        check("round-trip name with quotes", back.get(0).name.equals("রহিম \"দোকানদার\""));
        check("round-trip note escapes",
                back.get(0).note.equals("নোট\nদুই লাইন \\ ব্যাকস্ল্যাশ"));
        checkAmount("round-trip amount", back.get(0).amount, 500.5);
        check("round-trip type", back.get(1).type == Type.BIKRI);
        check("round-trip id/time", back.get(2).id == 103
                && back.get(2).time == original.get(2).time);
        checkAmount("round-trip small amount", back.get(2).amount, 0.25);

        // Empty khata, bare array, and field order shuffled by hand
        check("empty backup", Backup.parse(Backup.export(new ArrayList<>())).isEmpty());
        List<Entry> bare = Backup.parse(
                "[{\"amount\":50,\"type\":\"KHOROCH\",\"name\":\"x\",\"time\":5,\"id\":9}]");
        check("bare array backup", bare.size() == 1
                && bare.get(0).type == Type.KHOROCH && bare.get(0).amount == 50);

        // Garbage is rejected, not silently imported as empty
        check("garbage rejected", rejects("hello"));
        check("no entries rejected", rejects("{\"app\":\"voice-khata\"}"));
        check("truncated rejected", rejects("{\"entries\":[{\"id\":1}"));

        // Taka formatting
        check("taka grouped bangla", Money.taka(1500).equals("৳১,৫০০"));
        check("taka zero", Money.taka(0).equals("৳০"));
        check("trim whole", Money.trim(500).equals("500"));
        check("trim decimal", Money.trim(500.5).equals("500.5"));

        System.out.println("ReportBackupTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static boolean rejects(String text) {
        try {
            Backup.parse(text);
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }
}
