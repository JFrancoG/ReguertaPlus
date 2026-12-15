# ADR-0030 · Accept historical uncertainty for one Develop coverage initialization

## Status

Accepted on 24 November 2026 for package preparation and local rehearsal. The maintainer requested a separate decision on execution after reviewing the tested package.

## Context

The seasonal migration is complete. The owner verified its full workbook image at Drive version 313, including the 53 cells and both markers. Firestore readback confirmed the corrected closed source policy. Two independent read-only transactions against the 124 current source documents produced the same initialization plan.

Develop retains four earlier barrier receipts. None establishes that all previously submitted Firestore, Sheets and notification operations finished. Admission control still records untracked legacy work. A quiet workbook cannot resolve that history. ADR-0026 accepted this uncertainty for the initial seasonal migration. Coverage initialization has its own source, purpose, receipt and approval. [Earlier decision](0026-accept-bounded-develop-historical-effect-risk.md).

## Decision

Prepare one exception for the reviewed coverage initialization of the existing Develop workbook in the default database of `reguerta-9f27f`. Bind it to the specific operation, preview, decision, source digest, file identity, native version 313 and complete verified workbook image. The reviewed transaction creates exactly 48 initial membership observations, two zero-balance ledger states, an immutable receipt and its current marker. Initializing a member grants no credit. The maintenance and feature gates stay closed.

The agreement accepts the possibility of delayed effects only from the previously reviewed legacy sources. Preserve their actual closure evidence, unknown counts and prior receipts. Give the new operation its own explicit execution authorization, deadline, current administrator identity and owner/administrator observations under the existing Develop maintenance contract. Retain the existing technical controls over active writers, permissions, source changes and delivery intake. [Owner agreement](0021-use-cooperative-owner-maintenance-for-shift-workbooks.md) · [Develop administrator agreement](0022-cooperate-with-develop-firebase-administrators.md).

Before submission, compare the actual workbook and complete Firestore sources with the reviewed inputs and revalidate the authenticated administrator. Admit one create-only transaction against the reviewed destinations. After submission, read back its receipt, all destinations, the source state and the workbook image. A changed input, unexpected activity, expired authority or uncertain result stops progress for inspection. A later inspection may find the exact committed result. It grants no second submission, inverse operation, historical message replay or feature opening. [Initialization invariants](0020-initialize-coverage-state-from-reviewed-canonical-sources.md).

## Consequences

The package needs no change to workbook cells, sharing, deployments, devices or notification settings. An older operation could still alter data or send a notice after the inspection. Preserve that uncertainty in the result and investigate observed drift. Production and other Develop operations keep their established admission contracts. Starting the two normal-app journeys requires their own working sign-in, workbook writer and device registration.
