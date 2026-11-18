package com.campusconnect.app

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Build debug : fournisseur « debug ». Au premier lancement, cherche dans Logcat
 * « DebugAppCheckProvider » le jeton à enregistrer dans Firebase → App Check → Apps → Manage debug tokens.
 */
object AppCheckSetup {
    fun install() {
        Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
