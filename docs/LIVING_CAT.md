# 小满 · 角色与维护说明

默认名为小满，初始毛色为橘白。每个账户仅可领养一次，旧存档的兑换记录与余额保持原样。领养后从大厅「猫咪窗台」或礼遇中心「窗台」进入，能改名、免费切换橘白、墨蓝和奶油三种外观，也能唤过来、摸摸头、打个滚、跳栏杆、洗洗脸或哄入睡。名字留空恢复默认。窗台互动不产生筹码奖励。

角色的图形、动作和海湾场景由本项目原创绘制。`tools/cat/cat.py` 是角色造型和配色源，`tools/cat/motions.py` 是动作关键帧和导出器，`tools/cat/harbour.py` 是窗台场景源。绘制以 88 × 88 个透明像素为一格，锚点为 (44, 60)，对应前爪的落脚处。`drawable-nodpi/living_cat.png` 是默认帧表，墨蓝和奶油使用同目录的 living_cat_indigo.png 和 living_cat_cream.png，`CatPose.kt` 由导出器生成。图片以最近邻方式采样，不使用字体或表情符号代替角色。

需要 Python 3 和 Pillow。可在项目根目录运行以下命令重新生成素材。导出器也会输出三个候选造型和动作联系表，便于审查不同尺寸下的轮廓、表情和边缘。

```sh
mkdir -p /tmp/living
python3 tools/cat/cat.py /tmp/living
python3 tools/cat/motions.py /tmp/living
python3 tools/cat/harbour.py
```

维护动作时一起审查接触点、连贯性与素材边界。走路、跳跃、抚摸、睡眠、洗脸、打哈欠、打滚、抱起、垂尾和叼筹码均有独立逐帧姿势。`CatBeat` 将起跳、空中弧线和落地压缩与帧序列对应。头、耳、尾和四肢在源文件中分别绘制和运动。`CatLife` 决定动作时机，`CatSprite` 只负责画图及以当前帧的透明度命中触摸。

`CatLayer` 安装在应用内部内容视图之上，离开前台、窗口失焦或打开弹窗时暂停。`CatSurvey` 根据实际布局寻找标题栏、状态栏的空隙，只将明确标注的大厅插画、酒廊陈设和海湾窗台当作额外活动区域。它不会把游戏中的自绘牌桌当作空位。页面在关键开奖或调制动作期间标记忙碌，定时到达的来访会保留到动作结束。小屏空间不足时用探头或文字。装饰层的空白处不消费触摸。海湾窗台支持在窗台和栏杆间跳跃，跨区域移动则通过边缘隐去和重新探头来完成，避免飞过游戏的交互区。

`CatMemory` 只保存当前进程中朝向、位置比例和睡眠状态，不持有 Activity。`TableSession` 持有独立的前台来访时钟，旋转屏幕沿用同一时钟。`CatVisits` 为赠礼使用独立随机源。`ChipAccount` 在现有 AtomicFile 后追加可选记录。没有猫记录的旧文件不需迁移。领取筹码和清除待入账标记是同一次原子写入，高水位 ID 阻止重复记录。读取失败时不以默认余额覆盖账户。

全局设置提供「显示」加上当前猫名和「猫猫动效」。关闭角色或动效不改变赠礼概率。系统关闭动画时也使用静态表现。角色节点可被无障碍服务聚焦，赠礼提示通过礼貌播报说明来源、金额和入账状态。

可运行普通单元测试与发行构建。

```sh
./gradlew testReleaseUnitTest assembleRelease
```

`tools/cat/tests` 中是使用 Robolectric 原生图形后端的离屏交互与布局测试。它们只在测试进程引入 Robolectric，不加入 APK。`tools/cat/run-robolectric.sh` 在临时目录构建测试工程，支持 `CAT_PROOFS_DIR` 指定输出目录。测试运行需要 Android SDK 和 Gradle 可取得项目与 Robolectric 的测试依赖。若 Gradle 已单独安装，可用 `CAT_GRADLE_BIN` 指定可执行文件。离线运行还可用 `CAT_ROBOLECTRIC_ANDROID_DIR` 指定已缓存的 Android 框架包，并传入 `--offline`。测试截图并不能代替真机的动画流畅度、TalkBack 和系统窗口行为检查。

本次 5.7.0 预览包使用了与环境中 5.6.0 预览包一致的证书。`tools/sign-preview.sh` 会先核对证书指纹，再对已构建的发行包签名。源码包不包含签名密钥。换一台机器重现可覆盖安装的签名包，需要使用原有的密钥库。
