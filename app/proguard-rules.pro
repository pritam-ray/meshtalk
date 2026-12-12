# ProGuard / R8 Rules for MeshTalk Production Build

# Keep kotlinx.serialization models
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class ** {
    @kotlinx.serialization.Serializable *;
}
-keepclassmembers class * {
    *** Companion;
}
-keep class com.example.meshtalk.mesh.protocol.** { *; }

# Keep Room DB entities & DAOs
-keep class com.example.meshtalk.database.entity.** { *; }
-keep class com.example.meshtalk.database.dao.** { *; }

# Keep Hilt DI
-keep class **_HiltModules** { *; }
-keep class dagger.hilt.** { *; }

# Keep Google Play Services Nearby Connections
-keep class com.google.android.gms.nearby.** { *; }
