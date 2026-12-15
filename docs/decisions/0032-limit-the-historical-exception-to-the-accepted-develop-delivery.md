# ADR-0032 · Limit the historical exception to the accepted Develop delivery

## Status

The window for packet `10a13b38` expired at 01:19:57 Madrid time on 26 November. The maintainer authorized retirement of the generation. The owner session verified its restriction at version 319 and Firestore recorded its abandonment. The owner verified zero restrictions and unchanged content at version 320. The native ETag was identical in versions 318, 319 and 320. The maintainer approved closure packet `5f6420e3`. Firestore committed three changes in one transaction. Two postflight reads verified the released fence and generation, the version 320 exit receipt, the abandoned outcome and the unchanged pointer. The subsequent version 320 exception was executed in Develop. The four original inbox entries are verified, and administration has been notified to confirm the delivery on the iPhone. [Execution and observations](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#registered-recovery-with-packet-10a13b38)

## Decision for the four notices at version 320

On 26 November the maintainer authorized a single reconciliation for the accepted 25 November delivery in Develop. The owner had already checked the original marker and all twelve cells at version 320 after the restriction was removed. Immediately before the transaction the operator rereads the six tabs and checks that Drive still reports version 320 before and after the read and that the content digest matches. The maintainer accepts the risk of a change after this read and of delayed effects from the two historical gaps. The operator has read-only access to the workbook.

The transaction creates the four inbox entries at their original event IDs and a reconciliation journal. It also completes the existing acceptance effect, updates its shared workbook pointer and releases the delivery partition in the source policy. These eight Firestore documents commit together. A replay verifies the original journal and entries. FCM dispatch uses the existing per-recipient claim. The operator records its outcome before the case advances on the iPhone, because advancing the case can make an unclaimed acceptance push stale. [Reconciliation and iPhone handoff](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#original-delivery-notices-at-workbook-version-320)

## Context

The substitute accepted the 25 November delivery on Android. The incident evidence identifies case revision 4, the marker and the 12 cells from the original Develop workbook batch. Four original notices are pending. The inventory of observable writes left two specific gaps. Submissions predating instrumentation lack complete provider outcomes and target records. Retired service revisions also cannot establish what happened to requests they had already sent. Historical completeness remains unknown. [General reconciliation procedure](0031-reconcile-an-applied-develop-coverage-acceptance.md)

## Original packet for version 317

Prepare a single-use operator for this batch. The packet digest binds the operation, administrator, workbook, case revision, two rows, four recipients, topology and reviewed evidence. Each admission checks the current inventory. An observed pending write, unexpected service or permission, initial version other than 317 or a third historical gap stops the procedure. The receipt records historical completeness as `unknown`.

The reviewed packet has SHA-256 digest `d252cade42f1ebed00aead87ad59c7783550c1fcca5808dd6131c1a4bbb52bc6`. The private packet keeps recipient identifiers and review evidence.

1. The owner selects the exact workbook in Google Picker to grant temporary `drive.file` access. Using Picker requires prior authorization to enable its API in the auxiliary project. The subsequent execution approval must explicitly accept the two gaps, identify the packet and limit one generation to a maximum of 60 minutes. The owner retains the restriction and administrators retain the controls for the operation.
2. The operator records the generation and uses the Drive ETag to impose an owner-restricted read-only content restriction. It checks the response and reads back the workbook identity, generation, restriction and version. An `If-Match` precondition prevents replacing a concurrent change to the file.
3. While the restriction is held, the operator checks the marker, 12 cells and Firestore records. The transaction reads the approval and hold for the same generation, reconciles the original reservation and creates the four private inbox entries with their original identifiers. The notification service handles subsequent device delivery.
4. Before removing the Drive restriction, the operator revokes the generation in Firestore and checks the reconciliation receipt in the same transaction. Removal uses the ETag and identifies the operator's own restriction. If the response is lost, only the specified unambiguous next-version observation can establish removal. An ambiguous result requires inspection.
5. After removal the operator rereads all six tabs, the marker and the two rows. It compares the workbook digest with the pre-lock image and brackets both reads with stable Drive versions. If reconciliation committed, a transaction compares the shared pointer's contents and update time with the original receipt. It advances the pointer to the observed unlocked version and creates an exit receipt. A subsequent read verifies the result. Abandonment preserves the ambiguous reservation and records only the exit. A retry with a valid receipt returns the original outcome.

## Replacement packet for version 318

Local preparation of this revision was approved after checking the accepted delivery, the four pending notices, all twelve cell values and the original batch marker. Drive stayed at 318 throughout that read. The reason for the advance from 317 and the original version of an unrelated member profile updated after submission remain unresolved. [Joint Develop read](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#joint-develop-read-at-workbook-version-318).

The new scope digest is `0ea1e49b19b068ed80bc90801b053c8e8bb82ed8fb78ecd035d3a69f15eaeafb`. It binds the joint read receipt, the original batch and entry version 318. The restriction for this generation must be observed at 319. While the workbook is protected, the operator checks the marker and the entered values in A19:F20. The transaction that creates the four inbox entries derives the assignments and recipients again from the accepted case, neighboring shifts, directory and calendar. Each entry uses the original acceptance event ID.

Execution requires separate authorization. The inventory, temporary approval, removal and final readback requirements of the original packet still apply. Historical request completeness remains unknown. Any new divergence stops release.

## Consequences

The batch performs zero Sheets cell writes. It preserves the accepted case revision and leaves completion and credit issuance to the ordinary iPhone journey. Reconciliation releases the delivery reservation. After unlocking, the continuation updates the common pointer used by the next workbook writer. A replay returns its receipt even if a later operation has advanced that pointer.

The restriction limits exposure while held. A historical request may still take effect after removal. The next human decision must identify the packet digest and distinguish enabling Picker from executing in Develop. The iPhone handoff requires the batch receipt, verified final restriction state and checks on the four inboxes. Device delivery has its own receipts.

[Operation controller](../../functions/scripts/develop-delivery-exception-run.cjs) · [Version reconciliation tests](../../functions/test/develop-coverage-unlock-revision.emulator.test.cjs)

## Conditional Drive updates on 26 November 2026

The version 318 attempt and its single continuation ended on 25 November. In the last read the workbook remained at 318 and all four notices were pending. In the separate diagnostic spreadsheet, an authentic stale ETag returned HTTP 412 and a synthetic ETag returned HTTP 500. Neither request changed the observed file. The cause of the earlier delivery errors remains unconfirmed. [Diagnostic evidence](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#retained-file-etag-check-on-26-november-2026)

For the successor packet the operator reads the exact preimage and submits a conditional PATCH with the workbook’s own strong ETag to acquire or remove the restriction. A 412 stops that write. An uncertain result requires a read of the expected next version, owner and restriction state. The temporary grant may see the selected workbook and the one previously created diagnostic spreadsheet after the operator verifies its identity. Any other visible file stops admission. The operator can change only the restriction of the delivery workbook.

The reviewed successor executable has SHA-256 seal `10a13b388a1e6f1498e7b3faaba5e3931ceef4223cda598208c27fd7d40cf7ef` (750 entries). Execution requires approval of this exact packet, one generation of at most 60 minutes and the two historical gaps. The recovery reconciles the four original inbox entries with zero cell updates. The operator checks the exit receipt, removal of the workbook restriction and all four entries before requesting confirmation on the iPhone. [Current evidence and handoff](../../spec/shifts/hu-084-stable-shift-coverage-and-credits/review.md#conditional-recovery-of-the-four-delivery-notices)
