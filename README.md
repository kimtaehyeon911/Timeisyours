# Time's — Android (MVP v0.1.0)

도파민 디톡스 · 시간 자산 관리 앱 "Time's"의 Android 클라이언트.
디자인 정본: 프로토타입 HTML / 스펙: PRD v1.4 + 팀 스펙 문서. **Time is Yours.**

## 빌드 방법 (Windows + Android Studio)

1. Android Studio에서 `File > Open` → 이 폴더 선택
2. JDK 17+ (Android Studio 내장 JBR이면 됨), SDK 36 자동 설치 유도됨
3. Gradle Sync 후 `app` 실행 (실기기 권장 — 차단 기능은 에뮬레이터에서도 동작하나 실기기가 정확)
4. 서명: 디버그 서명 자동. 릴리스 키는 Phase 6에서 생성.

빌드 검증: Gradle 8.14.3 / AGP 8.11.1 / Kotlin 2.1.21 / compileSdk 36 / minSdk 26 — `assembleDebug` 통과 확인됨(2026-07-16).

## 데모 시나리오 (평가단·시연용)

1. 온보딩(이름·목표·권한 3종) → 홈
2. 홈 하단 **데모 컨트롤(DEBUG 빌드에만 노출)** → `10초 세션`: 집중 10초 → 잠금화면에서 알림이 집중(오렌지)→휴식(초록)으로 **자동 전환** + 영수증 +25분 입금
3. 차단 축: 앱 선택(예: YouTube, Instagram) → 스위치 ON → 홈 버튼 → 차단 앱 실행 → **1~2초 내 차단 화면** → 시간 은행에서 차감 내역 확인

## 아키텍처 요약

- **UI**: Jetpack Compose (Material3 위 커스텀 다크 토큰 — 라이트 모드 없음, 95% 뉴트럴 + 5% 오렌지 #F37022)
- **타이머**: `FocusTimerService` — FGS(specialUse) + Chronometer 카운트다운 알림, 집중🔥→휴식🌿 무터치 전환, monotonic 시간 기준, 프로세스 킬 복구(완료 세션 입금 보전)
- **차단**: `BlockMonitorService` — UsageStats 1초 폴링 + `TYPE_APPLICATION_OVERLAY` 차단 화면 + 일 단위 사용시간 자동 차감(멱등 upsert). AccessibilityService·QUERY_ALL_PACKAGES **미사용**(Play 정책 결정 D1/D2)
- **데이터**: `domain`의 Repository 인터페이스 ← Room/DataStore 로컬 구현만 바인딩. 원장 append-only, 잔액(0 floor)·streak 파생

## ⚠️ 백엔드 (절대 규칙)

Supabase는 iOS와 공유 자산. **이 리포에서 서버 연결 금지.**
`data/remote/SupabaseStubs.kt`가 계약 문서+스텁이며, 상훈(iOS)과의 합동 세션에서만 채운다.
URL·키 하드코딩·커밋 금지.

## 다음 빌드 (로드맵)

온보딩 19단계 전체 이식 → 시간 적금 → 쉼표(피드·업로드·검수) → Time Plus/Paywall → Billing 8 상품 연동 → Data Safety·선언 제출(Phase 6). 진행 트래커: 프로젝트 지식 `claude/android-decisions.md`.
