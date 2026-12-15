# [HU-003] Resume unconfirmed cart

## Summary

As a member I want to resume an incomplete cart so that I do not lose my selected items.

## Links
- Spec: spec/orders/hu-003-resume-unconfirmed-cart/spec.md
- Plan: spec/orders/hu-003-resume-unconfirmed-cart/plan.md
- Tasks: spec/orders/hu-003-resume-unconfirmed-cart/tasks.md

## Acceptance criteria

- If user exits without confirming, returning to the flow restores cart lines and quantities.
- Cart cards align each image with the name, price and quantity. Increment and decrement have separate touch targets, and the quantity can wrap above them. The last controls remain reachable above the checkout footer at enlarged text sizes.
- Back from an unchanged confirmed-order edit opens the saved summary from the catalogue or cart. Reverting quantities and pickup choices counts as unchanged.
- Leaving a changed edit retains the local draft, including an explicitly emptied cart. A later checkout saves changes to the confirmed order.

## Scope
### In Scope
- Implement story HU-003 within MVP scope.
- Satisfy linked RFs: RF-ORD-07.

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
