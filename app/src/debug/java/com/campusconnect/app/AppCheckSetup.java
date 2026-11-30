package com.campusconnect.app;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

/**
 * Build debug : fournisseur « debug ». Au premier lancement, cherche dans Logcat
 * « DebugAppCheckProvider » le jeton à enregistrer dans Firebase → App Check → Apps → Manage debug tokens.
 */
public final class AppCheckSetup {
    private AppCheckSetup() {}

    public static void install() {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
    }
}
