package com.google.android.gms.tasks;
public final class Tasks {
    public static <R> Task<R> call(java.util.concurrent.Executor ex, java.util.concurrent.Callable<R> c){ Task<R> t=new Task<>(); ex.execute(()->{ try{ t.complete(true,c.call(),null);}catch(Exception e){ t.complete(false,null,e);} }); return t; }
    public static <R> Task<R> forResult(R r){ Task<R> t=new Task<>(); t.complete(true,r,null); return t; }
    public static <R> Task<R> forException(Exception e){ Task<R> t=new Task<>(); t.complete(false,null,e); return t; }
}
