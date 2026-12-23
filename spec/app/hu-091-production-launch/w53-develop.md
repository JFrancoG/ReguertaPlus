# W53 · Develop rehearsal and directory diagnosis · 2026-12-15

## Develop directory verified · 2026-12-15

The corrected local builder maps par to even and impar to odd, preserving canonical values for consumers and producers. Reminder eligibility shares the parser locally. This is format normalization only. W53 assignments remain unchanged.

On reguerta-9f27f, a bounded transaction read 49 Develop source users and one existing directory entry. The entry matched exactly. After checking the reviewed snapshot fingerprint, a single create-only transaction added 42 missing entries under develop/plus-collections/memberDirectory. No updates, deletions, source edits, production data access or deployment during this operation.

Independent read-back found 43/43 active projections matching every field, zero missing or extra entries and unchanged user versions. An active-only query checked IDs, allowed keys, manager flags and parity. All 10 W53 participants now have entries. Three even and five odd consumers include two odd common-purchase managers. Both producer groups have one producer each. Develop preview reported zero missing parities. Functions lint, build and 31 focused tests passed.

This verifies a snapshot. No automatic synchronization or reminder deployment is implied. Before the mobile rehearsal check session permissions and fresh reads with ordinary members. Recheck the directory after any source change. The earlier inventory below predates the fix.

## Initial read-only evidence

Project reguerta-9f27f, default Firestore database. No live changes. From functions run npm run build, then node scripts/w53-develop-preview.cjs --read-develop. The [preview](../../../functions/scripts/w53-develop-preview.cjs) reads only Develop and models both datasets in memory. It does not open a client session or change the device clock. [Tests](../../../functions/test/w53-develop-preview.test.cjs) and member-directory tests passed (4/4), as did Functions lint and build.

| Environment | Legacy users | Plus users | Active Plus | Active directory / expected | Affected present / expected |
| --- | ---: | ---: | ---: | ---: | ---: |
| Develop | 46 | 49 | 43 | 1 / 43 | 0 / 10 |
| Production | 37 | 34 | 33 | 0 / 33 | 0 / 9 |

The nine active production keys also occur in Develop. Develop has one extra odd consumer. Never reuse the production cohort guard or the production-shaped emulator fixture against Develop. Two affected consumers manage common purchases in both datasets.

Firebase Functions inventory lists 30 functions without onMemberDirectorySourceWritten. In [source](../../../functions/src/index.ts), onUserWrite is an HTTP timestamp handler. The absent Firestore trigger would maintain the directory on user changes. Existing users also need initial projection. No evidence establishes whether a previous population was ever run or subsequently removed. All 43 and 33 active records pass the [builder](../../../functions/src/member-directory.ts), but it discards Spanish parity on all 8 and 7 active biweekly consumers respectively. The [existing backfill](../../../functions/scripts/backfill-member-directory.cjs) can set and delete documents. Do not run its apply mode as a diagnostic.

## Mobile entry conditions

1. Initial population and parity checks passed. Verify ongoing synchronization separately. Do not assume a shared trigger deployment is Develop-only.
2. Before any authorized live rehearsal, isolate test accounts and effects, verify the actual Rules and write controls, silence external dispatch for the test path and avoid modifying real profiles with shared production identities. If isolation is unavailable, exercise equivalent synthetic accounts against an emulator. Save a private baseline for both stores and derived projections, including document versions. Abort on drift.
3. For each of legacy iOS, legacy Android, Plus iOS and Plus Android, prove the session selects Develop, using collections for legacy and plus-collections for Plus. Use ordinary member sessions, one of each parity, both producers, a common-purchase manager and a weekly control. An admin alone masks absent projections. Test cold launch and an already-open session. Verify actual business time before every observation. Legacy iOS uses Date() directly, legacy Android uses its own week provider. The Plus [test clock](../../../docs-es/requirements/maquina-del-tiempo-develop.md) does not change legacy clocks or backend schedules. Use isolated clock fixtures where needed.
4. Use the actual purchase window for catalog and checkout. Verify 31 Dec and 1 Jan stay W53 and the 3/4 Jan boundary changes the key once. Record order week and delivery date separately. Retain W53 preparation access. Do not submit a real order or issue real reminders.

| Purchase week | Group in 2026 terms | Develop biweekly consumers | Producer |
| --- | --- | ---: | --- |
| W52 | even | 3 | original even |
| W53 | odd | 5 | original odd |
| W01 | even | 3 | original even |
| W02 | odd | 5 | original odd |
| W03 | even | 3 | original even |

The in-memory rehearsal checks exact recurring member and producer identities. After W53 purchase closure simulate one inversion only. Legacy swaps par and impar. Plus produces odd from original par and even from original impar. Maintain manager roles. The future isolated swap scope is 20 source documents plus derived projections. Verify directory reload, eligible producer, mandatory basket, reminder recipients and retained W53 data on all clients. Reject repeat execution, restore both trees and projections and compare to baseline. Capture build, role, time and result without personal identifiers. The full swap rehearsal on both app generations remains pending.

## Retirement review

Four legacy-only production parent documents contain only lastDeviceId and each has an Android device child. The legacy Android snapshot path merges into a parent by a key that may hold an Auth UID before the internal member ID is resolved. One UID link is verified, two more have device-only clues, one is unresolved. Do not interpret them as resignations. Do not store their identifiers here.

All 254 production Plus products reference active producers. 40 are archived (one still marked available), 97 are unarchived and available and 117 are unarchived and unavailable. Unavailability alone is insufficient for retirement. Review the inconsistent flag and the already inactive Plus-only account without removing historical references.

Switching clients does not retire the separate legacy tree. Inventory remaining writers and readers, reconcile orders, lines, devices and dependencies, fence old writes, verify recovery and keep the rollback window. Any later deletion requires a scoped decision including subcollections, historical references and retained backups. Prefer reversible deactivation or archiving for approved departures.

## Physical pre-swap check · 15 December 2026

Mobile revision 9d74b0a8, Develop. Temporary Debug diagnostics on iPhone 11 entered the real order route through its dashboard action with an authenticated weekly member, no impersonation and no admin rights. The directory returned 43 members. The app clock simulated Saturdays at noon in Madrid. Counts matched a separate read of the Develop product and directory collections.

| Purchase date | ISO week | Products | Distinct vendor IDs | Single basket at EUR 12 | Biweekly commitments due |
| --- | --- | ---: | ---: | --- | ---: |
| 19 Dec | 2026-W51 | 101 | 9 | El Laurel de Cantillo | 5/8 |
| 26 Dec | 2026-W52 | 135 | 9 | Huerto Tito Fernando | 3/8 |
| 2 Jan | 2026-W53 | 101 | 9 | El Laurel de Cantillo | 5/8 |

The device captured the full catalog at W51 and the filtered basket screen at W52 and W53. A direct in-memory call to checkout validation reported a missing basket for an empty selection and for one basket without a recognized option. Both pickup choices cleared the basket requirement. The eight biweekly profiles were evaluated locally from the directory, without signing in as them. No order was submitted. This does not test the final checkout UI or push delivery.

### Xiaomi retest · 15 December 2026

The initial administrator runs were excluded. After the maintainer signed in, Develop device registrations matched the same weekly member as iOS. Each Xiaomi run at revision 9d74b0a8 confirmed Develop, MEMBER only, identical authenticated and selected member, and 43 profiles. A temporary Debug probe used the ordinary order entry and freshness path, an in-memory clock and the Ecocesta search. The catalog was open each Saturday, including 2 January under 2026-W53. Screenshots confirmed one correct producer and basket at EUR 12. Counts matched every row above, including the eight local biweekly validations and both pickup choices. No live checkout, rotation or production operation was performed.

The original Develop APK was restored and its installed SHA-256 matched the saved original. Home returned to 15 December. Both mobile source trees are clean. This evidence covers the pre-swap state only. For W01, verify both the new group and the refreshed directory after the separately approved Develop swap.

## Develop swap and restoration · 15 December 2026

A private, sealed field backup covered the eight biweekly consumers and two parity producers across develop/collections/users, develop/plus-collections/users and develop/plus-collections/memberDirectory in reguerta-9f27f. A transaction verified the baseline and changed one field in each of 30 documents. A separate read matched the predicted result. Directory changes were explicit. This exercise did not depend on an automatic projection trigger.

| Stage | Simulated purchase date in Madrid | Producer | Products | Biweekly commitments due |
| --- | --- | --- | ---: | ---: |
| Baseline | 9 Jan 2027 · W01 | El Laurel de Cantillo | 101 | 5/8 |
| Swapped | 9 Jan 2027 · W01 | Huerto Tito Fernando | 135 | 3/8 |
| Swapped | 16 Jan 2027 · W02 | El Laurel de Cantillo | 101 | 5/8 |
| Restored | 9 Jan 2027 · W01 | El Laurel de Cantillo | 101 | 5/8 |

Both physical Regüerta+ clients at revision 9d74b0a8 agreed at every stage, using the same weekly non-admin session, 43 profiles, nine vendors and one basket at EUR 12. The search displayed the expected producer. The checkout validator required the basket and a valid option for the weekly member. Both pickup choices satisfied it. The eight biweekly checks used the actual directory in memory. No order was submitted.

The inverse transaction restored all 30 original values including the Spanish source encodings. Independent read-back of the selected fields across 46 legacy users, 49 Plus users and 43 directory entries matched the initial digest, including after both devices returned to their original Develop builds. Firestore write timestamps advance. The backup covers assignments only. No production access, deployment or notifications were part of the rehearsal. The legacy clients, open-session cache refresh and actual reminder delivery remain separate checks.

## Legacy open sessions

On 15 December 2026, isolated Debug copies of legacy iOS 7a34446 (iPhone 11) and Android 78525f2 (Xiaomi) used the same authenticated weekly non-admin member. The member existed only in Plus. A temporary Develop legacy profile enabled access. Test instrumentation simulated the Madrid purchase dates 9 and 16 January 2027, read the catalog state and ran the empty-cart validator. Automatic order creation and device reporting were disabled. No order was submitted.

| Catalog state | iPhone 11 | Xiaomi |
| --- | --- | --- |
| Original W01 / W02 | Laurel / Tito | Laurel / Tito |
| W01 left open across swap, including a second reading | Laurel (stale) | Laurel (stale) |
| W01 after reloading products | Laurel (stale) | Tito |
| W02 after reloading products | Tito (stale) | Laurel |
| W01 / W02 after reloading members and products on iOS and products on Android | Tito / Laurel | Tito / Laurel |
| W01 left open across rollback | Tito (stale) | Tito (stale) |
| W01 after reloading products after rollback | Tito (stale) | Laurel |
| W01 / W02 after restarting both processes with existing sign-in after rollback | Laurel / Tito | Laurel / Tito |

Laurel means 11 El Laurel de Cantillo products among 90. Tito means 25 Huerto Tito Fernando products among 104. In every reading the other alternating producer was absent and the weekly commitment blocked an empty cart. The probes invoked the native reload methods directly. The iOS product filter reused producer IDs from the earlier member load. Process IDs stayed unchanged during both transitions. The short observation window cannot establish eventual refresh or biweekly account behavior.

The inverse transaction restored 30 assignments. After removing the temporary profile, the selected-field digest matched the pre-test backup across 46 legacy users, 49 Plus users and 43 directory entries. Both isolated installs were removed. Production was untouched.

## Biweekly sessions

On 16 December 2026 the same authenticated Develop test account ran first as an even consumer, then as an odd consumer in the isolated legacy Debug builds. The Plus account remained weekly. Each pass used a temporary non-admin legacy profile with no tropical commitments. The iPhone 11 and Xiaomi retained their respective processes throughout both swaps and rollbacks. The simulated Madrid dates were 2, 9 and 16 January 2027.

| Original group | W53 before swap | W01 immediately after swap, iOS / Android | W01 after refresh | W02 after refresh |
| --- | --- | --- | --- | --- |
| Even | Optional | Optional (wrong) / Required | Required | Optional |
| Odd | Required | Required (wrong) / Optional | Optional | Required |

Required means the native validator rejected a cart without either option. The basket alone and waiver alone each passed. Both together always failed. No order was submitted. These readings exercised the client validators directly. They do not prove final order acceptance or rejection by the server.

Both open catalogs initially showed El Laurel instead of Tito Fernando in W01. Android re-read the member during validation and corrected the catalog on product reload. iOS retained both the stale commitment and producer after product reload, including the opposite error in W02. Explicitly reloading members and products corrected both. The reverse transition reproduced the stale iOS state. Restarting both processes after the second rollback restored correct W01 and W02 behavior without signing in again.

Each inverse transaction restored 31 values including the temporary profile. Removing it after each pass returned the selected fields to the original sealed digest across 46 legacy users, 49 Plus users and 43 directory entries. Both test installs were removed. Production was untouched.

Before opening W01, verify a stale cart through normal checkout. Require current membership and producer availability before submission and recheck when reconnecting. Preserve the cart for review on a mismatch. A restart notice can help existing clients, but cannot demonstrate enforcement.

## Firebase-only safeguards

16 December 2026. **Keep the stale-checkout blocker open.** Firestore can deny an old session. It cannot reload the iOS profile or make the legacy order atomic. The repository points both namespaces at one rules release. Only the test harness transforms the candidate rules in memory. No live rules, application, authentication session or document was changed.

### Evidence

