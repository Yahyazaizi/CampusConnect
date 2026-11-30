package com.google.firebase.firestore;
import com.google.android.gms.tasks.Task;
import java.util.*;
public class DocumentReference {
    public Task<Void> set(Object o){return null;} public Task<Void> set(Object o,SetOptions s){return null;}
    public Task<Void> update(Map<String,Object> m){return null;} public Task<Void> update(String f,Object v,Object... more){return null;}
    public Task<DocumentSnapshot> get(){return null;} public Task<Void> delete(){return null;}
    public CollectionReference collection(String n){return null;} public ListenerRegistration addSnapshotListener(EventListener<DocumentSnapshot> l){return null;}
}
