# Tasks - HU-007 (Manage own product catalog)

## 1. Preparation
- [x] Review linked RFs and acceptance criteria for this story.
- [x] Identify impacted components/layers in Android and iOS app shell / Firestore access.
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
- [x] Adjust Firestore access paths and repository mapping where applicable.
- [x] Verify compatibility with existing data and incremental strategy.
- [x] Confirm role-based UI access behavior in app shell.

## 5. Testing
- [x] Execute unit tests for impacted areas.
- [x] Execute required platform validation commands.
- [ ] Perform full manual acceptance validation.
- [x] Validate the shared price, administrative scheduling and saved order snapshots. [Price review](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#agreed-ecocesta-price).

## 6. Documentation
- [x] Update technical notes in the linked issue/spec.
- [x] Record implementation decisions made during development.
- [x] Document Android/iOS parity status or temporary gap.

## 7. Closure
- [ ] Create/update linked issue and connect PR.
- [x] Complete DoD checklist in spec.md.
- [ ] Attach test evidence and functional validation output.
