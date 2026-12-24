package com.example.edutrack;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Logged-in user ki details phone me save rakhta hai (name, email, role, etc.)
 * taaki har screen ko pata ho ki user Student hai ya Faculty/Admin.
 */
public class Session {

    private static final String PREFS = "edutrack_session";

    public static void save(Context context, String uid, String name, String email,
                            String role, String rollNo, String course) {
        SharedPreferences.Editor editor =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        editor.putString("uid", uid);
        editor.putString("name", name);
        editor.putString("email", email);
        editor.putString("role", role);
        editor.putString("rollNo", rollNo);
        editor.putString("course", course);
        editor.apply();
    }

    public static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static String get(Context context, String key) {
        String value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(key, "");
        return value == null ? "" : value;
    }

    public static String uid(Context context) { return get(context, "uid"); }
    public static String name(Context context) { return get(context, "name"); }
    public static String email(Context context) { return get(context, "email"); }
    public static String role(Context context) { return get(context, "role"); }
    public static String rollNo(Context context) { return get(context, "rollNo"); }
    public static String course(Context context) { return get(context, "course"); }

    /** Faculty aur Admin dono "staff" hain: woh data add/approve kar sakte hain. */
    public static boolean isStaff(Context context) {
        String role = role(context);
        return role.equals("faculty") || role.equals("admin");
    }

    /** Aaj ki date, format: 2026-12-23 */
    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** Null ko khali text bana deta hai, taaki app crash na ho. */
    public static String safe(String text) {
        return text == null ? "" : text;
    }

    /** "student" ko "Student" bana deta hai. */
    public static String nice(String role) {
        if (role == null || role.isEmpty()) {
            return "Student";
        }
        return role.substring(0, 1).toUpperCase(Locale.US) + role.substring(1);
    }
}
