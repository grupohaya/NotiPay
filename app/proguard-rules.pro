# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Mantener información de línea para debugging
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Mantener clases de NotificationListenerService
-keep public class * extends android.service.notification.NotificationListenerService {
    public *;
}

# Mantener TransactionNotificationListener
-keep class pe.notipay.app.TransactionNotificationListener { *; }

# Mantener DatabaseHelper
-keep class pe.notipay.app.DatabaseHelper { *; }

# Mantener AppConfig
-keep class pe.notipay.app.AppConfig { *; }

# Mantener clases de Compose
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# Mantener clases JSON
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# No ofuscar stacktraces
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes Exceptions
