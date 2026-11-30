package com.google.firebase.firestore;
import com.google.android.gms.tasks.Task;
import java.util.*;
import com.google.firebase.Timestamp;
public class DocumentSnapshot {
    public enum ServerTimestampBehavior { ESTIMATE, NONE, PREVIOUS }
    public boolean exists(){return false;} public Map<String,Object> getData(){return null;} public String getId(){return null;}
    public Object get(String f){return null;} public Long getLong(String f){return null;} public Double getDouble(String f){return null;} public Boolean getBoolean(String f){return null;} public String getString(String f){return null;} public Timestamp getTimestamp(String f){return null;}
    public <T> T toObject(Class<T> c){return null;} public <T> T toObject(Class<T> c, ServerTimestampBehavior b){return null;}
}
