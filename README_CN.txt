苗舞FM Android 源码包
版本：1.1.4（versionCode 114）

编译 Full Debug：在本目录打开 PowerShell，设置本机 JAVA_HOME 与 Android SDK，然后运行：
  .\gradlew.bat :app:assembleFullDebug

本压缩包不含本机 local.properties、API 引导密钥、腾讯播放器许可证、Gradle 缓存和 local-m2 二进制依赖镜像。
需要构建时，请将 *.example.properties 按需复制为对应的本机配置文件并自行填入合法配置；不要把密钥提交或分享。
首次构建需要通过 Gradle 获取依赖；APK 已另行提供。
