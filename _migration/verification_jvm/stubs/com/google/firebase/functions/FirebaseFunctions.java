package com.google.firebase.functions;
/** Stub de test : le test pose FAKE (le « serveur ») et lit lastName / lastData. */
public class FirebaseFunctions {
    public static HttpsCallableReference FAKE; public static String lastName;
    public static FirebaseFunctions getInstance(){return new FirebaseFunctions();}
    public HttpsCallableReference getHttpsCallable(String n){ lastName = n; return FAKE; }
}
