package androidx.lifecycle;
import java.util.*;
/** Stub JVM : observeForever uniquement ; onActive/onInactive comme le vrai LiveData ; postValue appliqué immédiatement. */
public abstract class LiveData<T> {
    private T value; private final List<Observer<? super T>> obs = new ArrayList<>();
    public LiveData() {} public LiveData(T v) { value = v; }
    public T getValue() { return value; }
    protected void setValue(T v) { value = v; for (Observer<? super T> o : new ArrayList<>(obs)) o.onChanged(v); }
    protected void postValue(T v) { setValue(v); }
    public void observeForever(Observer<? super T> o) { boolean was = !obs.isEmpty(); obs.add(o); if (!was) onActive(); o.onChanged(value); }
    public void removeObserver(Observer<? super T> o) { obs.remove(o); if (obs.isEmpty()) onInactive(); }
    public boolean hasActiveObservers() { return !obs.isEmpty(); }
    protected void onActive() {} protected void onInactive() {}
}
