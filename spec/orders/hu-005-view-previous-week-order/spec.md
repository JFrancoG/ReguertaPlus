# HU-005 - View previous week order

## Metadata
- issue_id: #14
- priority: P2
- platform: both
- status: in_review

## Context and problem

This story enables a critical part of the Reguerta MVP workflow and must preserve Android/iOS functional parity when applicable.

## User story

As a member I want to view my previous week order outside active window so that I can check subtotals and totals.

## Scope

### In Scope
- Implement capability defined by HU-005 within MVP boundaries.
- Fulfill story-specific acceptance criteria for HU-005.

### Out of Scope
- Functionality marked as post-MVP in global requirements.
- Refactors not required to satisfy this story.

## Linked functional requirements

- RF-ORD-01

## Acceptance criteria

- Between Monday and delivery day, previous order is shown grouped by producer.
- A successful lookup with no order shows an informational card. A failed lookup shows a distinct message in the same card style with a centered primary retry button.
- Retry reads the same previous week and updates the result without creating or changing an order.

## Dependencies

- Base references: docs-es/requirements/requisitos-mvp-reguerta-v1.md.
- Functional references: docs-es/requirements/historias-usuario-mvp-reguerta-v1.md.
- Data references: docs-es/requirements/firestore-estructura-mvp-propuesta-v1.md.
- Depends on products/orders/orderlines collections and commitment rules.

## Risks

- Main risk: misalignment between business rules and data rules.
  - Mitigation: validate against linked RFs and acceptance tests.
- Secondary risk: regression in existing weekly workflows.
  - Mitigation: weekly-window regression tests by role.

## Definition of Done (DoD)

- [x] Story acceptance criteria validated.
- [x] Implementation aligned with linked RFs.
- [x] Android/iOS parity reviewed or temporary gap documented.
- [x] Agreed tests executed.
- [x] Technical/functional documentation updated.
- [ ] Issue and PR linked.
