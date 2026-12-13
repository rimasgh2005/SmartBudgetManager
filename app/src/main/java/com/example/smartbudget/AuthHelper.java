package com.example.smartbudget;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Small wrapper around Firebase Authentication.
 * If google-services.json has not been added yet, Firebase is not initialised and
 * auth() returns null instead of crashing the app.
 */
public class AuthHelper {

    public static FirebaseAuth auth(Context context) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                return null;
            }
            return FirebaseAuth.getInstance();
        } catch (Exception e) {
            return null;
        }
    }

    public static FirebaseUser currentUser(Context context) {
        FirebaseAuth auth = auth(context);
        return auth == null ? null : auth.getCurrentUser();
    }

    /** Display name if available, otherwise the email, otherwise null (guest). */
    public static String displayName(Context context) {
        FirebaseUser user = currentUser(context);
        if (user == null) {
            return null;
        }
        String name = user.getDisplayName();
        if (name != null && !name.trim().isEmpty()) {
            return name;
        }
        return user.getEmail();
    }

    /** The Firebase uid of the signed-in user, or "guest" when nobody is signed in. */
    public static String userId(Context context) {
        FirebaseUser user = currentUser(context);
        return user == null ? "guest" : user.getUid();
    }

    public static void signOut(Context context) {
        FirebaseAuth auth = auth(context);
        if (auth != null) {
            auth.signOut();
        }
    }
}
