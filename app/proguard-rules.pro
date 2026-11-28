# Keep rules for SMscanner release builds (SPEC 11.2)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**

# Tesseract4Android JNI callbacks
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }

# Google ML Kit Text Recognition (GitHub flavor only)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# PdfBox-Android / BouncyCastle optional desktop refs
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
