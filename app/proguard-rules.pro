# WebView JS bridge (reflection)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Framework-instantiated components
-keep class * extends android.app.Service { <init>(...); }
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Reflection/resource-heavy libraries
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-keep class org.jsoup.** { *; }
-keep class androidx.security.** { *; }
-keep class androidx.webkit.** { *; }

# Enums & app config models (kept safe across minification)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.jhsoft.avataragent.agent.TtsEngine { *; }
-keep class com.jhsoft.avataragent.agent.AiProvider { *; }
-keep class com.jhsoft.avataragent.agent.CharacterCategory { *; }
-keep class com.jhsoft.avataragent.agent.ModelFormat { *; }
-keep class com.jhsoft.avataragent.agent.CompanionMode { *; }

# Optional annotationonly dependencies (tink via security-crypto, jsoup)
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.jspecify.annotations.**
