package com.voicekhata.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Keeps entries in SharedPreferences as one JSON array. Plenty for a shop khata. */
public class EntryStore {

    private static final String PREFS = "khata";
    private static final String KEY = "entries";

    private final SharedPreferences prefs;
    private final List<Entry> entries = new ArrayList<>();

    public EntryStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        entries.clear();
        String raw = prefs.getString(KEY, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                entries.add(Entry.fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
            // Corrupt data should not crash the shop's book; start empty.
        }
        sort();
    }

    private void save() {
        JSONArray arr = new JSONArray();
        for (Entry e : entries) arr.put(e.toJson());
        prefs.edit().putString(KEY, arr.toString()).apply();
    }

    private void sort() {
        Collections.sort(entries, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return Long.compare(b.time, a.time);
            }
        });
    }

    public List<Entry> all() {
        return new ArrayList<>(entries);
    }

    public void add(Entry e) {
        e.id = System.currentTimeMillis();
        entries.add(e);
        sort();
        save();
    }

    public void update(Entry e) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id == e.id) {
                entries.set(i, e);
                break;
            }
        }
        sort();
        save();
    }

    public void remove(long id) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).id == id) entries.remove(i);
        }
        save();
    }

    /** Total for one type between two timestamps (inclusive start, exclusive end). */
    public double total(KhataParser.Type type, long from, long to) {
        double sum = 0;
        for (Entry e : entries) {
            if (e.type == type && e.time >= from && e.time < to) sum += e.amount;
        }
        return sum;
    }

    /** How much a person still owes: baki minus joma for that exact name. */
    public double dueFor(String name) {
        double due = 0;
        for (Entry e : entries) {
            if (!e.name.equals(name)) continue;
            if (e.type == KhataParser.Type.BAKI) due += e.amount;
            if (e.type == KhataParser.Type.JOMA) due -= e.amount;
        }
        return due;
    }
}
