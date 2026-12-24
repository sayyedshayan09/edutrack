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
import java.util.Map;

/**
 * Leave Requests:
 *  - Student: leave apply karta hai (from, to, reason) aur apni requests ka status dekhta hai.
 *  - Faculty/Admin: saari requests dekhte hain, tap karke Approve / Reject karte hain.
 */
public class LeaveActivity extends Activity {

    private FirebaseFirestore db;
    private boolean staff;

    private TextView summaryText;
    private LinearLayout formLayout;
    private EditText fromDateInput, toDateInput, reasonInput;
    private Button saveButton;

    private final List<String> rows = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leave);

        db = FirebaseFirestore.getInstance();
        staff = Session.isStaff(this);

        summaryText = findViewById(R.id.summaryText);
        formLayout = findViewById(R.id.formLayout);
        Button toggleFormButton = findViewById(R.id.toggleFormButton);
        fromDateInput = findViewById(R.id.fromDateInput);
        toDateInput = findViewById(R.id.toDateInput);
        reasonInput = findViewById(R.id.reasonInput);
        saveButton = findViewById(R.id.saveButton);
        ListView listView = findViewById(R.id.listView);
        Button backButton = findViewById(R.id.backButton);

        adapter = new ArrayAdapter<>(this, R.layout.list_item, rows);
        listView.setAdapter(adapter);

        fromDateInput.setText(Session.today());
        toDateInput.setText(Session.today());

        if (staff) {
            // Staff leave apply nahi karta, sirf approve/reject
            toggleFormButton.setVisibility(View.GONE);
            formLayout.setVisibility(View.GONE);
            listView.setOnItemClickListener((parent, view, position, id) -> decide(position));
        } else {
            toggleFormButton.setVisibility(View.VISIBLE);
            toggleFormButton.setOnClickListener(v -> formLayout.setVisibility(
                    formLayout.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            saveButton.setOnClickListener(v -> applyLeave());
        }

        backButton.setOnClickListener(v -> finish());
        loadLeaves();
    }

    private void loadLeaves() {
        summaryText.setText("Loading...");
        if (staff) {
            db.collection("leaves").get()
                    .addOnSuccessListener(this::showList)
                    .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
        } else {
            db.collection("leaves")
                    .whereEqualTo("studentUid", Session.uid(this))
                    .get()
                    .addOnSuccessListener(this::showList)
                    .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
        }
    }

    private long time(DocumentSnapshot doc) {
        Long value = doc.getLong("createdAt");
        return value == null ? 0 : value;
    }

    private void showList(QuerySnapshot snapshot) {
        List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
        Collections.sort(docs, (a, b) -> Long.compare(time(b), time(a)));

        rows.clear();
        ids.clear();
        int pending = 0;

        for (DocumentSnapshot doc : docs) {
            String status = Session.safe(doc.getString("status"));
            if (status.equals("Pending")) {
                pending++;
            }
            String line = Session.safe(doc.getString("fromDate")) + "  to  "
                    + Session.safe(doc.getString("toDate")) + "\n"
                    + "Reason: " + Session.safe(doc.getString("reason")) + "\n"
                    + "Status: " + status;
            String reviewedBy = Session.safe(doc.getString("reviewedBy"));
            if (!reviewedBy.isEmpty()) {
                line = line + " (by " + reviewedBy + ")";
            }
            if (staff) {
                line = Session.safe(doc.getString("studentName")) + " ("
                        + Session.safe(doc.getString("studentEmail")) + ")\n" + line;
            }
            rows.add(line);
            ids.add(doc.getId());
        }
        adapter.notifyDataSetChanged();

        if (docs.isEmpty()) {
            summaryText.setText("No leave requests yet.");
        } else if (staff) {
            summaryText.setText("Pending: " + pending + " of " + docs.size()
                    + "\nTap a request to approve or reject it.");
        } else {
            summaryText.setText("Your requests: " + docs.size() + "  |  Pending: " + pending);
        }
    }

    private void applyLeave() {
        String fromDate = fromDateInput.getText().toString().trim();
        String toDate = toDateInput.getText().toString().trim();
        String reason = reasonInput.getText().toString().trim();

        if (fromDate.isEmpty()) {
            fromDateInput.setError("Enter from date");
            return;
        }
        if (toDate.isEmpty()) {
            toDateInput.setError("Enter to date");
            return;
        }
        if (reason.isEmpty()) {
            reasonInput.setError("Enter reason");
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("studentUid", Session.uid(this));
        data.put("studentName", Session.name(this));
        data.put("studentEmail", Session.email(this));
        data.put("fromDate", fromDate);
        data.put("toDate", toDate);
        data.put("reason", reason);
        data.put("status", "Pending");
        data.put("reviewedBy", "");
        data.put("createdAt", System.currentTimeMillis());

        saveButton.setEnabled(false);
        db.collection("leaves").add(data)
                .addOnSuccessListener(ref -> {
                    saveButton.setEnabled(true);
                    toast("Leave request submitted");
                    reasonInput.setText("");
                    formLayout.setVisibility(View.GONE);
                    loadLeaves();
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("Submit failed: " + e.getMessage());
                });
    }

    private void decide(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Leave request")
                .setMessage(rows.get(position))
                .setPositiveButton("Approve", (d, w) -> updateStatus(position, "Approved"))
                .setNegativeButton("Reject", (d, w) -> updateStatus(position, "Rejected"))
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void updateStatus(int position, String status) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("status", status);
        changes.put("reviewedBy", Session.name(this));

        db.collection("leaves").document(ids.get(position)).update(changes)
                .addOnSuccessListener(x -> {
                    toast("Leave " + status);
                    loadLeaves();
                })
                .addOnFailureListener(e -> toast("Update failed: " + e.getMessage()));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
