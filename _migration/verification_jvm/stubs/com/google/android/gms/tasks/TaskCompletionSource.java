package com.google.android.gms.tasks;
public class TaskCompletionSource<R> {
    private final Task<R> t=new Task<>();
    public Task<R> getTask(){return t;}
    public boolean trySetResult(R r){ if(t.isComplete()) return false; t.complete(true,r,null); return true; }
}
