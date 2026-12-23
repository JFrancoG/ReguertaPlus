"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {createHash} = require("node:crypto");
const {project} = require("./audit.cjs");
const {handler} = require("./portal.cjs");

const uid = "fake-admin";
const email = "mock@example.invalid";
const actor = {uid, email, disabled: false, emailVerified: true};
const token = {uid, email, email_verified: true, firebase: {sign_in_provider: "password"},
  auth_time: Math.floor(Date.now()/1000)};
const member = {authUid: uid, normalizedEmail: email, roles: ["member", "admin"], isActive: true};
const grants = createHash("sha256").update(JSON.stringify([uid, "example", email])).digest("hex");
const key = "test".repeat(10);
const bearer = "Bearer " + "x".repeat(40);
function setup(overrides = {}) {
  const calls = [];
  const records = new Map([
    ["develop/plus-collections/authLinks/" + uid, {memberId: overrides.link || "example"}],
    ["develop/plus-collections/users/example", {...member, ...overrides.profile}],
  ]);
  const db = {projectId: project, getAll: async (...refs) => refs.map(() => ({exists:false})), doc: (path) => path,
    runTransaction: (read, options) => {
      assert.deepEqual(options, {readOnly: true});
      return read({get: (path) => {
        assert.ok(records.has(path));
        calls.push(path);
        return {get: (field) => records.get(path)[field]};
      }});
    }};
  const auth = {
    verifyIdToken(value, checkRevoked) {
      assert.equal("Bearer " + value, bearer);
      assert.equal(checkRevoked, true);
      if (overrides.revoked) throw new Error("expired");
      return {...token, ...overrides.claims};
    },
    getUser: () => ({...actor, ...overrides.actor}),
  };
  const serve = handler({db, auth, key, grants: overrides.pin ?? grants,
    report: async () => {
      calls.push("report");
      if (overrides.fail) throw new Error("private diagnostic");
      return {time: "Test", weeks: [], entries: []};
    }});
  async function send(method, authorization = bearer, mode, body, view) {
    const res = {
      code: 200, set(h) {this.headers = h;}, type() {return this;},
      status(code) {this.code = code; return this;}, end() {},
      send(value) {this.value = value;}, json(value) {this.value = value;},
    };
    await serve({method, query: {mode, view, action: body ? "adjust" : undefined}, body,
      is: () => true, get: () => authorization}, res);
    assert.match(res.headers["Cache-Control"], /no-store/);
    return res;
  }
  return {send, calls, records};
}

test("login is separate from report, with no identity data and no caching", async () => {
  const {send, calls} = setup();
  const first = await send("GET");
  const second = await send("GET");
  assert.notEqual(first.headers["Content-Security-Policy"], second.headers["Content-Security-Policy"]);
  assert.match(first.value, /Consultar informe/);
  for (const value of [email, uid, grants, "pedido original"]) assert.ok(!first.value.includes(value));
  assert.equal((await send("POST", "")).code, 401);
  assert.equal((await send("PUT")).code, 405);
  assert.deepEqual(calls, []);
});

test("a fresh verified admin can read, losing the role blocks the next refresh", async () => {
  const {send, calls, records} = setup();
  const first = await send("POST");
  assert.equal(first.code, 200);
  assert.match(first.value.html, /pedido original/);
  records.get("develop/plus-collections/users/example").roles = ["member"];
  assert.equal((await send("POST")).code, 403);
  assert.equal(calls.filter((s) => s === "report").length, 1);
});

for (const [name, override] of Object.entries({
  revoked: {revoked: true}, expired: {claims: {auth_time: 1}},
  unverified: {claims: {email_verified: false}}, custom: {claims: {firebase: {sign_in_provider: "custom"}}},
  changed: {actor: {email: "other@example.invalid"}}, disabled: {actor: {disabled: true}},
  inactive: {profile: {isActive: false}}, unlinked: {link: "other"},
  nonreciprocal: {profile: {authUid: "another"}}, ordinary: {profile: {roles: ["member"]}},
  malformed: {profile: {roles: ["admin"]}}, mismatch: {profile: {normalizedEmail: "other"}},
  unapproved: {pin: "f".repeat(64)}, missing: {pin: ""},
})) {
  test("no report for " + name, async () => {
    const {calls, send} = setup(override);
    const res = await send("POST");
    assert.equal(res.code, name === "missing" ? 503 : name === "revoked" ? 401 : 403);
    assert.ok(!calls.includes("report"));
    assert.equal(res.value, undefined);
  });
}
test("a failed audit never returns an empty success report or a diagnostic", async () => {
  const res = await setup({fail: true}).send("POST");
  assert.equal(res.code, 503);
  assert.equal(res.value, undefined);
});

