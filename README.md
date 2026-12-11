# Galaxy Power Manager

Samsung Galaxy(One UI) 기기의 전력/성능 관련 `Settings.Global` 값을 PC 없이 앱에서 직접 변경하는 Android 앱입니다.
최초 1회 권한 부여 후에는 PC, ADB, Shizuku, Root 없이 동작합니다.

이 앱이 대신 실행하는 ADB 명령:

```bash
adb shell settings put global restricted_device_performance 1,1
adb shell settings put global low_power_back_data_off 0
```

> [!IMPORTANT]
> 이 키들은 삼성 내부 설정입니다. 앱은 **값을 기록하고 다시 읽어 검증**할 뿐이며, 해당 값이 실제로 CPU 클럭이나
> 데이터 동작을 바꾸는지는 펌웨어에 따라 다릅니다. UI에서도 "검증 완료 = Settings.Global 값 일치"로만 표시합니다.

## 기능

| 기능 | Settings Key (global) | 켜짐 값 | 꺼짐 |
|---|---|---|---|
| CPU Performance Restriction | `restricted_device_performance` | `1,1` | 최초 백업 값으로 복원 |
| Background Data Retention | `low_power_back_data_off` | `0` | 최초 백업 값으로 복원 |

- **개별 토글**: 두 설정을 독립적으로 켜고 끕니다. 토글 상태는 SharedPreferences가 아닌 실제 `Settings.Global` 값으로 표시합니다.
- **검증**: 쓰기 후 즉시 다시 읽어 기대값과 비교합니다. 불일치 시 "시스템이 값을 덮어쓰고 있을 수 있음"으로 실패 표시합니다.
- **외부 변경 감지**: 앱이 열려 있는 동안 `ContentObserver`로 adb/시스템이 바꾼 값을 즉시 반영합니다 (폴링 없음).
- **백업/복원**: 이 앱이 처음 값을 바꾸기 직전 값을 1회만 저장하고, 이후 절대 덮어쓰지 않습니다.
  원래 키가 없었다면(`null`) 복원 시 키를 삭제합니다. 기본값을 추정하거나 하드코딩하지 않습니다.
- **프로파일**: Original / Custom Power Saving / Custom. 현재 프로파일은 실제 값으로 판별합니다.
  일부 설정만 실패하면 설정별 성공/실패를 표시합니다.
- **Restore All**, **개별 복원**(Advanced 화면).
- **Auto Apply on Boot** (기본 꺼짐): 켜면 부팅 시 마지막 프로파일을 1회 적용. 꺼져 있어도 부팅 시 권한/값 유지 여부를 로컬 디버그 로그에 기록합니다.
- **Quick Settings 타일**: Original ↔ Custom Power Saving 전환. 실제 값으로 상태 표시, 권한이 없으면 권한 화면으로 이동. Android 13+에서는 앱에서 "타일 추가" 버튼 제공.
- **Advanced 화면**: Raw key/value, 원래 값, 현재 값, 새로고침, 개별 복원, 백업 삭제(원래 값일 때만), Android/One UI 버전, 모델, 디버그 로그.
- 한국어/영어, 라이트/다크/시스템 테마, Android 12+ 동적 색상.

## 권한 설정 가이드

`WRITE_SECURE_SETTINGS`는 signature|privileged|development 보호 수준이라 런타임 요청이 불가능합니다. 다음 중 한 가지로 1회 부여합니다.
앱을 삭제하면 권한도 사라집니다 (업데이트 설치는 유지).

### Method A: PC ADB

