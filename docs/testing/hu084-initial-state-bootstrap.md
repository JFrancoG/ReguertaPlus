# HU-084 initial coverage-state bootstrap

The maintainer confirms zero initial outstanding credits and no known prior
active reserves on 2026-10-27. The preparation uses each environment's existing
Firestore data. It does not copy develop members into production.

## Develop initialization on 24 November 2026

**Verified.** At 10:55:23 UTC package `92967a75` committed all 52 creates in a single Develop Firestore transaction. Independent inspection verified the v2 receipt, marker and all 176 documents, including the unchanged 124 originals. The workbook remained at revision 313, with zero Sheets writes and zero notifications. By 10:57:15 UTC the Firebase session had closed, Google had confirmed revocation (200), and Drive and Sheets had rejected the revoked credential (401). The two normal-app journeys remain pending. [Verified initialization](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#verified-develop-initialization-on-24-november-2026).

The owner verified Drive file version 313 and the complete final workbook image. A single authorized Firestore commit corrected the Develop policy document under closed maintenance. It set the market and delivery workbook versions from 307 to 313 and the transaction write limit to 500. The committed document was read back.

Two subsequent read-only transactions inspected 124 current documents. The 48 members, 72 shifts, two rotations and two planning-state records produced a plan with zero data blockers. The proposed transaction creates 48 membership observations, two zero-balance ledger records, one operation receipt and one current marker. [Decision and scope](../decisions/0030-limit-develop-historical-risk-to-coverage-initialization.md).

The IAM API was enabled in the shared project. The operator verified access at 08:01:19 UTC on 24 November and obtained the owner’s temporary workbook read. The local prompt timed out before the email and password entry for Firebase sign-in was complete. The attempt ended before the maintenance controls with zero submissions and zero creates. Google accepted revocation with HTTP 200. Drive and Sheets each rejected the same credential with HTTP 401. An independent read at 08:12:44 UTC verified the 124 original documents and their versions.

The continuation verified Firebase sign-in, IAM, the workbook and Firestore sources. It recorded two maintenance agreements and a third activity observation. The operator sealed evidence with 9.554 seconds of validity left. The next read-back ended after expiry and the operator stopped before submission. The Firebase session closed and revocation of the workbook reader was verified. At 08:37:56.130 UTC independent inspection found the original 124 documents intact. The private operator now obtains a fresh technical read after the third confirmation and before sealing. A local replay of the recorded delay completed one 52-create transaction. [Timing and correction criteria](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#develop-initialization-continuation-on-24-november-2026) · [Maintenance controls](hu084-selective-develop-pause.md#coverage-initialization-after-workbook-revision-313).

The corrected initializer stopped after the two maintenance agreements, before its first technical sample. It submitted zero writes. The temporary grant was withdrawn and the 09:15:54 UTC inspection verified the 124 original documents. A separate Cloud and census diagnostic completed successfully. The exact cause of the earlier stop remains unknown. [Attempt and inspection](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#early-stop-during-the-first-control-sample-on-24-november-2026).

Package `11e83b6c` binds the diagnostic change and the three previous inspections. Its authorized run stopped while reading Cloud Functions. Independent inspection verified the 124 original documents and zero creates. [Fourth attempt](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#cloud-functions-read-interruption-during-develop-initialization). [Package verification](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#sealed-develop-initializer-with-failure-diagnostics).

## What is initialized

`users` supplies canonical member IDs, activity, roles and common-purchase
responsibility. `shiftRotations` and ordinary owners in `shifts` supply existing
queue/history evidence. Auth links authorize the operator and do not exclude a
member who has never signed into the app.

The plan proposes only missing `shiftMembershipState` observations and consistent
missing `shiftCoverageLedgerState` generations at zero. Existing users, accounts,
rotations, published assignments and valid private history are retained. Initial
cohort members do not receive a new reserve entry. Current inactivity does not
declare permanent departure. A pending credit or active reserve contradicting the
confirmed opening state blocks all creates for review.

## Local review command

From `functions`, build and supply a complete encoded snapshot from the injected
adapter's read-only `inspect()` and an exact decision JSON:

```sh
npm run prepare:shift-coverage-bootstrap -- \
  --snapshot /absolute/private/capture.json \
  --decision /absolute/private/decision.json \
  --out /absolute/private/new-review.json
```

The decision contains exactly `schemaVersion: 1`, `environment`, `operationId`,
`effectiveAtMillis`, `confirmationReference`, `reserves: "none"` and
`credits: "none"`. The effective time is the initial observation, not a historical
join/FIFO date. `operationId` cannot be `current`. Both environment namespaces
are supported independently; a mismatched capture/decision is rejected.

This tool only reads local JSON, constructs no SDK client and has no apply/project
flag. It refuses to overwrite input/existing output, writes the review with mode
0600 and prints a count/digest summary. Exit 0 means no reported blocker; exit 2
means a blocked review with zero proposed writes; exit 1 means invalid input or
output. An offline review does not attest that supplied source sets are complete.

## Governed application boundary

The injected backend adapter must recapture the real complete bounded sources
and current linked administrator in the applying transaction. It requires the
exact reviewed digest, closed maintenance, the existing trusted intake barrier,
the correct workbook authority and transaction admission. Scope/source changes,
new documents or incompatible existing state reject before any business create.

An immutable receipt and `shiftCoverageMigrations/current` are created atomically
with missing private state. Exact retries preserve later legitimate ledger or
membership changes. A missing/malformed/rewritten initial proof keeps normal
coverage admission closed. An unresolved final barrier acknowledgement retains
its incident rather than reporting clean success.

The adapter is tested through fixed-demo SDK/Rules scenarios; no live CLI apply
or deployed bootstrap endpoint is provided here. Real source capture, control-plane
and operator admission, reviewed bounded application and read-back need a concrete
authorized handoff. `operationalReady` remains false. Native sources are unchanged.

See [ADR-0020](../decisions/0020-initialize-coverage-state-from-reviewed-canonical-sources.md)
and the HU-084 plan/review for accepted evidence and remaining activation gates.

## Shared develop readiness observed on 2026-10-27

A bounded read-only Firebase MCP check in `reguerta-9f27f` requests four exact
develop configuration paths with field masks: `shiftPlanningState/current`,
`shiftPlanningState/sourcePolicy`, `shiftRotations/delivery` and
`shiftRotations/market`. All four return document-not-found. No user collection,
production path, workbook or credential is read or changed by this check.

This is a base-planner readiness gap. It does not imply missing accounts or
missing legacy published shifts. Before an actual develop bootstrap can apply,
prepare/review the canonical rotation baseline from the existing published
history, retaining dates and order, and establish the required governed state.
That is the existing HU-082/HU-083/HU-085 base-planner rollout boundary, not a
reason for this initializer to guess queues or silently enable the feature.

## Subsequent develop preparation

The [2026-10-27 preparation report](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/develop-planner-base-preparation.md)
records the later bounded user/shift/workbook reads and private semantic proposal.
All 72 published dates and 108 ordered places match the retained approved develop
scenario. Helpers (53 blank cells), missing July/August 2027 market dates, the 62
legacy Firestore rows and missing real Drive/runtime authority remain explicit.
This does not supersede the earlier check's scope or apply the initial state.
