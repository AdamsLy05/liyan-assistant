# 理砚助手 · R8 规则
# 自用不上架，规则只保留必要的：Compose 与反射相关由 AGP 默认规则覆盖。
-dontwarn org.jetbrains.annotations.**

# SSHJ 的 EdDSA 可选分支引用 JDK 内部 X509Key；Android 运行时使用的是
# 自带安全实现，这条分支不会在目标设备加载。
-dontwarn sun.security.x509.X509Key

# 保留行号，崩溃时能定位
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
