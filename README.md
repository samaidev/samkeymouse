# samkeymouse

把安卓手机变成电脑 / 电视盒子的 **无线遥控器**：鼠标、触控板、键盘、媒体控制，并附带**局域网音箱**与**无线麦克风**两个音频通道。Claude Code 日间暖白主题，**中英文 i18n（默认英文，跟随系统语言）**，已移除全部 Pro 付费墙、广告位与功能锁，全功能开放。

## 功能清单

| 模块 | 功能 |
|---|---|
| Connect | 局域网 / 蓝牙两种方式添加设备、已配对列表、重连、删除设备 |
| Touchpad | 单指拖动移动指针、点按左键、右侧滚动条滚动、左/中/右三键、空鼠开关、指针/滚动/空鼠速度与反转轴设置 |
| Keyboard | 实时打字、修饰键（Ctrl/Opt/Shift/Cmd）单击生效/双击锁定、Esc/Tab/退格/Del/Enter/Home/PgUp/PgDn/方向键 |
| Media | 上一首、播放/暂停、下一首、音量加减、静音 |
| Speaker | 局域网音箱：UDP 接收对端音频流并本机播放，音量/静音 |
| Mic | 无线麦克风：采集本机麦克风，UDP 实时发到对端，输入电平表 |
| Settings | 设备类型（Mac / Windows·Linux）、键盘布局、触控板速度与滚动方向、音量键映射 |

## 通道与端口

| 通道 | 传输 | 端口 | 方向 | 说明 |
|---|---|---|---|---|
| 控制通道 | 局域网 TCP / 蓝牙 SPP(RFCOMM) | TCP 5555 | 手机 → 对端 | 鼠标/键盘/媒体键指令，JSON 一行一帧 |
| 音箱通道 | 局域网 UDP | 5556 | 对端 → 手机 | PCM16 单声道 16kHz，AudioTrack 播放 |
| 麦克风通道 | 局域网 UDP | 5557 | 手机 → 对端 | PCM16 单声道 16kHz，对端播放或转虚拟麦克风 |

### 控制帧格式（JSON，换行分隔）

```json
{"type":"pointer","dx":12.5,"dy":-3.0}
{"type":"scroll","dx":0,"dy":-4}
{"type":"click","button":"left","action":"click"}
{"type":"key","code":"enter","action":"click"}
{"type":"modifier","mod":"ctrl","locked":false}
{"type":"text","text":"hello"}
{"type":"media","key":"playpause"}
```

`button`: left / middle / right；`action`: down / up / click；`mod`: ctrl / opt / shift / cmd；
`media`: playpause / next / prev / volup / voldown / mute。

## 目录结构

```
samkeymouse/
├── app/                          # 安卓工程
│   └── src/main/java/com/keymote/remote/
│       ├── ui/                   # 界面：主框架 + 五个功能页 + 设置页
│       ├── transport/            # TCP / 蓝牙 SPP 通道、设备持久化
│       ├── audio/                # 音箱接收、麦克风采集与前台服务
│       └── model/                # 状态、设置、帧构造
├── server/                       # 对端（电脑/盒子）配套程序
│   ├── keymote_server.py         # 控制接收端（鼠标/键盘/媒体键注入）
│   ├── mic_receiver.py           # 麦克风音频接收播放
│   ├── speaker_sender.py         # 本机音频采集 → 手机音箱
│   └── requirements.txt
└── README.md
```

## 编译

### 方式一：Android Studio（推荐）
1. 用 Android Studio（ Hedgehog 以上，自带 JDK 17）打开本目录；
2. 等待 Gradle 同步完成（首次会下载 Gradle 8.7 与依赖）；
3. 连接安卓手机（开启 USB 调试）或直接生成 APK：`Build → Build APK(s)`。

### 方式二：命令行
```bash
# 需 JDK 17、Android SDK（compileSdk 34）
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/samkeymouse-debug.apk
```

工程配置：minSdk 24 / targetSdk 34，Kotlin 1.9.24，AGP 8.5.2，Jetpack Compose BOM 2024.06.00。

## 对端服务启动

```bash
cd server
pip install -r requirements.txt

# 1. 控制接收端（鼠标/键盘/媒体键），默认 0.0.0.0:5555
python keymote_server.py

# 2. 无线麦克风接收端（电脑播放手机传来的声音），UDP 5557
python mic_receiver.py

# 3. 音箱发送端（电脑声音 → 手机 Speaker 页），把 192.168.1.20 换成手机 IP
python speaker_sender.py 192.168.1.20
```

### 连接步骤
1. 手机与电脑处于同一局域网；
2. 电脑先启动 `keymote_server.py`；
3. 手机 App → Connect → “局域网（同一 WiFi，IP:端口）”，输入电脑 IP（如 `192.168.1.20:5555`）；
4. 蓝牙方式：先在系统蓝牙设置中与对端配对，再从蓝牙设备列表选择（SPP 数据通道，对端需跑对应接收服务）。

## 蓝牙能力边界（重要）

以下两项是**安卓系统协议栈封闭导致的硬限制**，普通免 Root 第三方 App 无法实现，本工程不做伪功能：

| 诉求 | 免 Root 可行性 | 原因 / 替代路径 |
|---|---|---|
| 手机作为**蓝牙 A2DP Sink**（蓝牙耳机/音箱，接收对端音乐） | ❌ 不可 | A2DP Sink 是系统 `@hide` 特权服务，解码后音频流不向第三方开放；需固件/协议栈支持，通常 Root + Magisk 模块或定制 ROM 才能开启 |
| 手机作为**蓝牙 HFP 麦克风**（把本机麦走蓝牙语音协议送给对端） | ❌ 不可 | SCO/HFP 音频通道归系统蓝牙栈与音频框架，第三方只能从蓝牙耳机收音，不能把本机麦经蓝牙语音协议送出；同样需 Root/ROM |
| 手机作为**局域网音箱 / 无线麦克风** | ✅ 可走 | 走 WiFi/UDP 数据通道，免 Root；WO Mic、AudioRelay、SoundWire 同类方案均如此 |

> 若设备已 Root 并开启系统 A2DP Sink / HFP 角色，音频可直接在系统蓝牙设置里配对连接，无需经过本 App。

## 平台注意事项

- **Linux**：pynput 注入依赖 X11 环境；Wayland 下鼠标键盘模拟可能受限。
- **macOS**：首次运行需在“系统设置 → 隐私与安全性 → 辅助功能/输入监控”中允许 Python。
- **Windows**：`speaker_sender.py` 采集系统声音需开启“立体声混音”或使用 VB-Cable 等虚拟回采设备。
- 音频为 16kHz 单声道 PCM，优先保证低延迟与低带宽；如需更高音质可调高采集率并在对端同步修改。
- 麦克风/音箱为局域网直连，请勿在公共网络暴露 5556/5557 端口。
