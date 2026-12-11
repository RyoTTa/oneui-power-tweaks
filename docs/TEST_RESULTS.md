# 테스트 결과

## 1. JVM 단위 테스트 (핵심 로직) — 통과 22 / 22

`SettingsRepository`, `SettingsBackupStore`, `ManagedSetting`은 Android 의존성이 없어 일반 JVM에서 실행됩니다.
가짜 `SettingsAccess`(권한 없음, SecurityException, 시스템 덮어쓰기 시뮬레이션 포함)로 검증했습니다.

실행 환경: Linux, OpenJDK 21, Kotlin 2.3.21, JUnit 4.13.2 (`app/src/test`를 순수 Kotlin/JVM 프로젝트로 컴파일)

| 테스트 | 결과 |
|---|---|
| SettingsBackupStoreTest.saveIfAbsent_doesNotOverwrite | PASSED |
| SettingsBackupStoreTest.nullValue_isStoredAsNotExisting | PASSED |
| SettingsBackupStoreTest.emptyString_isDifferentFromNull | PASSED |
| SettingsBackupStoreTest.incompleteBackup_isIgnored | PASSED |
| SettingsRepositoryTest.allowList_containsOnlyTheTwoKeys | PASSED |
| SettingsRepositoryTest.enable_writesValue_andVerifies | PASSED |
| SettingsRepositoryTest.settingsAreIndependent | PASSED |
| SettingsRepositoryTest.enable_backsUpOriginal_onlyOnce | PASSED |
| SettingsRepositoryTest.restore_restoresOriginalValue | PASSED |
| SettingsRepositoryTest.restore_deletesSetting_whenItDidNotExist | PASSED |
| SettingsRepositoryTest.repeatedEnableRestoreCycles_keepFirstBackup | PASSED |
| SettingsRepositoryTest.restore_withoutBackup_doesNothing | PASSED |
| SettingsRepositoryTest.restore_whenOriginalEqualsEnabled_reportsIt | PASSED |
| SettingsRepositoryTest.noPermission_failsWithoutWriting_orBackingUp | PASSED |
| SettingsRepositoryTest.securityException_isReported | PASSED |
| SettingsRepositoryTest.verifyMismatch_whenSystemOverridesValue | PASSED |
| SettingsRepositoryTest.profile_partialFailure_isVisiblePerSetting | PASSED |
| SettingsRepositoryTest.detectProfile_followsActualValues | PASSED |
| SettingsRepositoryTest.detectProfile_externalChange_isNotOriginal | PASSED |
| SettingsRepositoryTest.customProfile_appliesTargets | PASSED |
| SettingsRepositoryTest.readFailure_isShownInSnapshot | PASSED |
| SettingsRepositoryTest.forgetBackup_clearsIt | PASSED |

## 2. Android 빌드 (`./gradlew assembleDebug`, `testDebugUnitTest`)

실행 환경: Windows PC, Android Studio SDK, AGP 9.5.3 / Gradle 9.6.0

| 항목 | 결과 |
|---|---|
| `assembleDebug` | 성공. `app-debug.apk` 29,559,822 bytes |
| `testDebugUnitTest` | 22 / 22 통과 |
| `lintDebug` | 오류 0, 경고 10 (주로 라이브러리/Gradle 신규 버전 안내) |
| APK 권한 확인 | INTERNET 권한 없음 |

첫 lint에서 오류 1건(`MainScreen.kt`의 Compose 내부 `context.getString` 사용)이 나와 `stringResource`로 수정 후 빌드, 테스트, lint를 다시 실행해 통과했습니다.

## 3. 계측 테스트 / 실기기 검증

실제 삼성 기기에서 실행하지 않았습니다. 검증하지 않은 항목은 [LIMITATIONS.md](LIMITATIONS.md)의 "추가 검증 항목"을 참고하세요.
