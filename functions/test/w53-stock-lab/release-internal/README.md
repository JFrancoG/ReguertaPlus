# Internal W01 Release exercise

Use a fresh private staging directory outside both checkouts. Set B to its
absolute path and M to a local Reguerta checkout with the Debug Firebase
configuration. Run `python3 prepare.py` from this folder. Source comes from
the worktree containing this script. Keep the staging directory out of Git.

* Build the staged iOS project with the Reguerta-Production scheme, Release
  configuration, a local development signature and the physical device as
  destination. Verify the bundle ends in .w01rc and the embedded Firebase
  configuration comes from Debug. Never archive or upload these candidates.
* In the staged Android directory provide keystore.properties with storeFile,
  storePassword, keyAlias and keyPassword for a disposable internal key. Run
  `./gradlew :app:assembleRelease` and verify the APK signature and package
  com.reguerta.user.w01rc. Never use a store key.
* The internal entry points use AuthLoginRouteView and LoginRoute, native
  Firebase sign-in, resolveAuthorizedMember with explicit Develop routing,
  the non-admin member directory and Firestore product repositories.
  Use two distinct consenting testers already linked and admitted by
  the deployed Develop roster. Check verified email, password provider,
  active membership and UID link before testing. No new links or roles.
* The order catalog uses the 9 January 2027 calendar and normal visibility
  and producer parity filters. Remote images are disabled. Only the three private checkout items
  and a local €1 grape for layout checks are selectable. With all four
  product types the sample cart totals €18. Remove the grape before
  checkout. Both clients refuse to submit it. Check that no shared product uses their IDs. Both participants
  must have an active weekly eco-basket commitment. No real purchase is
  allowed. The server uses real expiry times.
* Via USB supply a one-use JSON object with trial, uid, member and email to
  tmp/w01-input.json in the iOS app container or via adb shell -T content write
  --uri content://com.reguerta.user.w01rc.input/login on Android (stdin).
  Never transfer passwords. Each tester enters their own password in the app. Check both counts.
  From Home, open My order. Add one apple and two pears and attempt checkout.
  Verify the missing basket warning and zero submissions on both phones.
  For pickup, use `fixture(db, trial, people, true)` and select Recoger.
  For a paid waiver, add `"eco":"no_pickup"` to both USB inputs and use
  `fixture(db, trial, people, "no_pickup")`. Choose No recoger in the cart.
  Call prepare(1) once. Use the same mode for cleanup. Submit once per
  device at €17 in either mode. The optional Develop checkout takes
  over only after cart validation. Pending carts may only query by their
  original identifiers. Sign out locally after the first verified verdict.
  Preserve the pending state until admission expires, then restart both processes.
* Compare cart IDs, verdicts and document versions against the pre-restart
  snapshot. Expect three lines in one accepted order, one whole-cart
  rejection and one debit per physical product. Apple and pear balances
  must be 0 and 2. Pickup leaves one basket. A paid waiver leaves both
  baskets with unchanged balance and product versions and no basket debit.
  Verify the €12 line carries `ecoBasketOptionAtOrder: no_pickup` only for
  the accepted waiver. Both queries must recover the submitted choice.
  Verify baseline Develop orders, lines and products. Remove
  trial documents, both installations, private bootstrap files and signing key.
  Preserve existing accounts, links and profiles.
  A failed lookup must stay unconfirmed. Never resubmit the purchase.

A verified rejection replaces the cart with a zero amount and no checkout
action. Pending and failed queries must never be treated as rejections.
The internal entry points use HomeShellView and HomeRoute, the dashboard,
My order and the standard cart action in the header. Each trial uses the
authenticated Develop catalog snapshot with a simulated W01 clock. Home data
outside the order flow and freshness metadata are local. Set the optional USB
field `dark` to true or false independently of the basket choice. Without
it the pickup defaults to light and the waiver defaults to dark.
Use the internal theme button before checkout for visual comparison.
The pending receipt stores the choice and current theme for cold launch. For two successful
receipts per choice, provision separate one-participant fixtures and check
each independently. Only a verified verdict clears the local pending file.
Transfer fresh one-use inputs for the next round and relaunch the clients.
These builds do not validate unrelated destinations, store signing, remote
freshness changes, push registration, seasonal commitments or live checkout.

For the focused simulator check, use a disposable Debug test copy. Mount
RejectedCartView(productName: "Manzana de ensayo") inside ReguertaTheme as its
only root, copy RejectedCartUITests.swift to ReguertaUITests and select only
RejectedCartUITests/testRejection in the temporary UI test plan. Never replace
the regular entry point or test plan in the worktree.
