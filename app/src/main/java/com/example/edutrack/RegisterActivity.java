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
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Naya account banata hai. Har naya account "student" role ke saath banta hai.
 * Faculty/Admin banane ke liye Firebase Console me users doc ka role change karo.
 */
public class RegisterActivity extends Activity {

    private EditText nameInput, rollInput, courseInput, emailInput, passwordInput, confirmInput;
    private Button registerButton;
    private ProgressBar progressBar;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        nameInput = findViewById(R.id.nameInput);
        rollInput = findViewById(R.id.rollInput);
        courseInput = findViewById(R.id.courseInput);
        emailInput = findViewById(R.id.regEmailInput);
        passwordInput = findViewById(R.id.regPasswordInput);
        confirmInput = findViewById(R.id.confirmPasswordInput);
        registerButton = findViewById(R.id.registerButton);
        progressBar = findViewById(R.id.regProgressBar);
        TextView backToLogin = findViewById(R.id.backToLogin);

        registerButton.setOnClickListener(v -> register());
        backToLogin.setOnClickListener(v -> finish());
    }

    private void register() {
        final String name = nameInput.getText().toString().trim();
        final String rollNo = rollInput.getText().toString().trim();
        final String course = courseInput.getText().toString().trim();
        final String email = emailInput.getText().toString().trim().toLowerCase(Locale.US);
        String password = passwordInput.getText().toString().trim();
        String confirm = confirmInput.getText().toString().trim();

        if (name.isEmpty()) {
            nameInput.setError("Enter your name");
            nameInput.requestFocus();
            return;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            emailInput.requestFocus();
            return;
        }
        if (password.length() < 6) {
            passwordInput.setError("Minimum 6 characters");
            passwordInput.requestFocus();
            return;
        }
        if (!password.equals(confirm)) {
            confirmInput.setError("Passwords do not match");
            confirmInput.requestFocus();
            return;
        }

        showLoading(true);
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        showLoading(false);
                        toast("Registration failed, try again");
                        return;
                    }
                    saveProfile(user.getUid(), name, email, rollNo, course);
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    toast("Registration failed: " + e.getMessage());
                });
    }

    private void saveProfile(String uid, String name, String email, String rollNo, String course) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("email", email);
        data.put("role", "student");
        data.put("rollNo", rollNo);
        data.put("course", course);
        data.put("createdAt", System.currentTimeMillis());

        db.collection("users").document(uid).set(data)
                .addOnSuccessListener(x -> {
                    showLoading(false);
                    Session.save(this, uid, name, email, "student", rollNo, course);
                    toast("Account created");
                    Intent intent = new Intent(RegisterActivity.this, DashboardActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    toast("Profile save failed: " + e.getMessage());
                });
    }

    private void showLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        registerButton.setEnabled(!loading);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
