package com.voicekhata.app;

import org.json.JSONException;
import org.json.JSONObject;

public class Entry {
    public long id;
    public long time;
    public String name;
    public double amount;
    public KhataParser.Type type;
    public String note;

    public Entry() {
        name = "";
        note = "";
        type = KhataParser.Type.BIKRI;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("time", time);
            o.put("name", name);
            o.put("amount", amount);
            o.put("type", type.name());
            o.put("note", note);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Entry fromJson(JSONObject o) {
        Entry e = new Entry();
        e.id = o.optLong("id");
        e.time = o.optLong("time");
        e.name = o.optString("name", "");
        e.amount = o.optDouble("amount", 0);
        e.note = o.optString("note", "");
        try {
            e.type = KhataParser.Type.valueOf(o.optString("type", "BIKRI"));
        } catch (IllegalArgumentException ex) {
            e.type = KhataParser.Type.BIKRI;
        }
        return e;
    }
}
