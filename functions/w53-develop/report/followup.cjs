"use strict";
const {digest, project} = require("../audit.cjs");
const {path} = require("../close.cjs");
const {rehearsal} = require("./report.cjs");
const states = {pending:"Pendiente", clarified:"Aclarada", escalated:"Escalada"};
const hex = /^[a-f0-9]{64}$/;
function validReview(b, mode) {
  const clean = (s,n) => typeof s === "string" && s.length <= n && s.trim() &&
    !/[\x00-\x1f\x7f]/.test(s);
  return b && Object.keys(b).sort().join() === "id,mode,note,owner,revision,state,version" &&
    ["demo","live"].includes(mode) && b.mode === mode &&
    typeof b.id === "string" && hex.test(b.id) &&
    typeof b.revision === "string" && hex.test(b.revision) &&
    Number.isSafeInteger(b.version) && b.version >= 0 &&
    typeof b.state === "string" && Object.hasOwn(states,b.state) &&
    clean(b.owner,60) && clean(b.note,500);
}
function cases(data) {
  return [...data.entries,...data.balances].map(item => {
    const id = digest(JSON.stringify([data.demo ? "demo":"live",
      item.ref ? ["order",item.week,item.ref] : ["stock",item.product]]));
    const revision = digest(JSON.stringify([id,item]));
    return {id,revision,item};
  });
}
function ref(db,mode,id) {
  if (db.projectId !== project || !["demo","live"].includes(mode) || !hex.test(id)) throw Error();
  return db.doc((db.reviewPath || path) + (mode === "demo" ? "/demoReviews/" : "/reviews/") + id);
}
async function loadReviews(db,mode,data,reader=db) {
  const list = cases(data);
  const saved = new Map();
  for (let i=0;i<list.length;i+=100) {
    const docs = await reader.getAll(...list.slice(i,i+100).map(c=>ref(db,mode,c.id)));
    for (const doc of docs) if (doc.exists) saved.set(doc.id,doc.data());
  }
  return saved;
}
async function saveReview(db,actor,check,report,mode,b) {
  if (db.projectId !== project || !validReview(b,mode)) return {code:400};
  return db.runTransaction(async tx => {
    if (!await check(tx)) return {code:403};
    const data = mode === "demo" ? rehearsal(true) : await report(db,true,tx);
    const current = cases(data).find(c=>c.id === b.id);
    if (!current || current.revision !== b.revision) return {code:409};
    const doc = ref(db,mode,b.id);
    const previous = (await tx.get(doc)).data();
    if ((previous?.version ?? 0) !== b.version) return {code:409};
    const record = {revision:b.revision, version:b.version+1, state:b.state,
      owner:b.owner.trim(), note:b.note.trim(), actor:digest(actor.uid).slice(0,12), at:Date.now()};
    // Older cards contain just their latest decision. Preserve it exactly once.
    const history = doc.collection("history");
    if (previous && !previous.historyStart) {
      tx.create(history.doc(String(previous.version)),previous);
    }
    record.historyStart = previous?.historyStart ?? previous?.version ?? 1;
    record.from = previous?.state ?? null;
    record.changedSource = !!previous && previous.revision !== b.revision;
    record.editor = actor.displayName?.trim().slice(0,80) || "";
    tx.create(history.doc(String(record.version)),record);
    tx.set(doc,record);
    return {code:200,record};
  });
}
// Read a bounded page against the exact card version shown to the administrator.
async function reviewHistory(db,mode,b) {
  if (!b || Object.keys(b).sort().join() !== "cursor,id,mode,version" ||
      mode !== b.mode || typeof b.id !== "string" || !hex.test(b.id) ||
      !Number.isSafeInteger(b.version) || !Number.isSafeInteger(b.cursor) ||
      b.cursor < 1 || b.cursor > b.version) return {code:400};
  const doc = ref(db,mode,b.id);
  return db.runTransaction(async tx => {
    const current = (await tx.get(doc)).data();
    if (!current || current.version !== b.version) return {code:409};
    const first = current.historyStart ?? current.version;
    if (b.cursor < first) return {code:400};
    if (!current.historyStart) return {code:200,rows:[current],next:0};
    const low = Math.max(first,b.cursor-9);
    const refs = [];
    for (let i=b.cursor;i>=low;i--) refs.push(doc.collection("history").doc(String(i)));
    const rows = (await tx.getAll(...refs)).map(s=>s.data()).sort((a,b)=>b.version-a.version);
    if (rows.some((r,i)=>r?.version !== b.cursor-i)) throw Error("Incomplete review history");
    return {code:200,rows,next:low>first ? low-1 : 0};
  },{readOnly:true});
}
module.exports = {reviewHistory,validReview,loadReviews,saveReview,cases,states};