test("the public rehearsal link only selects a mode, even for an authenticated browser", async () => {
  const {send, calls} = setup();
  const page = await send("GET", "", "demo");
  assert.match(page.value, /value="demo" selected/);
  assert.doesNotMatch(page.value, /PRUEBA-03/);
  assert.equal((await send("POST", "", "demo")).code, 401);
  assert.equal((await send("POST", bearer, "production")).code, 400);
  assert.equal((await send("POST", bearer, ["demo", "live"])).code, 400);
  assert.deepEqual(calls, []);
});

test("rehearsal has no order reads, live content or state carried between modes", async () => {
  const {send, calls, records} = setup();
  const {value} = await send("POST", bearer, "demo");
  assert.equal(value.mode, "demo");
  assert.match(value.html, /ENSAYO · PEDIDOS FICTICIOS/);
  assert.equal((value.html.match(/<article /g) || []).length, 11);
  assert.equal((value.html.match(/badge check/g) || []).length, 7);
  for (const reason of ["Falta cesta o renuncia", "Cesta y renuncia juntas",
    "Productor fuera de turno", "Varias renuncias", "Renuncia opcional"]) {
    assert.ok(value.html.includes(reason));
  }
  assert.deepEqual(calls, [...records.keys()]);
  const live = await send("POST", bearer, "live");
  assert.equal(live.value.mode, "live");
  assert.doesNotMatch(live.value.html, /PRUEBA-|ENSAYO/);
  assert.equal((await send("POST", bearer, "demo")).value.html, value.html);
  records.get("develop/plus-collections/users/example").roles = ["member"];
  assert.equal((await send("POST", bearer, "demo")).code, 403);
  assert.equal(calls.filter((v) => v === "report").length, 1);
});

test("demo cannot bypass revoked sessions or a missing grant", async () => {
  for (const [options, code] of [[{revoked: true}, 401], [{pin: "c".repeat(64)}, 403]]) {
    const {send} = setup(options);
    const response = await send("POST", bearer, "demo");
    assert.equal(response.code, code);
    assert.equal(response.value, undefined);
  }
});

test("adjustment route rechecks grants and cannot mix demo and live authorizations", async () => {
  const {send, calls, records} = setup();
  const item = require("./report/report.cjs").rehearsal().comparison.stock[0];
  const body = {mode: "demo", product: item.product, target: 18, reason: "producer",
    revision: item.revision, confirm: true};
  assert.equal((await send("POST", "", "demo", body)).code, 401);
  assert.equal((await send("POST", bearer, "live", body)).code, 400);
  assert.equal((await send("POST", bearer, "demo", {...body, confirm: false})).code, 400);
  assert.equal((await send("POST", bearer, "demo", {...body, target: 20})).code, 409);
  const result = await send("POST", bearer, "demo", body);
  assert.equal(result.code, 200);
  assert.match(result.value.html, /19 → 18/);
  records.get("develop/plus-collections/users/example").isActive = false;
  assert.equal((await send("POST", bearer, "demo", body)).code, 403);
  assert.ok(calls.every((v) => records.has(v)));
});

test("pre-distribution review uses the same admin checks, without adjustment or history", async () => {
  const {send, calls, records} = setup();
  const review = (token, body) => send("POST", token, "demo", body, "review");
  assert.equal((await review("")).code, 401);
  assert.equal((await review(bearer, {})).code, 400);
  const response = await review(bearer);
  assert.equal(response.code, 200);
  assert.equal(response.value.view, "review");
  for (const text of ["Sin líneas al cierre","Líneas sin pedido","Por confirmar","Descuadre",
    "Posible duplicado","Línea sin validar","Sin aclarar","PRUEBA-53","-3"]) {
    assert.ok(response.value.html.includes(text), text);
  }
  assert.doesNotMatch(response.value.html, /class="adjust|class="history|<script/);
  assert.ok(!calls.includes("report"));
  records.get("develop/plus-collections/users/example").roles = ["member"];
  assert.equal((await review(bearer)).code, 403);
  assert.equal((await send("POST",bearer,"live",null,"review")).code,403);
});

