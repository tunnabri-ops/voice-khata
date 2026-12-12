package com.voicekhata.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Monthly totals with a simple bar for each of the four types. */
public class ReportActivity extends Activity {

    private EntryStore store;
    private LinearLayout body;
    private TextView countLine;
    private Spinner monthSpinner;

    /** Months offered in the picker, newest first, as {year, month}. */
    private final List<int[]> months = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);
        store = new EntryStore(this);
        body = findViewById(R.id.reportBody);
        countLine = findViewById(R.id.reportCount);
        monthSpinner = findViewById(R.id.monthSpinner);

        buildMonthList();
        List<String> labels = new ArrayList<>();
        SimpleDateFormat fmt = new SimpleDateFormat("MMMM yyyy", new Locale("bn", "BD"));
        for (int[] ym : months) {
            Calendar c = Calendar.getInstance();
            c.clear();
            c.set(ym[0], ym[1], 1);
            labels.add(fmt.format(c.getTime()));
        }
        monthSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, labels));
        monthSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                showMonth(pos);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        findViewById(R.id.prevMonthButton).setOnClickListener(v -> {
            int pos = monthSpinner.getSelectedItemPosition();
            if (pos + 1 < months.size()) monthSpinner.setSelection(pos + 1);
        });
        findViewById(R.id.nextMonthButton).setOnClickListener(v -> {
            int pos = monthSpinner.getSelectedItemPosition();
            if (pos > 0) monthSpinner.setSelection(pos - 1);
        });

        showMonth(0);
    }

    /** Current month back to the oldest entry's month (at most three years). */
    private void buildMonthList() {
        Calendar cursor = Calendar.getInstance();
        cursor.set(Calendar.DAY_OF_MONTH, 1);
        long oldest = Long.MAX_VALUE;
        for (Entry e : store.all()) oldest = Math.min(oldest, e.time);
        for (int i = 0; i < 36; i++) {
            months.add(new int[]{cursor.get(Calendar.YEAR), cursor.get(Calendar.MONTH)});
            if (Report.monthStart(cursor.get(Calendar.YEAR), cursor.get(Calendar.MONTH))
                    <= oldest) {
                break;
            }
            cursor.add(Calendar.MONTH, -1);
        }
    }

    private void showMonth(int index) {
        int[] ym = months.get(index);
        Report.Month month = Report.month(store.all(), ym[0], ym[1]);
        double largest = month.largest();

        body.removeAllViews();
        addRow(R.string.month_sale, month.bikri, largest, R.color.green);
        addRow(R.string.month_baki, month.baki, largest, R.color.amber);
        addRow(R.string.month_joma, month.joma, largest, R.color.blue);
        addRow(R.string.month_expense, month.khoroch, largest, R.color.red);

        countLine.setText(month.count == 0
                ? getString(R.string.report_empty)
                : getString(R.string.report_count, banglaDigits(month.count)));
    }

    private void addRow(int labelRes, double amount, double largest, int colorRes) {
        int dp = (int) getResources().getDisplayMetrics().density;

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setPadding(0, 14 * dp, 0, 4 * dp);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(16);
        label.setTextColor(getColor(R.color.ink));
        head.addView(label, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView value = new TextView(this);
        value.setText(Money.taka(amount));
        value.setTextSize(18);
        value.setTextColor(getColor(colorRes));
        value.setGravity(Gravity.END);
        head.addView(value);
        body.addView(head);

        // Bar: a coloured slice and the empty remainder, split by weight.
        float fraction = largest > 0 ? (float) (amount / largest) : 0f;
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(getColor(R.color.line));

        View filled = new View(this);
        filled.setBackgroundColor(getColor(colorRes));
        bar.addView(filled, new LinearLayout.LayoutParams(
                0, 16 * dp, Math.max(fraction, 0.001f)));

        View rest = new View(this);
        bar.addView(rest, new LinearLayout.LayoutParams(
                0, 16 * dp, Math.max(1f - fraction, 0.001f)));
        body.addView(bar);
    }

    private String banglaDigits(int number) {
        String plain = String.valueOf(number);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            out.append(c >= '0' && c <= '9' ? (char) ('০' + (c - '0')) : c);
        }
        return out.toString();
    }
}
