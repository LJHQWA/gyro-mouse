# GyroMouse — ジャイロスコープ仮想マウス

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | **日本語** | [한국어](README.ko.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Español](README.es.md) | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**タッチスクリーンが壊れた Android 端末をよみがえらせる。**

GyroMouse は、画面に一切触れずに Android 端末を完全に操作できるアクセシビリティアプリです。**端末を傾けて**ポインターを動かし、**音量キー**でタップやドラッグ、**端末をフリック**して「戻る」「ホーム」を実行します。タッチが効かなくても表示が生きている Android 8.0 以降の端末で、外付けマウスか ADB で初期設定さえできれば動作します。

## 機能

| 操作 | ジェスチャー |
|------|------|
| ポインター移動 | 端末を傾ける（傾けた方向へ転がる。傾きが大きいほど速い） |
| タップ | 音量アップ短押し |
| ロングタップ | 音量アップ長押し（0.45 秒以上） |
| ドラッグ / スワイプ | **音量ダウンを押しながら傾ける**（離す = 指を上げる） |
| 中心リセット | 音量ダウン短押し（現在の持ち方が基準になり、ポインターは画面中央へ） |
| 戻る | 端末を左にフリック |
| ホーム | 端末を下にフリック |

その他の特長：

- **機種非依存**：ポインターのサイズと速度は画面密度（dp）換算で、どの解像度でも同じ操作感。横向きにも対応
- **アプリ内設定**：ポインター感度（30–300%）、フリックの有効/無効、フリックの強さ（50–200%）— 即時反映
- **多言語**：17 言語対応、未対応言語は英語にフォールバック
- **強力な常駐化**：常駐通知 + ウェイクロック + ウォッチドッグ（サービスが強制終了されても自動で再有効化）+ 起動時自動開始
- **Direct Boot 対応**：再起動後、**初回ロック解除の前から**ポインターが使えるため、PIN 入力が可能
- **依存ゼロ**：純 Java、サードパーティライブラリなし、極小 APK

## 動作原理

- **ポインター描画**：タッチイベントを奪わないアクセシビリティ `TYPE_ACCESSIBILITY_OVERLAY` オーバーレイ
- **姿勢検出**：`TYPE_GAME_ROTATION_VECTOR`（ジャイロ + 加速度センサー融合。非対応時は `TYPE_ROTATION_VECTOR` にフォールバック）。校正した基準姿勢からの傾きを、デッドゾーンとゲインを介して速度に変換
- **入力注入**：`AccessibilityService.dispatchGesture()` によるタップ・長押し・連続ドラッグ（`StrokeDescription.continueStroke`）。root 不要
- **音量キー捕捉**：アクセシビリティのキーイベントフィルタリング（`FLAG_REQUEST_FILTER_KEY_EVENTS`）
- **フリック検出**：常駐ジャイロリスナーが角速度を監視。Z 軸の正のピーク = 左フリック（戻る）、X 軸の負のピーク = 下フリック（ホーム）。既定のしきい値は実際のジェスチャー記録データに基づき、通常操作より十分高い水準。発火後 0.7 秒ポインターを固定し、0.9 秒の不応期で二重発火を防止

## 動作要件

- Android 8.0（API 26）以降
- 回転ベクトルセンサー（ほぼ全端末に搭載。フリックには加えてジャイロスコープが必要）
- 初期設定に以下の**いずれか**：
  - USB-C / OTG マウス（最も簡単。Android 標準対応でプラグアンドプレイ）
  - PC + ADB（画面が壊れる前に USB デバッグが有効だったこと）

## インストール

### 方法 A：外付けマウス（PC 不要、推奨）

1. マウスで APK をインストール（自分でビルド、または Releases から）
2. GyroMouse を開き「ユーザー補助設定を開く」から **GyroMouse ポインター** を有効化
3. ポインターが表示されたらマウスを外し、傾き + 音量キーで操作

### 方法 B：ADB（追加ハードウェア不要）

```bash
# インストール
adb install app-debug.apk

# 画面に触れずにサービスを有効化
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### 強く推奨：ADB 強化コマンド（常駐と自己復活）

以下の一度きりのコマンドで、ウォッチドッグが強制終了後にサービスを自動再有効化できるようになり、省電力による強制終了も免除されます。アプリ更新後も維持されます：

```bash
# アプリにユーザー補助設定の書き換えを許可（自己復活の要）
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# 常駐通知の表示
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# バッテリー最適化の除外 + バックグラウンド実行の許可
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### 大幅にカスタマイズされた Android

一部メーカーの積極的なアプリ起動管理は、上記の設定を無視してバックグラウンドサービスを終了させます。「アプリ起動管理」「自動起動管理」画面がある場合は、GyroMouse を**手動管理**に切り替え、自動起動・関連起動・バックグラウンド動作をすべて許可してください。

## 使いこなし

- 持ち方を変えたら音量ダウン短押しで新しい持ち方を基準に再センタリング
- フリックの誤発火（または発火しない）：アプリ内の「フリックの強さ」を調整するか、フリック自体をオフに
- 文字入力：ポインターでスクリーンキーボードをタップ。長文は音声入力が便利
- 机では [scrcpy](https://github.com/Genymobile/scrcpy) で PC からミラーリング操作、離れたら GyroMouse

## ソースからビルド

標準的な Android Gradle プロジェクトです。Android Studio で開くか：

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

サードパーティ依存なし。`compileSdk 36 / minSdk 26 / targetSdk 34`。

## フリックの調整（上級）

しきい値には個人差があります。サービスは生センサーデータの記録に対応しています：

```bash
# 記録開始（ジャイロ + 線形加速度、約 400Hz、CSV）
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... ジェスチャーを数回実行 ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# データ取得（形式：timestamp_ns,type(G/A),x,y,z）
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

各フリックの主軸とピーク値を分析し、`GyroMouseService.java` の `FLICK_BACK_Z` / `FLICK_HOME_X` を調整してください。記録中はドラッグとフリック検出が停止します。

## 既知の制限

- ユーザー補助の初回承認は完全には回避できません（Android のセキュリティ設計）。USB デバッグも OTG マウスもない端末では初期設定ができません
- ADB で注入した音量キーイベント（`input keyevent`）はキーフィルタを通らないため、音量キーのテストは物理ボタンで
- 常時ウェイクロックは「絶対に殺されない」ことを電池寿命より優先します。対象端末は通常、電源接続のまま使われる想定です
- ロック画面の PIN パッドでもポインターは動作しますが（Direct Boot）、一部メーカーのロック画面はジェスチャー注入を制限する場合があります

## ライセンス

[MIT License](../LICENSE)
