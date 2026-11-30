package com.google.firebase.auth;
public class FirebaseAuthException extends com.google.firebase.FirebaseException {
    private final String code;
    public FirebaseAuthException(String code, String m){super(m);this.code=code;}
    public String getErrorCode(){return code;}
}
