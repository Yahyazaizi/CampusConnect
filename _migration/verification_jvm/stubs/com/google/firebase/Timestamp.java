package com.google.firebase;
import java.util.Date;
public class Timestamp { final long s; final int n; public Timestamp(long s,int n){this.s=s;this.n=n;} public Timestamp(Date d){this(d.getTime()/1000,0);} public static Timestamp now(){return new Timestamp(System.currentTimeMillis()/1000,0);} public long getSeconds(){return s;} public int getNanoseconds(){return n;} public Date toDate(){return new Date(s*1000);} }
