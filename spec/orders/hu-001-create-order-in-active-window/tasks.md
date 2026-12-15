# Tasks - HU-001 (Create order in active window)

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
- [ ] Adjust schema/queries/rules/functions where applicable.
- [ ] Verify compatibility with existing data and incremental strategy.
- [ ] Confirm role-based access and security behavior.

## 5. Testing
- [ ] Execute unit tests for impacted areas.
- [ ] Execute required integration tests.
- [ ] Perform full manual acceptance validation.
- [x] Verify catalog description placement and shared sales-format text on iOS and Android. [Catalog evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#description-and-sales-format-in-the-weekly-catalog).
- [x] Verify floating catalog search, final-card accessibility and unmatched search on iOS and Android. [Catalog search evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#floating-search-in-the-weekly-catalog).
- [x] Verify compact Android catalog cards, producer heading alignment and stock colors. [Compact catalog evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#compact-catalog-cards-and-stock-colors-on-android).
- [x] Verify the disabled catalog Add control and unchanged cart eligibility on iOS and Android. [Disabled Add evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#disabled-add-action-in-the-weekly-catalog).

## 6. Documentation
- [ ] Update technical notes in the linked issue.
- [ ] Record implementation decisions made during development.
- [ ] Document Android/iOS parity status or temporary gap.

## 7. Closure
- [ ] Create/update linked issue and connect PR.
- [ ] Complete DoD checklist in spec.md.
- [ ] Attach test evidence and functional validation output.
