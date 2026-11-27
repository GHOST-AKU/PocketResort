# 口袋度假村（Pocket Resort）

一款 Kotlin 编写的离线 Android 桌游合集，包含百家乐、21 点、欧式轮盘、三轴老虎机、骰宝和视频扑克。游戏共用本地筹码账户，牌桌进度在离开游戏后重置。

## 构建

需要 JDK 21 和 Android SDK 35。

```sh
./gradlew assembleDebug
```

APK 输出在 `app/build/outputs/apk/debug/`。运行单元测试：

```sh
./gradlew testDebugUnitTest
```

## 版本

当前应用版本为 4.6，`versionCode` 为 10。
