# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Keep classes and members annotated with @androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Keep Firestore model classes (fields, constructors, getters/setters)
-keep class com.example.auth.UserProfile {
    <fields>;
    <init>(...);
    public *** get*(...);
    public *** is*(...);
    public void set*(...);
}
-keep class com.example.header.HeaderConfig {
    <fields>;
    <init>(...);
    public *** get*(...);
    public *** is*(...);
    public void set*(...);
}

# Keep Public & Private Member Chat package models, enums, states, and RPC helpers under R8
-keep class com.example.publicchat.** { *; }

# Keep Firebase Auth, Firebase Firestore, Google Identity Services, and Credential Manager classes
-keep class com.google.firebase.FirebaseApp { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }

# Keep OkHttp / Okio classes safely under R8
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
