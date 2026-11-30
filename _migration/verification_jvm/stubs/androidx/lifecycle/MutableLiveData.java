package androidx.lifecycle;
public class MutableLiveData<T> extends LiveData<T> {
    public MutableLiveData() { super(); } public MutableLiveData(T v) { super(v); }
    @Override public void setValue(T v) { super.setValue(v); }
    @Override public void postValue(T v) { super.postValue(v); }
}
