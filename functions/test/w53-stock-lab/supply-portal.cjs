"use strict";
const express = require("express");
const {FieldValue} = require("@google-cloud/firestore");
const {inspect} = require("./inspection.cjs");
const {plan} = require("./ledger-plan.cjs");
const {jan} = require("./cycle.cjs");
const cycle = "2027-W01";
const requireState = (ok, status = 409) => {
  if (!ok) throw Object.assign(Error("Supply review unavailable"), {status});
};

async function review(db, uid, body) {
  return db.runTransaction(async tx => {
    const role = (await tx.get(db.doc("labRoles/" + uid))).get("role");
    requireState(role === "admin" || role === "reader" || role === "producer", 403);
    const window = await tx.get(db.doc("develop/orderWindow"));
    const w = window.data();
    const clock = await tx.get(db.doc("develop/labClock"));
    const now = clock.get("now").toMillis();
    const calendar = await tx.get(db.doc("develop/plus-collections/deliveryCalendar/" + cycle));
    const start = w.start.toMillis();
    const open = w.key === cycle && w.week === 1 && w.writer === "collections" &&
      w.enabled === true && w.separateSupply === true && w.receiptsOnly === true &&
      !w.legacyEdits && [jan(7), jan(9)].includes(start) && w.end.toMillis() === jan(11) &&
      calendar.get("ordersOpenAt").toMillis() === start &&
      calendar.get("ordersCloseAt").toMillis() === jan(11)-1000 &&
      calendar.get("ordersBlockedDate").toMillis() === start-86400000 &&
      calendar.get("deliveryDate").toMillis() === start-172800000 &&
      now >= start && now < jan(11);
    const own = role === "producer";
    const producerId = own && w.producers?.[uid];
    if (own) requireState(typeof producerId === "string" && /^[a-zA-Z0-9_-]{1,80}$/.test(producerId),403);
    if (own && body) {
      requireState(body.action === "submit" && Object.keys(body).length === 4,403);
      const {productId, units, slip} = body;
      requireState(typeof productId === "string" && /^[a-zA-Z0-9_-]{1,100}$/.test(productId) &&
        typeof slip === "string" && /^[A-Z0-9_-]{1,60}$/.test(slip.trim().toUpperCase()) &&
        Number.isSafeInteger(units) && units > 0 && units <= 100000,400);
      const ref = slip.trim().toUpperCase();
      const id = [producerId, productId, ref].join(".");
      const proposal = db.doc("w01Proposals/" + id);
      const [product, balance, previous, report] = await tx.getAll(db.doc("develop/collections/products/" + productId),
        db.doc("balances/" + productId), proposal, db.doc("reviews/" + cycle));
      requireState(product.get("userId") === producerId,403);
      requireState(open && balance.get("cycle") === cycle && report.get("closed") !== true);
      if (previous.exists) {
        requireState(previous.get("units") === units && previous.get("cycle") === cycle);
        return {id, status: previous.get("status"), repeated:true};
      }
      tx.create(proposal,{cycle, producer:producerId, submittedBy:uid, productId, units,
        slip:ref, status:"pending", at:FieldValue.serverTimestamp()});
      return {id, status:"pending"};
    }
    if (!body) {
      const q = await tx.get(db.collection("w01Proposals").where("cycle","==",cycle));
      const history = await tx.get(db.collection("w01Decisions").orderBy("at","desc"));
      const products = [];
      if (own) {
        const catalog = await tx.get(db.collection("develop/collections/products").where("userId","==",producerId));
        for (const product of catalog.docs) {
          const balance = await tx.get(db.doc("balances/" + product.id));
          if (balance.get("cycle") === cycle) products.push({id:product.id,name:product.get("name"),
            format:product.get("container") || ""});
        }
      }
      const pending = [];
      for (const d of q.docs.filter(d => d.get("status") === "pending" && (!own || d.get("producer") === producerId))) {
        const {productId, producer, units, at} = d.data();
        const product = await tx.get(db.doc("develop/collections/products/" + productId));
        pending.push({id: d.id, slip:d.get("slip"), name: product.get("name"), producer, units, time: at.toMillis()});
      }
      return {open, role, products, pending, history: history.docs
        .filter(d => d.get("cycle") === cycle && (!own || d.get("producer") === producerId))
        .map(d => {
          const {name,producer,units,decision,slip,at} = d.data();
          const fields = own ? {name,producer,units,decision,slip} : d.data();
          return {...fields,id:d.id,at:at.toMillis()};
        })};
    }
    requireState(role === "admin", 403);
    const {id, decision, units, note} = body;
    requireState(typeof id === "string" && id.length <= 242 && /^[\w-]+[.][\w-]+[.][A-Z0-9_-]+$/.test(id) &&
      ["confirmed","dismissed"].includes(decision) && typeof note === "string" &&
      note.trim().length > 0 && note.length <= 240 && Number.isSafeInteger(units) && units > 0, 400);
    requireState(open);
    const proposal = await tx.get(db.doc("w01Proposals/" + id));
    requireState(proposal.get("status") === "pending" && proposal.get("cycle") === cycle &&
      proposal.get("units") === units);
    const {productId, producer} = proposal.data();
    const snap = await inspect(db, tx, {validateOnly: true});
    const item = snap?.items.get(productId);
    const state = snap?.states.docs.find(s => s.id === productId);
    requireState(item && state?.get("cycle") === cycle && item.doc.get("userId") === producer &&
      snap.report.get("closed") !== true);
    const at = FieldValue.serverTimestamp();
    const before = state.get("settled");
    let after = before;
    if (decision === "confirmed") {
      const receipts = await tx.get(db.collection("w01Restocks"));
      const supply = {cycle, producer, productId, units, proposal: id, at};
      // Use the same reservations as the worker even if a cart arrived mid-review.
      const candidate = {id, get: k => supply[k]};
      const {error, result, entry} = plan(state, item, snap.rows, [...receipts.docs, candidate]);
      // In the opt-in lab only, opening an empty cart has no inventory
      // effect. Keep it flagged in the report, never ignore invalid lines.
      const blocking = snap.summary.issues.some(issue =>
        !(w.allowStock === true && issue.startsWith("pending:")));
      requireState(item.status === "ok" && !error && entry && before === item.doc.get("stock") &&
        !blocking && !receipts.docs.some(d => d.id === id));
      after = result.settled;
      tx.create(db.doc("w01Restocks/" + id), supply);
      tx.create(state.ref.collection("movements").doc(String(entry.version)), entry);
      tx.update(state.ref, result);
      tx.update(item.doc.ref, {stock: after});
    }
    tx.create(db.doc("w01Decisions/" + id), {cycle, productId, name: item.doc.get("name"),
      producer, slip:proposal.get("slip"), units, decision, note: note.trim(), actor: uid, before, after, at});
    tx.update(proposal.ref, {status: decision, decidedAt: at});
    return {decision};
  });
}

