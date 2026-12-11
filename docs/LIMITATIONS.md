# 알려진 제한 사항

## Android / One UI 제약

1. **권한은 런타임 요청 불가**: `WRITE_SECURE_SETTINGS`는 ADB(shell) 또는 Shizuku로만 부여할 수 있습니다. 앱 삭제 시 권한이 사라집니다.
2. **삼성 Auto Blocker(자동 차단, One UI 6+)**: 켜져 있으면 USB를 통한 명령이 차단되어 Method A가 실패할 수 있습니다. 끄고 진행하세요.
3. **설정 키의 의미는 비공개**: `restricted_device_performance`, `low_power_back_data_off`는 AOSP 공개 키가 아니며, 펌웨어/모델별로 의미나 사용 여부가 다를 수 있습니다.
   앱은 기록·검증만 보장합니다. "값 기록 성공"과 "하드웨어 동작 변경"은 별개이며 후자는 앱이 측정할 수 없습니다.
4. **시스템 덮어쓰기 가능성**: One UI 절전 모드를 켜고 끄거나 설정 앱의 절전 옵션을 바꾸면 시스템이 같은 키에 자체 값을 기록할 수 있습니다(실기기 검증 필요).
   앱은 상시 감시/강제 재적용을 하지 않습니다(요구사항: 백그라운드 폴링·Foreground Service 금지). 대신
   - 앱을 열면 실제 값을 다시 읽고, 열려 있는 동안 `ContentObserver`로 즉시 반영
   - 쓰기 직후 검증 불일치 시 실패로 표시
   - Auto Apply on Boot(opt-in)로 부팅 시 1회 재적용
5. **키 삭제 API 없음**: 원래 없던 키를 복원할 때 공개 API가 없어 SettingsProvider `DELETE_global` 호출 → `ContentResolver.delete` → `putString(null)` 순으로 시도합니다.
   마지막 방법은 행이 `null` 값으로 남을 수 있으나 `settings get`은 `null`을 반환합니다. 사용된 방법은 결과/로그에 표시됩니다.
6. **targetSdk 31+ 읽기 제한**: Android 12+는 AOSP에 정의된 `@hide` 키 읽기를 일반 앱에 막습니다. 두 키는 AOSP 키가 아니므로 해당되지 않을 것으로 예상하지만,
   삼성이 프레임워크에 키를 정의해 두었다면 `SecurityException`이 날 수 있습니다. 이 경우 UI에 "읽기 실패"로 표시됩니다(실기기 검증 필요).
7. **Shizuku `newProcess`**: Shizuku API 13에서 private이 되어 리플렉션으로 호출합니다. 향후 Shizuku가 제거하면 Method B가 실패하며, 이때 오류 메시지와 Method A 안내를 표시합니다.
   Shizuku가 shell/root가 아닌 권한으로 실행된 경우(예: Sui 일부 구성) `pm grant`가 거부될 수 있습니다.
8. **Method C 미구현**: 앱 내 무선 ADB는 구현 복잡도/보안 표면 때문에 제외했습니다. README 참고.
9. **BOOT_COMPLETED 지연**: 삼성 기기는 부팅 후 리시버 호출이 수십 초 늦을 수 있고, 사용자가 앱을 "사용하지 않는 앱 절전"에 두거나 강제 중지하면 리시버가 호출되지 않을 수 있습니다.
10. **One UI 버전 표시**: `Build.VERSION.SEM_PLATFORM_INT`(삼성 비공개 필드)를 리플렉션으로 읽습니다. 없으면 "알 수 없음".

## 실제 삼성 기기에서 추가 검증해야 하는 항목

아래 항목은 실기기가 없어 **검증하지 않았습니다**.

| # | 항목 | 확인 방법 |
|---|---|---|
| 1 | ADB로 최초 권한 부여 후 앱이 "권한 있음" 표시 | `adb shell pm grant ...` 후 앱에서 다시 확인 |
| 2 | 권한 없이 토글 시 오류 표시, 값 미변경 | 권한 부여 전 앱 실행 |
| 3 | 각 설정 독립 변경 | 토글 후 `adb shell settings get global <key>` |
| 4 | 프로파일 변경 (Original / Custom Power Saving / Custom) | 앱 + adb |
| 5 | 원래 설정 복원 | 변경 전 값 기록 → Restore Original → 비교 |
| 6 | 기존 값이 null인 경우 복원(키 삭제) | `adb shell settings delete global low_power_back_data_off` 후 앱으로 켜기 → 복원 → `get`이 `null` |
| 7 | 앱 종료/재실행 후 상태 유지 | 최근 앱에서 종료 후 재실행 |
| 8 | 재부팅 후 권한 및 값 유지, Auto Apply on Boot | 재부팅 → Advanced 화면 디버그 로그의 `Boot:` 줄 |
| 9 | Shizuku 종료 후 정상 동작 | Shizuku 부여 → Shizuku 중지 → 토글 |
| 10 | 외부 변경 시 UI 갱신 | 앱을 연 채 `adb shell settings put global restricted_device_performance 0,0` |
| 11 | 절전 모드 전환 시 시스템이 값을 덮어쓰는지 | 앱으로 적용 → 설정에서 절전 모드 켜기/끄기 → `settings get` |
| 12 | Quick Settings 타일 상태/전환, 권한 없을 때 이동 | 타일 추가 후 탭 |
| 13 | 실제 CPU 제한 효과 | 벤치마크 또는 `/sys/devices/system/cpu/cpu*/cpufreq/scaling_max_freq` 비교 (shell에서) |
| 14 | 계측 테스트 | `./gradlew connectedDebugAndroidTest` (권한 부여 후) |
