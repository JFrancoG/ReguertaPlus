# HU-091 — W53 production audit · 2026-12-15

Read-only Firestore transaction on reguerta-9f27f (default database). Only projected user fields in production/collections/users and production/plus-collections/users and nine matching production/plus-collections/memberDirectory references were read. No names, contact details, orders or authentication data were needed. Match by document key. Counts describe stored assignments and do not establish device behavior.

| Scope | Before | Proposed W01 |
| --- | --- | --- |
| Consumers on even weeks | 3 | 4 |
| Consumers on odd weeks | 4 | 3 |
| Producers on even weeks | 1 | 1 (different producer) |
| Producers on odd weeks | 1 | 1 (different producer) |

37 legacy and 34 Plus documents share 33 keys. Nine unique matched pairs require 18 field updates. The other 24 matched pairs have no assigned parity. Four legacy-only documents have none of the projected fields. The one Plus-only odd biweekly account is inactive and excluded. Review its assignment before reactivation.

Two odd consumers manage common purchases. Change only their consumer parity, preserving compras and isCommonPurchaseManager. Legacy typeConsumer and typeProducer swap par/impar. All seven active Plus biweekly consumers use Spanish values. Map par to odd and impar to even in ecoCommitment.parity in a single step. Producer parity swaps even/odd. Never re-invert the calendar on top of this change.

## Open release checks

- None of the nine expected memberDirectory documents existed at the matching keys. Confirm the deployed projection behavior, reconcile the directory separately and verify both clients after refresh. A successful user update alone cannot establish this.
- Repository reminder logic falls back to an applicable commitment for unknown parity. The directory builder maps noncanonical parity to null. Verify deployed behavior and exercise even/odd reminders without sending live notices. See [Functions](../../../functions/src/index.ts) and [directory](../../../functions/src/member-directory.ts).
- Confirm actual cutoff, W53 preparation and W01 opening. Review the fresh aggregate fingerprint against the private audit before approval. Capture a protected preimage and require reviewed before/after fingerprints and independent read-back before enabling any production executor. Verify downstream effects separately from restoring source fields.

## Reproduce from functions

The [script](../../../functions/scripts/w53-parity.cjs) accepts only --audit-production against live Firestore. It rejects unexpected cohort shapes. Fingerprints cover projected fields and keys, excluding unrelated fields. Never include private records in GitHub.

```sh
node scripts/w53-parity.cjs --audit-production
firebase emulators:exec --config ../firebase.strict.json --project demo-reguerta-w53 --only firestore 'METADATA_SERVER_DETECTION=none node --test test/w53-parity.test.cjs'
```

Local demo only, with synthetic fixtures and a loopback emulator. Use --demo-audit, then --demo-swap with the reviewed initial digest and --demo-restore with the resulting digest. The [four tests](../../../functions/test/w53-parity.test.cjs) passed including rejection of stale plans and repeated swaps, and full comparison after restoration. Functions lint and build passed. No live write mode, deployment, registry repair or mobile release test is included.

## Production history preview 18 December 2026

The [read-only preview](../../../functions/w53-production/preview.cjs) ran after the [isolated tests](../../../functions/w53-production/archive.test.cjs). At 10:28:46 UTC the current and 09:43:45 UTC Firestore reads produced the same simulated reference and historical evidence. Both returned REVISAR_LINEAS with the original check and OK with the additional evidence. No W53 orders were present. This exercise cannot establish the January close or validate a production deployment.

All 286 historical lines for 53 orders matched Plus. The 36 absent legacy product references covered 20 orders and 13 distinct source products. Three lines came from 2026-W01 and 33 from 2026-W02. Matching checks legacy dates, parent, buyer, Plus week key, product and quantity. Four of those 36 required a half-kilo conversion. Across all lines 30 required conversion, and the 51 legacy product IDs grouped into 48 products. Each line and each original stock key stays separate in the reference. The comparison uses projected fields and document versions, so a later restore needs a fresh review.

The [shared migration mapping](../../../functions/scripts/legacy-weight.cjs) supplies candidate pairs. The preview also checks vendor and units. Of nine pairs present on both sides of the legacy catalog, eight were verified. One maps an approximate kilogram to a kilogram. A separate possible 500 g and 1 kg pair is unmapped. Neither ambiguity affected the observed lines. Review both before generalizing the grouping to the entire catalog. No product, order, stock, profile or cloud configuration was changed.

From functions run `node --test w53-production/archive.test.cjs` first. The authorized command `node w53-production/preview.cjs --read-production` has no write mode. Recheck the cohort and historical evidence before any activation. A real production close still requires independently verified evidence, profile and directory checks, and controls for late writes.

## Yemaya weight migration

The initial test incorrectly represented 500 g figs as a bulk SKU. The subsequent read-only audit found a fixed-price box. The [local resolver](../../../functions/scripts/legacy-weight.cjs) now preserves both identities and quantities. A €2 box stays a box and approximate kilograms stay at €4/kg. The €5/kg Kaki persimon remains separate. Only the reviewed potato pair converts from €0.50 per 500 g to €1/kg. Ambiguous fig amounts, labels or formats block the weekly migration. Its W28–W34 execution scope is unchanged.

### Isolated fig repair

On 18 December 2026 the [emulator test](../../../functions/test/yemaya-weight.emulator.test.cjs) used a fresh demo database. A W28 order migrated with three boxes, one kilogram of figs, 2.5 kg of potatoes and one kilogram of persimmon. Five lines, four SKUs and €17.50 survived read-back. The separate W01 historical join retained both fig formats.

The ten-line transaction was tested only with synthetic allocations reproducing the audited weekly totals. W30 had six lines for 7 kg and €28, W31 two for 2 kg and €8 and W33 two for 4 kg and €16. Replacing the erroneous 6.5 kg of persimmon restored 13 kg of figs and preserved €52. A mismatch stopped the entire batch. Replay produced zero updates. The test compared all original lines, header versions, catalog stock, original timestamps, an unrelated persimmon line and W23 before and after. No production data was accessed for the repair. This test contains no live repair command.

### W23 historical identity

The prior audit found one €4 line labelled Spaghetti sharing the current 500 g fig box ID. Its legacy line lacked a product name and unit price. Local legacy iOS code in ProductsDataSource.swift permits changing the catalog entry under the same ID. OrderLineFB stores a product reference, company, quantity and subtotal. FirestoreSyncManager.swift takes the snapshot name and price from the catalog during migration. A reused ID or a catalog change is plausible. Neither proves which item was supplied. Preserve W23 pending a contemporaneous receipt or supplier record. The separate legacy iOS migration also contains an older conversion table. This backend change does not update that importer.

Run from functions in a fresh emulator separate from the HU-086 suite.

```sh
node --test test/migrate-legacy-orders.test.cjs w53-production/archive.test.cjs
node_modules/.bin/firebase emulators:exec --project demo-reguerta-hu086-order-migration --config test/w53-recovery-lab/emulator.json --only firestore 'node --test test/yemaya-weight.emulator.test.cjs'
```

### Production fig repair preview

On 18 December 2026 two [read-only simulations](../../../functions/w53-production/fig-preview.cjs) returned identical version and patch fingerprints. The proposal targets exactly ten existing Plus line keys. W30 covers six lines (€28, 3.5 → 7 kg), W31 two (€8, 1 → 2 kg) and W33 two (€16, 2 → 4 kg). Each line keeps its subtotal. The seven proposed changes are product ID, product name, quantity, unit price, unit name, unit plural and unit abbreviation. The €5/kg persimmon snapshot becomes the €4/kg approximate-weight fig snapshot. The affected subtotal stays at €52. All 60 line IDs and cent amounts across the ten orders matched legacy, with order and producer totals reconciled to €345.40. The W23 Spaghetti line (€4) was checked separately and excluded. No catalog, stock, boxed figs or header changes are proposed.

From functions run `node w53-production/fig-preview.cjs --read-production` only with authorized read access. The script has no apply mode. It uses projected fields in a read-only transaction and computes the changes in memory. [Negative tests](../../../functions/w53-production/fig-preview.test.cjs) cover conflicting references, amounts, W23 and replay. Before any separately authorized repair, compare the reviewed fingerprint, keep a protected rollback copy and require transactional checks and independent read-back.

### Production fig repair completed

At 11:33:22 UTC on 18 December 2026 a single authorized Firestore transaction updated seven fields on ten existing production/plus-collections/orderlines documents in reguerta-9f27f. A private, checksummed backup outside Git was decoded and compared to every original document and version before writing. The transaction checked the reviewed preview fingerprint, the backup, W23 and per-line versions. No other document was written.

Independent reads confirmed one commit timestamp and exact equality to each original document plus its seven approved field changes. W30, W31 and W33 now contain 7, 2 and 4 kg of bulk figs at €4/kg, preserving €28, €8 and €16. All 60 line references and cent amounts across the ten orders matched legacy, with unchanged headers, vendor totals and a combined €345.40. The €4 Spaghetti snapshot in W23 retained its original version. Historical identity remains unresolved. The original preview checks the old persimmon state and should now reject replay.

