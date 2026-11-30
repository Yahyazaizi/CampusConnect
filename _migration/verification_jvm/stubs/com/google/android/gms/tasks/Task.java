package com.google.android.gms.tasks;
import java.util.*;
public class Task<R> {
    boolean done, ok, canceled; R result; Exception ex; final List<Runnable> cbs=new ArrayList<>();
    synchronized void complete(boolean ok,R r,Exception e){ if(done) return; done=true;this.ok=ok;result=r;ex=e; List<Runnable> c=new ArrayList<>(cbs); cbs.clear(); for(Runnable x:c)x.run(); }
    synchronized void onDone(Runnable r){ if(done) r.run(); else cbs.add(r); }
    public boolean isComplete(){return done;}
    public boolean isSuccessful(){return done&&ok;}
    public boolean isCanceled(){return canceled;}
    public R getResult(){ if(!done) throw new IllegalStateException("Task is not yet complete"); if(!ok) throw new RuntimeException(new RuntimeExecutionExceptionStub(ex)); return result; }
    public Exception getException(){ return ex; }
    static class RuntimeExecutionExceptionStub extends RuntimeException { RuntimeExecutionExceptionStub(Throwable t){super(t);} }
    public <B> Task<B> continueWithTask(Continuation<R,Task<B>> c){
        final Task<B> out=new Task<>();
        onDone(()->{ try{ Task<B> n=c.then(this); n.onDone(()->{ if(n.ok) out.complete(true,n.result,null); else out.complete(false,null,n.ex);}); }catch(Exception e){ out.complete(false,null,e);} });
        return out; }
    public <B> Task<B> continueWithTask(java.util.concurrent.Executor ex, Continuation<R,Task<B>> c){ return continueWithTask(c); }
    public <B> Task<B> continueWith(Continuation<R,B> c){
        final Task<B> out=new Task<>();
        onDone(()->{ try{ out.complete(true,c.then(this),null);}catch(Exception e){ out.complete(false,null,e);} });
        return out; }
    public <B> Task<B> onSuccessTask(SuccessContinuation<R,B> c){
        final Task<B> out=new Task<>();
        onDone(()->{ if(!ok){ out.complete(false,null,ex); return;} try{ Task<B> n=c.then(result); n.onDone(()->{ if(n.ok) out.complete(true,n.result,null); else out.complete(false,null,n.ex);}); }catch(Exception e){ out.complete(false,null,e);} });
        return out; }
    public Task<R> addOnCompleteListener(OnCompleteListener<R> l){ onDone(()->l.onComplete(this)); return this; }
    public Task<R> addOnFailureListener(OnFailureListener l){ onDone(()->{ if(!ok) l.onFailure(ex);}); return this; }
}
