"use strict";
const assert = require("node:assert/strict");
const {report} = require("./report.cjs");
const {render} = require("./render-report.cjs");
const {review} = require("../../w53-develop/report/review.cjs");
const {cases} = require("../../w53-develop/report/followup.cjs");
const actor = {uid:"admin-lab", disabled:false, emailVerified:true};
const grants = new Set([actor.uid]);
const root = "develop/collections/";
const open = db=>report(db,actor,grants,true);

async function prepare(db) {
  const b = db.batch();
  b.create(db.doc("develop/plus-collections/authLinks/admin-lab"),{memberId:actor.uid});
  b.create(db.doc("develop/plus-collections/users/admin-lab"),
    {authUid:actor.uid,isActive:true,roles:["member","admin"]});
  b.create(db.doc(root+"orders/unconfirmed"),{week:1,userId:"other",name:"Sin respuesta"});
  await b.commit();
}
async function check(db,id,closed) {
  await assert.rejects(report(db,actor,new Set(),true),/Acceso denegado/);
  const model = await open(db);
  assert.deepEqual(model.rejected,[id]);
  const cards = cases(model);
  assert(!cards.some(c=>c.item.id===id));
  assert(cards.some(c=>c.item.id==="unconfirmed"));
  const html = review(model);
  assert.match(html,/Borradores rechazados por falta de existencias \(1\)/);
  assert(html.includes("<code>"+id+"</code>"));
  assert.equal(html.split(id).length,2);
  assert(html.includes(closed?"Sin líneas al cierre":"En espera"));
  assert.match(render(await report(db,actor,grants)),/Borradores rechazados/);
  assert(!review({...model,rejected:["<script>"]}).includes("<script>"));
  console.log("PASS portal",closed?"closed":"open","sold-out excluded from cases, incomplete visible");
}
module.exports = {prepare,check};
