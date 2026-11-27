# Keep rules for SMscanner release builds (SPEC 11.2)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
