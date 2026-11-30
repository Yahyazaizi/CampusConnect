package com.google.android.gms.tasks;
public interface Continuation<A,B>{ B then(Task<A> t) throws Exception; }
