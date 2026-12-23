"use strict";
const assert = require("node:assert/strict");
const {spawnSync} = require("node:child_process");
const {join} = require("node:path");
const {
  demoAdminPin,
  technicalPin,
  service,
  notify,
  remind,
  watch,
  document,
} = require("../w53-production-portal/service.cjs");
const {policies} = require("../w53-production-portal/policies.cjs");
const {slots} = require("../w53-review-backup/backup.cjs");
const {digest} = require("../w53-develop/audit.cjs");
const {cases} = require("../w53-develop/report/followup.cjs");
const iso = (t) => new Date(t).toISOString();
const event = (t) => ({scheduleTime: iso(t + 2350)});

async function exercise(db, pin, fault) {
  let now = slots[0].from;
  const app = service(db, () => now, pin);
  assert.throws(() => service({...db, projectId: "unrelated"}), /PROJECT/);
  const actor = {uid: "admin", email: "admin@example.invalid", emailVerified: true, disabled: false};
  const auth = {
    getUser: async () => actor,
    verifyIdToken: async (_, revoked) => {
      assert.equal(revoked, true);
      return {
        ...actor,
        email_verified: true,
        auth_time: Math.floor(Date.now() / 1000),
        firebase: {sign_in_provider: "password"},
      };
    },
  };
  const key = "x".repeat(32),
    grants = digest(JSON.stringify([actor.uid, "u9", actor.email]));
  const technician = {uid: "support", email: "tech@example.invalid", disabled: false, emailVerified: true};
  const technicalGrant = technicalPin(technician.uid, technician.email);
  const portal = app.portal({auth, key, grants, technicalGrant});
  async function send(query = {}, body, token = true, method = "POST", handler = portal) {
    const req = {
      method,
      query: {mode: "live", view: "review", ...query},
      body,
      is: () => true,
      get: () => (token ? "Bearer " + key : ""),
    };
    const res = {
      code: 200,
      set(h) {
        assert.match(h["Cache-Control"], /no-store/);
      },
      status(code) {
        this.code = code;
        return this;
      },
      end() {},
      type() {
        return this;
      },
      send(html) {
        this.html = html;
      },
      json(data) {
        Object.assign(this, data);
      },
    };
    await handler(req, res);
    return res;
  }
  now = Date.parse("2027-01-03T23:59:59+01:00");
  const regular = {...actor};
  for (const identity of [regular, technician]) {
    Object.assign(actor, identity);
    for (const view of ["audit", "review"]) {
      const waiting = await send({view});
      assert.equal(waiting.beforeClose, true);
      assert.match(waiting.html, /Cierre de W53 pendiente/);
      assert.equal(waiting.html.includes("Responsable técnico"), identity === technician);
      const demo = await send({view, mode: "demo"});
      assert.match(demo.html, /ENSAYO/);
      assert.equal((await send({view, action: view === "review" ? "saveReview" : "adjust"}, {})).code, 403);
    }
  }
  // Exercise the real handler with synthetic principals and a store that
  // rejects even a membership lookup for the training-only account.
  const trainee = {
    uid: "training",
    email: "training@example.invalid",
    displayName: "Ensayo A",
    disabled: false,
    emailVerified: true,
  };
  const demoAdminGrant = demoAdminPin(trainee.uid, trainee.email);
  const onlyDemo = service(
    {
      ...db,
      doc(name) {
        assert.ok(name.startsWith("production/w53Audit2026/demoReviews/"));
        return db.doc(name);
      },
      collection: assert.fail,
    },
    () => now,
    pin,
  ).portal({auth, key, grants, technicalGrant, demoAdminGrant});
  const combined = app.portal({auth, key, grants, technicalGrant, demoAdminGrant});
  const asTrainee = (query, body) => send(query, body, true, "POST", onlyDemo);
  const {rehearsal} = require("../w53-develop/report/report.cjs");
  const {id: fiction, revision: source} = cases(rehearsal(true)).find((c) => c.item.id === "AUSENTE-01");
  const edit = {mode: "demo", action: "saveReview"};
  const decision = (version, state) => ({
    mode: "demo",
    id: fiction,
    revision: source,
    version,
    state,
    owner: "Turno " + (version + 1),
    note: "Ensayo " + (version + 1),
  });
  Object.assign(actor, trainee);
  assert.equal((await send({mode: "demo"})).code, 403);
  for (const changed of [
    {disabled: true},
    {emailVerified: false},
    {uid: "replacement"},
    {email: "other@example.invalid"},
  ]) {
    Object.assign(actor, trainee, changed);
    assert.equal((await send({mode: "demo"}, null, true, "POST", combined)).code, 403);
  }
  Object.assign(actor, trainee);
  for (const instant of [now, slots[0].from]) {
    now = instant;
    for (const query of [
      {view: "review"},
      {view: "audit"},
      {action: "saveReview"},
      {action: "reviewHistory"},
      {view: "audit", action: "adjust"},
    ]) {
      assert.equal((await asTrainee({...query, mode: "live"}, decision(0, "pending"))).code, 403);
    }
    for (const view of ["audit", "review"]) {
      const response = await asTrainee({mode: "demo", view});
      assert.equal(response.demoOnly, true);
      assert.match(response.html, /Administrador de ensayo/);
      if (view === "review") assert.match(response.html, /Editar seguimiento/);
    }
  }
  assert.equal((await asTrainee(edit, {...decision(0, "pending"), mode: "live"})).code, 400);
  assert.equal((await asTrainee(edit, decision(0, "pending"))).code, 200);
  assert.equal((await asTrainee(edit, decision(0, "clarified"))).code, 409);
  Object.assign(actor, regular, {displayName: "Ensayo B"});
  assert.equal((await send(edit, decision(1, "escalated"), true, "POST", combined)).code, 200);
  Object.assign(actor, trainee);
  assert.equal((await asTrainee(edit, decision(2, "clarified"))).code, 200);
  const historyQuery = {mode: "demo", action: "reviewHistory"};
  const page = {mode: "demo", id: fiction, version: 3, cursor: 3};
  assert.equal((await asTrainee(historyQuery, page)).code, 200);
  const trainingPath = "production/w53Audit2026/demoReviews/" + fiction;
  const trainingDoc = await db.doc(trainingPath).get();
  const versions = (await trainingDoc.ref.collection("history").get()).docs
    .map((d) => d.data())
    .sort((a, b) => a.version - b.version);
  assert.deepEqual(
    versions.map((r) => r.state),
    ["pending", "escalated", "clarified"],
  );
  assert.deepEqual(
    versions.map((r) => r.actor),
    [trainee, regular, trainee].map((a) => digest(a.uid).slice(0, 12)),
  );
  assert.ok(versions.every((r, i) => Number.isInteger(r.at) && r.note === "Ensayo " + (i + 1)));
  assert.equal((await db.doc("production/w53Audit2026/reviews/" + fiction).get()).exists, false);
  notify(
    {
      params: {reviewId: fiction},
      data: {
        before: {data: () => versions[0]},
        after: {exists: true, ref: {path: trainingPath}, data: () => versions[1]},
      },
    },
    {warn: assert.fail},
  );
  Object.assign(actor, technician, {displayName: "Técnico"});
  const timeline = await send(historyQuery, page, true, "POST", combined);
  assert.equal(timeline.code, 200);
  assert.match(
    timeline.html,
    /V3 · Escalada → Aclarada[\s\S]*Ensayo A[\s\S]*V2 · Pendiente → Escalada[\s\S]*Ensayo B[\s\S]*V1[\s\S]*Ensayo A/,
  );
  assert.equal((await send(edit, decision(3, "pending"), true, "POST", combined)).code, 403);
  assert.ok(trainingDoc.updateTime.isEqual((await db.doc(trainingPath).get()).updateTime));
  console.log(
    "AUSENTE-01: isolated demo admin, regular admin and read-only history verified; live routes denied",
  );
  delete actor.displayName;
  Object.assign(actor, regular);
  now = slots[0].from;
  const login = await send({}, null, false, "GET");
  assert.match(login.html, /PRODUCCIÓN/);
  new (require("node:vm").Script)(login.html.match(/<script[^>]*>([\s\S]*?)<\/script>/)[1]);
  assert.doesNotMatch(login.html, /develop/i);
  assert.equal((await send({}, null, false)).code, 401);
  assert.equal(
    (await send({}, null, true, "POST", app.portal({auth, key, grants: "0".repeat(64)}))).code,
    403,
  );
  actor.disabled = true;
  assert.equal((await send()).code, 403);
  actor.disabled = false;
  assert.match((await send({mode: "demo"})).html, /ENSAYO/);
  assert.equal((await send({action: "adjust", view: "audit"})).code, 403);
  for (const issue of ["archive", "tamper"]) {
    fault(issue);
    assert.equal((await send()).code, 503);
    await assert.rejects(app.reminder(53));
  }
  fault("empty");
  assert.match((await send()).html, /Sin líneas al cierre/);
  fault("stock");
  const audit = await send({view: "audit"});
  assert.match(audit.html, /PRODUCCIÓN · SOLO LECTURA/);
  assert.doesNotMatch(audit.html, /Develop|class="adjust"/i);
  assert.match(audit.html, /Descuadre/);
  const data = await app.report(true);
  assert.match((await send()).html, /PRODUCCIÓN · SEGUIMIENTO/);
  assert.equal((await app.reminder(1)).pending, 1);
  assert.equal((await app.reminder(2)).pending, 1);
  assert.equal(data.entries.length, 2);
  assert.equal(data.balances.length, 1);
  const cards = cases(data);
  const events = [];
  const log = Object.fromEntries(
    ["warn", "info", "error"].map((level) => [
      level,
      (message, payload) =>
        events.push({timestamp: iso(now + 5000), jsonPayload: {message, ...payload}, level}),
    ]),
  );
  async function save({id, revision}, version, state, code = 200) {
    const path = document.replace("{reviewId}", id);
    const ref = db.doc(path);
    const before = await ref.get();
    const res = await send(
      {action: "saveReview"},
      {mode: "live", id, revision, version, state, owner: "Equipo", note: "NotaPruebaW53 <uno>"},
    );
    assert.equal(res.code, code);
    if (code !== 200) return;
    const after = await ref.get();
    assert.equal(after.data().state, state);
    const change = {
      params: {reviewId: id},
      data: {before, after: {exists: true, ref: {path}, data: () => after.data()}},
    };
    notify(change, log);
    change.data.after.ref.path = path.replace("/reviews/", "/demoReviews/");
    notify(change, log);
  }
  await save(cards[0], 0, "pending");
  await save(cards[0], 1, "escalated");
  await save(cards[0], 1, "clarified", 409);
  await save(cards[0], 2, "escalated");
  assert.equal(events.length, 1);
  assert.equal(events[0].jsonPayload.reviewNotice, "ESCALATED");
  assert.match((await send()).html, /NotaPruebaW53 &lt;uno&gt;/);
  const demoHistory = await send(
    {action: "reviewHistory", mode: "demo"},
    {id: cards[0].id, mode: "demo", version: 3, cursor: 3},
  );
  assert.equal(demoHistory.code, 409);
  const history = await send(
    {action: "reviewHistory"},
    {id: cards[0].id, mode: "live", version: 3, cursor: 3},
  );
  assert.match(history.html, /Pendiente → Escalada/);
  assert.match(history.html, /V3/);
  // The technician has no membership, link, custom claims or admin grant.
  const ref = db.doc(document.replace("{reviewId}", cards[0].id));
  const before = await ref.get();
  const admin = {...actor};
  Object.assign(actor, technician);
  const asReader = (query, body, options = {}) =>
    send(query, body, true, "POST", app.portal({auth, key, grants, technicalGrant, ...options}));
  assert.equal((await asReader({}, null, {technicalGrant: undefined})).code, 403);
  assert.equal((await asReader({}, null, {technicalGrant: actor.email})).code, 403);
  assert.equal((await asReader({}, null, {technicalGrant: grants})).code, 403);
  for (const mode of ["live", "demo"]) {
    for (const view of ["audit", "review"]) {
      const response = await send({mode, view});
      assert.equal(response.code, 200);
      assert.match(response.html, /Responsable técnico · Solo lectura/);
      assert.doesNotMatch(response.html, /<form|Editar seguimiento|Guardar seguimiento|class="adjust"/);
      if (mode === "live" && view === "review") assert.match(response.html, /Consultar historial/);
    }
    const {id, revision} = cards[0];
    assert.equal(
      (
        await send(
          {mode, action: "saveReview"},
          {mode, id, revision, state: "clarified", version: 3, owner: "Equipo", note: "Intento"},
        )
      ).code,
      403,
    );
    assert.equal((await send({mode, view: "audit", action: "adjust"}, {})).code, 403);
  }
  const readerHistory = await send(
    {action: "reviewHistory"},
    {id: cards[0].id, mode: "live", version: 3, cursor: 3},
  );
  assert.equal(readerHistory.code, 200);
  assert.match(readerHistory.html, /Pendiente → Escalada/);
  assert.ok(before.updateTime.isEqual((await ref.get()).updateTime));
  for (const change of [
    {uid: "replacement"},
    {email: "changed@example.invalid"},
    {disabled: true},
    {emailVerified: false},
  ]) {
    Object.assign(actor, technician, change);
    assert.equal((await send({role: "admin"})).code, 403);
  }
  Object.assign(actor, technician);
  for (const changes of [
    {auth_time: Math.floor(Date.now() / 1000) - 901},
    {firebase: {sign_in_provider: "anonymous"}},
    {email_verified: false},
    {email: "other@example.invalid"},
  ]) {
    const invalid = {
      ...auth,
      verifyIdToken: async () => ({...(await auth.verifyIdToken("", true)), ...changes}),
    };
    assert.equal((await asReader({}, null, {auth: invalid})).code, 403);
  }
  const revoked = {
    ...auth,
    verifyIdToken: async () => {
      throw Error("revoked");
    },
  };
  assert.equal((await asReader({}, null, {auth: revoked})).code, 401);
  assert.equal((await db.doc("production/plus-collections/authLinks/support").get()).exists, false);
  Object.assign(actor, admin);
  assert.match((await send()).html, /Editar seguimiento/);
  console.log("Technical reader, history, denied mutations, revocation and unchanged admin access verified");
  async function backup(entries, result, fail = false) {
    await watch(
      event(now + 300000),
      now + 304000,
      async ({filter}) => {
        assert.match(filter, /remindw53reviewsproduction/);
        assert.doesNotMatch(filter, /develop/i);
        if (fail) throw Error("offline");
        return {entries};
      },
      log,
    );
    assert.equal(events.at(-1).jsonPayload.reviewBackup, result);
    assert.equal(events.at(-1).level, result === "SEEN" ? "info" : "error");
  }
  await remind(event(now), now + 3000, app.reminder, log);
  assert.deepEqual(events.at(-1).jsonPayload, {
    message: "Production review reminder",
    week: 53,
    reviewNotice: "UNRESOLVED",
    pending: 2,
    escalated: 1,
  });
  await backup([...events], "SEEN");
  for (const [i, c] of cards.entries()) await save(c, i === 0 ? 3 : 0, "clarified");
  assert.equal(await app.reminder(53), undefined);
  fault("header");
  assert.equal((await app.reminder(53)).pending, 1);
  fault(null);
  now = slots[1].from;
  await remind(event(now), now + 3000, app.reminder, log);
  assert.deepEqual(events.at(-1).jsonPayload, {message: "Production review clear", week: 1});
  await backup([...events], "SEEN");
  now = slots[2].from;
  const n = events.length;
  fault("tamper");
  await assert.rejects(remind(event(now), now + 3000, app.reminder, log));
  assert.equal(events.length, n);
  await backup(
    [...events, {timestamp: iso(now), jsonPayload: {message: "Develop review clear", week: 2}}],
    "MISSING",
  );
  await backup([], "UNKNOWN", true);
  fault(null);
  await remind(event(now), now + 3000, app.reminder, log);
  assert.equal(events.at(-1).jsonPayload.week, 2);
  await backup([...events], "SEEN");
  const outside = now + 365 * 86400000;
  await remind(event(outside), outside + 3000, assert.fail, log);
  await watch(event(outside + 300000), outside + 304000, assert.fail, log);
  const channels = ["projects/reguerta-9f27f/notificationChannels/123"];
  assert.throws(() => policies(channels, "https://w53reportdevelop-example.a.run.app/"));
  const rules = policies(channels, "https://w53reportproduction-example.a.run.app/");
  assert.doesNotMatch(JSON.stringify([events, rules]), /NotaPruebaW53|Equipo|example.invalid|develop/i);
  const filters = rules.map((r) => r.conditions[0].conditionMatchedLog.filter);
  for (const [i, name] of [
    "notifyw53escalationproduction",
    "remindw53reviewsproduction",
    "watchw53reviewsproduction",
  ].entries()) {
    assert.ok(filters[i].includes('resource.labels.service_name="' + name + '"'));
    assert.equal(filters[i].split("(").length, filters[i].split(")").length);
  }
  for (const {from} of slots) {
    assert.ok(filters[1].includes(iso(from)) && filters[1].includes(iso(from + 300000)));
    assert.ok(filters[2].includes(iso(from + 300000)));
  }
  assert.equal(rules[2].severity, "CRITICAL");
  assert.match(filters[2], /firebase-schedule-watchW53ReviewsProduction-europe-west1/);
  assert.match(filters[2], /reviewBackup="UNKNOWN"/);
  const messages = rules.map(({conditions, documentation}, i) => {
    const code = ["ESCALATED", "UNRESOLVED", "MISSING"][i];
    assert.ok(events.some((e) => (e.jsonPayload.reviewNotice || e.jsonPayload.reviewBackup) === code));
    assert.ok(conditions[0].conditionMatchedLog.filter.includes('"' + code + '"'));
    return {subject: documentation.subject, body: documentation.content};
  });
  const result = spawnSync("python3", [join(__dirname, "w53-mailbox.py"), "reviews"], {
    input: JSON.stringify(messages),
    encoding: "utf8",
  });
  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout.trim(), "3 received");
  console.log("Portal, escalation, pending, clear, failed reminder, backup and 3 SMTP messages verified");
}
module.exports = {exercise};
