# ADR-0031: Reconcile an applied Develop coverage acceptance

## Status

Approved for local preparation on 24 November 2026. Deployment and execution in Develop require a separate operational decision. This narrows one case in [ADR-0019](0019-coordinate-coverage-projections-and-notifications.md).

## Context

The substitute accepted the delivery through the notification on Android. Firestore recorded the acceptance and the public shift assignment atomically. A separate read verified the original Sheets operation marker, the projected rows and the advanced, stable Drive version. The worker had already reserved the batch for reconciliation, so the notices remained pending. Closing and reopening all shift intake advances the writer epoch. The active case, shift and original notification intents depend on the authority under which the substitute accepted.

## Decision

Allow an operator to reconcile a frozen acceptance in Develop while its original writer authority is still current. Bind the operation to its acceptance receipt, current case and revision, public shift assignments, workbook reservation and original recipients. The read port exposes only Sheets reads. The operator verifies the unique marker, the projected cells and the stable Drive version under a hold specific to the workbook. The earlier incident read identifies the batch; execution requires a fresh read inside the hold.

A separate trusted controller is responsible for identifying workbook writers, keeping their controls in effect and accounting for in-flight work. [ADR-0021](0021-use-cooperative-owner-maintenance-for-shift-workbooks.md) defines the named owner's time-limited agreement. Automated use of that identity requires its own technical controls. The controller invalidates the workbook hold in Firestore before restoring any writer. The transaction that releases the notices reads the same hold and revalidates the original authority and business records. Any uncertainty leaves the batch reserved.

Record the verified workbook projection, close its reservation and create the original private inbox entries in one Firestore commit. Repeating a successful recovery returns its receipt. The existing inbox worker owns device delivery. The case and original shifts keep their authority for the later completion in the app.

## Consequences

The operation is limited to a reviewed acceptance with a recorded batch and a current assignment. Other frozen effects retain the recovery procedure in ADR-0019. Live use requires an independently evidenced workbook hold and a backend-issued authorization for the exact operation. A successful emulator run establishes the transaction behavior; the real control plane and delivery receipts must be checked in Develop.

The two historical gaps specific to the 25 November delivery are covered by [ADR-0032](0032-limit-the-historical-exception-to-the-accepted-develop-delivery.md).
