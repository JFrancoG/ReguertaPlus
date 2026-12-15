# Tasks - HU-058 (Weekly order history)

## 1. Preparation
- [x] Create implementation branch.
- [x] Create GitHub issue.
- [x] Add local spec/plan/tasks.

## 2. Android implementation
- [x] Add order-history repository methods and implementations.
- [x] Add `MyOrdersHistoryViewModel`.
- [x] Add weekly selector and order-summary Compose components.
- [x] Connect `MY_ORDERS` route.

## 3. iOS implementation
- [x] Extend `OrdersRepository`.
- [x] Add `MyOrdersHistoryRouteViewModel`.
- [x] Add weekly selector and order-summary SwiftUI components.
- [x] Connect `.myOrders` route.

## 4. Backend / Firestore
- [x] Confirm no Functions changes are required.
- [x] Document any index/rules follow-up if discovered.

## 5. Testing
- [x] Add Android unit tests.
- [x] Add iOS unit tests.
- [x] Run Android unit tests and lint.
- [x] Run iOS xcodebuild tests.
- [x] Check connected Android test availability.
- [x] Keep the selected week visible below **Mi pedido de la semana** and match the empty and failed-read cards on both apps. [Personal history review](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#personal-order-history-notices--avisos-de-mi-pedido-semanal).
- [x] Share the week picker and keep the selected range legible at enlarged text sizes. [Picker review](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#shared-order-history-week-selector).
- [x] Verify that retry restores navigation after a failed first read and preserves the selected week after a failed order read. [Retry evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#weekly-order-history-retry).

## 6. Documentation
- [x] Update issue mirror with implementation notes and validation evidence.
- [x] Update HU-058 specs for no-swipe navigation and revised year/week labels.
- [x] Complete DoD checklist in spec.md.

## 7. Closure
- [ ] Prepare PR with issue link and validation evidence.

## Validation evidence
- Android: `./gradlew app:testDebugUnitTest` passed.
- Android: `./gradlew app:lintDebug` passed.
- Android connected tests: attempted after starting `Small_Phone_API_35`, but Gradle reported `No connected devices`; `adb devices` remained empty.
- iOS: full `xcodebuild ... test` was attempted on `iPhone 17`, but the local simulator hung while launching `ReguertaUITests.xctrunner`; unit tests with `-only-testing:ReguertaTests` passed.
