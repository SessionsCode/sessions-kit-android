# Keep kotlinx.serialization generated serializers for the buyer module's DTOs.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class website.sessions.buyer.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class website.sessions.buyer.**$$serializer { *; }

# The bot-challenge web view's JavaScript bridge (`BotChallengeWebView`):
# R8 would otherwise rename or strip the method the page calls.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