test("review before the cutoff does not claim reconciliation and escapes labels", () => {
  const {review} = require("./report/review.cjs");
  const data = require("./report/report.cjs").rehearsal(true);
  data.entries[0].member = "<img src=x>";
  const html = review({...data,available:false,beforeClose:true,balances:[]});
  assert.match(html,/Cierre pendiente/);
  assert.match(html,/&lt;img src=x&gt;/);
  assert.doesNotMatch(html,/<img|class="adjust/);
  assert.match(review({...data,available:false,balances:[]}),/Falta una referencia/);
});

test("review rejects forged fields, invalid states, cross-mode IDs and unsafe text", () => {
  const {cases,validReview} = require("./report/followup.cjs");
  const {review} = require("./report/review.cjs");
  const data = require("./report/report.cjs").rehearsal(true);
  const list = cases(data);
  assert.equal(new Set(list.map(c=>c.id)).size,17);
  const {id,revision} = list[0];
  const body = {id,revision,mode:"demo",version:0,state:"pending",owner:"Turno",note:"<script>"};
  assert.ok(validReview(body,"demo"));
  assert.ok(!validReview(body,"live"));
  for (const change of [{at:5},{actor:"a"},{state:"other"},{owner:" "},{note:"a".repeat(501)},
    {id:"../orders"},{version:-1},{note:null}]) assert.ok(!validReview({...body,...change},"demo"));
  const records = new Map([[id,{...body,state:"clarified",at:Date.now(),version:1}]]);
  assert.match(review(data,records),/data-state="clarified"/);
  assert.doesNotMatch(review(data,records),/<script>/);
  list[0].item.lineCount++;
  const changed = review(data,records);
  assert.match(changed,/Han cambiado los datos/);
  assert.doesNotMatch(changed,/data-state="clarified"/);
});

test("emulator saves only the current case, protects concurrent edits and separates training",
  {skip:!/^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || "")}, async t=>{
    const {Firestore} = require("@google-cloud/firestore");
    const {cases} = require("./report/followup.cjs");
    const {rehearsal} = require("./report/report.cjs");
    const local = new Firestore({projectId:"demo-review-"+Date.now()});
    t.after(()=>local.terminate());
    const db = {projectId:project,doc:p=>local.doc(p),getAll:(...a)=>local.getAll(...a),
      runTransaction:(...a)=>local.runTransaction(...a)};
    const profile = db.doc("develop/plus-collections/users/example");
    await profile.set(member);
    await db.doc("develop/plus-collections/authLinks/"+uid).set({memberId:"example"});
    const live = {...rehearsal(true),demo:false};
    const serve = handler({db,key,grants,auth:{verifyIdToken:()=>token,getUser:()=>actor},
      report:async()=>live});
    async function send(mode,body,action) {
      const res = {code:200,set(){},status(code){this.code=code;return this;},end(){},
        json(result){this.html=result.html;}};
      await serve({method:"POST",query:{view:"review",mode,action:action || (body?"saveReview":undefined)},
        get:()=>bearer,is:()=>true,body},res);
      return res;
    }
    const {id,revision} = cases(rehearsal(true))[0];
    const b = {id,revision,version:0,mode:"demo",state:"pending",owner:"Turno A",note:"Esperar"};
    assert.equal((await send("demo",{...b,at:1})).code,400);
    assert.equal((await send("live",{...b,mode:"live"})).code,409);
    assert.equal((await send("demo",b)).code,200);
    const results = await Promise.all(["A","B"].map(note=>send("demo",
      {...b,version:1,state:"escalated",note})));
    assert.deepEqual(results.map(r=>r.code).sort(),[200,409]);
    assert.match((await send("demo")).html,/data-state="escalated"/);
    assert.equal((await send("demo",{...b,state:"clarified",version:2})).code,200);
    assert.match((await send("demo")).html,/data-state="clarified"/);
    assert.doesNotMatch((await send("live")).html,/Turno A/);
    const stock = cases(live).find(c=>c.item.difference === -3);
    const edit = {...b,mode:"live",id:stock.id,revision:stock.revision,state:"clarified"};
    assert.equal((await send("live",edit)).code,200);
    stock.item.observed++;
    assert.equal((await send("live",{...edit,version:1})).code,409);
    assert.match((await send("live")).html,/Han cambiado los datos/);
    const saved = (await db.doc("develop/w53Audit2026/demoReviews/"+id).get()).data();
    assert.equal(saved.version,3);
    assert.ok(saved.at > 0 && saved.actor);
    const history = (version,cursor=version,mode="demo") =>
      send(mode,{id,mode,version,cursor},"reviewHistory");
    assert.equal((await history(3,3,"live")).code,409);
    assert.equal((await history(3,4)).code,400);
    assert.equal((await history(2)).code,409);
    const html = (await history(3)).html;
    assert.match(html,/Escalada → Aclarada[\s\S]*Pendiente → Escalada[\s\S]*Registro inicial/);
    assert.ok(html.includes("Autor · Tú ("+saved.actor+")"));
    assert.equal(html.split("<li>").length,4);
    const target = db.doc("develop/w53Audit2026/demoReviews/"+id);
    const original = (await target.collection("history").doc("1").get()).data();
    assert.equal(original.note,"Esperar");
    for (let version=3;version<11;version++) {
      assert.equal((await send("demo",{...b,version,note:"<script>"})).code,200);
    }
    const page = (await history(11)).html;
    assert.equal(page.split("<li>").length,11);
    assert.doesNotMatch(page,/<script>/);
    assert.match(page,/Sin cambio de estado/);
    assert.equal((await history(11,1)).html.split("<li>").length,2);
    assert.deepEqual((await target.collection("history").doc("1").get()).data(),original);
    const legacy = cases(rehearsal(true))[1];
    const old = {...original,actor:"another",version:4,note:"Anterior"};
    delete old.historyStart;
    const legacyRef = db.doc("develop/w53Audit2026/demoReviews/"+legacy.id);
    await legacyRef.set(old);
    const oldHistory = version=>send("demo",{mode:"demo",id:legacy.id,version,cursor:version},"reviewHistory");
    assert.match((await oldHistory(4)).html,/Administrador \(another\)/);
    assert.equal((await send("demo",{...b,id:legacy.id,revision:legacy.revision,version:4})).code,200);
    assert.deepEqual((await legacyRef.collection("history").doc("4").get()).data(),old);
    assert.match((await oldHistory(5)).html,/Anterior/);
    await profile.update({roles:["member"]});
    assert.equal((await history(11)).code,403);
    assert.equal((await send("demo",{...b,version:3})).code,403);
    assert.equal((await local.collection("develop/collections/orders").get()).size,0);
    assert.equal((await local.collection("develop/collections/products").get()).size,0);
  });

