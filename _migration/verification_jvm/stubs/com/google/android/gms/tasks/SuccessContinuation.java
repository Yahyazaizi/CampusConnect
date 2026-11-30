package com.google.android.gms.tasks;
public interface SuccessContinuation<A,B>{ Task<B> then(A r) throws Exception; }
