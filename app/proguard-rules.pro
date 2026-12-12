# Keep Rust JNI bridge methods and signatures
-keep class com.lazzy.gallery.data.RustBridge {
    native <methods>;
    *;
}

# Keep Room entities, DAOs, and projection classes
-keep class com.lazzy.gallery.data.local.** { *; }

# Keep Parcelable/Immutable models if referenced reflectively
-keep class com.lazzy.gallery.data.MediaModel { *; }
-keep class com.lazzy.gallery.data.Album { *; }
-keep class com.lazzy.gallery.data.AlbumInfo { *; }
-keep class com.lazzy.gallery.data.ExifMetadata { *; }

# ML Kit Text Recognition & Face Detection
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_face.** { *; }
-keep class com.google.mlkit.vision.face.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_vision_face.**
