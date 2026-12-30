# Keep source file and line numbers for readable Firebase Crashlytics stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep WebView @JavascriptInterface bridges (PlayerScreen track & progress bridge)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep ViewModels instantiated via reflection by viewModel()
-keep public class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep public class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Keep Navigation 3 @Serializable NavKey destinations, Room entities, and Firestore DTOs
-keep,includedescriptorclasses class com.example.kinopoisk.ui.**Destination** { *; }
-keep,includedescriptorclasses class com.example.kinopoisk.data.** { *; }
-keep,includedescriptorclasses class com.example.kinopoisk.domain.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep kotlinx.serialization generated serializers & Kotlin Companion serializer() entry points
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.example.kinopoisk.**$$serializer { *; }
-keepclassmembers class com.example.kinopoisk.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
    public static kotlinx.serialization.KSerializer serializer(...);
}

# Prevent cross-package IllegalAccessError on Kotlin stdlib text/collections hierarchies under R8
-keep class kotlin.text.** { *; }
-dontwarn com.google.android.gms.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
