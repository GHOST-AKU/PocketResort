<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_resort.png" alt="口袋度假村图标" width="144">
</p>

<h1 align="center">口袋度假村</h1>
<p align="center"><strong>POCKET RESORT · OFFLINE GAME ROOM</strong></p>

<p align="center">
  <img src="https://img.shields.io/badge/ANDROID-6.0%2B-E0443E?style=for-the-badge&logo=android&logoColor=white" alt="Android 6.0 及以上">
  <img src="https://img.shields.io/badge/GAMES-6-CB2727?style=for-the-badge&logo=gamepad&logoColor=white" alt="六款游戏">
  <img src="https://img.shields.io/badge/PLAY-OFFLINE-2D594D?style=for-the-badge&logo=wifi&logoColor=white" alt="离线游玩">
  <img src="https://img.shields.io/badge/CHIPS-ONE%20SHARED%20WALLET-BE8C52?style=for-the-badge" alt="统一筹码账户">
</p>

<p align="center">
  六张游戏桌，一笔共享筹码，一场不必赶时间的度假。<br>
  庄家已经就座，骰子也擦亮了。挑一张桌，慢慢玩吧。 🎲
</p>

<p align="center">
  <a href="#六张游戏桌想坐哪张就坐哪张"><strong>看看有哪些游戏</strong></a>
  &nbsp;·&nbsp;
  <a href="#贵宾礼遇中心"><strong>逛逛礼遇中心</strong></a>
  &nbsp;·&nbsp;
  <a href="#想自己构建"><strong>自己构建</strong></a>
</p>

---

## 🎲 六张游戏桌，想坐哪张就坐哪张

| 游戏 | 开始怎么玩 | 桌上的小讲究 |
| --- | --- | --- |
| 🃏 **百家乐** | 在庄、闲或和局上下注，等牌面揭晓。 | 闲对、庄对和指定数字对子都能下注；大路等路单会记下每局走势。 |
| ♠️ **21 点** | 决定要牌还是停牌，尽量接近 21 点而不爆牌。 | 可以加倍、分牌或购买保险；最多将一手分成四手。 |
| 🎡 **欧式轮盘** | 在 0–36 号数字和红黑、单双等区域下注。 | 单号与组合投注都在同一张轮盘桌上，落球结果也会留下记录。 |
| 🎲 **骰宝** | 猜三颗骰子的总点数、大小单双或围骰。 | 可以选任意围骰，也可以指定某个点数的围骰。 |
| 🍒 **三轴老虎机** | 选好下注额，转动三轴，看图案停在哪一格。 | 派彩表列出每种组合的返还，下一转总有新答案。 |
| 🂡 **视频扑克** | 发下五张牌，选好要留下的牌，再换牌结算。 | 从对子到皇家同花顺，返还表随时可以翻出来看。 |

## ✨ 度假村里的小小讲究

- **筹码共用一份。** 六款游戏从同一个本地账户取用筹码。每局结束时结算余额，离开牌桌后该局进度会重置。
- **从大厅换张桌。** 手机和平板都能使用，大厅卡片可以左右滑动切换游戏。
- **礼遇也能用筹码换。** 在「贵宾礼遇中心」兑换总统套房、主厨晚宴，或一杯只要 1 筹码的自来水。兑换物会留在本机收藏里。
- **不联网也能开桌。** 牌局、筹码和收藏都保存在设备本地，不需要注册账号。
- **设置集中在大厅。** 音效、触感和其他全局选项都能从统一设置里调整。

筹码和兑换物都是应用内的虚拟内容，不对应真实货币或现实服务。

## ⬇️ 想现在就开玩？

用下方的 Gradle 命令构建调试版 APK，然后把生成的安装包传到 Android 手机：

```sh
./gradlew assembleDebug
```

APK 会生成在 `app/build/outputs/apk/debug/app-debug.apk`。应用支持 Android 6.0 及以上。如果系统提示不允许安装此来源的应用，请在设置中允许当前文件管理器安装应用。

## 🛠️ 想自己构建？

用 Android Studio 打开仓库，或准备 JDK 21 和 Android SDK 35 后运行：

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

当前应用版本为 **4.6**，`versionCode` 为 **10**。Gradle Wrapper 会自动下载项目所需的 Gradle 8.11.1。

Material Design 图标和组件的来源及授权说明见 [`google-material.txt`](app/src/main/assets/licenses/google-material.txt)。

---

<p align="center">
  <sub>不用排队，也没有代币机。祝你今天玩得开心。 💖</sub>
</p>
