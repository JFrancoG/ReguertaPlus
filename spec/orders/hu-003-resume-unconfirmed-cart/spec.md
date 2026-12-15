# HU-003 - Resume unconfirmed cart

## Metadata
- issue_id: #7
- priority: P1
- platform: both
- status: ready

## Context and problem

This story enables a critical part of the Reguerta MVP workflow and must preserve Android/iOS functional parity when applicable.

## User story

As a member I want to resume an incomplete cart so that I do not lose my selected items.

## Scope

### In Scope
- Implement capability defined by HU-003 within MVP boundaries.
- Fulfill story-specific acceptance criteria for HU-003.

### Out of Scope
- Functionality marked as post-MVP in global requirements.
- Refactors not required to satisfy this story.

## Linked functional requirements

- RF-ORD-07

## Acceptance criteria

- If user exits without confirming, returning to the flow restores cart lines and quantities.
- Cart cards align each image with the name, price and quantity. Increment and decrement have separate touch targets, and the quantity can wrap above them. The last controls remain reachable above the checkout footer at enlarged text sizes.
- Back from an unchanged confirmed-order edit opens the saved summary from the catalogue or cart. Reverting quantities and pickup choices counts as unchanged.
- Leaving a changed edit retains the local draft, including an explicitly emptied cart. A later checkout saves changes to the confirmed order.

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
- [x] Issue and PR linked.
