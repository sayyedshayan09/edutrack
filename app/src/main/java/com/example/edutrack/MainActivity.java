package com.example.edutrack;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private EditText emailInput, passwordInput;
    private Button loginButton;
    private ProgressBar progressBar;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton = findViewById(R.id.loginButton);
        progressBar = findViewById(R.id.progressBar);
        TextView registerLink = findViewById(R.id.registerLink);
        TextView forgotPassword = findViewById(R.id.forgotPassword);

        loginButton.setOnClickListener(v -> login());

        registerLink.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, RegisterActivity.class)));

        forgotPassword.setOnClickListener(v -> resetPassword());

        // Agar pehle se login hai to seedha dashboard
        FirebaseUser current = auth.getCurrentUser();
        if (current != null) {
            showLoading(true);
            loadProfileAndOpenDashboard(current);
        }
    }

    private void login() {
        String email = emailInput.getText().toString().trim().toLowerCase(Locale.US);
        String password = passwordInput.getText().toString().trim();

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            emailInput.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            passwordInput.setError("Enter password");
            passwordInput.requestFocus();
            return;
        }

        showLoading(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        showLoading(false);
                        toast("Login failed, try again");
                        return;
                    }
                    loadProfileAndOpenDashboard(user);
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    toast("Login failed: " + e.getMessage());
                });
    }

    /** Firestore ke users/{uid} se role padhta hai, phir dashboard kholta hai. */
    private void loadProfileAndOpenDashboard(FirebaseUser user) {
        final String uid = user.getUid();
        final String email = Session.safe(user.getEmail()).toLowerCase(Locale.US);

        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        openDashboard(uid, email, doc);
                    } else {
                        // Profile nahi mili (jaise console se user banaya ho) -> student profile bana do
                        Map<String, Object> data = new HashMap<>();
                        data.put("name", email);
                        data.put("email", email);
                        data.put("role", "student");
                        data.put("rollNo", "");
                        data.put("course", "");
                        data.put("createdAt", System.currentTimeMillis());

                        db.collection("users").document(uid).set(data)
                                .addOnSuccessListener(x -> {
                                    Session.save(this, uid, email, email, "student", "", "");
                                    goToDashboard();
                                })
                                .addOnFailureListener(e -> {
                                    showLoading(false);
                                    toast("Profile error: " + e.getMessage());
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    toast("Could not load profile: " + e.getMessage());
                });
    }

    private void openDashboard(String uid, String email, DocumentSnapshot doc) {
        String name = Session.safe(doc.getString("name"));
        String role = Session.safe(doc.getString("role")).toLowerCase(Locale.US);
        String rollNo = Session.safe(doc.getString("rollNo"));
        String course = Session.safe(doc.getString("course"));

        if (role.isEmpty()) {
            role = "student";
        }
        if (name.isEmpty()) {
            name = email;
        }

        Session.save(this, uid, name, email, role, rollNo, course);
        goToDashboard();
    }

    private void goToDashboard() {
        showLoading(false);
        Intent intent = new Intent(MainActivity.this, DashboardActivity.class);
        startActivity(intent);
        finish();
    }

    private void resetPassword() {
        String email = emailInput.getText().toString().trim().toLowerCase(Locale.US);
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Type your email first");
            emailInput.requestFocus();
            return;
        }
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(x -> toast("Password reset email sent"))
                .addOnFailureListener(e -> toast("Error: " + e.getMessage()));
    }

    private void showLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
