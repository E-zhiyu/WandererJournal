# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

-keep class com.wanderer.journal.data.save.** { *; }            # 保护数据保存相关的类
-keep class com.wanderer.journal.data.backup.** { *; }          # 保护POJO类
-keep class com.wanderer.journal.auxiliary.classes.** { *; }    # 保护辅助类

# 保持带有 @JavascriptInterface 注解的方法和类不被混淆
-keepattributes *Annotation*
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# JavaScript 交互桥梁类
-keep class com.wanderer.journal.helpers.appearance.AndroidBridge { *; }

# 软件更新信息类
-keep class com.wanderer.journal.helpers.VersionInfo { *; }

# ---------------- protobuf-lite（DataStore 使用的 proto 序列化） ----------------
# protobuf-javalite 的 GeneratedMessageLite 在运行时通过反射按字段名访问生成的 xxx_ 字段，
# 一旦被 R8 重命名或裁剪，读写 DataStore 时会因找不到字段而抛异常，导致启动崩溃
-keep class ** extends com.google.protobuf.GeneratedMessageLite { *; }
-keepclassmembers class ** extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.protobuf.**

# data.proto 生成的消息类位于 com.wanderer.journal 根包下，现有 data.save.** 规则覆盖不到，
# 这里显式保留消息类及其 Builder
-keep class com.wanderer.journal.AppSettings { *; }
-keep class com.wanderer.journal.AppSettings$* { *; }
-keep class com.wanderer.journal.AutoBackup { *; }
-keep class com.wanderer.journal.AutoBackup$* { *; }
-keep class com.wanderer.journal.DiaryAlarm { *; }
-keep class com.wanderer.journal.DiaryAlarm$* { *; }
-keep class com.wanderer.journal.DiaryDraft { *; }
-keep class com.wanderer.journal.DiaryDraft$* { *; }
-keep class com.wanderer.journal.SecuritySettings { *; }
-keep class com.wanderer.journal.SecuritySettings$* { *; }
-keep class com.wanderer.journal.DiaryShare { *; }
-keep class com.wanderer.journal.DiaryShare$* { *; }
-keep class com.wanderer.journal.Update { *; }
-keep class com.wanderer.journal.Update$* { *; }

# ---------------- 其他反射用法 ----------------
# MediaHelper 通过反射读取 ExifInterface 的全部 TAG_* 常量来导出 EXIF 信息
-keepclassmembers class androidx.exifinterface.media.ExifInterface {
    public static final java.lang.String TAG_*;
}