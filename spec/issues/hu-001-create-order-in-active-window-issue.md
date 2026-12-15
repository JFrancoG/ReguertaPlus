# [HU-001] Create order in active window

## Summary

As a consumer member I want to create my order inside the weekly ordering window so that I receive my products at delivery.

## Links
- Spec: spec/orders/hu-001-create-order-in-active-window/spec.md
- Plan: spec/orders/hu-001-create-order-in-active-window/plan.md
- Tasks: spec/orders/hu-001-create-order-in-active-window/tasks.md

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

## Scope
### In Scope
- Implement story HU-001 within MVP scope.
- Satisfy linked RFs: RF-ORD-03, RF-ORD-04, RF-ORD-05.

### Out of Scope
- Post-MVP functionality.
- Refactors not required to close acceptance criteria.

## Implementation checklist
- [ ] Android
- [ ] iOS
- [ ] Backend / Firestore
- [ ] Testing
- [ ] Documentation

## Suggested labels
- type:feature
- area:orders
- platform:cross
- priority:P1
