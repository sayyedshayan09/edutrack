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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Marks and Results:
 *  - Student: apne subject-wise marks + overall percentage.
 *  - Faculty/Admin: marks upload karta hai, sabke marks dekhta hai, long-press se delete.
 */
public class MarksActivity extends Activity {

    private FirebaseFirestore db;
    private boolean staff;

    private TextView summaryText;
    private LinearLayout formLayout;
    private EditText studentEmailInput, subjectInput, examInput, obtainedInput, totalInput;
    private Button saveButton;

    private final List<String> rows = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marks);

        db = FirebaseFirestore.getInstance();
        staff = Session.isStaff(this);

        summaryText = findViewById(R.id.summaryText);
        formLayout = findViewById(R.id.formLayout);
        Button toggleFormButton = findViewById(R.id.toggleFormButton);
        studentEmailInput = findViewById(R.id.studentEmailInput);
        subjectInput = findViewById(R.id.subjectInput);
        examInput = findViewById(R.id.examInput);
        obtainedInput = findViewById(R.id.obtainedInput);
        totalInput = findViewById(R.id.totalInput);
        saveButton = findViewById(R.id.saveButton);
        ListView listView = findViewById(R.id.listView);
        Button backButton = findViewById(R.id.backButton);

        adapter = new ArrayAdapter<>(this, R.layout.list_item, rows);
        listView.setAdapter(adapter);

        if (staff) {
            toggleFormButton.setVisibility(View.VISIBLE);
            toggleFormButton.setOnClickListener(v -> formLayout.setVisibility(
                    formLayout.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            saveButton.setOnClickListener(v -> saveMarks());
            listView.setOnItemLongClickListener((parent, view, position, id) -> {
                confirmDelete(position);
                return true;
            });
        } else {
            toggleFormButton.setVisibility(View.GONE);
            formLayout.setVisibility(View.GONE);
        }

        backButton.setOnClickListener(v -> finish());
        loadMarks();
    }

    private void loadMarks() {
        summaryText.setText("Loading...");
        if (staff) {
            db.collection("marks").get()
                    .addOnSuccessListener(this::showList)
                    .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
        } else {
            db.collection("marks")
                    .whereEqualTo("studentEmail", Session.email(this))
                    .get()
                    .addOnSuccessListener(this::showList)
                    .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
        }
    }

    private double number(DocumentSnapshot doc, String field) {
        Double value = doc.getDouble(field);
        return value == null ? 0 : value;
    }

    private void showList(QuerySnapshot snapshot) {
        List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
        Collections.sort(docs, (a, b) ->
                Session.safe(a.getString("subject")).compareTo(Session.safe(b.getString("subject"))));

        rows.clear();
        ids.clear();
        double obtainedSum = 0;
        double totalSum = 0;

        for (DocumentSnapshot doc : docs) {
            double obtained = number(doc, "marksObtained");
            double total = number(doc, "totalMarks");
            obtainedSum += obtained;
            totalSum += total;

            String line = Session.safe(doc.getString("subject")) + "  ("
                    + Session.safe(doc.getString("exam")) + ")\n"
                    + String.format(Locale.US, "Marks: %.0f / %.0f", obtained, total);
            if (staff) {
                line = Session.safe(doc.getString("studentName")) + " ("
                        + Session.safe(doc.getString("studentEmail")) + ")\n" + line;
            }
            rows.add(line);
            ids.add(doc.getId());
        }
        adapter.notifyDataSetChanged();

        if (docs.isEmpty()) {
            summaryText.setText("No marks uploaded yet.");
        } else if (staff) {
            summaryText.setText("Total records: " + docs.size()
                    + "\nLong-press a record to delete it.");
        } else {
            double percent = totalSum > 0 ? obtainedSum * 100.0 / totalSum : 0;
            summaryText.setText(String.format(Locale.US,
                    "Total: %.0f / %.0f\nOverall: %.1f%%", obtainedSum, totalSum, percent));
        }
    }

    private void saveMarks() {
        final String email = studentEmailInput.getText().toString().trim().toLowerCase(Locale.US);
        final String subject = subjectInput.getText().toString().trim();
        final String exam = examInput.getText().toString().trim();
        String obtainedText = obtainedInput.getText().toString().trim();
        String totalText = totalInput.getText().toString().trim();

        if (email.isEmpty()) {
            studentEmailInput.setError("Enter student email");
            return;
        }
        if (subject.isEmpty()) {
            subjectInput.setError("Enter subject");
            return;
        }
        if (obtainedText.isEmpty()) {
            obtainedInput.setError("Enter marks");
            return;
        }
        if (totalText.isEmpty()) {
            totalInput.setError("Enter total marks");
            return;
        }

        final double obtained;
        final double total;
        try {
            obtained = Double.parseDouble(obtainedText);
            total = Double.parseDouble(totalText);
        } catch (NumberFormatException e) {
            toast("Marks must be numbers");
            return;
        }
        if (total <= 0 || obtained < 0 || obtained > total) {
            obtainedInput.setError("Marks must be between 0 and total");
            return;
        }

        saveButton.setEnabled(false);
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
                    data.put("exam", exam.isEmpty() ? "Exam" : exam);
                    data.put("marksObtained", obtained);
                    data.put("totalMarks", total);
                    data.put("uploadedBy", Session.name(this));
                    data.put("createdAt", System.currentTimeMillis());

                    db.collection("marks").add(data)
                            .addOnSuccessListener(ref -> {
                                saveButton.setEnabled(true);
                                toast("Marks saved for " + studentName);
                                obtainedInput.setText("");
                                studentEmailInput.setText("");
                                loadMarks();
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
                .setTitle("Delete marks?")
                .setMessage(rows.get(position))
                .setPositiveButton("Delete", (d, w) ->
                        db.collection("marks").document(ids.get(position)).delete()
                                .addOnSuccessListener(x -> {
                                    toast("Deleted");
                                    loadMarks();
                                })
                                .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage())))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
