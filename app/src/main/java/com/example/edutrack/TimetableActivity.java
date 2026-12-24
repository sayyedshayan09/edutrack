package com.example.edutrack;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Timetable:
 *  - Sab log weekly timetable dekhte hain (Monday se Saturday order me).
 *  - Faculty/Admin lecture add karte hain, long-press se delete.
 */
public class TimetableActivity extends Activity {

    private static final List<String> DAYS = Arrays.asList(
            "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday");

    private FirebaseFirestore db;
    private boolean staff;

    private TextView summaryText;
    private LinearLayout formLayout;
    private EditText dayInput, timeInput, subjectInput, teacherInput;
    private Button saveButton;

    private final List<String> rows = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_timetable);

        db = FirebaseFirestore.getInstance();
        staff = Session.isStaff(this);

        summaryText = findViewById(R.id.summaryText);
        formLayout = findViewById(R.id.formLayout);
        Button toggleFormButton = findViewById(R.id.toggleFormButton);
        dayInput = findViewById(R.id.dayInput);
        timeInput = findViewById(R.id.timeInput);
        subjectInput = findViewById(R.id.subjectInput);
        teacherInput = findViewById(R.id.teacherInput);
        saveButton = findViewById(R.id.saveButton);
        ListView listView = findViewById(R.id.listView);
        Button backButton = findViewById(R.id.backButton);

        adapter = new ArrayAdapter<>(this, R.layout.list_item, rows);
        listView.setAdapter(adapter);

        if (staff) {
            toggleFormButton.setVisibility(View.VISIBLE);
            toggleFormButton.setOnClickListener(v -> formLayout.setVisibility(
                    formLayout.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            saveButton.setOnClickListener(v -> saveLecture());
            listView.setOnItemLongClickListener((parent, view, position, id) -> {
                confirmDelete(position);
                return true;
            });
        } else {
            toggleFormButton.setVisibility(View.GONE);
            formLayout.setVisibility(View.GONE);
        }

        backButton.setOnClickListener(v -> finish());
        loadTimetable();
    }

    private void loadTimetable() {
        summaryText.setText("Loading...");
        db.collection("timetable").get()
                .addOnSuccessListener(this::showList)
                .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
    }

    private int dayIndex(DocumentSnapshot doc) {
        int index = DAYS.indexOf(Session.safe(doc.getString("day")).toLowerCase(Locale.US));
        return index == -1 ? 99 : index;
    }

    private void showList(QuerySnapshot snapshot) {
        List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
        Collections.sort(docs, (a, b) -> {
            int byDay = Integer.compare(dayIndex(a), dayIndex(b));
            if (byDay != 0) {
                return byDay;
            }
            return Session.safe(a.getString("time")).compareTo(Session.safe(b.getString("time")));
        });

        rows.clear();
        ids.clear();
        for (DocumentSnapshot doc : docs) {
            rows.add(Session.safe(doc.getString("day")) + "  |  " + Session.safe(doc.getString("time")) + "\n"
                    + Session.safe(doc.getString("subject")) + "\n"
                    + "Teacher: " + Session.safe(doc.getString("teacher")));
            ids.add(doc.getId());
        }
        adapter.notifyDataSetChanged();

        if (docs.isEmpty()) {
            summaryText.setText("Timetable not added yet.");
        } else if (staff) {
            summaryText.setText("Total lectures: " + docs.size() + "\nLong-press a lecture to delete it.");
        } else {
            summaryText.setText("Weekly timetable (" + docs.size() + " lectures)");
        }
    }

    private void saveLecture() {
        String day = dayInput.getText().toString().trim();
        String time = timeInput.getText().toString().trim();
        String subject = subjectInput.getText().toString().trim();
        String teacher = teacherInput.getText().toString().trim();

        if (!DAYS.contains(day.toLowerCase(Locale.US))) {
            dayInput.setError("Write a day like Monday");
            return;
        }
        if (time.isEmpty()) {
            timeInput.setError("Enter time, e.g. 09:00 - 10:00");
            return;
        }
        if (subject.isEmpty()) {
            subjectInput.setError("Enter subject");
            return;
        }

        // "monday" -> "Monday"
        day = day.substring(0, 1).toUpperCase(Locale.US) + day.substring(1).toLowerCase(Locale.US);

        Map<String, Object> data = new HashMap<>();
        data.put("day", day);
        data.put("time", time);
        data.put("subject", subject);
        data.put("teacher", teacher);
        data.put("createdAt", System.currentTimeMillis());

        saveButton.setEnabled(false);
        db.collection("timetable").add(data)
                .addOnSuccessListener(ref -> {
                    saveButton.setEnabled(true);
                    toast("Lecture added");
                    timeInput.setText("");
                    subjectInput.setText("");
                    teacherInput.setText("");
                    loadTimetable();
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("Save failed: " + e.getMessage());
                });
    }

    private void confirmDelete(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete lecture?")
                .setMessage(rows.get(position))
                .setPositiveButton("Delete", (d, w) ->
                        db.collection("timetable").document(ids.get(position)).delete()
                                .addOnSuccessListener(x -> {
                                    toast("Deleted");
                                    loadTimetable();
                                })
                                .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage())))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
