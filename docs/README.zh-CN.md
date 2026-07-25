# GyroMouse — 陀螺仪虚拟鼠标

[English](../README.md) | **简体中文** | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Español](README.es.md) | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**让触摸屏损坏的 Android 手机重获新生。**

GyroMouse 是一款无障碍辅助应用：**倾斜手机**移动屏幕上的虚拟光标、用**音量键**点击与拖拽、**甩动手机**执行返回与回桌面——完全不需要触摸屏幕。适用于任何触摸失灵但显示正常、且能通过外接鼠标或 ADB 完成初次设置的 Android 8.0+ 设备。

## 功能特色

| 操作 | 手势 |
|------|------|
| 移动光标 | 倾斜手机（往哪边倾斜光标往哪边滚，倾角越大越快） |
| 点击 | 音量上键短按 |
| 长按屏幕 | 音量上键长按（≥ 0.45 秒） |
| 拖拽 / 滑动 | **按住音量下键 + 倾斜**（松开 = 手指抬起） |
| 姿态回中 | 音量下键短按（以当前握持角度为中位，光标回到屏幕中心） |
| 返回 | 手机向左甩 |
| 桌面 | 手机向下甩 |

其他亮点：

- **机型无关**：光标尺寸与速度按屏幕密度（dp）换算，任何分辨率手感一致；支持横竖屏
- **应用内设置**：光标灵敏度（30–300%）、甩动手势开关、甩动触发力度（50–200%），即时生效
- **多语言**：17 种语言，未匹配时回退英文
- **极致保活**：常驻前台通知 + 唤醒锁 + 看门狗（服务被杀后自动重新启用）+ 开机自启
- **Direct Boot 支持**：重启后**在首次解锁之前**光标即可使用，可以直接输入锁屏 PIN——触摸屏损坏时至关重要
- **零依赖**：纯 Java、无第三方库，APK 极小

## 工作原理

- **光标绘制**：无障碍 `TYPE_ACCESSIBILITY_OVERLAY` 悬浮层，不拦截任何触摸事件
- **姿态感知**：`TYPE_GAME_ROTATION_VECTOR`（陀螺仪 + 加速度计融合，无磁力计漂移；不支持时回退 `TYPE_ROTATION_VECTOR`）；相对校准中位的倾角经死区与增益换算为光标速度
- **输入注入**：`AccessibilityService.dispatchGesture()` 实现点按、长按与连续拖拽（`StrokeDescription.continueStroke`），无需 root
- **音量键拦截**：无障碍按键过滤（`FLAG_REQUEST_FILTER_KEY_EVENTS`）
- **甩动检测**：常驻陀螺仪监听角速度，Z 轴正峰值 = 左甩（返回），X 轴负峰值 = 下甩（桌面）。默认阈值来自真实手势录制数据分析，远高于正常操作水平；触发后光标冻结 0.7 秒，0.9 秒不应期防止连触

## 系统需求

- Android 8.0（API 26）及以上
- 旋转矢量传感器（几乎所有手机都有；甩动手势额外需要陀螺仪）
- 初次设置需要以下**任一**方式：
  - USB-C / OTG 外接鼠标（最简单，Android 原生支持、即插即用）
  - 电脑 + ADB（需要屏幕损坏之前已开启 USB 调试）

## 安装

### 方式 A：外接鼠标（推荐，无需电脑）

1. 用鼠标安装 APK（自行构建或从 Releases 下载）
2. 打开 GyroMouse，点击"打开无障碍设置"，启用 **GyroMouse 光标** 服务
3. 光标出现后即可拔掉鼠标，改用倾斜 + 音量键操作

### 方式 B：ADB（无需任何外接硬件）

```bash
# 安装
adb install app-debug.apk

# 不触摸屏幕直接启用无障碍服务
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### 强烈建议：ADB 强化命令（保活与自我复活）

以下一次性命令让看门狗具备"服务被杀后自动重新启用"的能力，并豁免系统省电查杀。应用更新后依然保持：

```bash
# 允许应用改写无障碍设置（自我复活的关键）
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# 显示常驻通知
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# 电池优化白名单 + 后台运行豁免
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### 深度定制的 Android 系统

部分厂商系统自带激进的应用启动管理，会无视上述设置杀掉后台服务。若你的系统有"应用启动管理"/"自启动管理"页面，请把 GyroMouse 改为**手动管理**，并允许自启动、关联启动与后台活动三项。

## 使用技巧

- 换姿势握手机后，短按音量下键以新握持角度回中
- 甩动手势误触发（或甩不出来）：在应用内调整"甩动触发力度"，或直接关闭甩动手势
- 文字输入：用光标点击屏幕键盘即可；长文推荐语音输入
- 在电脑旁可用 [scrcpy](https://github.com/Genymobile/scrcpy) 镜像控制手机，离开电脑时用 GyroMouse

## 从源码构建

标准 Android Gradle 项目，用 Android Studio 打开即可，或命令行：

```bash
./gradlew assembleDebug
# APK 输出：app/build/outputs/apk/debug/app-debug.apk
```

无第三方依赖；`compileSdk 36 / minSdk 26 / targetSdk 34`。

## 甩动手势调参（进阶）

甩动阈值因人而异。服务内置传感器录制功能，可录下你自己的手势数据离线分析：

```bash
# 开始录制（陀螺仪 + 线性加速度，约 400Hz，CSV 格式）
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ……做若干次你的手势……
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# 取回数据（格式：timestamp_ns,type(G/A),x,y,z）
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

分析每次甩动的主导轴与峰值后，修改 `GyroMouseService.java` 中的 `FLICK_BACK_Z` / `FLICK_HOME_X`。录制期间拖拽与甩动检测自动暂停。

## 已知限制

- 无障碍服务的初次授权无法完全绕过——这是 Android 的安全设计；既没开过 USB 调试又没有 OTG 鼠标的手机无法完成初次设置
- ADB 注入的音量键事件（`input keyevent`）会绕过无障碍按键过滤器，测试音量键必须按实体键
- 常驻唤醒锁以"绝不被杀"优先，耗电高于普通应用；目标设备通常插电使用
- 锁屏 PIN 界面光标可用（Direct Boot），但部分厂商锁屏可能限制手势注入

## 许可证

[MIT License](../LICENSE)
