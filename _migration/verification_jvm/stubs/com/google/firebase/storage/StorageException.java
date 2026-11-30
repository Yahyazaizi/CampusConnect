package com.google.firebase.storage;
public class StorageException extends Exception {
    public static final int ERROR_NOT_AUTHORIZED = -13021, ERROR_RETRY_LIMIT_EXCEEDED = -13030;
    private final int code;
    public StorageException(int code, String m){super(m);this.code=code;}
    public int getErrorCode(){return code;}
}
