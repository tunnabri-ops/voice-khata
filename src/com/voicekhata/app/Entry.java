package com.voicekhata.app;

/** One khata line: who, how much, what kind, when. */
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
}
