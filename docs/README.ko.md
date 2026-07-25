# GyroMouse — 자이로스코프 가상 마우스

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | **한국어** | [Deutsch](README.de.md) | [Français](README.fr.md) | [Español](README.es.md) | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**터치스크린이 고장난 Android 기기를 되살립니다.**

GyroMouse는 화면을 전혀 만지지 않고 Android 기기를 완전히 조작할 수 있게 해 주는 접근성 앱입니다. **기기를 기울여** 포인터를 움직이고, **볼륨 키**로 탭과 드래그를 하고, **기기를 플릭**해 뒤로 가기와 홈을 실행합니다. 터치는 안 되지만 화면 표시가 정상인 Android 8.0 이상 기기라면, 외장 마우스나 ADB로 초기 설정만 가능하면 어디서나 동작합니다.

## 기능

| 동작 | 제스처 |
|------|------|
| 포인터 이동 | 기기 기울이기 (기울인 쪽으로 굴러감, 많이 기울일수록 빠름) |
| 탭 | 볼륨 업 짧게 |
| 길게 누르기 | 볼륨 업 길게 (0.45초 이상) |
| 드래그 / 스와이프 | **볼륨 다운을 누른 채 기울이기** (떼면 = 손가락 떼기) |
| 중심 재설정 | 볼륨 다운 짧게 (현재 잡은 자세가 기준, 포인터는 화면 중앙으로) |
| 뒤로 | 기기를 왼쪽으로 플릭 |
| 홈 | 기기를 아래로 플릭 |

추가 특징:

- **기기 독립적**: 포인터 크기와 속도가 화면 밀도(dp) 기준으로 계산되어 어떤 해상도에서도 동일한 감각. 가로/세로 모두 지원
- **앱 내 설정**: 포인터 감도(30–300%), 플릭 제스처 켜기/끄기, 플릭 감지 강도(50–200%) — 즉시 적용
- **다국어**: 17개 언어, 미지원 언어는 영어로 대체
- **강력한 상시 실행**: 상시 알림 + 웨이크락 + 워치독(서비스가 종료되면 자동 재활성화) + 부팅 시 자동 시작
- **Direct Boot 지원**: 재부팅 후 **첫 잠금 해제 전부터** 포인터 사용 가능 — PIN 입력에 필수
- **의존성 제로**: 순수 Java, 서드파티 라이브러리 없음, 초소형 APK

## 동작 원리

