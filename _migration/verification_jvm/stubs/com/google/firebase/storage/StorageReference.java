package com.google.firebase.storage;
import com.google.android.gms.tasks.*;
public class StorageReference {
    public StorageReference child(String p){return this;}
    public UploadTask putBytes(byte[] b, StorageMetadata m){return new UploadTask();}
    public Task<android.net.Uri> getDownloadUrl(){return Tasks.forResult(new android.net.Uri());}
    public Task<byte[]> getBytes(long max){return Tasks.forResult(new byte[0]);}
}
