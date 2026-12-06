# Room / SQLCipher
-keep class net.zetetic.database.** { *; }
-keep class net.sqlcipher.** { *; }
-keepattributes *Annotation*

# DataStore Protobuf
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Kotlin Serialization
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.prototype.browser.**$$serializer { *; }

# Hilt & WorkManager
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}
-keep class * extends androidx.work.Worker {
    public <init>(...);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(...);
}
-keepnames @androidx.hilt.work.HiltWorker class * extends androidx.work.ListenableWorker
-keep class androidx.hilt.work.HiltWorkerFactory
-keepclassmembers class * {
    @dagger.hilt.android.lifecycle.HiltViewModel <init>(...);
}

# Biometric & Credential Manager
-keep class androidx.biometric.** { *; }

# Jsoup
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# Preserve stack trace line numbers in local release crash logs
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable
