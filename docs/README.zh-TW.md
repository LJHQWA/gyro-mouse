# GyroMouse — 陀螺儀虛擬滑鼠

[English](../README.md) | [简体中文](README.zh-CN.md) | **繁體中文** | [日本語](README.ja.md) | [한국어](README.ko.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Español](README.es.md) | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**讓觸控螢幕損壞的 Android 手機重獲新生。**

GyroMouse 是一款無障礙輔助應用程式：**傾斜手機**移動螢幕上的虛擬游標、用**音量鍵**點擊與拖曳、**甩動手機**執行返回與回桌面——完全不需要觸控螢幕。適用於任何觸控失靈但顯示正常、且能透過外接滑鼠或 ADB 完成初次設定的 Android 8.0+ 裝置。

## 功能特色

| 操作 | 手勢 |
|------|------|
| 移動游標 | 傾斜手機（往哪邊傾斜游標往哪邊滾，傾角越大越快） |
| 點擊 | 音量上鍵短按 |
| 長按螢幕 | 音量上鍵長按（≥ 0.45 秒） |
| 拖曳 / 滑動 | **按住音量下鍵 + 傾斜**（鬆開 = 手指抬起） |
| 姿態回中 | 音量下鍵短按（以目前握持角度為中位，游標回到螢幕中心） |
| 返回 | 手機向左甩 |
| 桌面 | 手機向下甩 |

其他亮點：

- **機型無關**：游標尺寸與速度按螢幕密度（dp）換算，任何解析度手感一致；支援橫直屏
- **應用內設定**：游標靈敏度（30–300%）、甩動手勢開關、甩動觸發力度（50–200%），即時生效
- **多語言**：17 種語言，未匹配時回退英文
- **極致保活**：常駐前台通知 + 喚醒鎖 + 看門狗（服務被殺後自動重新啟用）+ 開機自啟
- **Direct Boot 支援**：重啟後**在首次解鎖之前**游標即可使用，可以直接輸入鎖屏 PIN——觸控螢幕損壞時至關重要
- **零依賴**：純 Java、無第三方函式庫，APK 極小

## 運作原理

- **游標繪製**：無障礙 `TYPE_ACCESSIBILITY_OVERLAY` 懸浮層，不攔截任何觸控事件
- **姿態感知**：`TYPE_GAME_ROTATION_VECTOR`（陀螺儀 + 加速度計融合，無磁力計漂移；不支援時回退 `TYPE_ROTATION_VECTOR`）；相對校準中位的傾角經死區與增益換算為游標速度
- **輸入注入**：`AccessibilityService.dispatchGesture()` 實現點按、長按與連續拖曳（`StrokeDescription.continueStroke`），無需 root
- **音量鍵攔截**：無障礙按鍵過濾（`FLAG_REQUEST_FILTER_KEY_EVENTS`）
- **甩動偵測**：常駐陀螺儀監聽角速度，Z 軸正峰值 = 左甩（返回），X 軸負峰值 = 下甩（桌面）。預設閾值來自真實手勢錄製資料分析，遠高於正常操作水準；觸發後游標凍結 0.7 秒，0.9 秒不應期防止連觸

## 系統需求

- Android 8.0（API 26）及以上
- 旋轉向量感測器（幾乎所有手機都有；甩動手勢額外需要陀螺儀）
- 初次設定需要以下**任一**方式：
  - USB-C / OTG 外接滑鼠（最簡單，Android 原生支援、隨插即用）
  - 電腦 + ADB（需要螢幕損壞之前已開啟 USB 偵錯）

## 安裝

### 方式 A：外接滑鼠（推薦，無需電腦）

1. 用滑鼠安裝 APK（自行建置或從 Releases 下載）
2. 開啟 GyroMouse，點擊「開啟無障礙設定」，啟用 **GyroMouse 游標** 服務
3. 游標出現後即可拔掉滑鼠，改用傾斜 + 音量鍵操作

### 方式 B：ADB（無需任何外接硬體）

```bash
# 安裝
adb install app-debug.apk

# 不觸碰螢幕直接啟用無障礙服務
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### 強烈建議：ADB 強化命令（保活與自我復活）

以下一次性命令讓看門狗具備「服務被殺後自動重新啟用」的能力，並豁免系統省電查殺。應用程式更新後依然保持：

```bash
# 允許應用改寫無障礙設定（自我復活的關鍵）
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# 顯示常駐通知
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# 電池最佳化白名單 + 背景執行豁免
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### 深度客製化的 Android 系統

部分廠商系統內建激進的應用啟動管理，會無視上述設定殺掉背景服務。若你的系統有「應用啟動管理」/「自啟動管理」頁面，請把 GyroMouse 改為**手動管理**，並允許自啟動、關聯啟動與背景活動三項。

## 使用技巧

- 換姿勢握手機後，短按音量下鍵以新握持角度回中
- 甩動手勢誤觸發（或甩不出來）：在應用內調整「甩動觸發力度」，或直接關閉甩動手勢
- 文字輸入：用游標點擊螢幕鍵盤即可；長文推薦語音輸入
- 在電腦旁可用 [scrcpy](https://github.com/Genymobile/scrcpy) 鏡像控制手機，離開電腦時用 GyroMouse

## 從原始碼建置

標準 Android Gradle 專案，用 Android Studio 開啟即可，或命令列：

```bash
./gradlew assembleDebug
# APK 輸出：app/build/outputs/apk/debug/app-debug.apk
```

無第三方依賴；`compileSdk 36 / minSdk 26 / targetSdk 34`。

## 甩動手勢調參（進階）

甩動閾值因人而異。服務內建感測器錄製功能，可錄下你自己的手勢資料離線分析：

```bash
# 開始錄製（陀螺儀 + 線性加速度，約 400Hz，CSV 格式）
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ……做若干次你的手勢……
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# 取回資料（格式：timestamp_ns,type(G/A),x,y,z）
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

分析每次甩動的主導軸與峰值後，修改 `GyroMouseService.java` 中的 `FLICK_BACK_Z` / `FLICK_HOME_X`。錄製期間拖曳與甩動偵測自動暫停。

## 已知限制

- 無障礙服務的初次授權無法完全繞過——這是 Android 的安全設計；既沒開過 USB 偵錯又沒有 OTG 滑鼠的手機無法完成初次設定
- ADB 注入的音量鍵事件（`input keyevent`）會繞過無障礙按鍵過濾器，測試音量鍵必須按實體鍵
- 常駐喚醒鎖以「絕不被殺」優先，耗電高於一般應用；目標裝置通常插電使用
- 鎖屏 PIN 介面游標可用（Direct Boot），但部分廠商鎖屏可能限制手勢注入

## 授權

[MIT License](../LICENSE)
