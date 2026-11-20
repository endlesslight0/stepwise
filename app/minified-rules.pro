# Extra keeps for the `minified` build type only, which runs MinifiedCoachTest against the shrunk app.
# They cover our own small classes the test calls directly, so the SDK and Jackson are shrunk exactly
# as in release.
-keep class com.uptimeprep.app.ai.** { *; }
-keep class com.uptimeprep.app.content.OpenAnswer { *; }
# The test APK shares the app's Kotlin stdlib and coroutines but calls parts the app doesn't
# (runBlocking, lazy, thread), so keep them whole here. kotlin.reflect stays shrunk as in
# release, because Jackson's reflection runs through it — that's what this build checks.
-keep class !kotlin.reflect.**, kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }
# The AndroidX test runner calls androidx.tracing, which the shrunk app otherwise drops.
-keep class androidx.tracing.** { *; }
