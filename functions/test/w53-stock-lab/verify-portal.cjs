"use strict";
const assert = require("node:assert/strict");
const {setTimeout: wait} = require("node:timers/promises");
const {once} = require("node:events");
const {Firestore} = require("@google-cloud/firestore");
const {initializeApp} = require("firebase/app");
const {getFirestore,connectFirestoreEmulator,doc,setDoc,updateDoc,serverTimestamp,
  onSnapshot} = require("firebase/firestore");
const admin = require("firebase-admin/app");
const {activate,jan,ts} = require("./cycle.cjs");
const {portal} = require("./supply-portal.cjs");
const projectId = "demo-w53-lab";
assert.equal(process.env.GCLOUD_PROJECT,projectId);
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,"127.0.0.1:52936");
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST,"127.0.0.1:52944");
const db = new Firestore({projectId});
const auth = require("firebase-admin/auth").getAuth(admin.initializeApp({projectId}));
const checkout = process.env.W01_PORTAL_CHECKOUT === "1";
const path = "develop/collections/products/apple";
const credentials = uid => ({email:uid+"@example.invalid",password:"local-only-123"});
function client(sub) {
  const c = getFirestore(initializeApp({projectId},sub));
  connectFirestoreEmulator(c,"127.0.0.1",52936,{mockUserToken:{sub}});
  return c;
}
const farmer = client("farmer"), buyer = client("buyer");
const direct = (id,units,who=farmer) => setDoc(doc(who,"w01Proposals/"+id),
  {producer:"farm",productId:"apple",cycle:"2027-W01",units,status:"pending",at:serverTimestamp()});
