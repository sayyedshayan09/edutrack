package com.example.edutrack;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;

public class DashboardActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        // Agar login nahi hai to wapas login screen
        if (FirebaseAuth.getInstance().getCurrentUser() == null || Session.uid(this).isEmpty()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        TextView welcomeText = findViewById(R.id.welcomeText);
        TextView roleText = findViewById(R.id.roleText);
        TextView panelTitle = findViewById(R.id.panelTitle);

        Button attendanceButton = findViewById(R.id.attendanceButton);
        Button resultsButton = findViewById(R.id.resultsButton);
        Button assignmentsButton = findViewById(R.id.assignmentsButton);
        Button timetableButton = findViewById(R.id.timetableButton);
        Button leaveButton = findViewById(R.id.leaveButton);
        Button noticesButton = findViewById(R.id.noticesButton);
        Button qrButton = findViewById(R.id.qrButton);
        Button logoutButton = findViewById(R.id.logoutButton);

        boolean staff = Session.isStaff(this);

        welcomeText.setText("Welcome, " + Session.name(this));
        roleText.setText(Session.nice(Session.role(this)) + "  |  " + Session.email(this));

        if (staff) {
            panelTitle.setText("FACULTY / ADMIN PANEL");
            attendanceButton.setText("Mark and View Attendance");
            resultsButton.setText("Upload Marks and Results");
            assignmentsButton.setText("Post Assignments");
            timetableButton.setText("Manage Timetable");
            leaveButton.setText("Approve or Reject Leave");
            noticesButton.setText("Post Notices");
            qrButton.setText("Scan Student QR ID");
        } else {
            panelTitle.setText("STUDENT SERVICES");
        }

        attendanceButton.setOnClickListener(v -> open(AttendanceActivity.class));
        resultsButton.setOnClickListener(v -> open(MarksActivity.class));
        assignmentsButton.setOnClickListener(v -> open(AssignmentsActivity.class));
        timetableButton.setOnClickListener(v -> open(TimetableActivity.class));
        leaveButton.setOnClickListener(v -> open(LeaveActivity.class));
        noticesButton.setOnClickListener(v -> open(NoticeActivity.class));
        qrButton.setOnClickListener(v -> open(QrActivity.class));

        logoutButton.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Session.clear(this);
            Intent intent = new Intent(DashboardActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(DashboardActivity.this, screen));
    }
}
