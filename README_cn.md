# SamKeyMouse

[English](README.md)

把安卓手机变成电脑 / 电视盒子的无线遥控器：**蓝牙 HID 键盘与鼠标**，并附带局域网音箱与无线麦克风。手机对外呈现为标准蓝牙 HID 设备，对端无需安装配套服务端。全功能开放，无 Pro 付费墙、无广告。

## 界面截图

| 连接 | 触控板 | 设置 |
|:---:|:---:|:---:|
| ![连接](docs/screenshots/home_zh.jpg) | ![触控板](docs/screenshots/touchpad_zh.jpg) | ![设置](docs/screenshots/settings_zh.jpg) |

## 功能清单

| 页面 | 功能 |
|---|---|
| 连接 | 局域网 / 蓝牙两种方式添加设备、已配对列表、重连、忽略设备；仅配对条目按钮作为唯一连接状态入口 |
| 触控板 | 单指拖动移动指针；单指点按 = 左键；双指点按 = 右键；双指滑动 = 滚动；侧边滚动条；空鼠；指针 / 滚动 / 空鼠速度与反转滚动 |
| 键盘 | 实时输入、F1–F12、13 个快捷键（Windows/Linux 与 Mac 两套）、一次性批量文本发送、密码模式、剪贴板粘贴、修饰键 Ctrl / Opt / Shift / Cmd、常用导航键 |
| 媒体 | 上一首、播放/暂停、下一首、音量加减、静音 |
| 音箱 | 局域网音箱：UDP 接收对端音频流并本机播放，音量 / 静音 |
| 麦克风 | 无线麦克风：采集本机麦克风，UDP 实时发到对端，输入电平表 |
| 设置 | 设备类型（Mac / Windows·Linux）、键盘布局、触控板速度、音量键映射（本机 / 电脑 / 翻页 / 方向键）、打字速度、扫码回车、自动重连、按键震动、保持唤醒、语言（跟随系统 / 中文 / English） |

## 通道

| 通道 | 传输 | 端口 | 方向 | 说明 |
|---|---|---|---|---|
| HID 键鼠 | 蓝牙 HID（profile 19） | — | 手机 → 对端 | 标准 HID Device，对端 Host 正常配对即可，无需服务端 |
| 控制（旧通道） | 局域网 TCP / 蓝牙 SPP(RFCOMM) | TCP 5555 | 手机 → 对端 | 鼠标 / 键盘 / 媒体键指令，JSON 一行一帧 |
| 音箱 | 局域网 UDP | 5556 | 对端 → 手机 | PCM16 单声道 16kHz，AudioTrack 播放 |
| 麦克风 | 局域网 UDP | 5557 | 手机 → 对端 | PCM16 单声道 16kHz，对端播放或转虚拟麦克风 |

### 控制帧格式（JSON，换行分隔）

```json
{"type":"pointer","dx":12.5,"dy":-3.0}
{"type":"scroll","dx":0,"dy":-4}
{"type":"click","button":"left","action":"click"}
{"type":"key","code":"enter","action":"click"}
{"type":"modifier","mod":"ctrl","locked":false}
{"type":"text","text":"hello"}
{"type":"shortcut","mods":["ctrl"],"usage":6}
{"type":"media","key":"playpause"}
```

- `button`：left / middle / right；`action`：down / up / click；`mod`：ctrl / opt / shift / cmd
- `shortcut`：`mods` 为修饰键名列表，`usage` 为 HID Usage ID（0 表示纯修饰键，如 Win 键）
- `media`：playpause / next / prev / volup / voldown / mute

## 目录结构

```
Keymote-Android/
├── app/
│   └── src/main/java/com/keymote/remote/
│       ├── ui/          # 主框架 + 触控板 / 键盘 / 媒体 / 音箱 / 麦克风 / 设置
│       ├── transport/  # HID Device 控制器、描述符、键位映射、SPP / TCP、设备持久化
│       ├── audio/       # 音箱接收、麦克风采集与前台服务
│       └── model/       # 状态、设置、帧构造
├── server/             # 对端（电脑 / 盒子）配套脚本
│   ├── keymote_server.py
│   ├── mic_receiver.py
│   ├── speaker_sender.py
│   └── requirements.txt
└── README_cn.md
```