### Production directory preview

On 18 December 2026 two [bounded read-only previews](../../../functions/w53-production/directory-preview.cjs) returned identical input versions and projections. Production still had zero directory documents. The 34 Plus source documents included 33 active members and one inactive account. Each active key matched legacy. Four legacy-only keys were excluded. The parity fingerprint matched the 15 December audit. All 33 projections passed. The preview proposed 33 creates, zero replacements and zero deletions. Replaying in memory proposed zero creates.

The current assignments are three even and four odd biweekly consumers and one producer on each parity. Five members manage common purchases, including two odd consumers. Eleven profiles have a producer role. The projection preserves roles and normalizes par/impar to even/odd without swapping assignments. No personal data is included in the report.

Run from functions after build with authorized read access using `node w53-production/directory-preview.cjs --read-production`. The command has no write mode. Before generation, require the same reviewed snapshot and explicit authorization for create-only writes, then compare the persisted directory with the source. Neither Cloud Functions generation listed onMemberDirectorySourceWritten. Validate ongoing synchronization separately before enabling Plus.

### Production directory creation

On 2026-12-18 at 11:41:54 UTC, after explicit approval, one Firestore transaction
in reguerta-9f27f (default database) rechecked the reviewed fingerprint and empty
target, then created 33 documents in production/plus-collections/memberDirectory.
The [create-only helper](../../../functions/w53-production/directory-create.cjs)
used no updates or deletes. No orders were accessed and no shifts were rotated.

Independent read-back matched all 33 documents exactly, including active keys,
roles and parity. All had identical creation times and unchanged update times.
The versions of 37 legacy and 34 Plus user records were unchanged. Four legacy-only
and one inactive Plus account remained excluded. Consumer even/odd counts were
3/4 and producer counts 1/1. Five common purchase managers were preserved.
A fresh preview found zero missing profiles. The emulator suite passed 10/10,
including drift, atomic rejection and replay. No directory sync function was
found in the Gen 1 or Gen 2 inventory. Future synchronization remains separate.

### Isolated directory synchronization

18 December 2026. Run `bash test/member-directory-lab/run.sh` from functions
with Node 22. The [lab](../../../functions/test/member-directory-lab/run.sh)
loads only onMemberDirectorySourceWritten into the local Functions emulator
with demo-reguerta-directory and a local Firestore emulator. Both environment
names are synthetic. No live data or deployment was needed.

The [checks](../../../functions/test/member-directory-lab/verify.cjs) passed
for creation, deactivation, reactivation, deletion, recreation, parity changes
in both directions, weekly reset, privacy, rapid writes and environment isolation.
Direct replay of stale and duplicate events left the latest profile intact.
The W53 batch changed seven consumer assignments (3/4 to 4/3 even/odd) and
both producer assignments while preserving two managers. Source, legacy and
order controls kept their versions. Backend security tests passed 32/32,
as did lint and build.

The trigger reads the current Plus user and directory document transactionally,
skips identical projections and requests retries on failure. Cloud retry delivery
was not tested. Projection is asynchronous per user. Recheck all affected rows
after rotation before reopening. The wildcard includes both Develop and production.
Before any separately authorized deployment, compare existing rows again because
events before activation are not replayed by this lab.

### Directory synchronization activation

2026-12-18 11:50 UTC · reguerta-9f27f. After approval, deployed only
onMemberDirectorySourceWritten (Gen 2, Node 22, europe-west1). Cloud Functions
reported ACTIVE and retry enabled. Eventarc in eur3 confirmed the destination
and default Firestore write filter on `{env}/plus-collections/users/{memberId}`.
The handler accepts develop and production only. The other 37 functions retained
their regions, states and hashes. Lint, build and 32 backend checks passed.

Before and after deployment the 33 production profiles matched both sources,
including the same document versions, 3/4 even/odd consumers and 1/1 producers.
No test writes, user changes or order access. Initial logs showed no sync or
error. Verify the next legitimate change against the matching directory entry
and logs in each environment. Activation alone does not demonstrate delivery.

### Live Develop directory test

18 December 2026, 11:58:30–11:58:43 UTC, reguerta-9f27f. Both unique test
paths started empty. Only the synthetic develop/plus-collections/users document
was written directly. The deployed trigger projected the complete expected
profile after each change. Consumer/producer parity followed even/odd, odd/odd,
odd/even, even/even and even/odd. Deactivation removed the profile while
retaining the inactive source. Reactivation recreated it as odd/even. Deleting
the active source removed the projection automatically. Develop logs recorded
six writes and two removals in order. A separate read at 11:58:57 UTC confirmed
both documents absent. No production data, real members, orders or Auth accessed.

### Production directory watch

18 December 2026 12:06:43 UTC. Verified ACTIVE in reguerta-9f27f:
[verifyNextMemberDirectoryProduction](../../../functions/directory-watch/index.cjs),
europe-west1, one instance and one request at a time. Eventarc confirmed
production/plus-collections/users/{memberId} in the default database. All 38
existing functions retained their states and update times. Both email policies
were read back with the expected channel and mutually exclusive result filters.
No production test writes or simulated emails. No result at initial read-back.

The first delivered event is compared against the current source version and
full expected projection in a read-only transaction. Up to six attempts allow
42.5 seconds of waiting. Superseded or unverifiable results request review.
Only the outcome is logged. Process memory and prior terminal logs suppress
repeats on a best-effort basis, not an exactly-once guarantee. The window ends
15 January 2027 12:05:27 UTC. No event means no email. The trigger remains
deployed but skips checks outside the window. Retire only this function and
the two dedicated policies after confirmation, retaining the shared channel.

Seven local tests passed via directory-watch/stage.sh with a fresh absolute
destination after build. Backend tests passed 32/32 and lint passed.

### Directory email rehearsal

18 December 2026 12:15:46 UTC. Both Cloud Monitoring test messages arrived in
the configured Gmail inbox. Two temporary policies used the original channel
and isolated synthetic log filters. The first pair matched in Logging but did
not open incidents. Fresh test events triggered both outcomes. Both temporary
policies were removed. The original policies and function were unchanged, with
zero terminal watch results. No Firestore access. Real event delivery is pending.

### Isolated production workflow

18 December 2026. Run `bash test/run-w53-production.sh` from functions with
Node 22. The [package builder](../../../functions/w53-production/stage.sh)
checks five scheduled exports for Europe/Madrid. The [test](../../../functions/test/w53-production.emulator.test.cjs)
runs the packaged [workflow](../../../functions/w53-production/workflow.cjs)
on demo-reguerta-w53 at 127.0.0.1:18453. The clock, future midnight read and
fixture metadata are simulated. Transactions, commit, receipt and read-back
use the local Firestore emulator. No live access, deployment or notifications.

The fixture uses 37 legacy and 34 Plus records, 33 active projections, 53
historical orders with 286 lines and two additional W53 orders (one commitment,
one waiver). The 36 exceptions cover 20 orders and 13 products, split 3/33
between W01/W02. Four of the 30 half-kilo conversions occur in those exceptions.
51 historical variants resolve to 48 products. Stock keys remain separate.
The parity audit now compares the directory against the source assignment
before applying any proposed change. Both before and after match 9/9.

| Madrid on 4 January 2027 | Expected and observed in the lab |
| --- | --- |
| 00:15, 00:20, 00:22 | Capture, independent check and atomic rotation |
| 00:25, 00:35 or 00:45 | Recover the original midnight view after earlier failures |
| 00:30, 00:40 or 00:50 | Revalidate the recovered reference and rotate once |
| 00:55 | Verify receipt and all profiles, report missing rotation or missing reference |

Seven consumers change from 3/4 to 4/3 even/odd. Two producers exchange
assignments. Two common purchase managers retain their roles. Exactly nine
keys change per store, with 27 single-field patches and a receipt committed
together. Repeated rotation checks the receipt. The 24 remaining active
profiles, orders, lines, products and stock were preserved. All recovery
attempts failing leaves the rotation blocked. Injected header, line, stock,
directory, vendor, archive and reference errors blocked the swap. Aborting
before receipt creation left no partial rotation.

Before deployment, verify the approved cohort digest and historical assumptions
again in a separate read-only review. Confirm the business cutoff and a protected
preimage. The workflow blocks an empty or unresolved W53. The deployment,
production notifications, 01:00 watchdog, actual historical reads at the future
cutoff and legacy checkout reopening remain separate. No live schedule was created.

### Isolated production notifications and backup

18 December 2026. Run `bash test/run-w53-production.sh` from functions with
Node 22, Python 3 and the Firestore emulator. The package now exposes six
Madrid schedules, including watchW53RotationProduction at 01:00 on 4 January.
The [watch](../../../functions/w53-production/notices.cjs) reads only the
production rotation verifier's terminal logs from 00:55 inclusive to 01:00
exclusive on 4 January 2027, Madrid time. It checks the cycle, slot, service,
region, outcome and status. It never writes Firestore or retries the swap.

