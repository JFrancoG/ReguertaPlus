# Tasks - HU-008 (View received orders)

## 1. Preparation
- [x] Review linked RFs and acceptance criteria for this story.
- [x] Identify impacted components/layers in Android, iOS, and backend.
- [x] Define test scenarios (happy path and edge cases).

## 2. Android implementation
- [x] Implement UI/ViewModel/domain layer changes.
- [x] Integrate required read/write data flows.
- [x] Validate loading, error, and success states.

## 3. iOS implementation
- [x] Implement equivalent SwiftUI/ViewModel/domain layer changes.
- [x] Integrate required read/write data flows.
- [x] Validate loading, error, and success states.

## 4. Backend / Firestore
- [x] Adjust schema/queries/rules/functions where applicable. (No backend write changes required; HU-008 reads producer-scoped `orderlines` data model already produced by order checkout flow.)
- [x] Verify compatibility with existing data and incremental strategy.
- [x] Confirm role-based access and security behavior.

## 5. Testing
- [x] Execute unit tests for impacted areas.
- [x] Execute required integration tests.
- [x] Perform full manual acceptance validation.
- [x] Verify the saved Ecocesta pickup choice and paid amounts. [Pickup review](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#paid-ecocesta-pickup-choice).
- [x] Verify the preparation empty notice, date range and same-week retry on iOS and Android. [Preparation notice evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#empty-and-error-notices-in-orders-to-prepare).
- [x] Verify that the preparation-window notice uses the Android theme colors and remains visible when switching tabs. [Preparation window evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#preparation-window-notice-on-android).

## 6. Documentation
- [x] Update technical notes in the linked issue.
- [x] Record implementation decisions made during development.
- [x] Document Android/iOS parity status or temporary gap.

## 7. Closure
- [x] Create/update linked issue and connect PR.
- [x] Complete DoD checklist in spec.md.
- [x] Attach test evidence and functional validation output.