- Legacy iOS at 7a34446 writes a line and then updates product stock in a separate transaction in ProductsDataSource. Android at 78525f2 adds each line separately in OrderLinesServiceImpl. NewOrderViewModel restores stock before deleting lines on cancellation. Neither client supplies a final atomic cart containing all choices. A valid first line looks the same whether a basket will follow or the customer stops there.
- The [candidate](../../../functions/test/w53-legacy-gate.cjs) replaces the broad legacy write grant in memory. Under the Develop control it restricts legacy orders, orderLines and products. Reads continue. Closed mode denies even fresh writes. Reopening requires auth_time strictly later than the cutoff in epoch seconds. The control is outside client-writable collections. Removing it allows old sessions again, including pending writes. The experiment is deliberately broad and also affects producers and cancellations.
- [Firebase inline tests](../../../functions/test/w53-legacy-gate.inline.test.cjs) passed four synthetic Develop creation requests per rules variant using [projects.test](https://firebase.google.com/docs/reference/rules/rest/v1/projects/test). The legacy phase1 and strict candidates rejected older and equal timestamps, accepted a later login, and denied it during the freeze. These simulations used mock control documents and claims.
- The [loopback emulator](../../../functions/test/w53-legacy-gate.emulator.test.cjs) passed both suites including offline reconnect. An old login with a newer token issuance time stayed blocked. A cart interrupted between lines retained the first line and stock adjustment. A fresh login still permitted a line without proof of a basket. Neither a real mobile permission-error flow nor a deployed cutover was tested.
- [Read-only Develop replay](../../../functions/scripts/w53-legacy-review.cjs) used only legacy projections and original 2026 groups. All 51 W01/W02 headers lacked year and isoYear. W53 had no sample. W01 had 19 headers, 47 lines and five empty headers. Fourteen populated orders would conflict with the simulated producer rotation. W02 had 32 headers, 121 lines, six empty headers, six unresolved and three potential missing choices. These are counterfactual results on historical data. Do not repair orders from this report. For a live review, capture a baseline and isolate new and changed lines in the actual purchase window before assessing completed orders.

### Operational decision

Do not revoke project-wide tokens or use a forced version update as a refresh mechanism. A restart can reload the profile while preserving the original authentication time. The experimental login requirement would need explicit sign-out and sign-in. A denial may leave a partially saved cart and no useful recovery prompt. A [Firestore trigger](https://firebase.google.com/docs/functions/firestore-events) can flag anomalies after writes. It cannot reject an earlier commit. Prefer a read-only reconciliation after writes settle, with human review before preparation and no automatic correction or penalty.

Before considering a temporary freeze, test both mobile clients against an isolated backend with a genuinely stale cart, interrupted save and cancellation, offline reconnect, explicit login, retry and stock reconciliation. Do not reopen on a successful rules simulation alone. The acceptance criterion remains a verified refresh or a safe rejection before any partial order or stock change. For complete enforcement use a single validated checkout operation with the delivery cycle and final cart.

### Reproduce from functions

```sh
node --test test/w53-legacy-review.test.cjs
./node_modules/.bin/firebase emulators:exec --config ../firebase.strict.json --project demo-reguerta-w53 --only firestore 'node --test test/w53-legacy-gate.emulator.test.cjs'
W53_INLINE_TEST=1 node --test test/w53-legacy-gate.inline.test.cjs
node scripts/w53-legacy-review.cjs --read-develop
```

The last two commands require authorized cloud access. The inline simulation supplies its own source and mocked data. Only the last command reads Develop orders.

## Scheduled Develop audit

On 16 December 2026 the separately approved [function](../../../functions/w53-develop/index.cjs) and its Cloud Scheduler job were deployed to reguerta-9f27f in europe-west1 using [an isolated codebase](../../../firebase.w53-develop.json). Only auditW53LegacyDevelop was created. It does not send notifications, correct records, alter penalties or block checkout. No production reads or writes are part of this job.

The Madrid schedule runs hourly at minute 15 from 4 through 18 January inclusive. W01 covers 4–10 January 2027, W02 covers 11–17 January, and 18 January provides an extra day for late changes. The first regular invocation is 4 January at 00:15 CET. The handler stops reading on 19 January 2027 at midnight CET. The cron expression recurs annually. Retire the job and function after reviewing the final run to avoid idle invocations next year.

### Interpretation

- One read-only transaction projects fields from develop/collections users, products, orders and orderLines. The original version selected numeric weeks 1 and 2. The [close comparison](#w53-close-comparison) also selects week 53. The [auditor](../../../functions/w53-develop/audit.cjs) checks the digest of the ten rotating Develop assignments in either original or fully exchanged state. Drift or more than 2,000 documents per query stops the audit. Review the cohort before changing this anchor.
- Eligibility follows the original 2026 even group in W01 and odd group in W02. Weekly members always owe a choice. Optional waivers are counted separately. Neither an optional waiver nor an unavailable current stock level proves an error. Wrong producer checks use the product owner, including the basket and waiver products.
- Only headers and lines created in the corresponding Madrid week are assessed as one order. Existing older records remain historical. Mixed years, a reused old header with new lines, records created outside the expected window, orphan lines, empty headers and unresolved relationships require inspection. Creation time is a proxy for an absent ISO year. Reassess if purchases can be placed in advance. The ten-minute delay uses the latest surviving document update time and cannot prove that checkout finished.
- In Cloud Logging select resource.type="cloud_run_revision" and resource.labels.service_name="auditw53legacydevelop". Read the latest W53 Develop audit summary and W53 Develop review warnings together. The same issue can recur on multiple runs. Count distinct references per week. References are the first 20 lowercase hexadecimal characters of SHA-256 over W53/ followed by numeric week, a slash and the order document ID. No member details or raw document IDs are logged.
- Inspect missingChoice, bothChoices, reviewMultipleWaivers and wrongProducer against the saved cart. Verify ambiguousCycle, orphanLines, emptyHeader, unknownConsumer and unresolvedLine before drawing conclusions. A pending order needs another run. A failed or absent run is not evidence that orders are valid.

### Validation

The manual Cloud Scheduler invocation on 16 December at 01:02 CET returned HTTP 200. Its summary excluded 19 W01 and 32 W02 historical headers. No eligible 2027 orders existed. The before/after digest of document keys, creation times and update times matched for 51 headers and 168 lines. All five [tests](../../../functions/w53-develop/audit.test.cjs) passed on Node 22. Synthetic carts in memory with the real Develop catalog exercised both rotations. No test order was created in Firestore.

Run from functions after installing the isolated dependencies with Node 22.

```sh
npm ci --prefix w53-develop
W53_READ_DEVELOP=1 node --test w53-develop/audit.test.cjs
node scripts/w53-audit-develop.cjs --read-develop
```

The two live checks only read Develop. The earlier historical replay is a separate counterfactual tool and must not be used to count 2027 incidents.

## Administrator report

16 December 2026. The [local generator](../../../functions/scripts/w53-report/generate.cjs) creates private, self-contained Spanish HTML snapshots. It uses the same decision logic and case references as the scheduled audit. The deployed function and scheduler remain unchanged. No remote report, distribution, new access rule, write-back or notification is enabled.

From functions, with the audit dependencies installed and authorized Develop read access, create a new private directory for each review outside the checkout.

```sh
umask 077
out="$(mktemp -d "$HOME/Projects/Reguerta-artifacts/w53-report.XXXXXX")"
node scripts/w53-report/generate.cjs --read-develop "$out"
node scripts/w53-report/generate.cjs --example "$out"
W53_READ_DEVELOP=1 node --test w53-develop/audit.test.cjs test/w53-report.test.cjs
```

Open Develop-W53-W01-W02.html locally. Select the week and check each flagged order before preparing baskets. Distinguish optional waivers and valid waivers from conflicts. Re-run after the ten-minute quiet period for pending writes. The weekly totals remain complete when filtering. Review checkmarks last only for the open page. Print the selection to PDF to retain them. Restrict access to administrators because a populated report may contain names, order IDs and product details. No sign-in is enforced by a downloaded file.

The real snapshot had 19 and 32 excluded historical headers and no eligible January orders. Ensayo-W01-W02.html uses invented labels and in-memory orders over the Develop catalog. Ten settled orders and one pending order produced four flagged cases, three informational waivers and one pending case in the detail view. Verify a populated real report against the first eligible orders before relying on member identification. Both HTML files passed offline Chrome filter, checkbox, narrow viewport and A4 printing checks. All eight tests passed, including unchanged projected documents and timestamps on read-back. Functions lint and build passed.

## Private Develop portal

[Open the administrator report](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app) · 16 December 2026. The separately approved HTTPS function w53ReportDevelop was deployed to europe-west1 on the w53-develop codebase. No scheduler, rules, mobile clients, orders or production resources were updated. The existing hourly audit is independent. This view runs a fresh read-only report on sign-in and on every explicit refresh. It neither publishes a scheduled file nor sends notifications.

Sign in with a verified Develop administrator email and password. The browser sends the credentials directly to Firebase Authentication. Only a short-lived ID token goes to the function. The login page is public. The report is returned only after checking revocation, sign-in age and provider, the current verified Auth user, reciprocal Develop authLinks and users membership, active status, roles and the approved grant. An inactive account or removed role loses access on the next request. Already rendered content remains until exit, navigation or the 15-minute timeout. A printout or PDF remains sensitive after sign-out. Local review marks disappear on refresh or exit.

The function uses W53_BROWSER_KEY for the public browser configuration and W53_ADMIN_GRANTS for comma-separated SHA-256 digests of JSON arrays containing the verified UID, member ID and normalized email. The seven verified accounts were pinned independently of the writable client collections. A new administrator or changed identity needs a separately reviewed grant. Keep both deployment inputs outside Git. Missing configuration fails closed. Never refresh the allowlist automatically from a client-writable document. Deploy only the HTTPS function with the isolated firebase.w53-develop.json config and the functions:w53-develop:w53ReportDevelop filter. Include the portal in the post-rehearsal retirement review.

Validation included 25 tests, Functions lint and build, the Auth emulator with a synthetic password sign-in and subsequent account disablement, and an isolated browser exercise with mock authentication, filters, refresh, sign-out and revoked access. Cloud verification included a public GET, no-store headers, the browser configuration and HTTP 401 for missing and invalid credentials. A local read-only verification matched all seven authorized Develop identities. A successful cloud sign-in with a real administrator was not part of the automated check. The initial data still has 51 historical headers and no eligible January orders.

### Live administrator check

On 16 December 2026 a real Develop administrator signed in to the deployed portal. The report generated at 13:00 Madrid time showed the original even group plus weekly members for W01 and the original odd group plus weekly members for W02. The week and reason filters isolated W01 incidents, W02 waivers and W02 out-of-turn producers. Refresh at 13:01 returned both weeks and all reasons without a second sign-in. The report excluded 19 and 32 historical headers respectively. Neither week had eligible January orders.

In a separate offline exercise with the Develop catalog and fictional orders, W01 flagged a missing choice and a simultaneous basket and waiver. W02 flagged an out-of-turn producer and repeated waivers. Three informational cases and one pending case stayed separate. Checking a case per week retained both marks across filters, and reloading cleared them. The 25 automated checks passed. No synthetic order was inserted. Verification with actual eligible January orders remains pending.

## Administrator rehearsal mode

The portal adds a mode selector at login. The normal route defaults to live Develop orders. The query parameter `?mode=demo` preselects the rehearsal without granting access. After login use **Abrir ensayo**, **Actualizar informe** or **Volver a pedidos reales**. Refresh keeps the selected mode. Changing modes clears checkmarks and filters. A printed rehearsal carries an explicit training label and uses fictional names. Never base a delivery decision on that copy.

Every request checks the same administrator grant and current Develop role before selecting a report. The rehearsal builds the catalog, orders, vendors and consumers in memory using a fixed clock. It makes no order, product or legacy user queries. Only the authentication and administrator checks use live services. Repeated refreshes deliberately keep the pending example pending. There is no write path or persistent review state.

Expected results include two W01 incidents (missing choice and both choices), two W02 incidents (out-of-turn waiver vendor and multiple waivers), three informational waivers and one pending W02 example. The local browser exercise checked preselection, refresh, switching in both directions, narrow layout, sign-out and a two-page A4 print. The Auth emulator accepted a synthetic verified administrator and rejected the same account after disablement. All 28 tests passed with the read-only Develop checks, as did Functions lint and build.

On 16 December 2026 at 12:08 UTC only `w53ReportDevelop` was updated. The [Develop rehearsal link](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=demo) preselected fictional orders. Both modes returned a no-store sign-in page and rejected anonymous report requests with HTTP 401. An unknown mode returned HTTP 400. The scheduled audit's update time was unchanged.

### Authenticated rehearsal

On 16 December 2026 a signed-in Develop administrator opened the deployed rehearsal. W01 (2026 even group plus weekly members) flagged PRUEBA-03 for a missing choice and PRUEBA-04 for both choices. W02 (2026 odd group plus weekly members) flagged PRUEBA-08 for an out-of-turn producer and PRUEBA-09 for two waivers. The producer filter isolated PRUEBA-08. Six cases included waivers. Three were informational (02, 07 and optional 10). Only 11 was pending.

Marks on 03 and 08 survived filtering with one of two incidents checked per week. Refresh kept the administrator in rehearsal, preserved the pending example and reset the count from 2/8 to 0/8. This check stayed in demo mode throughout.

## Legacy checkout across W53

On 16 December 2026 the iPhone 11 and Xiaomi ran instrumented legacy Debug copies against Develop. The test clock moved from 2 to 9 January 2027 with the same signed-in process and open cart on each device within each round. The temporary member was originally even. Both carts held one ordinary unit from the outgoing producer, without a basket or waiver. The test swapped 10 legacy assignments plus the temporary member. The checkout dialog on iOS and PushOrder on Android used their existing validation and save paths. The offline round disabled Firestore networking only, then reconnected Android before iOS.

The deployed legacy rules exclude Develop client writes. Android failed to create the order with PERMISSION_DENIED. iOS reported a local header with no corresponding server document. A separate empty W53 header was seeded for each round for the same member, shared by both phones. No rules changed.

| Device | Online | Offline and reconnect |
| --- | --- | --- |
| iPhone 11 | Local validation passed without the required choice. Save returned an error. | Local validation passed again. Save reported an error by reconnect. |
| Xiaomi | MISSING_COMMIT prevented submission. | Submission waited. Firestore denied the orderLines write on reconnect. No missing-commit or success popup appeared in the observed state. |

Both carts retained a W53 line while the clock showed W01. These observations establish stale state and an attempted write. They cannot establish production acceptance, stock behavior with writable rules, or safety of a retry. The client write restriction is independent of parity.

After each round both clients drained pending writes, the 11 assignments were reversed, the test processes stopped and the seeded header was removed. Neither round persisted a line or changed stock. After removing the temporary profile and both isolated installs, repeated read-back matched the sealed baseline (digest prefix `db7883a2e8e2`), covering 46 legacy parity projections, 206 product projections, the test account's orders and lines and sync timestamps. No production or Plus writes.

Keep reopening blocked until an isolated writable test proves that stale carts are refreshed for review or rejected before any write, including reconnect, retry and stock reconciliation. Check both cohorts through normal navigation.

## Writable W53 lab

16 December 2026. A separate local Firestore emulator (demo-w53-lab) accepted legacy checkout writes. No shared rule was published. No production service, shared data, Firebase sign-in or remote timestamp handler was needed. Debug copies used synthetic non-admin member sessions, two alternating growers, an isolated clock and native checkout logic. iOS sync timestamps were directed to the emulator. Each run started from ten units per product with no orders. The phone created its own W53 header. The cart held one unit at €2.50 from the outgoing odd grower and no basket or waiver. The original even buyer became odd before W01. The test switched week from 2 to 9 January with the process and cart open. Offline means Firestore networking was disabled before the swap and re-enabled after submission. Device connectivity to other services was not part of this test.

| Target | Network | Checkout and persisted data | Outgoing stock |
| --- | --- | --- | --- |
| iPhone 11 | Online | Validation passed. One line on the original W53 header. | 10 → 9 |
| iPhone 11 | Reconnected | No line while offline. After reconnect, one W53 line and no reported error. | 10 → 9 |
| Android API 35 virtual device | Online | MISSING_COMMIT. Only the empty W53 header remained. | 10 → 10 |
| Android API 35 virtual device | Reconnected | Pending offline, then ORDER_ADDED. One W53 line persisted. | 10 → 10 |
| Xiaomi 21081111RG | Online | MISSING_COMMIT prevented submission. The W53 header stayed empty. | 10 → 10 |
| Xiaomi 21081111RG | Reconnected | ORDER_ADDED. One €2.50 W53 line persisted without a basket or waiver. | 10 → 10 |

On 17 December 2026 the physical Xiaomi reproduced both Android results over USB. The installed APK hash matched the virtual run. Each round kept the same process across the swap. Before reconnect the server held only the empty W53 header. After reconnect the line referenced that header and the outgoing producer. Two reads agreed after pending writes drained. The isolated data was reset between runs and cleared afterward. The test APK, USB forwarding and emulator were removed or stopped.

Read-back checked header, buyer, product, quantity, week, price and all six stock counts. No W01 order was created. Android's legacy add-line implementation writes each line separately. No stock adjustment was observed for the successful Android submission in this lab. The emulator ran no backend triggers. This does not establish how production reconciles stock. The Android virtual device used the same APK intended for Xiaomi (SHA-256 prefix `4ebf253d268dcd04`).

**Decision:** keep the stale-cart blocker open. A late line assigned to W53 was invisible to the original two-week audit. Record an immutable W53 close baseline and compare later changes to headers, lines and stock, including empty headers that receive their first line. Distinguish such changes from genuine W01 orders. Do not shift orders automatically.

## W53 close comparison

17 December 2026. The [scheduled audit](../../../functions/w53-develop/index.cjs) now reads numeric weeks 53, 1 and 2. Its [comparison](../../../functions/w53-develop/close.cjs) uses the **Develop rehearsal cutoff of 4 January 2027 at 00:00 Madrid** (3 January 23:00 UTC). Confirm the business deadline separately. W53 uses the 2026 odd cohort, W01 the original even cohort and W02 the original odd cohort. The private HTTPS portal still covers W01/W02 only.

### Capture and recovery

- The scheduled job still runs hourly at minute 15, 4–18 January Madrid. On 4 January at 00:15 it requests a Firestore snapshot at the cutoff. Thus even a write at 00:01 is compared with the state at midnight. The job creates only `develop/w53Audit2026`, once, with pseudonymous references, versions, quantities, stock and a SHA-256 integrity check. No email, name or raw document ID is copied. The job never replaces the reference. The CLI has no create path enabled.
- Check **the first run before 01:00 Madrid**. If it failed before capture, inspect the error and rerun the same job within the first hour. [Firestore historical reads](https://firebase.google.com/docs/firestore/reference/rest/v1/projects.databases.documents/runQuery) support the preceding hour without extended retention. If the reference is absent beyond this window, damaged, oversized or inconsistent, stop the review and escalate. Never substitute a later inventory. The digest detects inadvertent corruption, not privileged tampering.
- Before the cutoff, manual runs compare the preceding 15 minutes using two read-only snapshots and label the result `preview: true`. They cannot establish a real W53 close. Run `node scripts/w53-audit-develop.cjs --read-develop` from functions. After the cutoff use the stored reference. Retire the schedule after the final review and decide separately when to remove the reference.

### Reading private logs

Read the summary and all review batches together under Cloud Run service `auditw53legacydevelop`. Treat a failed or absent invocation as incomplete. Summary counts cover different scopes and must not be added together.

- `findings` groups ordinary checks by week and order reference, including missing or conflicting basket choices and off-turn producers. Ambiguous years, mixed cycles and unresolved relationships require review. The previous ten-minute delay still applies.
- `changes` lists W53 header and line creations, updates, removals from the selected scope and moves between tracked orders. Cross-check the order and line references. A new line on a previously empty header counts even if the header timestamp did not change. `wrongProducerAtWrite` compares the product owner against the cohort for the actual late write window. This is separate from checking the week on the order. Treat updates outside W01/W02 as uncertain.
- `stock` compares the closing stock to current stock for each product. Expected stock equals closing units minus the net change in ordered units across all three weeks. Decreases and cancellations return units. Transfers debit and credit the respective products. A positive difference means more stock than expected. Review recent movements again after ten minutes, verify unresolved quantities and products, and compare replenishments, manual edits and other weeks before concluding why a difference exists. The first ten related order references are included per product.

This compares snapshots. It cannot reconstruct transient writes that disappear between observations, distinguish all moves outside the three-week scope from deletion, or identify offsetting stock movements. No automatic corrections or penalties. Checkout safety remains blocked independently.

### Deployment and evidence

Only `auditW53LegacyDevelop` was updated in europe-west1 at 17:01 UTC on 17 December. The existing Scheduler invocation at 17:02 UTC logged a preview with zero changes, zero stock reviews and 0/19/32 historical headers for W53/W01/W02. No current January orders were available. The before/after hashes of keys and document versions matched for 46 users, 206 products including stock, 51 headers and 168 lines. The reference was absent before and after. The HTTPS portal's revision was unchanged.

All 36 focused tests passed on Node 22, including real read-only Develop transactions, simulated concurrent capture and integrity checks. Functions lint, build and deployment dry run passed. Replaying the four physical lab snapshots with simulated timestamps detected a new W53 line and an off-turn producer for each successful stale checkout. Only Xiaomi reconnect had a positive difference of one unit. The Xiaomi online rejection had neither a new line nor a stock difference. This replay used local files. The first automatic reference creation remains to be verified on 4 January.

## Three-week administrator review

[Live Develop](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/) · [Fictional rehearsal](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=demo). Both require the current administrator checks. The local generator now produces Develop-W53-W01-W02.html or Ensayo-W53-W01-W02.html.

1. Review the original 2026 cohorts in order, W53 odd, W01 even, W02 odd, plus weekly members. Resolve basket choices, waivers, recent saves and vendor alerts. Filtering leaves weekly totals unchanged.
2. Select Cambios tras el cierre. Match header and line events by order reference. A late write can be outside the producer's turn even when the original W53 line was valid. A removed record may have only a reference. These are events separate from the weekly case totals.
3. Select Existencias. This restores all weeks because the expected balance includes movements across all three. Check the signed difference, related references, replenishments and manual adjustments. An unknown balance needs investigation. Recheck recent saves after ten minutes.
4. Refresh before distribution. The portal reads the saved reference and current documents in one read-only transaction. Before 4 January 2027 at midnight Madrid the comparison is pending. Until the scheduled capture succeeds, or if integrity validation fails, treat the comparison as incomplete. The portal never creates the reference. Confirm the first capture after the 00:15 run and reconcile against the scheduled audit.

The synthetic order PRUEBA-53 was edited in W01. Its header and line share a reference. The producer is out of turn at write time. The balance starts at 20 with two net units ordered, 18 expected and 19 observed. The difference is +1. The 11 review cards include eight weekly cases, two changes and one product.

On 17 December 2026 at 17:09 UTC only w53ReportDevelop was updated. The scheduled audit retained its 17:01 UTC revision. The deployed login showed the three weeks. Both modes rejected anonymous POST requests with 401 and the login had no-store caching. The 38 focused Node 22 tests, lint, build, dry run and isolated Auth emulator checks passed. Chrome with simulated authentication verified mobile layout, filtering, refresh, switching modes, logout and four-page print output. Real Develop read-back excluded 0/19/32 historical headers, with no eligible orders yet. Versions matched before and after for 46 users, 206 products including stock, 51 orders and 168 lines. No closing reference existed at either check.

### Authenticated three-week rehearsal

On 17 December 2026 the deployed fictional report was tested in Chrome with a signed-in Develop administrator. Seven flagged cards comprised four weekly incidents, two changes to PRUEBA-53 and one stock difference. Three informational waivers and one pending save completed the 11 cards. The W53 header and line shared the order reference. The line saved in W01 and PRUEBA-08 in W02 both appeared under off-turn producers. W01 showed a missing choice and a conflicting choice. W02 showed multiple waivers and separated the optional waiver. Stock filtering showed 18 expected versus 19 observed for the linked product. One review mark survived filtering. Updating the report restored both default filters and cleared the mark to 0/11. The session stayed in rehearsal. Verification against the first scheduled January capture remains open.

## Isolated legacy write freeze

17 December 2026. Reused the [writable lab](#writable-w53-lab) binaries over USB on the iPhone 11 and Xiaomi. In the local demo-w53-lab rules, require an open private develop/w53Gate before creating orders or lines or updating product stock. Other order and product mutations were already denied by the lab. Read access stayed available. Close the switch before swapping cohorts. The physical clients use synthetic identities, so login timestamps were tested separately. The offline runs disabled Firestore networking before the swap, submitted while disconnected and drained pending writes after reconnect. The app process stayed open across each swap.

| Device | Online | Reconnected |
| --- | --- | --- |
| iPhone 11 | Local validation passed, then a write error | No error while pending, then a write error |
| Xiaomi | MISSING_COMMIT prevented submission locally | Write denied, result NONE with no error flag |

All four retained the original empty W53 header and zero lines. All six products remained at ten units in the intermediate, drained and delayed reads. Both test apps were uninstalled, the USB bridge and forwarding removed, and the isolated data cleared. No deployed rules, shared data or app releases changed.

The [rules experiments](../../../functions/test/w53-close.emulator.test.cjs) replace the broad grant in memory for phase1 and strict. They model signed-in clients, separate writes, a server-controlled active week, old and new document checks, parent validation and an authentication cutoff. They deliberately exercise unsafe variants too. These are isolated fixtures, unsuitable for deployment.

- A closed switch denied fresh and existing client writes. Reopening without a session cutoff accepted a queued stock update. Requiring a later login denied the old session's queued header, line, deletion and stock change.
- Checking both document versions and the parent rejected W53 edits and relabelling after login. A W02 checkout succeeded and W01 edits were rejected once the active week advanced.
- Keeping products locked allowed a W01 line to survive a failed decrement. Unlocking products allowed an independent stock increment before the W53 line deletion failed. The old iOS cancellation writes stock first. Its product transaction contains no order or week. Neither outcome is safe.
- A freeze cannot undo writes already accepted. Stop and reconcile in-flight operations before switching. Keep legacy purchase reopening blocked until an authorized writer can guarantee coherent order and stock changes. Test valid purchases, cancellation, retry and both cohorts end to end. Avoid skipping a week. Audit any exceptions and independently check privileged writers.

From functions, use an isolated loopback Firestore emulator and a demo project. The two suites passed 30 tests including parent tests. Functions lint and build passed.

```sh
node_modules/.bin/firebase emulators:exec --config ../firebase.strict.json --project demo-reguerta-w53 --only firestore 'METADATA_SERVER_DETECTION=none node --test --test-concurrency=1 test/w53-close.emulator.test.cjs test/w53-legacy-gate.emulator.test.cjs'
```

## W01 stock owner experiment

17 December 2026. Reused the isolated legacy binaries with synthetic non-admin sessions on the physical iPhone 11 and Xiaomi. The app clock advanced to W01 before opening the order. The lab seeded the post-swap producer turn and a par buyer. This tests a fresh W01 basket, separate from the stale W53 checkout. The previous lab's USB routes connected only to the loopback Firestore emulator in demo-w53-lab. A local Functions emulator ran [stockLab](../../../functions/test/w53-stock-lab/index.cjs). No shared backend, live orders, app releases or deployed rules changed.

For each run the phone opened a W01 header and selected one newfarmbasket. Firestore networking was disabled only for the offline checkout. The original process stayed alive through reconnect. Both offline intermediate snapshots contained zero lines and ten units. After pending writes drained, two reads agreed on one line, nine units remaining and no changes to the other five products. Each of the four independent receipts recorded one applied unit.

| Physical client | Online | Reconnected |
| --- | --- | --- |
| Xiaomi | ORDER_ADDED, stock 10 → 9 | ORDER_ADDED, stock 10 → 9 |
| iPhone 11 | Local validation passed, error flag after save, stock 10 → 9 | Error flag after reconnect, stock 10 → 9 |

The old iOS client awaits a separate product transaction after each line. Rejecting that transaction leaves the line saved but sets an error. A longer checkout could stop after the first line. Cancellation attempts to increment stock before deleting a line. The SDK test denied both direct stock directions. The physical test covered single-line submissions only. Both test apps were removed and the local fixtures, forwarding and emulators were cleared or stopped.

### Reproduce the local stock test

From functions with Node 22, Java 21 and dependencies installed, run `bash test/w53-stock-lab/start.sh verify`. The launcher stages a temporary Firebase config with only the test function. The [rules](../../../functions/test/w53-stock-lab/lab.rules) assume synthetic clients and include one deliberately unsafe control SKU. Never deploy them. The [verification](../../../functions/test/w53-stock-lab/verify.cjs) exercises SDK writes and the emulated trigger, with additional direct handler replays.

The transaction reads the current lines and applies only the difference from a receipt keyed by order and product. Repeated concurrent handler calls and an old event after deletion made no additional adjustment. A second line ID for the same product on the same order was flagged for review after reconnect. The extra line remained stored. A simulated retry with a new header counted twice, reducing stock to eight. Increasing quantity from one to three left seven units. An excessive quantity remained stored as an unresolved line while the prior reservation stayed intact. Deleting the line restored ten units. The unsafe control allowed the client decrement after the server decrement and reproduced 10 → 8 for one unit.

**Decision.** Keep legacy W01 reopening blocked. This prototype neither reserves stock atomically with order acceptance nor distinguishes a retry from a new order across different headers. It assumes an empty W01 start. A live transition would also require reconciling existing lines and previously applied deductions. Require stable purchase identity, one stock writer, correct client confirmation, cancellation and safe retry before adoption.

## Automatic stock reconciliation

17 December 2026. This separate experiment allows legacy product updates in an isolated emulator. The [balance functions](../../../functions/test/w53-stock-lab/balance.cjs) react to W01 lines and stock changes. After a lab delay of 1.8 seconds they read the current product, matching lines, headers and private balance in a transaction. The target is opening stock plus registered replenishments minus W01 units. The lab starts with an empty week. Already deducted preorders would need a separate baseline before any broader trial.

If the product already matches the target, no stock update is needed. A value between the last settled balance and the target can be corrected to the target. Missing relationships, a negative target, a repeated product for one buyer or an unexplained difference require review. The delay is a test parameter. It does not bound offline delivery time. A product write has no week or order identity.

### Physical validation

The same legacy debug binaries and USB lab used for the previous stock experiment submitted one newfarmbasket per run. Each phone opened a new header after switching its simulated clock to W01. The synthetic user was par and the producer was impar. Firestore networking was disabled only for the offline checkout. The header was already open. Read-back checked the intermediate server snapshot, drained writes, a second delayed read, the private balance and the client result. Each run started with six products at ten units.

| Client | Network | Client result | Automatic corrections | Final stock |
| --- | --- | --- | --- | --- |
| iPhone 11 | Online | No error | 0 | 9 |
| iPhone 11 | Reconnected | No error | 0 | 9 |
| Xiaomi | Online | ORDER_ADDED | 1 | 9 |
| Xiaomi | Reconnected | ORDER_ADDED | 1 | 9 |

Both offline intermediate server reads showed zero lines and ten units. All four final reads showed one matching W01 line and the five other products unchanged. No balance required a second adjustment. Both test apps were removed and the USB routes, emulator data and processes cleared. These results cover a single basket per order in a fresh W01 session.

### Emulator validation

Run `bash test/w53-stock-lab/start.sh balance verify` from functions with Node 22, Java 21 and dependencies installed. The [SDK scenarios](../../../functions/test/w53-stock-lab/verify-balance.cjs) run on a separate fresh demo-w53-lab instance with loopback-only Firestore and Functions emulators. The [device rules](../../../functions/test/w53-stock-lab/balance.rules) use fictitious unauthenticated identities. Never deploy them. The original server-only lab is still available through `bash test/w53-stock-lab/start.sh verify`.

Two concurrent purchases totalling three units with one client decrement settled at seven. Replaying the handler twice left seven. A repeated buyer under another header triggered review without an extra correction. Removing that duplicate and cancelling both purchases restored ten. A registered replenishment of four units followed by one sale settled at thirteen. An unregistered increase remained at fourteen with review status. Eleven units ordered against ten triggered a shortage and left ten in stock. These checks do not reject an accepted line or prevent overselling.

Two negative controls limit automation. A late client debit after the automatic correction left eight instead of nine. The receipt flagged the difference but did not overwrite it. An unrelated one-unit loss coinciding with an Android sale looked identical to a normal client deduction. It settled at nine instead of eight without an alert. A standalone product decrement was also accepted and flagged despite the W53 line prohibition. The legacy stock update carries no order key.

**Decision.** Keep automatic corrections isolated. Continue read-only comparisons and review movements with producers before distribution. Require identifiable stock movements, an agreed opening baseline, unique purchase identity and safe cancellation and replay before enabling unattended writes. Functions lint, build and the emulator scenarios passed. No Firebase deployment or app release was made.

## Administrator stock adjustments

[Develop portal](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/) · [Fictional rehearsal](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=demo). Only the HTTPS report gains adjustment authority. The scheduled job remains independent. Previous read-only descriptions refer to earlier portal revisions.

1. Choose Existencias and inspect the product, the closing balance, ordered units, actual and expected balances and the linked references. Check the physical count with the producer, replenishments, losses, pending changes and possible duplicate orders. If the computed balance is wrong or uncertain, leave the case unresolved. Revisado only tracks the current review.
2. Open Revisar corrección, select the evidence, type the independently verified balance, confirm and submit. Only the exact computed balance can be accepted. Cancel clears the form. Rehearsal instead simulates 19 → 18 for Ecocesta and shows a temporary record until refresh, mode change or exit. Rehearsal never persists anything.
3. Refresh the report and inspect Historial de ajustes. It shows the last 30 records with Madrid time, before and after counts, product and administrator references and reason. A stale proposal requires a new review. After a network failure check the history before resubmitting.

The [adjustment handler](../../../functions/w53-develop/report/adjust.cjs) requires verified, recently authenticated administrators with the existing server grant. The commit transaction rechecks membership and reloads the baseline, orders, lines and products. Recomputing the proposal binds it to the baseline digest, order and line versions, product version and counts. Pending, negative, unknown, duplicate or invalid cases fail closed. Live proposals require a valid close and run from 4 January 2027 at midnight through 18 January inclusive in Madrid. Only the stock field in develop/collections/products may change. The same transaction creates a private develop/w53Audit2026/adjustments/{revision} record with the actor UID, server time, reason, counts, product reference and baseline digest. The portal exposes a pseudonymous actor reference. An identical retry from the same actor returns the existing receipt. Direct client access to the ledger is denied. No order changes or automated corrections are authorized.

[Tests](../../../functions/w53-develop/adjust.test.cjs) cover stale inputs, invalid reference, loss of role, a failed receipt write and simultaneous submissions in a demo Firestore emulator. Run from functions with Node 22 using `node_modules/.bin/firebase emulators:exec --config ../firebase.strict.json --project demo-w53-adjust --only firestore 'node --test w53-develop/adjust.test.cjs'`. Chrome with mock authentication verified mobile layout, incorrect count, cancellation, preview, history and reset. The Auth emulator accepted a verified login and rejected the same session after disablement. A local copy of the active rules denied nine direct read, write and delete attempts against the private ledger.

Only w53ReportDevelop changed at 19:03 UTC on 17 December 2026. The deployed authorization route rejected GET and unauthenticated POST in both modes. The scheduled audit revision stayed at 17:01 UTC. All 42 distinct focused tests passed across the read-only and emulator runs, plus lint, build and deployment dry run. The same 46 users, 206 products including stock, 51 headers and 168 lines retained their versions. The close reference was absent and the adjustment ledger empty before and after. No live adjustment was attempted. See the authenticated check below.

### Authenticated adjustment rehearsal

On 17 December 2026 a signed-in Develop administrator tested the fictional report in Chrome after a full page reload. An older open page had shown the form without responding to Cancel or a valid submission. Reload the page and sign in again if that happens.

Cancel cleared the reason, count and confirmation without a receipt. The form blocked 17 units and an unconfirmed 18. Confirming the physical count for Huerta Sur generated one simulated receipt for 19 → 18 (20 at close minus 2 net units), including the reason, Madrid time, fictional actor and references. The report retained the original discrepancy, showed the authorized balance separately and hid the submit button. Switching to all cases kept one receipt and zero reviewed cases. Refreshing restored the proposal and an empty ledger. This exercise used only demo mode and did not verify persistent writes.

### Isolated close and persistent adjustment

On 17 December 2026 the local Firestore emulator (demo-w53-close) exercised the audit and portal handler with a fictional administrator, a test parity fingerprint, an application clock and a frozen midnight snapshot in place of a historical server read. The simulated first run at 00:15 Madrid on 4 January 2027 used the 00:00 balance of 20. W53 and a W02 preorder were already counted. Two new W01 units gave a target of 18 against 19 observed.

The handler rejected missing confirmation and a target of 17. Approval and retry left 18 units and one receipt with actor, reason, server timestamp, product, baseline digest and revision. All three order headers and three lines retained their fields and update times. The next audit reported zero changes and zero discrepancies. The portal showed the receipt without a new proposal. All three adjust.test.cjs tests passed separately, including concurrent replay and rollback on receipt failure.

After export and import into a fresh emulator the receipt, balance, baseline and order contents matched. Import changed all six document versions. Two W53 alerts (header and line) appeared only after import, reproducible on a second import. Compare contents and versions separately after a restore. The shared scheduler, historical read and real authentication were outside this test.

### Restore comparison

Local only, 17 December 2026. A Firestore export and fresh import reproduced two incorrect W53 alerts on schema 1. With schema 2 the six document versions changed but the same contents produced zero alerts, 18 units, one receipt and no new adjustment proposal. The [mixed restore test](../../../functions/w53-develop/restore.test.cjs) detected only the edited header note and line price in the imported copy. Reverting both cleared the alerts. Changing a stored timestamp and increasing quantity from one to three then produced both alerts and two net units. The close and product stayed unchanged.

For the comparison, the server reads complete order and line documents, hashes their persisted fields with sorted map keys and preserves array order. It retains only the hash and the existing projection. Application timestamps count as content. Firestore creation and update metadata still inform timing and stale adjustment checks. Changes reversed before comparison cannot be distinguished from an unchanged document. Version-only references lack the original content and continue using conservative version checks.

To repeat from functions with Node 22, use an empty temporary export directory path and two separate emulator processes.

```sh
lab=$(mktemp -d)
W53_RESTORE_PHASE=seed node_modules/.bin/firebase emulators:exec --config ../firebase.strict.json --project demo-w53-restore --only firestore --export-on-exit="$lab/copy" 'node --test w53-develop/restore.test.cjs'
W53_RESTORE_PHASE=verify node_modules/.bin/firebase emulators:exec --config ../firebase.strict.json --project demo-w53-restore --only firestore --import="$lab/copy" 'node --test w53-develop/restore.test.cjs'
```

The focused suite passed 42 tests. Four shared Develop tests stayed disabled and the restore test ran separately in both phases. Functions lint and build passed. Before a future authorized rollout, update both the portal reader and scheduled audit before the first capture. Never replace a captured reference.

### Develop restore rollout

On 17 December 2026 at 19:54 UTC Firebase CLI 15.15.0 updated only auditW53LegacyDevelop (auditw53legacydevelop-00003-xut) and w53ReportDevelop (w53reportdevelop-00005-zox) in europe-west1. Both were ACTIVE. Downloaded audit, close, report, adjustment, portal and entry point sources matched the tested files. IAM bindings, service identities, ingress, runtime grants and the enabled 15 * 4-18 1 * Europe/Madrid schedule matched preflight.

The mixed emulator export and import passed alongside 42 local tests and four read-only Develop checks. At 19:55:12 UTC a manual invocation through the existing Scheduler job logged preview=true for weeks 53, 1 and 2, with zero findings, close changes or stock reviews. Both HTTPS modes returned a private no-store login page and denied anonymous report requests with 401. The matching staged renderer read Develop and showed all three weeks without an adjustment proposal. The fixture retained two changes and one +1 balance.

Version digests matched before and after for 46 users, 206 products including stock, 51 orders and 168 lines in scope. No close reference or adjustment record existed. Check schema 2 and the digest after the first actual capture on 4 January before 01:00 Madrid.

### Signed-in portal after rollout

On 17 December 2026 at 20:57 Madrid the administrator rehearsal in Chrome showed 11 fictional cases. W53 showed two changes to the same order (header and line), W01 three cases and W02 five. The weekly filters showed the original odd, even and odd cohorts plus weekly members. The joint view added one stock discrepancy. Reason filters showed seven incidents, six waiver cases, two off-turn producers, one pending case and three informational cases. Categories overlap.

Cancel cleared all inputs. Confirming 19 → 18 for the fictional basket produced one temporary receipt and left review unchecked. Marking it reviewed and switching filters retained one mark and the receipt. Refresh restored zero of eleven reviewed, the initial discrepancy and an empty log. Only demo mode was used. The export and import regression remains covered by the [isolated test](#restore-comparison).

### Cloud close check

The separate [verifyW53CloseDevelop function](../../../functions/w53-watch/index.cjs) uses [its own codebase](../../../firebase.w53-watch.json). Cloud Scheduler invokes it at 00:20 Europe/Madrid on 4 January. The annual cron expression has no year field. The handler skips dates after 4 January 2027. Retire this job, function and dedicated alert policy after the check. Keep the local backup until then.

The checker reads only develop/w53Audit2026 and the latest auditW53LegacyDevelop summary since 00:15 for the first hour. It verifies the immutable creation time, cutoff, schema 2, digest, document fingerprints, line links and balances. A missing summary, preview, permission problem or inconsistent reference requires investigation. REVISAR_INCIDENCIAS indicates an operational review even if the reference is valid. Check the original audit before 01:00 Madrid. Never replace a missing reference with current stock.

Before the cutoff a manual invocation emits a TEST event with the preview status. During the check a detected problem emits ALERT. Success emits OK. The email policy also covers errors logged by the checker or its specific Scheduler job. It cannot detect complete silence when the job is disabled or logging fails. The local backup provides an independent check when available.

On 17 December 2026 three validator tests, Functions lint, build and the scoped dry run passed. The deployed revision verifyw53closedevelop-00001-hik returned HTTP 200 on two manual runs. Both found the expected absent reference and a valid preview. The first matching log did not generate an immediate incident. The second opened a test incident at 20:08:36 UTC and one test email was verified in the inbox. [The enabled policy](https://console.cloud.google.com/monitoring/alerting/policies/1811385829692076532?project=reguerta-9f27f) was then switched from TEST to ALERT and execution errors and read back. Scheduler and the local backup were active. The original function revisions, input versions and empty ledger were unchanged.

### Isolated close recovery

On 17 December 2026 the [local handler](../../../functions/test/w53-recovery-lab/recovery.cjs) and [tests](../../../functions/test/w53-recovery-lab/recovery.test.cjs) simulated a failed historical transaction at 00:15 on 4 January 2027. Proposed retries at 00:25, 00:35 and 00:45 Madrid preserve the independent 00:20 alert. The handler rejects stale events and checks the clock again before issuing a create. It stops starting writes at 00:55, leaving five minutes of margin. Each attempt validates existing data first. Only an absent reference permits a create, with a second validation after commit. There is no overwrite, current-state fallback or order repair.

Run from functions with Node 22 and Java 21.

```sh
node_modules/.bin/firebase emulators:exec --project demo-w53-recovery --config test/w53-recovery-lab/emulator.json --only firestore 'node --test test/w53-recovery-lab/recovery.test.cjs'
```

All nine reported tests passed, including recovery at 00:25 and after two additional outages at 00:45, concurrent creates, conflicting hashes, lost acknowledgement, damaged data, wrong read time, expiration and persistent failure. The recovered document matched the sealed midnight fixture with 20 units. The later W01 order for two yielded an expected 18 against 19 observed. The two headers, two lines and product retained their content and versions. No adjustment was created. Functions lint and build passed.

The emulator handled actual create and read operations. A virtual clock, scheduled handler invocations, frozen query results, synthetic parity and translated timestamps modeled the January window. This isolated exercise did not verify real historical retention, delivery by Scheduler or cloud permissions. See the [subsequent rollout](#develop-recovery-rollout).

### Scheduled recovery package

The [recovery function](../../../functions/w53-recovery/index.cjs) uses a separate codebase. The [staging script](../../../functions/w53-recovery/stage.sh) takes a new absolute directory and packages only the recovery code, the pinned dependencies, the audit and close modules and the reference validator. The [lab](../../../functions/test/w53-recovery-lab/recovery.test.cjs) exercises the same recovery engine. The five [notification tests](../../../functions/w53-recovery/runner.test.cjs) and nine lab checks passed with Node 22. Functions lint, build and the scoped Firebase dry run passed.

Before the cutoff, a manual invocation tests both outcomes in memory without opening Firestore. From 00:25 to 00:55 Madrid on 4 January 2027 the handler accepts scheduled attempts at 00:25, 00:35 and 00:45. A pre-existing valid document needs no action. The only possible write is create on develop/w53Audit2026, following an exact midnight read and validation. Successful read-back emits RECOVERED before a separate read-only reconciliation. Check the recovery audit log for findings. A failed early attempt emits RETRY. An unverified final attempt emits URGENT. Late or skipped deliveries can reduce the number of attempts. The original 00:20 alert and local check remain independent.

### Develop recovery rollout

On 17 December 2026 only recoverW53Develop was added in europe-west1. Its final revision recoverw53develop-00002-cax matched the staged sources. Scheduler is enabled for 00:25, 00:35 and 00:45 Europe/Madrid on 4 January. Invocation is private. Scheduler reported its first execution a few seconds into the minute. A failing regression test reproduced the exact-minute issue. The handler now accepts offsets within that minute and retains the absolute cutoff. Five runner tests and nine emulator tests passed, plus Functions lint and build.

Manual invocations used only in-memory fixtures. After rule propagation, separate test incidents opened at 21:19:10 and 21:20:45 UTC. Both test emails were confirmed in the designated inbox. The [confirmation policy](https://console.cloud.google.com/monitoring/alerting/policies/2504558262700938777?project=reguerta-9f27f) now matches RECOVERED. The [critical policy](https://console.cloud.google.com/monitoring/alerting/policies/7211833666789187398?project=reguerta-9f27f) matches URGENT or execution errors in the last window. Both enabled filters exclude test events. Cloud Monitoring uses an alert email even for confirmation. A complete lack of execution and logs can still go undetected.

The original audit, portal and 00:20 checker retained their revisions. Before and after counts and version digests matched for 46 users, 206 products, 51 orders and 168 lines. No reference or adjustment was created. Actual historical recovery remains conditional on a missing reference on 4 January 2027. Verify the reference and the follow-up audit before 01:00 Madrid. Retire this job, function and both policies after verification.

### Automatic rotation rehearsal

On 17 December 2026 a [read-only preview](../../../functions/w53-rotation/preview.cjs) used a single Develop transaction with 46 legacy users, 49 Plus users and 43 active directory records. The simulated close used current data, a synthetic timestamp and no persistent reference. Replaying the same data with the deployed recovery package gave REVISAR_LINEAS. Six W02 lines created and last updated on 26 March 2025 UTC point to absent products. Both headers and lines belong to that historical import.

The local [close builder](../../../functions/w53-develop/close.cjs) keeps the lines and their hashes. It marks a missing product as archived only when the W02 parent and line share a buyer, both have creation and update timestamps within the identified import day and neither declares a conflicting year. The [validator](../../../functions/w53-watch/validate.cjs) still rejects an invalid quantity, a current missing product and a W53 orphan. The same read-only comparison then returned OK. The [subsequent rollout](#historical-w02-rollout) updated the three functions and repeated the preview. Never alter historical orders to remove the warning.

The proposed [rotation](../../../functions/w53-rotation/rotate.cjs) has four slots at 00:22, 00:30, 00:40 and 00:50 Madrid on 4 January 2027. Each checks the immutable reference independently and reconciles the current data within the same transaction. Missing or invalid references, W53 changes, unresolved W53 cases, stock discrepancies and cohort or directory drift prevent the swap. One transaction updates one parity field in each of 30 documents and creates a private receipt under develop/w53Audit2026/rotations/2027-W01. It preserves the two common-purchase managers and changes no weekly assignments. The expected 2026 groups are odd, even, odd for W53, W01 and W02, with five, three and five consumers respectively and one alternating producer in each week.

The [emulator suite](../../../functions/w53-rotation/rotate.test.cjs) exercised a recovered close at 00:35, a failed receipt write, simultaneous attempts, a later replay and unchanged order, line and stock versions. Five rotation checks, nine recovery checks, 50 related checks and four separate Develop read-only checks passed, as did Functions lint and build. The staging package exposed only rotateW53Develop. No schedule was activated and no shared profiles were written. Test from functions after building with Node 22.

```sh
node w53-rotation/preview.cjs --read-develop
node_modules/.bin/firebase emulators:exec --project demo-w53-rotation --config test/w53-recovery-lab/emulator.json --only firestore 'node --test w53-rotation/rotate.test.cjs'
```

### Historical W02 rollout

On 17 December 2026 only auditW53LegacyDevelop, verifyW53CloseDevelop and recoverW53Develop were updated in europe-west1. The combined deployment produced two revisions that failed startup because the target exports were missing. The last ready revisions retained traffic. Deploying the checker and recovery individually resolved this. Use separate packages for future deployments. The active revisions auditw53legacydevelop-00004-zuk, verifyw53closedevelop-00003-jev and recoverw53develop-00004-huc received 100% of their respective traffic. Downloaded sources matched the tested packages. IAM bindings, service identities, ingress, schedules and the portal revision were unchanged.

The same read-only Develop snapshot returned REVISAR_LINEAS with the prior code and OK with the deployed sources. All 168 lines remained in the simulated reference, including six archival W02 lines from 26 March 2025 UTC. A simulated recovery returned the same reference and skipped replay. In memory, marking each of the six as recently edited blocked verification and recovery individually. Removing each after simulated close raised an unresolved stock review. All 68 checks passed across the local, emulator and read-only suites, plus Functions lint and build.

All three Scheduler invocations returned HTTP 200. At 22:16 UTC the preview covered W53, W01 and W02 with zero findings, changes and stock reviews. The checker saw a valid preview and the expected absent reference. At 22:17 UTC recovery emitted both synthetic test events. These pre-cutoff invocations do not exercise a live reference write. No reference or ledger entry was created. Version digests matched for 46 legacy users, 206 products, 51 headers and 168 lines. The read-only rotation preview passed again. Automatic rotation remains inactive.

### Develop rotation preflight

On 17 December 2026 the staged package exposed only rotateW53Develop. Firebase dry run, Functions lint and build, five rotation checks, 50 related checks and four separate read-only Develop tests passed. Running the packaged handler locally with a January schedule time before the cutoff used the [read-only preview](../../../functions/w53-rotation/preview.cjs). It simulated 30 parity edits across the three collections for eight consumers and two producers. Replay returned `already-applied`. Version digests matched before and after for 46 legacy users, 49 Plus users, 43 directory members, 51 orders, 168 lines and 206 products. The close reference and rotation receipt were absent.

The cron expression recurs annually. The handler checks the actual year and time as well as the scheduled slot. Only 4 January 2027 in Madrid can admit writes. After the last attempt, check for one receipt matching the close digest, verify the three parity projections and reconcile orders and stock. If the receipt is missing or inconsistent, keep reopening on hold and investigate before any manual change.

### Develop rotation activation

On 17 December 2026 the first Firebase CLI attempt stopped before upload due to a Runtime Config error. The retry created only rotateW53Develop in europe-west1. Revision `rotatew53develop-00001-viq` matched the staged sources. The private Scheduler job was enabled for 00:22, 00:30, 00:40 and 00:50 Europe/Madrid with its first scheduled run at 2027-01-03T23:22:00Z. The audit, checker, recovery and portal revisions remained unchanged.

At 22:28 UTC the manual Scheduler invocation returned HTTP 200. The read-only rehearsal confirmed 43 active profiles, two common-purchase managers, six historical lines and 30 simulated changes. The W53, W01 and W02 groups contained five, three and five alternating consumers and one alternating producer each. Replaying the simulated result returned `already-applied`. All six preflight version digests matched after deployment. No close or receipt existed. The five emulator tests passed again.

The function validates the reference inside the transaction, independently of the 00:20 checker. Each remaining slot can pick up a recovered reference. Confirm a single matching receipt and the three projections after the real Develop close. The annual job can be retired after verification.

### Rotation verification preflight

The [read-only verifier](../../../functions/w53-rotation-check/verify.cjs) targets 00:55 Madrid on 4 January 2027. A single snapshot must contain a valid close, exactly one unedited 2027-W01 receipt tied to it, both approved parity digests and the expected three projections for 43 active members. It also checks W53 changes, unresolved W53 cases and stock discrepancies. It does not repair or retry the swap. If the last rotation is still pending at 00:55, review the receipt before any manual action.

On 17 December the [emulator integration test](../../../functions/w53-rotation/rotate.test.cjs) checked the recovered rotation and rejected missing, duplicate, altered or inconsistent receipts, drift in each collection and a stock discrepancy. Request and creation times can differ. The verifier allows five seconds between them and requires identical creation and update timestamps. All five tests, lint, build and the scoped Firebase dry run passed. The staged handler ran locally against read-only Develop and emitted TEST_OK and TEST_FAILED for a simulated swap and a missing receipt. All six version digests remained unchanged. The existing email channel was enabled. The [activation record](#rotation-verification-activation) covers deployment and delivery.

### Rotation verification activation

On 17 December 2026 only verifyW53RotationDevelop was deployed in europe-west1. Revision `verifyw53rotationdevelop-00001-fud` matched the staged sources. The private Scheduler job is enabled for 00:55 Europe/Madrid on 4 January 2027 (23:55 UTC on 3 January). The annual job exits after the target day. Existing W53 functions and schedules remained unchanged.

The five emulator tests passed again. Three manual Scheduler runs returned HTTP 200 and simulated both a valid rotation and a missing receipt without writing Firestore. The first two runs matched the log filters before delivery was observed. Gmail received the two test messages at 22:54:08 and 22:54:16 UTC after the third run. The two policies were switched to live results on the same email channel. Confirmation uses WARNING and failure uses CRITICAL. The failure filter also covers logged errors from this service or its Scheduler job during the check window. The [01:00 backup](#rotation-verification-backup) covers missing verifier results. Check for a positive confirmation before reopening.

All six version digests matched before and after the rehearsal. The actual close and receipt were absent as expected. The January check remains pending.

### Rotation verification backup

On 18 December 2026 Madrid time only watchW53RotationDevelop was deployed in europe-west1. Revision `watchw53rotationdevelop-00001-qox` matched the local package. Its private Scheduler job runs at 01:00 Madrid on 4 January 2027 (00:00 UTC). An annual recurrence after the target day exits immediately. The existing verifier and its two notification policies were unchanged.

The [backup](../../../functions/w53-rotation-backup/backup.cjs) reads only the verifier's Cloud Logging entries from 00:55 inclusive to 01:00 exclusive. OK and FAILED both confirm execution. Neither requests a second alert. Missing or inaccessible results raise a critical notification. Logged errors from the backup or its Scheduler job during the target window are also covered. Delayed ingestion can cause a warning. Check the original verifier and receipt before taking action. A shared Scheduler outage or mail delivery problem can still prevent notification.

Six [tests](../../../functions/w53-rotation-backup/backup.test.cjs), Functions lint, build and the scoped dry run passed. The manual Scheduler rehearsal checked prior verifier test logs and simulated an empty response in memory without Firestore access.

Both Scheduler invocations returned HTTP 200 and TEST_MISSING. Gmail received the test at 00:03:03 Madrid after the second run. The policy was then switched to CRITICAL and its enabled state, email channel and live filter were verified.

### Integrated W53 rehearsal

On 18 December 2026 the [isolated rehearsal](../../../functions/test/w53-recovery-lab/full.test.cjs) passed eight scenarios on a fresh Firestore emulator. Each scenario used 43 active synthetic profiles, one inactive Plus profile, two W53 orders with a commitment and a waiver, one historical W02 order with six archive lines and two products. Contents and update times of all three orders, eight lines and two products were identical before and after each run.

| Capture Madrid | First swap | 00:55 | 01:00 |
| --- | --- | --- | --- |
| 00:15 | 00:22 | OK | Seen |
| 00:25 | 00:30 | OK | Seen |
| 00:35 | 00:40 | OK | Seen |
| 00:45 | 00:50 | OK | Seen |
| All failed | Blocked | Missing reference | Seen |
| 00:15, rotation omitted | None | Missing receipt | Seen |
| 00:15, verifier omitted | 00:22 | Absent | Missing result |
| 00:15, logging unavailable at 01:00 | 00:22 | OK | Unknown |

The 00:20 check alerted on each missed capture. Recovery requested midnight every time and escalated after three failures. Successful swaps produced one receipt and identical expected memberships in all three collections. W01 had three alternating consumers and one producer, W02 five and one. The backup suppressed a second warning after a recorded failure.

The test uses the scheduled handlers and transactional rotation core. The clock, midnight image, timestamps, profile fingerprints and log transport are local substitutes. An incomplete test adapter initially omitted the verifier's minute helper. Restoring that helper fixed the harness without changing deployed code. Cloud scheduling, real historical reads and email delivery are outside this run. Functions lint, build and 61 related checks passed. Four checks requiring live Develop were skipped.

Run from functions after building with Node 22 and a free emulator port 18453.

```sh
env -u GOOGLE_APPLICATION_CREDENTIALS -u FIREBASE_TOKEN -u W53_READ_DEVELOP node_modules/.bin/firebase emulators:exec --project demo-w53-rotation --config test/w53-recovery-lab/emulator.json --only firestore 'node --test test/w53-recovery-lab/full.test.cjs'
```

## Legacy window and stock

18 December 2026. From functions, run `bash test/w53-stock-lab/start.sh integrated verify`
for the synthetic SDK suite. Use `balance verify` for the previous reconciler.
The [launcher](../../../functions/test/w53-stock-lab/start.sh) stages a disposable
Firestore and Functions project. The parallel SDK run used a separate demo ID
and loopback ports from the USB test. The [USB fixture](../../../functions/test/w53-stock-lab/integrated-rules.cjs)
reuses the order-window predicates and simulated server clock. It substitutes
synthetic users for authentication and allows independent stock-only changes
during the window. It must never be deployed.

The [worker](../../../functions/test/w53-stock-lab/integrated.cjs) reads the active
cycle, headers, lines, tracked products and private balances in one transaction
after a short delay. It excludes archived IDs and uses the existing
[settlement policy](../../../functions/test/w53-stock-lab/settlement.cjs).
An empty header is pending while shopping. A simulated clock write triggers a
closing scan even when no further order write succeeds. Empty headers at close,
orphan lines, duplicate buyer/product pairs, shortages and unexplained stock
movements require review. No order or line is repaired or deleted by the worker.

The [SDK checks](../../../functions/test/w53-stock-lab/verify-integrated.cjs)
covered edits, cancellations, delayed stock, a rejected second line, replay,
private reports and an archived same-week row. A line accepted just before
close was counted once even though its separate decrement was refused.
The final SDK run additionally verifies the observed line counts for nonempty
headers. Legacy sends neither an expected basket size nor an end marker.
An empty header may be an abandoned cart. A nonempty one may still be partial.
The report cannot reconstruct denied lines.

The physical runs used previously instrumented legacy Debug copies over USB,
a synthetic non-admin member per phone and one basket from ten units. The
server used the Thursday 7 exception with a Saturday 9 opening and an exclusive
Monday 11 January 2027 cutoff at midnight in Madrid. Both phones started with
a persisted W01 header. Only Firestore networking was disabled for offline cases.

| Physical legacy case | iPhone 11 | Xiaomi | Persisted per phone |
| --- | --- | --- | --- |
| In window, online | No error, client deducted | ORDER_ADDED, one correction | One line, stock 9 |
| In window, offline then reconnect | No error, client deducted | ORDER_ADDED, one correction | One line, stock 9 |
| Submit after close | Error flag | NONE, no error flag | Empty header flagged, stock 10 |
| Queue before close, reconnect after | Error flag | NONE, no error flag | Empty header flagged, stock 10 |

All four offline midpoints showed zero lines and unchanged stock. Each late
read preserved the other five products. Both app copies and USB routes were
removed. The release rules and live data were untouched.

Keep the test grant and automatic writes isolated. A stock change does not
identify a purchase. Even a matching balance may mask an unrelated adjustment.
The delay is not a synchronization mechanism. A producer would need a reliable
movement ledger or a single stock writer, a baseline net of existing orders
and a review path for ambiguous cases. A server rejection alone did not show
the buyer a failure on the Xiaomi. The emulator's private clock event also
needs a trusted closing trigger outside this experiment.

## Legacy pre-distribution report

Run `LAB_REPORT="$PWD/review.html" bash test/w53-stock-lab/start.sh integrated report`
from functions with a private output location. Use `integrated verify` for the
worker regression suite. Both commands run only on the localhost demo project.
The downloadable HTML is a self-contained synthetic example. Anyone with the
file can read it. Its checkboxes are temporary and printing respects the filter.

The [reader](../../../functions/test/w53-stock-lab/report.cjs) uses a read-only
transaction and the worker's [inspection](../../../functions/test/w53-stock-lab/inspection.cjs).
Pending writes or a mismatched review block generation. The [test](../../../functions/test/w53-stock-lab/verify-report.cjs)
uses a synthetic verified administrator, an independent grant and the linked
active membership. It rejects missing grants, disabled or unverified identities
and a member without the admin role. It compares document versions and values
before and after generation and rejects a stale reconciliation. No live sign-in,
shared portal change, email, order change or stock adjustment is part of the reader.

The W01 fixture excludes archived IDs. Before close, an empty cart is pending.
After close, three headers and five rows result in eight review cards. One
header has no lines and one line lacks its parent. Two nonempty baskets need
confirmation. Four product exceptions cover duplicate lines, an invalid link,
a shortage of two and an unexplained difference of minus three. Suppress the
theoretical balance on invalid or duplicate data. The groups overlap by design.

## Develop pre-distribution view

The [rehearsal](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=demo&view=review)
and [live Develop view](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=live&view=review)
use the existing verified administrator and independent grant checks on every
refresh. The view accepts no adjustments. Review marks disappear on refresh,
view change or logout. The ordinary audit and its separate confirmation flow
remain available.

The [reader](../../../functions/w53-develop/report/report.cjs) uses the existing
read-only Develop snapshot, archive classification and W53 baseline. This avoids
creating laboratory balances or a second set of order data on Firebase. The
[review](../../../functions/w53-develop/report/review.cjs) covers W53, W01 and
W02. Empty headers are provisional while the week is open. Received lines do
not establish full basket size. Stock represents all three weeks together.
Do not infer missing replenishments from a difference alone. Suspected duplicate
and invalid lines suppress the calculated difference for the affected product.
A missing baseline is explicit.

The three-week portal rehearsal is distinct from the original eight-card W01
fixture. It includes two order incidents, three product checks and twelve
nonempty orders to confirm. Local browser checks at 390 and 1200 pixels showed
17 cards, no adjustment forms, three stock cards, two remaining after marking
one and filtering pending work, and zero private cards after logout.

19 December 2026 Madrid. Firebase CLI updated only w53ReportDevelop to
w53reportdevelop-00006-zil in europe-west1. The existing browser configuration
and administrator grants matched. Both login pages returned 200 with no private
cases and both anonymous POSTs returned 401. The version digests of 51 headers,
168 lines and 206 products matched across the checks. The live read-only
snapshot correctly showed a pending cutoff. The signed-in check follows below.

### Administrator review rehearsal

The signed-in Develop administrator stayed in demo review mode. W01 showed one
empty header and one line without a header. Nonempty orders awaiting confirmation
numbered one in W53, five in W01 and six in W02. The combined balance showed
one unverified line, one possible duplicate and one difference of −3 units
(20 at close minus 3 net units gives 17 expected, versus 14 recorded).
Marking that difference reviewed left two stock cards under the pending filter.
The W02 order incidents filter returned an explicit empty state. Refresh restored
all 17 cards with zero marks. No adjustment was submitted. A separate read-only
comparison matched the prior Develop versions of 51 headers, 168 lines and 206
products.

### Persistent review

The [handover procedure](revision-reparto.md) replaces temporary review marks.
Only w53ReportDevelop handles this write. A saved case holds the latest state,
responsible alias, server time, note, pseudonymous editor, revision and version.
The private subcollections under develop/w53Audit2026 are reviews for Develop
and demoReviews for training. The assignment is free text. Escalation sends no
message. A decision has no effect on order preparation or stock in Firebase.

The server checks administrator access again inside the write transaction,
rebuilds the case and rejects stale versions. Changed evidence displays as
pending with the previous decision for comparison. Missing cases cannot be
edited. The emulator verified both namespaces, all three states, revoked access,
conflicting saves, changed stock and escaped notes. The Develop report tests
passed with read-only access. No deployment of rules or scheduled jobs is needed.

On 19 December 2026 only w53ReportDevelop was deployed to europe-west1,
revision w53reportdevelop-00007-cit. Administrator grants and browser
configuration matched. Both modes returned HTTP 200 without private cards and
401 for anonymous report and save requests. All 51 order, 168 line and 206
product versions checked in Develop matched before and after deployment.
The signed-in training check on 19 December preserved state, owner, Madrid
timestamp and note after refresh for VACIO-01 (pending), PRUEBA-01 (clarified)
and Verdura (escalated). Filters returned 15 pending, one clarified, one
escalated and 16 unresolved. All three demoReviews records matched revision
and version 1. The same 51 headers, 168 lines and 206 products remained
unchanged. Singular counts still use plural labels in this revision.

### Review history

Each successful save creates a numbered document in the case's history
subcollection in the same transaction as the current review. The portal has
no operation to edit earlier entries. Before the first new edit an existing
review is displayed directly. The first edit archives that review unchanged.
Older overwritten versions cannot be recovered. The authenticated editor's
stable identifier and optional profile name are distinct from the assigned
owner. Times come from the function and display in Europe/Madrid.

The local browser and Firestore emulator preserved three versions after reload
with two owners and one synthetic administrator. Tests also covered concurrent
saves, same-state edits, separate training and live paths, eleven versions
across two pages, lost privileges and legacy import starting at version four.

On 19 December 2026 only w53ReportDevelop was deployed to europe-west1
as w53reportdevelop-00008-qat. Browser configuration and grants matched.
Both modes returned 200 for the public page and 401 for anonymous report,
save and history requests. The three original training reviews and the
versions of 51 headers, 168 lines and 206 products matched across deployment.

The signed-in session opened before deployment saved VACIO-01 from pending
to escalated to clarified. A report refresh retained the last decision.
Direct reads of demoReviews confirmed all three versions, the original
record unchanged, matching editor identifiers, increasing timestamps,
responsibilities and notes. The other two training reviews and all checked
order, line and product versions were unchanged. The old browser script
could not load the timeline. After reload and administrator sign-in, the
training view displayed VACIO-01 in descending version order with the same
editor, distinct assignments, Madrid timestamps and original notes. PRUEBA-01
and Verdura each showed only their own initial review. All five entries
matched exactly after refreshing and reopening the three histories. This
verification involved no saves.

### Review email pilot

The escalation handler listens to direct review
documents in develop/w53Audit2026/reviews. It ignores training, history,
deletions and edits that leave a case escalated on the same evidence.
A new escalation after clarification or changed evidence qualifies again.
The reminder runs on 4, 11 and 18 January 2027 at 10:00 Madrid,
after each close and before either proposed W53 delivery. The handler
rejects other years and late invocations outside the scheduled hour.

The reminder counts the corresponding week's order cards and shared stock
cards once each. Unassigned and stale decisions count as pending. Escalated
cards remain open. No open cards means no reminder. A report failure raises
an error for retry. A missing stock baseline prevents full reconciliation,
so absence of mail does not certify readiness. Cloud Monitoring can group
nearby log events. Administrators should check the private review page.
The signal contains no names, notes, order references or product details.

Local validation covered 30 portal and notice tests with the Firestore
emulator. Five saved versions produced two qualifying escalations, including
one after clarification. Editing notes alone produced none. The three
synthetic weekly views contained 4, 10 and 9 open cards respectively before
any reviews. Test policies only match prefixed test signals. On 19 December 2026 the owner authorized the single existing pilot mailbox.
Only notifyW53EscalationDevelop and remindW53ReviewsDevelop were created
in europe-west1. The default database event filter matches only direct
Develop review documents. The scheduler was enabled with
`0 10 4,11,18 1 *` in Europe/Madrid. The portal stayed at revision
w53reportdevelop-00008-qat. The 51 order, 168 line and 206 product
versions checked in Develop matched before and after deployment.

Two isolated signals initially matched the log filters without a confirmed
notification. After propagation a second pair was submitted. Gmail received
both distinct PRUEBA messages at 01:38:45 UTC with training links. The same
two policies were switched to the Develop signals and read back with the
approved channel and five-minute rate limit. No notifications were configured
for the seven individual administrator accounts. No Firestore writes were
performed. Real event and January execution remain unobserved.

### Portal email rehearsal

19 December 2026, Europe/Madrid. The signed-in administrator escalated
AUSENTE-01 at 12:17:37 in the Develop training portal. Version 1 and its
history matched after refresh. The three other saved training cases were
unchanged. A temporary creation trigger scoped to this single demo document
checked the matching history, adapted the event in memory and ran the same
notice logic with a simulated 11 January 2027 10:00 slot. W01 including
shared stock went from seven pending and one escalated to six pending and
two escalated. Both distinct test messages arrived in the pilot inbox at
12:17:57 with training links and no private review text.

The temporary function and both test policies were removed and verified
absent. The two regular policies, function revisions and enabled Madrid
schedule were checked again. All 51 order, 168 line and 206 product
versions matched. The training review remains available. The actual
January Scheduler invocation and first non-training event remain pending.

### Review reminder backup

[watchW53ReviewsDevelop](../../../functions/w53-review-backup/index.cjs)
runs at 10:05 Europe/Madrid on 4, 11 and 18 January 2027. The cron expression
recurs annually. The [handler](../../../functions/w53-review-backup/backup.cjs)
checks the 2027 slot and ignores subsequent years. Retire the job after the
last check. The expected weeks are W53, W01 and W02 respectively.

The check queries only the europe-west1 reminder service in Cloud Logging
between 10:00 inclusive and 10:05 exclusive. A completed clear review or a
valid nonzero unresolved summary for the expected week suppresses the alarm.
A retry can therefore recover an earlier failure. Missing evidence, query
failure or incomplete pagination require review. The [policy](../../../functions/w53-review-backup/policy.cjs)
also matches logged backup service and Scheduler errors in the check windows.
Delayed ingestion may cause a false alarm. Check the original logs and review
the private portal before taking action. This check cannot prove email receipt
or detect its own disabled job or a shared outage.

Nine [tests](../../../functions/w53-review-backup/backup.test.cjs) covered the
three dated intervals, valid and missing results, retries, incomplete queries,
annual suppression and separate test and live policies. Functions lint, build
and scoped dry run passed. Only watchW53ReviewsDevelop was created in
europe-west1. Scheduler reported the first run at 2027-01-04T09:05:00Z.

19 December 2026. The first manual Scheduler invocation returned 200 without
a test signal. The final revision watchw53reviewsdevelop-00002-leq uses the
actual pre-close date for manual tests and accepts seconds within the 10:05
scheduled minute. The second manual invocation queried the prior five minutes
of reminder logs and emitted TEST_MISSING at 11:57:42 UTC. Monitoring opened
the incident and the test email arrived at 11:58:31 UTC. The policy was then
switched to CRITICAL and read back with its expected filters and pilot channel.
The next execution was listed at 09:05:03 UTC on 4 January 2027. The original
reminder remained enabled at 09:00 UTC. No Firestore reads or writes were needed.

### Combined reminder rehearsal

19 December 2026. The [paired callback tests](../../../functions/test/w53-reminder-flow.test.cjs)
ran both scheduled handlers with isolated clocks, log capture and injected
report results. All ten tests passed, including a read-only comparison of
the training reviews in Develop. With the saved decisions, pending and
escalated counts were 3 and 1 for W53, 6 and 2 for W01 and 8 and 1 for W02.
Lint and build passed.

Two temporary Scheduler jobs in Develop exercised W01 with the simulated
11 January 2027 clock. The reminder logged the pending result, then the
all-clear result using in-memory decisions. It deliberately returned HTTP
500 after the third scenario without logging a successful review for that
scenario. The backup queried the actual temporary service logs by scenario,
mapping their timestamps to the simulated interval. The jobs were invoked
manually in sequence, without changing either regular job or waiting five
wall-clock minutes between calls.

| Scenario | Reminder | Backup | Pilot inbox |
|---|---|---|---|
| Open cases | 6 pending, 2 escalated | SEEN | Reminder at 13:03:44 UTC |
| All clarified | Clear | SEEN | None |
| Controlled failure | No terminal result | MISSING | Backup at 13:04:07 UTC |

The two test policies opened two incidents. Both matching test messages
arrived in the inbox. The version comparison of the 17 training card keys
including the four stored reviews matched. No Firestore writes or access to
order data were required. The actual January executions remain pending.

Both temporary functions, jobs and policies were verified absent after cleanup.
The regular function revisions, Madrid schedules and email policies remained active.

### W01 rejection in the Develop rehearsal

The Develop demo review now uses a synthetic receipt for RECHAZADO-01.
The shared [receipt check](../../../functions/w53-develop/report/rejection.cjs)
requires the same buyer, W01 header version and request. The rejected draft
is informational. VACIO-01 remains an empty header at close and AUSENTE-01
remains a line without a header. The adapter runs only on the Develop demo
review request. It does not read checkout receipts from a shared database.

The 14 order cards and three stock cards retained all identifiers and
revisions. The pending count was unchanged. All 35 targeted portal, receipt
and notice tests passed with local Firestore. The atomic checkout suite
passed both races and the open and closed reports. The offline Chrome
check at 390 px confirmed that the disclosure appears for W01 and disappears
for W02 or unresolved-only filters. Functions lint and build passed.
Only w53ReportDevelop was updated in europe-west1 on 20 December 2026. All seven grants and the browser configuration matched. The [demo review](https://w53reportdevelop-zhfetx3a6q-ew.a.run.app/?mode=demo&view=review) returned HTTP 200 with private no-store headers and HTTP 401 for anonymous report requests. Authenticated Develop demo verification passed.

With the administrator session, all weeks showed 17 cards. W01 showed seven cards, five open and two clarified. RECHAZADO-01 appeared separately with no preparation or contact required. VACIO-01 retained its earlier clarified status for an abandoned cart and appeared only under the matching state. The W01 orders and lines filter showed VACIO-01 and AUSENTE-01. The latter was still open. W02 showed six cards and neither W01 draft. Only filters and the disclosure were used. No review was saved.

### W01 reminder differential

The [replay](../../../functions/test/w53-reminder-flow.test.cjs) uses the
Develop rehearsal model and the real 10:00 and 10:05 callbacks with local
clocks, captured log output and a simulated report input. Run from functions
with `W53_READ_DEVELOP=1 node --test --test-name-pattern=W01 test/w53-reminder-flow.test.cjs`.
The opt-in test reads only revision, state and version of the 17 demo card
keys. Before and after reads matched on 20 December 2026.

At the simulated 11 January 2027 10:00 Madrid slot, RECHAZADO-01 alone
returned clear. VACIO-01 was clarified and returned clear, but counted once
when replayed as pending. AUSENTE-01 contributed one escalation. With all
order cards the counts were four pending and one escalated. Shared stock
brought the totals to six pending and two escalated. Omitting AUSENTE-01
reduced only the latter to one. The 10:05 callback recognized both clear and
unresolved results. No reminder includes order identifiers.

Both Madrid schedules and the Develop log filters were checked read-only.
The deployed escalation trigger listens only to reviews, and the reminder
reads the live report. Training records cannot send those emails. This
replay does not demonstrate suppression for real rejected headers. Live
classification still requires verified rejection evidence. No email was
sent by the replay.

### W01 test email delivery

On 20 December 2026 a temporary Develop-only monitoring policy used a
unique test ID and the existing pilot channel. Two synthetic log records
were generated from the rehearsal logic with the simulated 11 January
10:00 Madrid slot. The rejection alone returned TEST_CLEAR at 11:06:07 UTC.
It did not match the filter. With the saved escalation for AUSENTE-01,
TEST_UNRESOLVED at 11:10:33 UTC was the sole match. Monitoring opened one
incident and Gmail received one PRUEBA message at 11:11:01 UTC. No retry
was needed. Deletion of the temporary policy was verified by HTTP 404.
No scheduled invocation, live policy changes or order writes were involved.

### Develop W01 live receipt reader

The [reader](../../../functions/w53-develop/report/live-rejection.cjs)
runs in the same Develop snapshot as the portal and 10:00 reminder.
It reads only potential W01 empty drafts. The expected private document
is `develop/w53Audit2026/checkoutRejections/{orderId}`. Current client rules
exclude this namespace. A trusted checkout service must create it once at
the final whole-order rejection, without any accepted line or stock debit.
The service is not deployed. No rejection is inferred from stock, an app
message, an abandoned cart or the absence of a line.

The proposed schema requires numeric schema 1, cycle 2027-W01, scope
whole-order, outcome sold-out, line null, matching orderId and buyer, and
headerVersion equal to the exact Firestore update timestamp. The receipt
must be created during the cycle after the header version and remain
unchanged. A conflicting draft, unknown buyer, mismatched year or any
linked line, even outside the queried weeks, prevents suppression. Both
portal views list validated IDs separately. The original header versions
remain in adjustment fingerprints. The independent hourly audit is unchanged.

On 20 December the [emulator integration](../../../functions/w53-develop/live-rejection.test.cjs)
exercised the live report and reminder against an isolated demo database
with the reporting clock shifted to Monday 10:00. A sole verified rejection
produced no notice. Adding one unconfirmed header produced one pending
case. Invalid evidence left the cards visible. The focused run passed 48
tests with three opt-in cloud tests skipped. Functions lint and build passed.

Read-only checks with the staged package found 19 historical W01 headers
and no 2027 W01 orders in Develop. Replaying 11 January at 10:00 Madrid in
memory yielded no signal. The close reference is not available yet, so
this cannot establish stock readiness or prove real receipt issuance.
No shared documents, rules, scheduler or notification policies were changed.

### Develop receipt reader deployment

On 20 December 2026 only w53ReportDevelop (w53reportdevelop-00010-qes)
and remindW53ReviewsDevelop (remindw53reviewsdevelop-00002-rir) were
updated in europe-west1. Both were active. The seven grants and browser
configuration matched the original values and remained exclusive to the
portal. Service identities, URLs and Madrid cron matched the preflight.

The review and audit pages returned HTTP 200 with private no-store headers.
Both refused anonymous report requests with 401. Testing the deployed package
locally against Develop confirmed 19 historical W01 and 32 historical W02
headers. Versions of 51 headers, 168 lines and 206 products matched before
and after the read-only run. No current receipt was available. No signed-in
browser check was performed for this revision.

The manual Cloud Scheduler run on 20 December at 11:28:21 UTC returned
HTTP 200 on the new reminder revision, without a notice or error. This
tested the out-of-window guard. The job remained enabled for 4, 11 and 18
January at 10:00 Madrid. The simulated January 11 decision ran locally.
A genuine January invocation with a trusted receipt remains unverified.

### Atomic rejection issuance trial

The [issuer](../../../functions/w53-develop/checkout-rejection.cjs) creates a whole-order receipt in the same Firestore transaction as a sold-out verdict. It binds the buyer and exact header version. Replaying a completed command does not change either record.

The [trial](../../../functions/test/w53-stock-lab/issue-trial.test.cjs) ran locally against the emulator and then from the Mac under a temporary Develop checkoutTrials document. Two synthetic buyers competed for one unit. One line, one debit and one rejection survived concurrent submissions and retries. Both portal views separated the rejection. At simulated 10:00 Madrid on 11 January 2027, two cases remained (accepted but unverified, empty header). Clarifying the former in memory left just the incomplete order. A rejection alone produced no reminder.

Cleanup verified zero trial documents or remaining subcollections. Versions matched for 51 Develop headers and 168 lines across weeks 53, 1 and 2, and 206 products. No deployment, live scheduler invocation, email or production access. Run bash run-issue-trial.sh in functions/test/w53-stock-lab for the emulator. Live checkout integration remains pending.

### Permanent Develop reservation

[reserveW01Develop](../../../functions/w53-develop/reserve.cjs) listens only to document creation in develop/w53Audit2026/checkoutRequests. A trusted server must authenticate the buyer and create a unique immutable request containing cycle 2027-W01, uid, buyer, orderId, exact Firestore headerVersion and cart (1–30 distinct products, each with product and positive integer units). Never copy a client payload directly. The optional trial field is reserved for the isolated harness and confines every business read and write to checkoutTrials/{trial}. The live clock cannot be supplied by a caller.

A live order needs a matching membership link, active member, corresponding legacy user and empty versioned header, an enabled checkoutWindows/2027-W01 document matching the delivery calendar, and initialized balances matching managed products, active lines and recorded restocks. Keep these gates closed until a single writer and server admission are validated. An accepted cart commits its lines, stock, balances, movement history and checkoutResults/{orderId} together. A shortage commits only the result and checkoutRejections/{orderId}. A previously decided order cannot be reused. Missing verdicts, including invalid or closed requests, must never be shown as success or interpreted as shortages.

Run W01_QUEUE=1 bash run-issue-trial.sh in functions/test/w53-stock-lab for the [emulator regression](../../../functions/test/w53-stock-lab/issue-trial.test.cjs). It checks replay, stale versions, mismatched identities, duplicate products, missing products and all-or-nothing rejection. The cloud branch waits for the deployed trigger and never runs the adjudicator locally.

On 20 December 2026 the single new function was verified ACTIVE in europe-west1 on creation in the exact private queue. Two Firestore requests with different buyers competed for one unit. The deployed trigger created one accepted line, one debit and one whole-order rejection with the same creation timestamp as its result. Both local portal views showed the rejection separately. The simulated Monday 11 January 10:00 Madrid reminder counted the unverified accepted order and the incomplete header, then only the latter after in-memory clarification. No scheduled execution or mail was triggered. Queue, trials and nested collections were empty afterwards. Versions matched for 51 headers and 168 lines across W53/W01/W02, and 206 products. Only the server consumer is active. No live gate, balance initialization, mobile integration or client admission was enabled.

### Authenticated mobile admission

The [legacy lab patch](../../../functions/test/w53-stock-lab/authenticated-clients.patch) targets only the disposable iPhone and Xiaomi harnesses. Both compiled. A sign-in on each phone precedes checkout. The default database connection stays local. A [Mac relay](../../../functions/test/w53-stock-lab/mobile-relay.cjs) requires private USB transfers and verifies recent Firebase ID tokens with revocation checks against the assigned synthetic identities and matching headers. It supports a single unit of a single synthetic product. Only isolated trials may be submitted. No credential belongs in the queue, repository or logs. Remove credentials, tokens, trial identities and apps after use.

Run bash run-mobile-admission.sh under functions/test/w53-stock-lab. The [local tests](../../../functions/test/w53-stock-lab/mobile-admission.test.cjs) use Auth and Firestore emulators, two JavaScript clients and the reservation handler. They reject cross-account or stale identity, check that queued writes stay local until reconnect, exchange winners across rounds and replay every event. Physical acceptance requires both outcomes per phone both online and after reconnect, no premature success and verified cleanup. No release build or real purchase is enabled by this test.

### Physical W01 admission in Develop

On 20 December 2026 both disposable legacy builds signed in to Firebase Authentication on the devices. Transfer only the four string fields uid, email, password and key to each private login file. Keep numeric session metadata on the Mac. The [relay](../../../functions/test/w53-stock-lab/mobile-relay.cjs) verified the sessions, buyer and header before passing each pair of requests to reserveW01Develop. All four trials used a fresh single unit at EUR 2.50.

| Round | Submission | iPhone 11 | Xiaomi |
| --- | --- | --- | --- |
| 1 | Online together | Accepted | Sold out |
| 2 | Online, Android submitted first | Sold out | Accepted |
| 3 | Reconnect together | Accepted | Sold out |
| 4 | Reconnect, Android submitted first | Sold out | Accepted |

Both offline rounds disabled the Firestore SDK network after login. Before reconnect both screens showed “Pendiente de confirmación”, with zero requests, results and lines in the local backend and stock still one. Each cloud round produced one accepted line, one debit, one rejection bound to its unchanged header and zero remaining stock. Both screens matched the cloud outcomes. The accepted screen still mentions edits, which this test did not cover.

Removed the temporary identities, request pairs, trial documents and descendants, device copies, runner and USB bridge. Verified identical versions of 51 headers and 168 lines for W53/W01/W02, and 206 products. No rules or deployments changed. The Mac relay, synthetic catalog and isolated test builds remain necessary for this workflow. The next gate is a trusted admission endpoint that works without the Mac and supports authenticated retries with a stable request identity, before enabling any real purchase.

### Direct HTTPS checkout

On 20 December 2026 only checkoutW01Develop was created in europe-west1. The [handler](../../../functions/w53-develop/checkout.cjs) verifies a recent, non-revoked Firebase password session, a server-issued participation grant (20 minutes), active membership and the isolated W01 header. The fixed basket contains one synthetic apple. The trial and participant identify a single queue document. Simultaneous retries reuse it. A different cart conflicts. The endpoint returns pending until reserveW01Develop commits a verdict. The matching line or rejection must exist and share the verdict creation timestamp. No response may be cached. The deployed endpoint returned 401 without a token and 405 for GET.

The [device patch](../../../functions/test/w53-stock-lab/direct-checkout.patch) applies on top of authenticated-clients.patch in the disposable harnesses. The phones retain their own tokens and send HTTPS requests directly. The Mac supplies the fixture catalog and UI commands, with no transfer of proofs or verdicts. The offline switch disconnects the local Firestore SDK and simulates transport failure in the HTTPS client. Retries reuse the same cart for up to 120 seconds while the checkout screen is active. This does not test process death, airplane mode or release builds.

Run bash run-mobile-admission.sh in functions/test/w53-stock-lab for the [emulator coverage](../../../functions/test/w53-stock-lab/mobile-admission.test.cjs). Physical acceptance requires both outcomes per device online and after reconnect, no queue or stock movement while offline and verified removal of accounts, fixtures and lab builds.

#### iPhone 11 direct results

The Xiaomi build compiled, but the phone cancelled USB installation. The four isolated rounds on the iPhone 11 used a stale single-unit catalog with a server opening balance of one or zero. With connectivity and after simulated reconnect, the unit was accepted once when available (one EUR 2.50 line, one debit, balance zero). At zero, a rejection receipt matched the header version and verdict creation time with no line or movement. Before each reconnect the phone showed pending and the cloud had no command, result, rejection or line. This did not test a concurrent race between two physical devices.

Both temporary identities, four fixtures, their requests, the iPhone app and UI runner were removed. The local emulator and USB bridge stopped. All 51 headers, 168 lines and 206 products checked in Develop retained their versions. The [Xiaomi follow-up](#xiaomi-direct-results) completed the device matrix.

#### Xiaomi direct results

On 20 December 2026 the Xiaomi (Android 14) used one temporary Firebase password account and a separate legacy lab build. The handset submitted each cart directly to checkoutW01Develop. The Mac provided a synthetic catalog showing one unit and automated the UI. Each round had a fresh private server balance.

| Connection | Server balance | Screen and verified result |
| --- | --- | --- |
| Online | 1 | Success, one EUR 2.50 line, one debit, balance zero |
| Online | 0 | Sold out, matching rejection receipt, no line or movement |
| Simulated reconnect | 1 | Pending then success, one EUR 2.50 line, one debit, balance zero |
| Simulated reconnect | 0 | Pending then sold out, matching rejection receipt, no line or movement |

Both offline checks found no cloud command, result, rejection or line and the original balance before reconnect. The app simulated a transport failure after login and disabled the local Firestore SDK network. No airplane mode, simultaneous handset race, process restart or published build was tested.

Verified removal of the temporary account, all four trial trees and commands, the USB mapping and the lab package. The local emulator was cleared and stopped. The 51 Develop headers, 168 lines for W53/W01/W02 and 206 products retained identical versions. No deployment, rules change or production access.

### Direct HTTPS last unit

On 20 December 2026 two temporary Firebase password identities on the physical iPhone 11 and Xiaomi competed for one synthetic W01 apple at EUR 2.50 per round. Both disposable clients submitted directly to checkoutW01Develop. The Mac supplied the catalog and synchronized UI actions. The [private trial verifier](../../../functions/test/w53-stock-lab/mobile-admission.cjs) checked the reserveW01Develop results, lines, balances and receipt versions. Queue document creation times were compared with the first result commit.

| Mode | Queue creation gap | Both queued before first result | Accepted | Sold out |
| --- | ---: | --- | --- | --- |
| Online | 1 ms | Yes | iPhone 11 | Xiaomi |
| Simultaneous simulated reconnect | 625 ms | No | Xiaomi | iPhone 11 |

During the simulated outage both screens displayed pending. The private server fixture still held one unit and had no requests, results, lines or rejections. Reconnection was triggered together, but only the online round demonstrated overlapping requests at the server. Neither round used airplane mode or published apps.

Each fresh trial produced two results, one EUR 2.50 line, one movement with exactly one debit of one unit for the accepted order, balance zero and one version-matched rejection. The accepted result, line and movement shared the same commit time. Repeat reads before cleanup found no duplicates. Both screens matched the corresponding verdicts.

Both trial trees and commands, temporary Auth accounts, test apps, UI runner and USB mapping were removed. The emulator and local catalog bridge stopped. Versions matched for 51 Develop headers, 168 lines across weeks 53, 1 and 2, and 206 products. No deployment, rules change or production access.

### Overlapping reconnect

On 20 December 2026 both physical lab builds showed pending after submitting the last W01 unit during a simulated app transport outage. The private Develop fixture still held one unit and had no commands, lines, rejections or results. Both clients then reconnected together and submitted directly over HTTPS. A server SDK transaction read only the trial balance and held its lock until both commands were observed (4.313 s including the initial read, under the 12 s bound). It made no writes and did not choose the winner.

Using Firestore creation timestamps relative to the first queued request, the second request arrived at +137.824 ms. The earliest result followed the second request by 3,985.801 ms. Both results were committed by +5,698.924 ms. This establishes overlap in the queue under a controlled delay. It does not measure typical latency or prove simultaneous execution of transaction bodies.

The Xiaomi displayed success and the iPhone 11 displayed sold out. Two checks found exactly one EUR 2.50 line, one movement with a single debit of one unit, stock zero, and one rejection receipt for the other unchanged header. The accepted line, movement and verdict shared the same commit time. Removed both temporary accounts, trial tree, commands, test apps, runner and USB mapping. The emulator and catalog bridge stopped. Versions matched for 51 Develop headers, 168 lines across weeks 53, 1 and 2, and 206 products. No deployment, rules change or production access.

### Lost checkout responses

On 20 December 2026 both physical devices submitted one unit directly to checkoutW01Develop. Apply the [fault injection patch](../../../functions/test/w53-stock-lab/lost-response.patch) after direct-checkout.patch in disposable harnesses. The private loss-code file selects 202 or 200. On the first matching HTTP status each client stops before consuming the body and simulates a transport outage. The on command resumes the active retry loop. The lost and retried markers contain the trial, cart ID, status and attempt number. No tokens are included.

| Dropped body | Attempt dropped → recovered on both devices | iPhone 11 | Xiaomi |
| --- | --- | --- | --- |
| 202 queued | 1 → 2 | Accepted | Sold out |
| 200 final verdict | 2 → 3 | Sold out | Accepted |

While the clients displayed pending, Firestore already held the definitive results. Reconnect sent the same authenticated cart IDs. In each round, paths and exact update timestamps matched before and after retry for 11 documents (two commands, two headers, two verdicts, one line, one rejection, one movement, one balance and one product). The accepted order had one EUR 2.50 line, one debit of one unit and stock zero. The other header remained empty with its version-bound rejection. No new order or movement appeared on a second check.

Both accounts, trial trees, requests, builds, runner and USB mapping were removed. The emulator and local catalog bridge stopped. All 51 Develop headers, 168 lines across weeks 53, 1 and 2, and 206 products retained their original versions. No deployment, rules change or production access. This exercises automatic retries within the 120-second window on an open checkout screen. See [restart and timeout](#checkout-restart-and-timeout) for the subsequent trial.

### Checkout restart and timeout

On 20 December 2026 the physical iPhone 11 and Xiaomi used disposable builds with the [local response trace](../../../functions/test/w53-stock-lab/recovery-trace.patch) applied after lost-response.patch. It records only the trial, cart ID, HTTP status and attempt number inside the test app. The catalog and draft headers were local, while the two authenticated shoppers used the deployed Develop HTTPS endpoint and private Firestore trials. Each trial started with one unit. The harness suppressed response processing and simulated an outage inside checkout. The radios stayed connected.

**Process termination.** Drop the first 202 on both devices, check the two pending screens and the cloud verdicts, then terminate and relaunch both processes without clearing local drafts. Restore transport. Both clients returned to the catalog with only the original 202 recorded. Neither displayed the verdict automatically. The Xiaomi retained the unit. On iPhone the cart was empty, so we added the same item again. Tapping the checkout button returned HTTP 200 on the original authenticated cart IDs. The iPhone showed success and the Xiaomi showed sold out. This depends on the local draft still providing the same ID.

**Expired retry window.** Suppress the final HTTP 200 on attempt two on both phones. Wait 125 seconds after observing pending. Both retained the unit and displayed “El pedido no se puede realizar” alongside “Sin confirmación. Consulta el pedido antes de reintentar.” This was misleading for the accepted Xiaomi order. Restoring transport alone left both errors in place. After dismissing them and tapping checkout again, both received 200 on the same cart IDs on the first attempt. The iPhone showed sold out. The Xiaomi displayed success with a stale red error icon.

**Evidence and decision.** In each round the same 11 document paths and update timestamps survived the manual retry and a second read. Two commands and two draft headers yielded two verdicts, one EUR 2.50 line, one rejection, one debit from 1 to 0, one balance and one product. Both temporary accounts, trial trees, requests, builds, runner and USB mapping were removed. All 51 Develop headers, 168 lines in scope and 206 products retained their versions. No deployment or production access. Both builds, the UI runner, three local admission tests and Functions lint and build passed.

Keep real checkout gated. Persist the original pending checkout identity across process death. Resolve it on launch and reconnect before offering another purchase. Show an unknown state until a definitive verdict arrives and clear prior error styling on success. Test with the draft unavailable as well as with the original cart.

### Automatic checkout recovery

Apply [automatic-recovery.patch](../../../functions/test/w53-stock-lab/automatic-recovery.patch) after recovery-trace.patch to the disposable legacy builds only. This harness supports one fixed product, one unit, one authenticated checkout per device and private W01 trial. The local record contains the authenticated UID, trial, original cart ID and state. No password or token is added to it. Save pending before the first POST. After login, resolve the saved cart before showing the catalog. Only a matching trial, buyer, cart and cycle with a definitive verdict can replace pending. Keep the receipt for the same trial. Reject conflicting identities and carts.

The active checkout backs off from 800 ms to four seconds after 120 seconds. Continue displaying pending during the simulated outage. The elapsed marker identifies the trial that crossed the deadline. The harness must be in the foreground with a valid session. It does not schedule background execution or refresh an expired session.

1. Drop the first 202 on both devices, snapshot the two commands and nine associated documents, clear only the local emulator drafts, terminate both processes and reopen them. Keep checkout transport offline until both show pending. Restore transport without a checkout tap.
2. With a fresh trial and the other phone first, drop both final 200 responses. Wait at least 125 seconds after observing pending. Verify both elapsed markers and restore transport without dismissing or retrying.
3. For each device compare the recovered 200 trace with the original cart and cloud verdict. Compare the same 11 document paths and update times before and after each recovery. Require one accepted line, one rejection, one debit and zero remaining units per round. Remove all temporary resources.

**20 December 2026 · Develop HTTPS and physical phones.** The restart trial queued both requests before the first verdict. With the local drafts removed both processes restarted pending, then recovered the accepted iPhone order and the sold-out Xiaomi order automatically. In the second trial both were still pending at 125 seconds. Both elapsed markers matched. Reconnecting recovered sold out on iPhone (attempt 2 → 3) and accepted on Xiaomi (3 → 4). Another restart showed both saved results with unchanged HTTP traces. No checkout tap after initial submission in either trial.

All 11 versions matched in each round with one EUR 2.50 line, one rejection and one debit from 1 to 0. Both accounts, private trials, requests, builds, runner and USB mapping were removed. The local emulator and bridge stopped. Versions matched for 51 Develop headers, 168 lines in scope and 206 products. No deployment, rules change or production access. Both builds, physical UI runner, three local admission tests, Functions lint and build passed. The Android success dialog used error colors on device. Its subsequent INFO style compiled but was not reinstalled. These results cover simulated checkout transport loss with working authentication in disposable clients only.

### Offline launch and expired authentication

20 December 2026 · Physical iPhone 11 and Xiaomi. Apply [offline-session.patch](../../../functions/test/w53-stock-lab/offline-session.patch) after automatic-recovery.patch in disposable clients. The offline marker blocks sign-in and checkout inside these apps. Radios remained connected. Both rounds used the deployed Develop service, one fictitious unit, two temporary accounts and cleared emulator drafts. Both processes relaunched with “Sin conexión · Compra W01 pendiente de confirmación”. Neither offered checkout or showed a verdict while offline.

| Interrupted response | Session condition at restart | iPhone 11 | Xiaomi |
| --- | --- | --- | --- |
| 202 | Set expire to the current trial ID to exercise the local expiry decision. On reconnect both signed in again with their assigned UID. | Accepted | Sold out |
| 200 | Revoke only the two temporary Firebase sessions while offline. Both cached tokens received HTTP 401. One fresh login per device recovered the same cart. | Sold out | Accepted |

Both automatic recoveries returned HTTP 200 without a checkout tap. Each round preserved the original 11 document versions with one EUR 2.50 line, one rejection, one debit and zero stock. A second read confirmed this. No changes to the 51 Develop headers, 168 lines in scope or 206 products. Removed both temporary accounts, trials, commands, builds, runner and USB mapping. Stopped the local emulator and bridge. No deployment, rules change or production access.

The fixture uses injected test credentials for sign-in. Never ship this mechanism. Local expiry was simulated, server revocation was real. The endpoint requires recent authentication. Test the release authentication flow separately, including required user interaction, natural expiry, radio loss, and denied or changed identity. The recovered receipt view does not exercise the Android cart dialog styling. Builds, UI runner, patch reproduction and Functions lint/build passed. All three admission tests passed in a temporary copy using Auth emulator port 43277 because the CLI reported 53277 occupied.

### Real network loss and natural expiry

20 December 2026 · Physical iPhone 11 and Xiaomi, private Develop trials. Apply [natural-expiry.patch](../../../functions/test/w53-stock-lab/natural-expiry.patch) after offline-session.patch. The harness holds the first selected response until process termination. The operator then enables airplane mode with Wi-Fi off on both phones. Clear local emulator drafts and restart the processes via USB. No injected connectivity errors, fake expiry flags, clock changes or revocations. iOS returned -1009 and Android UnknownHostException. Timing below uses Madrid time.

| Test | Result on reconnect | Server evidence |
| --- | --- | --- |
| Brief outage after 202 | Both recovered automatically with the original cart and HTTP 200 | iPhone accepted, Xiaomi sold out |
| Outage past natural expiry after 200 | Both received 401, signed in again and received 403 for the original cart. Neither recovered the decision. | Xiaomi accepted, iPhone sold out |

Firebase reported 3,600 seconds at 17:21:26 and 17:21:35. The second marker expired at 17:41:23.984. Both devices were still offline at 18:22:12. New sessions were issued at 18:23:58 and 18:23:59. The [checkout handler](../../../functions/w53-develop/checkout.cjs) requires authentication within 30 minutes and rejects an expired marker before reading an existing result. Reauthentication succeeded but could not reopen the 20-minute fixture. Android asked the user to sign in again despite successful login. The iPhone trace reached the corresponding blocked state. Xcode lost its connection during the first reconnect. The runner was restarted and stopped before the long outage. Final iPhone outcomes were verified by app traces and server records, without a fresh screenshot.

All 11 paths and update timestamps remained identical in each trial. Each had two draft headers, one EUR 2.50 line, one rejection, one debit from 1 to 0 and no duplicates. Cleanup verified both accounts, trial trees, requests, builds, runner and USB mapping removed. Local emulators and bridge stopped. Versions matched for 51 Develop headers, 168 lines in scope and 206 products. No deployment, rules change or production access. Both builds, patch reproduction, Functions lint and build, and three local admission tests (Auth port 43277) passed.

**Follow-up tested [below](#authenticated-verdict-lookup-after-closing).** Test an authenticated read-only lookup of a previously committed verdict after admission expires. Require matching account, membership, cycle, request and cart. Never admit a new purchase, extend the write window or expose another account's result. Keep an unresolved order pending without prompting another purchase or repeated login. These tests cover disposable clients with test credentials only.

### Authenticated verdict lookup after closing

20 December 2026 · Deployed only lookupW01Develop in europe-west1. The [handler](../../../functions/w53-develop/checkout.cjs) accepts a POST with trial and cartId only. It checks a recent non-revoked Firebase password session, the server-assigned buyer, active membership, header version, original command, cycle and immutable verdict with its line or rejection. The Firestore transaction is read-only. An absent command returns 404, a pending command returns 202 and inconsistent evidence returns 409. Admission expiry still blocks the purchase route. Recovery requires the original private trial records to remain available.

Apply [lookup-recovery.patch](../../../functions/test/w53-stock-lab/lookup-recovery.patch) after natural-expiry.patch to the disposable clients. Only the initial submission uses checkoutW01Develop. Follow-up requests use lookupW01Develop. Both phones held the initial 202. The private 20-minute window expired naturally at 19:55:19 Madrid. Clear local emulator drafts and restart both apps. The iPhone 11 recovered sold out and the Xiaomi recovered accepted with HTTP 200 on their original cart IDs, verified on screen and by route traces. No new checkout tap. Both original requests had arrived before the first verdict. All 11 paths and versions matched before and after the lookups, including one EUR 2.50 line, one rejection and one debit from 1 to 0.

In Develop the endpoint denied unauthenticated access, purchase payloads, the other buyer's cart and missing commands without creating a request. The [emulator suite](../../../functions/test/w53-stock-lab/mobile-admission.test.cjs) additionally denied the closed purchase route, inactive members and missing proofs. Three admission tests passed. Functions lint and build, both mobile builds, UI runner and patch reproduction passed. The wider Develop suite passed 44 tests and skipped eight conditional cases. Both accounts, private trial, commands, builds, runner and USB mapping were removed. The emulator and bridge stopped. Versions matched for 51 Develop headers, 168 lines in scope and 206 products. No rules changes or production access.

Scope is the closed Develop trial with valid cached sessions. See [the repeat with natural expiry](#long-outage-with-authenticated-lookup) for the combined scenario.

### Long outage with authenticated lookup

20–21 December 2026 · Europe/Madrid. The physical iPhone 11 and Xiaomi ran the same disposable [lookup clients](../../../functions/test/w53-stock-lab/lookup-recovery.patch) against the deployed Develop services. Both held the initial HTTP 200 before decoding. The operator enabled airplane mode and disabled Wi-Fi. We removed local emulator drafts and restarted both processes over USB. At 22:49:51 both had pending carts and real network errors (iOS -1009, Android UnknownHostException). The private window closed at 23:02:11. Both 3,600-second tokens expired naturally by 23:42:24. Both devices were still offline at 23:50:05, after 3,614 seconds of measured outage. No clock changes, simulated expiry or revocation.

| Device | New session | Recovery on the original cart |
| --- | --- | --- |
| Xiaomi | 00:01:19 | 401, automatic login, lookupW01Develop 200, accepted |
| iPhone 11 | 00:01:24 | 401, automatic login, lookupW01Develop 200, sold out |

No second checkout tap. We verified route, cart ID, session timestamps, verdict and cloud evidence twice. The Xiaomi displayed success. The iPhone verdict was verified from the application trace without a post-recovery screenshot. All 11 paths and update times matched the pre-outage snapshot. Two existing headers yielded one EUR 2.50 line, one rejection and one debit from one to zero. No additional command, order, line or movement appeared. Both accounts, temporary data, builds, runner and USB mapping were removed. The emulator and bridge stopped. All 51 Develop headers, 168 lines in scope and 206 products retained their versions. No deployment, rule change or production access.

This closes the combined outage and natural expiry test for the private trial with test credentials. Release authentication, user interaction and distribution clients remain separate gates.

### Distribution client preflight

21 December 2026 · Local inspection, with no production access. The existing iPhone apps use com.plusprojects.Reguerta and com.plusprojects.Reguerta.debug (0.3.0 build 1). The Xiaomi has com.reguerta.user.debug (0.3.0.1). Neither the native Regüerta+ source trees nor the inspected Android Release APK (0.3.0.1) and November legacy production iOS archive contain the W01 trial endpoints. The prior [lookup patch](../../../functions/test/w53-stock-lab/lookup-recovery.patch) targets disposable clients and is not distribution evidence.

Release defaults to production in the [iOS environment store](../../../ios/Reguerta/Reguerta/Data/Firestore/RuntimeSessionEnvironmentStore.swift) and [Android environment router](../../../android/Reguerta/app/src/main/java/com/reguerta/user/data/firestore/ReguertaFirestorePath.kt). Reviewer routing first reads the production configuration in [resolveRequestEnvironmentForIdentity](../../../functions/src/index.ts). This rules out using that path for a Develop-only test. The local signing inventory contains an Apple Development identity. A development-signed optimized build would not establish TestFlight distribution.

## Internal Release W01

21 December 2026 · HU-091 · [Isolated build instructions and entry screens](../../../functions/test/w53-stock-lab/release-internal/README.md).
The iPhone 11 (0.3.0 build 1, local development signature) and Xiaomi (0.3.0.1 code 37, temporary signing key) used Release builds with distinct .w01rc identifiers. The screens replaced normal startup, used native FirebaseAuthSessionProvider with two temporary verified identities and confined checkout to one private Develop trial. The ordinary store builds, member routing and notification setup remain outside this evidence.

Both devices displayed pending after HTTP 202. The requests arrived 23 ms apart before either verdict. Firestore accepted the Xiaomi cart and rejected the iPhone cart for insufficient stock. There was one line for €2.50, one debit from 1 to 0 and one rejection receipt. Captured the versions of 11 documents before restarting.

SwiftLint passed (487 files). Android lintDebug passed. With repository fixtures, 479/480 Android Debug tests passed in staging. The remaining test requires the normal messaging manifest flag, omitted intentionally in this isolated app. All 480 passed on the unchanged Android project. Standard UI suites exercise different entry points.

After the private 20-minute window expired naturally, both processes restarted without another credential transfer. Each restored its native session and received HTTP 200 from lookupW01Develop for its original cart. The Xiaomi displayed confirmation for €2.50 and the iPhone reported sold out. Two subsequent checks found identical versions for all 11 documents. This run exercised expired admission with valid sessions. It did not repeat the one-hour token-expiry test.

Cleanup verified both temporary accounts absent, both .w01rc installs removed, trial and request queues empty and the temporary Android key removed. Develop versions matched for 51 headers and 168 lines across weeks 53, 1 and 2, and all 206 products. No deployment, publication or production access.

## Develop W01 ordinary cart

21 December 2026 · HU-091 · [Internal staging and cleanup](../../../functions/test/w53-stock-lab/release-internal/README.md).
The internal entry points now mount MyOrderRouteView and MyOrderRoute, with local members, one apple, the 9 January Madrid calendar and native Firebase sessions. The ordinary cart validates the selection before handing it to the private Develop reservation path. An outstanding request locks the cart, and the persisted UID, week, product, quantity, trial and cart ID bind recovery to its original purchase. Store builds do not inject the Develop callback.

The first run exposed a missing ReguertaTheme wrapper on iOS. It was removed with no requests, lines or debit. The corrected build opened successfully. In the replacement trial the Xiaomi restored its unsent draft. Both phones submitted from the ordinary cart, reported pending (HTTP 202) and reached Firebase 340 ms apart before the first verdict. One iPhone line for €2.50, one debit from 1 to 0 and one Xiaomi rejection receipt were recorded.

QA on staged copies of the worktree: 480 Android unit tests passed, lintDebug completed with 0 errors, 153 warnings and 2 hints. The three HomeDashboardRecoveryTest cases ran on an isolated API 35 emulator. The complete connected suite was not run on the Xiaomi to preserve its existing Debug installation. On iPhone 17 simulator iOS 26.5, 885 unit tests passed, one shift emulator test skipped and four UI smoke tests passed. Two checkout fixtures previously used a producer-only Thursday. Purchases now run on Friday with separate checks for Thursday rejection and no ordinary submission or premature confirmation for a pending W01 reservation.

After natural admission expiry at 10:23:48 Madrid, both processes restarted twice without bootstrap credentials. Each lookup returned HTTP 200 for its original cart, accepted on iPhone and sold out on Xiaomi. The Xiaomi displayed the rejection alongside a disabled checkout button and the original €2.50 draft total. That total is not an accepted order. The 11 versions matched before restart, after each restart and before cleanup. Both temporary accounts, trials, requests, installations and temporary signing key were removed. All 51 Develop order headers and 168 lines in weeks 53, 1 and 2, and all 206 products retained their original versions. No publication, production access or deployment. Full member navigation, real catalog routing, token expiry and general multi-item reservations were outside this test.

## Develop W01 member journey

21 December 2026 · HU-091. Both platforms replace a verified out-of-stock draft with a rejection and €0.00 payable. No checkout action or draft total remains. The [internal copies](../../../functions/test/w53-stock-lab/release-internal/README.md) use the normal login forms, native Firebase sign-in, member resolution, Firestore catalog and ordering visibility filters. Only the local trial apple is selectable. No external product images are loaded.

Focused rejection tests passed on iOS 26.5 and Android API 35. Android passed 480 unit tests, lintDebug (0 errors, 153 warnings, 2 hints) and four targeted instrumentation checks. The existing Xiaomi Debug installation was preserved. iOS passed 885 unit tests and four UI smoke journeys with one emulator-dependent shift test skipped.

The two new non-admin trial members synchronized to memberDirectory. On both phones Firebase Authentication succeeded but resolveAuthorizedMember denied admission before checkout. The deployed Develop resolver requires the fixed roster of 49 members even with a valid auth link and active profile. A new directory entry alone does not grant authorization. No checkout window was opened for this failed attempt.

Both temporary accounts, users and links were removed and both automatic directory removals verified. The baseline matched. Two existing testers were then approved. One verified account already had a unique active member record but no UID or link. After separate approval, a guarded permanent Develop transaction set only authUid on that record and created the corresponding authLinks entry. Roles were preserved. The post-link baseline includes 49 users, 24 links and 43 directory profiles.

Both internal Release builds resolved existing members via the deployed service and displayed 101 eligible products from 272 Develop products for simulated Saturday 9 January. The ordinary validation initially blocked the private apple because the shared catalog included a required eco-basket. No request reached Firebase. Android displayed the missing commitment. On iOS the isolated entry point lacked the HomeShell alert host. A separate local Release build now presents the route's dialog directly. This alert-only follow-up was not installed during the timed trial.

The two updated copies kept the shared inventory browse-only and scoped order validation to the private apple. They did not waive, submit or exercise real eco-basket commitments. The two original carts returned HTTP 202. Both requests arrived before the first verdict, 45 ms apart. Xiaomi accepted, iPhone sold out. One line for €2.50, one debit from 1 to 0 and one rejection receipt.

After the private window closed naturally at 11:21:12 Madrid, both processes restarted without another credential transfer. Each received HTTP 200 on its original cart and signed out locally. The Xiaomi displayed €2.50 confirmed. The tester verified on the iPhone that rejection showed €0.00 payable and neither the draft total nor a submit button. All 11 trial versions matched before and after the lookups. Cleanup verified no trial or request documents, private login files, temporary signing keys or internal installations remained. Versions matched the post-link baseline for the six shared Plus collections (including 2,014 orders and 8,890 lines), 51 legacy headers and 168 lines for weeks 53, 1 and 2, and all 206 legacy products. No production access, deployment or publication.

## Develop W01 Home and eco-basket

21 December 2026 · HU-091. Updated only checkoutW01Develop and lookupW01Develop in europe-west1. Both rejected anonymous requests with HTTP 401. The [trial handler](../../../functions/w53-develop/checkout.cjs) accepts the three-line pickup cart only for the corresponding private recipe. The original apple-only trial remains separate. Lookup verifies all three original lines or a single whole-order rejection. All four [emulator cases](../../../functions/test/w53-stock-lab/mobile-admission.test.cjs) passed, including invalid quantities, missing basket, repeated submission and delivery, admission expiry and a missing line during lookup.

The [internal Release copies](../../../functions/test/w53-stock-lab/release-internal/README.md) on iPhone 11 and Xiaomi used linked members with weekly commitments. The Home weekly card used a simulated W01 summary. Both participants navigated to My order with 101 visible Develop products and three selectable fixtures. At €5, the tester confirmed the missing basket dialog on both devices, including the iOS presentation previously untested. Neither request existed before provisioning the round. The shared catalog was read-only. Checkout validation used the private inventory and the member commitment, with no live purchase or waiver.

With pickup selected, both submissions returned HTTP 202. The requests arrived 481 ms apart, both before the first verdict. Xiaomi received the only complete order (€17). iPhone received a whole-cart rejection with no lines or stock changes. Each accepted line and debit shared the acceptance timestamp.

| Trial product | Quantity | Subtotal | Opening | Remaining | Debits |
| --- | ---: | ---: | ---: | ---: | ---: |
| Apple | 1 | €2.50 | 1 | 0 | 1 |
| Pear | 2 | €2.50 | 4 | 2 | 1 |
| Eco-basket | 1 | €12.00 | 2 | 1 | 1 |

The 20-minute window expired naturally at 11:54:57 Madrid. Relaunching each process recovered HTTP 200 on its original cart through lookupW01Develop and signed out locally. The Xiaomi displayed the €17 confirmation and quantities. The iPhone recorded the sold-out verdict. All 19 checked document versions matched before and after the lookups. Cleanup removed the trial, requests, internal installations, USB input files and disposable signing key. Version fingerprints matched for the six shared Plus collections and the same legacy scope as the linked member trial above. No production access or publication.

Functions lint and build passed. The Develop unit suite passed 44 with eight skipped. Separate regression checks on matching app sources passed Android unit and lint tasks (480 cached tests), iOS fast-unit (885 passed, one skipped) and ui-smoke (four passed, iPhone 17 simulator, iOS 26.5). The physical Release exercise covers the internal entry points only. Full shell navigation, Android contrast and waiver handling remain separate checks.

## Develop W01 paid waiver

21 December 2026 · HU-091. [HU-002](../../orders/hu-002-validate-commitments-on-confirm/spec.md) keeps the eco-basket payable for either choice. The approved private trial also required zero physical allocation for a waiver. Only checkoutW01Develop, reserveW01Develop and lookupW01Develop were updated in europe-west1. Both HTTPS routes rejected unauthenticated requests (401). The private trial marker, submitted choice, accepted line and original cart must agree. The waiver exception in [reserve.cjs](../../../functions/w53-develop/reserve.cjs) requires an explicit private waiver marker and the exact fixture cart.

The [internal Release clients](../../../functions/test/w53-stock-lab/release-internal/README.md) opened the catalog from Home. Both testers selected No recoger and confirmed €17 before submission. Both submissions returned HTTP 202. They arrived 57 ms apart before the first verdict. Only the Xiaomi order was accepted. The iPhone received a whole-order rejection for the last apple. Neither a partial line nor a second waiver was created.

| Accepted line | Billed | Physical balance | Debit entries |
| --- | ---: | ---: | ---: |
| 1 apple | €2.50 | 1 → 0 | 1 |
| 2 pears | €2.50 | 4 → 2 | 1 |
| 1 paid waiver | €12.00 | 2 → 2 | 0 |

The basket line stored `ecoBasketOptionAtOrder = no_pickup` at acceptance. Both basket product and balance versions matched their creation times. Five emulator tests passed, including repeated events, pickup and waiver stock, wrong choice and refusal to confirm when evidence is missing. Functions lint, build and the Develop unit suite passed (44 passed, eight skipped).

At 12:30:46 Madrid the 20-minute trial closed naturally. Both clients restarted and recovered HTTP 200 on their original cart IDs, validated the waiver choice and signed out locally. Xiaomi displayed €17 confirmed with €12 included for the uncollected basket. The iPhone validated the zero-payable rejection. All 18 checked document versions matched before and after the lookups. Cleanup verified zero trial and request documents and removed the private inputs, disposable key and both internal installations. The same shared Develop version fingerprints as the pickup trial matched. No production access or publication. Acceptance on iOS was exercised in the emulator scenario only, not as the winning physical device.

### iPhone acceptance after closing

21 December 2026 · The same signed internal clients ran a new private Develop trial with both carts set to No recoger. This was an ordered replay. The first read confirmed the iPhone's acceptance and the absence of an Android request. The Xiaomi submitted 69.782 seconds after the iPhone. The only accepted order had one apple (€2.50), two pears (€2.50) and one paid waiver (€12). Apple stock went from 1 to 0 and pear stock from 4 to 2 with one debit each. Both baskets remained available with unchanged product and balance versions. The rejected cart had no lines.

The trial expired naturally at 13:01:21 Madrid. After relaunch, both original cart IDs returned HTTP 200 through lookupW01Develop. The iPhone validated the €17 acceptance and no_pickup. Xiaomi displayed €0 payable with no reservation. Both sessions signed out locally. All 18 checked document versions matched before and after recovery.

The iPhone result was verified through its internal state after amount and choice checks. The final iOS text was not independently confirmed visually. Cleanup removed the trial, USB inputs and both internal copies. Shared Develop version fingerprints matched the baseline. No deployments, account changes or production access.

### iPhone visual confirmation

21 December 2026 · A single-participant Develop trial on the physical iPhone 11 used the same internal Release build. After natural expiry at 13:31:02 Madrid, relaunch recovered the original cart through lookupW01Develop (HTTP 200). The 828 × 1792 screenshot showed the complete two-line message under “Mi pedido · W01 · DEVELOP” with no truncation or submit button.

> Compra confirmada · 17,00 € · 1 manzana, 2 peras ·
> Ecocesta sin recoger · 12,00 € incluidos

One apple and two pears were debited once. Both baskets remained available. The 14 checked document versions matched before and after recovery. Cleanup removed the trial, USB input and internal copy. Shared Develop version fingerprints matched. No deployment or production access. Private screenshot retained locally as confirmacion.png (SHA-256 `8d2b9aaa585a24d2b53f17b9de73eee33938318d5d2d360a5e8e291b78d1549a`).

## Xiaomi Android contrast

21 December 2026 · The [Android theme](../../../android/Reguerta/app/src/main/java/com/reguerta/user/ui/theme/Color.kt) uses a lighter green for dark primary actions. The Home subtitle now uses opaque content in both modes. Its previous 78% opacity yielded 4.05:1 in dark and 4.39:1 in light. Catalog commitment badges use surface text. The selected basket action uses a solid fill, contrasting text and a checkmark. The internal W01 client separates confirmation, total, basket choice and diagnostic details.

The physical Xiaomi ran the internal Release client in dark mode (1080 × 2400). The linked participant opened Home and My order with 101 visible Develop products. The shared catalog was read-only. These are representative sRGB text and background pairs from the rendered palette, not a full accessibility audit.

| Surface | Foreground | Background | Ratio |
| --- | --- | --- | ---: |
| Home action | #0F1D0D | #98D263 | 9.76:1 |
| Catalog producer heading | #98D263 | #182A19 | 8.48:1 |
| Product names and prices | #D1E1D1 | #24381A | 9.30:1 |
| Low stock label | #FFAA70 | #24381A | 6.79:1 |
| Cart total | #98D263 | #0F1D0D | 9.76:1 |
| Selected No recoger and submit button | #0F1D0D | #98D263 | 9.76:1 |

Android unit tests (481) and lint passed. The API 35 emulator exposed a drawer test that assumed two entries were already visible on a short screen. Scrolling to them before asserting visibility fixed the test. The instrumentation suite passed on both 720 × 1280 light and 1080 × 2400 dark (25 tests per run via AndroidJUnitRunner on the isolated emulator). Physical checks used the internal APK only.

After natural closure at 14:27:50 Madrid, a cold launch returned HTTP 200 on the same cart. The confirmation showed €17 at 9.76:1, plus the item counts and the included €12 waiver at 12.81:1. One apple and two pears were debited once, with both baskets untouched. All 14 checked versions matched across recovery. The private round, USB input, temporary signing key and internal installation were removed. The shared Develop fingerprints matched. The four screenshots remain private. No deployment, publication or production access. The confirmation layout belongs to the W01 harness. Full distribution navigation remains outstanding.

## W01 Home navigation in two themes

On 23 December 2026 two signed internal Release clients used the usual Home shell, My order, catalog search and header cart on an iPhone 11 and a Xiaomi. The clients used linked Develop sessions, 101 visible products and an isolated order date of 9 January 2027. The following delivery week shown on Home is W02. The test used separate stock per device in each round. It does not test competition for one shared unit.

The initial iOS tap on My order failed because the internal shell had not applied the session transition for product freshness. Applying that transition restored navigation. The dark build also clipped scrolling content below the test header. The Xiaomi needed a second USB transfer of the sign-in configuration. Its selected waiver label was shortened to “No reco…” next to the check mark. The sticky catalog header could partially obscure a scrolled row. Check these layouts before distribution.

- Light, pickup. After the private windows closed at 07:42:12 and 07:42:15 Madrid, each cold launch recovered the original €17 decision via HTTP 200. One apple, two pears and one basket reduced the respective balances from 1, 4 and 2 to 0, 2 and 1. All 15 document versions per device matched across recovery.
- Dark, waiver. Both phones showed four units and €17. Each accepted order included €5 of fruit and the €12 paid commitment. The balances were 0 apples, 2 pears and 2 baskets. Neither the basket stock nor its balance had been updated.
  After natural closure at 08:05:50 and 08:05:52 Madrid, both cold launches recovered the same cart identifiers via HTTP 200. Each confirmation displayed €17 and the €12 waiver. All 14 versions per cart matched, with no second order or debit.

The two trials used private Develop fixtures and a local freshness snapshot. They did not exercise live invalidation, other Home destinations, pickup in dark mode or waiver in light mode. Internal confirmation screens are specific to the test clients. Store builds remain unverified.

Focused iOS fast-unit (885 passed, one skipped) and UI smoke (four passed) ran on iPhone 17, iOS 26.5. Android debug unit tests and lint succeeded with cached tasks. The physical checks used the signed internal clients. Both installations and private rounds were removed. The request and trial collections were empty and the shared Develop version fingerprints matched the baseline. Screenshots remain local. No deployment, publication or production access.

## Xiaomi catalog and waiver layout

On 23 December 2026 the Android cart reduced the option buttons' horizontal inset to 8 dp and allowed centered wrapping. The Xiaomi displayed the complete selected “No recoger” label on one line beside the check mark in both themes. Switching themes preserved all four units and the €17 total. The signed internal Develop client disabled submission for this review. No checkout window was required.

The initial Android catalog trial placed each producer heading in the list as a normal item. This lost the pinned behavior expected from iOS and was superseded after device review. The Android QA copy matched the source tree. All 481 unit tests passed and lint completed with 0 errors, 153 warnings and 2 hints. The API 35 emulator ran 25 instrumentation tests in each theme via AndroidJUnitRunner. Only the internal client was installed on the physical phone.

In both themes the trial heading was above the first quantity controls and scrolled out of view with the list. The apple and pear controls were clear. Scrolling back revealed the heading above the basket. The separate floating search bar can still cover part of the lowest visible row at some offsets. This check covered the producer heading only. No production access or deployment.

### Pinned producer headings on Android

The revised catalog keeps free scrolling and pins the current producer until the next group, as on iOS. The header uses the card width without the previous negative horizontal offset. Only the background uses 78% opacity. A partially scrolled card can pass behind the heading and remain faintly visible. The client does not snap to whole cards.

The Xiaomi showed 44 px (16 dp) on both sides of the header in light and dark modes. The tester accepted the legibility of the producer and the faint basket text underneath in both modes. All 481 unit tests and 25 instrumentation tests per theme passed again. Lint reported 0 errors, 152 warnings and 2 hints. The internal Develop copy was removed after the review. No orders were submitted.

## Xiaomi floating catalog search

On 23 December 2026 the tester chose a floating search field with free scrolling. The list can move behind the field. Its bottom content padding includes the measured field, bottom offset, navigation inset and 16 dp of clearance so the final card can scroll fully above the field. There is no separate footer background.

On the Xiaomi at 440 dpi the unfiltered Develop catalog ended with the 1 kg banana card. The full card, €4.00/kg and 16 units remained visible in both themes at the end of the list. The card ended at the same position in both screenshots. The internal client disabled order submission and limited editing to trial products. No checkout or product changes were tested. The client was removed. All 481 Android unit tests and 25 instrumentation tests per theme passed on the final revision. Lint reported 0 errors, 152 warnings and 2 hints. No production access or deployment.

## Internal Release appearance matrix

23 December 2026. The ordinary Release clients still default to production and do not include the Develop checkout or lookup. The reviewer path first reads production configuration. The physical checks used separately signed Develop-only clients with the current Android layout and native authentication. These are not store builds. Theme is independent of the eco-basket choice and persists for the lookup after a cold launch. Only a verified verdict clears the pending file. The trial clock simulates W01 and each phone uses its own private inventory with a real 20-minute admission window.

| Theme | Choice | iPhone 11 | Xiaomi | Evidence after closure |
| --- | --- | --- | --- | --- |
| Light | Pickup | €17 | €17 | At 09:15 Madrid both original carts returned HTTP 200 with pickup. Each had one order and three lines. Apple, pear and basket balances were 0, 2 and 1. All 15 versions per cart matched. Both fixtures and requests were removed. |
| Light | Paid waiver | €17 | €17 | After 10:14:21 Madrid each cart returned HTTP 200 with the €12 waiver. Apple and pear balances were 0 and 2. Both physical baskets were untouched. All 14 versions matched per device. Both fixtures and requests were removed. |
| Dark | Pickup | €17 | €17 | At 10:56 Madrid both original carts returned HTTP 200 after closing. Three lines and three single stock debits per order, no visual grape. Balances 0, 2 and 1. All 15 versions per device matched. Trial data removed. |
| Light (repeat) | Paid waiver | €17 | €17 | At 11:25 Madrid both original carts returned HTTP 200 after closing, with 14 unchanged versions each and no physical basket debit. A prior pickup attempt was stopped before submission. The screenshots showed light mode, so this run did not count for dark coverage. Both fixtures and requests were removed. |
| Dark | Paid waiver | €17 | €17 | At 13:22 Madrid both pending screens and recovered confirmations were dark. Both original carts returned HTTP 200 with €12 included. All 14 versions matched per phone. Both basket balances stayed at 2. Trial data removed. |

Across five rounds, ten independent private purchases yielded ten orders. Each recovered the original cart after a cold start. The private €1 grape made four distinct cards for visual inspection only. Both clients excluded it from submissions. The Xiaomi restored draft selections from local preferences between trials. The iOS trial uses an in-memory draft store. The persisted pending checkout is separate from the draft on each platform.

The staged clients were rebuilt during this session. They moved gesture spacing from the lists to the floating controls, extended the background and adjusted shadows. The Xiaomi also needed a transparent navigation bar in light mode. Physical review covered the catalog and cart on both phones. Final staging reproduced the tested sources. At the time of this matrix the changes were confined to the [internal harness](../../../functions/test/w53-stock-lab/release-internal/README.md). The four combinations were not run on one unchanged binary.

Both test installations were removed. The private trial and request collections were empty. Develop order, line, product, profile, link and user version fingerprints matched the baseline. No release was published, no backend changes were deployed and no production service was accessed. Store signing, distribution routing and the shipping checkout still require separate verification.

## Standard Develop catalog and cart

On 23 December the ordinary Debug clients inherited the floating checkout spacing and softer shadow. The iOS order route measures the bottom inset before extending under the home indicator. Android uses a transparent navigation bar, matches icon contrast to the app theme and reserves the measured footer height at the end of the list. Internal staging now reuses the app layout. Both existing Develop installations were upgraded in place. This check covers presentation only and does not enable W01 checkout.

Android passed 481 unit tests and 25 instrumentation tests per appearance on an isolated offline emulator. Lint reported 0 errors, 152 warnings and 2 hints. The iPhone 17 simulator on iOS 26.5 passed 885 fast tests and 4 UI smoke tests. One shift emulator test was skipped.

The iPhone 11 and Xiaomi used Saturday 26 December locally. At the time Android hid the clock with the impersonation controls, so only its debug app clock preference was set over USB. The initial Xiaomi version check recovered after joining Wi-Fi. Both devices showed the full final banana card above the floating search field and the last cart quantity and controls above checkout in light and dark modes. With five cart lines, the scrolling card reached the bottom row in both themes on each device. The light theme screenshots showed no white navigation strip. No order was submitted. This does not replace the distribution matrix.

## Android Develop test clock

The clock now appears under General, below Appearance. The Debug build and active Develop environment are both required for the controls and local override. Impersonation remains disabled. No role change is required. “Now” sets a fixed timestamp, while “Reset” removes the override and resumes the device clock.

On 23 December 2026 the Xiaomi initially reported the real date with no stored override. Three taps on “+1 day” opened the catalog for Saturday 26 December while Android still showed Wednesday 23 December. The app stored the override through Settings. USB checks only read the preference. The offline emulator passed 27 instrumented tests, including the two new Settings cases. All 482 unit tests passed and lint reported no errors.

Reset cleared the stored value (empty preferences map) and restored the Wednesday order summary. No checkout was submitted.

## iOS Develop test clock

The clock is a separate General setting under Appearance. The live app requires a Debug build and an active Develop environment for simulated time. Changing the clock does not select another member. The existing impersonation controls retain their own visibility condition.

On 23 December 2026 the iPhone 17 simulator on iOS 26.5 passed 886 fast tests and 4 UI smoke tests. One shift emulator test was skipped. Preview and UI test graphs advanced one day and reset with impersonation disabled. A disabled clock ignored seeded and stored dates and rejected changes.

On the iPhone 11, the existing Develop app was upgraded in place. The clock started disabled. Advancing three days opened the Saturday 26 December catalog. Its existing cart badge showed 5 and was left untouched. Reset restored the Wednesday summary with no previous order. No member switch, checkout or production access was needed.
