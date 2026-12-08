// 根构建脚本：只声明插件版本，不在这里写具体配置
// 版本与 D:\Android 里已有的 Gradle 8.11.1 / SDK 35 对齐
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    // Kotlin 2.0 起，Compose 编译器改为独立插件
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
