# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers for readable Release crash stack traces while hiding source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Moshi @JsonQualifier annotations referenced by generated adapters
# (@FlexibleCalendar, @FlexibleInt, @FlexibleBool in EspnDtos.kt).
-keep @com.squareup.moshi.JsonQualifier @interface *

# Preserve custom @FromJson / @ToJson adapter methods discovered reflectively
# by Moshi.Builder.add(...) in NetworkModule.kt.
-keepclassmembers class * {
    @com.squareup.moshi.FromJson *;
    @com.squareup.moshi.ToJson *;
}

