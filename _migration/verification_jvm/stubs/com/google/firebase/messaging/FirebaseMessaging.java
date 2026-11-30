package com.google.firebase.messaging;
import com.google.android.gms.tasks.Task;
public class FirebaseMessaging { public static FirebaseMessaging getInstance(){return new FirebaseMessaging();} public Task<String> getToken(){return null;} public Task<Void> subscribeToTopic(String t){return null;} public Task<Void> unsubscribeFromTopic(String t){return null;} public Task<Void> deleteToken(){return null;} }
