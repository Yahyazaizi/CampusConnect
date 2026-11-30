package com.google.firebase.firestore;
import com.google.android.gms.tasks.Task;
import java.util.*;
public interface EventListener<T> { void onEvent(T v, FirebaseFirestoreException e); }