function portal(db, auth) {
  if (db.projectId !== "demo-w53-lab" || process.env.GCLOUD_PROJECT !== db.projectId ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936" ||
      process.env.FIREBASE_AUTH_EMULATOR_HOST !== "127.0.0.1:52944") throw Error("Local emulators only");
  const app = express();
  app.use(express.json({limit: "4kb"}));
  app.use((req,res,next) => {
    res.set({"Cache-Control":"no-store", "Content-Security-Policy":
      "default-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"});
    next();
  });
  app.get("/", (_,res) => res.sendFile(__dirname + "/supply.html"));
  app.get("/supply.js", (_,res) => res.sendFile(__dirname + "/supply.js"));
  app.get("/supply.css", (_,res) => res.sendFile(__dirname + "/supply.css"));
  app.get("/style.css", (_,res) => res.sendFile(require.resolve("../../w53-develop/report/style.css")));
  app.post("/login", async (req,res) => {
    try {
      const r = await fetch("http://127.0.0.1:52944/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=demo",
        {method:"POST", headers:{"Content-Type":"application/json"},
          body:JSON.stringify({email:req.body.email,password:req.body.password,returnSecureToken:true})});
      requireState(r.ok);
      res.json({token:(await r.json()).idToken});
    } catch { res.sendStatus(401); }
  });
  app.all("/supply", async (req,res) => {
    let uid;
    try {
      const token = await auth.verifyIdToken((req.get("authorization") || "").replace(/^Bearer /,""),true);
      const user = await auth.getUser(token.uid);
      requireState(token.email_verified && user.emailVerified && !user.disabled &&
        token.firebase.sign_in_provider === "password" && Date.now()/1000-token.auth_time <= 900);
      uid = user.uid;
    } catch { return res.sendStatus(401); }
    try {
      requireState(["GET","POST"].includes(req.method),405);
      if (req.method === "POST") requireState(req.is("application/json") && req.body,400);
      res.json(await review(db,uid,req.method === "POST" ? req.body : null));
    } catch (error) { res.sendStatus(error.status || 503); }
  });
  return app;
}
module.exports = {portal};
