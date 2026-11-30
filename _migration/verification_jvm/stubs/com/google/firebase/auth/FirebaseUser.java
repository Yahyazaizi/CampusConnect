package com.google.firebase.auth;
import com.google.android.gms.tasks.Task;
import java.util.Map;
public interface FirebaseUser {
    String getUid(); String getEmail(); String getDisplayName(); boolean isEmailVerified(); FirebaseUserMetadata getMetadata();
    Task<GetTokenResult> getIdToken(boolean f); Task<Void> updateProfile(UserProfileChangeRequest r); Task<Void> sendEmailVerification(); Task<Void> reload();
}
