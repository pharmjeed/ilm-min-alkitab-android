-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.pharmjeed.ilmminalkitab.**$$serializer { *; }
-keepclassmembers class com.pharmjeed.ilmminalkitab.** {
    *** Companion;
}
-keepclasseswithmembers class com.pharmjeed.ilmminalkitab.** {
    kotlinx.serialization.KSerializer serializer(...);
}