## 编译

### Android Studio（推荐）
1. 用 Android Studio（Hedgehog 以上，自带 JDK 17）打开本目录；
2. 等待 Gradle 同步完成（Gradle 8.7、Kotlin 1.9.24）；
3. 连接安卓手机（开启 USB 调试）或直接生成 APK：`Build → Build APK(s)`。

### 命令行

```bash
# 需 JDK 17、Android SDK（compileSdk 34）
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/SamKeyMouse-debug.apk
```

工程配置：minSdk 28 / targetSdk 34，Kotlin 1.9.24，AGP 8.5.2，Jetpack Compose BOM 2024.06.00。

## 发版

推送 `v*` 标签（如 `v1.0.1`）即触发 Release CI：从标签读取版本名、按提交数生成 `versionCode`，构建已签名的 release APK 并附加到 GitHub Release。

```bash
git tag v1.0.1
git push origin v1.0.1
```

## 对端服务启动

```bash
cd server
pip install -r requirements.txt

# 1. 控制接收端（鼠标 / 键盘 / 媒体键），默认 0.0.0.0:5555
python keymote_server.py

# 2. 无线麦克风接收端（电脑播放手机传来的声音），UDP 5557
python mic_receiver.py

# 3. 音箱发送端（电脑声音 → 手机音箱页），把 192.168.1.20 换成手机 IP
python speaker_sender.py 192.168.1.20
```

### 连接步骤
1. 手机与电脑处于同一局域网；
2. HID 通道先在系统蓝牙设置中与手机配对，再从已配对列表选择；
3. 旧局域网通道：电脑先启动 `keymote_server.py`，再在连接页输入电脑 IP（如 `192.168.1.20:5555`）。

## 蓝牙能力边界（重要）

以下两项是安卓系统协议栈封闭导致的硬限制，普通免 Root 第三方 App 无法实现，本工程不做伪功能：

| 诉求 | 免 Root 可行性 | 原因 / 替代路径 |
|---|---|---|
| 手机作为蓝牙 A2DP Sink（蓝牙耳机 / 音箱，接收对端音乐） | ❌ 不可 | A2DP Sink 是系统 `@hide` 特权服务，解码后音频流不向第三方开放；需固件 / 协议栈支持，通常 Root + Magisk 模块或定制 ROM 才能开启 |
| 手机作为蓝牙 HFP 麦克风（把本机麦走蓝牙语音协议送给对端） | ❌ 不可 | SCO/HFP 音频通道归系统蓝牙栈与音频框架，第三方只能从蓝牙耳机收音，不能把本机麦经蓝牙语音协议送出；同样需 Root / ROM |
| 手机作为局域网音箱 / 无线麦克风 | ✅ 可走 | 走 WiFi/UDP 数据通道，免 Root；WO Mic、AudioRelay、SoundWire 同类方案均如此 |

> 若设备已 Root 并开启系统 A2DP Sink / HFP 角色，音频可直接在系统蓝牙设置里配对连接，无需经过本 App。

## 平台注意事项

- **Linux**：pynput 注入依赖 X11 环境；Wayland 下鼠标键盘模拟可能受限。
- **macOS**：首次运行需在“系统设置 → 隐私与安全性 → 辅助功能 / 输入监控”中允许 Python。
- **Windows**：`speaker_sender.py` 采集系统声音需开启“立体声混音”或使用 VB-Cable 等虚拟回采设备。
- 音频为 16kHz 单声道 PCM，优先保证低延迟与低带宽；如需更高音质可两端同步调高采集率。
- 麦克风 / 音箱为局域网直连，请勿在公共网络暴露 5556/5557 端口。
