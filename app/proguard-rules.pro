# Room / SQLCipher
-keep class net.zetetic.database.** { *; }
-keep class net.sqlcipher.** { *; }
-keepattributes *Annotation*

# Kotlin Serialization
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.prototype.browser.**$$serializer { *; }

# Hilt & WorkManager
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker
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
