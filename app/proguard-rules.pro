# Règles ProGuard / R8 de CampusConnect

# Firestore et Gson reconstruisent ces classes par réflexion : ne pas renommer ni supprimer leurs champs
-keep class com.campusconnect.app.data.** { *; }
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses

# Retrofit : conserver les signatures génériques des interfaces d'API (coroutines)
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep interface com.campusconnect.app.data.CampusApi { *; }
