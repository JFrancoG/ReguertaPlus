# [HU-005] View previous week order

## Summary

As a member I want to view my previous week order outside active window so that I can check subtotals and totals.

## Links
- Spec: spec/orders/hu-005-view-previous-week-order/spec.md
- Plan: spec/orders/hu-005-view-previous-week-order/plan.md
- Tasks: spec/orders/hu-005-view-previous-week-order/tasks.md

## Acceptance criteria

- Between Monday and delivery day, previous order is shown grouped by producer.
- A successful lookup with no order shows an informational card. A failed lookup shows a distinct message in the same card style with a centered primary retry button.
- Retry reads the same previous week and updates the result without creating or changing an order.

## Scope
### In Scope
- Implement story HU-005 within MVP scope.
- Satisfy linked RFs: RF-ORD-01.

### Out of Scope
- Post-MVP functionality.
- Refactors not required to close acceptance criteria.

## Implementation checklist
- [x] Android
- [x] iOS
- [x] Backend / Firestore
- [x] Testing
- [x] Documentation

## Suggested labels
- type:feature
- area:orders
- platform:cross
- priority:P2
