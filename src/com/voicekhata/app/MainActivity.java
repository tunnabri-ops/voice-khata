package com.voicekhata.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_VOICE = 10;
    private static final int REQ_MIC = 11;

    private EntryStore store;
    private EntryAdapter adapter;
    private List<Entry> visible = new ArrayList<>();
    private String searchText = "";

    private TextView sumSale, sumBaki, sumJoma, sumExpense, emptyView;
    private ListView entryList;

    private static final KhataParser.Type[] TYPES = {
            KhataParser.Type.BAKI, KhataParser.Type.BIKRI,
            KhataParser.Type.JOMA, KhataParser.Type.KHOROCH
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new EntryStore(this);

        TextView dateLine = findViewById(R.id.dateLine);
        dateLine.setText(new SimpleDateFormat("EEEE, d MMMM yyyy", new Locale("bn", "BD"))
                .format(Calendar.getInstance().getTime()));

        sumSale = findViewById(R.id.sumSale);
        sumBaki = findViewById(R.id.sumBaki);
        sumJoma = findViewById(R.id.sumJoma);
        sumExpense = findViewById(R.id.sumExpense);
        emptyView = findViewById(R.id.emptyView);
        entryList = findViewById(R.id.entryList);

        adapter = new EntryAdapter();
        entryList.setAdapter(adapter);
        entryList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                showEntryDialog(visible.get(pos), null);
            }
        });
        entryList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int pos, long id) {
                confirmDelete(visible.get(pos));
                return true;
            }
        });

        findViewById(R.id.micButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startVoice();
            }
        });
        findViewById(R.id.manualButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEntryDialog(null, null);
            }
        });
        findViewById(R.id.exportButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportCsv();
            }
        });

        EditText searchBox = findViewById(R.id.searchBox);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                searchText = s.toString().trim();
                refresh();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        refresh();
    }

    // ---------- voice ----------

    private void startVoice() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast(getString(R.string.voice_unavailable));
            showEntryDialog(null, null);
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.speak_hint));
        try {
            startActivityForResult(intent, REQ_VOICE);
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.voice_unavailable));
            showEntryDialog(null, null);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoice();
            } else {
                toast(getString(R.string.mic_permission));
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_VOICE) return;
        ArrayList<String> heard = data == null ? null
                : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (resultCode != RESULT_OK || heard == null || heard.isEmpty()) {
            toast(getString(R.string.voice_failed));
            return;
        }
        String sentence = heard.get(0);
        KhataParser.Result parsed = KhataParser.parse(sentence);

        Entry draft = new Entry();
        draft.name = parsed.name;
        draft.amount = parsed.amount;
        draft.type = parsed.type != null ? parsed.type : KhataParser.Type.BAKI;
        draft.note = sentence;
        draft.time = System.currentTimeMillis();
        showEntryDialog(draft, getString(R.string.heard, sentence));
    }

    // ---------- entry form ----------

    /**
     * Shows the add/edit form. A null entry means a fresh manual entry;
     * an entry with id 0 is a voice draft that has not been saved yet.
     */
    private void showEntryDialog(final Entry existing, String heardLine) {
        final boolean isNew = existing == null || existing.id == 0;

        android.widget.LinearLayout form = new android.widget.LinearLayout(this);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, 0);

        if (heardLine != null) {
            TextView heard = new TextView(this);
            heard.setText(heardLine);
            heard.setTextSize(15);
            form.addView(heard);
        }

        final Spinner typeSpinner = new Spinner(this);
        String[] labels = new String[TYPES.length];
        for (int i = 0; i < TYPES.length; i++) labels[i] = KhataParser.label(TYPES[i]);
        typeSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, labels));
        form.addView(typeSpinner);

        final EditText nameField = new EditText(this);
        nameField.setHint(R.string.name_hint);
        nameField.setTextSize(18);
        form.addView(nameField);

        final EditText amountField = new EditText(this);
        amountField.setHint(R.string.amount_hint);
        amountField.setTextSize(20);
        amountField.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(amountField);

        final EditText noteField = new EditText(this);
        noteField.setHint(R.string.note_hint);
        noteField.setTextSize(15);
        form.addView(noteField);

        if (existing != null) {
            nameField.setText(existing.name);
            if (existing.amount > 0) amountField.setText(trimAmount(existing.amount));
            noteField.setText(existing.note);
            for (int i = 0; i < TYPES.length; i++) {
                if (TYPES[i] == existing.type) typeSpinner.setSelection(i);
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(heardLine != null ? R.string.confirm_entry
                        : (isNew ? R.string.new_entry : R.string.edit_entry))
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null);
        if (!isNew) {
            builder.setNeutralButton(R.string.delete, null);
        }
        final AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double amount = parseAmountField(amountField.getText().toString());
                if (amount <= 0) {
                    amountField.setError(getString(R.string.amount_needed));
                    return;
                }
                Entry e = existing != null ? existing : new Entry();
                e.name = nameField.getText().toString().trim();
                e.amount = amount;
                e.type = TYPES[typeSpinner.getSelectedItemPosition()];
                e.note = noteField.getText().toString().trim();
                if (e.time == 0) e.time = System.currentTimeMillis();
                if (isNew) store.add(e); else store.update(e);
                dialog.dismiss();
                toast(getString(R.string.saved));
                refresh();
            }
        });
        if (!isNew) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    confirmDelete(existing);
                }
            });
        }
    }

    private void confirmDelete(final Entry e) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_confirm)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    store.remove(e.id);
                    toast(getString(R.string.deleted));
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------- list and totals ----------

    private void refresh() {
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        long from = start.getTimeInMillis();
        long to = from + 24L * 60 * 60 * 1000;

        sumSale.setText(taka(store.total(KhataParser.Type.BIKRI, from, to)));
        sumBaki.setText(taka(store.total(KhataParser.Type.BAKI, from, to)));
        sumJoma.setText(taka(store.total(KhataParser.Type.JOMA, from, to)));
        sumExpense.setText(taka(store.total(KhataParser.Type.KHOROCH, from, to)));

        visible = new ArrayList<>();
        for (Entry e : store.all()) {
            if (searchText.isEmpty() || e.name.contains(searchText)
                    || e.note.contains(searchText)) {
                visible.add(e);
            }
        }
        emptyView.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        entryList.setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private class EntryAdapter extends BaseAdapter {
        private final SimpleDateFormat dateFmt =
                new SimpleDateFormat("d MMM, h:mm a", new Locale("bn", "BD"));

        @Override public int getCount() { return visible.size(); }
        @Override public Object getItem(int pos) { return visible.get(pos); }
        @Override public long getItemId(int pos) { return visible.get(pos).id; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) {
                row = LayoutInflater.from(MainActivity.this)
                        .inflate(R.layout.item_entry, parent, false);
            }
            Entry e = visible.get(pos);
            TextView title = row.findViewById(R.id.itemTitle);
            TextView sub = row.findViewById(R.id.itemSub);
            TextView amount = row.findViewById(R.id.itemAmount);

            String label = KhataParser.label(e.type);
            title.setText(e.name.isEmpty() ? label : e.name + " — " + label);

            StringBuilder subText = new StringBuilder(dateFmt.format(e.time));
            if (!e.name.isEmpty()) {
                double due = store.dueFor(e.name);
                if (due > 0) {
                    subText.append("  ·  ").append(getString(R.string.due, taka(due)));
                }
            }
            if (!e.note.isEmpty()) subText.append("  ·  ").append(e.note);
            sub.setText(subText.toString());

            amount.setText(taka(e.amount));
            amount.setTextColor(getColor(colorFor(e.type)));
            return row;
        }
    }

    private int colorFor(KhataParser.Type type) {
        switch (type) {
            case BAKI: return R.color.amber;
            case JOMA: return R.color.blue;
            case KHOROCH: return R.color.red;
            default: return R.color.green;
        }
    }

    // ---------- export ----------

    private void exportCsv() {
        StringBuilder csv = new StringBuilder("date,name,type,amount,note\n");
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        for (Entry e : store.all()) {
            csv.append(fmt.format(e.time)).append(',')
                    .append(csvCell(e.name)).append(',')
                    .append(KhataParser.label(e.type)).append(',')
                    .append(trimAmount(e.amount)).append(',')
                    .append(csvCell(e.note)).append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_SUBJECT, "voice-khata.csv");
        send.putExtra(Intent.EXTRA_TEXT, csv.toString());
        startActivity(Intent.createChooser(send, getString(R.string.export_csv)));
    }

    private String csvCell(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    // ---------- small helpers ----------

    private double parseAmountField(String text) {
        try {
            return Double.parseDouble(KhataParser.normalizeDigits(text.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String trimAmount(double amount) {
        if (amount == Math.floor(amount)) return String.valueOf((long) amount);
        return String.valueOf(amount);
    }

    /** "৳১,৫০০" style: taka sign, grouped, Bangla digits. */
    private String taka(double amount) {
        String grouped = String.format(Locale.US, "%,.0f", amount);
        StringBuilder out = new StringBuilder("৳");
        for (int i = 0; i < grouped.length(); i++) {
            char c = grouped.charAt(i);
            out.append(c >= '0' && c <= '9' ? (char) ('০' + (c - '0')) : c);
        }
        return out.toString();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
