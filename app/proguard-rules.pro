# HMA AI Release R8 / ProGuard Rules

# Preserve stack trace line numbers with sanitized source file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations, generics, and enclosing method metadata for Firebase & Coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep @Keep annotated classes and individually @Keep-annotated members
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * {
    *;
}
-keepclassmembers class * {
    @androidx.annotation.Keep <init>(...);
}
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
}
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
}

# Preserve Firestore POJO/document classes, no-arg constructors, fields, getters/setters & annotations
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * {
    *;
}
-keep class com.example.data.remote.*Doc {
    <init>(...);
    <fields>;
    <methods>;
}
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.DocumentId <methods>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.ServerTimestamp <methods>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Preserve enum values()/valueOf() used by storage & cloud sync mappers
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Room database & entity constructors/fields/methods
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.local.** {
    <init>(...);
    <fields>;
    <methods>;
}

# Preserve Jetpack Credential Manager & Google Identity reflection entrypoints
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep Parcelable creators
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Suppress harmless warnings for optional desktop/server TLS & annotation dependencies
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
