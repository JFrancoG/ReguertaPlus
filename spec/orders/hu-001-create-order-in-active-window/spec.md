# HU-001 - Create order in active window

## Metadata
- issue_id: #5
- priority: P1
- platform: both
- status: ready

## Context and problem

This story enables a critical part of the Reguerta MVP workflow and must preserve Android/iOS functional parity when applicable.

## User story

As a consumer member I want to create my order inside the weekly ordering window so that I receive my products at delivery.

## Scope

### In Scope
- Implement capability defined by HU-001 within MVP boundaries.
- Fulfill story-specific acceptance criteria for HU-001.

### Out of Scope
- Functionality marked as post-MVP in global requirements.
- Refactors not required to satisfy this story.

## Linked functional requirements

- RF-ORD-03, RF-ORD-04, RF-ORD-05

## Acceptance criteria

- During active window, products are shown grouped by producer.
- Common purchases and committed eco-basket producer are prioritized.
- Search and producer filter are available while keeping companyName visible.
- A disabled catalog Add button is visually distinct from the available action in both apps. The state applies whenever the product cannot be added.
- Android product cards use a compact thumbnail and spacing, with the pinned producer heading aligned to the cards. Visible finite stock uses the same green, warning and sold-out states as iOS.
- The rounded search field floats over the catalog and leaves enough scrollable space to reach the final card. When the keyboard opens, the field and clear action remain reachable.
- A query with no matches has a dedicated notice. Clearing the query restores the products for the selected producer filter.
- Product cards put a distinct description below the name, followed by one sales-format text element with the container and measure. Descriptions that repeat that text are omitted.
- The sales format includes the container count above one, uses its configured plural when available and includes the measure quantity. The catalog and active order summary use the same formatting and localize decimal quantities.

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

- [ ] Story acceptance criteria validated.
- [ ] Implementation aligned with linked RFs.
- [ ] Android/iOS parity reviewed or temporary gap documented.
- [ ] Agreed tests executed.
- [ ] Technical/functional documentation updated.
- [ ] Issue and PR linked.
