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
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Attendance:
 *  - Student: apni attendance list + percentage dekhta hai.
 *  - Faculty/Admin: student ki email daal ke Present/Absent mark karta hai, sab records dekhta hai,
 *    long-press karke record delete kar sakta hai.
 */
public class AttendanceActivity extends Activity {

    private FirebaseFirestore db;
    private boolean staff;

    private TextView summaryText;
    private LinearLayout formLayout;
    private EditText studentEmailInput, subjectInput, dateInput;
    private RadioButton presentRadio;
    private Button saveButton;

    private final List<String> rows = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendance);

        db = FirebaseFirestore.getInstance();
        staff = Session.isStaff(this);

        summaryText = findViewById(R.id.summaryText);
        formLayout = findViewById(R.id.formLayout);
        Button toggleFormButton = findViewById(R.id.toggleFormButton);
        studentEmailInput = findViewById(R.id.studentEmailInput);
        subjectInput = findViewById(R.id.subjectInput);
        dateInput = findViewById(R.id.dateInput);
        presentRadio = findViewById(R.id.presentRadio);
        saveButton = findViewById(R.id.saveButton);
        ListView listView = findViewById(R.id.listView);
        Button backButton = findViewById(R.id.backButton);

        adapter = new ArrayAdapter<>(this, R.layout.list_item, rows);
        listView.setAdapter(adapter);

        dateInput.setText(Session.today());

        if (staff) {
            toggleFormButton.setVisibility(View.VISIBLE);
            toggleFormButton.setOnClickListener(v -> formLayout.setVisibility(
                    formLayout.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            saveButton.setOnClickListener(v -> saveAttendance());
            listView.setOnItemLongClickListener((parent, view, position, id) -> {
                confirmDelete(position);
                return true;
            });
        } else {
            toggleFormButton.setVisibility(View.GONE);
            formLayout.setVisibility(View.GONE);
        }

        backButton.setOnClickListener(v -> finish());
        loadAttendance();
    }

    private void loadAttendance() {
        summaryText.setText("Loading...");
        if (staff) {
            db.collection("attendance").get()
                    .addOnSuccessListener(this::showList)
                    .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
        } else {
            db.collection("attendance")
                    .whereEqualTo("studentEmail", Session.email(this))
                    .get()
                    .addOnSuccessListener(this::showList)
                    .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
        }
    }

    private void showList(QuerySnapshot snapshot) {
        List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
        // Nayi date upar
        Collections.sort(docs, (a, b) ->
                Session.safe(b.getString("date")).compareTo(Session.safe(a.getString("date"))));

        rows.clear();
        ids.clear();
        int present = 0;

        for (DocumentSnapshot doc : docs) {
            String status = Session.safe(doc.getString("status"));
            if (status.equalsIgnoreCase("Present")) {
                present++;
            }
            String line = Session.safe(doc.getString("date")) + "  -  "
                    + Session.safe(doc.getString("subject")) + "\n"
                    + "Status: " + status;
            if (staff) {
                line = Session.safe(doc.getString("studentName")) + " ("
                        + Session.safe(doc.getString("studentEmail")) + ")\n" + line;
            }
            rows.add(line);
            ids.add(doc.getId());
        }
        adapter.notifyDataSetChanged();

        int total = docs.size();
        if (total == 0) {
            summaryText.setText("No attendance records yet.");
        } else if (staff) {
            summaryText.setText("Total records: " + total
                    + "\nLong-press a record to delete it.");
        } else {
            double percent = present * 100.0 / total;
            summaryText.setText(String.format(Locale.US,
                    "Present: %d / %d lectures\nAttendance: %.1f%%", present, total, percent));
        }
    }

    private void saveAttendance() {
        final String email = studentEmailInput.getText().toString().trim().toLowerCase(Locale.US);
        final String subject = subjectInput.getText().toString().trim();
        final String date = dateInput.getText().toString().trim();
        final String status = presentRadio.isChecked() ? "Present" : "Absent";

        if (email.isEmpty()) {
            studentEmailInput.setError("Enter student email");
            return;
        }
        if (subject.isEmpty()) {
            subjectInput.setError("Enter subject");
            return;
        }
        if (date.isEmpty()) {
            dateInput.setError("Enter date");
            return;
        }

        saveButton.setEnabled(false);
        // Pehle check karo ki ye student registered hai ya nahi
        db.collection("users").whereEqualTo("email", email).limit(1).get()
                .addOnSuccessListener(users -> {
                    if (users.isEmpty()) {
                        saveButton.setEnabled(true);
                        studentEmailInput.setError("No registered student with this email");
                        return;
                    }
                    String studentName = Session.safe(users.getDocuments().get(0).getString("name"));

                    Map<String, Object> data = new HashMap<>();
                    data.put("studentEmail", email);
                    data.put("studentName", studentName);
                    data.put("subject", subject);
                    data.put("date", date);
                    data.put("status", status);
                    data.put("markedBy", Session.name(this));
                    data.put("createdAt", System.currentTimeMillis());

                    db.collection("attendance").add(data)
                            .addOnSuccessListener(ref -> {
                                saveButton.setEnabled(true);
                                toast("Attendance saved: " + studentName + " - " + status);
                                studentEmailInput.setText("");
                                loadAttendance();
                            })
                            .addOnFailureListener(e -> {
                                saveButton.setEnabled(true);
                                toast("Save failed: " + e.getMessage());
                            });
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("Error: " + e.getMessage());
                });
    }

    private void confirmDelete(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete record?")
                .setMessage(rows.get(position))
                .setPositiveButton("Delete", (d, w) ->
                        db.collection("attendance").document(ids.get(position)).delete()
                                .addOnSuccessListener(x -> {
                                    toast("Deleted");
                                    loadAttendance();
                                })
                                .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage())))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
