-dontwarn kotlinx.serialization.**
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.longge.youji.**$$serializer { *; }
-keepclassmembers class com.longge.youji.** {
    *** Companion;
}
-keepclasseswithmembers class com.longge.youji.** {
    kotlinx.serialization.KSerializer serializer(...);
}
