# Tasks - HU-084 (Stable shift coverage and earned credits)

## Integrated review checkpoint on 15 December 2026

- [x] Reconcile the pending Develop and mobile changes with the reviewed local commits. [Validation](review.md#integrated-delivery-on-15-december-2026).
- [ ] Compare the integrated visual changes on physical iOS and Android devices.

## Accepted 25 November delivery

- [x] Prepare the single-acceptance exception for the two historical unknowns. Bind the four original inbox entries, guard the applied workbook and recover an interrupted commit or unlock. [Decision](../../../docs/decisions/0032-limit-the-historical-exception-to-the-accepted-develop-delivery.md).
- [x] Enable the authorized auxiliary Picker API, verify both logins, and diagnose the rejected source-version comparison before registration. The operator has a read-only preparation check for future sessions. [Inspection](review.md#develop-source-version-check-on-25-november-2026).
- [x] Reconstruct the archived acceptance effect, submitted batch and Sheets projection. Verify the three original digests and exercise changed cells, recipients, helpers and an unrelated device identifier. [Result](review.md#archived-reconstruction-of-the-25-november-delivery).
- [x] Compare the accepted case and its four pending notices with the current workbook. The marker, all 12 cells and the original digest matched at stable version 318. The sealed package requires 317. [Joint read](review.md#joint-develop-read-at-workbook-version-318).
- [x] Prepare and validate the version 318 packet. The transaction rechecks the accepted allocation and all four original inbox paths. A replay after a lost commit acknowledgement preserved their creation times. [Validation](review.md#local-validation-of-the-version-318-packet).
- [x] Obtain authorization for the version 318 packet and inspect the interrupted execution. The operator signed one generation and Firestore showed zero of four original inbox entries. [Develop attempt](review.md#develop-attempt-with-packet-b9e7199e).
- [x] Resume the same generation once and inspect the result. At 23:41 the accepted case remained at revision 4, the workbook stayed at 318 and all four notices were pending. Close this packet to further runs on the delivery workbook.
- [x] Create the authorized empty diagnostic spreadsheet, verify its one title change and check withdrawal of the temporary grant. The final Drive read reported version 4. [Diagnostic evidence](review.md#isolated-drive-diagnostic-on-25-november-2026).
- [x] Complete the authorized modification-date check on the retained diagnostic file. Drive rejected its authentic stale ETag with HTTP 412. The synthetic ETag returned HTTP 500. Both readbacks preserved version 6, its modification date and its ETag. Access withdrawal was verified. [Diagnostic evidence](review.md#retained-file-etag-check-on-26-november-2026).
- [x] Remove the synthetic preflight and validate conditional acquisition and release with genuine workbook ETags, changed preimages, concurrent writes, lost responses and replay. [Adapter evidence](review.md#conditional-recovery-of-the-four-delivery-notices).
- [x] Validate the Firestore recovery and package-bound authorization locally. The emulator passed 23 scenarios and all three approval tests passed. [Recovery evidence](review.md#conditional-recovery-of-the-four-delivery-notices).
- [x] Verify the 750-entry seal of successor packet `10a13b38`, its five local reports and the absence of a recorded execution approval. [Full seal](review.md#conditional-recovery-of-the-four-delivery-notices).
- [x] Obtain explicit authorization for sealed packet `10a13b38`, register its one generation and inspect the interrupted acquisition. Firestore recorded zero of the four original inbox entries and zero push attempts. [Postflight](review.md#registered-recovery-with-packet-10a13b38).
- [x] Inspect after the first continuation timed out at private Terminal sign-in. Google consent did not open. At 00:37 the generation remained in `acquiring`, with zero inbox entries and zero push attempts. [Postflight](review.md#registered-recovery-with-packet-10a13b38).
- [x] Inspect the expired generation and retire its verified version 319 restriction. Firestore recorded the revocation and abandonment. The six-tab digest was unchanged at version 320. [Develop observations](review.md#registered-recovery-with-packet-10a13b38).
- [x] Verify removal of the restriction with two owner reads in Drive v2 and one in v3. The open workbook at 320 retained the native ETag of versions 318 and 319, the six-tab digest, the original marker and twelve cells. [Owner observation](review.md#registered-recovery-with-packet-10a13b38).
- [x] Exercise the proposed three-document Firestore closure in the local emulator, including conflict handling and replay.
- [x] Apply the separately authorized `5f6420e3` closure and verify the three Firestore changes. Two postflight reads confirmed the released reservation, abandoned outcome, version 320 receipt and unchanged pointer. [Verified closure](review.md#registered-recovery-with-packet-10a13b38).
- [x] Authorize the single version 320 reconciliation and verify its local recovery and dispatch outcomes in the emulator. [Version 320 decision](review.md#original-delivery-notices-at-workbook-version-320).
- [x] Verify the four original inbox entries, their journal, the previous exit receipt and all four push outcomes in Develop. Notify the administrator to confirm on the iPhone. [Postflight](review.md#original-delivery-notices-at-workbook-version-320).
- [x] Confirm the 25 November delivery once on the iPhone and verify the substitute’s single pending delivery credit. [Completion receipt and credit](review.md#delivery-completion-and-single-credit-on-26-november).

## Implementation checkpoints

- [x] Bind D09 to a future Quicknet round, verify its public signature and recover the original order after a provider outage. [Evidence](review.md#d09-public-draw-on-21-november-2026).
- [x] Integrate credits and delivery spacing into the environment-bound planner. Verify single issuance and consumption, justified deferral, forward replay and inverse recovery in the emulator. [Planner evidence](review.md#credit-publication-and-delivery-spacing-on-21-november-2026).
- [x] Connect completion to the verified Sheets assignment and the member notice. Verify out-of-order events, lost acknowledgements and administrative recovery of a confirmed rejection in the emulator. [Delivery evidence](review.md#completed-coverage-delivery-on-21-november-2026).
- [x] Integrate main into PR #278 and inspect deployed session and worker admission. [Verified integration and live blockers](review.md#integrated-candidate-and-develop-admission-on-24-november-2026).
- [x] Publish the closed Firestore Rules and verify the active source in Firebase. [Release and readback](review.md#closed-rules-and-develop-data-on-24-november-2026).
- [x] Correct the two Develop workbook references from 307 to 313 and the transaction write limit in one policy document. Verify the write and reread the 124 source documents. [Evidence](review.md#closed-rules-and-develop-data-on-24-november-2026).
- [x] Prepare and validate the scoped 52-create initialization, including verified operator identity, a lost acknowledgement and the retained post-commit evidence. [Contract and checks](../../../docs/testing/hu084-initial-state-bootstrap.md#develop-initialization-on-24-november-2026) · [ADR-0030](../../../docs/decisions/0030-limit-develop-historical-risk-to-coverage-initialization.md).
- [x] Enable IAM in the shared project and verify the sealed initializer’s live access to the service-account and impersonation inventory. The read-only check passed on 24 November at 08:01:19 UTC. [Evidence](review.md#closed-rules-and-develop-data-on-24-november-2026).
- [x] Inspect the first attempt after the Firebase sign-in prompt timed out. Verify withdrawal of the temporary workbook reader, zero submissions and all 124 original documents. [Attempt and cleanup](review.md#closed-rules-and-develop-data-on-24-november-2026).
- [x] Seal the successor with administrator sign-in before the attempt and owner consent. The bound continuation passed 27 targeted local checks.
- [x] Inspect the continuation after its initial read-back exceeded the evidence lifetime. Verify zero submissions, closure of the Firebase session and owner grant, and the 124 original documents. [Evidence](review.md#develop-initialization-continuation-on-24-november-2026).
- [x] Reproduce the observed timing in local regression, refresh the evidence after the response and verify that stale or changed evidence prevents submission.
- [x] Reconcile the corrected initializer after the first technical sample failed to complete. Verify both agreement receipts, zero submissions, withdrawal of owner access and the 124 original documents. [Attempt and readback](review.md#early-stop-during-the-first-control-sample-on-24-november-2026).
- [x] Repeat the Cloud and census reads in isolation and inspect audit errors for the incident interval. All 368 observed requests succeeded. The original failure remains unassigned.
- [x] Verify locally that a failed check records its stage, the check itself, a filtered error code and the Cloud service when the provider identifies it.
- [x] Incorporate the diagnostic patch, bind the three consumed attempts and their inspections, and verify the seal for package `11e83b6c`. [Sealed initializer](review.md#sealed-develop-initializer-with-failure-diagnostics).
- [x] Inspect the stopped fourth attempt. Verify zero submissions, both session closures, the original 124 documents and the service named by the diagnostic. [Receipt and inspection](review.md#cloud-functions-read-interruption-during-develop-initialization).
- [x] Verify the revised Cloud Functions reader in two read-only passes and the full inventory. Seal package `92967a75` with the four consumed attempts and their independent inspections. [Validation and authorization scope](review.md#sealed-develop-initializer-with-limited-concurrent-reads).
- [x] Obtain a new single-use Develop authorization for package `92967a75`.
- [x] Verify 52 of 52 creates in one Develop transaction, the v2 receipt and marker, and the closure of temporary access. Independent inspection confirmed 176 documents and preservation of all 124 originals. [Verified initialization](review.md#verified-develop-initialization-on-24-november-2026).
- [x] Grant the approved runtime editor access on the single Develop workbook and set the individual offer limit to 3,600,000 ms. Verify the Drive grant and the Firestore update. [Verification](review.md#develop-workbook-writer-and-offer-window-on-24-november-2026).
- [x] Deploy the Develop Sheets worker, read both migration markers with the approved runtime and reconcile the market and delivery references to workbook revision 314. [Deployment and readback](review.md#develop-workbook-writer-and-offer-window-on-24-november-2026).
- [x] Deploy the two coverage endpoints and the member notice worker in Develop with the approved runtime. Verify HTTP authentication and the Develop-only notice trigger. [Deployment evidence](review.md#develop-services-and-mobile-readiness-on-24-november-2026).
- [x] Publish the shared sign-in service and participant Rules, open Develop and verify the 63 writes, write epoch 2, enabled coverage and credits, and 58 distinct captured shift changes. [Opening and readback](review.md#develop-services-and-mobile-readiness-on-24-november-2026).
- [x] Verify the version check on the iPhone 11 and confirm administrator sign-in and access to the 25 November delivery in Coberturas through the normal Develop app. [Physical check](review.md#develop-services-and-mobile-readiness-on-24-november-2026).
- [x] Identify the Xiaomi version-check failure. The installed APK used a different Firebase project and its Firestore read was denied. Verify that the prepared APK targets the Develop project. [Handset diagnosis](review.md#develop-services-and-mobile-readiness-on-24-november-2026).
- [x] Update the Xiaomi in place with the prepared APK, verify its SHA-256 and reach the welcome screen without the version warning. [Physical check](review.md#develop-services-and-mobile-readiness-on-24-november-2026).
- [x] Select an alternative participant and verify current eligibility for the 25 November delivery and the absence of conflicting account links. [Participant check](review.md#develop-services-and-mobile-readiness-on-24-november-2026).
- [x] Create and reread the three Develop records for the new test member. Prepare the incremental participant Rules and five service packages locally, preserving the original 48. [Member preparation](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Publish and verify the Rules and five Functions for the 49th participant. Confirm the verified email and read back the reciprocal member link. [Publication and link](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Confirm the home screen on the Xiaomi, one registered Android notification destination and eligibility for the direct offer on 25 November. [Handset and shift check](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Confirm one opening of the 25 November delivery absence after the iPhone retry. Readback found one operation and one receipt for the case at revision 1. [Opening and readback](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Reconcile the test substitute’s eligibility in the Xiaomi after market acceptance. Verify one receipt, both reserve entries and the preserved credit. [Admission](review.md#develop-reserve-admission-and-202728-preview-on-26-november).
- [x] Confirm one direct delivery offer at case revision 3 after retry. [Offer and notification state](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Reconcile the original offer effect and verify its one private inbox entry. Correct both Develop delivery workers and verify their registered CloudEvent handlers. [Incident and recovery](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Deliver the original offer push. One provider call was accepted for one destination and the Xiaomi displayed one app notification. [Recovery evidence](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Open the original notice on the Xiaomi and verify one acceptance assigning the substitute to the 25 November delivery at case revision 4. [Acceptance readback](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Compare both delivery rows for the accepted offer with its receipt. All 12 cells matched, including the three that changed. [Readback](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Verify the unique original Sheets marker and canonical readback against the acceptance receipt with a stable Drive version. Revoke the temporary read grant. [Evidence](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Implement the local recovery and verify the original four inbox entries, replay, concurrent attempts, loss of workbook protection and preservation of the accepted case. [Evidence](review.md#incremental-develop-test-member-on-24-november-2026).
- [x] Connect the private operator to the actual Drive ACLs, service identities, Firestore submission records and provider diagnostics. Reconcile the four migration attempts and distinguish pre-instrumentation uncertainty from observed outstanding work. [Findings](review.md#develop-writer-inspection-on-25-november-2026).
- [x] Record the maintainer’s decision on the historical writer risk and the version 320 exception for this delivery. [Recovery evidence](review.md#original-delivery-notices-at-workbook-version-320).
- [x] Reconcile the four original notices in Develop and verify the four private entries and their dispatch results. [Recovery evidence](review.md#original-delivery-notices-at-workbook-version-320).
- [x] Run the planning source producer against current Develop state in read-only mode and verify the migration policy prevents evaluation of the pending credit. [Readiness check](review.md#develop-credit-planning-and-market-readiness-on-26-november).
- [x] Calculate both 2027–28 subplans twice against the current Develop credit, admitted membership, exact prefixes and spacing history. Verify the proposed single use on 5 July 2028 and the unchanged persistent credit. [Preview results](review.md#develop-reserve-admission-and-202728-preview-on-26-november).
- [x] Apply the annual policy and 2027–28 frontiers in Develop. Verify the two private v2 services, the official preview, one proposed credit use, the idempotent replay and the persisted pending credit. [Official preview](review.md#annual-develop-policy-and-official-v2-preview-on-26-november).
- [x] Verify the 19 December market slot, current admission, empty reserve, and the workbook pointer and delivery workers. [Readiness check](review.md#develop-credit-planning-and-market-readiness-on-26-november).
- [x] Confirm that the administrator opened one absence for the third place of the 19 December market in the iPhone Develop app. [Case and receipt](review.md#market-absence-opened-on-26-november).
- [x] Start reserve selection on the Xiaomi and open volunteering on the same case. Verify the two receipts and revision 3. [Selection evidence](review.md#market-absence-opened-on-26-november).
- [x] Send the first market offer from the Xiaomi and verify its single rejection on the iPhone. Confirm revision 6 and one attempted recipient. [First offer and decline](review.md#market-absence-opened-on-26-november).
- [x] Register the second volunteer on iPhone, verify its iOS notification destination, open the offer alert and accept. Confirm the assignment in both apps, the distinct assignees, the twelve Sheets cells and the four acceptance inbox entries. [Market acceptance](review.md#market-offer-accepted-on-26-november).
- [x] Apply D01 to new unfrozen rounds using the effective eligibility transition. Verify reversed processing, exact ties and preservation of reserve FIFO in the local emulator. [D01 evidence](review.md#d01-effective-eligibility-on-21-november-2026).
- [x] Record the maintainer’s review of the offer labels on iOS and Android. [Feedback](review.md#maintainer-feedback-on-21-november-2026).
- [x] Define the side-by-side review order, matching conditions and acceptance criteria for Shifts and the rest of both apps. [Review plan](plan.md#ui-and-ux-pass-for-shifts).
- [x] Capture the matching list, pending Market offer and confirmation, then dismiss the confirmation on both platforms and check the offer remains pending. [First comparison](review.md#side-by-side-ui-review-started-on-26-november).
- [ ] Extend the baseline to the remaining member, board, swap and administration journeys. [Review plan](plan.md#ui-and-ux-pass-for-shifts).
- [x] Apply the shared typography and button variants to the Coverage list and offer detail and confirmation. Compare the same pending Market offer at standard and enlarged text. [First changes](review.md#first-coberturas-ui-changes-on-26-november).
- [x] Put the Coverage title below the back control, move refresh into the header and verify the compact Android actions. [Header follow-up](review.md#coverage-header-and-compact-actions-on-26-november).
- [x] Reuse the shared iOS heading, match the theme surfaces in both apps and balance Android label size and padding. Compare light and dark appearance and verify enlarged text. [Visual follow-up](review.md#coverage-spacing-and-semantic-surfaces-on-26-november).
- [x] Capture the absence form on both platforms before input and with the keyboard open, then cancel and reopen it. [Absence form baseline](review.md#reporting-an-absence-baseline-on-26-november).
- [x] Apply the Coverage style to the iOS absence form and keep Android's close action reachable with the keyboard open. [Absence form styling](review.md#absence-form-styling-on-26-november).
- [x] Compare the two shift choices in **Comunicar ausencia** and switch from Delivery to Market in both apps. [Choosing between Delivery and Market in the absence form](review.md#choosing-between-delivery-and-market-in-the-absence-form).
- [x] Confirm the Market absence in a local repository and compare the resulting list and the owner's detail on both apps. [Confirming the Market absence as a member](review.md#confirming-the-market-absence-as-a-member).
- [x] Show **Cancelar solicitud** as a centered, filled destructive button in the Android member's request detail, matching iOS. Verify that opening and dismissing the confirmation keeps the request open. [Centered cancellation button in the member's open request](review.md#centered-cancellation-button-in-the-members-open-request).
- [x] Confirm cancellation of the member's own Market request in a local repository and compare the cancelled detail and overview on both apps. [Member detail after confirming a cancellation](review.md#member-detail-after-confirming-a-cancellation).
- [x] Use the iOS cancellation icon for reporting an absence and verify that both forms share the disabled confirmation background. [Close icon and confirmation](review.md#close-icon-and-disabled-confirmation-on-26-november).
- [x] Compare Delivery vacancies and accepted coverage, align the Android detail card, and verify reachability of the Market offer. [Delivery detail](review.md#delivery-detail-in-open-and-accepted-states-on-26-november).
- [x] Compare and polish the volunteer signup and withdrawal confirmations, including the copy and dismissal in both registration states. [Volunteer confirmations](review.md#volunteer-signup-and-withdrawal-on-26-november).
- [x] Confirm a member's withdrawal locally and compare the resulting detail, verifying that the coverage stays open and the same member cannot rejoin. [Member detail after withdrawing from volunteering](review.md#member-detail-after-withdrawing-from-volunteering).
- [x] Compare and polish the coverage cancellation form with an explicit destructive action, a required reason and a close check with the keyboard. [Cancellation form](review.md#cancelling-a-coverage-request-on-26-november).
- [x] Compare credits and reserves with populated and empty member states and group their type and status on both platforms. [Credits and reserves](review.md#member-credits-and-reserves-on-26-november).
- [x] Compare one used Delivery credit and one pending Market credit with an empty reserve card through the normal Coverage route on both apps. [Used and pending credits in Coverage](review.md#used-and-pending-credits-in-coverage).
- [x] Align rehearsal overview back navigation and remove the bottom sign-out row on both platforms. [Overview navigation](review.md#coverage-overview-navigation-on-26-november).
- [x] Compare populated Delivery and Market boards and make the empty message specific to the selected segment. [Shifts board](review.md#shifts-board-comparison-on-26-november).
- [x] Capture the initial shift-swap form on iOS and Android before input and with the optional reason and keyboard visible. [Swap form baseline](review.md#shift-swap-request-form-baseline-on-26-november).
- [x] Polish the shift-swap form by limiting the iOS reason field to three visible lines and simplifying the Android layout and actions. [Revised form](review.md#shift-swap-request-form-polish-on-26-november).
- [x] Verify the 32 pt iOS gap, the shorter Android reason field, and the increased separation above the send action with and without the keyboard. [Spacing follow-up](review.md#shift-swap-request-form-polish-on-26-november).
- [x] Capture the outgoing swap and the available-member states in Turnos with the same Delivery request on both platforms. [Activity baseline](review.md#shift-swap-activity-baseline-on-26-november).
- [x] Align the swap activity copy and card surface, center the iOS confirmation, and verify the shared iOS title in standard and accessibility text sizes. [Activity polish](review.md#shift-swap-activity-polish-on-26-november).
- [x] Add horizontal room to the iOS confirmation and center the compact Android confirmation. Verify both at enlarged text sizes. [Confirmation spacing](review.md#shift-swap-activity-polish-on-26-november).
- [x] Capture the received swap from the candidate's perspective on iOS and Android. [Received swap baseline](review.md#received-shift-swap-baseline-on-26-november).
- [x] Center the equal-width **Puedo** and **No puedo** actions, give iOS rejection a border, and verify both actions are fully visible on initial opening in compact Android. [Received button polish](review.md#received-shift-swap-button-polish-on-26-november).
- [x] Capture the applied swap in **Actividad reciente** on both clients from the requester’s perspective. [Confirmed history baseline](review.md#confirmed-shift-swap-history-baseline-on-26-november).
- [x] Keep the full Android activity card and **Entendido** visible at standard text size. Verify session-local acknowledgement and reachability with enlarged text. [Compact activity](review.md#compact-shift-swap-activity-on-26-november).
- [x] Center **Entendido** and apply the shared outlined secondary button on both platforms. [Outlined acknowledgement](review.md#compact-shift-swap-activity-on-26-november).
- [x] Capture the initial reserves and exceptions administration screen with matching membership and spacing data on both platforms. [Administration baseline](review.md#reserve-and-spacing-administration-baseline-on-26-november).
- [x] Apply the Coverage header, typography and semantic surfaces in administration, center the actions, and use the destructive variant for permanent departure. [Administration polish](review.md#reserve-and-spacing-administration-polish-on-27-november).
- [x] Match the two member action labels and widths while keeping the full permanent-departure wording in confirmation. [Administration polish](review.md#reserve-and-spacing-administration-polish-on-27-november).
- [x] Compare the initial administration read failure and verify that the toolbar refresh recovers both clients. [Administration read failure](review.md#reserve-and-exception-administration-initial-read-failure).
- [x] Use a matching green card and centered **Reintentar** for recoverable administration reads. [Shared administration retry](review.md#shared-retry-card-for-administration).
- [x] Compare the ten-week exception section with no verifiable Delivery proposal and confirm refresh keeps that state on both clients. [No Delivery proposal](review.md#reserve-administration-without-a-proposed-delivery-schedule).
- [x] Match the cards and wording in reserves and exceptions and check the unavailable and ready-without-exceptions states. [Matching layout](review.md#matching-layout-for-reserves-and-exceptions).
- [x] Compare read-only reserve administration with an inactive member and verify that refresh keeps the disabled actions and pending credit on both clients. [Read-only administration](review.md#reserve-administration-in-read-only-mode).
- [x] Align the read-only notice and both outlined disabled actions, and verify that the shorter **Aplicar estado** label still opens the form when editing is available. [Read-only polish](review.md#matching-read-only-notice-and-outlined-member-actions).
- [x] Use the existing neutral sold-out button fill for both disabled membership actions in light and dark appearance. [Neutral disabled fill](review.md#neutral-fill-for-disabled-membership-actions).
- [x] Compare a reinstated member with a rotation update pending publication and active reserves. [Reinstatement](review.md#reinstated-member-awaiting-publication).
- [x] Match the rotation publication notice and show each active reserve's entry date and time on both clients. [Notice and entry dates](review.md#shared-publication-notice-and-reserve-entry-dates).
- [x] Compare the member card after a permanent departure, including finalized reserves and cancelled credits. [Recorded departure](review.md#member-card-after-permanent-departure).
- [x] Align the recorded-departure status and show each turn type's credit counts in rows with trailing values. [Matching credit rows](review.md#matching-recorded-departure-and-credit-rows).
- [x] Compare a rejected membership update after a revision change and verify that refresh restores the member without another command. [Revision conflict](review.md#rejected-membership-update-after-a-revision-change).
- [x] Match the green member-update notice with centered **Actualizar** and verify that it restores the updated member card without resubmitting the change. [Shared notice](review.md#shared-notice-when-member-data-changes).
- [x] Compare the updated member card after **Aplicar estado** succeeds and verify both reserves appear automatically with the pending publication notice. [Successful member update](review.md#member-card-after-applying-status-successfully).
- [x] Capture the member status confirmation for Beatriz on both platforms. [Member status confirmation](review.md#member-status-confirmation-baseline-on-27-november).
- [x] Style the member status confirmation with the shared title and centered button, and use each platform's requested close position. [Confirmation polish](review.md#member-status-confirmation-polish-on-27-november).
- [x] Show the member name, account status and matching explanation in the iOS medium sheet and Android dialog. [Paired confirmation](review.md#shared-member-status-confirmation-copy-on-27-november).
- [x] Put the iOS sheet title beside the close X and place the confirmation content directly on the sheet surface. [Paired layout](review.md#member-status-sheet-header-and-layout-on-27-november).
- [x] Capture the initial permanent departure confirmation for the same inactive member on both platforms. [Permanent departure baseline](review.md#permanent-departure-form-baseline-on-27-november).
- [x] Apply the member status confirmation style to the permanent departure form, with a large iOS sheet and a themed Android dialog. [Permanent departure polish](review.md#permanent-departure-form-polish-on-27-november).
- [x] Show a matching permanent-departure warning, require a reason and use one destructive confirmation action on both platforms. [Single confirmation](review.md#single-permanent-departure-confirmation-on-27-november).
- [x] Capture the ten-week spacing exception form with the same proposal and shift pair on both platforms. [Spacing exception baseline](review.md#spacing-exception-form-baseline-on-27-november).
- [x] Apply the Coverage confirmation style and match the spacing exception title, warning, and date and round presentation. [Spacing exception polish](review.md#spacing-exception-form-polish-on-27-november).
- [x] Compare the result after authorizing the last pending ten-week exception and verify the automatic refresh and separate publication step. [Spacing authorization result](review.md#result-after-authorizing-the-last-ten-week-exception).
- [x] Compare the unconfirmed exception authorization and verify that an explicit retry keeps the original operation and exact pair, with a single authorization effect. [Unconfirmed spacing authorization](review.md#exception-authorization-without-a-response).
- [x] Show only **Envío sin confirmar** in the pending administration view and match the centered **Reintentar** to the width of **Actualizar** on both apps. [Matching pending card and retry width](review.md#matching-pending-card-and-retry-width).
- [x] Compare the failed administration reload after successful exception authorization and verify that refresh restores the list without repeating the command. [Read failure after authorization](review.md#administration-reload-fails-after-authorizing-an-exception).
- [x] Match **Excepción autorizada** and **No se pudo actualizar la lista** in the green card and verify the centered **Actualizar** recovers the list without repeating the authorization. [Shared authorization confirmation](review.md#shared-confirmation-when-the-authorized-exception-list-cannot-reload).
- [x] Compare the rejection when the Delivery proposal changes during exception authorization and ensure refresh loads the new pair without repeating the command. [Changed Delivery proposal](review.md#exception-authorization-rejected-after-a-proposal-change).
- [x] Match the green proposal-change notice with centered **Actualizar** and verify that the card action loads the new proposal without resubmitting the authorization. [Shared proposal-change notice](review.md#shared-notice-when-the-delivery-proposal-changes).
- [x] Capture the planning settings form before and after entering matching Delivery and Market years, and open and dismiss its preview confirmation on both platforms. [Planning baseline](review.md#shift-planning-settings-baseline-on-27-november).
- [x] Keep the planning season labels visible and use a matching centered **Previsualizar** action and disabled style. [Planning settings polish](review.md#shift-planning-settings-polish-on-27-november).
- [x] Use the shared Regüerta dialog and match the action widths, order and accessibility stacking for the joint preview confirmation. [Preview confirmation polish](review.md#joint-planning-confirmation-polish-on-27-november).
- [x] Capture the completed joint planning preview with matching seasons and counts, before preparing a candidate. [Completed preview baseline](review.md#completed-planning-preview-baseline-on-27-november).
- [x] Capture and dismiss the preparation confirmation for the same completed preview on both platforms. [Prepare proposal confirmation baseline](review.md#prepare-proposal-confirmation-baseline-on-27-november).
- [x] Match the preparation confirmation to the joint preview dialog and verify action layout and cancellation at standard and accessibility text sizes. [Prepare proposal confirmation polish](review.md#prepare-proposal-confirmation-polish-on-27-november).
- [x] Capture the completed private proposal on both platforms with matching seasons, shift counts and assignees. [Prepared proposal baseline](review.md#prepared-private-proposal-baseline-on-27-november).
- [x] Label the result **Propuesta preparada**, use localized count forms and separate its assignees into readable lines at standard and enlarged text sizes. [Prepared proposal polish](review.md#prepared-private-proposal-polish-on-27-november).
- [x] Capture and dismiss the completion confirmation as an administrator for the same accepted Delivery case on both clients. [Completion confirmation baseline](review.md#coverage-completion-confirmation-baseline-on-27-november).
- [x] Use the shared Regüerta dialog for the coverage completion action and verify layout, dismissal and existing submission guards. [Completion confirmation polish](review.md#coverage-completion-confirmation-polish-on-27-november).
- [x] Capture the same accepted case in **Marcar como no realizada** at empty and valid reason states, then dismiss on both clients. [Not performed baseline](review.md#coverage-not-performed-baseline-on-27-november).
- [x] Apply the **Registrar baja** style to the iOS **Marcar como no realizada** form and verify the medium detent, reason entry and accessibility layout. [Not performed polish](review.md#coverage-not-performed-polish-on-27-november).
- [x] Capture and dismiss **Iniciar selección de reserva** as administrator on the same open Delivery case on both clients. [Start reserve selection baseline](review.md#start-reserve-selection-baseline-on-27-november).
- [x] Use the shared Regüerta dialog to explain the start of selection and verify layout and cancellation at standard and accessibility sizes. [Start reserve selection polish](review.md#start-reserve-selection-polish-on-27-november).
- [x] Compare the initial **Continuar selección** deadline and dismissal on both clients in the same reserve phase. [Continue selection baseline](review.md#continue-reserve-selection-baseline-on-27-november).
- [x] Apply the shared medium Coverage sheet to **Continuar selección** on iOS and verify deadline editing, dismissal and enlarged text. [Continue selection polish](review.md#continue-reserve-selection-polish-on-27-november).
- [x] Match the **Continuar selección** minutes input and expiry summary across both clients and verify the same values and bounds. [Continue selection deadline parity](review.md#continue-selection-deadline-parity-on-27-november).
- [x] Compare the administrator's pending reserve offer on both clients with the same roles, deadline and available action. [Pending reserve offer baseline](review.md#administrative-reserve-offer-baseline-on-27-november).
- [x] Align the administrative offer details and destructive action across both clients and verify reachability at standard and enlarged text sizes. [Pending reserve offer polish](review.md#administrative-reserve-offer-polish-on-27-november).
- [x] Compare and dismiss **Cerrar oferta caducada** on both clients for the same expired reserve offer. [Expired offer confirmation baseline](review.md#expired-reserve-offer-confirmation-baseline-on-27-november).
- [x] Distinguish offer expiry from request cancellation and verify the shared **Cerrar oferta** copy and live transition on both clients. [Expired offer polish](review.md#expired-reserve-offer-polish-on-27-november).
- [x] Match the two expired offer action widths and use the shared Regüerta dialog. Verify dismissal and the standard and enlarged text layouts on both clients. [Expired offer dialog](review.md#expired-reserve-offer-dialog-and-action-widths-on-27-november).
- [x] Close the same expired reserve offer offline on both clients and compare the reopened vacancy. [Reopened vacancy](review.md#reopened-vacancy-after-offer-closure-on-27-november).
- [x] Match the administrator's open reserve vacancy layout and action widths and verify the active and expired phase deadlines on both clients. [Reopened vacancy polish](review.md#reopened-reserve-vacancy-polish-on-27-november).
- [x] Compare volunteer registration after exhausting the reserve in the same offline vacancy on both clients. [Volunteer registration](review.md#volunteer-registration-after-reserve-exhaustion-on-27-november).
- [x] Apply the reserve vacancy styling to volunteer registration and compare the timed and enlarged-text action layouts. [Volunteer registration polish](review.md#volunteer-registration-polish-on-27-november).
- [x] Explain the next volunteer offer before **Continuar selección** on both clients and distinguish the timed and closed FIFO signup cases. [Selection guidance](review.md#guidance-before-continuing-volunteer-selection-on-27-november).
- [x] Compare the same open vacancy awaiting the draw after volunteer registration ends. [Draw required detail](review.md#draw-required-after-volunteer-registration-on-27-november).
- [x] Apply the volunteer vacancy styling to the draw-required detail and verify the phase deadline, action widths and enlarged text on both clients. [Draw required polish](review.md#draw-required-detail-polish-on-27-november).
- [x] Compare the draw-required vacancy as a regular member after the volunteer cutoff and check the phase label, cutoff copy and available controls. [Member view of a vacancy awaiting the draw](review.md#member-view-of-a-vacancy-awaiting-the-draw).
- [x] Show **Voluntariado cerrado** with the date and time on a separate line once the displayed volunteer cutoff is reached on both apps. Keep separate offer and phase deadlines. [Closed volunteering cutoff in Coverage](review.md#closed-volunteering-cutoff-in-coverage).
- [x] Compare and dismiss the **Preparar sorteo** confirmation for the same draw-required vacancy. [Prepare draw confirmation](review.md#prepare-draw-confirmation-baseline-on-27-november).
- [x] Use the shared Regüerta dialog for **Preparar sorteo** and verify explanation, dismissal and confirmation guards. [Prepare draw dialog](review.md#shared-prepare-draw-confirmation-on-27-november).
- [x] Compare the vacancy before the stored round is available and once consultation appears on both clients. [Stored round](review.md#stored-round-wait-and-consultation-availability-on-27-november).
- [x] Compare the **Consultar ronda** confirmation on the same saved round. [Consult round confirmation](review.md#consult-round-confirmation-baseline-on-27-november).
- [x] Use the shared Regüerta dialog for **Consultar ronda** and verify the explanation, dismissal and confirmation guards. [Consult round dialog](review.md#shared-consult-round-confirmation-on-27-november).
- [x] Compare the vacancy with a retained draw-service incident on both clients. [Draw service does not respond](review.md#coverage-detail-when-the-draw-service-does-not-respond).
- [x] Present **Consultar ronda** from the active iOS detail and verify that **Volver** preserves the same vacancy and incident. [iOS detail confirmation](review.md#presenting-consultar-ronda-from-the-ios-detail).
- [x] Compare the same open vacancy after a successful local consultation of the stored round. [Draw order after consultation](review.md#draw-order-after-consultation-on-27-november).
- [x] Align the verified draw detail, action guidance and equal-width buttons across both clients. [Verified draw polish](review.md#verified-draw-detail-polish-on-27-november).
- [x] Compare administrative resolution on the same case after exhausting the verified draw order. [Administrative resolution](review.md#administrative-resolution-after-draw-exhaustion-on-27-november).
- [x] Align the administrative resolution detail and use the one-line **Ofrecer cobertura** action on both clients. [Administrative resolution polish](review.md#administrative-resolution-detail-polish-on-27-november).
- [x] Compare the pending assignment after the draw window is found to be too short and dismiss the local administrative offer form on both clients. [Draw window too short](review.md#pending-assignment-when-the-draw-window-is-too-short).
- [x] Compare the administrative offer form with the same empty fields and expiry on both clients. [Administrative offer form](review.md#administrative-coverage-offer-form-baseline-on-27-november).
- [x] Reuse the Coverage form controls and align the recipient, reason, response window and confirmation in **Ofrecer cobertura**. [Administrative offer polish](review.md#administrative-coverage-offer-form-polish-on-27-november).
- [x] Compare **Ofrecer cobertura** with no eligible recipients on both clients and verify that the X returns to the same vacancy. [Offer form without eligible members](review.md#administrative-offer-form-without-eligible-members).
- [x] Improve the empty Android member selector contrast and widen **Confirmar** on both clients while keeping both controls disabled with no eligible recipients. [Readable empty selector and wider confirmation](review.md#readable-empty-selector-and-wider-offer-confirmation).
- [x] Compare the pending administrative offer detail after the same offline offer on both clients. [Pending administrative offer](review.md#pending-administrative-coverage-offer-on-27-november).
- [x] Match the field order and historical volunteer deadline in the pending administrative offer detail, with the same centered cancellation. [Pending offer polish](review.md#pending-administrative-coverage-offer-polish-on-27-november).
- [x] Compare the same pending offer from the recipient's account on both clients. [Recipient's view](review.md#administrative-coverage-offer-recipient-baseline-on-28-november).
- [x] Reuse the offer detail layout and match the recipient's response buttons on both clients. [Recipient polish](review.md#administrative-coverage-offer-recipient-polish-on-28-november).
- [x] Compare the acceptance confirmation for the same offer and verify that going back keeps it pending. [Acceptance confirmation baseline](review.md#coverage-acceptance-confirmation-baseline-on-28-november).
- [x] Present **Aceptar cobertura** in the shared Regüerta dialogue with matching copy and actions. [Shared acceptance dialogue](review.md#shared-coverage-acceptance-dialogue-on-28-november).
- [x] Compare **Rechazar oferta** on both clients and verify that going back preserves the pending offer. [Rejection confirmation baseline](review.md#coverage-rejection-confirmation-baseline-on-28-november).
- [x] Present **Rechazar oferta** in the shared Regüerta dialogue with matching explanation and actions. [Shared rejection dialogue](review.md#shared-coverage-rejection-dialogue-on-28-november).
- [x] Compare the accepted assignment from the substitute's account after the same offline acceptance on both clients. [Accepted coverage baseline](review.md#accepted-administrative-coverage-member-baseline-on-28-november).
- [x] Highlight the substitute and align the context shown after acceptance on both clients. [Accepted coverage polish](review.md#accepted-administrative-coverage-detail-polish-on-28-november).
- [x] Compare the completed assignment from the substitute's account and verify the pending credit in the overview. [Completed coverage baseline](review.md#completed-administrative-coverage-member-baseline-on-28-november).
- [x] Reuse the accepted assignment layout and match the status and historical labels for **Cobertura realizada**. [Completed coverage polish](review.md#completed-administrative-coverage-detail-polish-on-28-november).
- [x] Compare the same **No realizada** outcome from the substitute's account on both clients. [Unperformed coverage baseline](review.md#unperformed-administrative-coverage-member-baseline-on-28-november).
- [x] Match the status, assigned member and historical labels in **Cobertura no realizada**. [Unperformed coverage polish](review.md#unperformed-administrative-coverage-detail-polish-on-28-november).
- [x] Compare the administrator's cancelled case and its available resume action on both clients. [Cancelled coverage baseline](review.md#cancelled-administrative-coverage-detail-baseline-on-28-november).
- [x] Match the cancelled detail style and shorten its action to **Reabrir solicitud** on both clients. [Cancelled coverage polish](review.md#cancelled-administrative-coverage-detail-polish-on-28-november).
- [x] Compare the empty **Reabrir solicitud** form and verify dismissal on both clients. [Reopen form baseline](review.md#reopen-coverage-request-form-baseline-on-28-november).
- [x] Match **Reabrir solicitud** to the shared Coverage form, with a close icon and centered confirmation. [Reopen form polish](review.md#reopen-coverage-request-form-polish-on-28-november).
- [x] Verify that reopening returns to the existing administrative vacancy on both clients. [Reopened request](review.md#reopened-coverage-request-detail-on-28-november).
- [x] Compare the saved-round outage detail from the same synthetic coverage notice on both clients. [Round outage baseline](review.md#saved-draw-round-provider-outage-baseline-on-28-november).
- [x] Compare the unconfirmed absence report and its retry action on both clients. [Unconfirmed absence baseline](review.md#unconfirmed-absence-submission-baseline-on-28-november).
- [x] Match the unconfirmed submission card, progress and shorter retry action on both clients. [Unconfirmed feedback polish](review.md#unconfirmed-coverage-submission-feedback-polish-on-28-november).
- [x] Compare the warning after access is rejected while confirming the same coverage offer on both clients. [Access rejection baseline](review.md#coverage-acceptance-after-access-rejection-on-28-november).
- [x] Present the rejected acceptance in the shared feedback card and center the primary **Entrar** button at half the width of both rehearsal forms. [Access rejection polish](review.md#shared-coverage-rejection-card-and-centered-sign-in-on-28-november).
- [x] Compare the persistent result after the same joint planning preview fails in Settings on both clients. [Failed planning preview baseline](review.md#failed-joint-planning-preview-baseline-on-28-november).
- [x] Use a matching feedback card that explains known failed previews and the next available action in both apps. [Failed planning preview polish](review.md#failed-planning-preview-feedback-polish-on-28-november).
- [x] Compare the same queued and processing preview states in Settings on both clients. [Planning progress baseline](review.md#joint-planning-preview-in-progress-baseline-on-28-november).
- [x] Show a matching **Previsualización en curso** card and block another preview until the tracked request reaches a terminal result. [Planning progress polish](review.md#joint-planning-preview-in-progress-polish-on-28-november).
- [x] Compare Settings during and after a board refresh following the same simulated activation. [Board refresh baseline](review.md#board-refresh-after-simulated-planning-activation-baseline-on-28-november).
- [x] Show a matching **Actualizando turnos** card and disable planning confirmation until the active board read finishes. [Board refresh polish](review.md#board-refresh-feedback-polish-on-28-november).
- [x] Present a paired capture of the terminal activation result after the board read. [Activation result baseline](review.md#planning-activation-result-after-the-board-refresh-baseline-on-28-november).
- [x] Present **Turnos actualizados** in the same feedback card on both clients after a successful board read, and distinguish a completed activation with the update still pending. [Activation result polish](review.md#completed-board-update-feedback-polish-on-28-november).
- [x] Compare the empty admitted Coverage overview from Turnos, including its normal header, refresh and available absence action. [Empty Coverage baseline](review.md#empty-coverage-overview-from-shifts-baseline-on-28-november).
- [x] Reduce the iOS title-to-action gap and match the cards for empty requests and notices on both clients. [Empty Coverage polish](review.md#empty-coverage-cards-and-header-spacing-polish-on-28-november).
- [x] Compare the populated Coverage notice and verify that it opens the corresponding pending offer in both clients. [Coverage notice comparison](review.md#coverage-notice-from-the-normal-overview-baseline-on-28-november).
- [x] Use the shared compact card style and label the notice for the member's current pending offer **Ver oferta** in both clients. [Pending offer notice](review.md#compact-pending-offer-notice-on-28-november).
- [x] Verify that the substitute's notice opens the completed coverage detail in both clients. [Completed coverage notice](review.md#opening-the-notice-for-a-completed-coverage).
- [x] Compare the failure to open a Coverage notice and check that refreshing and reopening the same notice recovers its detail in both clients. [Coverage notice failure](review.md#failure-when-opening-a-coverage-notice).
- [x] Show the shared error dialog over the retained Coverage list and verify that closing it allows a direct retry from the same notice in both clients. [Coverage notice error dialog](review.md#error-dialog-for-opening-a-notice-from-the-list).
- [x] Compare a pending offer and a completed coverage notice in the same list and verify their respective details on both clients. [Two coverage notices](review.md#a-pending-offer-and-a-completed-coverage-notice-together).
- [x] On iOS, return from a notice detail with one overview read and no extra notice read. [Return from a coverage notice](review.md#refreshing-only-the-list-when-returning-from-a-notice).
- [x] Compare an offer accepted elsewhere after refreshing the open notice detail on both clients. [Refreshing an accepted offer](review.md#refreshing-a-notice-after-the-offer-was-accepted-elsewhere).
- [x] Compare the error and a successful retry after refreshing an already-open Coverage detail. [Coverage detail refresh failure](review.md#failure-while-refreshing-an-open-coverage-detail).
- [x] Retain the detail behind the shared error dialog and allow a retry from the toolbar when the dialog closes. [Keeping the coverage detail visible](review.md#keeping-a-coverage-detail-visible-after-a-failed-refresh).
- [x] Compare the screen shown when refreshing an open Coverage detail after access is withdrawn. [Coverage access withdrawn](review.md#refreshing-an-open-coverage-detail-after-access-is-withdrawn).
- [x] Use the same card with refresh disabled and back navigation available in both clients when Coverage access is withdrawn. [Shared access card](review.md#shared-card-when-coverage-access-is-withdrawn).
- [x] Compare **Cambiar día de reparto** in Settings with the same original week and draft day in both clients. [Delivery calendar comparison](review.md#change-delivery-day-from-settings-baseline-on-28-november).
- [x] Use the Regüerta surface in the Android editor and put the iOS save icon in the toolbar above the compact week selector. [Delivery calendar polish](review.md#delivery-calendar-editor-polish-on-28-november).
- [x] Restore the iOS week wheel with the app's Cabin Sketch typography. [Delivery calendar wheel](review.md#native-ios-delivery-week-wheel-on-28-november).
- [x] Compare the initial Coverage load error and verify toolbar refresh recovers the overview on both clients. [Coverage load failure](review.md#initial-coverage-load-failure-baseline-on-28-november).
- [x] Compare the loading indicator when entering Coverage and verify that the overview appears when the initial read completes. [Initial Coverage load](review.md#initial-loading-state-when-entering-coverage).
- [x] Center the indicator and loading label in the green card on both clients, including with enlarged text. [Centered Coverage loading card](review.md#centered-loading-card-in-coverage).
- [x] Show a matching Coverage load failure card and centered overview retry on both clients. [Coverage load error polish](review.md#shared-coverage-read-failure-card-on-28-november).
- [x] Place the Coverage load error on the screen surface and center **Reintentar** at half the screen width on both clients. [Coverage load error layout](review.md#coverage-load-error-layout-follow-up-on-28-november).
- [x] Increase the gap above **Reintentar** on both clients and align the iOS load error heading with the list margin. [Coverage load error spacing](review.md#coverage-load-error-spacing-and-alignment-on-28-november).
- [x] Compare the effective day on the Delivery board and the swap form after applying a local calendar exception. [Delivery board exception](review.md#delivery-board-with-a-calendar-exception-on-28-november).
- [x] Compare the pending personal assignments summary with both Delivery rows visible in the regular Turnos route. [Pending personal shifts](review.md#personal-shifts-pending-with-a-populated-board-on-28-november).
- [x] Compare a cancelled swap in recent activity and confirm the original Delivery shift remains assigned. [Cancelled swap](review.md#cancelled-shift-swap-history-on-28-november).
- [x] Compare the rejection when cancelling the member's open shift swap and verify the request remains visible and actionable. [Rejected swap cancellation](review.md#rejected-cancellation-of-an-open-shift-swap).
- [x] Show the same cancellation error dialog on both apps and keep the open request and **Cancelar** available after dismissal. [Shared cancellation error dialog](review.md#shared-error-dialog-after-a-rejected-cancellation).
- [x] Complete a cancellation from the open request on both clients and verify that **Actividad reciente** shows **Cancelada** while the original assignment remains. [Successful cancellation](review.md#successful-cancellation-from-the-open-shift-swap-card).
- [x] Compare the open request while its cancellation awaits a response and verify that a second tap cannot submit another cancellation. [Cancellation awaiting a response](review.md#open-shift-swap-cancellation-awaiting-a-response).
- [x] Disable the cancellation button and show **Cancelando…** on the request being cancelled in both apps, including at enlarged text sizes. [Disabled Cancelando button](review.md#disabled-cancelando-button-on-both-platforms).
- [x] Reuse the secondary and neutral disabled button fills on outgoing requests in both apps. [Outgoing request button fills](review.md#existing-button-fills-for-the-outgoing-request).
- [x] Compare the screen after an accepted cancellation and failed automatic refresh. Verify that **Reintentar** recovers the cancelled entry with a read only. [Cancellation confirmed before a failed refresh](review.md#shift-swap-cancellation-confirmed-before-a-failed-refresh).
- [x] Show the confirmed cancellation and the unsuccessful refresh in one card with a centered read-only retry. [Cancellation confirmed in the refresh card](review.md#cancellation-confirmed-in-the-refresh-card).
- [x] Compare a stored cancellation whose response is lost and verify that each client can recover the same history entry through a read. [Lost cancellation response](review.md#stored-shift-swap-cancellation-with-a-lost-response).
- [x] Present an unconfirmed cancellation in a shared dialog and let **Comprobar** check its state with a read only. [Shared unconfirmed cancellation dialog](review.md#shared-dialog-for-a-cancellation-without-confirmation).
- [x] Expand the iOS history card to the available width and match its semantic background in Android. [Cancelled swap card](review.md#cancelled-shift-swap-card-polish-on-28-november).
- [x] Compare both apps after the only candidate declines an open shift-swap request. [Swap after decline](review.md#shift-swap-request-after-the-only-candidate-declines-on-28-november).
- [x] Expand the iOS outgoing card and center the outlined cancellation action on both clients. [Outgoing swap card](review.md#outgoing-shift-swap-card-polish-on-28-november).
- [x] Show the same no-availability status in both clients after all candidates decline and retain the waiting message while replies are pending. [Outgoing swap status](review.md#shift-swap-status-after-all-candidates-decline-on-28-november).
- [x] Match the outgoing card and the outlined cancellation button surfaces on Android to iOS. [Outgoing swap status](review.md#shift-swap-status-after-all-candidates-decline-on-28-november).
- [x] Compare two available members for one exchange request, including each offered date and confirmation button. [Two available members](review.md#shift-swap-with-two-available-members-on-28-november).
- [x] Compare the personal summary, history and both three-member Market rosters after a confirmed reciprocal swap. [Market board after swap](review.md#market-board-after-a-confirmed-swap-on-29-november).
- [x] Compare the pending coverage offer when its case is read-only and confirm that refresh and return are available. [Read-only coverage offer](review.md#read-only-coverage-offer-on-29-november).
- [x] Identify the administrator as the sender of the offer in both case details. [Administrative offer label](review.md#administrative-offer-label-on-29-november).
- [x] Compare the recipient's notice, overview row and detail after the offer deadline. [Expired offer for the recipient](review.md#expired-coverage-offer-from-the-recipient-view-on-29-november).
- [x] Use the same change-request wording and expiry status throughout the Coverage views on both platforms. [Change request wording and expiry](review.md#change-request-wording-and-expiry-on-29-november).
- [x] Keep **oferta** in the short button labels in both clients. [Short Coverage buttons](review.md#short-coverage-button-labels-on-29-november).
- [x] Compare the recipient's reopened vacancy through the original notice after a decline. [Coverage after decline](review.md#coverage-detail-after-the-recipient-declines-on-29-november).
- [x] Use clearer labels for an uncovered shift and pending assignment in both clients. [Uncovered shift labels](review.md#uncovered-shift-and-pending-assignment-labels-on-29-november).
- [x] Compare Turnos during the initial board read and after the same two Delivery assignments arrive. [Initial board load](review.md#initial-shift-board-loading-on-29-november).
- [x] Show one loading message below the shift-type selector in both clients. [Single board loading message](review.md#single-loading-message-in-shifts-on-29-november).
- [x] Compare the populated Reparto board during a held reentry read, switch segments without starting another read, and verify the updated rows after release. [Pending board refresh](review.md#reparto-during-a-pending-refresh-with-previously-loaded-assignments).
- [x] Keep the personal summary and previously loaded rows visible with **Actualizando turnos…** during a refresh, and verify the current board and card action return after the read on both apps. [Visible board while refreshing](review.md#previously-loaded-shifts-stay-visible-during-refresh).
- [x] Compare the initial board read failure, the view after the notice and recovery after reopening. [Initial board read failure](review.md#initial-shift-board-read-failure-on-29-november).
- [x] Show the dedicated board error card and retry in both clients. [Board load failure and retry](review.md#persistent-board-load-failure-and-retry-on-29-november).
- [x] Compare the earlier Reparto assignments and available action below the reload error, then retry and confirm the current dates appear in both apps. [Previously loaded Reparto board](review.md#reparto-retains-its-earlier-assignments-after-a-failed-reload).
- [x] Match the refresh-failure title and cached-data explanation while keeping earlier rows and centered **Reintentar** available in both apps. [Refresh failure notice](review.md#refresh-failure-notice-above-previously-loaded-shifts).
- [x] Compare both empty board segments after a successful read returning no assignments. [Successful empty board](review.md#empty-reparto-and-mercado-after-a-successful-read-on-29-november).
- [x] Omit the upcoming-shifts summary when both board segments are empty. [Empty board without the summary](review.md#empty-board-without-the-personal-summary-on-29-november).
- [x] Compare the draft, feedback and send control after an unconfirmed shift swap. [Unconfirmed swap send](review.md#unconfirmed-shift-swap-send-on-29-november).
- [x] Keep an uncertain shift swap locked for repeat submission and give both clients a read-only status action. [Check an unconfirmed send](review.md#checking-an-unconfirmed-shift-swap-send-on-29-november).
- [x] Compare the notice and editable form when the server definitively rejects a shift-swap send because no eligible members remain. [Definite send rejection](review.md#definitive-shift-swap-send-rejection-on-29-november).
- [x] Use the Regüerta rejection dialog, match the form copy and preserve the editable draft when closing the dialog. [Rejection dialog](review.md#shared-shift-swap-rejection-dialog-on-29-november).
- [x] Compare the history and next assignment from the available member's account after the requester selects someone else. [Unselected member history](review.md#applied-shift-swap-from-the-unselected-member-on-29-november).
- [x] Explain the confirmed result in the history card for both members who exchanged shifts and the member who kept their shift. [Clear history result](review.md#clear-shift-swap-history-result-on-29-november).
- [x] Keep the confirmed exchange and its participants in the history card without a separate reminder. [Confirmed history card](review.md#confirmed-shift-swap-card-without-the-reminder-on-29-november).
- [x] Compare the recipient's screen after offering a shift swap, including the open request and the existing assignments after reopening the board. [After offering a swap](review.md#after-offering-a-shift-swap-on-29-november).
- [x] Compare **Puedo** while the response is pending and verify that neither response button can submit a second command. [Puedo while awaiting acknowledgement](review.md#puedo-while-awaiting-acknowledgement).
- [x] Reuse the pending confirmation style on the pressed **Puedo** or **No puedo** button. Verify equal widths, **Enviando…**, and one response per submission. [Buttons while sending a response](review.md#buttons-while-sending-a-response).
- [x] Use the neutral disabled fill on both response buttons and compare their available and sending appearances on both apps. [Backgrounds for both response buttons](review.md#backgrounds-for-both-response-buttons).
- [x] Use a shared muted green fill for the explicitly gray disabled actions, and the Regüerta outline for Android secondary buttons. Compare the available and sending states in both apps. [Green palette for response buttons](review.md#green-palette-for-response-buttons).
- [x] Show the same Regüerta dialog after acknowledgement of **Puedo** and explain the pending confirmation. [Response recorded dialog](review.md#response-recorded-dialog-after-puedo-on-29-november).
- [x] Compare an acknowledged **Puedo** followed by a failed refresh. Check the dialog, the board after **Entendido** and read-only recovery with **Reintentar**. [Puedo acknowledged before a failed refresh](review.md#puedo-acknowledged-before-a-failed-refresh).
- [x] Keep the **Respuesta registrada** dialog for **Puedo** and use the shared response card as the sole refresh failure feedback after **Entendido**. Verify that **Reintentar** reads without a second response. [Retry card after an acknowledged availability response](review.md#retry-card-after-an-acknowledged-availability-response).
- [x] Compare **Puedo** when the requester has already cancelled the swap, then read the current history without repeating the response. [Puedo after cancellation](review.md#puedo-after-the-requester-cancels-the-swap).
- [x] Show the same **Solicitud cerrada** dialog for both response actions, let **Actualizar** read the board and widen **Puedo** and **No puedo** equally. [Shared dialog and wider response actions](review.md#shared-dialog-and-wider-response-actions).
- [x] Compare **Puedo** when the response is saved before its confirmation is lost. Verify that a read removes the answered request from the recipient's list while it stays open. [Availability saved before confirmation is lost](review.md#availability-saved-before-confirmation-is-lost).
- [x] Use the same Regüerta dialogs for uncertain and verified **Puedo** responses. Let **Comprobar** read once and verify that **Cerrar** does not send the response again. [Shared dialog after lost response confirmation](review.md#shared-dialog-after-lost-response-confirmation).
- [x] Compare **Confirmar** while the exchange is awaiting a response and verify that a second tap does not resubmit it. [Shift-swap confirmation awaiting a response](review.md#shift-swap-confirmation-awaiting-a-response).
- [x] Apply the pending cancellation button style to **Confirmando…** and verify that only the selected candidate shows that status, including candidates sharing a shift. [Button while confirming the exchange](review.md#button-while-confirming-the-exchange).
- [x] Compare **Confirmar** when the selected member's availability has changed. Check that the refresh removes that option and keeps the original assignments. [Confirming when the selected member is no longer available](review.md#confirming-when-the-selected-member-is-no-longer-available).
- [x] Present **Socio no disponible** in the shared dialog with a read-only **Actualizar** action and widen the centered **Confirmar** and **Cancelar** controls. [Shared dialog and wider requester actions](review.md#shared-dialog-and-wider-requester-actions).
- [x] Compare **Confirmar** after the offered shift is reassigned while **Puedo** remains saved. Check the option after one board refresh and verify that no exchange is applied. [Confirming after the offered shift is reassigned](review.md#confirming-after-the-offered-shift-is-reassigned).
- [x] Remove the unavailable confirmation option on both apps, show **Turno no disponible**, and refresh the board without trying the exchange again. Keep the open request manageable when the last available option is removed. [Shared dialog after a confirmation with changed assignments](review.md#shared-dialog-after-a-confirmation-with-changed-assignments).
- [x] Compare **Confirmar** when the requester has already cancelled on another device. Record the rejection feedback, whether the old option remains actionable, and how the cancelled entry becomes visible without an exchange. [Confirming after the requester cancels on another device](review.md#confirming-after-the-requester-cancels-on-another-device).
- [x] Remove the options for a closed request, refresh Turnos automatically, and show **Solicitud cancelada** in the Regüerta dialog when the read confirms the cancellation. Verify that stale reads cannot restore **Confirmar** and that an already applied exchange still shows **Cambio confirmado**. [Shared dialog after confirming a cancelled request](review.md#shared-dialog-after-confirming-a-cancelled-request).
- [x] Compare the native **Cambio confirmado** dialog and updated board when the exchange was already applied on another device before **Confirmar**. Verify automatic read-back and passive dismissal. [Confirming after the exchange was applied on another device](review.md#confirming-after-the-exchange-was-applied-on-another-device).
- [x] Compare **Confirmar** after an offered Delivery shift becomes ineligible at the 14-day cutoff. Check the feedback and availability of the action after a fresh read. [Confirming after a Delivery offer falls inside the 14-day cutoff](review.md#confirming-after-a-delivery-offer-falls-inside-the-14-day-cutoff).
- [x] Remove expired offers and protect against stale confirmation taps, show **Turno fuera de plazo** with the Delivery threshold, and verify that the automatic read and **Entendido** make no further submission. [Shared dialog after the offered shift passes its cutoff](review.md#shared-dialog-after-the-offered-shift-passes-its-cutoff).
- [x] Compare the Market **Turno fuera de plazo** dialog and the open request after the offered shift starts. Verify that the automatic read removes **Confirmar** and preserves the original assignments on both apps. [Market offer after the offered shift starts](review.md#market-offer-after-the-offered-shift-starts).
- [x] Compare the remaining Market offer after another offer from the same member expires. Verify that only the later date keeps **Confirmar** available. [Another Market date remains available](review.md#another-market-date-remains-available).
- [x] Confirm the remaining Market offer and compare the resulting dialog and board on both apps. Verify that the expired shift keeps its team. [Confirming the remaining Market offer](review.md#confirming-the-remaining-market-offer).
- [x] Compare the same applied Market exchange from Ana's account. Verify the 25 September confirmation, the unchanged 11 September assignment and dismissal across reentry in both apps. [Market confirmation from Ana's account](review.md#market-confirmation-from-anas-account).
- [x] Preserve the selected Turnos segment on Android reentry in the same session. Verify both segments and the fresh-session **Reparto** default. [Selected segment on Android reentry](review.md#selected-segment-on-android-reentry).
- [x] Compare the **Solicitar cambio** action for a same-day Market shift that has started and for a future Market shift with aligned clocks. [Requesting a Market swap after the shift starts](review.md#requesting-a-market-swap-after-the-shift-starts).
- [x] Remove the Android **Solicitar cambio** action at the start while Turnos remains open and reject a stale tap before opening the form. Verify that a future shift can still be selected. [Android removes the request action at the start time](review.md#android-removes-the-request-action-at-the-start-time).
- [x] Remove **Solicitar cambio** on the open iOS board at the effective start. Verify that the row and selected segment remain visible, future shift forms still open, and **Ver estado** stays available. [iOS removes the request action at the start time](review.md#ios-removes-the-request-action-at-the-start-time).
- [x] Compare an open Market swap form when the shift starts before **Enviar solicitud**. Record the feedback, command attempts and whether a request was saved on both apps. [Submitting an open form after the Market shift starts](review.md#submitting-an-open-form-after-the-market-shift-starts).
- [x] Show **El turno ya ha pasado** and disable **Enviar solicitud** when an open form reaches the effective start. Verify on both platforms that a stale tap at the exact start calls no create command and preserves the draft and any earlier submission status. [Open form disables submission at the shift start](review.md#open-form-disables-submission-at-the-shift-start).
- [x] Compare **Te piden cambio** when one of the recipient's two Market shifts has started. Check the visibility and response controls on both cards without answering. [Received Market swap after one candidate shift starts](review.md#received-market-swap-after-one-candidate-shift-starts).
- [x] Remove the exact started option from **Te piden cambio** on both clients, keep the later option available and verify that neither response can dispatch at the effective start or later. [Started candidate shift leaves Te piden cambio](review.md#started-candidate-shift-leaves-te-piden-cambio).
- [x] Compare **Tus solicitudes** with an unanswered Market request as the original shift starts. Capture the status and **Cancelar** while the board stays open and after returning in the same session. [Unanswered Market request after the original shift starts](review.md#unanswered-market-request-after-the-original-shift-starts).
- [x] Update **Tus solicitudes** at the effective start without reentering Turnos. Verify the unchanged request and enabled **Cancelar** in both apps. [Tus solicitudes updates at the effective start](review.md#tus-solicitudes-updates-at-the-effective-start).
- [x] Compare **Socios disponibles** when an original Market shift starts with a future offer already saved. Check **Confirmar** in the open visit and the status and action after reentry. [Market offer visible after the original shift starts](review.md#market-offer-visible-after-the-original-shift-starts).
- [x] Move the exact started request to **Tus solicitudes** without reentry and keep **Cancelar**. Verify that a stale or queued confirmation sends no apply command at the effective start or later. [Market offer leaves Socios disponibles at the original start](review.md#market-offer-leaves-socios-disponibles-at-the-original-start).
- [x] Compare **Te piden cambio** when the original Market shift starts and the recipient's shift is still upcoming. Check **Puedo** and **No puedo** before and after reentry without answering. [Received Market swap after the original shift starts](review.md#received-market-swap-after-the-original-shift-starts).
- [x] Remove a request from **Te piden cambio** at its original shift's effective start. Verify that a stale or queued **Puedo** or **No puedo** issues no command and other requests remain visible. [Received Market swap leaves Te piden cambio at the original start](review.md#received-market-swap-leaves-te-piden-cambio-at-the-original-start).
- [x] Compare **Cancelar** on the open Market request after the original shift has started. Verify the **Cancelada** history entry and both unchanged assignments after read-back. [Cancelling a Market request after the original start](review.md#cancelling-a-market-request-after-the-original-start).
- [x] Compare the cancelled Market request from Ana's account. Verify the **Actividad reciente** entry and the available action for her 18 September assignment. [Cancelled Market request from the candidate's account](review.md#cancelled-market-request-from-the-candidates-account).
- [x] Open **Ver estado** after the original Market shift starts. Compare the saved reason, disabled send action and available check action in both apps. [Unconfirmed Market submission after the original shift starts](review.md#unconfirmed-market-submission-after-the-original-shift-starts).
- [x] Use **Estado de la solicitud** when entering through **Ver estado** on both clients. Verify the retained reason, read-only check and absence of send copy and actions, plus the normal form for a new request. [Read-only submission status](review.md#read-only-submission-status).
- [x] Compare **Comprobar envío** when a request is found after the original Market shift starts. Check the result and the board on return and after its next read. [Open request found after the Market shift starts](review.md#open-request-found-after-the-market-shift-starts).
- [x] Show **Solicitud encontrada** on both clients and refresh Turnos when leaving the status screen on iOS. Check **Tus solicitudes** on the first return, with no repeat send or check. [Found submission and refreshed board](review.md#found-submission-and-refreshed-board).
- [x] Compare a failed Turnos refresh after **Solicitud encontrada**. Verify that cached Mercado rows remain visible and **Reintentar** retrieves the open request. [Failed board refresh after finding the request](review.md#failed-board-refresh-after-finding-the-request).
- [x] Compare **Tus solicitudes** with one started shift and one future Market shift. Verify the distinct statuses and both cancellation actions. [Two open Market requests after one shift starts](review.md#two-open-market-requests-after-one-shift-starts).
- [x] Align the height and **Cancelar** actions of outgoing request cards on both clients. Check the mixed statuses at standard and enlarged text sizes. [Aligned outgoing request cards](review.md#aligned-outgoing-request-cards).
- [x] Cancel the started request from the two-card Mercado carousel and compare the remaining request and history entry. [Cancelling one of two open Market requests](review.md#cancelling-one-of-two-open-market-requests).
- [x] Compare the same open and cancelled Mercado requests from Ana's account. Verify the response actions for 25 September and the passive history card for 11 September. [Open and cancelled Market requests from Ana's account](review.md#open-and-cancelled-market-requests-from-anas-account).
- [x] Compare **Respuesta registrada** after Ana answers **Puedo** for 25 September and verify the board after **Entendido**. [Availability response alongside a cancelled Market request](review.md#availability-response-alongside-a-cancelled-market-request).
- [x] Compare Marta's **Socios disponibles** card for Ana's 18 September offer alongside the cancelled 11 September entry. [Available candidate alongside a cancelled Market request](review.md#available-candidate-alongside-a-cancelled-market-request).
- [x] Confirm Ana's offer and compare the result and updated board with the cancelled 11 September entry. [Confirmed exchange alongside a cancelled Market request](review.md#confirmed-exchange-alongside-a-cancelled-market-request).
- [x] Compare the resulting confirmation and Mercado summary from Ana's account with the cancelled request still in history. [Confirmed exchange and cancelled history from Ana's account](review.md#confirmed-exchange-and-cancelled-history-from-anas-account).
- [x] Compare **Confirmar** after the offered member's account is deactivated. Record the rejection feedback and check the option after reopening Turnos. [Confirming after the offered member is deactivated](review.md#confirming-after-the-offered-member-is-deactivated).
- [x] Remove the selected member's options for the same request, refresh Turnos automatically and show the shared **Socio no disponible** dialog. Verify that **Entendido** dismisses it without a read or a submission. [Shared dialog after an inactive-participant rejection](review.md#shared-dialog-after-an-inactive-participant-rejection).
- [x] Compare **Confirmar** after the requested shift has passed while the offer still meets the deadline. Record the feedback and check the option after reopening Turnos. [Confirming after the requested shift has passed](review.md#confirming-after-the-requested-shift-has-passed).
- [x] Remove all confirmation options for an original shift in the past, refresh Turnos automatically and show the shared **El turno ya ha pasado** dialog. Keep the open request cancellable and verify that **Entendido** is passive. [Shared dialog after the requested shift has passed](review.md#shared-dialog-after-the-requested-shift-has-passed).
- [x] Compare **Confirmar** when the exchange is applied and the response is lost. Verify that a read shows the new shift and that **Entendido** makes no repeat submission. [Exchange applied before its confirmation is lost](review.md#exchange-applied-before-its-confirmation-is-lost).
- [x] Replace the lost-confirmation notice with the same Regüerta dialog on both apps. Verify read-only recovery, a single **Cambio confirmado** dialog and an updated board after **Entendido**. [Shared dialogs for uncertain exchange confirmation](review.md#shared-dialogs-for-uncertain-exchange-confirmation).
- [x] Compare **Cancelar** on a stale open request after the exchange has been applied on another device. Verify the feedback and read-back of the exact request on both apps. [Cancelling after the exchange was applied on another device](review.md#cancelling-after-the-exchange-was-applied-on-another-device).
- [x] Remove the stale cancellation card, refresh Turnos automatically and show the same **Cambio confirmado** dialog after verifying the applied request on both apps. Verify that **Entendido** and read-back do not repeat the cancellation. [Automatic read after attempting to cancel an applied exchange](review.md#automatic-read-after-attempting-to-cancel-an-applied-exchange).
- [x] Compare **Cancelar** when the same swap has already been cancelled on another device. Verify the **Solicitud cancelada** dialog and **Actividad reciente** on both apps. [Cancelling a request already cancelled elsewhere](review.md#cancelling-a-request-already-cancelled-elsewhere).
- [x] Compare the closed-request dialog, cached board and read-only retry when the automatic read after **Cancelar** fails on both apps. [Closed request with a failed automatic read](review.md#closed-request-with-a-failed-automatic-read).
- [x] Compare an acknowledged exchange with a failed board refresh and verify read-only recovery. [Exchange acknowledged before a failed refresh](review.md#exchange-acknowledged-before-a-failed-refresh).
- [x] Use only the **Reintentar** card for a failed refresh after an acknowledged exchange. Verify that **Entendido** returns to the updated board without restoring the lower notice. [Retry card after an acknowledged exchange](review.md#retry-card-after-an-acknowledged-exchange).
- [x] Compare the recipient's board after **No puedo** while another member can still answer. [After declining a swap](review.md#after-declining-a-shift-swap-on-29-november).
- [x] Compare the notice and list recovery when **No puedo** is saved before its acknowledgement is lost. [No puedo saved before confirmation is lost](review.md#no-puedo-saved-before-confirmation-is-lost).
- [x] Refresh automatically after an unacknowledged **No puedo** on both apps, keep both response actions locked while uncertain, and share the **Puedo** dialog with a read-only **Comprobar**. [Shared check for an unacknowledged decline](review.md#shared-check-for-an-unacknowledged-decline).
- [x] Compare an acknowledged **No puedo** followed by a failed refresh. Check that the answered card leaves the list and **Reintentar** reads without a second response. [No puedo acknowledged before a failed refresh](review.md#no-puedo-acknowledged-before-a-failed-refresh).
- [x] Show the **Respuesta registrada** card as the sole failure feedback after an acknowledged **No puedo**. Verify that **Reintentar** reads without sending another response and that a failed retry preserves the card. [Retry card after an acknowledged decline](review.md#retry-card-after-an-acknowledged-decline).
- [x] Compare the definitive rejection of **No puedo** after the candidate's assigned shift has changed. Check the visible actions after the notice and verify that no response is saved. [Rejection after the candidate's shift is reassigned](review.md#no-puedo-rejected-after-the-candidates-shift-is-reassigned).
- [x] Remove a reassigned candidate's response actions on both apps, show **Turno no disponible** on definitive rejection, and refresh the board without resending the response. Verify that an older read cannot restore the actions. [Shared dialog and board refresh for a reassigned turn](review.md#shared-dialog-and-board-refresh-for-a-reassigned-turn).
- [x] Compare the available-response notification from the requester's Notifications screen on both clients. [Available response notification](review.md#available-shift-swap-response-notification-on-29-november).
- [x] Show the date inside each notification card and match the read and unread surfaces across both clients. [Notification cards](review.md#notification-card-surfaces-and-dates-on-29-november).
- [x] Compare the current shift detail opened from the notification card, including date and Delivery roles. [Notification shift detail](review.md#shift-detail-opened-from-a-notification-on-29-november).
- [x] Add a dedicated chevron button to open and hide the authorized shift in the same notification card. [Notification disclosure](review.md#expand-and-collapse-the-notification-shift-detail-on-30-november).
- [x] Compare the notice and available action when the authorized shift detail fails to load. [Notification detail load failure](review.md#notification-shift-detail-load-failure-on-30-november).
- [x] Show the custom Regüerta dialog for that failure in both clients and verify passive dismissal. [Notification detail error dialog](review.md#notification-detail-error-dialog-on-30-november).
- [x] Compare the dense Market board, the next personal shift and the two personal swap actions across months. [Six-week Market board](review.md#six-week-market-board-on-30-november).
- [x] Open Marta's Market swap form on both clients and compare its copy, keyboard layout and return to the board. [Market swap form](review.md#market-shift-swap-form-on-30-november).
- [x] Compare the confirmation in **Tus solicitudes** and the board selection after a locally acknowledged Market swap request. [Market swap submission](review.md#market-shift-swap-submission-on-30-november).
- [x] Center the two board headings, remove the outer request frame and compare the horizontal cards and their compact cancellation action. [Horizontal shift-swap cards](review.md#horizontal-shift-swap-cards-on-30-november).
- [x] Compare 180 and 200 pt/dp waiting cards at standard text size in both clients. [Width comparison](review.md#comparing-180-and-200-ptdp).
- [x] Apply the selected 180 pt/dp width on both clients and check **Cancelar** with standard and enlarged text. [Selected width](review.md#comparing-180-and-200-ptdp).
- [x] Compare one Market request with two candidate shifts from the recipient's account. [Received Market swap](review.md#market-swap-received-with-two-options-on-30-november).
- [x] Widen the received cards, fit both compact response buttons in one row and match the secondary green surface. [Compact response buttons](review.md#compact-response-buttons-for-received-swaps).
- [x] Show the requester's name above the two shift dates and verify equal button bounds in the wider received cards. [Requester and shift labels](review.md#requester-and-shift-labels-in-received-cards).
- [x] Compare two available Market dates from the same member before choosing either option. [Two dates offered by the same member](review.md#two-dates-offered-by-the-same-member-on-30-november).
- [x] Use a three-line exchange summary and a compact **Confirmar** action in the wider proposal cards. [Three-line exchange summary](review.md#three-line-exchange-summary-for-available-options).
- [x] Compare the selected member's history and board after one of their two Market options is confirmed. [Confirmed Market swap from the selected member](review.md#confirmed-market-swap-from-the-selected-member-on-30-november).
- [x] Show confirmed swaps in the Regüerta dialog and verify the board after **Entendido**. [Custom dialog](review.md#custom-dialog-for-the-confirmed-market-swap).
- [x] Put the participant's new assignment first in the confirmed-swap dialog and remove the reason. [New assignment in the dialog](review.md#new-assignment-in-the-confirmed-swap-dialog).
- [x] Compare the unread broadcast notice after a confirmed shift swap. [Confirmed swap notification](review.md#confirmed-swap-notification-on-30-november).
- [x] Compare the Market date and team in the weekly summary on Home after a confirmed shift swap. [Updated Market team on Home](review.md#updated-market-team-on-home-on-30-november).
- [x] Match the iOS Home order actions to the filled and outlined Android buttons, and tint the Android weekly grid using the secondary surface. [Order buttons and weekly grid](review.md#order-buttons-and-weekly-grid-on-home).
- [x] Compare the previous order opened from **Mi pedido** using the same read-only order on both platforms. [Previous order opened from Home](review.md#previous-order-opened-from-home-on-30-november).
- [x] Apply the secondary Regüerta card surface to the previous order in iOS. [Card background](review.md#card-background-for-the-previous-order-on-ios).
- [x] Compare **Pedidos recibidos** from Home with the same order grouped by product and by member. [Received orders to prepare](review.md#received-orders-to-prepare-on-30-november).
- [x] Compact the Android received-order selector and verify touch bounds and enlarged text. [Compact Android received-orders selector](review.md#compact-android-received-orders-selector).
- [x] Compare the received-order history at entry and its week picker with the same three weeks on both platforms. [Received-order history and week picker](review.md#received-order-history-and-week-picker).
- [x] Keep the title and date range separate in both histories, and align the Android cards, tabs and week picker with the approved style. [History title, cards and week picker](review.md#history-title-cards-and-week-picker).
- [x] Align Android history quantities and the inline week selector, then verify the icon actions and compact iOS week sheet. [Inline week selector and icon actions](review.md#inline-week-selector-and-icon-actions).
- [x] Add the same week-picker heading to both sheets and a labeled Android confirmation button. [Week picker heading and Android confirmation label](review.md#week-picker-heading-and-android-confirmation-label).
- [x] Use the standard sheet close icon and Regüerta primary confirmation button in the Android week picker. [Standard Android week-sheet buttons](review.md#standard-android-week-sheet-buttons).
- [x] Compare the personal order history entered through **Todos mis pedidos** on both platforms. [Personal order history](review.md#personal-order-history-on-30-november).
- [x] Reuse the approved card, title and week-selector style in **Todos mis pedidos** on both platforms. [Shared style for both order histories](review.md#shared-style-for-both-order-histories).
- [x] Use **Mi pedido de la semana** as the title above the selected date range on both platforms. [Weekly personal order title](review.md#weekly-personal-order-title).
- [x] Compare the producer's **Mis productos** catalog with the same products, prices, stock states and actions on both platforms. [Producer product catalog](review.md#producer-product-catalog-on-30-november).
- [x] Show **Añadir producto** in both catalogs and reuse the Android primary button. [Standard add-product button](review.md#standard-add-product-button).
- [x] Compare **Mis productos** after a successful empty read and verify that **Añadir producto** opens the blank editor on both apps. [Empty producer product catalog](review.md#empty-producer-product-catalog).
- [x] Reuse the neutral empty-state card in Android **Mis productos** and recheck the blank editor journey. [Empty producer product catalog](review.md#empty-producer-product-catalog).
- [x] Compare **Mis productos** during loading and verify that the product list replaces the notice when the catalog read completes. [Producer product catalog loading](review.md#producer-product-catalog-loading).
- [x] Reuse the neutral empty-state card for **Cargando productos…** on Android and recheck catalog loading. [Producer product catalog loading](review.md#producer-product-catalog-loading).
- [x] Compare the first producer catalog load failure and verify that reopening **Mis productos** issues another read. [Producer product catalog load failure](review.md#producer-product-catalog-load-failure).
- [x] Show the neutral failure card in **Mis productos** and verify retry and confirmed empty states on both apps. [Producer product catalog load failure](review.md#producer-product-catalog-load-failure).
- [x] Compare the new-product form at the top and bottom in the same producer session on both platforms. [New product form](review.md#new-product-form).
- [x] Align the Android photo, stock and field layout with iOS, and verify matching labels on both platforms. [Compact new product form](review.md#compact-new-product-form).
- [x] Compare the photo source selector in **Añadir producto** and dismiss it without selecting an image. [Product photo source](review.md#product-photo-source).
- [x] Compare the system gallery opened from **Añadir producto** and verify cancellation returns to the editor. [Product photo system picker](review.md#product-photo-system-picker).
- [x] Compare the preview of the same selected product photo before saving on both platforms. [Product photo preview before saving](review.md#product-photo-preview-before-saving).
- [x] Show the Android product photo confirmation in the Regüerta dialog and verify that accepting it preserves the draft. [Android product photo confirmation dialog](review.md#android-product-photo-confirmation-dialog).
- [x] Compare the rejected product photo upload and verify that both editors keep the draft and can open the picker again. [Product photo upload failure](review.md#product-photo-upload-failure).
- [x] Show the same Regüerta photo upload error dialog on both apps and verify that closing it preserves the draft. [Shared product photo upload error dialog](review.md#shared-product-photo-upload-error-dialog).
- [x] Compare the catalog immediately after successfully creating the same local product on iOS and Android. [New product in the catalog after saving](review.md#new-product-in-the-catalog-after-saving).
- [x] Confirm product creation in the same Regüerta dialog on both apps and highlight the new card with the member directory's outline when the dialog closes. [Shared product creation confirmation and outline](review.md#shared-product-creation-confirmation-and-outline).
- [x] Compare the populated **Editar producto** form with the same listing on both platforms. [Editing an existing product](review.md#editing-an-existing-product).
- [x] Compare **Editar producto** for a common-purchase manager and verify the **Compra común** switch and purchase type selector. [Editing a common purchase](review.md#editing-a-common-purchase).
- [x] Compare the feedback when saving an Ecocesta at a price different from another active Ecocesta. Verify that both editors retain the draft and the stored price. [Ecocesta price conflict](review.md#ecocesta-price-conflict).
- [x] Define who can schedule a shared Ecocesta price and when a new rate applies. [Shared Ecocesta price follow-up](review.md#shared-ecocesta-price-follow-up).
- [x] Use the scheduled price in both product editors and checkout, and exercise an edit that preserves a confirmed line's unit price. [Validation](review.md#shared-ecocesta-price-follow-up).
- [x] Compare the administrator’s price form in both apps with the same week, existing rate and draft amount. [Scheduling Ecocesta price in Settings](review.md#scheduling-ecocesta-price-in-settings).
- [x] Present the iOS price form at half height and explain in both apps that the selected week begins a rate that lasts until the next change. [Ecocesta price in a half-height sheet](review.md#ecocesta-price-in-a-half-height-sheet).
- [x] Compare the read-only agreed Ecocesta price in the producer’s existing product editor on both apps. [Agreed Ecocesta price in Editar producto](review.md#agreed-ecocesta-price-in-editar-producto).
- [x] Compare the **Precio programado** confirmation and verify that **Aceptar** returns to **Ajustes** in both apps. [Ecocesta price scheduling confirmation](review.md#ecocesta-price-scheduling-confirmation).
- [x] Compare the initial Ecocesta price sheet when active catalogue prices conflict, and verify that retry does not schedule a price. [Conflicting catalogue prices when opening price settings](review.md#conflicting-catalogue-prices-when-opening-price-settings).
- [x] Show the specific catalogue price conflict notice when loading the price sheet on Android and verify that other errors still show the generic notice. [Shared catalogue price conflict notice](review.md#shared-catalogue-price-conflict-notice).
- [x] Compare progress and disabled controls while scheduling the same Ecocesta price on both apps. [Ecocesta price while saving](review.md#ecocesta-price-while-saving).
- [x] Keep the Android Ecocesta price sheet visible on system Back during a save and verify that Back works again when the sheet is editable. [Android Back during an Ecocesta price save](review.md#android-back-during-an-ecocesta-price-save).
- [x] Present iOS pricing confirmations and errors over the full screen, and compare the response when the selected order week has already opened. [Full-screen Ecocesta price notices and an opened week](review.md#full-screen-ecocesta-price-notices-and-an-opened-week).
- [x] Compare the price sheet when the eligible weeks cannot load and verify that retry requests the weeks again in both apps. [Failure to load Ecocesta price weeks](review.md#failure-to-load-ecocesta-price-weeks).
- [x] Use a compact iOS sheet with the soft green failure card and a wider, centered retry button. Verify that successful retry restores the form. [Failure to load Ecocesta price weeks](review.md#failure-to-load-ecocesta-price-weeks).
- [x] Center retry inside the price failure card on both platforms, following the product catalogue precedent. [Failure to load Ecocesta price weeks](review.md#failure-to-load-ecocesta-price-weeks).
- [x] Compare the expanded **Aplicar desde** selector when weeks cross the year boundary and verify that choosing another week updates the field without scheduling a price. [Ecocesta price week picker across the year boundary](review.md#ecocesta-price-week-picker-across-the-year-boundary).
- [x] Mark the selected Android week in the menu and match the compact date ranges on iOS. [Ecocesta price week picker across the year boundary](review.md#ecocesta-price-week-picker-across-the-year-boundary).
- [x] Compare the price sheet after a successful load with no available weeks. [Ecocesta price with no available weeks](review.md#ecocesta-price-with-no-available-weeks).
- [x] Use the shared green card and a compact iOS sheet for the successful empty result. [Ecocesta price with no available weeks](review.md#ecocesta-price-with-no-available-weeks).
- [x] Compare **Mi carrito** on both platforms after the scheduled Ecocesta price comes into effect. [Scheduled Ecocesta price in Mi carrito](review.md#scheduled-ecocesta-price-in-mi-carrito).
- [x] Make the cart counter compact on Android and round for one digit on iOS. [Cart counter shape and placement](review.md#cart-counter-shape-and-placement).
- [x] Compare **Pedido realizado con éxito** for one Ecocesta at the scheduled price on both platforms. [Order confirmation at the scheduled Ecocesta price](review.md#order-confirmation-at-the-scheduled-ecocesta-price).
- [x] Compare the saved **Mi pedido** summary for one Ecocesta at the scheduled price on both platforms. [Saved Ecocesta order summary](review.md#saved-ecocesta-order-summary).
- [x] Open **Editar pedido** and compare the restored Ecocesta selection on both platforms. [Editing the saved Ecocesta order](review.md#editing-the-saved-ecocesta-order).
- [x] Show the producer name without the commitment label in **Lista de productos** on both platforms. [Ecocesta producer heading](review.md#ecocesta-producer-heading).
- [x] Compare **Mi carrito** for a saved Ecocesta order before making any changes. [Ecocesta cart before editing the saved order](review.md#ecocesta-cart-before-editing-the-saved-order).
- [x] Use **Finalizar pedido** when creating or editing an order on both platforms. [Finalize action in the cart during order edits](review.md#finalize-action-in-the-cart-during-order-edits).
- [x] Compare the confirmation after increasing the quantity of a saved Ecocesta order on both platforms. [Confirmation after editing the Ecocesta order](review.md#confirmation-after-editing-the-ecocesta-order).
- [x] Compare the **Inicio** order status and **Ver/modificar pedido** after the Ecocesta edit. [Home after saving a change to the Ecocesta order](review.md#home-after-saving-a-change-to-the-ecocesta-order).
- [x] Compare the new Ecocesta order in the following week with the existing rate still in effect. [New Ecocesta order in the following week](review.md#new-ecocesta-order-in-the-following-week).
- [x] Compare **Mi carrito** after adding one Ecocesta in the following week. [Cart for the following week's Ecocesta order](review.md#cart-for-the-following-weeks-ecocesta-order).
- [x] Compare confirmation of the following week’s Ecocesta order at the same rate. [Confirmation for the following week’s Ecocesta order](review.md#confirmation-for-the-following-weeks-ecocesta-order).
- [x] Acknowledge and reopen the saved Ecocesta order for the following week in both apps. [Reopening the following week’s saved Ecocesta order](review.md#reopening-the-following-weeks-saved-ecocesta-order).
- [x] Open the following week’s saved Ecocesta order for editing and compare the restored selection. [Editing the following week’s saved Ecocesta order](review.md#editing-the-following-weeks-saved-ecocesta-order).
- [x] Compare the edit cart for the following week’s saved Ecocesta order before making changes. [Unchanged cart for the following week’s saved Ecocesta order](review.md#unchanged-cart-for-the-following-weeks-saved-ecocesta-order).
- [x] Return to the saved order summary when tapping Back from an unchanged confirmed-order edit in the catalogue or cart on both apps. Keep pending edits as local drafts until checkout. [Leaving the order editor without changes](review.md#leaving-the-order-editor-without-changes).
- [x] Compare the confirmation after saving only a pickup change to the Ecocesta order. [Confirmation after changing pickup on a saved Ecocesta order](review.md#confirmation-after-changing-pickup-on-a-saved-ecocesta-order).
- [x] Reopen the Ecocesta order with no pickup and compare the saved summary in both apps. [Saved Ecocesta summary after declining pickup](review.md#saved-ecocesta-summary-after-declining-pickup).
- [x] Show **No recoges la ecocesta** below the affected product in **Mi pedido** on both apps when the saved choice declines pickup. [Pickup notice in the saved Ecocesta summary](review.md#pickup-notice-in-the-saved-ecocesta-summary).
- [x] Compare the saved Ecocesta order and pickup notice in **Mi último pedido** once editing closes. [Consulting the Ecocesta order after editing closes](review.md#consulting-the-ecocesta-order-after-editing-closes).
- [x] Open **Todos mis pedidos** and compare the saved Ecocesta order in weekly history. [The saved Ecocesta order in weekly history](review.md#the-saved-ecocesta-order-in-weekly-history).
- [x] Show the saved no-pickup notice below the Ecocesta line in personal weekly history on both apps. [Pickup notice in weekly Ecocesta history](review.md#pickup-notice-in-weekly-ecocesta-history).
- [x] Compare **Elige semana** from personal order history on both apps and verify that canceling and confirming return to the selected week. [Week picker in personal order history](review.md#week-picker-in-personal-order-history).
- [x] Select a different week from **Elige semana** and compare the resulting saved order and pickup notice on both apps. [Selecting another week in personal order history](review.md#selecting-another-week-in-personal-order-history).
- [x] Align the personal order cards on both apps with the product and sales format on the left and purchased quantity and line subtotal on the right. Verify **1 ud.** in Spanish, enlarged text, and the saved pickup notice. [Two-column personal order cards](review.md#two-column-personal-order-cards).
- [x] Compare the saved weekly order when one of its producers has paused their catalogue and verify the stored lines and amounts are still shown. [Personal order history with a now-paused producer](review.md#personal-order-history-with-a-now-paused-producer).
- [x] Verify that the iOS history displays **1 ud.** as the purchased quantity when its native walkthrough uses the production order-line converter. [Purchased unit in personal order history](review.md#purchased-unit-in-personal-order-history).
- [x] Compare the two Ecocesta pickup choices in the producer's preparation view on both apps. [Ecocesta pickup in orders to prepare](review.md#ecocesta-pickup-in-orders-to-prepare).
- [x] Verify the preparation count in **Por producto** on both apps and compare it with the paid lines in **Por regüertense**. [Ecocesta preparation count by product](review.md#ecocesta-preparation-count-by-product).
- [x] Show **No recoge la ecocesta** under Marta's product in **Pedidos a preparar** on both apps. Count one Ecocesta in **Por producto** for Luis, keep both paid lines and the **26,00 €** total in **Por regüertense**, and preserve the producer's historical totals and quantities. [Paid Ecocestas without pickup in preparation](review.md#paid-ecocestas-without-pickup-in-preparation).
- [x] Compare the empty **Por producto** tab when the only paid Ecocesta is not being collected, and check that **Por regüertense** still shows the line and its total in both apps. [Preparation when nobody is collecting an Ecocesta](review.md#preparation-when-nobody-is-collecting-an-ecocesta).
- [ ] Validate compatible checkout versions and apply the protected Rules before activating the first scheduled price in the target environment. [Data and activation contract](../../../docs-es/requirements/firestore-collections-campos-v1.md#412e-ecocestapricingschedule).
- [x] Disable the editor's primary action until the relevant container and unit selections are valid, including legacy values and bulk products. [Required product editor selections](review.md#required-product-editor-selections).
- [x] Compare the populated bulk product editor on both apps. Verify the weight fields, price label and enabled save action. [Editing a bulk product](review.md#editing-a-bulk-product).
- [x] Label the price **Precio (€/kg)** for bulk products on both apps and fit the Android weight fields on one row when there is room. [Bulk price unit and adaptive Android weight fields](review.md#bulk-price-unit-and-adaptive-android-weight-fields).
- [x] Compare the open **Envase** selector for the same bulk listing. Verify the available options, current selection and dismissal on both apps. [Product container selector](review.md#product-container-selector).
- [x] Mark the selected container inside the Android **Envase** menu and verify that the compact rows show more options when it opens. [Compact Android container selector and selection mark](review.md#compact-android-container-selector-and-selection-mark).
- [x] Compare the open **Unidad** selector for the same packaged product draft. Verify the options, selected value and dismissal on both apps. [Product unit selector](review.md#product-unit-selector).
- [x] Use the app font in the options of **Envase** and **Unidad** on iOS. Verify the chosen value, menu dismissal and access to all choices with enlarged text. [Regüerta typography in the iOS product selectors](review.md#regüerta-typography-in-the-ios-product-selectors).
- [x] Compare the catalog after archiving the same local example product on iOS and Android. [Archived product in the catalog](review.md#archived-product-in-the-catalog).
- [x] Compare **Mis productos** with only an archived listing and verify the notice, the archived card and the available actions in both apps. [Catalog with archived products only](review.md#catalog-with-archived-products-only).
- [x] Require confirmation in the shared dialog before archiving, and visually distinguish archived cards in both catalogs. [Product archive confirmation](review.md#product-archive-confirmation).
- [x] Compare archive failure in both catalogs and verify that the product stays active after a rejected write. [Product archive failure](review.md#product-archive-failure).
- [x] Show the shared error dialog for a rejected product archive and verify that closing it leaves the active product available for another attempt. [Shared product archive error dialog](review.md#shared-product-archive-error-dialog).
- [x] Compare a rejected save in **Editar producto**, including preservation of the draft and the stored catalog product on both apps. [Product edit save failure](review.md#product-edit-save-failure).
- [x] Show the shared error dialog for a rejected product save and verify that closing it preserves the draft and lets the editor retry. [Shared product save error dialog](review.md#shared-product-save-error-dialog).
- [x] Compare the catalog after updating the same existing product and verify the saved value, card highlight and confirmation on both apps. [Catalog after updating a product](review.md#catalog-after-updating-a-product).
- [x] Show the Regüerta **Producto actualizado** dialog after saving an existing product. Verify that **Aceptar** reveals and highlights the updated card on both apps. [Shared product update confirmation and outline](review.md#shared-product-update-confirmation-and-outline).
- [x] Compare the producer's **Modo no disponible** in **Ajustes** while the catalog is active on both platforms. [Producer availability in Settings](review.md#producer-availability-in-settings).
- [x] Compare the initial **Comunidad** screen with the same profiles and signed-in producer on both platforms. [Shared profiles in Comunidad](review.md#shared-profiles-in-comunidad).
- [x] Use the Android app font in the **Comunidad** profile names, compact the cards, and style **Mi perfil** like **Añadir producto**. [Compact Android cards in Comunidad](review.md#compact-android-cards-in-comunidad).
- [x] Compare the empty profile form entered through **Mi perfil** on both platforms. [Empty Mi familia form](review.md#empty-mi-familia-form).
- [x] Use the shared name input, a single description label, a taller iOS description area, and a standard Android save button. [Polished Mi familia form](review.md#polished-mi-familia-form).
- [x] Compare the community carousel opened from the same family card on both platforms. [Community profile carousel](review.md#community-profile-carousel).
- [x] Compare the read-only community profile detail for the same family on both platforms. [Community family profile detail](review.md#community-family-profile-detail).
- [x] Show the family name once in the Android detail header and place the description beneath it. [Single family heading on Android](review.md#single-family-heading-on-android).
- [x] Compare the **Noticias** feed for the same reader and local article on both platforms. [News feed for a member](review.md#news-feed-for-a-member).
- [x] Compare a published **Noticias** card with a loaded illustration, title and full body for the same member on both apps. [Illustrated news article for a member](review.md#illustrated-news-article-for-a-member).
- [x] Compare the member News list containing two illustrated articles and verify that an archived article is excluded. [Member News feed with two illustrated articles](review.md#member-news-feed-with-two-illustrated-articles).
- [x] Reduce the iOS illustration footprint and use smaller Android byline typography in **Noticias**. [Illustration and byline sizing in Noticias](review.md#illustration-and-byline-sizing-in-noticias).
- [x] Compare an archived illustrated News card in the administrator list at enlarged text sizes, including the reachable management actions. [Archived illustrated news with enlarged text](review.md#archived-illustrated-news-with-enlarged-text).
- [x] Float **Nueva noticia** over the Android list and verify the last article can scroll above it at enlarged text size. [Floating create button over the Android News list](review.md#floating-create-button-over-the-android-news-list).
- [x] Compare the empty **Nueva noticia** form in the same local administrator session on both platforms. [Empty news editor](review.md#empty-news-editor).
- [x] Compare the notice when submitting **Nueva noticia** with a title and an empty body, and verify that the draft stays editable. [Required body in the news creation form](review.md#required-body-in-the-news-creation-form).
- [x] Enable **Crear noticia** only with a nonblank title and body on both apps, and verify creation without an illustration. [Create News enabled only for a complete draft](review.md#create-news-enabled-only-for-a-complete-draft).
- [x] Align the news editor title and optional image controls, use the primary Android creation button, and show archive only when editing. [Polished news editor](review.md#polished-news-editor).
- [x] Add space between the title, body and optional image in the news editor. Check the first view on compact Android. [News editor section spacing](review.md#news-editor-section-spacing).
- [x] Compare **Editar noticia** with the same existing article on both platforms and verify that the archive and update controls are reachable. [Editing an existing article](review.md#editing-an-existing-article).
- [x] Use the app font for the iOS news body and let administrators archive or restore an existing article from the toolbar with confirmation. [Archive or restore an article from the editor](review.md#archive-or-restore-an-article-from-the-editor).
- [x] Compare the **Borrar noticia** dialog on both platforms and verify that cancelling leaves the article in the feed. [News deletion confirmation](review.md#news-deletion-confirmation).
- [x] Put **Cancelar** and **Borrar** side by side on Android at standard text size and verify the documented distinction between archiving and deleting. [News deletion dialog actions](review.md#news-deletion-dialog-actions).
- [x] Add archive or restore to administrator news cards and delete to the existing-article editor toolbar. Reuse the two confirmations and verify the navigation after each action. [News actions on cards and in the editor](review.md#news-actions-on-cards-and-in-the-editor).
- [x] Compare the list after confirming **Borrar** on both apps. Verify the selected article disappears, the other article remains and the confirmation is visible. [News list after confirming deletion](review.md#news-list-after-confirming-deletion).
- [x] Show the shared **Noticia eliminada correctamente** dialog after a confirmed deletion. Keep the list visible after closing the dialog, including when the deletion began in the editor. [Shared dialog after news deletion](review.md#shared-dialog-after-news-deletion).
- [x] Compare the failure after confirming **Borrar** on both apps. Verify the article remains in Noticias and the administrator can cancel or retry. [Rejected news deletion](review.md#rejected-news-deletion).
- [x] Replace the confirmation with the shared **No se pudo borrar la noticia** error dialog on both apps. Verify that **Cerrar** keeps the article or editor available for a fresh attempt. [Shared error dialog after rejected news deletion](review.md#shared-error-dialog-after-rejected-news-deletion).
- [x] Compare the archived news card and the feedback after confirming archive from the list on both apps. [News card after confirming archive](review.md#news-card-after-confirming-archive).
- [x] Show the shared **Noticia archivada** dialog on both apps. Closing it keeps the archived card or the editor and its unsaved text in place. [Shared dialog after news archiving](review.md#shared-dialog-after-news-archiving).
- [x] Compare a rejected news archive in both apps and verify that the article stays active with **Archivar noticia** available for a retry. [Rejected news archive](review.md#rejected-news-archive).
- [x] Show the shared **No se pudo archivar la noticia** error dialog on both apps. Close it in place, keep the article active and allow a fresh attempt. [Shared error dialog after rejected news archiving](review.md#shared-error-dialog-after-rejected-news-archiving).
- [x] Compare **Restaurar noticia** from an archived card and verify cancelling preserves its archived state on both apps. [Restore confirmation from an archived news card](review.md#restore-confirmation-from-an-archived-news-card).
- [x] Compare the active news card and the feedback after confirming restoration on both apps. [News card after confirming restoration](review.md#news-card-after-confirming-restoration).
- [x] Show the shared confirmation dialog after a successful news restoration and keep the active card or editor in place when closing it. [Shared dialog after news restoration](review.md#shared-dialog-after-news-restoration).
- [x] Compare the rejected news restoration and confirm the same archived card remains available to retry on both apps. [Rejected news restoration](review.md#rejected-news-restoration).
- [x] Show the shared **No se pudo restaurar la noticia** error dialog on both apps and keep the archived card or editor available for retry. [Shared error dialog after rejected news restoration](review.md#shared-error-dialog-after-rejected-news-restoration).
- [x] Distinguish archive or restore by color on news cards, use the primary **Nueva noticia** button on Android, and show the editor with both toolbar icons. [News archive color and create button](review.md#news-archive-color-and-create-button).
- [x] Use the shared neutral palette pair for all **Archivar** buttons in Noticias and Productos, including the primary confirmation action. [Consistent archive action color](review.md#consistent-archive-action-color).
- [x] Compare the news creation confirmation and return to the news feed after a local submission on both platforms. [Confirmation after creating a news article](review.md#confirmation-after-creating-a-news-article).
- [x] Extend the iOS news creation confirmation backdrop to the full screen and verify Cerrar. [Full-screen news confirmation backdrop on iOS](review.md#full-screen-news-confirmation-backdrop-on-ios).
- [x] Compare the rejected news update and the retained draft on both platforms. [Rejected news update](review.md#rejected-news-update).
- [x] Show the shared news save error dialog and preserve the draft on dismissal. [Shared news save error dialog](review.md#shared-news-save-error-dialog).
- [x] Compare a rejected creation from **Nueva noticia** on both apps and verify that **Cerrar** preserves the draft. [Rejected news creation](review.md#rejected-news-creation).
- [x] Compare a failed illustration replacement in the news editor and verify the previous illustration and unsaved draft are preserved. [Rejected news illustration upload](review.md#rejected-news-illustration-upload).
- [x] Show the shared **No se pudo subir la imagen de la noticia** error dialog on both apps, retain the previous image and draft after **Cerrar**, and center the two image actions as a group. [Shared news illustration upload error and centered actions](review.md#shared-news-illustration-upload-error-and-centered-actions).
- [x] Compare the editor after a successful illustration replacement on both apps and verify that the article still has its original content until **Actualizar**. [Successful news illustration replacement](review.md#successful-news-illustration-replacement).
- [x] Keep **Actualizar** visible after a successful Android news illustration upload. Show the replacement in the draft as on iOS. [Android news illustration success without an overlay](review.md#android-news-illustration-success-without-an-overlay).
- [x] Compare the pending news illustration upload and verify that the uploaded image stays in the draft until updating the article. [News editor while uploading an illustration](review.md#news-editor-while-uploading-an-illustration).
- [x] Center the progress indicator in the News image preview on both apps and verify that a failed replacement restores the previous image. [Centered progress during news illustration upload](review.md#centered-progress-during-news-illustration-upload).
- [x] Give the disabled Android News pencil a uniform fill during image upload and verify it across the preview edge. [Uniform disabled pencil during Android news upload](review.md#uniform-disabled-pencil-during-android-news-upload).
- [x] Compare the news update confirmation and verify that Cerrar returns to Noticias with the updated article on both platforms. [Confirmation after updating a news article](review.md#confirmation-after-updating-a-news-article).
- [x] Compare saving a news article with a replacement illustration. Close the confirmation and verify that the updated card shows the new image on both apps. [News card after saving a replacement illustration](review.md#news-card-after-saving-a-replacement-illustration).
- [x] Compare the news editor after removing its illustration from the draft. Verify that the saved article still has its illustration before **Actualizar**. [News illustration removed from the draft](review.md#news-illustration-removed-from-the-draft).
- [x] Save the news article without an illustration, compare the confirmation and updated card, and reopen the same article on both apps. [News card after saving with no illustration](review.md#news-card-after-saving-with-no-illustration).
- [x] Reuse the Users and Products outline highlight in Android News and verify that the saved card keeps the same uniform fill as the neighboring card. [Uniform outline highlight after saving Android news](review.md#uniform-outline-highlight-after-saving-android-news).
- [x] Compare the news editor while saving and verify one local write after releasing the delayed response. [News editor while saving](review.md#news-editor-while-saving).
- [x] Show progress next to **Guardando…** and lock both text fields during the iOS news save, then verify the delayed save and resumed editing. [Progress indicator and locked fields while saving iOS news](review.md#progress-indicator-and-locked-fields-while-saving-ios-news).
- [x] Compare the empty News list and verify the administrator's create action on both platforms. [Empty News list for an administrator](review.md#empty-news-list-for-an-administrator).
- [x] Use the neutral Notifications card in News and verify the compact Android create action. [Neutral News empty-state card and compact create action](review.md#neutral-news-empty-state-card-and-compact-create-action).
- [x] Compare News while the initial read is pending and verify the transition to an empty list. [News during its initial load](review.md#news-during-its-initial-load).
- [x] Reuse the Notifications loading card in News on both platforms. [News loading card styled like Notifications](review.md#news-loading-card-styled-like-notifications).
- [x] Compare News when the first list read fails with no cached articles. [First News list read failure](review.md#first-news-list-read-failure).
- [x] Present the shared error dialog after a rejected News list read and verify Cerrar. [Shared News load error dialog](review.md#shared-news-load-error-dialog).
- [x] Compare a failed News refresh with an already loaded article and verify that **Cerrar** retains it without starting another read. [Failed News refresh with a loaded article](review.md#failed-news-refresh-with-a-loaded-article).
- [x] Compare a successful News refresh on reentry while the read is pending and verify that the newly published article appears first when it completes. [Successful News refresh on reentry](review.md#successful-news-refresh-on-reentry).
- [x] Keep existing News cards visible during refresh on both apps. Verify the loading card when no articles are available and the newest article first after a successful refresh. [News cards stay visible during refresh](review.md#news-cards-stay-visible-during-refresh).
- [x] Compare the empty **Mandar notificación** form in the same local administrator flow on both platforms. [Administrator notification form](review.md#administrator-notification-form).
- [x] Use the shared title field and app typography in the audience selector, add space between sections, and apply the light body surface and primary action on Android. [Polished administrator notification form](review.md#polished-administrator-notification-form).
- [x] Compare **Notificación enviada** after the same in-memory submission and verify where **Cerrar** returns on both platforms. [Administrator notification confirmation](review.md#administrator-notification-confirmation).
- [x] Extend the iOS **Notificación enviada** backdrop to the full screen and check **Cerrar** in the local walkthrough. [iOS notification backdrop](review.md#full-screen-notification-confirmation-backdrop-on-ios).
- [x] Compare a rejected administrative notification send and verify the title, body and audience remain editable on both apps. [Rejected administrator notification send](review.md#rejected-administrator-notification-send).
- [x] Present the shared error dialog after a rejected notification send and check that Cerrar keeps the draft without submitting again. [Shared notification send error dialog](review.md#shared-notification-send-error-dialog).
- [x] Compare the required-fields notice when submitting the empty administrative notification form on both apps. [Required fields in the administrator notification form](review.md#required-fields-in-the-administrator-notification-form).
- [x] Enable Enviar only with a nonblank notification title and body and remove the required-fields notice on both apps. [Notification send enabled only for a complete draft](review.md#notification-send-enabled-only-for-a-complete-draft).
- [x] Compare the unread administrative broadcast in the producer's **Notificaciones** inbox on both platforms. [Producer inbox comparison](review.md#administrative-broadcast-in-the-producer-inbox).
- [x] Compare the initial **Usuarios** list as the same administrator on both platforms. [Authorized users comparison](review.md#authorized-users-directory).
- [x] Apply the established Android primary button typography to **Añadir regüertense** and compare the directory again. [Updated Android button label](review.md#add-member-button-label-on-android).
- [x] Compare the Users directory and its existing data after a rejected refresh on both apps. [Users directory refresh failure](review.md#users-directory-refresh-failure).
- [x] Use the shared News error dialog in Users and verify Cerrar preserves the directory without reloading it. [Shared Users refresh error dialog](review.md#shared-users-refresh-error-dialog).
- [x] Compare the empty **Añadir regüertense** form on both platforms. [Empty add member form](review.md#empty-add-member-form).
- [x] Use the established shared input style and the labels **Es productor** and **Es administrador** in both member editors. [Polished member form](review.md#shared-fields-and-role-labels-in-the-member-form).
- [x] Compare the authorized users directory after adding the same local test member in both apps. [Successful member creation](review.md#successful-member-creation).
- [x] Compare the rejected add feedback and confirm the draft remains editable and the directory retains its original entries. [Rejected member creation](review.md#rejected-member-creation).
- [x] Show the Regüerta save error dialog after a rejected add on both apps and keep **Añadir** available after closing it. [Member creation save failure dialog](review.md#member-creation-save-failure-dialog).
- [x] Compare the validation notice when **Nombre visible** is empty and the email is filled in. [Missing name in the member creation form](review.md#missing-name-in-the-member-creation-form).
- [x] Keep **Añadir** disabled while a required field is empty on either app. [Required fields in the member creation form](review.md#required-fields-in-the-member-creation-form).
- [x] Compare the duplicate email notice and the retained draft in the member creation form on both apps. [Duplicate email in the member creation form](review.md#duplicate-email-in-the-member-creation-form).
- [x] Show the shared duplicate email dialog and verify Cerrar preserves the email and name. [Shared duplicate member email dialog](review.md#shared-duplicate-member-email-dialog).
- [x] Compare **Actualizar regüertense** for the same existing producer on both apps. [Editing an existing member](review.md#editing-an-existing-member).
- [x] Compact the Android update form role switches and float **Actualizar** over the scroll content. [Floating Android update action](review.md#floating-update-action-on-android).
- [x] Use **Encargado de compras comunes** for the purchases switch in both member editors. [Member editor review](review.md#floating-update-action-on-android).
- [x] Use the same tighter role switch spacing in both Android member forms. [Android role spacing](review.md#matching-role-spacing-in-the-android-member-forms).
- [x] Compare the rejected update feedback and retained member draft on both apps. [Rejected member update](review.md#rejected-member-update).
- [x] Present the rejected update in the Regüerta error dialog and preserve the draft on close in both apps. [Member update failure dialog](review.md#member-update-failure-dialog).
- [x] Compare the updated member card and its temporary highlight after a successful edit on both apps. [Successful member update](review.md#successful-member-update).
- [x] Reveal a saved card on Android when it is outside the visible list and use the same outline highlight in both apps. [Saved member visibility and shared highlight](review.md#saved-member-visibility-and-shared-highlight).
- [x] Compare the member deactivation confirmation on both apps and cancel without changing the account. [Member deactivation confirmation](review.md#member-deactivation-confirmation).
- [x] Rename the confirmation to **Desautorizar regüertense**, cover the full iOS screen and align Android actions at standard text size. [Polished member access confirmation](review.md#polished-member-access-confirmation).
- [x] Compare the rejected deauthorization feedback and verify the test account remains active in both apps. [Rejected member deauthorization](review.md#rejected-member-deauthorization).
- [x] Use the Regüerta error dialog for rejected access changes in both apps and highlight the Android member card only after a confirmed save, with its normal fill. [Member access failure dialog and confirmed highlight](review.md#member-access-failure-dialog-and-confirmed-highlight).
- [x] Compare the member reactivation confirmation on both apps and cancel without restoring access. [Member reactivation confirmation](review.md#member-reactivation-confirmation).
- [x] Use **Volver a autorizar** on both apps and align Android actions at standard text size. [Polished access restoration confirmation](review.md#polished-access-restoration-confirmation).
- [x] Compare the successful access restoration and confirm the card action changes back to **Desautorizar**. [Successful member access restoration](review.md#successful-member-access-restoration).
- [x] Compare the dialog after a rejected access restoration and verify that **Cerrar** leaves the account inactive on both apps. [Rejected member access restoration](review.md#rejected-member-access-restoration).
- [x] Preserve iOS horizontal alignment while keeping highlighted card outlines and native switch tracks fully visible. [iOS card and switch clipping](review.md#ios-card-and-switch-clipping).
- [x] Compare the inactive member card in the **Usuarios** directory on both apps. [Inactive account in the directory](review.md#inactive-account-in-the-directory).
- [x] Compare the empty **Consultar estatutos** form with local assistant availability in the test fixture on both apps. [Empty bylaws consultation](review.md#empty-bylaws-consultation).
- [x] Align the **Consultar estatutos** introduction, PDF action and question section on both apps. [Polished bylaws entry](review.md#polished-bylaws-entry).
- [x] Compare the opening page of the bundled bylaws PDF and the viewer's return action on both apps. [Bylaws PDF viewer](review.md#bylaws-pdf-viewer).
- [x] Use a leading close X on iOS, a back arrow on Android and the Android viewer background behind PDF pages. [Polished bylaws PDF viewer](review.md#polished-bylaws-pdf-viewer).
- [x] Use singular **Página** for each page label in the Android viewer. [Polished bylaws PDF viewer](review.md#polished-bylaws-pdf-viewer).
- [x] Compare the bylaws PDF opening failure on both apps and verify that the draft survives dismissal or return. [Bylaws PDF opening failure](review.md#bylaws-pdf-opening-failure).
- [x] Use the shared error dialog when the bylaws PDF cannot open, preserving the question and allowing another attempt. [Shared bylaws PDF opening error dialog](review.md#shared-bylaws-pdf-opening-error-dialog).
- [x] Compare the simulated **Consultar estatutos** answer, article and page citation on both apps. [Bylaws answer comparison](review.md#bylaws-answer-comparison).
- [x] Use the shared Regüerta card and typography for the Android bylaws source. [Polished Android bylaws source](review.md#polished-android-bylaws-source).
- [x] Compare the bylaws question while awaiting an answer and check the transition to the result on both apps. [Bylaws answer in progress](review.md#bylaws-answer-in-progress).
- [x] Keep the Android PDF action available during a bylaws question and verify the answer arrives while viewing the document. [PDF access during a bylaws question](review.md#pdf-access-during-a-bylaws-question).
- [x] Compare the bylaws technical generation failure and available actions on both apps. [Bylaws generation failure](review.md#bylaws-generation-failure).
- [x] Keep the Android question editable and verify PDF access and resubmission after a generation failure. [Retrying after a bylaws generation failure](review.md#retrying-after-a-bylaws-generation-failure).
- [x] Use the shared error dialog for bylaws generation failures and verify question recovery on iOS and Android. [Bylaws generation failure dialog](review.md#bylaws-generation-failure-dialog).
- [x] Compare the **Consultar estatutos** PDF-only presentation on both apps. [Bylaws PDF-only presentation](review.md#bylaws-pdf-only-presentation).
- [x] Compare the **Consultar estatutos** notice and available actions for the same unrelated question. [Unrelated bylaws question](review.md#unrelated-bylaws-question).
- [x] Use the shared no-answer dialog on both apps and keep the question editable after closing it. [Shared bylaws no-answer dialog](review.md#shared-bylaws-no-answer-dialog).
- [x] Compare the Home drawer for a regular member and verify its available destinations on both apps. [Home drawer for a regular member](review.md#home-drawer-for-a-regular-member).
- [x] Compare the Home drawer for an administrator and verify both administration actions are reachable on each app. [Home drawer for an administrator](review.md#home-drawer-for-an-administrator).
- [x] Show more destinations when opening the Android drawer and keep full labels reachable with enlarged text. [Compact Android Home drawer](review.md#compact-android-home-drawer).
- [x] Start both drawers with the expanded profile and compact it during scrolling only when the expanded layout cannot fit all destinations. Compare opening and scrolling with the member, producer, administrator, and producer-administrator profiles. [Profile header that compacts on scroll](review.md#profile-header-that-compacts-on-scroll).
- [x] Compare the empty **Últimas noticias** summary on Home for a regular member. [Home without published news](review.md#home-without-published-news).
- [x] Use the shared neutral news notice card for the empty Home summary on both apps. [Home without published news](review.md#home-without-published-news).
- [x] Compare the Home news summary for a regular member with one published article. [Home with a published news item](review.md#home-with-a-published-news-item).
- [x] Compare the Home bell for a regular member with one unread notification and verify the return from the inbox. [Home bell with one unread notification](review.md#home-bell-with-one-unread-notification).
- [x] Reopen **Notificaciones** after the Home bell dot clears and compare the retained read reminder on both apps. [Inbox reopened after reading a notification](review.md#inbox-reopened-after-reading-a-notification).
- [x] Compare a read and an unread general notification from the Home bell with the app in dark appearance on both platforms. [Read and unread general notifications in dark appearance](review.md#read-and-unread-general-notifications-in-dark-appearance).
- [x] Compare the sign-out confirmation from Home and verify that **Volver** retains the session on both apps. [Sign-out confirmation](review.md#sign-out-confirmation).
- [x] Compare the Welcome screen reached by confirming sign-out from Home and check the new login form on both apps. [Welcome after confirming sign-out](review.md#welcome-after-confirming-sign-out).
- [x] Align the Android sign-out actions horizontally at standard text size and verify stacking with enlarged text. [Aligned sign-out actions](review.md#aligned-sign-out-actions).
- [x] Compare the signed-out welcome screen and both available actions on iOS and Android. [Signed-out welcome screen](review.md#signed-out-welcome-screen).
- [x] Preview the proposed logo with the light primary color in the Welcome screen of both apps. [Welcome logo in the light primary color](review.md#welcome-logo-in-the-light-primary-color).
- [x] Adopt the approved logo on Welcome in light appearance. Verify effective app appearance on both platforms. [Welcome logo in the light primary color](review.md#welcome-logo-in-the-light-primary-color).
- [x] Reduce the Android welcome heading and logo, use the standard primary action, and verify both actions at enlarged text size. [Polished Android welcome screen](review.md#polished-android-welcome-screen).
- [x] Compare the empty sign-in form and verify that **Volver** returns to Bienvenida on iOS and Android. [Empty sign-in form](review.md#empty-sign-in-form).
- [x] Align the Android sign-in label casing and match the Bienvenida primary button style and height. [Aligned Android sign-in labels and action](review.md#aligned-android-sign-in-labels-and-action).
- [x] Align the sign-in header positioning and typography with the established screen header on both apps. [Standard sign-in headers](review.md#standard-sign-in-headers).
- [x] Compare the empty password recovery form and return to sign-in on iOS and Android. [Empty password recovery form](review.md#empty-password-recovery-form).
- [x] Apply the sign-in style to password recovery and check that **Enviar email** fits at standard and enlarged text sizes. [Aligned password recovery form](review.md#aligned-password-recovery-form).
- [x] Compare the empty registration form and return to Bienvenida on iOS and Android. [Empty registration form](review.md#empty-registration-form).
- [x] Apply the shared auth header and primary action style to registration and check field readability at enlarged text size. [Aligned registration form](review.md#aligned-registration-form).
- [x] Compare the duplicate email registration feedback with offline synthetic inputs and identify the Android generic message path. [Duplicate email registration feedback](review.md#duplicate-email-registration-feedback).
- [x] Map wrapped Android duplicate email failures to **Este email ya está en uso** as on iOS. [Matched duplicate email feedback](review.md#matched-duplicate-email-feedback).
- [x] Compare the verification notice and visible form after a simulated accepted registration on iOS and Android. [Verification notice after registration](review.md#verification-notice-after-registration).
- [x] Use the shared account-created verification dialog in both apps and reset iOS field validation on successful registration. [Shared registration verification dialog](review.md#shared-registration-verification-dialog).
- [x] Compare the password recovery request confirmation and verify that **Aceptar** returns to Bienvenida on iOS and Android. [Password recovery request confirmation](review.md#password-recovery-request-confirmation).
- [x] Compare password recovery after a rejected network request and verify that the entered email remains available for retry. [Password recovery after a network failure](review.md#password-recovery-after-a-network-failure).
- [x] Present a Regüerta error dialog for a password recovery network failure in both apps. [Password recovery after a network failure](review.md#password-recovery-after-a-network-failure).
- [x] Compare the optional startup update notice and verify that **Más tarde** reaches Bienvenida on iOS and Android. [Optional update at startup](review.md#optional-update-at-startup).
- [x] Align startup dimming and shorten **Actualizar** on both apps. Verify Android equal-width actions at standard size and stacking at enlarged text size. [Aligned optional update dialog](review.md#aligned-optional-update-dialog).
- [x] Compare the mandatory startup update notice and verify that tapping the backdrop keeps startup blocked in both apps. [Mandatory update at startup](review.md#mandatory-update-at-startup).
- [x] Compare the unavailable startup version check, retry locally and continue to Bienvenida on both apps. [Unavailable version check at startup](review.md#unavailable-version-check-at-startup).
- [x] Align the unavailable startup check copy and error style across apps. Verify Android equal-width actions at standard size and stacking at enlarged text size. [Aligned unavailable version check dialog](review.md#aligned-unavailable-version-check-dialog).
- [x] Compare the startup version check timeout and verify **Reintentar** and **Continuar** on both apps. [Version check timeout at startup](review.md#version-check-timeout-at-startup).
- [x] Align the timeout title, explanation and error style across apps. Verify Android equal-width actions at standard size and stacking at enlarged text size. [Aligned version check timeout dialog](review.md#aligned-version-check-timeout-dialog).
- [x] Compare the rejected sign-in state with synthetic credentials and record field retention, the inline error and the available recovery action. [Rejected sign-in with invalid credentials](review.md#rejected-sign-in-with-invalid-credentials).
- [x] Retain and mask the sign-in password after a credential rejection on both apps. Verify that changing either field re-enables submission for valid inputs. [Retained sign-in password and retry after editing](review.md#retained-sign-in-password-and-retry-after-editing).
- [x] Compare the sign-in form after a network failure and record which inputs remain available for retry on both apps. [Sign-in after a network failure](review.md#sign-in-after-a-network-failure).
- [x] Present a Regüerta error dialog for a sign-in network failure in both apps. [Sign-in after a network failure](review.md#sign-in-after-a-network-failure).
- [x] Compare the pending sign-in form and check that another tap does not start a second request in either app. [Sign-in while a request is pending](review.md#sign-in-while-a-request-is-pending).
- [x] Compare the visible feedback and retry form after the sign-in deadline in both apps. [Sign-in after the request times out](review.md#sign-in-after-the-request-times-out).
- [x] Use the shared error dialog after the sign-in deadline and retain the email without field errors on either platform. [Sign-in after the request times out](review.md#sign-in-after-the-request-times-out).
- [x] Compare the sign-in notice and field state after a simulated verification email resend on both apps. [Unverified email at sign-in](review.md#unverified-email-at-sign-in).
- [x] Use the shared dialog for a confirmed sign-in verification resend. Retain the email, clear the password and reset validation styling on both apps. [Shared sign-in verification dialog](review.md#shared-sign-in-verification-dialog).
- [x] Compare the sign-in form and feedback when automatic email verification resend fails. [Sign-in when verification cannot be resent](review.md#sign-in-when-verification-cannot-be-resent).
- [x] Present a single shared error dialog when sign-in verification cannot be resent. Keep the email and reset the password field. [Sign-in when verification cannot be resent](review.md#sign-in-when-verification-cannot-be-resent).
- [x] Compare the unauthorized account dialog after simulated sign-in, and verify that **Cerrar sesión** returns to Bienvenida on both apps. [Unauthorized email after sign-in](review.md#unauthorized-email-after-sign-in).
- [x] Compare the sign-in form and notice after linked account data fails to load. [Sign-in when account data cannot be loaded](review.md#sign-in-when-account-data-cannot-be-loaded).
- [x] Present the shared error dialog when account data fails to load after sign-in. Retain the email and reset the password field. [Sign-in when account data cannot be loaded](review.md#sign-in-when-account-data-cannot-be-loaded).
- [x] Compare the expired session notice after a simulated foreground refresh and verify that **Iniciar sesión otra vez** opens the sign-in form on both apps. [Expired session notice](review.md#expired-session-notice).
- [x] Shorten the expired session action to **Iniciar sesión** and verify its navigation on both apps. [Shorter expired session action](review.md#shorter-expired-session-action).
- [x] Compare the editable weekly product catalog with the same two items and an empty cart on both apps. [Editable weekly order catalog](review.md#editable-weekly-order-catalog).
- [x] Compact the Android catalog cards, match iOS stock color thresholds and align the producer strip with the cards. [Compact Android weekly catalog cards](review.md#compact-android-weekly-catalog-cards).
- [x] Compare the editable weekly cart with identical quantities and prices. Verify that closing it preserves the selection on both apps. [Editable weekly order cart](review.md#editable-weekly-order-cart).
- [x] Compact the Android cart cards and quantity controls, and apply the shared primary style to **Finalizar pedido**. Verify the controls at standard and enlarged text sizes. [Compact Android weekly cart](review.md#compact-android-weekly-cart).
- [x] Bring the two Android cart actions closer and verify that each touch target responds independently at standard and enlarged text sizes. [Compact Android weekly cart](review.md#compact-android-weekly-cart).
- [x] Center weekly cart product images vertically and enlarge them on both apps, with the name, price and quantity controls to their right. [Centered product images in the weekly cart](review.md#centered-product-images-in-the-weekly-cart).
- [x] Compare the success dialog and the return to Inicio after finalizing the same local sample order in both apps. [Weekly order checkout success](review.md#weekly-order-checkout-success).
- [x] Reopen the confirmed order from Inicio and compare the itemized amounts, producer status and edit action on both apps. [Confirmed weekly order reopened from Home](review.md#confirmed-weekly-order-reopened-from-home).
- [x] Move the current order edit action to the toolbar, align the header and deadline, and use the green producer card without its status in the edit window. [Editable weekly order header and card](review.md#editable-weekly-order-header-and-card).
- [x] Compare the catalog reached through the edit pencil with the same confirmed quantities on both apps. [Editing a confirmed weekly order](review.md#editing-a-confirmed-weekly-order).
- [x] Put the description under the product name and combine the container and measure beneath it. Compact the Android catalog quantity buttons and verify their touch targets. [Catalog descriptions and packaging format](review.md#catalog-descriptions-and-packaging-format).
- [x] Compare the cart after changing one quantity in a confirmed order and verify that undoing the change disables the footer action on both apps. [Weekly order cart with unsaved edits](review.md#weekly-order-cart-with-unsaved-edits).
- [x] Compare the success dialog after saving the sample change and verify the updated total when reopening the saved order on both apps. [Weekly order update saved](review.md#weekly-order-update-saved).
- [x] Compare the error dialog after a local rejection and verify that the same draft is available after acknowledging it on both apps. [Weekly order update rejected](review.md#weekly-order-update-rejected).
- [x] Compare the eco-basket pickup choice and verify that closing and reopening the cart preserves the selection and total on both apps. [Eco-basket pickup choice](review.md#eco-basket-pickup-choice-in-the-cart).
- [x] Replace the two eco-basket pickup buttons with one switch, off by default, and verify that the choice persists without affecting the total. [Eco-basket pickup switch](review.md#eco-basket-pickup-switch-in-the-cart).
- [x] Match the iOS pickup label to the regular Android size and verify it at standard and maximum iOS text size. [Pickup switch label size](review.md#pickup-switch-label-size).
- [x] Compare the confirmation after saving the local eco-basket order with pickup declined and verify reopening and the stored choice on both apps. [Eco-basket checkout confirmation](review.md#eco-basket-checkout-confirmation-without-pickup).
- [x] Compare the missing eco-basket commitment notice and verify that it stops submission and leaves the draft in both apps. [Missing eco-basket commitment](review.md#checkout-with-a-missing-eco-basket-commitment).
- [x] Compare the sold-out and low-stock catalog cards and verify that both apps block additions beyond the available quantity. [Mixed catalog stock](review.md#product-catalog-with-sold-out-and-low-stock-items).
- [x] Distinguish the disabled Añadir control on both platforms and verify the light and dark appearances and both touch states. [Disabled add button appearance](review.md#disabled-add-button-appearance).
- [x] Compare an unmatched product search with the keyboard open and verify matching and clearing on both apps. [Product search with no matches](review.md#product-search-with-no-matches).
- [x] Distinguish an unmatched search from an empty catalog and verify the Android outlined notice, keyboard layout, and refresh action. [Unmatched search and empty catalog](review.md#distinguishing-an-unmatched-search-from-an-empty-catalog).
- [x] Compare the common-purchase group and product card, and verify adding and removing one unit on both apps. [Common purchases in the catalog](review.md#common-purchases-in-the-product-catalog).
- [x] Separate the Android search footer from the catalog cards and verify the gap and keyboard behavior. [Floating catalog search](review.md#floating-catalog-search-on-android).
- [x] Compare the confirmed order with a common purchase and a producer item after reopening it on both apps. [Order with a common purchase](review.md#confirmed-order-with-a-common-purchase-and-a-producer-item).
- [x] Compare the catalog at the seasonal commitment quantity limit and verify that both apps block an extra unit and allow reducing the quantity. [Seasonal commitment limit](review.md#seasonal-commitment-quantity-limit-in-the-product-catalog).
- [x] Add a second local Huerta Norte item and compare which cards are visible at the initial catalog position. [Initial catalog with two Huerta Norte products](review.md#initial-catalog-with-a-second-huerta-norte-product).
- [x] Match the floating catalog search treatment in Android and verify the initial, end-of-list and keyboard-open states. [Android catalog search overlay](review.md#android-catalog-draws-behind-the-search-field).
- [x] Distinguish the Android search surface from the catalog cards and verify its outline in light and dark appearance. [Search field contrast](review.md#search-field-contrast-on-android).
- [x] Open the previous order from Home when there is no recorded order, and compare the empty state and return navigation on both apps. [Previous order with no record](review.md#previous-order-consultation-with-no-recorded-order).
- [x] Use the existing informational card style for the empty previous-order message and verify the paired result. [Empty previous order card](review.md#informational-card-for-an-empty-previous-order).
- [x] Compare the previous-order read error and verify that one retry returns to the empty card on both apps. [Previous order retry](review.md#previous-order-read-failure-and-retry).
- [x] Apply the outlined notice style and centered primary retry to the previous-order error on both apps and verify standard and enlarged text. [Styled previous order retry](review.md#neutral-previous-order-error-card-with-a-primary-retry-action).
- [x] Compare the personal order history in a week without an order and return to a week with an order on both apps. [Personal history without an order](review.md#personal-order-history-for-a-week-without-an-order).
- [x] Reuse the previous-order informational card for the empty personal order history on both apps. [Styled personal history notice](review.md#informational-card-for-the-empty-personal-order-history).
- [x] Compare a failed week lookup in personal order history and verify that retry recovers for the same week on both apps. [Personal history retry review](review.md#personal-order-history-read-failure).
- [x] Apply the shared order failure card and centered primary retry to personal order history with matching text on both apps. [Styled personal history retry](review.md#neutral-personal-history-error-card-with-a-primary-retry-action).
- [x] Increase the gap between the order failure message and the retry button. [Styled personal history retry](review.md#neutral-personal-history-error-card-with-a-primary-retry-action).
- [x] Compare the producer received-order history in a week without orders and return to a populated week on both apps. [Received history without orders](review.md#received-order-history-for-a-week-without-orders).
- [x] Use the personal-history information card style for the empty received-order history on both apps. [Styled received history notice](review.md#informational-card-for-empty-received-order-history).
- [x] Compare a failed received-order history lookup and verify retry for the same week on both apps. [Received history retry review](review.md#received-order-history-read-failure).
- [x] Apply the shared order failure card to the received-order history with a centered primary retry action. [Styled received history retry](review.md#neutral-received-history-error-card-with-a-primary-retry-action).
- [x] Compare the current list of orders to prepare when no orders were received for the week. [Empty orders to prepare](review.md#empty-current-list-of-orders-to-prepare).
- [x] Simplify the empty preparation notice and show the localized week dates in the neutral card on both apps. [Preparation notice with week dates](review.md#neutral-preparation-notice-with-week-dates).
- [x] Compare a failed current preparation lookup and verify retry for the same week on both apps. [Preparation retry review](review.md#current-preparation-list-read-failure).
- [x] Use the shared neutral received-order error card with the primary retry button in the current preparation view. [Styled preparation retry](review.md#shared-preparation-error-card-with-a-primary-retry-action).
- [x] Compare the preparation-window notice and return to Inicio on both apps. [Preparation window notice](review.md#orders-to-prepare-outside-the-preparation-window).
- [x] Match the Android preparation-window notice to the green iOS calendar card. [Green preparation window notice](review.md#green-preparation-window-notice-on-android).
- [x] Compare the prepared status on the producer’s order card after a local update on both apps. [Marking a producer order as prepared](review.md#marking-a-producer-order-as-prepared).
- [x] Show the producer status as a label and the centered **Marcar como preparado** or **Volver a recibido** action below the total. Compare the two states, both transitions and enlarged text on iOS and Android. [Explicit preparation status actions](review.md#explicit-preparation-status-actions).
- [x] Group the producer status and compact action below the total in both apps. Verify the inline and accessibility layouts and both actions. [Compact grouped preparation controls](review.md#compact-grouped-preparation-controls).
- [x] Shorten the Spanish action to **Marcar preparado** and verify it on one line in both apps. [Short preparation action label](review.md#short-preparation-action-label).
- [x] Compare an already delivered order beside a prepared order in the active preparation list on both apps. [Delivered order in the active preparation list](review.md#delivered-order-in-the-active-preparation-list).
- [x] Add **Marcar entregado** beside **Volver a recibido**. Verify successful and denied delivery, readable actions with enlarged text, and separate status for each producer on a shared order. [Marking a prepared order delivered](review.md#marking-a-prepared-order-delivered).
- [x] Distinguish the confirmed status from the actions in preparation cards on both apps with a plain localized status label. [Informational status text in preparation cards](review.md#informational-status-text-in-preparation-cards).
- [x] Compare the delivery permission rejection dialog and verify that dismissal preserves the prepared order and its actions on both apps. [Delivery permission rejection dialog](review.md#delivery-permission-rejection-dialog).
- [ ] Deploy the verified producer-status Rules to the target environment before releasing clients with **Marcar entregado**. [Producer status rules](../../orders/hu-045-firestore-security-for-producer-order-status/spec.md#implemented-rule-contract).
- [x] Switch to **Por producto** and compare the combined count for the same prepared and received orders on both apps. [Preparation quantities by product](review.md#preparation-quantities-by-product).
- [x] Give the iOS product name more room between the image and quantity, and verify the aligned row and enlarged-text fallback. [Wider product description on iOS](review.md#wider-product-description-on-ios).
- [x] Align package counts and bulk weights in both tabs of Orders to prepare on iOS and Android. [Package counts and bulk weights in orders to prepare](review.md#package-counts-and-bulk-weights-in-orders-to-prepare).
- [x] Compare the failed prepared-status save and verify that the pending order stays available on both apps. [Failure to mark a producer order as prepared](review.md#failure-to-mark-a-producer-order-as-prepared).
- [x] Present a Regüerta error dialog for a failed preparation status update and label the unprepared status Received in the producer views. [Preparation error dialog and Received producer status](review.md#preparation-error-dialog-and-received-producer-status).
- [x] Use a short heading and one message in the preparation status error dialog on both apps. [Short heading in the preparation error dialog](review.md#short-heading-in-the-preparation-error-dialog).
- [x] Compare a prepared order in the producer history by member, including the read-only status and quantities. [Prepared order in the producer history](review.md#prepared-order-in-the-producer-history).
- [x] Use the preparation quantity format in both producer history tabs on iOS and Android. [Package counts and bulk weights in the producer history](review.md#package-counts-and-bulk-weights-in-the-producer-history).
- [x] Use a neutral border for all received-order history cards on Android. [Neutral order borders in the Android producer history](review.md#neutral-order-borders-in-the-android-producer-history).
- [x] Compare the same prepared and received Ecocesta orders in the producer's read-only history on both apps. [Prepared and received Ecocesta orders in producer history](review.md#prepared-and-received-ecocesta-orders-in-producer-history).
- [x] Compare **Por producto** for the same week 51 orders in the producer's history on both apps. [Ecocesta quantities by product in producer history](review.md#ecocesta-quantities-by-product-in-producer-history).
- [x] Use the shared basket illustration for missing photos in the Android producer history. [Shared basket illustration for products without a photo](review.md#shared-basket-illustration-for-products-without-a-photo).
- [x] Compare the producer history for a paid Ecocesta without pickup and verify the historical quantity, read-only status, and total in both apps. [Paid Ecocesta without pickup in the producer history](review.md#paid-ecocesta-without-pickup-in-the-producer-history).
- [x] Compare the regular-member **Ajustes → General** view with **Sistema** selected on both apps. [General Settings with system appearance](review.md#general-settings-with-system-appearance).
- [x] Compare the member shopping list when a producer has paused its catalogue and the repository retains the product. [Shopping list with a paused producer catalogue](review.md#shopping-list-with-a-paused-producer-catalogue).
- [x] Compare **Ajustes** for a member who is also a producer and administrator. Verify the three sections and the reachability of price, calendar and shift planning. [Settings with member, producer and administrator roles](review.md#settings-with-member-producer-and-administrator-roles).
- [x] Center **Cambiar día** below **Calendario de reparto** in both apps and verify that it opens the existing editor. [Centered delivery calendar action](review.md#centered-delivery-calendar-action).
- [x] Use a dropdown for **Apariencia** on iOS and verify the current option and theme changes in Settings. [Appearance dropdown on iOS](review.md#appearance-dropdown-on-ios).
- [x] Compare the dark appearance setting and confirm its effect on Home for a member on both apps. [Dark appearance in member Settings](review.md#dark-appearance-in-member-settings).
- [x] Match the Android status-bar icons to the effective app appearance. [Android status bar follows the app appearance](review.md#android-status-bar-follows-the-app-appearance).
- [x] Compare the activated producer Unavailable mode and the feedback on both apps. [Producer Unavailable mode after activation](review.md#producer-unavailable-mode-after-activation).
- [x] Show the same custom catalog pause dialog on iOS and Android after the confirmed update. [Shared catalog pause confirmation dialog](review.md#shared-catalog-pause-confirmation-dialog).
- [x] Compare the confirmed producer catalog reactivation and the feedback on both apps. [Producer catalog visible again](review.md#producer-catalog-visible-again).
- [x] Show the same custom catalog reactivation dialog on iOS and Android after the confirmed update. [Shared catalog reactivation confirmation dialog](review.md#shared-catalog-reactivation-confirmation-dialog).
- [x] Compare the save error and the unchanged Unavailable mode switch after a rejected catalog reactivation. [Catalog reactivation save failure](review.md#catalog-reactivation-save-failure).
- [x] Present a Regüerta error dialog after a failed catalog reactivation on both apps. [Shared catalog reactivation error dialog](review.md#shared-catalog-reactivation-error-dialog).
- [x] Compare the notice and switch after a rejected catalogue pause in both apps. [Catalog pause save failure](review.md#catalog-pause-save-failure).
- [x] Present a Regüerta error dialog for a rejected catalogue pause in both apps. [Catalog pause save failure](review.md#catalog-pause-save-failure).
- [x] Compare the pending catalogue pause in both apps and verify that repeat interaction does not start another request. [Catalog pause while saving](review.md#catalog-pause-while-saving).
- [x] Compare the delivery calendar after saving a local exception and reopening the editor. [Saved delivery day in Settings](review.md#saved-delivery-day-in-settings).
- [x] Polish the delivery calendar sheets and open on the first eligible week after the current week, with the current week as a fallback when eligible. [Guided delivery calendar editor](review.md#guided-delivery-calendar-editor).
- [x] Compare returning a delivery week to its usual day and verify the removal on reopening. [Returning to the usual delivery day](review.md#returning-to-the-usual-delivery-day).
- [x] Compare the rejected delivery calendar save, the retained draft and the visibility of the error notice. [Delivery calendar save failure](review.md#delivery-calendar-save-failure).
- [x] Compare the delivery calendar sheet while a save is pending and verify the updated date after one local save. [Delivery calendar while saving](review.md#delivery-calendar-while-saving).
- [x] Disable the Android delivery calendar week selector during a save and keep the sheet visible on system Back. [Android delivery calendar controls during a save](review.md#android-delivery-calendar-controls-during-a-save).
- [x] Compare administrator Settings after a successful load with no upcoming delivery weeks. [Delivery calendar without upcoming weeks](review.md#delivery-calendar-without-upcoming-weeks).
- [x] Compare administrator Settings after the calendar read fails while upcoming delivery shifts are available. [Delivery calendar load failure](review.md#delivery-calendar-load-failure).
- [x] Present a Regüerta error dialog after the active Settings calendar read fails on both apps. [Shared delivery calendar load error dialog](review.md#shared-delivery-calendar-load-error-dialog).
- [x] Compare the Settings delivery calendar while loading and verify that the centered change action appears after a successful read. [Delivery calendar while loading in Settings](review.md#delivery-calendar-while-loading-in-settings).
- [x] Compare the first family profile save, its confirmation, and the return to Comunidad. [First saved community profile](review.md#first-saved-community-profile).
- [x] Compare the owner actions on the community family detail in both apps. [Own community profile detail](review.md#own-community-profile-detail).
- [x] Move community profile owner actions to the toolbar and require confirmation before deleting on both apps. [Community profile toolbar and deletion confirmation](review.md#community-profile-toolbar-and-deletion-confirmation).
- [x] Compare Comunidad and the success feedback after a confirmed local profile deletion. [Community after profile deletion](review.md#community-after-profile-deletion).
- [x] Show the same Regüerta information dialog after deleting the community profile in both apps. [Shared community profile deletion result dialog](review.md#shared-community-profile-deletion-result-dialog).
- [x] Compare the rejection notice and retained community profile detail on both platforms. [Rejected community profile deletion](review.md#rejected-community-profile-deletion).
- [x] Present the same Regüerta error dialog after a rejected community profile deletion in both apps. [Shared community profile deletion error dialog](review.md#shared-community-profile-deletion-error-dialog).
- [x] Compare the rejected profile edit and retained draft on both platforms. [Rejected community profile edit](review.md#rejected-community-profile-edit).
- [x] Present the same Regüerta error dialog after a rejected community profile save on both platforms. [Shared community profile save error dialog](review.md#shared-community-profile-save-error-dialog).
- [x] Compare the empty Comunidad list and the first profile action on both platforms. [Empty community list](review.md#empty-community-list).
- [x] Present the empty Comunidad message in the same card style as empty Coverage states on both platforms. [Community empty state card](review.md#community-empty-state-card).
- [x] Compare the Comunidad load failure with no cached profiles on both platforms. [Community initial load failure](review.md#community-initial-load-failure).
- [x] Present the same Regüerta dialog for Comunidad load failure and show the empty card only after a successful empty read. [Community load error dialog](review.md#community-load-error-dialog).
- [x] Compare Comunidad during a pending profile read and its transition to a confirmed empty list on both platforms. [Community initial loading](review.md#community-initial-loading).
- [x] Disable Mi perfil while Comunidad is loading and verify that the action reopens the editor when available. [Community profile action during loading](review.md#community-profile-action-during-loading).
- [x] Compare the family photo source pickers and dismiss them without choosing an image on both platforms. [Community profile photo source](review.md#community-profile-photo-source).
- [x] Present the family photo source in the Regüerta dialog on both platforms with matching equal-width actions at standard text size. [Shared family photo source dialog](review.md#shared-family-photo-source-dialog).
- [x] Compare the system photo pickers launched from Mi familia and return without selecting an image on both platforms. [Family photo system picker](review.md#family-photo-system-picker).
- [x] Compare the selected family photo preview and draft without publishing the change on either platform. [Family photo preview before saving](review.md#family-photo-preview-before-saving).
- [x] Space the family editor sections, center the photo actions and use a white description field in iOS light appearance. [Family editor spacing and photo actions](review.md#family-editor-spacing-and-photo-actions).
- [x] Compare the successful family photo save, confirmation and updated Comunidad card on both platforms. [Saved family photo in Community](review.md#saved-family-photo-in-community).
- [x] Compare the owner profile detail with the saved family photo and unchanged description. [Family detail with the saved photo](review.md#family-detail-with-the-saved-photo).
- [x] Compare the editor after removing the existing family photo and verify the saved profile before committing the draft. [Removing the saved family photo from the draft](review.md#removing-the-saved-family-photo-from-the-draft).
- [x] Save the removal of the local test photo and compare the resulting family detail on both platforms. [Family detail after saving without a photo](review.md#family-detail-after-saving-without-a-photo).
- [x] Compare family photo upload failure feedback and the retained editor on both platforms. [Family photo upload failure](review.md#family-photo-upload-failure).
- [x] Present the same Regüerta error dialog after a family photo upload fails in both apps. [Shared family photo upload error dialog](review.md#shared-family-photo-upload-error-dialog).
- [x] Compare the family profile detail with a portrait photo on both platforms. [Family detail with a portrait photo](review.md#family-detail-with-a-portrait-photo).
- [x] Keep the iOS portrait description readable when enlarged text requires moving it below the photo. [Adaptive iOS portrait family detail](review.md#adaptive-ios-portrait-family-detail).
- [x] Compare the global notifications inbox after a successful read with no notifications. [Empty notifications inbox](review.md#empty-notifications-inbox).
- [x] Match the empty inbox presentation to the neutral Comunidad card on both platforms. [Neutral notifications empty state card](review.md#neutral-notifications-empty-state-card).
- [x] Compare the inbox after a rejected entry load with no cached notifications on both platforms. [Notifications inbox load failure](review.md#notifications-inbox-load-failure).
- [x] Distinguish inbox errors from empty results and show the matching neutral retry card on both platforms. [Notifications inbox load failure card and retry](review.md#notifications-inbox-load-failure-card-and-retry).
- [x] Compare a failed inbox reentry with a previously read notice, then retry once and verify that the newly available notice appears first. [Inbox retry with a previously read notice](review.md#inbox-retry-with-a-previously-read-notice).
- [x] Compare the notifications inbox with push permission disabled and dismiss the dialog in both apps. [Notifications inbox with push permission disabled](review.md#notifications-inbox-with-push-permission-disabled).
- [x] Align the Android notification permission actions in one equal-width row and retain the enlarged-text layout. [Aligned notification permission dialog actions](review.md#aligned-notification-permission-dialog-actions).
- [x] Compare the native settings opened by Ir a Ajustes in the notifications permission dialog. [System settings opened from the notifications dialog](review.md#system-settings-opened-from-the-notifications-dialog).
- [x] Use the public UIKit link to request the app notification settings from Ir a Ajustes. [Direct iOS notification settings link](review.md#direct-ios-notification-settings-link).
- [x] Verify that Ir a Ajustes opens Regüerta's notification settings on a physical iPhone after permission has been denied. [Physical iPhone notification settings check](review.md#physical-iphone-notification-settings-check).
- [x] Compare the notifications inbox while the first read is pending. [Notifications inbox during its initial load](review.md#notifications-inbox-during-its-initial-load).
- [x] Reuse the Shifts loading card in the notifications inbox on both platforms. [Notifications loading card styled like Shifts](review.md#notifications-loading-card-styled-like-shifts).
- [ ] Continue through the other member screens and forms. Check the Android heading and action placement in the normal shell and distinguish withdrawing volunteering from cancelling the request. [UI scope](plan.md#ui-and-ux-pass-for-shifts).
- [ ] Align the new administration screens for selection, completion, reserves, exceptions and planning. [UI scope](plan.md#ui-and-ux-pass-for-shifts).
- [ ] Walk through the rest of both apps and record inconsistencies in shared UI patterns. [Review plan](plan.md#ui-and-ux-pass-for-shifts).
- [ ] Compare matching before and after states, then complete one visual walkthrough per platform with standard and larger system text. Repeat functional checks only for affected behavior. [Exit criteria](plan.md#ui-and-ux-pass-for-shifts).

- [x] Compare the approved D01–D15 policy against the candidate and identify the engineering work needed before shared acceptance. [Reconciliation](ratification.md#technical-reconciliation-on-20-november-2026).
- [x] Label the absent member and the offer recipient on both clients, and preserve the distinction between confirmed rejection and uncertain acceptance on Android. [Comparative review](review.md#comparative-mobile-review-on-20-november-2026).

- [x] Record the third stopped attempt and locally verify bounded waiting and diagnostics for the native sharing controls. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-interactivo-detenido-antes-de-la-concesión--2026-11-02).
- [x] Exercise the revised controls in the real Develop sharing form without submitting; cancel and confirm the writer is absent before preparing fresh migration evidence. [Observed on 11 November](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#formulario-real-verificado-sin-envío--2026-11-11).
- [x] Renew Cloud/Firestore and direct workbook/parent observations; preserve the current minimum iOS version in a new static candidate while keeping turn content, dates and order. [Read-only evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#renovación-directa-de-la-hoja-y-la-carpeta).
- [x] Authorize and consume attempt 05 with its actual twenty-minute window; retain the rejected confirmation collection, late reply and separate verified manual cleanup. No writer token, barrier or migration started. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-05-detenido-durante-las-confirmaciones--2026-11-11).
- [x] Review the local coordinator template and cleanup supervision during human waits: twelve Node 22 cases and a synthetic inter-invocation human-exchange probe pass. The template is unbound and rejects execution. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-05-detenido-durante-las-confirmaciones--2026-11-11).
- [x] Bind the correction to refreshed package/source evidence and verify the operator locally with the real controlled-window runner and simulated providers, including setupFailed/late-answer cleanup. Version 293, 17 pins and 25 local tests verify; authorization/window stay empty. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#paquete-actualizado-y-coordinador-conectado--2026-11-11).
- [x] Authorize and consume attempt 06 with its actual window; verify automatic cleanup after the unanswered owner-confirmation deadline, unchanged sources, 31 intact records and no locks. Retain the late reply separately, not as consent. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-06-cerrado-al-vencer-la-confirmación--2026-11-11).
- [x] Require separate reply/commitment times in every displayed challenge and reject post-terminal replies without appending consent. [Prompt protocol](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-06-cerrado-al-vencer-la-confirmación--2026-11-11).
- [x] Renew affected observations and review packet 07, recording its separate single-attempt authorization, clear deadlines and owner-session lifetime guard. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#preparación-del-intento-07--2026-11-11).
- [x] Record the authorized and confirmed 07 attempt failing before operator startup because the owner session ID was omitted; retain the verified OAuth revocation without claiming migration or user error.
- [x] Complete the independent 07 postflight: source unchanged, writer disabled and isolated with no keys or bindings, and no local journal or locks.
- [x] Validate the complete owner descriptor and other operator inputs before dating, with three local Node 22 tests; the exact 07 operator constructs only in a synthetic copy with stub providers.
- [x] Apply the validated same inputs to the authorized 08 startup; retain its stopped confirmation collection and automatic cleanup without claiming migration. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-08-detenido-durante-las-confirmaciones--2026-11-11).
- [x] Verify independent 08 postflight: exact source unchanged, writer disabled and isolated with no keys or bindings, and no local locks.
- [x] Explain the shared deadline and three consecutive confirmations before the separately authorized attempt 09; all three replies arrived on time, without reusing late replies.
- [x] Record the authorized 09 attempt, its three timely replies and rejected collection with automatic cleanup; preserve the 39-record journal.
- [x] Complete independent 09 postflight: unchanged exact source, writer disabled and isolated, zero keys/bindings and no local locks.
- [x] Add a pre-session historical-risk chronology guard and sanitized collection failure checkpoints; validate locally without altering the consumed 09 record.
- [x] Prepare and review the relevant evidence and closures, obtain separate genuine historical-risk acceptance for attempt 10 before providers, and review the changed script hashes; the 09 quiet confirmation was not reused. The first live exception in 09 was not retained. [Evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-09-detenido-tras-las-confirmaciones--2026-11-11).
- [x] Review packet 10 and obtain explicit risk acceptance separately after its 23 predecessor closures; confirm the actual window independently.
- [x] Record the authorized 10 attempt through sealed initial evidence, barrier acquisition, admission and writer issuance; preserve its 72-record journal and automatic cleanup.
- [x] Independently inspect the retained historical barrier checkpoint and source after attempt 10: source unchanged, no maintenance state document, writer isolated and disabled, no local locks.
- [x] Correct the reproduced deferred-writer and admission-timing obstacles locally and exercise six engine cases and two joint/expiry cases in Firestore Emulator with synthetic latency; do not infer the first live exception.
- [x] Incorporate the session helper into the attended successor, review its 341 source pins and recheck the retained attempt 10 barrier against the 72-record journal. Reproducing the old packet yields the consumed operation. [Successor evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#successor-operator-and-attempt-10-review--2026-11-12).
- [x] Renew the scoped Develop census and the shared project control reads. Preserve the raw isolation digest difference and current isolation outcome.
- [x] Obtain the owner read-only observation (version 301), materialize the fresh packet and confirm source plus both empty barrier slots in two passive transactions. The only blocker was `window_scope_missing`.
- [x] Bind the independently reviewed packet to the concrete successor and verify the startup seal in a fresh process. Missing approval/risk acceptance stops it before provider access.
- [x] Record authorization of the one forward-only attempt and separate acceptance of the historical risk for package 11 (12 November, 12:00 Madrid). Both receipts passed validation.
- [x] Start the authorized attended window after a fresh quiet confirmation and reconcile its outcome. Attempt 11 stopped at the first owner-challenge deadline, before any migration or writer token. Access removal, the 32-record journal and independent postflight confirmed containment and unchanged source. [Evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-11-closed-before-migration--2026-11-12).
- [x] Verify delivery and response to the dated questions in an attended window. Attempt 12 recorded all eight requested replies, including the first owner challenge. Independent readback verified containment and the original source. [Attempt 12 evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-12-closed-during-admission--2026-11-20).
- [x] Correct the displayed deadline for the initial activity report and subsequent barrier reports. Two focused regressions, the Functions build and lint passed locally. [Correction](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-12-closed-during-admission--2026-11-20).
- [x] Review and incorporate the corrected modules into the local package 13 operator. The independent review and fresh-process startup rejection passed before provider access. The desktop entry also stopped before OAuth. [Package 13 evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-13-package-prepared--2026-11-20).
- [x] Record package 13 authorization and risk acceptance, obtain quiet confirmation, and reconcile the single attended window. All eleven replies arrived. Firestore retained an operation incident and independent readback confirmed the original data and temporary access removal. [Attempt 13 outcome](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-13-closed-during-firestore-execution--2026-11-20).
- [x] Preserve the first classified execution error and rehearse manifest creation after the human wait. Verify the exact authorized payload, the 60-second lifetime, drift rejection and the margin at Sheets submission. [Local evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#post-attempt-13-local-rehearsal).
- [x] Prepare and independently review package 14 against current Develop data and permissions, test denial before authorization and close the owner read grant. [Package 14 evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#package-14-ready-for-authorization--2026-11-20).
- [x] Record authorization, confirmed start and closure of package 14. Reproduce the stale module in the same desktop process and reconcile all 203 Firestore destinations and temporary access. [Attempt 14 outcome](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-14-closed-before-the-execution-journal--2026-11-20).
- [x] Verify rejection of the cached module in the original desktop session, reconstruction of all 343 sources in a fresh session and retention of the first startup failure before cleanup. Independently compare all 742 cell values and formulas against the six-tab workbook baseline.
- [x] Seal package 15 using current owner and Firestore reads. Verify its corrected public entry in the actual desktop session and its rejection before Google consent when authorization is missing. [Package 15 evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#package-15-ready-for-authorization--2026-11-20).
- [x] Run the one authorized attempt 15, verify the 203 committed Firestore destinations, check all 53 Sheets targets and verify temporary access removal. [Attempt 15 outcome](../../../docs/testing/hu084-develop-initial-evidence-window.md#attempt-15-closed-with-firestore-verified-and-sheets-pending--2026-11-20).
- [x] Implement the Sheets continuation for the existing operation and pass its four local scenarios, including inspection after an uncertain dispatch. [Local evidence](../../../docs/testing/hu084-develop-initial-evidence-window.md#local-sheets-continuation-for-the-existing-operation).
- [x] Complete the separately authorized Develop projection. One Sheets batch applied all 53 cells and both markers, the owner verified the rest of the workbook, the 203 Firestore destinations were read back, and all temporary access was removed. [Live result](../../../docs/testing/hu084-develop-initial-evidence-window.md#develop-migration-verified-on-20-november-2026).
- [x] Consume authorized attempt 04, retain its automatic UI/cleanup failure and verify manual file removal plus independent IAM/OAuth/source postflight; release only the recovered local fence. [Recovery evidence](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#intento-04-detenido-tras-conceder-el-permiso--2026-11-11).
- [x] Validate post-submit/reopen UI settlement and uncertain-grant containment before proposing another migration attempt; no repeated permission submission or migration is authorized by attempt 04. Correction `fcdab63e` and its separately authorized permission-only rehearsal provide this evidence.
- [x] Validate the corrected full grant/removal cycle in Google while the writer remains disabled, with independent ACL/identity readbacks and owner OAuth closure. [Permission-only rehearsal](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#concesión-y-retirada-con-el-escritor-deshabilitado--2026-11-11). Migration remains separately gated.
- [x] Refresh the permission-affected owner observation, bind actual version 291 and the unchanged complete workbook image, inspect the regenerated exact package read-only, and prepare initially unconfirmed inputs linked to the successful native cycle and separate manual recovery. [Attempt-05 preparation](../../../docs-es/testing/hu084-evidencia-inicial-ventana-develop.md#revisión-renovada-para-el-intento-05--2026-11-11); the subsequent authorized attempt and window are consumed.

> 2026-11-02: stopped-window evidence delivered in `d7d11eaf`. ADR-0027 prepares an explicit twenty-minute forward-only original-develop mode, coherent observations, delayed single-token mint and actual owned-afterimage proof. Defaults and token/work/cleanup/manifest limits remain intact. Final gates: 358 repository + 14 private passes, no failures/skips; build/lint clean. READY_FOR_FRESH_AUTHORIZATION only; new receipt unapproved/unconsumed, dates empty. No provider/production action. See bilingual initial-evidence/window guide.

> 2026-11-02 09:39 UTC: second authorized develop attempt consumed and stopped before native grant (unattended 20s queue). No writer token, maintenance or business writes. All 21 journal entries and file/IAM/OAuth cleanup verified; user quiet window released. Private launch now uses an attended start/reply interface, with no raw run/answer entry points. Correction and bilingual evidence remain local after `874146e3`; another execution needs a new receipt/authorization. See the initial-evidence window guide.

> 2026-11-02 09:06 UTC: authorized develop attempt stopped before native Sheets grant; no maintenance/business write/writer token. File/IAM/OAuth cleanup verified. Private browser-context connection corrected and checked read-only; a new dated attempt remains pending. See the initial-evidence window guide.

## Local implementation checkpoint — 2026-09-12

- [x] Maintainer authorized provisional local implementation before ratification.
- [x] Create `codex/hu-084-stable-shift-coverage-and-credits` from merged HU-083.
- [x] Implement the administrative lifecycle with transactional assignment,
  completion/credit, idempotency, membership checks and private Rules.
- [x] Add unit, emulator race/history/eligibility and client-access tests.
- [x] Add local frozen reserve FIFO, bounded volunteer registration/withdrawal,
  deterministic offers, current eligibility/claim checks and exhausted-selection
  state, reusing acceptance/completion and adding race/Rules tests.
- [x] Add local committed future-round draw, signed evidence verification, fixed
  retries, administrative offers and cancellation recovery without reroll.
- [x] Select and wire the D09 public provider into the authenticated service. [Provider decision](../../../docs/decisions/0029-use-drand-quicknet-for-coverage-draws.md).
- [ ] Complete shared-environment integration and acceptance for outcome group 1.
- [x] Add pure whole-unit credit/backtracking planning and atomic local
  preview/stage/consumption rehearsal with full-ledger binding and claim release.
- [x] Integrate credits into existing complete seasonal planners, including boundary
  closure, credited carryover, prospective helper changes and exact ledger images.
- [x] Integrate governed seasonal credit sources and credit/claim/cursor/public
  writes into existing HU-082 forward/inverse publication, with full-source CAS,
  before images, shared admission/fences and local emulator evidence.
- [x] Reconcile observed membership/eligibility changes with versioned audit,
  both reserve pools and individual published coverage cases atomically locally.
  Preserve re-entry ordering evidence and block old-position revival, including
  credit-disabled planning; do not infer reserve exit from cohort inclusion.
- [x] Admit reconciled membership changes at wholly new round boundaries in both
  seasonal planners and the governed HU-082 forward/inverse transaction. Preserve
  retained order, append new/re-entering owners by reserve time/UID, bind complete
  membership/reserve evidence and keep acknowledgement revisions monotonic.
- [x] Integrate frozen unpublished departures/ineligibility with whole-unit
  activation/inverse, reason-preserving re-entry, cross-season carryover and
  zero-write rejection when a complete valid unit cannot be staffed (local outcome group 2).
- [x] Add authenticated fixed-emulator command transport and member/admin read
  models; prove real Auth token checks, transactional UID/member binding, safe
  projections, revoked/disabled sessions and exact command replay locally.
- [x] Add equivalent Android/iOS typed local repositories and presentation operation
  ownership, session revision fences, explicit uncertain-command replay and shared
  wire-fixture pipeline tests. Keep local adapters outside Release/live composition.
- [x] Compose isolated emulator Auth sessions and connect member/admin native UI,
  localized forms/actions, static accessibility, previews and native HTTP journeys.
- [x] Persist atomic command effects and rehearse HU-083 readable projection plus
  generic inbox release with exact retries, manual conflict preservation and private Rules.
- [x] Resolve authenticated notification references to current minimal cases in
  both native rehearsals; retain refresh scope and restore overview across pending
  reads/writes without replaying uncertain commands. Drain local effects automatically.
- [x] Add fixed-demo push submission receipts and authenticated native push routing;
  verify iOS simulated system taps and Android cold/warm Intents, with draft/session
  fences and no automatic resend after an uncertain result.
- [x] Reuse the trusted HU-082 barrier and backend-only operator authorization
  to recover verified projection/inbox and classify interrupted push submissions
  locally, retaining conflict reservations, audit history and closed writers.
- [x] Complete isolated real OS push delivery and native notification opening on
  both physical platforms in foreground, background and process-closed states.
- [ ] Complete real multi-service controls/destination admission; the demo worker
  and the isolated transport rehearsal are not live coverage integration.
- [x] Add opt-in native role/cancellation acceptance with enlarged text and fresh
  read-back; validate both Android phone sizes and retain iOS visual evidence.
- [x] Complete the bounded physical assistive-technology journeys and native device
  matrix recorded in `review.md`, including API 29 and maximum-text/keyboard rechecks.
- [ ] Complete Android/iOS, Sheets and notification integration (outcome group 3).

Detailed tasks below describe the complete live feature. An emulator-only subset
is not completion of those production tasks. See `plan.md` for the current boundary.

## 0. Live activation decision gate

- [x] Record the [member text approved on 18 November](ratification.md#decision-record-and-follow-up)
  and link it from the English and Spanish requirements.
- [ ] Link the official minutes reference when available.
- [ ] Reconcile D01–D15 with contracts, implementation and tests. Record which
  approved rules already have evidence and which require changes.
- [ ] Record the agreed technical scope in this spec and issue #268.
- [ ] Obtain maintainer approval of the reconciled scope and verify shared acceptance
  before requesting separate live activation authorization.

## 1. Threat model and contracts

- [ ] Define coverage case, offer, response, candidate snapshot, selection,
  completion, reserve, and credit-ledger states.
- [ ] Define immutable ownership versus effective assignment fields.
- [ ] Verify the proposed idempotent `excusedDeparture` accounting against the
  approved departure rule, including slot, owner, cursor, round closure, completion,
  failure and credit effects.
- [ ] Map every HU-082 predicate transition reason across frozen/unfrozen and
  preview/stage/public states. Define deterministic remove/append, reason-coded
  `excusedIneligible` versus coverage, and re-entry without position revival.
- [ ] Define actor permissions, deadlines, idempotency keys, versions, stable
  error codes, notification types, and audit retention.
- [ ] Define committed candidate snapshot plus non-manipulable seed derivation,
  no-reroll evidence, and remaining-order retry semantics.
- [ ] Define pending accepted-coverage eligibility and credit stacking cap/proximity,
  deterministic order, cancellation, and consumption. By default, block a second
  same-type acceptance while coverage is accepted/incomplete and then while its
  earned credit is pending. Verify release on cancellation or failure without credit.
- [ ] Define the complete same-type ledger version included in planner
  snapshots/digests and the atomic activation precondition.
- [ ] Threat-model forged completion/credit, self-assignment, replay, late
  response, candidate manipulation, demotion, and cross-environment access.
- [ ] Add RED state-machine, candidate, draw, credit, and Rules/security tests.
- [ ] Add shared Android/iOS wire/lifecycle fixtures.

## 2. Backend workflow

- [ ] Add versioned coverage/reserve/credit contracts and Firestore docs.
- [ ] Implement reserve FIFO and response windows as ratified.
- [ ] Implement volunteer collection and deterministic tie-breaking as ratified.
- [ ] Implement committed, non-manipulable compensated draw with no reroll and
  remaining-candidate retries from the original ordering.
- [ ] Implement explicit admin fallback and cancellation.
- [ ] Apply effective assignment without changing rotation ownership.
- [ ] Exclude both adjacent effective delivery leads from coverage/credit candidates.
  CAS predecessor/current/successor assignment, completion, and revision; reject
  equal-adjacent or stale results without side effects.
- [ ] Recompute only an uncompleted predecessor's planned helper. Freeze actual
  helper UID/source revision/time at completion and preserve it through later
  coverage/credit/HU-016 changes and cross-season races.
- [ ] Regenerate departed members only out of unfrozen rounds. For frozen rounds,
  preserve cohort/owner and implement the ratified public-coverage plus unpublished-
  tombstone/coverage rule without moving unrelated published rows.
- [ ] Keep tombstone/`excusedIneligible` provisional until activation atomically
  commits it with cursor/round closure and a fully staffed physical delivery/market
  unit. On any staffing/invariant failure, commit nothing and use the ratified
  coverage/admin fallback or blocked state.
- [ ] Implement versioned eligible/ineligible transitions using role/company/status
  revisions. Invalidate candidates, replan only unfrozen cohorts, preserve frozen
  owner/cohort, and send later re-eligibility to reserve/next unfrozen round.
- [ ] Publish notifications and terminal states idempotently.
- [ ] Issue credit only after authoritative coverage completion.
- [ ] Attempt one credit at the first eligible unactivated same-type occurrence
  and retry at each later eligible unactivated occurrence after deferral.
- [ ] Keep preview/stage ledger effects provisional and consume only with atomic
  activation of the exact candidate revision; invalidate on any intervening
  relevant ledger-version change.
- [ ] Plan one delivery slot or complete market group atomically, advancing owner
  positions while excluding all tentatively resting owners and existing market
  assignees from effective work in that unit.
- [ ] For delivery, treat adjacent-lead distinctness as a hard staffing constraint;
  reverse-backtrack/defer a credit when N=2 or another cohort has no valid filler.
- [ ] Roll back tentative consumptions in reverse queue order until the unit is
  staffable; make each restored owner work/serve that normal position and advance
  the cursor while preserving only their credit for retry.
- [ ] If deferral still leaves a unit unstaffable, verify that activation stays
  blocked and the case goes to administration with no change to the credits.
- [ ] Preserve market distinctness, delivery handover, HU-016 swaps, and HU-082
  cursor invariants.

## 3. Security and observability

- [ ] Update strict Rules so backend-only fields cannot be forged by clients.
- [ ] Prove actor permissions for member, selected member, admin, inactive member,
  and wrong environment.
- [ ] Persist candidate/exclusion/algorithm input and transition evidence.
- [ ] Add structured logs/metrics for stuck cases, exhaustion, retries, and credit
  failures without exposing sensitive member data.
- [ ] Define operator reconciliation for partial notification/projection failure.

## 4. Android

- [ ] Add Domain/Data coverage, offer, response, and credit contracts.
- [ ] Add member vacancy/volunteer/offer/final-assignment/credit states.
- [ ] Add admin oversight and explicit resolution path.
- [ ] Fence operations to session, UID, environment, and authorization.
- [ ] Add localized copy, errors, deadlines, accessibility, adaptive layouts, and
  notification deep links.
- [ ] Add unit, repository, operation-safety, and connected UI tests.

## 5. iOS

- [ ] Add equivalent Domain/Data coverage, offer, response, and credit contracts.
- [ ] Add equivalent SwiftUI member and admin states/flows.
- [ ] Own and cancel work under the correct MainActor presentation boundary.
- [ ] Fence operations to session, UID, environment, and authorization.
- [ ] Add localized copy, errors, deadlines, accessibility, adaptive layouts,
  previews, identifiers, and notification deep links.
- [ ] Add Swift Testing, operation-safety, presentation, and UI smoke coverage.

## 6. Sheets projection and regression

- [ ] Project effective assignment and approved coverage metadata through the
  HU-083 adapter.
- [ ] Prove Sheet import cannot award credit, change ownership, or manipulate
  candidate evidence.
- [ ] Re-run HU-016 reciprocal swap and HU-082 rotation boundary suites.
- [ ] Reconcile coverage state, shift assignment, notification, and Sheet row.

## 7. Validation after approval

- [ ] Run Functions `npm run lint` and `npm run build`.
- [ ] Run focused coverage/credit/draw/security/Rules suites.
- [ ] Run Android unit and lint gates plus connected UI tests.
- [ ] Run iOS focused tests, `fast-unit`, `ui-smoke`, `release-gate`, and
  SwiftLint.
- [ ] Run local/emulator journeys for every ratified branch of the selection
  hierarchy without a shared-project deploy.
- [ ] Cover the two-person delivery minimum, all-credited cohorts, overlapping
  accepted coverage/stacking policy, committed-seed grinding/reroll rejection, consecutive credits,
  queue wrap, deterministic rollback, ledger drift after stage, and every
  ratified reserve-exit boundary.
- [ ] Cover delivery/market `unfrozen|frozen x preview|stage|public` departures,
  tombstone retry/concurrency, cursor/round closure, next real slot, no false
  completion/credit/replacement owner, and any ratified coverage alternative.
- [ ] Cover tombstone atomic-unit activation for delivery N=2, market N=3, and
  multiple losses; prove zero mutation when the next physical unit is unstaffable.
- [ ] Cover active eligibility drift and reversal for common purchase manager, real
  producer, inactive status, and concurrent predicate revisions across that matrix;
  prove no old position revival or partial state.
- [ ] Cover N=2 adjacent-filler rejection, coverage/credit/swap at cross-tab/season
  boundaries, and completion-versus-assignment CAS races; prove completed helper
  history is frozen and no uncompleted lead equals its planned helper.
- [ ] Run Android/iOS accessibility, adaptive layout, localization, role, and
  parity matrix.
- [ ] Run `git diff --check` and reconcile every criterion with evidence.

## 8. Closure

- [ ] Attach assembly decision, test evidence, manual journeys, parity matrix,
  and residuals to issue #268.
- [ ] Update spec DoD and all bilingual technical/data documentation.
- [ ] Link focused commits and PR.
- [ ] Do not infer production deploy or live mutation authority from closure.
- [ ] Record a separate HU-085-equivalent activation story as the remaining live
  gate after assembly-approved implementation evidence.


## Grouped native administration — 2026-10-26

- [x] Add authenticated administrative projections and atomic stale-context guards.
- [x] Connect derived reserves and explicit permanent departure on both native apps.
- [x] Connect exact planner-derived ten-week exception choices on both native apps.
- [x] Verify replay/session/security boundaries and native behavior in local gates.
- [x] Independently review and record concrete manual checks for the maintainer.

- [x] Finish the original bounded iOS new-form physical acceptance on iPhone 11 (2026-10-26, before the keyboard-placement correction): reader/focus/reason/acknowledgement/maximum-text/keyboard and independent-button direct touch.
- [x] Resolve the two invalid-frame runtime warnings: verified native iOS 26.5 accessory passes fixed width +infinity; navigation-bar dismissal avoids it and preserves behavior. Corrected full gate on frozen source: 938 passes/five expected skips/zero failures and zero compiler/analyzer/runtime issues; temporary configuration restored.
- [x] Confirm the corrected navigation-bar Hide keyboard action and full accessibility-size header on iPhone 11/iOS 27.2 with VoiceOver (2026-10-27, frozen 8877 source): departure title/action read fully, keyboard hides retaining Prueba, Back returns focus to Register permanent departure; no submission.
- [x] Complete the bounded Android new-form physical matrix on Xiaomi/Android 14: TalkBack reading/return focus, native XXL/1.5 text, reason/keyboard/cancellation, all three direct-touch actions, and authenticated local reserve/departure/exact-spacing writes and read-back. Original APK restored; TalkBack off, final normal font 1.0 preserved, demo services stopped. Earlier coverage/push results remain separate evidence.
- [x] Investigate the separate Xcode 27.1 AppIntents warning: the supported disable option emits a replacement warning; preserve the explicit limitation without warning filters, unused imports or an undocumented project setting. Application/build configuration remains unchanged.

## Authenticated normal-app composition — 2026-10-27

- [x] Reuse one environment-bound Firestore coverage implementation and preserve fixed-demo guards.
- [x] Add exact authenticated access/action endpoints and transactional readiness/identity checks.
- [x] Connect normal Android/iOS sessions, forms, navigation and coverage notification routing.
- [x] Verify token/session/account/environment drift, disabled access and immutable retry intents.
- [x] Complete Functions/Android/iOS validation and independent review with bounded evidence.
- [ ] Complete the separate operational dependencies before enabling shared coverage.

## Shared Sheets/notification coordination — 2026-10-27

- [x] Commit/push the validated normal-app composition as `be3fde49` and verify exact remote identity.
- [x] Bind every public coverage write to its atomic private receipt/outbox and exact commit metadata; preserve planner audit first and ordinary manual edits.
- [x] Reuse the global HU-083 submission pointer and partition fencing for coverage, planner/import and all ordinary export entrypoints.
- [x] Close the public-command-to-worker gap and reject stale ordinary event snapshots before export.
- [x] Persist possible batches before I/O; retain unknown outcomes without automatic resend or TTL release, using existing governed read-only recovery.
- [x] Inject environment-bound effects/recovery/push authority, retain demo wrappers and release one inbox/push path only after verified coverage projection.
- [x] Version the affected-writer inventory with coverage ingress/effects/push and retain independent proof of in-flight drain.
- [x] Add race, crash, corruption, read-back, Rules and HU-083 regression tests, including a real ordinary-writer/coverage transaction interleaving.
- [x] Record final grouped gate/cleanup evidence in `review.md`; new coordination remains local after the delivered normal-app checkpoint.

Shared activation, authoritative source/credit migration, real destination/provider
admission, collective ratification and deployment/operator controls remain open.
The exported composition remains operationally closed; neither native platform
changes in this backend block.
## Initial coverage-state bootstrap — 2026-10-27

- [x] Deliver coordination as `fd225f35`; verify exact remote hash and retain draft PR/open parent.
- [x] Confirm canonical per-environment sources and maintainer declarations: zero pending credits, no known prior active reserves.
- [x] Add deterministic review plan with complete versioned source sets, explicit declarations and conservative blockers.
- [x] Validate existing credit/claim/ledger history and initialize only consistent missing ledgers.
- [x] Add create-only administrative initialization under the existing trusted closed barrier, with source CAS, receipt and safe replay.
- [x] Require the verified initial receipt in normal backend availability without opening operational readiness.
- [x] Provide an offline review command and bilingual operator/user explanation.
- [x] Complete local pure/SDK/Rules gates, independent review and cleanup; preserve native validation boundaries.
- [x] Deliver initial-state implementation as `537188bd` and verify the exact remote hash.
- [x] Prepare a private content-only develop baseline against fresh source reads, retaining the 72 published dates/108 ordered places and approved synthetic lineage; report helper/horizon/legacy differences explicitly.

- [x] Establish and review the canonical base-planner state in shared Develop. The four current, source policy and rotation documents missing on 27 October were part of the verified baseline on 24 November. [Verified initialization](review.md#verified-develop-initialization-on-24-november-2026).
- [ ] Resolve the 62 legacy representation, 53 helper projection differences and two missing market months in the governed migration/preview, retaining the published dates and ordered assignments; obtain real Drive/admission authority and rehearse the exact inverse.
- [ ] Verify the complete plan, operational handoff and shared read-back for each environment. The Develop portion was completed on 24 November. Production activation remains with HU-085. [Verified Develop initialization](review.md#verified-develop-initialization-on-24-november-2026).

## Controlled develop migration rehearsal — 2026-10-27

- [x] Deliver the content preparation as `73001988` and verify the remote hash.
- [x] Prepare the exact emulator-only migration and recovery, retaining raw legacy before-images and current published dates/ordered assignments.
- [x] Reuse trusted barrier/admission/fences; measure and apply the full forward/inverse (203/140 writes), retaining terminal/audit evidence and an advanced closed security epoch.
- [x] Rehearse actual handler dispositions, replay, stale/extra/ABA source, lost acknowledgement and recovery guards with zero external transports.
- [x] Rehearse 53 helper projection changes and exact literal reversal through the existing Sheets adapter; report the two missing market months and real-authority gaps.
- [x] Complete independent review, relevant backend gates, private evidence and secret-safe operational handoff; keep shared activation closed.

Accepted local evidence: [rehearsal guide](../../../docs/testing/hu084-develop-migration-rehearsal.md).

## Develop operational inspection preparation — 2026-10-27

- [x] Deliver the controlled migration/inverse rehearsal as `0b5ceabb` and verify its remote hash.
- [x] Refresh read-only develop/project observations and document actual Rules, identity, version and index gaps.
- [x] Align the documented writer inventory with compiled v3 (26 writers).
- [x] Prepare a private develop-only inspection with read scopes, bounded version/ACL capture and sanitized non-executable results.
- [x] Validate 58 provider/HTTP/composition/regression tests, lint/build, focused CJS checks and independent reviews.
- [x] Deliver inspection preparation as `4b179d10` and verify its remote hash.
- [x] Authorize and establish dedicated private-inspection identities and deployment, without changing unrelated credentials or existing writers.
- [ ] Establish effective external writer controls and actual closure/drain bindings before any real migration proposal is admitted.

## Dedicated private inspection identity — 2026-10-27

- [x] Authorize the identities/permissions for only the private develop inspector; preserve existing writers and production configuration.
- [x] Create dedicated runtime and invoker identities without user-managed keys or direct project roles; bind source to both exact accounts.
- [x] Verify inherited deployment `actAs`; add only temporary OIDC creation on the invoker and prepare removal of that exact binding.
- [x] Validate 58 tests, lint/build and a one-target package with isolated develop environment and no legacy Runtime Config read.
- [x] Verify the maintainer's manual reader grant on the develop workbook (connector sharing denied).
- [x] Deploy only `inspectDevelopShiftMigration`; verify dedicated runtime/private invoker and unchanged metadata/revisions for all 19 existing Functions.
- [x] Validate 63 local tests and real HTTP 403/405/400/400/200; capture six tabs under stable Drive version 259 with unavailable detailed ACL reported as null.
- [x] Remove the exact temporary OIDC binding; verify empty direct policy, actual token creation denied with 403, zero user-managed keys and unchanged Artifact Registry cleanup policy.

## Reversible develop writer-control preparation — 2026-10-27

- [x] Reuse #268/#269 and the current branch; capture fresh Rules release/source, Function/IAM metadata and visible workbook writers without changing controls.
- [x] Prepare a temporary all-develop client-write deny from the exact deployed Rules, preserving reads and production predicates.
- [x] Pass 12 isolated emulator cases with real stored-image comparisons, producer/admin/read parity, explicit Admin bypass and Rules-only pre-write restoration; pass build/lint and focused CJS checks.
- [x] Audit immutable deployed sources of the six legacy writers; confirm absent develop/epoch/in-flight guards and unsafe generic config fallback.
- [x] Map the 26 compiled writer IDs, capture prior/reversal conditions and prepare the blocked private packet and bilingual runbook.
- [x] Record the maintainer's declaration of only app/actions-here writers; keep it distinct from technical exclusion.
- [x] Deliver this preparation as `f105ca5c`; exact remote HEAD verified, without deployment or closure.
- [ ] Reconcile deployed private client-write authority with the compiled writer groups/targets and accepted revision/digest before barrier admission.
- [x] Design and locally rehearse selective admission/retention against the exact audited legacy source, preserving positive production callback behavior and conservative in-flight uncertainty.
- [ ] Establish actual durable develop delivery and reconcile invocations from old revisions before deploying a real bridge.
- [x] Verify owner-only lock capability and reversible isolated-copy owner/service-account canaries.
- [ ] Resolve actual-file ACL/control-plane authority and a transition under
  ADR-0021's bounded owner-cooperation policy before real application; all other
  writers and automated owner-credential paths remain controlled.
Shared runtime/operator/Drive admission, complete post-drain capture, actual
application/rollback authorization and full annual preview remain open.

## Selective pause and isolated Sheets copy — 2026-10-28

- [x] Deliver the prior Rules/control preparation and verify local/remote `f105ca5c`.
- [x] Bind the local pause design to the exact audited deployed JS; keep normal exports/configuration unchanged.
- [x] Validate 20 emulator cases, build/lint, focused CJS syntax and independent review: production bypass, durable develop admission/retention, duplicate integrity and conservative uncertainty with the exact legacy callbacks.
- [x] Create a separate private native Sheets copy and a dedicated canary tab; leave original develop/production data untouched.
- [x] Obtain explicit session `drive.metadata` consent; verify actual owner capabilities, absent restrictions and a positive owner write followed by restoration.
- [x] Complete owner/service-account positive-before, denied-during and recovered-after copy canaries, exact own-lock reversal and temporary-access cleanup.
- [x] Record final local validation, independent copy-image/restriction review and verified ACL/IAM/OAuth cleanup; preserve `canApply:false` and unresolved old-in-flight/delivery/inventory gates.
- [x] Deliver this rehearsal as `f5c3b5db`; exact remote HEAD verified.

## Exclusive backend handoff design and rehearsal — 2026-10-28

- [x] Commit/push the accepted pause/copy-lock group and reuse #268/#269/current branch.
- [x] Refine masked metadata for six exact legacy Functions/Run revisions and four Eventarc/subscription configurations; distinguish configuration from absent runtime/queue census.
- [x] Inspect existing custody/external-fence/barrier contracts and accessible Shared Drives without changing resources.
- [x] Prepare the bilingual three-lane design and custody alternatives; record the
  later explicit owner-cooperation choice in ADR-0021 and align HU-085.
- [x] Rehearse committed capture with lost SDK acknowledgement, duplicate/conflict handling and current-state reconciliation without legacy callback/notification replay; do not infer broker durability.
- [x] Rehearse pre-pause and recording-provider-accepted late work, unknown history/uncertainty refusal, initialized epoch/revision checks and stale-command rejection in the fixed demo emulator.
- [x] Validate 28 joint passes (eight new plus 20 unchanged), build/lint and both CJS syntax checks; reject fixture output as a live barrier proof, independently review and retain private evidence.
- [x] Record remaining external authority/queue/inventory/procedure gates without
  fabricating closure or authorizing a live migration; all local outputs retain `canApply:false`.
- [x] Record the provisional personal-account assumption and accepted bounded
  owner-cooperation policy in bilingual ADR/spec/runbook documentation.
- [x] Implement and locally rehearse version 2 maintenance entry with bound
  owner/file/window/confirmations, other-writer controls, expiry, drift and
  uncertain outcomes; keep real provider/Sheets procedure integration pending.

The group was validated against `f5c3b5db`. Durable live intake, complete
old-work control/reconciliation, writer authority and the revised maintenance procedure remain
open; the local suite cannot close them. No native source or shared resource changed.

## Owner maintenance contract adaptation and local rehearsal — 2026-10-28

- [x] Deliver the preceding handoff/policy group as `3aafe4e8`; verify exact remote HEAD and reuse #268/#269/current branch.
- [x] Record the approved local-only scope and choose an explicit versioned variant in the existing barrier/retention/CAS architecture.
- [x] Implement bounded agreement parsing and bindings without treating owner cooperation as technical `fenced` evidence.
- [x] Integrate the variant through exact writer inventory, trusted checkpoint, immutable evidence retention/replay and maintenance CAS; preserve default strict behavior and other-writer/drain controls.
- [x] Rehearse stale/expired/wrong agreement, editor/authority/content drift, reported edits and uncertain operation outcomes through guarded local effects and actual emulator persistence.
- [x] Pass 438 joint emulator/regression tests with zero failures/skips, Functions build/lint and independent source review; update bilingual guidance and private evidence with exact results.
- [x] Record remaining provider/copy/live-admission gates and keep production, native apps and shared permissions unchanged.

The group was validated against `3aafe4e8`. Version 2 covers maintenance
entry with an unchanged workbook baseline and historical CAS receipt reads;
later Sheets batches still need their expected-postimage guard and actual
provider composition before any safe-copy or live window is authorized.

## Real control read-backs and guarded Sheets operations — 2026-10-28

- [x] Deliver owner-entry implementation as `2690528e`, verify remote HEAD and reuse #268/#269/current branch.
- [x] Record narrow implementation/read-only scope and verify the existing seven-tab copy without changing permissions/content.
- [x] Extend the existing Drive/Sheets reader with restrictions/capabilities and explicit incomplete/denied evidence; compose it with reviewed agreement/technical prerequisites.
- [x] Bind and guard the existing consumer's exact batch/before/expected-after images and require fresh controls for apply, inspect and completion.
- [x] Extend existing submission receipts/pointers with immutable owner binding and sticky incidents; reject unguarded schema3 recovery and uncertain automatic resubmission.
- [x] Validate real Firestore receipts/exclusion plus the real Sheets adapter with recorded Google protocol; preserve strict/legacy paths and original/production canaries.
- [x] Prepare the copy-only identity/window/operations/read-back/recovery packet and record any concrete user action still needed without applying it.
- [x] Complete Functions build/lint, five CJS syntax checks, 622 joint passes with zero failures/skips, independent review, bilingual guidance and private evidence; keep shared live readiness blocked.

Local/uncommitted against `2690528e`; 29 new concrete-composition emulator cases
cover fresh identity/controls, agreement/TTL/epoch drift, changed/restored reports,
preservation, cached evidence, one physical batch and lost acknowledgement.
Copy execution and temporary access/window confirmations remain separately
authorized, as do all original develop/production activation gates.


## Authorized real-copy execution — 2026-10-28

- [x] Add explicit copy-only technical authority and a schema 2 owner/runner
  agreement without fictitious shared writer evidence or a second human operator.
- [x] Bind short keyless token/scopes, fresh provider controls, owned local lock
  and actual SDK counters to existing durable receipts/CAS and isolated demo data.
- [x] Rehearse one real Google batch: 45 requests, ten synthetic market rows, one
  new tab, identical raw before/after images of all seven existing tabs checked
  before completion, completed market command/released lease and zero notices.
- [x] Preserve blocked zero-send incidents; constrain inherited writer acceptance
  to the exact named owner and verify short-token SDK refresh configuration.
- [x] Verify owner-only copy ACL, disabled fresh identity without keys/project
  roles/bindings and denial of the still-valid bearer plus a new mint.
- [x] Pass Functions build/full lint and 661 joint emulator/regression tests with
  zero failures/skips; preserve the earlier 622-case local history.
- [x] Include both reviewed groups in the authorized delivery checkpoint; record
  exact commit/remote verification in #268/#269 and draft PR #278.
- [ ] Establish durable shared develop intake and actual old-writer/effect and
  effective-authority controls before a shared maintenance/migration packet.

The provider result is limited to the authorized copy and localhost demo
Firestore. No original/production I/O, shared deploy or notification release
occurred. Private evidence is retained in `2026-10-28-isolated-copy-rehearsal`;
HU-084/HU-085 remain open and shared admission remains `canApply:false`.

## Durable develop intake and selective compatibility bridge — 2026-10-28

- [x] Add an owned, exact-project Firestore capture adapter outside the deployed
  broad client Rules; atomically retain typed images/chunks, delivery identities
  and a monotonic capture revision before acknowledging the callback.
- [x] Reject conflicting duplicates, unsupported values and oversized envelopes;
  preserve ambiguous/old history without automatic replay or closure claims.
- [x] Prepare four exact-develop retry-enabled collectors and wrappers for the
  six byte-pinned deployed callbacks; original event destinations also capture
  during overlap and original develop HTTP paths reject before business work.
- [x] Generate a separate allowlisted package with the exact legacy lockfile,
  an empty buildpack hook and explicit preservation of existing runtime settings;
  cap new collectors at 20 instances and require exact four/six target selectors.
- [x] Refresh only the six live Functions' configuration/source provenance and
  bind the unchanged legacy source and private runtime/environment hashes.
- [x] Pass Functions build/full lint and 697 joint tests, zero failures/skips;
  execute the generated JavaScript for six positive production paths plus two
  omitted-environment HTTP paths, matching baseline traces and after-images.
- [x] Install the actual packaged legacy SDKs separately and execute 20
  capture callbacks locally, including raw protobuf: ten logical captures/ten
  delivery records, no
  Sheets/FCM submissions and no reset of existing runtime metadata in the manifest.
- [x] Obtain explicit first-phase authorization, deploy only the four new develop
  collectors, verify private invocation/retry/filters/limits and the exact
  deployed source, and prove the six old Functions unchanged.
- [x] Correct the actual protobuf snapshot readTime boundary; accept all four
  original create events and both written-delete events through provider retry,
  without recreating/pulling/seeking/replaying messages; verify four CAS-cleaned
  probe documents remain absent and keep all failed-attempt evidence.
- [x] Separately authorize the six compatibility updates after the accepted
  capture phase and prepare their bounded pause/recovery handoff.
- [ ] Reconcile earlier invocations, retry-disabled failures and provider effects;
  connect current effective authority to the existing trusted closed barrier.

This source group is included in the maintainer-authorized delivery checkpoint.
At the first-phase checkpoint only the four new develop collectors were
live; the six legacy Functions were unchanged. Four authorized temporary
source records were created/deleted and six original events are retained in the
private journal. No original/production Sheet I/O, production data change or
trial notification send occurred.
The intake retains `legacyUntracked:true`; `canApply:false` remains mandatory.

## Selective old-develop containment and bounded reconciliation — 2026-10-28

- [x] Deliver the accepted intake group at `76a96826`; verify local/remote/PR
  heads and synchronize #268/#269 plus draft PR #278 without closing them.
- [x] Read a bounded, common-readTime census of the four actual develop source
  collections and private journal; preserve raw documents outside Git.
- [x] Refresh the all-region/both-generation inventory: exactly six updates,
  zero creates/deletes; verify four unchanged collectors and runtime/configuration.
- [x] Prepare the accepted-source package, four create-only/CAS-cleaned probes,
  two develop-only HTTP checks, source/config/traffic read-back and stop/forward
  repair policy; disclose retention of all develop notices, including orders.
- [x] Obtain explicit authorization for these six shared Function updates and
  four bounded develop probes, without Sheets/FCM/Rules/IAM/production data changes.
- [x] Update the dispatcher first, verify it, then update the other five;
  verify all six immutable sources, runtime/permissions/filters and latest traffic.
- [x] Verify the two HTTP 503 responses, six logical probe events and conditional
  cleanup; compare the unchanged business-document census before/after.
- [x] Add and validate an offline inspector of exact source/capture/delivery
  sets, hashes and versions, with no replay and no closure or apply authority.
- [x] Record the actual containment result separately from historical effects,
  client writes and effective-authority controls; keep shared maintenance closed.

The six updated immutable sources match the accepted package; runtime, permissions,
filters/retries and 100% latest traffic are verified. Four collectors and 14 other
Functions remain unchanged. The two HTTP 503 checks and six event requests on the
updated revisions are positively observed in a complete paginated log window.
Four probes are CAS-cleaned; the private journal now contains twelve verified
events/deliveries and revision twelve. All 183 business documents/versions are
unchanged. The final offline inspector rejects equal-version content/createTime
contradictions and passes 16 tests plus syntax, Functions build/full lint.
The accepted 697-test/packaged-SDK baseline is reused for unchanged bridge code.

This completes containment of new executions at these six develop entry points,
not historical effect closure. There are zero current planning requests and
117 historical notices with no automatic resend; three missing dispatch summaries
belong to administrative broadcasts from 2026-04-01. All external outcomes retain
their original uncertainty. Direct clients and effective-authority controls are
still pending, and shared maintenance/migration stays closed. No original Sheet
I/O, production business mutation or test FCM send occurred. The maintainer
authorizes this source delivery; exact commit/remote verification is recorded in
#268/#269 and draft PR #278. All eight accepted file hashes match before the
delivery-only wording/changelog edits, so the build/lint/16-test gate is reused.

## Remaining develop operational controls — 2026-10-28

- [x] Deliver `f141a902` and verify remote/PR heads; retain the existing open issues.
- [x] Refresh Rules release/source and read real IAM/runtime/key metadata without
  changing permissions, credentials, deployments or business data.
- [x] Prepare an immutable Rules-only packet with exact source/release checks,
  explicit all-develop-client scope and no automatic restoration.
- [x] Add a stable complete-source/journal set binding; preserve provenance,
  historical uncertainty and closed maintenance admission.
- [x] Prove current census/retained records cannot impersonate a trusted hold or
  disabled/isolated controls, even after rehashing.
- [x] Extend the Rules matrix to products, orders/orderLines, notices, global
  config and devices; pass build/full lint and 159 joint tests without skips/failures.
- [x] Prepare/review one regular temporary Auth account and one fictitious source
  to verify actual Firebase-ID-token admission before/after publication, with
  exact cleanup and a single-attempt receipt; do not store credentials.
- [x] Obtain and apply the concrete Rules/Auth/probe authorization; verify the
  live candidate, client denials/reads, cleanup and unchanged business/source sets.
- [x] Resolve ADR-0022 explicitly; owner-only cooperation does not
  silently amend Firestore administrative authority or automatic-writer controls.
- [ ] Complete real server admission, outstanding-effect and current-authority
  evidence before connecting a successful trusted control plane or entering maintenance.
- [x] Read the remaining nine HTTP/three scheduled deployed sources and exact
  Scheduler bindings: preserve the newer access resolver and actual develop-only jobs.
- [x] Correct inventory v4 with three mandatory Scheduler controls and reject
  missing/enabled/pending/in-flight jobs and incomplete v3 evidence before any CAS.
- [x] Revalidate after the core correction: 394 planning tests and a separate
  155-case controls/regression run, zero failures/skips; build/full lint pass.
- [x] Separately authorize/read back the exact three-job pause, preserving the
  actual develop-only configuration and one attempt per job.
- [ ] Reconcile prior invocations independently; pause does not prove drain.

The approved Rules-only attempt completes inside the twenty-minute window.
Source/release read-back matches baseline/candidate; the real authenticated client
proves create200 before, then update403/read200/delete403/create403. The owned Auth
identity and fictitious source are cleaned and read back absent. All 183 business
documents and twelve events/deliveries/revision twelve preserve their stable set.
Independent post-read verifies all 24 Function configurations/provenances, IAM,
nine service accounts and inspected policies/keys unchanged; three jobs remain
enabled. ADR-0022 is accepted for develop human capability only. Its versioned
contract/confirmations, server admission, job containment and earlier effects still
block maintenance. Executable hashes are unchanged, so build/lint and the 394/155
runs are reused. Native apps are unchanged. The maintainer authorizes this source
delivery; definitive commit/remote verification is recorded in #268/#269 and PR #278.

## Grouped administrator/server closure — 2026-10-28

- [x] Commit/push the accepted client Rules/policy checkpoint as `e29b6bdd`.
- [x] Implement explicit develop administrator v3 using existing intake/Sheets
  evidence, CAS, incidents and receipts, preserving strict v1/owner v2.
- [x] Prepare exact-source eight/one HTTP packs with pinned locks, preserved
  callbacks and explicit direct/effective develop denial.
- [x] Complete independent review, Functions build/full lint, 400 planning and
  separate 228-control emulator cases, zero failures/skips.
- [x] Accept exactly three PAUSED reminder jobs with unchanged semantic config
  and no invented prior-operation drain.
- [x] Separately authorize/update/read back the nine scoped HTTP handlers:
  exact deployed archives, preserved controls and seven 503/two existing IAM403.
- [ ] Bind actual complete participant confirmations, technical authority and
  earlier-effect reconciliation before shared maintenance admission.

## Prior develop operations: approved reconciliation — 2026-10-28

- [x] Commit/push the accepted administrator/server closure as `afbcd098`; verify
  remote and draft PR head, preserving both open stories and the existing branch.
- [x] Refresh the complete develop census without business/journal writes.
- [x] Bind synthetic captures to exact probe versions, accepted receipts and
  cleanup; compare source-level no-effect arguments with bounded runtime logs.
- [x] Inspect recent develop-only reminder executions and actual log retention;
  do not infer historical completeness or drain from absent records.
- [x] Implement/review/test the bounded offline reconciliation using inspectCensus,
  preserving possibly-delivered/no-replay history and all admission blockers.
- [x] Seal the measured classification, explicit residuals and next finite gate;
  keep physical handoff and migration admission false.

## Develop queues and maintenance-window preparation — 2026-10-28

- [x] Commit/push prior reconciliation as `4cb21682`; verify remote/draft PR.
- [x] Read eight exact trigger/topic/subscription bindings, metric scope/lag and
  service revisions without consuming/ACKing messages; retain shared UNKNOWN.
- [x] Identify four actual private backlog/500 conflicts and confirm five planning
  authority paths absent; do not infer a maintenance epoch or drain.
- [x] Implement/review/test lossless delivery observations and backwards-compatible
  inspection, preserving original records and strict core/identity rejection.
- [x] Prepare the four-private-collector-only packet with exact SDK/config/source
  bindings and obtain separate deployment authorization after local validation.
- [x] Verify natural redelivery retention, current source set and bounded metrics
  after any authorized update; keep shared/absent metrics as UNKNOWN.
- [x] Record the proposed window, real participants/operator requirements, remaining
  control/bootstrap gaps and explicit NOT READY status without starting a window.

Local gate: full Functions build/lint and147 joint tests pass, zero failures/skips.
The exact four-export/seven-file packet and GET-only guard are independently
reviewed; all24 Functions still match the baseline. Separate deployment approval
and natural-retry acceptance remain pending. See the bilingual queue/window guide.

Acceptance on 2026-10-29: four natural HTTP2xx requests are correlated by exact
CloudEvent ID/source labels, service and new revision; the bounded query has no
HTTP4xx/5xx or application errors. Four metadata observations differ only in
traceparent; original183 sources/twelve events/twelve V1 deliveries/chunks and
versions are preserved. Revision/deliveryCount16, eventCount12. All four source
archives and controls match; other20 Functions unchanged. Eight unchanged
executable-input hashes retain build/lint and147 tests. Shared UNKNOWN and bootstrap/
provider-sourceScope/participant requirements still block maintenance admission.
The maintainer authorizes source delivery; exact Git/remote evidence is recorded in #268/#269 and draft PR #278.

Final bounded queue observation (2026-10-29): latest returned backlog samples are
0/0/0/1 across the four private subscriptions. Four correlated HTTP2xx responses
and preserved metadata do not establish broker ACK/drain; the remaining value1
is unresolved, not silently treated as metric lag. Shared missing series remain
UNKNOWN. Next operational step is to reconcile that residual provider delivery
before claiming private queue drain or preparing real maintenance admission.

## Delivered repair and residual reconciliation — 2026-10-29

Repair delivered as `3977fd6f2df13d87748c7db1e3dd31ed36b8db1d`; remote and draft
PR match. Read-only residual reconciliation observes one provider ack_204/push ACK
in00:30–00:31 UTC and backlog/oldest-age0 at00:36/00:37 UTC for the private shift
subscription. Fresh183-source/12-event/16-delivery census is unchanged; no new
requests/errors in the later bounded query. Historical residual reconciled; recent
missing metrics remain UNKNOWN and do not admit maintenance. Next: provider/sourceScope
control and controlled bootstrap before participant/window commitments. See the
bilingual queue/window guide. Only this new evidence documentation remains local.


## Shared triggers and initial planner preparation — 2026-10-29

- [x] Deliver residual reconciliation as `3dbbd4da`; verify local/remote/draft PR heads.
- [x] Compare all eight deployed immutable-source/configuration bindings, normalizing
  filter order only; retain shared no-retry/private retry policies and production routing.
- [x] Refresh the183-source/12-event/16-delivery census and five-path absence evidence;
  preserve the prior stable set digest and UNKNOWN drain counters.
- [x] Prepare an offline source-scoped control review and initial-state recipe using
  the existing72-turn content and rotation checker, without an executable state.
- [x] Retain both round2/index22 cursors; keep sheetsSubmission absent until needed.
- [x] Pass build/lint, focused CJS lint and60 joint tests without skips; align EN/ES evidence.
- [x] Integrate trusted capture-only source controls with barrier verification and
  rehearse atomic initial authority creation as one block, including rejection/recovery
  (local implementation below; real operational admission remains pending).
- [ ] Refresh actual cohort/workbook/source-policy bindings, separate causal drain and
  complete participant commitments before any shared maintenance or migration write.

Only the first delivery is committed/pushed. New preparation changes remain local;
no deployment, migration, Sheets or FCM is authorized or performed in this block.


## Source-scoped barrier and bootstrap/recovery rehearsal — 2026-10-29

- [x] Commit/push previous preparation as `51b9c514` with changelog; verify remote.
- [x] Add exact four-pair develop capture proof to existing barrier verification,
  authorized manifests and immutable evidence; preserve ACTIVE production transport.
- [x] Keep prior schemas readable and unchanged absent explicit capture proof;
  reject production, partial routes, unreviewed bindings and unknown/nonzero drain.
- [x] Compose with separate owner/admin confirmation and fresh observation checks.
- [x] Rehearse atomic initialization, exact inverse and idempotent replay with new
  controls; verify partial authority cannot be overwritten.
- [x] Retain real emulator evidence/incidents through the existing repository;
  verify lost-ACK restart blocks replay and preserves committed rows/closed state.
- [x] Pass build/lint, focused CJS lint,72 local and33 emulator tests without skips.
- [ ] Compose actual provider/source-scoped observations and separate causal drain
  through the trusted port, with refreshed workbook/cohort/policy bindings.
- [ ] Admit a separately authorized real window only after current owner/admin
  commitments and all remaining controls are proven; no shared migration occurred.

ADR-0024 documents the additive control evidence. This completes the preceding
local integration/rehearsal checkbox; actual shared control-plane composition and
admission remain open. The new implementation is local and uncommitted.


## Real control/source observations and proposed window — 2026-10-29

- [x] Deliver capture integration as `f7ef299a`; local/remote/draft PR heads match.
- [x] Connect read-only provider ports to the existing eight-function verifier and
  new capture proof, download/check reviewed immutable archives, then re-read controls.
- [x] Read actual Eventarc/PubSub/Run bindings and metrics without pull/ACK/replay;
  preserve UNKNOWN and null causal drain when no series returns.
- [x] Refresh24 Functions, three PAUSED jobs, exact Rules release/source,183-source
  census,48-member planning fields (32 eligible), empty coverage/work collections
  and the four unchanged bounded published-sheet projections.
- [x] Retain scope-invalid shifts index response as UNBOUND; do not infer readiness.
- [x] Prepare one private-inspector invocation plus exact ten-minute OIDC grant/
  cleanup; obtain explicit authorization before the scoped permission mutation.
- [x] Prepare a NOT_READY window with explicit stop conditions, no start time and
  no premature no-edit promise. Preserve initial policy/cursors and higher-epoch recovery.
- [x] Pass Functions build/lint, CJS lint and73 joint observation/preparation tests.
- [x] After explicit authorization, invoke the private inspector once: HTTP200,
  six tabs, version259 before/after and canApply:false. Retry only OIDC mint403
  within the original deadline; remove both grants and independently verify zero
  direct bindings/preserved prior policy. Detailed ACL/owner inventory stays unknown.
- [ ] Resolve source-specific causal drain/prior effects and scope-bound index
  authority; bind actual source policy before requesting concrete window commitments.

This continues the previous trusted-port composition item for measured capture
controls; it does not claim a complete held multi-service barrier. New work is local.

## Index authority and finite drain diagnosis — 2026-10-29

- [x] Bind complete database composite/field inventory and exact shifts inheritance;
  resolve the earlier unbound index-list response without editing indexes.
- [x] Verify the missing declared latest-request index with develop plan-only Explain.
- [x] Prepare exactly one index create, preserve all five existing indexes and ask
  for explicit shared-project authorization; no deploy performed yet.
- [x] Reconcile fresh183-source/12-probe/16-delivery census with retained receipts.
- [x] Read eight subscriptions over24 hours and23 service traffic/revision inventories;
  retain stale/unknown delivery and invocation status instead of synthesizing zeros.
- [x] After explicit authorization, create exactly one index: READY, five old indexes
  and field overrides unchanged; develop Explain returns200 using the new index.
  Refresh the index-configuration binding; retain the initial propagation failure.
- [ ] Establish writer-specific old-work terminality or effective isolation; resolve
  the sampled-telemetry/live-drain contract gap before any maintenance admission.

No new native/backend runtime code or provider mutation; changes remain local.

Authorized index rollout changes only the shared index configuration. No business
write or other deployment; documentation remains local and admission stays false.

## Finite old-work assessment and proposed evidence correction — 2026-10-29

- [x] Account for all31 canonical cooperative writers (25 intake/six activation)
  and separate present routes, prior operations and external authority.
- [x] Read23 runtime/revision inventories: reviewed traffic,284 retired historical
  revisions; retain the explicit absence of invocation/external-terminal proof.
- [x] Prepare bilingual Proposed ADR-0025 without changing accepted ADRs/verifiers.
- [x] Check exact table membership, bilingual local links and diff hygiene.
- [x] Maintainer accepts the contained-delivery evidence alternative on2026-10-29.
- [x] Implement and rehearse it as one grouped change, retaining old
  effects/unknown authority as independent blockers and production strictness.

No provider mutation, migration, deployment or commit is included in this assessment.

### ADR-0025 implementation acceptance — 2026-10-29

Maintainer explicitly accepted local implementation/rehearsal. Four control opt-ins
bind the new evidence alternative into the approved manifest. Eight-route nullable/
nonzero observations and source/core/history bindings cannot relax old business-work,
quiet business-effect, owner/admin or production checks. Offline census projection
preserves append-only captures and legacyUntracked; it never authorizes live entry.
Held receipt drift still stops progression instead of silently refreshing evidence.
174 local tests and37 emulator tests pass without skips, plus build/full lint and
focused CJS lint under Node22.23.4. Initial creation/inverse, late classified versus
unseen events, retained evidence and lost-ACK restart are covered. No native/shared
service change. Work remains local/uncommitted. Next resolve real old business effects
and automated authority before workbook/source-policy/window admission.

### Direct reminder admission correction prepared — 2026-10-29

ADR-0025/observations are delivered as `5f648963398d2e600f70129bc8fdec19317b77aa`.
Read-only authority inspection found that all three PAUSED reminder jobs still target
ACTIVE, directly invocable original develop callbacks. The existing source preparer
now wraps those three callbacks, preserving original production-only behavior and
rejecting whole develop/mixed target sets before data access. New work remains local.
Build/full lint/focused CJS lint,15 local and24 emulator tests pass without skips.
The exact reviewed ZIP and build-source-only update plan preserve all jobs PAUSED,
all other21 Functions, runtime configuration and IAM; no live invocation is proposed.
Deployment requires explicit approval. It closes new admission, not old-call or
external-effect uncertainty. All117 notices remain unreplayed, legacyUntracked stays
true and live maintenance/migration stays NOT_READY. No native changes/parity gap.
See the bilingual `docs/testing/hu084-develop-old-work-boundary.md` guide for package
hashes, preflight/readback requirements and stopping rules.

### Authorized reminder closure deployed — 2026-10-29

The maintainer explicitly authorized the three reminder Function updates in
`reguerta-9f27f`. Sequential build-source-only patches completed and exact source
ZIP/readiness/traffic were verified for all three. Jobs remain PAUSED; effective
runtime configuration/IAM and all other 21 Functions are unchanged. Provider-added
identity metadata is checked against exact function/region values. No Function was
invoked; no business data, Sheets or FCM was written. Private operation/readback
records retain the result; bilingual old-work-boundary guide records revisions and
reconciled preparation incidents. Reuse the unchanged 15 local/24 emulator tests and
build/lint; this turn adds real deployment verification and negative verifier checks.
Code/docs remain uncommitted after `5f648963`. Old work/automated authority and
workbook/window evidence remain open; no replay or maintenance/migration admission.

### Post-reminder effects reconciliation — 2026-10-29

Reminder closure delivered/pushed as `34aa7aaec1b9ddcd44b970b540ec700a4f4e80c1`.
Read-only reconciliation joins12 recent FCM attempt terminals to exact traces,
reviewed revisions and matching Firestore summaries: six token sends reported successful/six
failed by the SDK, without claiming device receipt, non-delivery or replay safety. Three62-row imports
and five probe exits have matching HTTP200s. Current183 sources/12 captures/16
recorded deliveries and six inspected Sheets ranges (742 typed values) are unchanged.
Five negative correlation checks pass; reuse unchanged application acceptance.
The105 older notices are unreplayable/unverifiable history, not a pending-send count.
Stop repeating expired-log searches; next bind actual automated credential/destination
and workbook-writer authority to old-work completion or effective isolation. Keep
legacyUntracked and maintenance/migration NOT_READY. New documentation remains local;
no cloud mutation, production data access or native change. See bilingual legacy-
reconciliation guide for exact bounds, evidence and limitations.

### Effective writer authority reviewed — 2026-10-29

Prior reconciliation delivered/pushed as `713c09020b46d0317399a1dd3fb0d60f8e952286`.
Owner-side metadata identifies one owner, two service-account writers and one inspector
reader on the develop workbook; parent My Drive shows only its owner. Compute runs23
of24 Functions; SDK is a file writer without a Function runtime assignment. All24
source/runtime bindings remain unchanged. Four reviewed accounts have no USER_MANAGED
keys but project delegation/data authority persists. Three jobs PAUSED; no extra Run
service/job in europe-west1, no Build triggers in global/europe-west1, no App Engine
services. Compute inventory is unknown because its API is disabled; no API enabled.
Prepared exact-file writer-to-reader changes for the two service accounts, preserving
production/IAM/owner/inspector. Not authorized/applied; exact permission IDs and fresh
reversible readback are required before mutation. Two human project owners identified
privately for the later window. No source/platform change; docs checks only. New docs
local; maintenance NOT_READY. See bilingual develop-writer-controls guide.

### Develop permission-record checkpoint — 2026-10-29

- [x] Deliver writer-authority review (`048497d2`); acquire exact file/parent ACL records through explicitly authorized metadata-only OAuth reads. Two service writers are direct grants; preserve owner inheritance and inspector reader.
- [x] Prepare exact two-role demotion/recovery requests, sequential whole-ACL checks and unknown/partial-result handling; verify private manifest and revoke temporary access (original token denied 401, no refresh token). New evidence/documentation remains local.
- [x] Apply the separately authorized develop-only writer-to-reader changes. Both identities pass positive batch200 before and read200/canEdit=false/write403 after;742 values unchanged. Temporary account-scoped IAM grants removed; no recovery needed. New operational evidence remains local after `25ed6f63`.
- [x] Join the observed two-account Sheets fence and credential cleanup to validated old/current censuses and owner-role observations in offline preparation; preserve unknown work and NOT_READY.114 focused tests pass; source/jobs/value refresh retained privately. Local after `e6d02cc2`.
- [ ] Resolve earlier external-call completion/isolation and remaining automatic-writer authority; obtain consistent workbook-version/control evidence and fresh owner/admin agreements before proposing the maintenance window. The two-account preparation is not runtime admission.


### Old containers retired; owner isolation prepared — 2026-10-29

Previous preparation delivered as `9f01bae8`. Provider-bound inspection confirms288
old revisions across24 services are RETIRED, current traffic100% with no tags and
stable service readbacks. Added15 tests;129 focused tests/build/lint pass. This closes
old-container execution only; previously submitted effects and other writers remain
independent. Owner OAuth grants include broad Sheets/Drive write access; the known
test account's Google UI reports no linked apps. Prepared transfer of only the same
develop file to that account, demotion of the former owner to reader, parent-inheritance
check, connector probe/value comparison and conditional reverse-transfer recovery.
No ownership/permission change authorized or performed yet. New code/docs local;
maintenance/migration NOT_READY. See bilingual writer-controls guide for scope.


### Owner isolation executed with authorization — 2026-10-29

The exact develop workbook transfer was accepted by the test account; the former
owner is now a reader alongside the three service readers, with restricted sharing.
Same-value Fecha/A1 connector write succeeded before and returns 403 PERMISSION_DENIED
after; reads remain available and all 742 typed values across six ranges are unchanged.
No move was necessary for the observed denial. Parent/permission metadata is now
unavailable to the reader connector; do not fabricate a parent ACL or refresh the
historical owner API record. The preparation binds current UI/probe evidence separately.
141 focused tests/build/lint pass; actual combined evidence remains NOT_READY with
unknown prior effects/other writers and explicit current-parent/version/control gates.
No new OAuth/IAM, global revocation, deployment, FCM or production change. No native
parity gap. New changes remain local after `9f01bae8`. See bilingual writer-controls guide
and private `2026-10-29-develop-owner-transfer` evidence. Next complete remaining automatic
authority/prior effects before a bounded agreed window; HU-084/HU-085 and draft PR #278
remain open. Recovery would require reverse transfer and acceptance.


### Remaining access/effects audit — 2026-10-29

`b69dcf5b` delivered and remote verified. Fresh provider inventory confirms only 24
reviewed Run services globally, no Run jobs/worker pools/instances, three paused
Scheduler jobs, no Build triggers/active builds across 44 locations, nine keyless
service accounts and unchanged project IAM/Rules. Census remains 183 sources plus
12 captures/16 deliveries. Two known calendar probes have exact HTTP 200 terminals
and no Sheets/notice effects. No global old-effect closure is inferred.
The maintainer identifies the existing apps/Functions using `collections`, distinct
from `plus-collections`. Both use the same project; current develop Rules cover both
namespaces and legacy HTTP endpoints are shared. This identifies known callers, not
an exhaustive external-credential inventory. The 105 older notices remain unreplayed
history and residual effects still block admission.
No cloud mutation or production-data read. This audit is documentation only; prior 141 tests/
build/lint reused unchanged. See bilingual writer-controls guide for finite next
steps and private 2026-10-29-remaining-authority-effects evidence. No native parity gap.


### Historical-effect decision pending — 2026-10-29

Access/namespace audit delivered in `d3ae12d9`, remote verified. Offline disposition
of all 117 retained notices passes: 55 no-token, 34 partial, 25 success, three missing
April outcomes; 12 send summaries have correlated terminal receipts. Three imports
and two calendar probes retain separate completion evidence. No replay, fresh cloud
observation or live mutation. Complete historical termination remains unproved.
Proposed [ADR-0026](../../../docs/decisions/0026-accept-bounded-develop-historical-effect-risk.md)
requires an explicit policy decision before local implementation: accept the scoped
develop historical risk or retain strict blocked admission. It does not open a
window. Details and private evidence are in the bilingual writer-controls guide.
New documentation remains local; assertions/links/diff pass, no native parity change.


### ADR-0026 accepted; local implementation/rehearsal complete — 2026-10-30

Explicit maintainer acceptance covers develop historical risk, local implementation
and rehearsal only. The existing v3 barrier now binds exact risk acceptance and
preserves historical unknowns. The fixed-demo migration/inverse runner verifies both
plans and notices in its transaction source set; no shared entry point is enabled.
137 local + 26 emulator passes, build/lint/syntax/diff pass. See bilingual
[ADR-0026](../../../docs/decisions/0026-accept-bounded-develop-historical-effect-risk.md)
for rejection cases, post-commit failure and limits. Work remains local after
`d3ae12d9`; no commit/push, shared maintenance, production change or native parity
gap. Next prepare fresh real authority and exact operation acceptance, then request
its separately authorized window. HU-084/HU-085 and draft PR #278 stay open.


### Real develop evidence refreshed; window remains closed — 2026-10-30

ADR-0026 delivered in `0539ee40`, remote/draft PR #278 verified. Reused unchanged
137 local + 26 emulator tests, build/lint after checking all seven source hashes.
New read-only packet `2026-10-30-maintenance-evidence`: unchanged 24 Functions,
Rules/IAM, three paused jobs, 288 retired revisions, six READY indexes; unchanged
62 shifts/four calendars/117 notices and 12 captures/16 deliveries; 48 projected users;
five absent authority documents; 742 unchanged typed workbook cells and renewed UI
showing one owner/four readers. Offline assertions pass. No shared writes or native gap.
A separately authorized owner Online-only metadata-read session confirms stable Drive
version 278 and the test owner's My Drive root: one owner/four direct readers on the
file, only that owner on its parent. Authorization removed; Connections empty and same
GET denied with 401. No retained credentials or IAM changes. Bind real source policy/
plans and refresh remaining authority/queue controls before the separately authorized
owner/admin/risk window; the observations are not a held barrier. NOT_READY, no window
or operation acceptance fabricated. See bilingual writer-controls guide for scope and
historical-evidence limits. New documentary work remains uncommitted; issues stay open.

### Evidence-bound migration review package — 2026-10-30

Previous real-evidence documentation delivered/pushed as `3c06b28d`; draft PR #278
head verified. New offline preparer and 19 focused tests remain local. It binds
thirteen private evidence files, reviewed proposal/content, version 278, exact
permissions/index/control/source observations, 62 raw before-images, 72 published
semantic creates and 53 helper cells to one source-policy binding and both intents.
117 notices remain preserved without replay; dates and all 108 positions unchanged.
Raw inverse fields are exact; original service timestamps cannot be restored.

Package `ee465d0e2adb646111336d19356d685196c49ed4954834d7e320eeec49d7ac75`
is PREPARED_NOT_ADMITTED, not an executable manifest. Runtime policy, held source
versions, actual receipts/markers, live budget and window/risk agreements remain
explicitly unbound. No provider calls, maintenance entry, migration or production
access. 83 local tests, build/lint and focused CJS lint pass; no native changes or
parity gap. Emulator executor unchanged, not rerun. See the bilingual migration
rehearsal guide. Next materialize/rehearse the closed runtime policy and exact
transaction manifests locally; obtain fresh admission evidence and explicit window
only afterwards. HU-084/HU-085 remain open, PR #278 draft.

### Closed policy and final local migration/inverse accepted — 2026-10-30

Review package delivered/pushed in `e9fb31e5`, remote/PR #278 head verified. New
local implementation materializes an explicitly closed source policy and complete
forward/inverse transaction manifests with the existing serializer/barrier/CAS.
Execution reconstructs and compares every mutation/precondition; inverse requires
the actual forward receipt. Raw/guard drift, rounded clone fields, missing final
manifest, future/stale time and substituted writes reject. Reviewed operation IDs
are explicitly mapped to the existing canonical request-operation identity.
Annual production rejects the closed policy even after accidental local opening.

92 local + 39 SDK-emulator + 1 captured Sheets acceptance pass, build/full lint
and CJS lint pass. Real retained input roundtrip: 203/140 writes; exact 62 originals,
72 published rows/108 positions, 48 users, four calendars and 117 notices preserved.
Sheets: 53 helpers plus two markers per batch; 742 observed cells/notes restored.
Evidence `2026-10-30-final-migration`; see bilingual migration guide for exact
digests, byte estimates and limitations. All final receipts/times/controls are local
rehearsal authority, not live admission. No shared executor, maintenance opening,
deployment or production access; no native parity gap. Next connect controlled
develop execution and prepare read-only admission before a separately authorized
window. New changes remain local; HU-084/HU-085/PR #278 stay open/draft.

### Controlled executor connected; real admission remains blocked — 2026-10-30

Previous materializer delivered/pushed as `9a83203f`; remote and draft PR #278
head verified. New local composition reuses the extracted migration engine with
fixed develop project/database/namespace and exact original service versions.
Passive admission does not close controls or write incidents; execution consumes
an already-held barrier, rechecks source/human observations and rejects inspection
older than 60 seconds. Reports never authorize application or maintenance entry.

102 unit + 47 SDK-emulator passes, build/full lint and CJS lint. Retained-input
203/140-write roundtrip restores 62 originals and preserves 117 notices. Actual
read-only develop inspection detects two unreviewed config documents (member/public);
config/global itself is unchanged. Admission blocks with zero shared writes or
control reads. Next extend/review the exact config census and regenerate the bound
packet before repeating passive admission and preparing the separately authorized
window. See bilingual migration guide and private `2026-10-30-controlled-executor`.
No deployment, maintenance opening, production access or native parity gap.
New work remains uncommitted; HU-084/HU-085 open, PR #278 draft.

### Complete config census; real passive source match — 2026-10-30

Controlled composition delivered/pushed in `eb073e0e`, exact remote/PR #278 head
verified. New local correction requires all three config documents and binds whole
payloads/versions to the reviewed policy and materializer. The fresh atomic census
preserves every previously reviewed source/receipt; config/member and config/public
were pre-existing omissions. Regenerated packet preserves all business mutations,
published dates/order and 53 helper intents; identities change with new evidence.

Actual SDK read-only source inspection passes and stops at window_scope_missing:
one transaction, zero control reads/close calls/writes, no maintenance permission.
Other technical/Sheets authorities remain retained observations, not fresh admission.
113 unit + 50 SDK-emulator tests, build/lint and CJS lint pass. Exact 203/140-write
recovery and config drift/ABA refusal are covered; no native parity gap.
See bilingual migration guide and private `2026-10-30-config-census` for digests
and limits. Next prepare/refresh current technical and Sheets writer/destination
admission for this exact package before requesting the explicit window. No shared
mutation, deploy, maintenance opening or production access. New work remains local;
HU-084/HU-085 remain open and PR #278 draft.

### Current technical controls and Sheets destination reviewed — 2026-10-30

Config-census correction delivered/pushed as `27920b02`; prior 113 unit/50 emulator
gates reused with all seven code/test hashes verified. New work is documentary and
read-only evidence. All 24 Functions, Rules/IAM and six READY indexes match; three
jobs stay paused, 288 old revisions retired; four exact capture proofs/eight transport
bindings verified. Queue metrics UNKNOWN are not drain proof. Nine accounts have no
user keys/direct bindings; no global Run jobs/pools/instances. Cloud Asset disabled;
other automation inventory remains labelled historical.

Develop destination/tab IDs and 742 cells/notes match. The explicitly authorized
Online metadata-only owner session confirms stable Drive version 278, all five file
permissions and the returned owner-only My Drive root. Four direct readers; the only
inherited writer detail is the owner itself. No extra writer or content restriction.
Both the stalled first session and successful clean-tab retry were revoked; final
connection absent and same GET denied 401, no refresh token, Playground fields cleared.
No controlled Sheets worker is deployed; existing runtime has general project data/FCM
roles and no file grant. No service-account grant/token or write probe. See bilingual
writer-controls guide and private `2026-10-30-technical-sheets-review`; owner evidence
assertions pass. Next prepare the scoped writer grant/probe proposal before any
separately authorized window. No maintenance, business/Sheets write, FCM or production
data access; no native gap.
New docs remain local; stories open, PR #278 draft.

### Develop Sheets writer identity and test proposal — 2026-10-30

Technical/owner evidence delivered in `2a0836b0`. The new non-executable
`develop-sheets-writer-plan.json` and bilingual writer-controls guide propose a
fresh `reguerta-develop-sheets-writer`, no project roles/keys/attached services,
copy-only editor access, a ten-minute account-scoped mint grant and one 300-second
token with the existing two scopes. No account, grant, token or workbook created.

The existing observer requires canShare for complete ACLs; do not bypass this or
mistake owner capabilities for runtime capabilities. The seven-tab runner can use
a fresh synthetic workbook, not the six-tab original or completed eight-tab copy.
Separate Google credentials from Firestore authority; do not add data/FCM roles to
make the file writer an all-purpose runtime. Token scopes/count/lifetime are explicit
controller limits, not constraints enforced by that IAM role. Cleanup removes only
the exact copy permission/IAM binding, disables the account and verifies access loss;
unknown writes stay inspect-only. No production requests, original-file grant,
maintenance opening, shared deployment or native change.

Next: prepare the exact synthetic-copy/controller execution packet, then request
bounded provisioning and copy-rehearsal authorization. Original develop permission,
regenerated source/ACL binding, current external-control composition and a named
owner/admin/risk window remain separate gates. Proposal is local after the delivered
commit; HU-084/HU-085 open, PR #278 draft.

Validation: proposal invariants/source-scope checks and ten selected local contract/runner
tests pass (zero failures/skips). Live provider/emulator scenarios were not rerun;
no executable sources changed, so full build/lint and native gates were not repeated.


### Concrete synthetic writer execution prepared locally — 2026-10-30

Proposal delivered/pushed as `44e578d1`; exact remote and draft PR #278 head verified.
New local controller emits sealed offline payloads/input template and composes the
existing copy runner with exact-ID IAM/Drive adapters. Explicit parent credentials,
one token attempt, parent review before the only batch, four-minute child deadline,
independent cleanup stages and same-unexpired-token denial are covered. Unknown
outcomes stay inspect-only; concurrent foreign grants are preserved. There is no
live CLI, ADC fallback, resource provisioning or shared activation in this work.

Validation: build/lint, targeted CJS diagnostics and 30 tests, no failures/skips;
real Firestore SDK/emulator and Google transport doubles. Native sources unchanged.
Reproduce with `npm run test:shift-planning:writer-copy:emulator` in functions.
Concrete steps, credential separation, baseline capture and crash recovery are in
both writer-controls guides; private preparation: 2026-10-30-develop-writer-execution.
Next request bounded authorization to create the identity and synthetic workbook,
run this exact session and verify cleanup. No phone action now. Original develop
permission/current shared controls/maintenance remain separate. New implementation
is uncommitted; HU-084/HU-085 open, PR #278 draft, production untouched.


### Synthetic writer attempt contained; diagnostics corrected locally — 2026-10-30

Controller delivered in `98840300`. Authorized provisioning created the isolated
account and synthetic workbook; the first expired-owner attempt stopped before
access grants. Separately authorized recovery validated the same seven-tab baseline,
then failed opening the parent session before batch review/submission. Exact copy/IAM
grants were removed, the account disabled/keyless/without direct grants, and owner
OAuth revoked (same-token 401, Google UI zero linked apps). Positive writer access and
same-valid-token access loss were not established; `inspection_required` remains,
with no retry or maintenance admission. Audit records do not identify the root cause.

Local diagnostics now preserve the parent phase and bounded HTTP status without
secrets, broader access or retries. Build/lint and 31 focused tests pass, zero skips
or failures. New preparation digest, retained separate receipts and exported demo
ledger. See the bilingual writer-controls guide for exact evidence/limits. These
changes are uncommitted after `98840300`; native parity is unchanged. Next review and
deliver diagnostics before any newly authorized recovery. HU-084/HU-085 remain open,
PR #278 draft; production and original develop workbook untouched.


### Diagnostic delivery and fresh recovery preparation — 2026-10-30

Diagnostic/evidence commit `b8cebf6f` is pushed and remote-verified. Read-only
preflight confirms the owned account remains disabled/keyless/no direct bindings,
unchanged project IAM and expired prior window. New private recovery-2 packet
binds the corrected preparation/composition and preserves prior receipts/export;
missing approval rejects before effects. OAuth consent is prepared but not granted.
Fresh explicit reactivation/OAuth/execution approval and ten-minute owner window
remain required. No maintenance, production, new resource, token or native change.
Build/lint, 31 joint passes and final 17-case rerun reused after exact source hashes.
This preparation note is local after the delivery; issues open and PR #278 draft.


### Live mint denial and local readiness correction — 2026-10-30

Authorized recovery on `b8cebf6f` reports mint-token HTTP 403, before Sheets or shared
Firestore access. Exact cleanup: owner-only copy ACL, account disabled/keyless/no
direct bindings, temporary IAM removed, later mint denied; OAuth revoked, same-token
401 and zero linked apps. Writer positive-read/access-loss acceptance remains open.
API enabled and role contains getAccessToken; three-second grant-to-mint interval
makes propagation plausible but unproven. No real retry or new grants.

Local candidate adds advisory exact-account testIamPermissions polling (5s, max 180s,
reserving 360s of the unchanged window), fresh source/authority checks and fail-closed
cleanup before mint on timeout/drift. One actual mint only; a positive read is not
an authorization guarantee. Build/lint and 36 tests pass, zero skips/failures. New
preparation digest requires new approval after review/delivery; current changes are
uncommitted. Preserve retry-2 receipts/export; maintenance/production remain excluded,
native parity unchanged, HU-084/HU-085 open and PR #278 draft.


### Readiness accepted; actual mint denied; cleanup complete — 2026-10-30

The authorized recovery-3 used delivered `7d5bd6d6`. Owner/full ACL and the raw
seven-tab baseline matched. Advisory permission readiness returned true after
747 ms; the single actual mint still returned HTTP 403 (`mint-token`). No writer
token handoff, batch review, Sheets submission or shared Firestore access occurred;
child submitted/in-flight/unknown counters are zero. This does not establish a
root cause or justify broader permissions or a different identity.

Cleanup verified owner-only copy ACL, exact temporary IAM removal, disabled
account, zero user keys/direct bindings and a later denied mint. Owner OAuth was
revoked (200), the same token denied (401), and Google showed zero linked apps.
The private retry-3 receipt and emulator export are retained; local bridge and
emulator stopped. Positive writer-read/access-loss acceptance remains unproven:
`inspection_required`, `canRetry:false`, `canEnterMaintenance:false`.

A local diagnostic correction now retains only recognized Google ErrorInfo reason
codes, discarding messages, metadata and unknown values. It preserves the first
recognized reason across child failure reporting. It cannot recover the reason
from this completed attempt. Build/lint and 38 focused tests pass, zero failures
or skips. The correction and this evidence are not yet committed. No retry was
performed with the modified sources; any future packet requires a fresh digest.

Next: deliver the diagnostic correction, then prepare an IAM-only diagnostic
without owner OAuth or workbook sharing/window before proposing another full
rehearsal. That diagnostic is not yet prepared or authorized. Maintenance stays
closed; production, original develop workbook, shared business data and FCM remain
untouched. No native changes or parity gap. HU-084/HU-085 open; PR #278 draft.


### IAM-only diagnostic preparation — 2026-10-30

Delivered and remote-verified `d7fb614a`: denial reasons and actual recovery-3
failure/cleanup evidence. New local IAM-only preparation uses the same caller,
account, role and single 300s mint, with fresh source-bound approval, max ten-minute
window, bounded readiness, exclusive journal and exact cleanup. No owner OAuth,
workbook access, token use, data client, second cleanup mint or automatic retry.
Known IAM service ErrorInfo domains are supported without retaining raw errors.
Lint/build, 38 copy/emulator regressions and nine IAM-only tests pass, zero skips.
Private inert packet/offline rejection: `2026-10-30-develop-writer-iam-only`.
Preparation remains uncommitted; no credentials loaded or Google calls this phase.
Review/deliver then obtain explicit isolated IAM execution approval. No closed-sheet
window or owner action needed. Success will not prove Sheets access or migration
readiness. Maintenance closed; production untouched; native parity unchanged.
HU-084/HU-085 stay open and PR #278 draft. See bilingual writer-controls guide.


### Delivered IAM-only check; no mint; cleanup reconciled — 2026-10-30

`43706b14` pushed/remote-verified, lint/build and 33 focused tests passed. Authorized
execution enabled the isolated account but a local check failed at grant-identity
before grant intent or token request. Original inspection_required receipt retained;
no replay. Separate live read confirms disabled/keyless/no direct bindings, unchanged
project policy and authority checks passing. Scoped audit confirms successful enable
and disable. Cleanup reconciliation is separate from the original unresolved receipt.
Prior 403 remains unexplained. Local correction records bounded check/phase and
expected/observed lifecycle booleans, distinguishing local assertions without raw
policy/errors/secrets. Same admission/cleanup/one-attempt contract. Review/deliver
before a fresh authorized execution; no maintenance, production or workbook access,
native parity unchanged. Issues open; PR #278 draft. See writer-controls guide.

Observation correction validation: lint/build and 34 focused tests pass, zero failures/skips.


### IAM lifecycle inconsistency and explicit containment — 2026-10-30

`dfaafc22` delivered/remote-verified, lint/build and34 focused tests passed. Authorized
retry-1 enabled the account and granted scoped IAM; next read reported disabled=true,
so account-lifecycle stopped before token request. Grant removed, but automatic
cleanup skipped disable based on that stale/inconsistent read. Later live read found
enabled. Explicit disable returned200; final read confirms disabled/keyless/no direct
bindings/project policy unchanged. Scoped audit supports this sequence. Original
terminal preserved and containment superseded by separate cleanup reconciliation.
No token/second enable/grant. Local fix always sends disable and adds bounded
lifecycle-only read observation (5s/max60s, existing deadlines; authority drift still
fails immediately). Tests:37 focused +38 copy/emulator regressions,51 unique passes,
no skips. Local/uncommitted/not executed; fresh digest and authorization needed after
review/delivery. Historical403 unresolved. Maintenance closed; production/workbooks
untouched; native parity unchanged. See bilingual writer-controls guide.


### IAM denial isolated; minimum grant age prepared — 2026-10-30

`7de7a19a` delivered/remote-verified; lint/build and37 focused passes before retry-2.
Single actual mint:403 IAM_PERMISSION_DENIED after advisory readiness649ms, about
1.4s after grant. No token issued/used. Grant removed, explicit disable succeeded;
independent read confirms disabled/keyless/no direct bindings/project unchanged,
admin audit caller expected. API enabled and role contains getAccessToken. Root
cause remains unproven; propagation is plausible, not justification for more roles.
Local candidate adds120s minimum grant age before the single mint, preserving max
180s readiness, ten-minute window and360s reserve; no mutation/mint retry. Lint/build
and39 focused cases pass without skips/failures. Candidate/evidence uncommitted and
not executed. Review/deliver then fresh authorized attempt; no owner/Sheets window.
Maintenance closed, production/workbooks untouched, no native parity gap. Issues
open; PR#278 draft. See bilingual writer-controls guide and retained retry-2 receipts.


### IAM-only diagnostic succeeded and contained — 2026-10-30

`ede1c71a` pushed/remote+PR verified; lint/build and39 focused passes. Authorized
retry-3 waited124,975ms after grant; one 300s token issued, validated and discarded
without use/storage/handoff. Result mint-observed-and-contained, no failures.
Exact grant removed, explicit disable and independent read/audit confirm disabled,
zero keys/direct bindings, project policy unchanged. Private retry-3 receipts and
reconciliation retained. No copy/production/data access, maintenance or deployment.
This validates IAM-only issuance, not Sheets or migration. Next integrate the tested
waits into the synthetic-copy controller and validate locally before a separately
authorized copy rehearsal. No owner action needed now. Outcome docs local/uncommitted;
no new runtime changes. Native parity unchanged; HU-084/HU-085 open, PR #278 draft.


### Synthetic-copy IAM controls validated locally — 2026-10-31

Evidence-only `a3b43fc7` pushed; exact remote and draft PR #278 head verified.
New local/uncommitted integration shares sealed timing with IAM-only preparation:
120s minimum grant age, bounded 60s lifecycle polls, unchanged 180s readiness and
360s reserve. Wait precedes child launch; identity/keys/bindings/project authority
remain strict during stale state. Explicit disable plus bounded terminal read.
The old cleanup mint probe is removed to enforce one actual mint attempt; this
is not fresh-mint-denial evidence. Same unexpired-token copy denial, exact ACL/CAS
cleanup, parent-reviewed single batch and seven-tab preservation stay required.
Lint/build, four CJS syntax checks, 49 focused and 48 emulator passes, no skips or
failures (34 overlap; 63 distinct cases, ten new). No live external execution,
maintenance or production access. Native unchanged. Inert preparation/logs private
in 2026-10-31-develop-writer-copy-integration-local; old execution packets stale.
Next deliver this integration, regenerate/review concrete existing-copy composition,
then request fresh owner OAuth/window/execution authorization. No user action now.
Both issues stay open and PR #278 draft. See bilingual writer-controls guide.


### Concrete existing-copy execution preparation — 2026-10-31

`3f88c846` pushed; remote/PR head verified. Previous lint/build and 63 distinct
local cases reused after identical source/preparation digests. Private packet
2026-10-31-develop-writer-copy-ready binds existing copy/account, historical images
and current source hashes; it rereads actual owner/ACL/baseline/identity before enable.
Wrapper removes immediate-enabled/conditional-disable assumptions, separates OAuth
setup from fresh owner window and cleans stages independently with OAuth revocation.
Eight offline composition cases and syntax pass; real controller plus simulated
provider/child, no live Google/shared-data operations. No approved execution file
or active bridge; preparation evidence remains local/uncommitted after delivery.
Next obtain explicit copy-only execution/OAuth authorization, then a separate fresh
ten-minute owner confirmation after setup. One token, one ten-row batch, seven tabs
preserved, exact cleanup. No maintenance or production; native unchanged. Issues
open, PR #278 draft. See bilingual writer guide for limits and private evidence.


### Existing synthetic writer proved end to end — 2026-10-31

Separately authorized execution/window completed with unchanged `3f88c846` packet.
126,484ms grant age, one300s writer token, one45-request batch, ten fictional market
turns in one new tab. Seven raw original-tab snapshots independently recomputed
equal; emulator command completed, zero uncertain/in-flight submissions and zero
notification events. Browser readback confirms the artifact. Same writer token
lost copy access404 with273,626ms remaining. Exact IAM/file grants removed, account
explicitly disabled/keyless/unbound and project policy unchanged (independent read).
Owner-only file ACL, OAuth revoke200/same-token401; no second writer mint. Controller
stopped; emulator exported and stopped. Outcome completed-and-contained, no failures.
Private receipts/reconciliation in 2026-10-31-develop-writer-copy-ready. Copy retained
with eight tabs; approvals consumed, no replay/reset allowed. Original develop and
production untouched, maintenance closed, no shared Firestore/FCM/deploy/native
change. Documentation-only; accepted local gates reused. Next deliver evidence and
bind validated writer to refreshed original-develop admission controls/destination,
with separately authorized grants. Issues open, PR draft; evidence docs uncommitted.


### Historical writer evidence incorporated into admission preparation — 2026-10-31

- [x] Deliver copy preparation/outcome documentation: `7d7a7da0`, pushed.
- [x] Verify and bind real retained copy receipts into the existing review package,
  materializer and controlled admission report; no new live execution.
- [x] Preserve source policy and forward/inverse intents, including operation IDs,
  dates/order and helper cells; keep current original-file authority unproven.
- [x] Regenerate private review/shared preparation; retain source observations as
  historical (version 278), with apply/maintenance flags false.
- [x] Functions lint/build, 137 unit and 50 emulator cases pass. Retained-evidence
  clone completes 203 forward / 140 inverse writes, restores 62 originals and preserves
  117 notices. Negative admission tests still require current controls and a window.
- [ ] Prepare original-develop writer permissions/capability check and refresh
  independent source/ACL/control observations; obtain separate authorizations and
  Firestore authority before any owner/admin/risk maintenance window.

Private evidence: `2026-10-31-writer-admission-binding`; original receipts unchanged.
This integration remains local/uncommitted after `7d7a7da0`. No maintenance, Google
resource change, shared data write, Sheets request, FCM or production access. No
native change/parity gap. HU-084/HU-085 open, PR #278 draft; prior approvals consumed.


### Original develop writer permissions/check prepared — 2026-10-31

- [x] Commit/push historical rehearsal binding: `2376ff42`; unchanged validation
  hashes accepted (lint/build, 137 unit / 50 emulator).
- [x] Prepare inert original-file permissions and one same-value A1 probe; exact
  UID/file/tab/cell, one 300s token, bounded grant and complete cleanup. No execution
  authority or standing editor; preserve original-protected copy runner.
- [x] Refresh 24 Functions, Rules/IAM, three paused jobs, six READY indexes,288 retired
  revisions, four capture pairs/eight transports and isolated writer identity.
  Five metric groups remain UNKNOWN. Global Run inventory finds 24 services and no
  jobs/worker pools/instances; writer assigned to none of the observed services.
- [x] Recheck six tabs and 742 typed-cell/note positions: unchanged within bounds.
- [x] Complete authorized Online-only owner metadata read: version 278 unchanged,
  expected owner/four readers, owner-only parent and complete ACL matching prior
  observation. OAuth revoked 200; same token denied 401; no refresh credential.
  Bind dated facts to inert plan (5e06b852…a4d46e2); require freshness at execution.
- [ ] Review original-only execution/journal and owner grant/removal channel; obtain
  separate permissions/one-write approval and fresh closed-file owner window.
- [ ] Regenerate migration authority after any new ACL/version, refresh business
  source census and separate Firestore authority, then seek owner/admin/risk window.

Private evidence: `2026-10-31-original-writer-preparation`. New documentation/inert
plan remain local after `2376ff42`; local scope/evidence checks pass. No maintenance,
IAM/ACL mutation, writer token, Sheets write, deployment, FCM or production-data
access. No native change/parity gap. HU-084/HU-085 open; PR #278 draft.


### Original develop writer executor prepared — 2026-10-31

- [x] Publish preceding original-file/control/owner-read preparation in `ac24e5ce`;
  exact remote HEAD verified. No maintenance or live writer approval inferred.
- [x] Prepare the fixed original-only provider and explicit real-provider composition,
  consumed approval/per-file lock, current controls, one 300s token after 120s minimum
  grant age, same-value A1 write and 120s cleanup reserve. Preserve copy exclusions.
- [x] Rehearse owner grant/removal protocol, independent IAM cleanup/disable, lost
  responses, authority/content drift, concurrent grants, expired denial and OAuth
  revocation with real transport fixtures:83 passes (34 new/49 regressions), no skips.
  Functions lint/build and new CJS syntax checks pass under Node 22.23.4.
- [ ] Verify the real native owner sharing channel/callbacks, refresh current
  independent controls and baseline, bind fresh preparation/source digests, obtain
  separate live permissions/token/write/cleanup authorization and owner window.
- [ ] Execute the one original-file check and inspect its final evidence. Migration
  authority/business census and maintenance approval remain separate.

Local uncommitted executor after `ac24e5ce`. No live Google calls, permissions/token,
Sheets/business write, deployment, notification or maintenance change this step;
production untouched. No native change/parity gap. Private validation:
`2026-10-31-original-writer-executor`. Guide:
`docs/testing/hu084-original-writer-check.md` and its Spanish counterpart.


### Native owner channel checked without mutation — 2026-10-31

- [x] Publish executor as `3e494fc8`; remote and draft PR head verified.
- [x] Review exact owner/file sharing UI: writer Editor draft with notifications off,
  cancelled; existing-reader Remove access menu inspected without selecting removal.
  Owner plus four readers preserved. This is UI-path evidence, not executed permissions.
- [x] Refresh bounded controls/identity/runtime and six-tab baseline. Correct legacy
  25-column read to A1:Y100, with grid-bound regression; other five ranges unchanged.
  Node 22.23.4: 84 focused passes (35 original/49 IAM-copy), no failures/skips; build,
  lint and CJS syntax pass. No native/Firestore change requiring their suites.
- [x] Complete authorized owner API metadata renewal at 11:56:08Z: version 278,
  same complete file/parent ACL; revoke 200, same-token 401, no refresh credential.
  Bind dated observations to the inert plan; clear fields and close Playground.
- [ ] Bind fresh source/baseline/control/owner evidence to separate live probe
  approval and the owner window; this read is not execution or maintenance authority.
- [ ] Execute original writer check and inspect actual grant/removal/cleanup results.
  Maintenance/migration remain separately gated; no global drain is inferred.

New local work after `3e494fc8`. Private evidence: `2026-10-31-original-permission-channel`.
No permission mutation, writer token, Sheets write, maintenance or production-data
access. No native parity gap. HU-084/HU-085 remain open; PR #278 remains draft.


### Authorized original attempt and contained cleanup — 2026-10-31

- [x] Deliver preceding preparation as `b52e75a8`; bind exact controls/baselines and
  the maintainer's authorization/ten-minute closed-file window to one attempt.
- [x] Grant/remove the exact writer permission through native owner UI; one token
  after120s IAM wait, positive Drive read and same-live-token404 after removal.
- [x] Verify IAM removal, disabled identity, zero keys/grants/runtime assignments,
  owner-token401, cleared/closed Playground and unchanged six-tab/control snapshots.
  Preserve terminal receipt/lock; record independent cleanup reconciliation.
- [x] Improve local diagnostic phases, comparison digests/pinned source locations and
  OAuth HTTP receipts without secret leakage or retry.86 focused passes; build/lint.
- [ ] Establish original-file write capability: this attempt stopped before write
  intent in broad `positive-read`; the exact assertion was not retained. Review and
  publish diagnostic correction, explicitly reconcile retained lock, then obtain a
  new single-attempt approval/window. No migration/maintenance authority follows.

Private `2026-10-31-original-writer-live`; current diagnostic code/docs local after
`b52e75a8`. No native change/parity gap. HU-084/HU-085 open; PR278 draft.


## Original writer diagnostic retry preparation — 2026-10-31

- [x] Publish expanded diagnostics and prior cleanup evidence as `930959bd`; exact remote HEAD verified. Reuse 86 passing tests/build/lint with matching source hashes.
- [x] Prepare an inert new private session with pinned prior receipts, a distinct receipt ID, fresh evidence inputs and explicit preparation-bound approval.
- [x] Verify locally that the retained lock rejects startup before credentials/network; original journal unchanged.
- [ ] New execution/OAuth approval, fresh identity/owner ACL/version/controls and explicit journal-lock reconciliation; no rollover performed yet.
- [ ] Fresh closed-sheet window, single token/same-value batch and independently verified cleanup. Original-file writing remains unproved.
- [ ] Separate maintenance/migration admission; neither is opened by this preparation.


## Original diagnostic attempt outcome — 2026-10-31

- [x] Execute one newly authorized attempt/window; preserve old receipt and archived lock.
- [x] Identify writer-parent assertion (provider line57 in930959bd), one token and zero writes; raw parent value not retained.
- [x] Verify exact grant removal, disabled identity, writer404/owner401, restored ACL, unchanged bounded snapshots and independent controls. Version280→282; no maintenance/production.
- [x] Correct writer-parent visibility locally without adding parent access; retain strict independent owner authority and reject conflicts.93 tests/build/lint pass.
- [ ] Publish local correction and regenerate preparation; another real attempt needs new approval/window. Original-file write capability remains unproved.


## Original writer parent-fix attempt — 2026-10-31

- [x] Publish parent correction as `44271c22`; bind new approval, current controls/ACL and fresh closed-sheet window to one attempt.
- [x] Verify real omitted writer parent with strict independent owner authority; metadata comparison passes.
- [x] Stop before write intent on unequal connector/direct snapshot digests; one token, zero batches. Raw writer snapshot not retained, exact differing field unknown.
- [x] Independently verify restored ACL, disabled/no-key/no-grant/unassigned writer, same-token404/owner401, exact unchanged six-tab connector snapshots and controls. Version282→284; cleanup has zero failures and releases active lock.
- [ ] Isolate the exact snapshot difference through read-only diagnostics before another write rehearsal; do not relax comparison or replace the independent baseline.
- [ ] Establish original-file writing under separately authorized new preparation/window. Maintenance/migration remain closed; #268/#269 open and #278 draft.

Private evidence: `2026-10-31-original-writer-owner-parent`; canonical consumed receipt
`original-writer-20261031-owner-parent`. Outcome-only local changes after44271c22;
no native code/parity gap and no controller/provider change.


## Read-only snapshot diagnosis — 2026-10-31

- [x] Publish contained attempt outcome in `b890d722`; exact remote HEAD and clean checkout verified before diagnosis.
- [x] Execute two explicitly authorized raw Sheets GETs with Online readonly OAuth; no writer token, IAM or file-permission change.
- [x] Reproduce the consumed writer digest exactly and isolate284 empty format objects across224 cells, only in the two2025-26 tabs. Values/notes/remaining fields and connector before/after captures match; exact detached reconstruction passes.
- [x] Revoke OAuth, preserve initial200 acceptance/200 probe and later same-token401, clear fields/close tab/discard token.
- [x] Specify independent raw GET baseline fidelity with exact writer mask/ranges; preserve strict comparison and all formats. No runtime normalizer or controller/provider change.
- [ ] Prepare a fresh independent raw baseline with renewed controls and a separately authorized rehearsal/window. Current diagnosis is not live admission or proof of original-file writing.

Evidence-only local changes after b890d722;44 focused plan passes. No native parity
gap, maintenance, migration, production access or sheet writes. #268/#269 open; #278 draft.


## Independent raw baseline preparation — 2026-10-31

- [x] Publish diagnosis in fe08a9e0 and verify exact remote HEAD.
- [x] Prepare inert owner-readonly two-GET capture with exact writer fields/ranges, strict raw equality, preserved empty formats and owner ACL/version bracket, before writer enable/grants/token.
- [x] Preserve all consumed receipts and use a new receipt ID; bind refreshed preparation/source hashes and capture freshness without historical-baseline substitution.
- [x] Validate5 private recording-transport cases plus44 existing plan/controller cases, with no real network or mutation. Public runtime unchanged.
- [ ] New concrete rehearsal/combined-readonly-OAuth approval, fresh owner/controls/capture and separate ten-minute closed-sheet window. No execution authorized by preparation alone.

Local preparation after fe08a9e0; no native parity gap, IAM/grant/token, maintenance
or production access. Private `2026-10-31-original-writer-raw-baseline`.


## Original raw-baseline rehearsal passed — 2026-10-31

- [x] Publish preparation as d6a2dae9 and verify exact remote HEAD.
- [x] Obtain explicit one-attempt/read-only OAuth approval and fresh owner closed-sheet window; reject stale capture before writer access and renew two exact raw GETs with owner/control brackets.
- [x] Verify one token, one same-value A1 batch, identical raw before/after digests and six identical supplemental connector captures; preserve dates/order/formats.
- [x] Remove exact file/IAM permissions, verify writer404/owner401, independently confirm disabled identity/no keys/grants/runtime assignments, restored ACL and unchanged controls. Version284→287.
- [x] Retain all receipts, release active lock, clear OAuth fields/tabs/token references.
- [ ] Incorporate successful original-destination evidence into the develop admission package and regenerate current version/ACL/source/control bindings before any separately authorized maintenance window.

Historical pending preparation/attempt checklists are superseded by this outcome.
No migration authority, maintenance, FCM or production access.44 focused tests pass;
public runtime/native code unchanged. Outcome evidence is local after d6a2dae9.
Private `2026-10-31-original-writer-raw-baseline/fresh-window`; canonical
`original-writer-20261031-raw-baseline`. #268/#269 remain open; #278 remains draft.


## Original writer admission binding — 2026-10-31

- [x] Publish original rehearsal result as b08c6428 and verify remote HEAD.
- [x] Bind separately reviewed original receipt/raw baseline/cleanup evidence alongside synthetic proof; carry it through materialization and passive admission without granting current authority.
- [x] Refresh develop census/control/identity reads; preserve all business document versions and exact cell mutation intents. Retain clearly dated owner/Sheet observations from the successful rehearsal; do not imply renewed OAuth.
- [x] Regenerate review and controlled package at retained version 287; real source-only admission matches and refuses the absent window without writes.
- [x] Validate Functions build/lint/CJS,146 focused and 50 emulator tests, including the regenerated package forward/inverse (203/140 writes,62 originals restored, 117 notices preserved).
- [ ] Renew final owner observations and bind current writer/Firestore authority, causal-risk controls and a separately authorized owner/administrator window before maintenance admission.

Local implementation after b08c6428. Private `2026-10-31-original-admission-binding`.
No native changes, live grants, maintenance, migration, production, FCM or deploy.
Historical success remains evidence, not current execution permission.


## Owner observations and concrete permission/window preparation — 2026-10-31

- [x] Commit/push original-writer admission integration as `d42ce7fe`; exact remote
  HEAD verified, reusing the unchanged build/lint, 146 focused and 50 emulator gate.
- [x] Prepare inert resource/permission/participant/operation bindings and bilingual
  [ordered window checklist](../../../docs/testing/hu084-develop-window-permissions.md).
  No grants, token mint, maintenance entry, migration or production access.
- [x] Renew owner metadata/full ACL/parent and two direct bounded raw Sheets reads;
  version 287 and exact 3286-cell image match. OAuth revoked; same-token Drive/Sheets
  denial verified, with intermediate Sheets 200 retained before its eventual 401.
- [x] Maintainer confirms exclusive control of both retained human Firebase Owner
  accounts. This identifies the administrator participant, not future-window consent.
- [ ] Complete/rehearse real held-barrier composition and combined timing/cleanup,
  refresh final sources/controls/risk, then bind separately authorized permissions
  and owner/operator/administrator commitments to a concrete window. Start/end and
  confirmations remain absent; the provisional 20+20-minute proposal is not readiness.

New documents/private preparation are local after d42ce7fe. No runtime/native change
or parity gap. Build and 50 emulator cases pass on the renewed package; 62 originals restored, 117
notices preserved. The 146 focused cases/lint are reused after matching executable
hashes. Documentation and private-script syntax checks pass; no native suite repeated. #268/#269 remain open and #278 draft.


## Durable develop barrier acquisition — 2026-10-31

- [x] Commit/push permission/window preparation as `9e724da4`; remote HEAD verified.
- [x] Connect controlled acquisition to the existing Firestore evidence/failure
  repository and admission executor. Bind closed policy, exact package/operations,
  source versions, workbook and historical-risk plans; no extra journal or reopen API.
- [x] Reconstruct held evidence from persistent storage; inspect consumed keys without
  automatically reacquiring or renewing expired human commitments.
- [x] Locally rehearse acquisition and exact forward/inverse with the renewed package,
  interruption before/after retention and final human checks, lost acknowledgement,
  cleanup failures, expiry, source/control drift and foreign-package rejection.
- [x] Verify build/lint, 166 focused and 65 emulator cases without failures/skips;
  203/140 local writes, 62 originals restored, 117 notices and guard versions preserved.
- [ ] Connect the trusted observation sessions to actual bounded provider readers,
  rehearse original-workbook batch/cleanup and combined timing, then refresh exact
  controls/sources/risk and request the separately authorized concrete window.

That acquisition implementation was subsequently committed/pushed as `9ed3a9ef`. Firestore persistence and business
transactions use the real local SDK; provider/cleanup observations are test doubles.
No live controls, permission changes, current OAuth revocation or total Google timing
are proven by the emulator. A process kill cannot guarantee cleanup; uncertain
resources require reconciliation. No maintenance, production, Sheets, FCM, deployment
or native change; no platform parity gap. Private evidence:
`2026-10-31-durable-barrier-acquisition`. #268/#269 open, #278 draft.

## Google observations and joint batch — 2026-11-01

- [x] Commit/push durable acquisition as `9ed3a9ef`; exact remote HEAD verified.
- [x] Exercise fixed-resource Google read transports: version 287, complete grids and
  ACL, 24 Functions, three paused jobs and reviewed Rules/IAM; revoke the authorized
  owner OAuth session and verify same-token Drive/Sheets denial.
- [x] Bind the complete capture to the existing package and materialize 53 helper
  updates/two markers with the existing adapter and runtime operation identities.
- [x] Jointly rehearse durable acquisition, Firestore forward/inverse and full Sheets
  batch on retained real captures: restore 62 originals and observed cells, preserve
  117 notices; cover lost acknowledgement, interruption and exhausted cleanup budget.
- [x] Build/lint, syntax/diff, 247 focused and 68 emulator cases pass without skips.
- [ ] Complete the remaining live observation/window composition and single owner
  credential lifecycle; bind writer grant/removal and rehearse the exact full batch
  plus total timing on an explicitly reviewed isolated destination. Then renew/freeze
  evidence and request the concrete separately authorized maintenance window.

New implementation remains local after `9ed3a9ef`. Google reads/OAuth cleanup were
real; Sheets writes and barrier human observations in the joint rehearsal were
simulated. Writer permission grant/removal was not exercised in this block. No current writer grant, real full-batch acceptance or
combined timing guarantee. No maintenance, production, native change or parity gap.
See the bilingual window-permissions guide for measurements, evidence and remaining
scope. Private record: `2026-11-01-google-batch-integration`; #268/#269 open, #278 draft.

## Full copy lifecycle preparation — 2026-11-01

- [x] Commit/push Google observations and helper-batch integration as `a2ba5dfa`;
  exact remote HEAD verified, prior six executable validation hashes unchanged.
- [x] Compose the full synthetic 53-helper forward/inverse with existing IAM checks,
  one short token, complete image preservation, cleanup reserve and independent
  removal/disable/OAuth cleanup; no original-file transport or Firestore writer.
- [x] Verify read-only identity preflight: disabled, no user keys, no temporary IAM,
  absent from the reviewed global Functions/Cloud Run runtime inventory.
- [x] Build/lint, syntax/diff checks and 117 focused tests pass without skips.
- [x] Obtain explicit copy/IAM/OAuth authorization in chat.
- [x] Create the new synthetic copy and independently verify all six grids against
  the exact baseline; owner-only permissions, no writer grant.
- [x] Confirm the fresh ten-minute owner window and execute the authorized attempt.
  Forward adapter readback passed; complete owner preservation rejected; no inverse.
- [x] Verify removal with the same unexpired token (404), empty IAM, disabled identity
  and owner OAuth denial in both APIs. Preserve the consumed attempt and partial copy.
- [x] Reproduce and narrowly correct derived SHEET metadata-location rejection; retain
  future owner readbacks before preservation checks.
- [x] Reconcile the exact copy through a complete owner-only read: stable version14,
  53 helpers/two markers and preservation verified; old/new validator comparison
  isolates derived SHEET fields on the current capture. Both OAuth sessions revoked.
- [x] Prepare inverse-only recovery with the existing runner: bind historical forward
  evidence, current code, exact55 requests and version14; offline real-image rehearsal
  and133 focused tests pass. Current transport permits one attempt, cleanup is reused.
- [x] Separately authorize the inverse, renew scoped owner access and confirm a fresh
  ten-minute window; restore 53 cells/update two markers in one batch with full preservation.
- [x] Verify permission removal, same-token denial, empty temporary IAM, disabled identity
  and OAuth denial in both APIs; cleanup complete in the 194,571ms attempt.
- [x] Bind reviewed inverse receipts through package, materializer and admission;
  preserve original business intents and fail closed on malformed or uncontained proof.
- [x] Review measured timing and identify the120s cleanup allowance mismatch: OAuth
  alone permits120s; combined lifecycle remains unmeasured.
- [x] Reconstruct/review ten-row/A1 source compatibility and preserve all original
  receipts through exact pinned transitions; no current-authority claim.
- [x] Bind complete copy deadlines:150s work plus60/90/120s cleanup slots; one300s token,
  same600s window. Rehearse slow/error paths and real transports on synthetic HTTP.
- [ ] Separately prepare/authorize a fresh synthetic copy for uninterrupted real timing;
  then refresh shared develop evidence and its combined maintenance-window admission.

Historical forward execution stopped before inverse. The separately authorized recovery
now restores the copy with complete preservation and cleanup verified. No uninterrupted
roundtrip or admission success claim. Existing A1 and
ten-row runners retain their scope. No maintenance, production, deployment, FCM or
native change/parity gap. Bilingual window-permissions guide contains the exact
recipe and boundaries. Private packet: `2026-11-01-helper-copy-lifecycle`.

### Inverse execution and delivery boundary

Recovery implementation is delivered as `a2a0b963`, with exact remote/PR head verified.
The authorized live inverse is complete; private packet `2026-11-01-copy-inverse-execution`
retains its receipts and independent checks. No maintenance, original workbook, production
or native change. Only outcome documentation remains local/uncommitted. The preparation
request stays unchanged as a historical unauthorized template; execution has a separate
consumed authorization receipt. See the bilingual window guide for measured timings.

### Recovery receipt integration — 2026-11-01

Outcome docs delivered as `82029bf8`. New local integration and offline regeneration
pass build/lint and152 tests. Old ten-row/A1 proofs are retained separately with exact
hashes, not recertified against changed backend sources. Real recovery receipts are
bound; original source policy/intents and observation ages remain unchanged. No live
calls, maintenance or production. See the bilingual window guide for all timing gates.

### Complete budget and compatibility — 2026-11-01

Receipt integration delivered as `3aa1b467`. New local budget and historical transition
review pass build/lint and166 tests on Node22.23.4, including14 new cases. Three original
evidence pins are restored in the offline package without rewriting receipts or
refreshing observations. Real uninterrupted provider timing and shared maintenance
remain unproved/unauthorized. Bilingual window guide contains exact deadlines and limits.

## Develop window evidence, 1–2 November 2026

The plan records the copy roundtrip, the combined rehearsal, permission handling and the dated admission review. The full evidence for each checkpoint is linked below.

- <a id="full-budgeted-synthetic-copy-execution--2026-11-01"></a>[Full budgeted synthetic-copy execution — 2026-11-01](plan.md#full-budgeted-synthetic-copy-execution--2026-11-01)
- <a id="full-cycle-admission-evidence-and-joint-local-rehearsal--2026-11-01"></a>[Full-cycle admission evidence and joint local rehearsal — 2026-11-01](plan.md#full-cycle-admission-evidence-and-joint-local-rehearsal--2026-11-01)
- <a id="controlled-joint-scheduling-and-uncertain-response-inspection--2026-11-01"></a>[Controlled joint scheduling and uncertain response inspection — 2026-11-01](plan.md#controlled-joint-scheduling-and-uncertain-response-inspection--2026-11-01)
- <a id="persistent-acquisitionexecutioncleanup-composition--2026-11-01"></a>[Persistent acquisition/execution/cleanup composition — 2026-11-01](plan.md#persistent-acquisitionexecutioncleanup-composition--2026-11-01)
- <a id="concrete-sessionrecovery-verification--2026-11-01"></a>[Concrete session/recovery verification — 2026-11-01](plan.md#concrete-sessionrecovery-verification--2026-11-01)
- <a id="original-observationbatchsession-recovery-connected--2026-11-01"></a>[Original observation/batch/session recovery connected — 2026-11-01](plan.md#original-observationbatchsession-recovery-connected--2026-11-01)
- <a id="concrete-develop-invocation-and-renewed-evidence--2026-11-01"></a>[Concrete develop invocation and renewed evidence — 2026-11-01](plan.md#concrete-develop-invocation-and-renewed-evidence--2026-11-01)
- <a id="barrier-observationnative-permission-composition--2026-11-01"></a>[Barrier observation/native permission composition — 2026-11-01](plan.md#barrier-observationnative-permission-composition--2026-11-01)
- <a id="initial-evidence-and-concrete-window-preparation--2026-11-02"></a>[Initial evidence and concrete window preparation — 2026-11-02](plan.md#initial-evidence-and-concrete-window-preparation--2026-11-02)
- <a id="post-permission-initial-seal--locally-rehearsed-2026-11-02"></a>[Post-permission initial seal — locally rehearsed, 2026-11-02](plan.md#post-permission-initial-seal--locally-rehearsed-2026-11-02)
- <a id="concrete-initial-collector-and-timing--local-2026-11-02"></a>[Concrete initial collector and timing — local, 2026-11-02](plan.md#concrete-initial-collector-and-timing--local-2026-11-02)
- <a id="retained-technical-receipts-and-explicit-human-inputs--local-2026-11-02"></a>[Retained technical receipts and explicit human inputs — local, 2026-11-02](plan.md#retained-technical-receipts-and-explicit-human-inputs--local-2026-11-02)
- <a id="renewed-authorityowner-observations-and-dated-review--local-2026-11-02"></a>[Renewed authority/owner observations and dated review — local, 2026-11-02](plan.md#renewed-authorityowner-observations-and-dated-review--local-2026-11-02)
