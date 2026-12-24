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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Notice Board:
 *  - Sab log notices dekhte hain (naya notice upar).
 *  - Faculty/Admin notice post karte hain, long-press se delete.
 */
public class NoticeActivity extends Activity {

    private FirebaseFirestore db;
    private boolean staff;

    private TextView summaryText;
    private LinearLayout formLayout;
    private EditText titleInput, messageInput;
    private Button saveButton;

    private final List<String> rows = new ArrayList<>();
    private final List<String> ids = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notice);

        db = FirebaseFirestore.getInstance();
        staff = Session.isStaff(this);

        summaryText = findViewById(R.id.summaryText);
        formLayout = findViewById(R.id.formLayout);
        Button toggleFormButton = findViewById(R.id.toggleFormButton);
        titleInput = findViewById(R.id.titleInput);
        messageInput = findViewById(R.id.messageInput);
        saveButton = findViewById(R.id.saveButton);
        ListView listView = findViewById(R.id.listView);
        Button backButton = findViewById(R.id.backButton);

        adapter = new ArrayAdapter<>(this, R.layout.list_item, rows);
        listView.setAdapter(adapter);

        if (staff) {
            toggleFormButton.setVisibility(View.VISIBLE);
            toggleFormButton.setOnClickListener(v -> formLayout.setVisibility(
                    formLayout.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            saveButton.setOnClickListener(v -> postNotice());
            listView.setOnItemLongClickListener((parent, view, position, id) -> {
                confirmDelete(position);
                return true;
            });
        } else {
            toggleFormButton.setVisibility(View.GONE);
            formLayout.setVisibility(View.GONE);
        }

        backButton.setOnClickListener(v -> finish());
        loadNotices();
    }

    private long time(DocumentSnapshot doc) {
        Long value = doc.getLong("createdAt");
        return value == null ? 0 : value;
    }

    private void loadNotices() {
        summaryText.setText("Loading...");
        db.collection("notices").get()
                .addOnSuccessListener(this::showList)
                .addOnFailureListener(e -> summaryText.setText("Error: " + e.getMessage()));
    }

    private void showList(QuerySnapshot snapshot) {
        List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
        Collections.sort(docs, (a, b) -> Long.compare(time(b), time(a)));

        SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);

        rows.clear();
        ids.clear();
        for (DocumentSnapshot doc : docs) {
            long created = time(doc);
            String when = created > 0 ? format.format(new Date(created)) : "";
            rows.add(Session.safe(doc.getString("title")) + "\n"
                    + Session.safe(doc.getString("message")) + "\n"
                    + "Posted by " + Session.safe(doc.getString("postedBy")) + "  " + when);
            ids.add(doc.getId());
        }
        adapter.notifyDataSetChanged();

        if (docs.isEmpty()) {
            summaryText.setText("No notices yet.");
        } else if (staff) {
            summaryText.setText("Total notices: " + docs.size() + "\nLong-press a notice to delete it.");
        } else {
            summaryText.setText("Total notices: " + docs.size());
        }
    }

    private void postNotice() {
        String title = titleInput.getText().toString().trim();
        String message = messageInput.getText().toString().trim();

        if (title.isEmpty()) {
            titleInput.setError("Enter title");
            return;
        }
        if (message.isEmpty()) {
            messageInput.setError("Enter message");
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("title", title);
        data.put("message", message);
        data.put("postedBy", Session.name(this));
        data.put("createdAt", System.currentTimeMillis());

        saveButton.setEnabled(false);
        db.collection("notices").add(data)
                .addOnSuccessListener(ref -> {
                    saveButton.setEnabled(true);
                    toast("Notice posted");
                    titleInput.setText("");
                    messageInput.setText("");
                    formLayout.setVisibility(View.GONE);
                    loadNotices();
                })
                .addOnFailureListener(e -> {
                    saveButton.setEnabled(true);
                    toast("Post failed: " + e.getMessage());
                });
    }

    private void confirmDelete(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete notice?")
                .setMessage(rows.get(position))
                .setPositiveButton("Delete", (d, w) ->
                        db.collection("notices").document(ids.get(position)).delete()
                                .addOnSuccessListener(x -> {
                                    toast("Deleted");
                                    loadNotices();
                                })
                                .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage())))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
