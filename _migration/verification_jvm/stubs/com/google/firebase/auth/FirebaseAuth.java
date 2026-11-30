package com.google.firebase.auth;
import com.google.android.gms.tasks.Task;
import java.util.Map;
public class FirebaseAuth {
    public interface AuthStateListener { void onAuthStateChanged(FirebaseAuth a); }
    public static FirebaseAuth getInstance(){ return new FirebaseAuth(); }
    public FirebaseUser getCurrentUser(){ return null; }
    public Task<AuthResult> signInWithEmailAndPassword(String e,String p){ return null; }
    public Task<AuthResult> createUserWithEmailAndPassword(String e,String p){ return null; }
    public Task<Void> sendPasswordResetEmail(String e){ return null; }
    public void signOut(){}
    public void addAuthStateListener(AuthStateListener l){}
    public void removeAuthStateListener(AuthStateListener l){}
}
