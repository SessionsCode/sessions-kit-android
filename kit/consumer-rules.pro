# Sessions Kit leaves Firebase out of the host app (see build.gradle.kts):
# the push code in its internal modules references it but never runs there.
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.tasks.**
