# Keep LibVLC JNI callbacks and native wrappers intact
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**
