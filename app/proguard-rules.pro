# Preserve generic signatures and runtime annotations used by Retrofit/Gson.
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeInvisibleParameterAnnotations,AnnotationDefault,Exceptions,MethodParameters

# Retrofit reads HTTP annotations and generic method signatures at runtime.
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# R8 full mode cannot see dynamic Proxy implementations. Keep all Retrofit services,
# including inherited service interfaces, so values are not optimized to null.
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface * extends <1>

# Suspend service methods carry their response type through Continuation<T>.
-keep,allowoptimization,allowshrinking,allowobfuscation class kotlin.coroutines.Continuation

# Preserve generic signatures of every Retrofit return type under R8 full mode.
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowoptimization,allowshrinking,allowobfuscation class <3>
-keep,allowoptimization,allowshrinking,allowobfuscation class retrofit2.Response

# Project service interfaces are runtime-reflection entry points. Keep all methods
# and signatures while still allowing class-name obfuscation.
-keep,allowobfuscation interface com.miaowufm.player.data.api.MiaoWuApiService { *; }
-keep,allowobfuscation interface com.miaowufm.player.data.api.PublicApiService { *; }

-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*

# Gson model field names are serialized by reflection unless @SerializedName is present.
-keepclassmembers,allowoptimization class com.miaowufm.player.data.model.** {
    <fields>;
}
-keep,allowoptimization,allowobfuscation @com.google.gson.annotations.JsonAdapter class *
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Tencent Player SDK is initialized/reflected by the vendor runtime.
-keep class com.tencent.** { *; }
-dontwarn com.tencent.**

# Gson TypeToken: Release/R8 must not strip generic metadata from any remaining TypeToken subclasses.
# Project-owned parsing code uses TypeToken.getParameterized(), so it no longer depends on anonymous generic subclasses.
-keep class com.google.gson.reflect.TypeToken { *; }

# ============================================================================
# 喵呜FM Release 运行时契约（禁止删除）
#
# Debug 不执行代码压缩，因此 Retrofit/Gson/本地 JSON 即使缺少规则也可能正常；
# Release 的 R8 会裁剪接口泛型、字段名称、内部类关系和枚举成员。
# 登录、发布页域名、AppControl、详情、收藏历史、下载与播放状态都依赖这些信息。
# ============================================================================

# Retrofit 服务是动态代理入口。这里不允许缩减、优化或改名，确保 93 个接口在
# Release 中与 Debug 保持相同的方法注解、参数注解和 suspend 泛型签名。
-keep interface com.miaowufm.player.data.api.MiaoWuApiService { *; }
-keep interface com.miaowufm.player.data.api.PublicApiService { *; }

# 账号和缓存对象通过 Gson 持久化，只保留序列化字段；普通方法仍允许裁剪与混淆。
-keepclassmembers,allowoptimization class com.miaowufm.player.data.auth.** {
    <fields>;
}
-keepclassmembers,allowoptimization class com.miaowufm.player.data.cache.** {
    <fields>;
}

# 下载任务、离线任务和播放器快照会直接用 Gson 写入 SharedPreferences。
# 字段一旦被 R8 改名，升级后的正式版就无法读取 Debug/旧正式版数据。
-keepclassmembers,allowoptimization class com.miaowufm.player.download.** {
    <fields>;
}
-keepclassmembers,allowoptimization class com.miaowufm.player.player.TrackInfo {
    <fields>;
}
-keepclassmembers,allowoptimization class com.miaowufm.player.player.AudioPlayerManager$PersistedPlayerSnapshot {
    <fields>;
}
-keep class com.miaowufm.player.player.RepeatMode { *; }
-keep class com.miaowufm.player.player.PlayerEngineType { *; }

# 枚举名称被保存到本地或由 Gson 解析，必须保持常量名称与 valueOf/values。
-keepclassmembers enum com.miaowufm.player.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

# Android Gradle Plugin 会为 Manifest 组件生成保留规则，不再保留整个组件包，
# 让通知、更新等包内未使用的辅助代码仍可被移除。

# 保留 Kotlin 元数据，避免 suspend、默认参数及泛型元数据被裁剪。
-keep class kotlin.Metadata { *; }
-keep class com.miaowufm.player.ui.reader.WindowCutoutCompatApi28 { *; }