| Check | Expected email |
| --- | --- |
| 00:20 | Closure verified or review required |
| 00:25, 00:35, 00:45 | Successful recovery once, or urgent review if the final attempt fails |
| 00:55 | Confirmed rotation or urgent review |
| 01:00 | Urgent review only for missing, contradictory or unverifiable results |

A known failure already reported at 00:55 suppresses a redundant backup email.
Duplicate equivalent results count once. An incomplete paged search or access
error raises the backup alert. A result in the logs cannot establish email
delivery. If the backup job itself never runs, it cannot emit a notice.

All 11 tests passed, including the [integrated scenarios](../../../functions/test/w53-production.emulator.test.cjs)
and [notice checks](../../../functions/test/w53-production-notices.test.cjs).
The [seven policies](../../../functions/w53-production/policies.cjs) were
evaluated locally, with synthetic log responses. A [loopback SMTP inbox](../../../functions/test/w53-mailbox.py)
received and decoded all seven distinct test subjects and bodies. Lint and build
passed. No cloud deployment, live log or Firestore access, external mail or
channel change. Real Monitoring filters, scheduling, permissions and mailbox
delivery still require a separately authorized cloud check.

### January delivery rehearsal

Original findings before the [Plus fix](#plus-producer-day).

18 December 2026. Thursday 7 January is a scenario only. Tuesday 5 remains
possible and Wednesday 6 has been ruled out by the maintainer. From functions
run [the local lab](../../../functions/test/w53-calendar-lab/run.sh) with
Node 22, Swift, Python 3, Java and the cached Kotlin 2.3.21 dependencies.
LEGACY_IOS and LEGACY_ANDROID can point at the old sources. No phone, external
service, shared rules or Firebase project is required.

The [emulated calendar command](../../../functions/test/w53-calendar-lab/calendar.cjs)
stored the 2027-W01 Thursday exception and replayed it without a second change.
The Plus default stayed Wednesday. The old global setting was changed to Thursday
for W01 and restored to Wednesday for W02. The [native probes](../../../functions/test/w53-calendar-lab/native.py)
compiled Swift and Kotlin calendar and order predicates from the workspace
(legacy iOS 7a34446, legacy Android 78525f2, Plus 7491ebae). They supplied
a Madrid clock, one selected item and no confirmed order. The 58 inputs per
platform characterize current behavior, including the early-access defect.
These are extracted predicates, not full UI or physical device tests.

| Madrid | Expected | Legacy with current state | Plus iOS and Android |
| --- | --- | --- | --- |
| 4–7 Jan | Consult W53 | Consult W53 | Consult W53 |
| 8 Jan | Reserved for producers | Reserved | Checkout enabled too early |
| 9–10 Jan | Order W01 | Open | Open |
| 11–13 Jan | Consult W01 | Consult W01 | Consult W01 |
| 14 Jan | Reserved for producers | Reserved | Checkout enabled too early |
| 15–17 Jan | Order W02 | Open | Open |

An old Wednesday setting can expose Friday 8. Retaining Thursday into W02 can
block Friday 15. Android with a simulated retained home day can admit Friday or
block Saturday. Keep Thursday through W01 and restore the old setting after
Sunday close, ahead of the next delivery. Confirm client refresh separately.

An [emulator-only rule](../../../functions/test/w53-calendar-lab/guard.cjs)
checked 36 synthetic header and line creates including one millisecond before
each opening and the exclusive Monday cutoffs. A further queued create failed
on reconnect Friday. This isolated rule uses a test clock and simplified
documents. Updates, deletions, stock, reconnect after reopening, role exceptions
and integration with deployed rules remain unverified. Do not deploy the fixture.

### Plus producer day

18 December 2026. Run `bash test/w53-calendar-lab/run.sh` from functions.
Each alternative starts a fresh local Firestore demo. The W01 exception stays in
place when W02 uses the Wednesday default. No delivery date was selected.

| Delivery in Madrid | Producer day, checkout blocked through 23:59:59.999 | First order at 00:00 | Close, exclusive |
| --- | --- | --- | --- |
| Tue 5 Jan | Wed 6 Jan | Thu 7 Jan | Mon 11 Jan |
| Thu 7 Jan | Fri 8 Jan | Sat 9 Jan | Mon 11 Jan |
| Wed 13 Jan | Thu 14 Jan | Fri 15 Jan | Mon 18 Jan |

The extracted Swift and Kotlin predicates passed 58 inputs per scenario per
platform, including diagnostics with missing or retained settings. A current
cart follows the weekly window. A previous-week cart always fails the submission
check. Consultation ends on delivery day. Both routes schedule a Madrid midnight
refresh. The probes inject time and do not exercise UI timers or physical devices.

The simplified emulator guard checked 36 creates and rejected a queued create
on producer day per scenario. No deployed rule was tested or changed. Without
the Thursday override the Wednesday fallback opens Friday 8. Verify refresh,
late writes and device behavior before activation.

### Firestore order window

18 December 2026. Run `bash test/w53-calendar-lab/run.sh` from functions.
The [candidate generator](../../../functions/test/w53-calendar-lab/candidate.cjs)
restricts the local phase1 and strict sources to develop and replaces overlapping
grants in memory. The [fragment](../../../functions/test/w53-calendar-lab/window.rules)
has no deployment target. It uses request.time. The test substitutes a private
clock for boundary cases and also loads the server-clock version separately.

The emulator seeds a private develop/orderWindow with one enabled writer, ISO
key, numeric week, opening, exclusive closing, frozen legacy IDs, login policy
and trusted vendor mappings. Only the three Madrid winter cycles are valid.
W01 requires the server exception to match the approved schedule. W53 and W02
require the Wednesday default and no exception. The client cannot change the
calendar, clock or gate. No scheduler or shared data was changed.

The [SDK checks](../../../functions/test/w53-calendar-lab/protection.cjs) use
synthetic authenticated clients, separate legacy writes and Plus batches.
They disconnect the client, observe the local change, move server time, reconnect,
check permission-denied and inspect persisted results. They cover both delivery
dates, both profiles and each writer separately.

- Valid orders, a 20-line Plus basket, current edits and cancellations work.
  Closed-week writes, cross-week retagging, mixed batches, invalid parents,
  archived legacy IDs and queued updates and deletes after close are rejected.
- Orders remain readable after close. The vendor can mark a Plus order read and
  change its own catalog price on producer day. The phase1 candidate handles
  absent initial vendor status fields on the first transition.
- A queued Plus create dated before opening is refused even after opening.
  The client timestamp is a consistency check, not proof of intent. A legacy
  W01 create queued on producer day succeeds if received within W01. Requiring
  fresh authentication blocks old sessions including valid buyers. A new
  session can still submit the same unstamped legacy payload.
- The legacy header can persist alone if the line reaches the server after
  close. Direct buyer stock writes are denied even during opening because the
  decrement carries no week or order reference. This breaks normal legacy
  checkout. A vendor acting as a buyer of its own product is also ambiguous.

Keep this candidate isolated. The scripts do not install a stock reconciler,
build a live archive list, certify existing role policies, or test native UI,
mobile persistence across restarts or privileged backend writes. Verify all
before rollout. The lab restriction on config and catalog writes is temporary.

## Isolated production review portal

Run `cd functions && bash test/run-w53-production.sh` from the repository root with Node 22, Java 21 and the Firestore emulator. The [portal package](../../../functions/w53-production-portal/stage.sh) has a separate codebase and four exports. Its build does not deploy anything. The [integration test](../../../functions/test/w53-production-portal.cjs) uses loopback Firestore, a simulated administrator and clock, in-memory Logging responses and a local SMTP sink. No cloud configuration or real inbox was used.

- The simulated workflow closes W53 and rotates the 33-profile fixture. The portal verifies the sealed reference, parity and evidence for the 36 historical lines. A changed archive or tampered seal blocks the live view and prevents a false clear. The live view requires a valid close. Training uses separate fictional cases.
- The login shell is public. Access to reports and history requires a verified, recently authenticated active administrator with an independent grant. The test denied anonymous, disabled and ungranted access. Production needs its own W53_PRODUCTION_BROWSER_KEY and W53_PRODUCTION_ADMIN_GRANTS. Confirm grants from the production membership and check client access restrictions before activation.
- Only private review cards and their version history under production/w53Audit2026/reviews or demoReviews are writable through the portal. The live stock adjustment endpoint rejects requests. The emulator checked an empty order, a stock discrepancy, all three states, a stale save, refresh, history isolation and reopening after changed evidence. The order, line and product snapshots and versions matched before and after the exercise.
- The [three policy templates](../../../functions/w53-production-portal/policies.cjs) need approved channel IDs and the production report URL. A new escalation alerts administrators. Editing just the note or saving in training does not. Nearby escalations may be grouped. Inspect all open cards. Email contains the action and a private report link, with no case details.

| Madrid, January 2027 | 10:00 reminder | 10:05 backup |
| --- | --- | --- |
| 4 · W53 | Two pending, one escalated | Confirmed |
| 11 · W01 | Clear, no reminder email | Confirmed |
| 18 · W02 | Invalid reference, then separate successful replay | Missing result and unreadable logs both trigger urgent review. Successful replay confirmed |

The reminder includes the closed week's unclarified orders, including orders awaiting confirmation, and joint stock cases across all weeks. The backup accepts only a matching production result from 10:00 inclusive to 10:05 exclusive. It verifies execution, not inbox delivery. On a critical alert check the two jobs and review the report manually before distribution. The local mailbox received three distinct templates. Cloud scheduling, Monitoring routing, actual sign-in and inbox delivery require separate validation after approval.

## Technical access rehearsal

The [production portal](../../../functions/w53-production-portal/service.cjs) accepts an optional single read-only technical identity. Keep W53_PRODUCTION_TECHNICAL_GRANT unset until the owner confirms the account and activation. For future configuration, use technicalPin with the confirmed Firebase Auth UID and verified email in a trusted environment. This scoped digest is separate from administrator grants. Removing it and rolling out the configuration withdraws this access. No membership, role, custom claim, notification subscription or Firestore rule is needed. An independent existing administrator grant retains its own permissions.

A recent verified password session and enabled account are required on every private request. Technical readers can see private orders, stock, review notes and history in both views. The portal identifies the read-only session, omits edit forms and denies saves and adjustments on the server in both modes. Keep these reports private.

The [isolated test](../../../functions/test/w53-production-portal.cjs) used a fictional identity without a membership link and simulated Firebase Auth. It covered reading history, direct write attempts, changed UID or email, missing or invalid grant, disabled or unverified account, expired or revoked session and wrong provider. The [emulator comparison](../../../functions/test/w53-production.emulator.test.cjs) checked the contents and versions of both user collections, memberDirectory and authLinks around the portal exercise. Administrator edits continued to work. No real account, sign-in or cloud deployment was involved.

## Verified technical identity

Firebase Authentication read-back confirmed an enabled account with verified email, the password provider and no custom claims. Its UID and normalized email matched the privately staged reader grant. The grant remains outside the repository and has not been deployed.

With a simulated session and in-memory demo data, both report views showed read-only access. The handler denied review saves and stock adjustments in both modes and rejected an unrelated UID. The separate Firestore emulator suite passed all 11 tests with fictional accounts. No live sign-in, membership change or production rollout took place. Require separate approval before activation and check signed-in history access and denied writes afterward.

## Portal preflight

The three active administrator identities passed the password, verified email, reciprocal membership and independent grant checks. The verified technical reader matched the private binding without a production membership link. Local simulations used the staged handler with the four current identities and simulated sessions. The pre-close page showed the waiting message, the fictional review exposed editing only to the administrators, and no reviews were saved. The emulator checked the transition and rejected pre-close mutations. Actual sign-in must be checked separately by each account holder.

Keep the deployment limited to the HTTPS export in the w53-production-portal codebase. Exclude the escalation trigger, both schedules and all alert policies. Keep private grants outside Git. Verify the deployed configuration against the approved identities before inviting sign-in.

## Portal activation

19 December 2026. After approval, deployed only w53ReportProduction in europe-west1 on reguerta-9f27f. [Open the fictional review](https://w53reportproduction-zhfetx3a6q-ew.a.run.app/?mode=demo&view=review). The active configuration matched the three approved administrator grants and the technical reader. No portal notification trigger, scheduler or alert policy was activated. No membership, Auth, order, stock, review or rule changes were made by the deployment checks.

The public login returned 200 with no-store and framing restrictions. Six unauthenticated or invalid-token requests returned 401 with empty bodies. The four identities passed simulated sessions against the staged handler. Each holder still needs to check an actual password session. Verify the reader banner and absence of edit controls, or the administrator controls, without saving a review. Before the cutoff the live view displays a waiting message. Availability of the actual report requires a validated close. Functions lint, build, 11 emulator workflow tests and 24 portal tests passed. One standalone emulator test was skipped in the separate portal run.

## Demo-only administrator rehearsal

Firebase Authentication confirmed the selected test account's verified email and password provider after the owner opened the verification link. No member record, Auth claim or membership link was changed. The private local grant is a digest of a dedicated namespace, UID and normalized email. Never infer it from a Develop role. The optional W53_PRODUCTION_DEMO_ADMIN_GRANT remains unset on the deployed portal. Enabling or removing it requires a separately approved rollout. Recheck the identity first.

The [handler](../../../functions/w53-develop/portal.cjs) requires an explicit demo request from this principal and blocks live routes before reading membership, orders or the closure. It suppresses the live-mode switch. Training decisions are limited to demoReviews and their history. The technical reader cannot save changes. A shared technical and training identity is rejected.

The [loopback exercise](../../../functions/test/w53-production-portal.cjs) used fictional principals to move AUSENTE-01 from pending to escalated to clarified. The training administrator made the first and last decisions and a regular administrator made the second. The technician read all three authors, timestamps and notes. Stale edits, mismatched modes and live requests were rejected. The demo escalation generated no alert. A separate local simulated session using the verified identity returned 200 for both demo views and 403 for both live views. No real sign-in or cloud review write was attempted.

## Demo-only activation

19 December 2026. Updated only w53ReportProduction in europe-west1 with the approved training identity. The deployed settings matched the three administrator grants, technical reader and training grant. The 42 other function update times were unchanged. No production portal alert policies or jobs were active. The anonymous login returned 200 and six unauthorized requests returned 401. The emulator suite passed 11 tests. The production demo card AUSENTE-01 had no prior revisions before or immediately after deployment. Confirm pending, escalated and clarified in that order using the training, regular and training accounts, then check all three versions with the technical reader.

### Signed-in training review

19 December 2026 at 23:14:21 Madrid. The training administrator opened the fictional W01 case AUSENTE-01 and saved V1 as pending. The portal showed the same initial review and note after refresh. A read-only check matched the single demo history record to the expected actor and case revision. No production portal alert policy or job was active. The regular administrator escalated V2 at 23:19:23 and the training administrator clarified V3 at 23:20:27. The technical reader saw all three notes and transitions unchanged after refresh with no edit controls. The replay matched the stored authors and revisions against the two expected accounts.

### Production portal email rehearsal

20 December 2026, Madrid. Read-only replay of AUSENTE-01 V1–V3 matched both actors and the demo revision. The production handler ignored all three demo paths. In memory, only V2 triggered escalation on a simulated live path. The simulated 11 January 10:00 reminder counted nine pending and one escalated before V3, then nine pending and none escalated. Four focused notice tests passed.

Two temporary Monitoring policies matched only dedicated synthetic signals for W53D191226R87. The first two pairs produced no observed incident. The final pair opened two incidents at 00:02:11 Madrid. Gmail confirmed both PRUEBA messages in the single approved inbox with demo links. Both policies were removed and the original policy inventory matched. No Firestore writes, deployments or live activation. Live event delivery and scheduled execution remain untested.

### Production backup email rehearsal

20 December 2026, Madrid. Nine backup tests passed. The production watch handler with simulated January slots returned MISSING for an absent result, SEEN for a completed clear run and UNKNOWN for a failed lookup on all three dates. Only the simulated 11 January 10:05 W01 failure was mapped to TEST_MISSING in a dedicated log. One entry opened one critical test incident at 00:11 Madrid. Gmail confirmed one PRUEBA W53B1005R286 message with the demo review URL in the approved mailbox. No retry. Removed the temporary policy and verified the original policy inventory. No Firestore writes, function or scheduler changes. Actual scheduled execution remains untested.

### Production review alerts active

20 December 2026 Madrid. Deployed only notifyW53EscalationProduction, remindW53ReviewsProduction and watchW53ReviewsProduction in europe-west1. All three are ACTIVE. Eventarc targets the escalation function for production/w53Audit2026/reviews/{reviewId} with retries. It excludes demoReviews and history. Scheduler targets the authenticated regional functions at 10:00 and 10:05 Europe/Madrid on 4, 11 and 18 January. Both jobs are enabled with first runs on 4 January 2027 at 09:00 and 09:05 UTC. The handlers guard the year. Retire the recurring jobs after the final check.

Read back three enabled policies with the approved single email channel, exact live filters and five-minute rate limit. Close escalations may be grouped. The 43 prior function timestamps, other schedules and policy IDs matched. All 16 local tests passed, including the emulator workflow and local mail sink. No production data writes or manual live signals. Before the first reminder verify the sealed production close reference. A missing or invalid close prevents a confirmed result and should cause the critical backup alert. Verify actual delivery on the first escalation and check both job results on each date.

### Production close activation

20 December 2026. A read-only check matched 33 profiles and the approved assignment digest. The current and 45-minute historical previews agreed on 36 historical lines, with zero changes or stock discrepancies. W53 was still empty. All 11 isolated workflow and notification tests passed.

Only closeW53Production, verifyW53CloseProduction and recoverW53Production were deployed in europe-west1. Read-back confirmed private invokers and enabled Europe/Madrid jobs for 4 January 2027 at 00:15, 00:20 and 00:25/35/45. Capture reads the 00:00 snapshot. Only an absent production/w53Audit2026 may be created. An invalid existing reference requires review. No checkout lock or parity rotation was deployed. The reference and rotation receipt were absent after deployment. All 46 earlier function update times and other schedule and policy inventories matched.

Four policies target the sole approved mailbox. The two positive messages clarify that rotation needs separate confirmation. Check the actual verification result at 00:20 and any recovery by 00:50. These policies require log signals. Silence does not demonstrate success. Verify mailbox delivery and retire the recurring schedules after the cycle.

### Production rotation activation

20 December 2026. The operator approved scheduling with transactional checks while the general late-write block remains pending. The private local backup contains the 27 original parity fields and expected values. Read-back after deployment matched the backup, 33 profiles and approved digest. The close and receipt were absent. All 11 isolated workflow and notification tests passed. The 45-minute historical preview matched the current preview with no discrepancies.

Only rotateW53Production, verifyW53RotationProduction and watchW53RotationProduction were added in europe-west1. Confirmed private invocation, enabled Madrid jobs for 4 January 2027, three single-channel policies and unchanged inventories for 49 earlier functions, prior schedules and policies. Existing runtime identities retain Editor. No IAM roles were added manually.

At 00:22, 00:30, 00:40 and 00:50 the transaction independently checks the midnight reference, reconciliation, archive and assignments. A single commit changes seven consumer and two producer parities across three stores and creates one receipt. Later attempts validate the receipt. At 00:55 check the confirmation or critical notice. At 01:00 the watchdog checks verifier logs, not email delivery. Verify receipt, actual mail and late orders separately before reopening. Retire recurring schedules after review.

### Production legacy freeze rehearsal

20 December 2026. Run `bash test/w53-production-freeze/run.sh` from functions. The
[candidate](../../../functions/test/w53-production-freeze/freeze.cjs) replaces
the legacy recursive grant in each local rules profile in memory. There is no
deployment target. Compare with the effective rules before any separate rollout.

Starting at 4 January 2027 00:00 Madrid (3 January 23:00 UTC), Firestore server
time denies legacy order and line writes, product creation and deletion, and
any stock change. Existing catalog edits that preserve stock retain the base
permissions. The freeze covers every client role, including producers. Reads,
Develop and Plus retain their existing rules. Trusted backend writes bypass
client rules. The hold has no automatic end. A new login cannot bypass it.

The [SDK suite](../../../functions/test/w53-production-freeze/verify.cjs) loaded
the server-clock variant and a private simulated-clock variant of both phase1
and strict on loopback. A pre-close checkout and a timely reconnect succeeded.
Separate pending header, line, edit, deletion and stock mutations were visible
locally or queued while the observer still saw the original state. Reconnecting
at midnight, at 00:22 and on 9 January rejected all five mutations per run.
Online transactions, increments in both directions, retagging, nested writes,
stock removal and mixed batches were also denied after closure. A price-only
edit succeeded. The rule does not repair split purchases. A header can survive
alone and an accepted line can lack its separate stock decrement.

Before reopening, reconcile partial carts and confirm physical quantities,
replenishments and any intervening changes. Decide which writer owns W01.
Blindly removing the hold admits queued stock changes with no order or week
identifier. Producer stock maintenance requires a separate controlled path.

The iPhone 11 and Xiaomi ran instrumented legacy Debug copies over USB on
demo-w53-lab. The [USB fixture](../../../functions/test/w53-production-freeze/usb.cjs)
shares the cutoff predicate and uses synthetic identities and the binaries'
fixed develop path. Only the authenticated SDK suite uses the complete local
profiles with production paths. The actual deployed rules were never accessed.

Each phone persisted one empty W53 header and retained a one-basket cart.
After advancing the server clock from one millisecond before midnight to the
cutoff and swapping synthetic assignments, the client still showed W53.
Both online and offline submissions took place after the simulated cutoff.
The offline runs disabled Firestore networking before the switch. The iPhone
flagged an error after rejection, including after reconnect. The Xiaomi ended
with NONE and no error flag in both runs. Midpoint, drained and delayed reads
matched the pre-close header, zero lines and all six products at ten units.
The apps, routes and emulator data were removed. Functions lint and build
passed. Require independent confirmation of the saved order for legacy users.

### Legacy W01 reopening with one stock writer

20 December 2026. Reproduce in functions with Node 22 and Java 21.

```sh
REYES=TUE bash test/w53-stock-lab/start.sh reopen verify
REYES=THU bash test/w53-stock-lab/start.sh reopen verify
```

The [local rules](../../../functions/test/w53-stock-lab/integrated-rules.cjs)
require a private simulated approval, a matching W01 calendar and disabled
client stock writes. Only the local worker reconciles tracked products. The
approval stands in for operator sign-off after checking the close, rotation,
partial orders and physical count. The lab does not connect to those production
services. It uses synthetic identities on loopback and neither implements nor
publishes shared authorization rules.

The [SDK checks](../../../functions/test/w53-stock-lab/verify-integrated.cjs)
replayed a queued W53 header, line and stock update when W01 opened. All
three were refused. A queued header already labelled W01 was accepted on
arrival despite being composed on producer day. The old payload cannot prove
creation time. Confirmed lines drove deductions and cancellation restored the
balance. A repeated close scan had no further effect. Duplicate product lines,
an orphan, a shortage and unexplained stock required review. A nonempty order
with a denied extra line retained the count of observed lines in the unverified
list. No basket size or final marker exists to reconstruct the missing item.

For the phone tests, run the disposable lab in reopen mode. The simulated
delivery was Thursday 7 January, with W01 open from Saturday 9 at 00:00
until Monday 11 at 00:00 Madrid, exclusive. Each instrumented Debug app
opened a fresh W01 header using a synthetic buyer and selected one ecocesta
from the incoming grower. Between runs the lab reset the six products to ten
units each. Offline means Firestore networking was disabled for submission.

| W01 checkout | iPhone 11 | Xiaomi | Stored per phone |
| --- | --- | --- | --- |
| Online in window | Error flag | ORDER_ADDED | One line, stock 9 |
| Offline, reconnect in window | Error on reconnect | ORDER_ADDED | One line, stock 9 |
| Online after close | Error flag | NONE, no error | Empty header, stock 10 |
| Offline before close, reconnect after | Error on reconnect | NONE, no error | Empty header, stock 10 |

All eight headers initially appeared as pending. The four saved lines matched
the buyer, header, week and one unit at €2.50. Each balance had one correction.
The other five products stayed unchanged. All four offline midpoints showed
no lines or deductions. All four rejected attempts were flagged empty at close.
An empty header alone cannot distinguish an abandoned cart from a failed send.

Both SDK calendar scenarios passed on a separate pair of local ports. Functions
lint and build passed. Both USB apps and routes were removed. Keep legacy
reopening blocked. The iPhone rejects its own stock transaction after a saved
line, so a retry may duplicate the purchase. Xiaomi lacks a clear rejection.
Test multi-line saves, safe retry and cancellation on the actual clients before
relying on a single server writer. No production service was used.

### Legacy W01 multi-product retry and cancellation

20 December 2026. Local demo-w53-lab only, with the same simulated 9–11 January
window and server-only stock writer. Private Debug controls exercised the old
clients' order handlers. Each cart requested one ecocesta and one apple for
€2.50 each. Each scenario started with ten of each and a fresh W01 header.
In each network mode one scenario cancelled directly and another resubmitted
the same cart once before cancellation. The second send was forced through
the handler after resetting the test control. This tests replay safety, without
assuming a buyer can reach that action through the normal UI. Offline runs
disabled Firestore for each operation separately and reconnected inside W01.

On the iPhone 11, all four submissions stored just the ecocesta, reported
an error and left balances at 9 and 10. Both retries added a distinct line
for the same ecocesta under the same header. The total then looked correct
at €5 but the apple was missing. Both duplicate alerts stopped a second
deduction. All four cancellation attempts failed. The client must increment
stock before deleting each line, which this rule denies. At close, the two
single-line orders were unverified with no specific missing-product alert.

On the Xiaomi all four submissions returned ORDER_ADDED and stored both
products. Both forced retries kept one header but doubled the lines from
two to four (€5 to €10). Both products were flagged for review and stayed
at nine units each. All four cancellations removed the header and all lines,
restored both balances to ten and left no open issues at simulated close.

No extra line appeared just from reconnecting. The four explicit replays
all duplicated lines with new document IDs. Server snapshots taken while
offline showed no new lines or stock changes. The other four products
remained at ten throughout.

Two additional iPhone controls started with both lines inserted by the lab
under a fresh app-created header. The app read both lines and failed to
cancel online and offline. Both lines and both balances of nine survived
reconnection and close. The failure does not require an incomplete order.

The ten scenarios and eleven offline checkpoints were checked against
stored headers, line IDs, quantities, amounts, inventory and review results.
Both private builds and USB routes were removed. Keep this ruleset blocked.
Require replay-safe submission, confirmation of the exact requested products
and a cancellation that restores inventory once on both clients.

### Legacy W01 checkout through visible controls

20 December 2026. Physical iPhone 11 and Xiaomi, private Debug copies,
demo-w53-lab only. Same server-only stock rules and €5 synthetic cart.
The harness entered the order screen with a synthetic session and W01 clock.
XCUITest tapped visible iOS controls. On Xiaomi the app dispatched touch
events within its focused window because USB input injection was unavailable.
No direct checkout, state reset or deletion calls were used. Reopening means
relaunching the order screen. Offline means Firestore networking paused
after loading the screen, then restored within the window.

| Scenario | Persisted result | Stock from 10 each |
| --- | --- | --- |
| Xiaomi, single tap online, then tap behind visible confirmation | Two lines, €5 | 9 each |
| Xiaomi, two quick taps online, two separate runs | One success dialog, one header with four lines, €10 both times | 10 each, both flagged before deduction |
| Xiaomi, two taps offline then reconnect | Two lines, €5 | 9 each |
| iPhone, apple selected first online | Apple only, €2.50 | Apple 9, basket 10 |
| iPhone, basket selected first offline then reconnect | Basket only, €2.50 | Apple 10, basket 9 |

All three online Xiaomi cancellations cleared the orders and left ten units per product. The Xiaomi showed €10 on reopening the first duplicate. While offline the
server held an empty header. Cancelling offline left the two lines until
reconnect, then removed them and restored both balances. With quick online
duplicates the review guard froze the opening stock. Unlike the earlier
forced replay after settlement, even the first debit was still pending.

On iOS the Firestore error covered the cart. Tapping the final button area
again during the error and during offline loading did not add another line.
Reopening showed the partial order. Confirming deletion from the trash
dialog left the same line ID and deduction in both modes, even after
reconnection. The harness went directly to the order screen, so navigation
back to the real home screen was outside scope. Product selection order
varied with connectivity. These two observations cannot isolate causality.

Keep the proposed rules blocked. Verify a single accepted submission per
cart even during rapid taps, all requested lines present before success,
and cancellation that removes the lines and restores inventory exactly once.

### Legacy W01 client stock writes with automatic reconciliation

20 December 2026. Local demo-w53-lab only. The integrated emulator rules
allowed legacy stock updates inside W01. The Firestore worker compared the
last settled balance and valid lines with observed stock. Both physical
phones used the visible controls described above. Each basket contained
one apple and one ecocesta at €2.50 each. Starting inventory was ten each.
For a full outage the local USB data relay was stopped during submission
and again during deletion, then restored within W01. No production service
or shared rules were used.

| Phone and action | Saved lines and amount | Available per product after purchase | After confirmed cancellation |
| --- | --- | --- | --- |
| iPhone 11, online | 2, €5 | 9, client debit | 10, empty header |
| iPhone 11, relay disconnected, retry while loading | 2, €5 after reconnect | 9, client debit | 10, empty header after reconnect |
| Xiaomi, online single tap | 2, €5 | 9, one worker debit each | 10, header removed |
| Xiaomi, relay disconnected, two taps | 2, €5 after reconnect | 9, one worker debit each | 10, header removed after reconnect |
| Xiaomi, online rapid double tap | 4, €10 under one header | 10, duplicate review on both | 11, both flagged unexplained |

The offline midpoints retained the prior server state. On iOS, pausing
Firestore alone in a separate run still let one increment through before
the corresponding deletion. The temporary discrepancy cleared on resume.
The iPhone reused its empty header. At simulated close the final cancellation
was flagged empty-at-close, indistinguishable from an abandoned draft.

On Xiaomi the worker withheld both debits on duplicate lines. Cancellation
then credited an extra unit of each product. The report detected the surplus
but could not safely distinguish it from replenishment. In a separate SDK
control a single line triggered a correction from 10 to 9, then a late
client debit left 8 and an unexplained balance. The simulated close denied
further client stock and line changes.

[Integrated emulator checks](../../../functions/test/w53-stock-lab/verify-integrated.cjs)
exercise both failure modes with synthetic stock. Run
`bash test/w53-stock-lab/start.sh integrated verify` from functions.
Passing these checks confirms detection. Keep this proposal blocked until a
duplicate cannot inflate the order or the returned inventory, and a delayed
debit cannot reduce reconciled stock again. Require exact physical counts
and administrator review for ambiguous changes.

### W01 stock journal rehearsal

Local demo-w53-lab only. Run `bash test/w53-stock-lab/start.sh ledger verify`
from functions. The [worker](../../../functions/test/w53-stock-lab/ledger.cjs)
is separate from the deployed entry point. It requires a W01 gate with
`receiptsOnly` explicitly enabled. The product stock is a projection of
opening units plus registered deliveries less reserved units. Raw checkout
writes are provisional. A transaction reads current lines and receipts,
then commits the stock, reservation state, report and a new numbered
`balances/{product}/movements/{version}` record together when needed.
The record has server time, order or delivery deltas, previous and observed
stock, resulting stock and the physical correction. Retries with no change
add no movement. This records settled differences, not every intermediate
client write. It scans a small synthetic cohort only.

Repeated copies with the same order, product and quantity count once and
remain flagged. Conflicting quantities stop automatic settlement for that
product. No order or line is rewritten. The saved order total can therefore
still be wrong. Inspect the cart before packing.

Each supply requires a stable delivery ID in `w01Restocks`, a positive
quantity and the matching synthetic producer identity. The emulator rejects
edits, repeated creation, other owners and direct producer stock updates.
The unsigned USB clients simulate buyer writes only. A producer changing
the raw number outside this protocol would be indistinguishable from a
late return and could lose that change. Never apply this mode to shared
data without trusted separation, complete registration of every supply,
and a verified opening balance. No producer UI was added.

The [SDK checks](../../../functions/test/w53-stock-lab/verify-ledger.cjs)
replayed a late debit (8 back to 9), cancellation before settlement,
an extra credit (11 back to 10), a producer delivery during duplicate
review, concurrent return and replenishment, offline submission, two buyers,
quantity edits and conflicting copies. Replaying all journal deltas from
ten yielded thirteen after six new units and three net reserved units.
A second close scan left the journal unchanged. A product update after the
close report survived the old worker.

Physical controls used the same private order views and synthetic users.
The Xiaomi first stored two lines, then in a separate rapid-tap run stored
four lines (€10 on a €5 cart). The worker flagged both products and
reserved only one each, leaving nine of each. While the deletion dialog
was open a simulated producer registered three more apples. The first
cancellation removed one line and a delete request failed on that same
missing document. The other three lines remained. The journal corrected
the stale apple write from ten to twelve and retained both reservations.
Retrying cancellation left thirteen apples and ten ecocestas, with just
one return per product for that order. This does not guarantee atomic
cancellation or correct buyer totals.

On iPhone 11, two taps with the USB data relay stopped left the server
unchanged. Reconnection saved two lines, leaving twelve apples and nine
ecocestas. Cancellation across another outage restored thirteen and ten.
An empty header remained pending. The journal caught up asynchronously.
Replaying the final journals gave three debits and three returns per product
across the phone runs and a single delivery of three apples. Both private
apps, the UI runner and bridges were removed.

### W01 legacy producer restock rehearsal

Run `bash start.sh producer verify` in [the stock lab](../../../functions/test/w53-stock-lab/verify-producer.cjs).
This uses local Auth, Firestore and Functions under `demo-w53-lab`. Seed the
opening balance and `w01Managed: true` on each test product before enabling
legacy edits. The lab maps a synthetic authenticated UID to the product
owner. Its anonymous buyer fixture is unsuitable for shared rules.

Both legacy editors replaced the document with an absolute count, dropping
the marker. The checkout patch retained it. The lab only accepts replacement
by the mapped owner with unchanged metadata. A transaction captures the
submitted and projected counts, restores the marker and keeps the ledger
balance until review. Marker loss alone cannot prove a delivery. For each
trial a test operator supplied the independently observed increment and a
stable delivery ID via the [confirmation helper](../../../functions/test/w53-stock-lab/confirm-producer.cjs).
Positive confirmation creates one receipt atomically with the decision.
Zero dismisses the proposal. There is no new confirmation UI.

Physical trials used private builds, a fictitious producer, the original
product editing controls and a local Firestore relay. Offline means stopping
the data relay until a simulated buyer increased the same order line by one.
Each row starts after the preceding confirmation settled.

| Phone and connection | Form → submitted | Ledger before approval | Verified addition | Settled |
| --- | --- | ---: | ---: | ---: |
| Xiaomi online | 10 → 13 | 10 | 3 | 13 |
| iPhone 11 online | 13 → 15 | 13 | 2 | 15 |
| Xiaomi offline | 15 → 18 | 14 | 3 | 17 |
| iPhone 11 offline | 15 → 16 | 16 | 1 | 17 |

The iPhone retained 15 on screen with 17 on the server. It required changing
the price separator from a point to a comma to save €2.50. The equal-value
write was detected. Subtraction would have inferred zero on iPhone and four
on Xiaomi. Journal replay yielded 10 + 9 − 2 = 17. Reconfirmation failed,
all five control products stayed at ten and the price stayed unchanged.
Both copies, the runner and relays were removed.

The Xiaomi submission briefly exposed 18 before reconciliation restored
14. A second full save during marker restoration can be rejected. Keep this
experiment isolated until buyers cannot act on provisional stock, identities
are verified, pending edits can be reviewed and deliveries have stable IDs.
This does not resolve duplicate order totals or simultaneous metadata edits.

### W01 supply approval portal

The [local portal](../../../functions/test/w53-stock-lab/supply-portal.cjs) uses
the report stylesheet, a loopback server and disposable Auth, Firestore and
Functions emulators under `demo-w53-lab`. The real portal is unchanged.
From `functions/test/w53-stock-lab` with Node 22 and Java 21, run
`bash start.sh portal serve`. Use the printed loopback address and fictitious
admin or reader credentials. Stop with Ctrl+C. History survives reloads
within this session only. For the [browser test](../../../functions/test/w53-stock-lab/verify-portal.cjs)
use `bash start.sh portal verify` with Chrome and playwright-core 1.56.1
available to Node (the trial used a temporary NODE_PATH).

A mapped producer submits units under a stable delivery reference in
`w01Proposals`. Clients cannot update those documents or write catalog stock.
Check producer, product, amount and reference against the delivery slip.
Enter a note, then confirm or dismiss. Cancel leaves the proposal pending.
On conflict, refresh and check history before retrying. An incorrect submission
needs dismissal and a new reference. Avoid reusing a new ID for the same
delivery. The system cannot detect that two different IDs describe one slip.

The transaction checks the operator's private grant, W01 window, product owner,
pending proposal and current reservations. Approval commits one receipt,
the ledger movement, the catalog balance and the decision together. Dismissal
records a decision without moving stock. Each decision preserves the reference,
quantity, actor UID, server timestamp, note and before/after balances. A net
balance change may also reflect a simultaneous order. A reader can inspect
the timeline but cannot decide. Closed windows retain unresolved proposals.

The test used Chrome at 390 × 844 and an independent Firestore catalog listener.
Two deliveries of three units, two ordered units and a discarded delivery of
eight left 14 from an opening ten. Concurrent submissions for one slip yielded
one success and one conflict. The observer saw no unconfirmed supply.
The producer client queued the second proposal with networking disabled.
Synthetic order writes exercised the worker and the approval transaction.

This mode deliberately rejects legacy full saves and direct stock patches.
Rules cannot redirect those writes to the proposal queue. A separate producer
submission flow and a compatible checkout are prerequisites for adoption.
Async order processing may still leave the last committed stock visible
until settlement. A device's own optimistic cache and offline displays were
not tested. This trial does not guarantee a current balance on every device.

### W01 producer submission and legacy checkout

In the isolated [portal](../../../functions/test/w53-stock-lab/supply.html),
run `bash start.sh portal serve` from the stock lab. Use the printed fictitious
farmer credentials. Pick an owned W01 product, check its format, enter the slip
reference and the number of units added. Submit once. The proposal stays
pending until an administrator checks the slip. Producers can see their own
decisions without internal notes, operator IDs or other suppliers' records.

The [server](../../../functions/test/w53-stock-lab/supply-portal.cjs) obtains
the supplier from the authenticated UID and private window mapping. Only the
server may create proposals in this mode. The same producer, product and
trimmed uppercase reference identify one delivery. A replay returns its
status. A different quantity conflicts. Use a new reference after dismissal.
Reusing another reference for the same physical supply is still a manual risk.

The [browser test](../../../functions/test/w53-stock-lab/verify-portal.cjs)
covers role separation, invalid quantities, missing ownership, duplicate
submissions, offline form retention, manual retry after reconnect, concurrent
approvals, history and the closed window. Keep the same tab open during an
outage. There is no durable offline queue. Reloading discards unsent inputs.

For the physical run, a fictitious producer submitted three apple units in
Chrome through the form. A separate admin accepted the slip. The catalog moved
from 10 to 13 only on approval. The basket started at ten. The private legacy
builds used the normal checkout and delete controls with two €2.50 lines.
Offline means disabling Firestore networking in that build before tapping
the control and restoring it after checking the emulator. Each attempt used
one confirmation tap. The phones had separate test buyers.

| Device | Connection at checkout and cancellation | Persisted purchase | Cancellation |
| --- | --- | --- | --- |
| Xiaomi | Online | Two lines, €5 | Both removed, both units returned |
| Xiaomi | Offline then reconnect | Two lines, €5 after reconnect | Both removed on reconnect, both units returned |
| iPhone 11 | Online | Firestore error, only apple, €2.50 | Apple line remained |
| iPhone 11 | Offline then reconnect | Firestore error on reconnect, only apple, €2.50 | Apple line remained after reconnect |

The iOS implementation in ProductsDataSource saves a line then tries to
write product stock before advancing. On cancellation it tries to credit
stock before deleting the line. The portal-mode rules reject both stock
writes. The incomplete basket had no automatic warning after settlement.
The ledger knows only the received quantities. A balanced stock journal
cannot certify checkout completeness.

The first iOS partial order was cleared explicitly in the emulator between
runs. After the second Xiaomi cancellation the remaining iOS line accounted
for 12 apples and ten baskets. Journal replay confirmed one supply receipt.
Removing the second iOS fixture restored 13 and ten. Neither cleanup counts
as a successful iOS cancellation. Both temporary apps, the UI test runner,
port forwarding and disposable emulator data were removed.

Block adoption until a two-line iOS cart either commits completely or
leaves no reservation and cancellation reverses exactly the stored cart.
Retest both platforms including reconnect, failure and rapid retries.

### W01 portal deliveries with legacy stock patches

The isolated `portal-stock` profile combines the authenticated delivery
portal with provisional stock patches. The earlier `portal` profile retains
its block on raw stock updates. Run `bash start.sh portal-stock verify`
from the stock lab with the same Chrome and playwright-core prerequisites.
The demo emulator permits anonymous checkout and an optional pinned
synthetic UID with the demo producer email for the iOS fixture. It requires W01, the matching calendar, an
open window, both supply flags, an enabled stock writer, the product marker
and a matching balance. Keep these permissions off shared environments.

The ledger uses a stable receipt per approved delivery and distinct order
reservations. A catalog patch cannot introduce a supply receipt. The worker
reconciles from current documents, so a delayed debit or duplicate return
can appear in a listener before correction. A final balance check alone
does not establish that the provisional count was safe to sell.

In Chrome and the emulators the opening ten plus two approved deliveries
of three reached 14 with two units reserved. The forced delayed debit
published 12 and reconciliation restored 14. Removing the line returned
stock to 16. The forced duplicate credit published 18 before correction
to 16. The two receipt IDs and six supplied units survived replay. The
closed clock rejected further stock patches. These are deliberately injected
faults, separate from the phone observations.

#### Phone observations

The producer submitted three apples in the browser and the administrator
confirmed them before checkout. On the first iPhone attempt, the previous
demo producer identity persisted across reinstall. Anonymous-only checkout
denied the patch after one saved line. Emulator rule coverage identified
the demo UID and email. With that fixture pinned in the private lab window,
the app cancelled the partial line. Stock returned to 13 and ten before
the two-line retest. Both builds used their legacy checkout controls.

Each cart contained one apple and one basket at €2.50 each. For offline
tests Firestore networking was disabled independently in each lab copy.
Both purchases were submitted before either phone reconnected. The first
attempt to confirm a second supply was blocked by the open carts' empty
headers. In the lab with stock writes enabled, the transaction now keeps
empty drafts flagged while allowing supply approval. Other findings still
block approval. The admin confirmed the same pending slip for two apples.
The catalog moved from 13 to 15 with no submitted lines on the server.

| Settled checkpoint | Xiaomi lines | iPhone lines | Apples | Baskets |
| --- | ---: | ---: | ---: | ---: |
| Xiaomi online purchase | 2 | 0 | 12 | 9 |
| Xiaomi online cancellation | 0 | 0 | 13 | 10 |
| iPhone online purchase after fixture fix | 0 | 2 | 12 | 9 |
| iPhone online cancellation | 0 | 0 | 13 | 10 |
| Second delivery while disconnected | 0 | 0 | 15 | 10 |
| Xiaomi reconnected | 2 | 0 | 14 | 9 |
| iPhone reconnected | 2 | 2 | 13 | 8 |
| Xiaomi cancellation after reconnect | 0 | 2 | 14 | 9 |
| iPhone cancellation after reconnect | 0 | 0 | 15 | 10 |

An independent catalog subscriber observed 14 apples when the ledger still
accounted for 13 during cancellation. After about 1.85 seconds the worker
restored 13 without a movement. As deletions arrived it credited each
reservation once. Replay confirmed two distinct receipts totalling five,
zero lines and no lost supply. iOS left an empty header flagged for review
and showed the cancelled €5 order until relaunch. Reopening displayed 15
and ten in the catalog. Both private apps, runner, relays and ephemeral
emulators were removed. These single-tap trials do not cover rapid retries,
overselling or production identity policy. Do not deploy the lab rules.

### W01 last-unit contention

Run `bash start.sh last-unit verify` in the
[stock lab](../../../functions/test/w53-stock-lab/verify-last-unit.cjs).
The disposable profile has two modes. With `reservationOnly` false it
reproduces split legacy writes. With the guard enabled it permits draft
headers but blocks client line writes, header changes and stock patches
for the whole single-product trial. This is a separate lab profile.
It is not a dynamic switch to enable after a catalog reaches one.

The [reservation helper](../../../functions/test/w53-stock-lab/last-unit.cjs)
takes a trusted synthetic buyer and an existing draft. Within one emulator
transaction it reads the W01 calendar, all live orders and lines, product,
balance and receipts. It computes capacity including the proposed unit,
then creates a deterministic line and journal entry and updates the
balance and catalog together. A replay uses the same order ID.
The helper has no public endpoint. A disconnected device cannot know it
owns an item before the server decides. Legacy clients do not call it.

The two physical legacy copies each opened an independent cart for one
apple at €2.50. The harness launched one checkout action per device in
the same reconciliation window. For the offline case, both Firestore
clients disabled networking before checkout. The server had two empty
headers and no lines before concurrent reconnect. This tests Firestore
connectivity, not a radio outage. Only synthetic carts were cleared between
trials. The comparison used server creation timestamps, not tap timing.

| Split writes allowed | Difference between saved lines | Phone messages | Server |
| --- | ---: | --- | --- |
| Online | 691 ms | Both reported success | 2 units for 1 available |
| Reconnect | 221 ms | Both reported success | 2 units for 1 available |

In both cases the catalog settled visually at zero and the report raised
`shortage:newfarmapple`. The two lines totalled €5. The ledger kept the
previous baseline because the reservation exceeded supply. A nonnegative
catalog and the previous per-product status do not prove availability.

With the guard enabled, the catalog was deliberately raised to two while
the true capacity was still one. The independent listener observed the
temporary surplus for about 1.8 seconds before correction. The two legacy
clients stored zero lines both online and after reconnect. The iPhone
displayed a Firestore error. Xiaomi retained the cart with no visible
explanation. Neither client received a successful reservation.

In a separate server-side run, the harness submitted the two physical
draft IDs concurrently to the helper during another artificial surplus.
The iOS fixture received the unit in this run. The Android fixture received
a sold-out result. Retrying both returned replay and sold-out with the
same single €2.50 line, one reserved unit and zero stock. The unused header
remained pending. No phone presented these server responses. The private
copies, UI runner and USB relays were removed.

Do not use the global lab guard in production. Require an authenticated
atomic checkout for complete carts, UI states for pending, accepted and
sold-out responses, and a single authority for every stock writer.
Test cancellation, mixed carts and retry after a lost response before
reopening. Offline submission must stay pending until the server confirms.

### W01 temporary lease on legacy drafts

Run `bash start.sh lease verify` in the
[stock lab](../../../functions/test/w53-stock-lab/verify-lease.cjs).
Only the disposable demo project uses these rules. The
[lease worker](../../../functions/test/w53-stock-lab/lease.cjs) reads the
current one-unit ledger and holds the apple for the earliest eligible
W01 draft for 90 simulated seconds. Firestore rules check the lease,
header, product, quantity, amount and server clock at receipt.
The lab clock event advances the queue. An existing accepted line takes
priority over expiry. This is a controlled single-product experiment.
Opening a draft does not establish product intent, and an unused draft
can prevent another buyer from checking out. A client-supplied buyer ID
is not authenticated identity. Cancellations are outside this ruleset.

The Xiaomi used the existing isolated binary. The iPhone lab copy stalled
before reaching Firestore. Its private build was recompiled with local
Auth routing and sign-out restricted to the previous synthetic producer.
The original checkout implementation was unchanged. No release was made.
The two legacy shoppers used separate drafts, with one apple at €2.50
in each cart. The simulated clock was held fixed between explicit steps.

| Physical trial | Stored lines | Observed outcome |
| --- | ---: | --- |
| Connected, Xiaomi owns lease | 1 | Xiaomi succeeded. iPhone also displayed success despite an empty order. |
| Both Firestore clients offline | 0 | Both submitted while disconnected. Server stock stayed at one. |
| Reconnect after 90-second handoff | 1 | iPhone acquired the lease and succeeded. Xiaomi retained its cart without an explanation. |
| Xiaomi holder, two quick taps | 2 | Two IDs for the same order, 436 ms apart. Cart showed €2.50, stored lines totalled €5. |

Both single-tap races settled to zero with one debit. The unused header
remained pending. On the double tap, the ledger reserved only one unit
and reported a duplicate. The second line arrived before the asynchronous
worker consumed the lease. A lease does not provide an atomic single use
for random line IDs. No duplicate was silently deleted or treated as a
second delivery. Temporary copies, UI runner, USB forwarding and demo
data were removed after the trials.

Keep rollout blocked. A reservation must be consumed atomically with
the complete order under an idempotent identifier. Neither shopper should
see success before a server-confirmed result. The old checkout cannot
meet both criteria using this lease alone.

### W01 atomic checkout

Only the disposable demo-w53-lab project uses these rules. The
[client patch](../../../functions/test/w53-stock-lab/atomic-clients.patch)
targets two instrumented legacy copies configured for local Firestore.
A synthetic buyer submits one immutable command per W01 draft for
one apple at €2.50. The header exists before checkout. The
[worker](../../../functions/test/w53-stock-lab/atomic.cjs) rechecks
the calendar, draft, ledger and outstanding lines inside the
[transaction](../../../functions/test/w53-stock-lab/last-unit.cjs).
It creates the deterministic line, debit, balance, stock update and
acceptance receipt together. A rejection only records its outcome.
Clients require a matching server receipt before showing success.

Run `bash start.sh atomic verify` from `functions/test/w53-stock-lab`.
The [SDK test](../../../functions/test/w53-stock-lab/verify-atomic.cjs)
submitted twice per buyer online and after reconnect. Each run produced
one accepted receipt, one sold-out receipt, one line and zero units left.
During the outage no command or result reached the server. Replaying the
commands and handler before using the results preserved both receipt
timestamps. The journal showed a debit, the fixture reset and a debit.
The rules rejected forged results, mismatched buyers, quantity two,
direct lines, direct stock edits and submissions after close.

Keep the production gate closed. This prototype trusts fixture identities
and exposes synthetic receipts by ID. It needs real authentication and
ownership checks, recovery after process termination or worker failure,
multi-item checkout, cancellation and handling for rejected empty drafts.
A client update is required for this acknowledgement protocol.

#### Physical checkout on 20 December 2026

The USB retry succeeded. We reused both patched builds. Each run started
with a new draft per device and one unit available. We compared screenshots
with server receipts, deterministic line IDs, recorded amounts and movements.

| Trial | iPhone 11 | Xiaomi | Saved lines | Stock |
| --- | --- | --- | ---: | ---: |
| Connected race | Sold out | Success | 1 | 0 |
| Both Firestore clients offline | Pending | Pending | 0 | 1 |
| iPhone reconnected first | Success | Sold out | 1 | 0 |
| Offline again, repeated taps on both | Pending | Pending | 0 | 1 |
| Concurrent reconnect | Sold out | Success | 1 | 0 |

The second offline run used a quick double tap on Xiaomi and a second
tap while waiting on iPhone. The Android spinner partially obscured
the pending label. No request reached the server while offline.
Six requests produced three accepted and three sold-out results.
Each acceptance shared the creation timestamp of its €2.50 line.
Each accepted order had one debit. The two returns came from resets
between trials. Each rejected header remained pending in the audit.
Both copies, the Xcode runner, USB forwarding and demo data were removed.

### W01 rejected drafts

The isolated [classifier](../../../functions/test/w53-stock-lab/rejected.cjs)
requires a server-created, unchanged sold-out receipt for the exact order,
W01 cycle, buyer, header version and original single-unit command. It
rejects ambiguous headers and checks for linked lines across weeks. Request
time can precede commit time. Exact version comparisons use Firestore
metadata. Receipts lacking the new evidence remain subject to review.

The [lab adapter](../../../functions/test/w53-stock-lab/report.cjs) uses
the simulated W01 clock, synthetic accounts and a read-only transaction.
The shared admin review shows the rejected IDs in a separate disclosure.
No review form, reminder count or stock adjustment is attached to these IDs.
An empty draft without evidence remains waiting until close and then needs
human review. A nonempty legacy order still needs its line count checked.

From functions/test/w53-stock-lab, run `bash start.sh atomic verify` and
`node --test rejected.test.cjs`. Online and reconnect races kept one debit
each. The rejected draft and an unrelated unconfirmed draft were compared
before and after close. The latter remained actionable. The optional
`verify-rejected-ui.cjs` check with local playwright-core and CHROME_BIN
passed in offline Chrome at 390 px, including W01, W02 and open-state filters.
No live source is connected. Validate authenticated receipt ownership and
the real calendar before any rollout.
