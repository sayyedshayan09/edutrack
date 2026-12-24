# 🎓 EduTrack - Student Management Android App

An Android app for colleges to manage **attendance, marks, assignments, timetable, leave requests, notices and student QR ID cards**, with separate panels for **Students** and **Faculty / Admin**.

> Built during my **Mobile Application Development internship at V2V, Kalyan (July - October 2025)**, team *Smart Trackers*.

## 📥 Download APK

[**Download EduTrack v1.0 (APK)**](https://github.com/sayyedshayan09/edutrack/raw/main/apk/EduTrack-v1.0.apk)

Open the file on an Android phone (Android 7.0+) and allow "Install unknown apps" when asked. This is a debug build for demo purposes.

## ✨ Features

| Module | Student | Faculty / Admin |
|---|---|---|
| Login and Register | Email + password (Firebase Auth), forgot password | Same |
| Attendance | View own attendance with percentage | Mark Present / Absent |
| Marks | View marks and overall percentage | Upload marks |
| Assignments | View, open attached link | Post assignment (text + link) |
| Timetable | View lectures by day | Add lectures |
| Leave | Apply and track status | Approve / Reject |
| Notice Board | Read notices | Post notices |
| QR Student ID | Own QR ID card | Scan student QR or search by email |

Faculty and Admin can long-press a record to delete it.

## 🛠️ Tech Stack

| Part | Technology |
|---|---|
| Language | Java |
| UI | XML layouts |
| IDE | Android Studio |
| Authentication | Firebase Authentication (Email/Password) |
| Database | Cloud Firestore |
| QR code | ZXing Android Embedded |
| Min SDK | API 24 |

## 🗄️ Firestore Collections

| Collection | Main fields |
|---|---|
| `users` (doc id = uid) | name, email, role (student / faculty / admin), rollNo, course |
| `attendance` | studentEmail, studentName, subject, date, status, markedBy |
| `marks` | studentEmail, studentName, subject, exam, marksObtained, totalMarks |
| `assignments` | title, subject, description, link, dueDate, postedBy |
| `timetable` | day, time, subject, teacher |
| `leaves` | studentUid, studentName, fromDate, toDate, reason, status, reviewedBy |
| `notices` | title, message, postedBy |

Role-based access is enforced with Firestore Security Rules (`firestore.rules`): students read only their own records, and only faculty/admin can write.

## 🚀 How to Run

1. Clone this repo and open it in **Android Studio**.
2. Create a Firebase project and add an Android app with package `com.example.edutrack`.
3. Download `google-services.json` and put it in the `app/` folder (not included in this repo).
4. Firebase Console: enable **Authentication -> Email/Password**, create **Cloud Firestore**, and publish the rules from `firestore.rules`.
5. Sync Gradle and run on an emulator or phone.
6. Register in the app. To make an admin, change that user's `role` to `admin` in the `users` collection.

## 🔮 Future Scope

- Push notifications (Firebase Cloud Messaging)
- Face-recognition attendance
- File upload for assignments (Firebase Storage)
- In-app chat between students and faculty
- PDF reports

## 👤 Author

**Shayan Sayyed**, B.Tech student in AI & Data Science
📧 sayyedshayan09@gmail.com · GitHub: [@sayyedshayan09](https://github.com/sayyedshayan09)
