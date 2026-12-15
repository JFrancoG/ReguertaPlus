# Plan - HU-008 (View received orders)

## 1. Technical approach

Implement this story incrementally, following Clean Architecture and reusing existing models/layers to reduce risk and regressions.

## 2. Layer impact
- UI: Screen, state, and user action updates required by HU-008.
- Domain: Business rules and validations tied to linked RFs.
- Data: Repository/DTO/mapper/query changes as needed.
- Backend: Firestore/rules/functions/job updates if applicable.
- Docs: Spec/tasks and issue evidence updates.

## 3. Platform-specific changes
### Android
- Implement flow and validations in ViewModel + data layer.
- Ensure UI states match weekly rules and permissions.

### iOS
- Implement equivalent flow and validations in ViewModel + data layer.
- Verify functional equivalence against Android.

### Functions/Backend
- Implement/adjust data rules and automations only if required by this HU.
- Keep compatibility with the proposed MVP Firestore structure.
- Persist `consumerDisplayName` snapshot on both `orders` and `orderlines`; for producer UI, treat `orderlines` filtered by `vendorId` as the primary read model and derive both tabs from that dataset.
- Freeze `consumerDisplayName` as historical snapshot data: write it from `users.displayName` at order creation time, copy it from parent order to each order line, and do not backfill old docs on later profile-name edits.

## 4. Test strategy
- Unit tests for impacted business rules.
- Integration tests for relevant repository/data paths.
- End-to-end manual validation of acceptance criteria.
- Check the closed-window notice on Android against the iOS reference in light and dark appearance, including enlarged text and switching tabs. [Preparation window evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#preparation-window-notice-on-android).
- Verify the empty notice and localized dates in both tabs. Check the failed read and same-week retry in both apps at standard and enlarged text sizes. [Preparation notice evidence](../../shifts/hu-084-stable-shift-coverage-and-credits/review.md#empty-and-error-notices-in-orders-to-prepare).

## 5. Rollout and functional validation
- Validate changes in develop environment.
- Run cross-story regression for related stories in the same domain.
- Confirm role-based behavior (member/producer/admin/reviewer when applicable).

## 6. Phased implementation sequence
### Phase 1 - Preparation
- Align data contracts and linked RFs.
- Define test cases and edge scenarios.

### Phase 2 - Implementation
- Implement Android/iOS changes.
- Implement backend/rules changes when needed.

### Phase 3 - Closure
- Execute tests and validate acceptance criteria.
- Update issue, completion checklist, and documentation.

## 7. Technical risks and mitigation
- Risk: platform behavior drift.
  - Mitigation: parity checklist per acceptance criterion.
- Risk: Firestore data inconsistencies.
  - Mitigation: domain validations plus security rules.
