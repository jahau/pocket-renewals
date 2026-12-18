# Room, WorkManager, Navigation and kotlinx.serialization ship their own consumer rules.
# Type-safe navigation routes are @Serializable classes; keep their generated serializers.
-keepclassmembers @kotlinx.serialization.Serializable class io.github.jahau.pocketrenewals.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
