package com.example.edutrack;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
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
 * Assignments (sirf text + link, file upload nahi - Firebase Storage paid ho sakta hai):
 *  - Sab log list dekhte hain, item par tap karne se link browser me khulta hai.
 *  - Faculty/Admin naya assignment post karte hain, long-press se delete.
 */
public class AssignmentsActivity extends Activity {

    private FirebaseFirestore db;
    private boolean staff;

    private TextView summaryText;
    private LinearLayout formLayout;
    private EditText titleInput, subjectInput, descriptionInput, linkInput, dueDateInput;
    private Button saveButton;

    private final List<String> rows = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private final List<String> links = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assignments);

        db = FirebaseFirestore.getInstance();
        staff = Session.isStaff(this);

        summaryText = findViewById(R.id.summaryText);
        formLayout = findViewById(R.id.formLayout);
        Button toggleFormButton = findViewById(R.id.toggleFormButton);
        titleInput = findViewById(R.id.titleInput);
        subjectInput = findViewById(R.id.subjectInput);
        descriptionInput = findViewById(R.id.descriptionInput);
        linkInput = findViewById(R.id.linkInput);
        dueDateInput = findViewById(R.id.dueDateInput);
        saveButton = findViewById(R.id.saveButton);
        ListView listView = findViewById(R.id.listView);
        Button backButton = findViewById(R.id.backButton);

        adapter = new ArrayAdapter<>(this, R.layout.list_item, rows);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, view, position, id) -> openLink(links.get(position)));

        if (staff) {
            toggleFormButton.setVisibility(View.VISIBLE);
            toggleFormButton.setOnClickListener(v -> formLayout.setVisibility(
                    formLayout.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            saveButton.setOnClickListener(v -> saveAssignment());
            listView.setOnItemLongClickListener((parent, view, position, id) -> {
                confirmDelete(position);
                return true;
            });
        } else {
            toggleFormButton.setVisibility(View.GONE);
            formLayout.setVisibility(View.GONE);
        }

        backButton.setOnClickListener(v -> finish());
        loadAssignments();
    }

    private void loadAssignments() {
        summaryText.setText("Loading...");
        db.collection("assignments").get()
                .addOnSuccessListener(this::showList)
                .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
    }

    private void showList(QuerySnapshot snapshot) {
        List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
        // Naya assignment upar
        Collections.sort(docs, (a, b) -> Long.compare(time(b), time(a)));

        rows.clear();
        ids.clear();
        links.clear();

        for (DocumentSnapshot doc : docs) {
            String link = Session.safe(doc.getString("link"));
            String line = Session.safe(doc.getString("title")) + "\n"
                    + "Subject: " + Session.safe(doc.getString("subject")) + "\n"
                    + "Due: " + Session.safe(doc.getString("dueDate")) + "\n"
                    + Session.safe(doc.getString("description"));
            if (!link.isEmpty()) {
                line = line + "\nLink: " + link + "  (tap to open)";
            }
            rows.add(line);
            ids.add(doc.getId());
            links.add(link);
        }
        adapter.notifyDataSetChanged();

        if (docs.isEmpty()) {
            summaryText.setText("No assignments posted yet.");
        } else if (staff) {
            summaryText.setText("Total: " + docs.size() + "\nLong-press an assignment to delete it.");
        } else {
            summaryText.setText("Total assignments: " + docs.size());
        }
    }

    private long time(DocumentSnapshot doc) {
        Long value = doc.getLong("createdAt");
        return value == null ? 0 : value;
    }

    private void openLink(String link) {
        if (link == null || link.isEmpty()) {
            return;
        }
        if (!link.startsWith("http://") && !link.startsWith("https://")) {
            link = "https://" + link;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
        } catch (ActivityNotFoundException e) {
            toast("No browser found to open the link");
        }
    }

    private void saveAssignment() {
        String title = titleInput.getText().toString().trim();
        String subject = subjectInput.getText().toString().trim();
        String description = descriptionInput.getText().toString().trim();
        String link = linkInput.getText().toString().trim();
        String dueDate = dueDateInput.getText().toString().trim();

        if (title.isEmpty()) {
            titleInput.setError("Enter title");
            return;
        }
        if (subject.isEmpty()) {
            subjectInput.setError("Enter subject");
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("title", title);
        data.put("subject", subject);
        data.put("description", description);
        data.put("link", link);
        data.put("dueDate", dueDate);
        data.put("postedBy", Session.name(this));
        data.put("createdAt", System.currentTimeMillis());

        saveButton.setEnabled(false);
        db.collection("assignments").add(data)
                .addOnSuccessListener(ref -> {
                    saveButton.setEnabled(true);
                    toast("Assignment posted");
                    titleInput.setText("");
                    descriptionInput.setText("");
                    linkInput.setText("");
                    dueDateInput.setText("");
                    formLayout.setVisibility(View.GONE);
                    loadAssignments();
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("Save failed: " + e.getMessage());
                });
    }

    private void confirmDelete(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete assignment?")
                .setMessage(rows.get(position))
                .setPositiveButton("Delete", (d, w) ->
                        db.collection("assignments").document(ids.get(position)).delete()
                                .addOnSuccessListener(x -> {
                                    toast("Deleted");
                                    loadAssignments();
                                })
                                .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage())))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
