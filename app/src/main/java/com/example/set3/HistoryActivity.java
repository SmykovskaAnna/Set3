package com.example.set3;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

public class HistoryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        List<String> hist     = MainActivity.history;
        TextView     empty    = findViewById(R.id.emptyText);
        ListView     listView = findViewById(R.id.historyList);

        if (hist.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            listView.setVisibility(View.GONE);
        } else {
            // Custom adapter: white text on dark background
            ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                    this, android.R.layout.simple_list_item_1, hist) {
                @Override
                public View getView(int position, View convertView, ViewGroup parent) {
                    View v = super.getView(position, convertView, parent);
                    ((TextView) v).setTextColor(Color.WHITE);
                    ((TextView) v).setTextSize(16f);
                    ((TextView) v).setPadding(0, 20, 0, 20);
                    return v;
                }
            };
            listView.setAdapter(adapter);
        }
    }
}