1. 설정 > 휴대전화 정보 > 소프트웨어 정보 > 빌드번호 7회 탭 → 개발자 옵션 활성화
2. 개발자 옵션 > USB 디버깅 켜기
3. PC에 [platform-tools](https://developer.android.com/tools/releases/platform-tools) 설치 후 연결, 휴대전화의 허용 창 승인
4. 실행:

```bash
adb shell pm grant com.galaxy.powermanager android.permission.WRITE_SECURE_SETTINGS
```

5. 앱의 권한 화면에서 **다시 확인**. (앱 내 "명령어 복사" 버튼 제공)

### Method B: Shizuku (PC 없이)

1. [Shizuku](https://shizuku.rikka.app/) 설치 → "무선 디버깅으로 시작" (최초 1회 페어링, Android 11+)
2. 앱 권한 화면 → **Shizuku 접근 허용** → **Shizuku로 권한 부여**
3. 앱은 Shizuku로 `pm grant com.galaxy.powermanager android.permission.WRITE_SECURE_SETTINGS` **고정 명령 하나만** 실행합니다.
4. 성공 후 Shizuku를 종료/삭제해도 앱은 계속 동작합니다.

Shizuku 설치/실행/버전(v11+)/권한/영구 거부 상태를 각각 감지해 다음 행동을 안내합니다.

### Method C: 앱 내 Wireless ADB — 구현하지 않음

앱이 직접 무선 디버깅으로 권한을 받으려면 ADB 페어링(SPAKE2), TLS, ADB 프로토콜을 앱에 내장해야 합니다(보통 BoringSSL 네이티브 라이브러리 필요).
APK 크기, 보안 표면, 유지보수 부담이 크고, Shizuku가 이미 같은 일을 휴대전화에서 해 주므로 Method B로 대체했습니다.
필요하면 별도 모듈(예: libadb-android 기반)로 분리해 추가할 수 있습니다.

## 빌드

요구 사항: JDK 17+, Android SDK Platform 37, Build-Tools 36+ (Android Studio 최신 버전이면 충족)

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # JVM 단위 테스트
./gradlew connectedDebugAndroidTest   # 기기 연결 시 계측 테스트
```

| 항목 | 값 |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| AGP / Gradle | 9.5.3 / 9.6.0 (AGP 내장 Kotlin, Compose Compiler 2.3.21) |
| minSdk / targetSdk / compileSdk | 30 / 37 / 37 |
| 외부 라이브러리 | AndroidX(core, activity, lifecycle, compose), Shizuku API 13.1.5 |

## 구조

```text
app/src/main/java/com/galaxy/powermanager/
├── MainActivity.kt              화면 전환(Main/Permission/Advanced), onResume 시 재확인
├── data/
│   ├── PowerProfile.kt          ManagedSetting(허용 키 목록), PowerProfile
│   ├── SettingsRepository.kt    쓰기/검증/백업/복원/프로파일 로직 (Android 의존성 없음 → JVM 테스트)
│   ├── SettingsBackupStore.kt   최초 값 백업 (덮어쓰기 금지)
│   ├── GlobalSettingsAccess.kt  Settings.Global 읽기/쓰기/삭제 (허용 키만)
│   ├── AndroidStores.kt         SharedPreferences 저장소, AppPreferences, AppGraph
│   └── DebugLog.kt              로컬 디버그 로그 (최대 300줄)
├── permission/
│   ├── PermissionManager.kt     권한 확인, ADB 명령, DeviceInfo(One UI 버전)
│   └── ShizukuManager.kt        Shizuku 상태/권한 요청/고정 pm grant 실행
├── receiver/BootReceiver.kt
├── service/PowerTileService.kt
└── ui/ (MainScreen, PermissionScreen, AdvancedScreen, MainViewModel, AppScaffold, Components, theme/)
```

## 성능/보안 설계

- Root 미사용, Foreground Service/WakeLock/주기적 폴링/AlarmManager 없음
- 인터넷 권한 없음(광고·분석·서버 통신·데이터 수집 없음). Shizuku 웹사이트 열기 버튼은 브라우저로 넘길 뿐입니다.
- 임의 Shell 명령 실행 기능 없음. Shell을 쓰는 곳은 Shizuku를 통한 고정 `pm grant` 하나뿐이며, 설정 변경은 모두 `Settings.Global` API를 사용합니다.
- 쓰기 가능한 키는 `ManagedSetting` 허용 목록 두 개로 제한(`GlobalSettingsAccess`, `SettingsRepository` 이중 확인).
- 백업 데이터는 클라우드 백업/기기 이전에서 제외(`allowBackup=false`, data extraction rules).
- `SecurityException`, 쓰기 거부, 검증 불일치, 읽기 실패를 구분해 사용자에게 표시.

## Camsung 참고 및 라이선스

[ericswpark/camsung](https://github.com/ericswpark/camsung) (GPL-3.0)을 분석했습니다. Camsung은 `Settings.System` +
`WRITE_SETTINGS`(사용자가 설정 화면에서 허용 가능한 권한) 방식이고, 이 앱은 `Settings.Global` + `WRITE_SECURE_SETTINGS`가 필요해 권한 모델이 다릅니다.
참고한 것은 설계 아이디어(설정 헬퍼 분리, 시스템 값을 기준으로 UI 갱신, 부팅 리시버의 opt-in 적용, 권한 없을 때 안내)뿐이며
**Camsung의 소스 코드는 복사하지 않았습니다**. 따라서 GPL-3.0 의무는 발생하지 않는 것으로 판단했습니다.
아이콘 path 데이터는 Material Symbols(Apache-2.0)를 사용했습니다.

이 프로젝트는 [MIT License](LICENSE)로 배포합니다.

## 관련 문서

- [docs/TEST_RESULTS.md](docs/TEST_RESULTS.md) — 테스트 결과
- [docs/LIMITATIONS.md](docs/LIMITATIONS.md) — 알려진 제한 사항, 실기기 추가 검증 항목
