import com.voicekhata.app.KhataParser;
import com.voicekhata.app.KhataParser.Result;
import com.voicekhata.app.KhataParser.Type;

/**
 * Unit tests for KhataParser. Plain main() runner (no JUnit dependency):
 * exits non-zero and prints every failure when a check does not hold.
 * Run with ./run-tests.sh
 */
public class KhataParserTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String sentence, String name, Type type, double amount) {
        Result r = KhataParser.parse(sentence);
        boolean ok = r.name.equals(name)
                && r.type == type
                && Math.abs(r.amount - amount) < 0.001;
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: \"" + sentence + "\" -> name=\"" + r.name
                    + "\" type=" + r.type + " amount=" + r.amount
                    + " (expected name=\"" + name + "\" type=" + type
                    + " amount=" + amount + ")");
        }
    }

    public static void main(String[] args) {
        // Core examples from the product spec
        check("রহিম বাকি ৫০০ টাকা", "রহিম", Type.BAKI, 500);
        check("আজ বিক্রি ২০০০", "", Type.BIKRI, 2000);
        check("করিমকে ৩০০ টাকা ধার দিলাম", "করিম", Type.BAKI, 300);
        check("আজকে খরচ ৭৫০ টাকা", "", Type.KHOROCH, 750);
        check("সালাম জমা ১০০০", "সালাম", Type.JOMA, 1000);

        // English digits and commas
        check("রহিম বাকি 500 টাকা", "রহিম", Type.BAKI, 500);
        check("বিক্রি 1,500", "", Type.BIKRI, 1500);
        check("খরচ 250", "", Type.KHOROCH, 250);

        // Bangla number words and multipliers
        check("দোকান খরচ পাঁচশো টাকা", "", Type.KHOROCH, 500);
        check("বিক্রি দুই হাজার", "", Type.BIKRI, 2000);
        check("রহিম বাকি এক হাজার পাঁচশো", "রহিম", Type.BAKI, 1500);
        check("জমা পঞ্চাশ হাজার", "", Type.JOMA, 50000);
        check("বাকি দুই লাখ", "", Type.BAKI, 200000);
        check("খরচ আড়াইশো", "", Type.KHOROCH, 250);
        check("বিক্রি ৫ হাজার", "", Type.BIKRI, 5000);
        check("বাকি বিশ টাকা", "", Type.BAKI, 20);

        // Type synonyms
        check("করিম উধার ৪০০", "করিম", Type.BAKI, 400);
        check("আজ বেচা ৯০০", "", Type.BIKRI, 900);
        check("চাল কিনলাম ১২০০ টাকা", "চাল", Type.KHOROCH, 1200);
        check("রহিম পরিশোধ ৫০০", "রহিম", Type.JOMA, 500);
        check("টাকা পেলাম ৩০০", "", Type.JOMA, 300);

        // English keywords (some phones return transliteration)
        check("Rahim baki 500 taka", "rahim", Type.BAKI, 500);
        check("sale 2000", "", Type.BIKRI, 2000);
        check("expense 300", "", Type.KHOROCH, 300);

        // Multi-word names
        check("আব্দুল করিম বাকি ৬০০", "আব্দুল করিম", Type.BAKI, 600);

        // No type keyword -> type stays null, amount still parsed
        check("রহিম ৫০০", "রহিম", null, 500);
        // No amount -> amount 0
        check("রহিম বাকি", "রহিম", Type.BAKI, 0);
        // Empty / null input
        check("", "", null, 0);
        check(null, "", null, 0);

        // Digit normalisation helper
        if ("0123456789".equals(KhataParser.normalizeDigits("০১২৩৪৫৬৭৮৯"))) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: normalizeDigits");
        }

        System.out.println("KhataParserTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