- **포인터 표시**: 터치 이벤트를 가로채지 않는 접근성 `TYPE_ACCESSIBILITY_OVERLAY` 오버레이
- **자세 감지**: `TYPE_GAME_ROTATION_VECTOR` (자이로 + 가속도계 융합, 지자기 드리프트 없음; 미지원 시 `TYPE_ROTATION_VECTOR`로 대체). 보정된 기준 자세 대비 기울기를 데드존과 게인을 거쳐 속도로 변환
- **입력 주입**: `AccessibilityService.dispatchGesture()`로 탭·길게 누르기·연속 드래그(`StrokeDescription.continueStroke`) 구현. 루팅 불필요
- **볼륨 키 가로채기**: 접근성 키 이벤트 필터링 (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **플릭 감지**: 상시 자이로 리스너가 각속도를 감시. Z축 양의 피크 = 왼쪽 플릭(뒤로), X축 음의 피크 = 아래 플릭(홈). 기본 임계값은 실제 제스처 기록 데이터에서 도출되었으며 일반 사용 수준보다 훨씬 높음. 발동 후 0.7초간 포인터 고정, 0.9초 불응기로 중복 발동 방지

## 요구 사항

- Android 8.0 (API 26) 이상
- 회전 벡터 센서 (거의 모든 기기에 있음; 플릭에는 자이로스코프 추가 필요)
- 초기 설정에 다음 중 **하나** 필요:
  - USB-C / OTG 마우스 (가장 간단 — Android 기본 지원, 꽂으면 바로 사용)
  - ADB가 가능한 컴퓨터 (화면이 깨지기 전에 USB 디버깅이 켜져 있었어야 함)

## 설치

### 방법 A: 외장 마우스 (컴퓨터 불필요, 권장)

1. 마우스로 APK 설치 (직접 빌드하거나 Releases에서 다운로드)
2. GyroMouse를 열고 "접근성 설정 열기"에서 **GyroMouse 포인터** 서비스 활성화
3. 포인터가 나타나면 마우스를 뽑고 기울이기 + 볼륨 키로 조작

### 방법 B: ADB (추가 하드웨어 불필요)

```bash
# 설치
adb install app-debug.apk

# 화면을 만지지 않고 접근성 서비스 활성화
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### 적극 권장: ADB 강화 명령 (상시 실행과 자가 복구)

아래 일회성 명령으로 워치독이 강제 종료 후 서비스를 자동 재활성화할 수 있게 되고, 절전 기능의 종료 대상에서 제외됩니다. 앱 업데이트 후에도 유지됩니다:

```bash
# 앱이 접근성 설정을 다시 쓸 수 있도록 허용 (자가 복구의 핵심)
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# 상시 알림 표시
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# 배터리 최적화 화이트리스트 + 백그라운드 실행 예외
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### 대폭 커스터마이즈된 Android 시스템

일부 제조사의 공격적인 앱 실행 관리자는 위 설정과 무관하게 백그라운드 서비스를 종료시킵니다. 시스템에 "앱 실행 관리" / "자동 실행 관리" 화면이 있다면 GyroMouse를 **수동 관리**로 전환하고 자동 실행·연계 실행·백그라운드 활동을 모두 허용하세요.

## 팁

- 잡는 자세를 바꾼 뒤에는 볼륨 다운을 짧게 눌러 새 자세로 재설정
- 플릭이 오작동하거나 잘 안 되면: 앱에서 "플릭 감지 강도"를 조정하거나 플릭을 끄세요
- 문자 입력: 포인터로 화면 키보드를 클릭. 긴 글은 음성 입력 추천
- 책상에서는 [scrcpy](https://github.com/Genymobile/scrcpy)로 컴퓨터에서 미러링 조작, 이동 중엔 GyroMouse

## 소스에서 빌드

표준 Android Gradle 프로젝트입니다. Android Studio로 열거나:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

서드파티 의존성 없음. `compileSdk 36 / minSdk 26 / targetSdk 34`.

## 플릭 제스처 튜닝 (고급)

임계값은 사람마다 다릅니다. 서비스에 원시 센서 데이터 기록 기능이 내장되어 있습니다:

```bash
# 기록 시작 (자이로 + 선형 가속도, 약 400Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... 제스처를 여러 번 수행 ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# 데이터 가져오기 (형식: timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

각 플릭의 주축과 피크 값을 분석한 뒤 `GyroMouseService.java`의 `FLICK_BACK_Z` / `FLICK_HOME_X`를 조정하세요. 기록 중에는 드래그와 플릭 감지가 일시 중지됩니다.

## 알려진 제한

- 접근성 서비스의 최초 승인은 완전히 우회할 수 없습니다 — Android의 보안 설계입니다. USB 디버깅도 OTG 마우스도 없는 기기는 초기 설정이 불가능합니다
- ADB로 주입한 볼륨 키 이벤트(`input keyevent`)는 접근성 키 필터를 우회하므로, 볼륨 키 테스트는 실제 버튼으로 해야 합니다
- 상시 웨이크락은 배터리보다 "절대 종료되지 않음"을 우선합니다. 대상 기기는 보통 충전기에 연결된 채 사용됩니다
- 잠금 화면 PIN 패드에서도 포인터가 동작하지만(Direct Boot), 일부 제조사 잠금 화면은 제스처 주입을 제한할 수 있습니다

## 라이선스

[MIT License](../LICENSE)
