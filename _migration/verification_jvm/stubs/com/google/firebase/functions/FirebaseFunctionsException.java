package com.google.firebase.functions;
public class FirebaseFunctionsException extends Exception {
    public enum Code { OK, CANCELLED, UNKNOWN, INVALID_ARGUMENT, DEADLINE_EXCEEDED, NOT_FOUND, ALREADY_EXISTS, PERMISSION_DENIED, RESOURCE_EXHAUSTED, FAILED_PRECONDITION, ABORTED, OUT_OF_RANGE, UNIMPLEMENTED, INTERNAL, UNAVAILABLE, DATA_LOSS, UNAUTHENTICATED }
    private final Code code; private final Object details;
    public FirebaseFunctionsException(String m, Code c, Object details){super(m);code=c;this.details=details;}
    public Code getCode(){return code;}
    public Object getDetails(){return details;}
}
