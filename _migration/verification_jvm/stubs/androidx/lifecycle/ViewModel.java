package androidx.lifecycle;
public abstract class ViewModel { protected void onCleared() {} public final void clearForTest() { onCleared(); } }