test("Develop demo review explains the rejection outside saved cases",async()=>{
  const {send,calls} = setup();
  const response = await send("POST",bearer,"demo",undefined,"review");
  assert.equal(response.code,200);
  const html = response.value.html;
  assert.match(html,/data-rejected[\s\S]*RECHAZADO-01[\s\S]*<\/details>/);
  assert.equal(html.split("RECHAZADO-01").length,2);
  assert.match(html,/Sin líneas al cierre[\s\S]*VACIO-01/);
  assert.match(html,/AUSENTE-01/);
  assert.doesNotMatch((await send("POST",bearer,"demo")).value.html,/RECHAZADO-01/);
  assert(!calls.includes("report"));
  const {rehearsal} = require("./report/report.cjs");
  const {cases} = require("./report/followup.cjs");
  const {pending} = require("./notices.cjs");
  const prior = rehearsal(true);
  const next = rehearsal(true,true);
  assert.equal(prior.rejected,undefined);
  assert.deepEqual(next.rejected,["RECHAZADO-01"]);
  assert.deepEqual(cases(next),cases(prior));
  assert.deepEqual(pending(next,new Map(),1),pending(prior,new Map(),1));
});

test("incomplete, changed and conflicting W01 drafts remain actionable",()=>{
  const {classifyTraining,trainingEvidence} = require("./report/rejection.cjs");
  const id = "RECHAZADO-01";
  const draft = {userId:"buyerios",week:1,weekKey:"2027-W01",updated:1000};
  const evidence = new Map([[id,trainingEvidence(id,draft)]]);
  const data = {orders:new Map([[id,draft]]),lines:new Map()};
  assert.deepEqual(classifyTraining(data,evidence).rejected,[id]);
  assert.equal(data.orders.size,1);
  assert.equal(classifyTraining(data,new Map()).orders.size,1);
  for (const patch of [{week:2},{weekKey:"2026-W01"},{updated:2000},{userId:"other"}]) {
    const orders = new Map([[id,{...draft,...patch}]]);
    assert.equal(classifyTraining({...data,orders},evidence).orders.size,1);
  }
  data.lines.set("line",{orderId:id});
  assert.equal(classifyTraining(data,evidence).orders.size,1);
});
