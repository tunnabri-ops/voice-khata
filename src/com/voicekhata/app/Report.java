package com.voicekhata.app;

import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Monthly totals and outstanding dues, worked out from the entry list.
 * Pure Java so it can be unit-tested on any JVM.
 */
public final class Report {

    private Report() {
    }

    /** Totals for one calendar month. Month is 0-based, like Calendar. */
    public static final class Month {
        public double bikri;
        public double baki;
        public double joma;
        public double khoroch;
        public int count;

        public double largest() {
            return Math.max(Math.max(bikri, baki), Math.max(joma, khoroch));
        }
    }

    public static Month month(List<Entry> entries, int year, int month) {
        long from = monthStart(year, month);
        long to = monthStart(year, month + 1);
        Month m = new Month();
        for (Entry e : entries) {
            if (e.time < from || e.time >= to) continue;
            m.count++;
            switch (e.type) {
                case BIKRI: m.bikri += e.amount; break;
                case BAKI: m.baki += e.amount; break;
                case JOMA: m.joma += e.amount; break;
                case KHOROCH: m.khoroch += e.amount; break;
            }
        }
        return m;
    }

    /** First instant of the given month; month may overflow into next year. */
    public static long monthStart(int year, int month) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month, 1);
        return c.getTimeInMillis();
    }

    /**
     * Who still owes money: name -> due (baki minus joma), only positive
     * dues, biggest first. Entries without a name cannot be chased, so
     * they are left out.
     */
    public static Map<String, Double> dues(List<Entry> entries) {
        Map<String, Double> byName = new LinkedHashMap<>();
        for (Entry e : entries) {
            if (e.name == null || e.name.isEmpty()) continue;
            double delta = 0;
            if (e.type == KhataParser.Type.BAKI) delta = e.amount;
            if (e.type == KhataParser.Type.JOMA) delta = -e.amount;
            if (delta == 0) continue;
            Double soFar = byName.get(e.name);
            byName.put(e.name, (soFar == null ? 0 : soFar) + delta);
        }
        Map<String, Double> owing = new LinkedHashMap<>();
        while (!byName.isEmpty()) {
            String bestName = null;
            double bestDue = 0;
            for (Map.Entry<String, Double> pair : byName.entrySet()) {
                if (pair.getValue() > bestDue) {
                    bestDue = pair.getValue();
                    bestName = pair.getKey();
                }
            }
            if (bestName == null) break;
            owing.put(bestName, bestDue);
            byName.remove(bestName);
        }
        return owing;
    }
}
