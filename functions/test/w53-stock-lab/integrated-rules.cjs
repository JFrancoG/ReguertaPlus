"use strict";
const {candidate} = require("../w53-calendar-lab/candidate.cjs");
// Reuse the calendar predicate. Only the producer fixture signs in to local Auth.
// Only this disposable localhost project permits the separate legacy stock transaction.
const source = candidate("strict", true);
const fragment = source.slice(source.indexOf("function nowAtServer"), source.indexOf("function catalogOwner"));
if (!fragment.includes("function orderWrite") || fragment.includes("request.time")) throw Error("Window drift");
const reopening = process.argv[2] === "reopen";
const atomic = process.argv[2] === "atomic";
const lastUnit = atomic || process.argv[2] === "last-unit";
const lease = process.argv[2] === "lease";
const allowCheckout = lease || lastUnit || process.argv[2] === "portal-stock";
const portal = allowCheckout || process.argv[2] === "portal";
const producer = process.argv[2] === "producer";
const ledger = producer || process.argv[2] === "ledger";
const gate = "window().key == '2027-W01' && window().receiptsOnly == true && ";
const permission = portal ? gate : ledger ? gate : reopening ?
  "window().key == '2027-W01' && window().allowStock == false && " +
  "get(/databases/$(database)/documents/develop/reopenApproval).data.ready == true &&" : "";
// Disposable buyer copies have no Auth. The iOS keychain may retain the prior demo UID.
// Only a managed W01 product with
// a matching balance may receive provisional checkout patches.
const stock = allowCheckout ? gate + `
        window().separateSupply == true && window().allowStock == true &&
        (request.auth == null || (request.auth.uid == window().get('checkoutFixture', '') &&
          request.auth.token.email == 'newfarm@example.invalid')) &&
        accepting(window(), 'collections') &&
        resource.data.w01Managed == true &&
        get(/databases/$(database)/documents/balances/$(id)).data.cycle == '2027-W01'` :
  portal || reopening ? "false" : (ledger ? gate + "request.auth == null && " : "") +
  "accepting(window(), 'collections') && window().allowStock";
// Full legacy saves drop the emulator marker. Checkout patches retain it.
// Require the private UID mapping as well as an unchanged owner and metadata.
// Portal submissions go through the authenticated server transaction only.
const edit = producer ? `
    match /develop/collections/products/{product} {
      allow update: if request.auth != null && ${gate} accepting(window(), 'collections') &&
        window().legacyEdits == true && resource.data.w01Managed == true &&
        window().producers[request.auth.uid] == resource.data.userId &&
        !('w01Managed' in request.resource.data) &&
        request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock','w01Managed']) &&
        request.resource.data.stock is int && request.resource.data.stock >= 0 &&
        get(/databases/$(database)/documents/balances/$(product)).data.cycle == '2027-W01';
    }` : "";
const receipts = ledger && !producer ? `
    match /w01Restocks/{delivery} {
      allow create: if request.auth != null && ${gate} accepting(window(), 'collections') &&
        request.resource.data.keys().hasOnly(['productId','units','producer','cycle']) &&
        request.resource.data.cycle == '2027-W01' &&
        request.resource.data.units is int && request.resource.data.units > 0 &&
        request.resource.data.producer == request.auth.uid &&
        request.resource.data.productId.matches('[a-zA-Z0-9_-]+') &&
        get(/databases/$(database)/documents/develop/collections/products/$(request.resource.data.productId)).data.userId == request.auth.uid &&
        get(/databases/$(database)/documents/balances/$(request.resource.data.productId)).data.cycle == '2027-W01';
    }` : "";
// Fail closed for split writes once the dedicated, single-item lab is
// guarded. A legacy header may open, but only the reservation transaction
// can create its line or release the reservation.
const commands = atomic ? `
    match /w01Requests/{id} {
      function valid(d) {
        let header = get(/databases/$(database)/documents/develop/collections/orders/$(id)).data;
        return id.matches('[a-zA-Z0-9_-]{1,100}') && window().reservationOnly == true &&
          ${gate} accepting(window(), 'collections') && !(id in window().archivedOrders) &&
          d.keys().hasOnly(['buyer','product','units']) && d.units is int && d.units == 1 &&
          d.product == 'newfarmapple' && d.buyer in ['buyerios','buyerandroid'] &&
          header.userId == d.buyer && header.week == 1;
      }
      allow create: if valid(request.resource.data);
      allow update: if valid(request.resource.data) && request.resource.data == resource.data;
    }
    match /w01Results/{id} { allow get: if true; }` : "";
const leaseFunctions = lease ? `
    function holder() {
      return get(/databases/$(database)/documents/w01Leases/newfarmapple).data;
    }
    function permittedLine(d) {
      let h = holder();
      return h.cycle == '2027-W01' && h.status == 'held' && nowAtServer() < h.until &&
        h.orderId == d.orderId && h.buyer == d.userId &&
        d.productId == 'newfarmapple' && d.quantity is int && d.quantity == 1 && d.subtotal == 2.5;
    }
    function allowedPatch() {
      let h = holder();
      return (h.status == 'consumed' || (h.status == 'held' && nowAtServer() < h.until)) &&
        resource.data.stock == 1 && request.resource.data.stock == 0;
    }` : "";
const lock = lease ? "id == 'newfarmapple' && allowedPatch() && " : lastUnit ? "window().reservationOnly == false && " : "";
const orderGuard = lease ?
  "(resource == null && request.resource != null && (col == 'orders' || (col == 'orderLines' && permittedLine(request.resource.data)))) && " :
  lastUnit ?
  "(window().reservationOnly == false || (col == 'orders' && resource == null && request.resource != null)) && " : "";
console.log(`rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    ${fragment}
    ${commands}
    ${leaseFunctions}
    ${receipts}
    ${edit}
    match /develop/collections/{col}/{id} {
      allow read: if col in ['users','orders','orderLines','products','measures','containers','config'];
      allow write: if ${permission}${orderGuard} col in ['orders','orderLines'] &&
        (request.resource == null ? resource.data : request.resource.data).userId in ['buyerios','buyerandroid'] &&
        orderWrite('collections', id, col == 'orderLines');
      allow update: if (col == 'config' && id == 'global' &&
        request.resource.data.diff(resource.data).affectedKeys().hasOnly(['lastTimestamps'])) ||
        (col == 'products' && ${lock}${stock} && ${producer ? 'resource.data.w01Managed == true &&' : ''}
        request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock']) &&
        request.resource.data.stock is int && request.resource.data.stock >= 0);
    }
  }
}`);
