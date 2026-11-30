package com.google.firebase.firestore;
import com.google.android.gms.tasks.Task;
import java.util.*;
public class Query {
    public enum Direction { ASCENDING, DESCENDING }
    public Query orderBy(String f){return this;} public Query orderBy(String f,Direction d){return this;} public Query orderBy(FieldPath f,Direction d){return this;}
    public Query limit(long n){return this;} public Query limitToLast(long n){return this;} public Query startAfter(DocumentSnapshot s){return this;} public Query startAfter(Object... v){return this;}
    public Query startAt(Object... v){return this;} public Query endAt(Object... v){return this;}
    public Query whereEqualTo(String f,Object v){return this;} public Query whereArrayContains(String f,Object v){return this;}
    public Task<QuerySnapshot> get(){return null;} public ListenerRegistration addSnapshotListener(EventListener<QuerySnapshot> l){return null;}
}
