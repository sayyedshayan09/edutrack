package com.example.edutrack;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.util.Locale;

/**
 * QR Student ID:
 *  - Har user ka apna QR code banta hai (uid + email).
 *  - Faculty/Admin student ka QR scan karke (ya email se search karke) uski details dekh sakte hain.
 */
public class QrActivity extends Activity {

    private static final String QR_PREFIX = "EDUTRACK:";

    private FirebaseFirestore db;
    private TextView scanResultText;
    private EditText searchEmailInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr);

        db = FirebaseFirestore.getInstance();

        TextView idDetailsText = findViewById(R.id.idDetailsText);
        ImageView qrImage = findViewById(R.id.qrImage);
        LinearLayout staffLayout = findViewById(R.id.staffLayout);
        Button scanButton = findViewById(R.id.scanButton);
        Button searchButton = findViewById(R.id.searchButton);
        searchEmailInput = findViewById(R.id.searchEmailInput);
        scanResultText = findViewById(R.id.scanResultText);
        Button backButton = findViewById(R.id.backButton);

        String rollNo = Session.rollNo(this);
        String course = Session.course(this);
        idDetailsText.setText("Name: " + Session.name(this) + "\n"
                + "Email: " + Session.email(this) + "\n"
                + "Role: " + Session.nice(Session.role(this)) + "\n"
                + "Roll No: " + (rollNo.isEmpty() ? "-" : rollNo) + "\n"
                + "Course: " + (course.isEmpty() ? "-" : course));

        // Apna QR code banao
        String content = QR_PREFIX + Session.uid(this) + ":" + Session.email(this);
        try {
            BarcodeEncoder encoder = new BarcodeEncoder();
            Bitmap bitmap = encoder.encodeBitmap(content, BarcodeFormat.QR_CODE, 600, 600);
            qrImage.setImageBitmap(bitmap);
        } catch (WriterException e) {
            toast("Could not create QR: " + e.getMessage());
        }

        if (Session.isStaff(this)) {
            staffLayout.setVisibility(View.VISIBLE);
            scanButton.setOnClickListener(v -> startScan());
            searchButton.setOnClickListener(v -> searchByEmail());
        } else {
            staffLayout.setVisibility(View.GONE);
        }

        backButton.setOnClickListener(v -> finish());
    }

    private void startScan() {
        IntentIntegrator integrator = new IntentIntegrator(this);
        integrator.setDesiredBarcodeFormats(IntentIntegrator.QR_CODE);
        integrator.setPrompt("Scan student QR ID");
        integrator.setBeepEnabled(true);
        integrator.setOrientationLocked(false);
        integrator.initiateScan();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null) {
            if (result.getContents() == null) {
                toast("Scan cancelled");
            } else {
                handleScanned(result.getContents());
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void handleScanned(String text) {
        if (!text.startsWith(QR_PREFIX)) {
            scanResultText.setText("Not an Edu Track ID.\nScanned text: " + text);
            return;
        }
        // Format: EDUTRACK:<uid>:<email>
        String rest = text.substring(QR_PREFIX.length());
        int colon = rest.indexOf(':');
        String uid = colon == -1 ? rest : rest.substring(0, colon);

        scanResultText.setText("Loading student...");
        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        showStudent(doc);
                    } else {
                        scanResultText.setText("Student not found in database.");
                    }
                })
                .addOnFailureListener(e -> scanResultText.setText("Error: " + e.getMessage()));
    }

    private void searchByEmail() {
        String email = searchEmailInput.getText().toString().trim().toLowerCase(Locale.US);
        if (email.isEmpty()) {
            searchEmailInput.setError("Enter student email");
            return;
        }
        scanResultText.setText("Searching...");
        db.collection("users").whereEqualTo("email", email).limit(1).get()
                .addOnSuccessListener(users -> {
                    if (users.isEmpty()) {
                        scanResultText.setText("No user with this email.");
                    } else {
                        showStudent(users.getDocuments().get(0));
                    }
                })
                .addOnFailureListener(e -> scanResultText.setText("Error: " + e.getMessage()));
    }

    private void showStudent(DocumentSnapshot doc) {
        scanResultText.setText("STUDENT DETAILS\n"
                + "Name: " + Session.safe(doc.getString("name")) + "\n"
                + "Email: " + Session.safe(doc.getString("email")) + "\n"
                + "Role: " + Session.nice(doc.getString("role")) + "\n"
                + "Roll No: " + Session.safe(doc.getString("rollNo")) + "\n"
                + "Course: " + Session.safe(doc.getString("course")));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
