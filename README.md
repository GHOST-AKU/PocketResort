<p align="center">
  <img src="assets/pocket-resort-banner.svg" alt="口袋度假村，红黑轮盘、扑克牌和共享筹码" width="100%">
</p>

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/Q0V82CLC7G)
[![Liberapay](https://img.shields.io/badge/Liberapay-Donate-F6C915?logo=liberapay&logoColor=black)](https://liberapay.com/GHOST_AKU/)

<p align="center">
  <img src="https://img.shields.io/badge/ANDROID-6.0%2B-E0443E?style=for-the-badge&logo=android&logoColor=white" alt="Android 6.0 及以上">
  <img src="https://img.shields.io/badge/GAMES-6-CB2727?style=for-the-badge&logo=gamepad&logoColor=white" alt="六款游戏">
  <img src="https://img.shields.io/badge/PLAY-OFFLINE-2D594D?style=for-the-badge&logo=wifi&logoColor=white" alt="离线游玩">
  <img src="https://img.shields.io/badge/CHIPS-ONE%20SHARED%20WALLET-BE8C52?style=for-the-badge" alt="统一筹码账户">
</p>

<p align="center">
  每局结算，筹码回到同一处。离开牌桌，本局就从头开始。<br>
  今晚想押一手牌，还是听轮盘多转一圈？
</p>

<p align="center">
  <a href="#先选一张桌"><strong>先选一张桌</strong></a>
  &nbsp;·&nbsp;
  <a href="#贵宾礼遇中心"><strong>看看筹码能换什么</strong></a>
  &nbsp;·&nbsp;
  <a href="#手机安装与本地构建"><strong>构建安装包</strong></a>
</p>

---

## 🎲 先选一张桌

| 牌桌 | 这一局怎么玩 | 你可以留意 |
| --- | --- | --- |
| 🃏 **百家乐** | 在庄、闲或和局上下注，等牌面揭晓。 | 闲对、庄对、指定数字对子都能下注，路单会逐局记录走势。 |
| ♠️ **21 点** | 决定要牌或停牌，让点数尽量靠近 21。 | 可以加倍、分牌和买保险，最多把一手牌分成四手。 |
| 🎡 **欧式轮盘** | 在 0–36 号数字、红黑和单双等区域下注。 | 选单号或组合投注，看小球最后停在哪里。 |
| 🎲 **骰宝** | 猜三颗骰子的总点数、大小单双或围骰。 | 可押任意围骰，也可指定围骰点数。 |
| 🍒 **三轴老虎机** | 选下注额，转动三轴图案。 | 派彩表会告诉你每种组合返还多少筹码。 |
| 🂡 **视频扑克** | 发五张牌，挑出留下的牌，再换牌结算。 | 对子、顺子、同花直到皇家同花顺，都能在返还表里查到。 |

## 🪙 一笔筹码，六种玩法

百家乐、21 点、轮盘、骰宝、老虎机和视频扑克共用一个本地筹码账户。每局结算后的余额会带回大厅。离开游戏后，本局的手牌、下注和回合进度会重置。

手机竖屏和横屏平板都可游玩。大厅卡片能左右滑动，桌内的路单、统计和记录也能像小组件一样切换。音效和触感选项集中在全局设置中。

所有牌局、筹码余额和兑换收藏都保存在设备本地，不需要注册账号或联网。

## 🏨 贵宾礼遇中心

### 度假村礼遇

| 礼遇 | 兑换价 |
| --- | ---: |
| 总统套房 | 30,000 筹码 |
| 米其林主厨晚宴 | 8,000 筹码 |
| 私人泳池派对 | 5,000 筹码 |
| 歌剧院私人包厢 | 12,000 筹码 |

### 不得不品鉴的纪念品

| 纪念品 | 兑换价 |
| --- | ---: |
| 一杯自来水 | 1 筹码 |
| 一份破产纪念证书 | 10 筹码 |
| 度假村的猫咪（仅可领养一次） | 888 筹码 |
| 一张经济学学位证书 | 5,000 筹码 |
| 一顶纯金皇冠 | 888,888 筹码 |
| 一座私人岛屿 | 100,000,000 筹码 |
| 一家投资银行 | 500,000,000 筹码 |
| 整座赌场的虚拟产权证 | 1,000,000,000 筹码 |

领养后从大厅「猫咪窗台」进入海湾窗台，点击「改名」可自定义名字，留空保存可恢复「小满」。橘白、墨蓝和奶油三种毛色可免费切换。

每件礼物都配有像素插画和一段小故事。确认兑换后，余额会即时扣减，物品会收入本机的「我的礼遇」。这些筹码与礼物都是应用内虚拟内容。

## 📲 手机安装与本地构建

用 Android Studio 打开项目，或准备 **JDK 21** 和 **Android SDK 35** 后运行：

```sh
./gradlew assembleDebug
```

调试版 APK 会生成在 `app/build/outputs/apk/debug/app-debug.apk`。应用支持 Android 6.0 及以上。

运行单元测试：

```sh
./gradlew testDebugUnitTest
```

当前应用版本为 **4.6**，`versionCode` 为 **10**。Gradle Wrapper 会自动下载 Gradle 8.11.1。Material Design 图标和组件的来源及授权说明见 [`google-material.txt`](app/src/main/assets/licenses/google-material.txt)。

---

<p align="center">
  <sub>旧牌局留在桌边，结算筹码跟你回大厅。下一局，仍由你开场。</sub>
</p>
