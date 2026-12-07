# Room schema classes are retained as required by annotation processing.
-keep class androidx.room.** { *; }
# Keep ML Kit barcode classes for reflective model loading.
-keep class com.google.mlkit.vision.barcode.** { *; }
-dontwarn javax.annotation.**