const denied = promise => assert.rejects(promise,{code:"permission-denied"});
async function run() {
  const app = portal(db,auth);
  const server = app.listen(0,"127.0.0.1");
  await once(server,"listening");
  const url = "http://127.0.0.1:"+server.address().port;
  const post = (route,data,token) => fetch(url+route,{method:"POST",body:JSON.stringify(data),
    headers:{"Content-Type":"application/json",Authorization:"Bearer "+token}});
  const tokens = {};
  for (const uid of ["admin","reader","member","farmer","other"]) {
    await auth.createUser({uid,...credentials(uid),emailVerified:true});
    await db.doc("labRoles/"+uid).set({role:["farmer","other"].includes(uid)?"producer":uid});
    tokens[uid] = (await (await post("/login",credentials(uid))).json()).token;
    assert.ok(tokens[uid]);
  }
  await db.doc(path).create({stock:10,w01Managed:true,name:"Manzana",userId:"farm"});
  await db.doc("balances/apple").create({cycle:"2027-W01",opening:10,settled:10,replenished:0,corrections:0});
  await activate(db,9,checkout);
  await db.doc("develop/orderWindow").update({receiptsOnly:true,separateSupply:true,producers:{farmer:"farm",other:"another"}});
  const ref = slip => "farm.apple." + slip;
  const submit = (slip,units,user="farmer",productId="apple") =>
    post("/supply",{action:"submit",productId,slip,units},tokens[user]);
  const proposal = async (slip,units) => assert.equal((await submit(slip,units)).status,200);
  if (process.argv[2] === "serve") {
    await proposal("W01-01",3);
    await proposal("W01-02",5);
    console.log("Portal local",url,"· Solo cuentas ficticias",credentials("admin"),credentials("reader"),credentials("farmer"));
    await once(server,"close");
    return;
  }
  const legacy = getFirestore(initializeApp({projectId},"legacy"));
  connectFirestoreEmulator(legacy,"127.0.0.1",52936);
  const patch = stock => updateDoc(doc(legacy,path),{stock});
  await denied(updateDoc(doc(legacy,path),{stock:9,name:"Other"}));
  await denied(patch(-1));
  if (!checkout) await denied(patch(9));
  const visible = [];
  const stop = onSnapshot(doc(buyer,path),s => visible.push(s.get("stock")));
  const expectStock = async n => {
    for(let i=0;i<100 && visible.at(-1)!==n;i++) await wait(150);
    assert.equal(visible.at(-1),n);
    assert.equal((await db.doc(path).get()).get("stock"),n);
  };
  await expectStock(10);
  await denied(setDoc(doc(farmer,path),{name:"Manzana",stock:18,userId:"farm"}));
  await denied(updateDoc(doc(farmer,path),{stock:18}));
  await denied(direct("wrong",8,buyer));
  await denied(direct("wrong",8));
  assert.equal((await submit("A",3,"other")).status,403);
  assert.equal((await submit("A",0)).status,400);
  assert.equal((await submit("A/B",1)).status,400);
  assert.equal((await submit("A",100001)).status,400);
  assert.equal((await submit("A",-1)).status,400);
  assert.equal((await submit("A",1.5)).status,400);
  assert.equal((await submit("A",3,"reader")).status,403);
  await proposal("A",3);
  assert.equal((await (await submit(" a ",3)).json()).repeated,true);
  assert.equal((await submit("A",4)).status,409);
  const decision = {id:ref("A"),decision:"confirmed",units:3,note:"Entrega verificada"};
  for(const [role,status] of [["anonymous",401],["member",403],["reader",403],["farmer",403]]) {
    assert.equal((await post("/supply",decision,tokens[role])).status,status);
  }
  assert.equal((await post("/supply",{...decision,units:4},tokens.admin)).status,409);
  console.log("PASS isolated proposals and roles");
  const browser = await require("playwright-core").chromium.launch({channel:"chrome",headless:true});
  const page = await browser.newPage({viewport:{width:390,height:844}});
  page.setDefaultTimeout(6000);
  page.on("pageerror",error=>console.error(error));
  await page.route("**/*",route => route.request().url().startsWith(url+"/") ? route.continue() : route.abort());
  const login = async uid => {
    await page.goto(url);
    await page.locator("[name=email]").fill(credentials(uid).email);
    await page.locator("[name=password]").fill(credentials(uid).password);
    await page.getByText("Entrar").click();
    await page.locator("#panel").waitFor();
  };
  await login("admin");
  const decide = async (label,note,accept) => {
    await page.locator("textarea").fill(note);
    page.once("dialog", dialog => accept ? dialog.accept() : dialog.dismiss());
    await page.getByText(label,{exact:true}).click();
    if(accept) await page.getByText("Decisión registrada en el historial.").waitFor();
  };
  await decide("Confirmar entrega","Prueba",false);
  assert.equal((await db.collection("w01Decisions").get()).size,0);
  await expectStock(10);
  const draft = db.doc("develop/collections/orders/draft");
  await draft.create({userId:"buyerandroid",week:1});
  if (checkout) {
    const invalid = db.doc("develop/collections/orderLines/invalid");
    await invalid.create({userId:"buyerandroid",week:1,orderId:"draft",productId:"apple",quantity:-1});
    assert.equal((await post("/supply",decision,tokens.admin)).status,409);
    await invalid.delete();
  } else {
    assert.equal((await post("/supply",decision,tokens.admin)).status,409);
    await draft.delete();
  }
  await decide("Confirmar entrega","Entrega verificada",true);
  if (checkout) await draft.delete();
  await expectStock(13);
  assert.equal((await post("/supply",decision,tokens.admin)).status,409);
  await login("farmer");
  assert.equal(await page.locator("#history").getByText("Entrega verificada").count(),0);
  assert.equal(await page.locator("#delivery option").count(),2);
  await page.locator("[name=productId]").selectOption("apple");
  await page.locator("[name=slip]").fill("b");
  await page.locator("[name=units]").fill("3");
  assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.context().setOffline(true);
  await page.getByText("Enviar a revisión").click();
  await page.getByText(/Sin respuesta/).waitFor();
  assert.equal(await page.locator("[name=units]").inputValue(),"3");
  const order = {week:1,userId:"buyerios"};
  const batch = db.batch();
  batch.create(db.doc("develop/collections/orders/i"),order);
  batch.create(db.doc("develop/collections/orderLines/line"),{...order,orderId:"i",productId:"apple",quantity:1,subtotal:2.5});
  await batch.commit();
  await expectStock(12);
  assert.equal((await db.doc("w01Proposals/"+ref("B")).get()).exists,false);
  await page.context().setOffline(false);
  await page.getByText("Enviar a revisión").click();
  await page.getByText("Entrega pendiente de revisión.").waitFor();
  assert.equal((await submit("B",3)).status,200);
  assert.equal((await db.collection("w01Proposals").get()).size,2);
  await login("other");
  assert.equal(await page.locator("article").count(),0);
  await login("admin");
  await page.getByText("Albarán · B").waitFor();
  await expectStock(12);
  await db.doc("develop/collections/orderLines/line").update({quantity:2,subtotal:5});
  const responses = await Promise.all([1,2].map(()=>post("/supply",{...decision,id:ref("B")},tokens.admin)));
  assert.deepEqual(responses.map(r=>r.status).sort(),[200,409]);
  await expectStock(14);
  assert.equal((await db.doc("develop/collections/orderLines/line").get()).get("quantity"),2);
  await proposal("C",8);
  await page.getByText("Actualizar").click();
  await page.getByText("Albarán · C").waitFor();
  await decide("Descartar","Albarán duplicado",true);
  await expectStock(14);
  assert.ok([[10,13,12,14],[10,13,12,11,14]].some(a=>String(a)===String(visible)),JSON.stringify(visible));
  if (checkout) {
    // A delayed debit and a repeated credit are provisional. Neither may
    // change the two approved delivery receipts or create a reservation.
    await patch(12);
    await expectStock(12);
    await expectStock(14);
    await db.doc("develop/collections/orderLines/line").delete();
    await expectStock(16);
    await patch(18);
    await expectStock(18);
    await expectStock(16);
    assert.equal((await db.doc("balances/apple").get()).get("replenished"),6);
    assert.equal((await submit("A",3)).status,200);
    assert.equal((await db.collection("w01Restocks").get()).size,2);
  }
  await proposal("D",5);
  await login("reader");
  await page.getByText("Albarán · D").waitFor();
  const history = page.locator("#history");
  assert.equal(await history.locator("article").count(),3);
  assert.match(await history.innerText(),/Albarán duplicado/);
  assert.match(await history.innerText(),/admin · .*Madrid/);
  assert.equal(await page.locator("textarea").count(),0);
  assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await denied(updateDoc(doc(farmer,"w01Decisions/"+ref("A")),{units:8}));
  await db.doc("develop/labClock").set({now:ts(jan(11))});
  assert.equal((await post("/supply",{...decision,id:ref("D"),units:5},tokens.admin)).status,409);
  assert.equal((await submit("late",4)).status,409);
  await denied(patch(20));
  await login("admin");
  await page.getByText("Ventana cerrada").waitFor();
  assert.equal(await page.locator("textarea").count(),0);
  await browser.close();
  await wait(3000);
  const finalStock = checkout ? 16 : 14;
  await expectStock(finalStock);
  stop();
  assert.equal((await db.collection("w01Restocks").get()).size,2);
  assert.equal((await db.collection("w01Decisions").get()).size,3);
  const moves = (await db.collection("balances/apple/movements").orderBy("version").get()).docs.flatMap(d=>d.get("movements"));
  assert.deepEqual(moves.filter(m=>m.kind==="restock").map(m=>m.delivery),[ref("A"),ref("B")]);
  assert.equal(moves.reduce((n,m)=>n+m.delta,10),finalStock);
  console.log("PASS mobile portal, offline proposal, simultaneous decisions, rejection, history, close. Catalog",visible);
}
run().then(()=>process.exit(0),error=>{console.error(error);process.exit(1);});
