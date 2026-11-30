package com.google.firebase.firestore;
public class FirebaseFirestoreException extends com.google.firebase.FirebaseException {
    public enum Code { OK, CANCELLED, UNKNOWN, INVALID_ARGUMENT, DEADLINE_EXCEEDED, NOT_FOUND, ALREADY_EXISTS, PERMISSION_DENIED, RESOURCE_EXHAUSTED, FAILED_PRECONDITION, ABORTED, OUT_OF_RANGE, UNIMPLEMENTED, INTERNAL, UNAVAILABLE, DATA_LOSS, UNAUTHENTICATED }
    private final Code code;
    public FirebaseFirestoreException(String m, Code c){super(m);code=c;}
    public Code getCode(){return code;}
}
