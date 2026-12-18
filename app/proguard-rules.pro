# Glance instantiates ActionCallback implementations by reflection.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# kotlinx.serialization ships its own rules; keep our serializable model explicitly as a safety net.
-keepclassmembers @kotlinx.serialization.Serializable class io.github.korrozyf.mychecklists.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.korrozyf.mychecklists.data.**$$serializer { *; }
