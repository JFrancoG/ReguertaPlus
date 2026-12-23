"use strict";
const {isDeepStrictEqual} = require("node:util");
const {inspect} = require("./inspection.cjs");

const reasons = {
  pending: ["Carrito abierto", "Espera al cierre antes de contactar con el socio."],
  "empty-at-close": ["Sin líneas al cierre", "Consulta al socio si intentó comprar o abandonó el carrito. No prepares unidades por esta cabecera."],
  "review-header": ["Cabecera dudosa", "Comprueba la semana y si el socio tiene otro pedido antes de sumar cantidades."],
  "invalid-line": ["Línea sin validar", "Comprueba la cabecera, el socio, el producto y la cantidad. Excluye la línea hasta aclararlo."],
  "duplicate-review": ["Posible duplicado", "Compara las líneas del mismo socio con su pedido antes de contar ambas."],
  shortage: ["Faltan unidades", "Confirma con el productor qué cantidad puede entregar y acuerda el reparto con los socios."],
  unexplained: ["Saldo sin explicar", "Contrasta el recuento físico y las reposiciones con el productor antes de ajustar."],
  invalid: ["Datos dudosos", "Revisa las líneas y el saldo inicial. No ajustes existencias con estos datos."],
  "invalid-baseline": ["Referencia incorrecta", "Verifica el producto y recupera la referencia de esta semana."],
  untracked: ["Sin saldo inicial", "Obtén del productor el saldo al abrir la semana y las reposiciones."],
  verify: ["Por confirmar", "Contrasta estas líneas con el socio si hay dudas. La aplicación antigua no registra el tamaño previsto del carrito."],
};
function describe({headers, rows, states, items, summary, w, now}) {
  const name = id => items.get(id)?.doc.get("name") || id || "Sin producto";
  const member = h => [h?.get("name"),h?.get("surname")].filter(Boolean).join(" ") ||
    h?.get("userId") || "Socio sin identificar";
  const detail = r => r.id + " · " + name(r.get("productId")) + " × " + r.get("quantity");
  const entries = [];
  function add(reason, id, validLines) {
    const [badge, action] = reasons[reason];
    const entry = {reason, id, badge, action, details: []};
    if (["pending","empty-at-close","review-header","verify"].includes(reason)) {
      const header = headers.find(h => h.id === id);
      entry.group = reason === "verify" ? "verify" : "orders";
      entry.title = member(header);
      entry.details = rows.filter(r => r.get("orderId") === id).map(detail);
      entry.message = validLines == null ? "Pedido " + id :
        "Pedido " + id + " · Líneas válidas observadas " + validLines;
    } else if (reason === "invalid-line") {
      const row = rows.find(r => r.id === id);
      entry.group = "orders";
      entry.title = name(row.get("productId"));
      entry.message = "Pedido indicado " + row.get("orderId");
      entry.details.push(detail(row));
    } else {
      entry.group = "stock";
      const item = items.get(id);
      const state = states.docs.find(s => s.id === id)?.data();
      entry.title = name(id);
      entry.message = item?.doc.get("companyName") || "Productor sin identificar";
      const counted = item?.doc.get("stock");
      const units = item?.units;
      if (state?.cycle === w.key && [state.opening,state.replenished,units,counted].every(Number.isSafeInteger) &&
          !["invalid","duplicate-review","invalid-baseline"].includes(reason)) {
        const expected = state.opening + state.replenished - units;
        if (reason === "shortage") entry.badge = "Faltan " + (-expected) + (expected === -1 ? " unidad" : " unidades");
        entry.numbers = [state.opening,state.replenished,units,expected,counted,counted-expected];
      } else {
        entry.message += " · Saldo teórico sin validar";
      }
      entry.details = rows.filter(r => r.get("productId") === id)
        .map(r => "Pedido " + r.get("orderId") + " · " + detail(r));
    }
    entries.push(entry);
  }
  for (const issue of summary.issues) {
    const split = issue.indexOf(":");
    add(issue.slice(0,split), issue.slice(split+1));
  }
  for (const order of summary.unverified) add("verify", order.id, order.validLines);
  return {key:w.key, now, closed:summary.closed, end:w.end.toMillis(), headers:summary.headers,
    lines:summary.lines, entries, rejected:summary.rejected || []};
}

// The isolated harness supplies a synthetic verified identity and an independent grant.
// No client-supplied role or remote Firebase credentials are accepted.
async function report(db, actor, grants, portal = false) {
  if (db.projectId !== "demo-w53-lab" || process.env.GCLOUD_PROJECT !== db.projectId ||
      process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:52936") throw Error("Solo emulador");
  if (actor?.disabled !== false || actor.emailVerified !== true || !grants.has(actor.uid)) throw Error("Acceso denegado");
  return db.runTransaction(async tx => {
    const base = "develop/plus-collections/";
    const link = await tx.get(db.doc(base + "authLinks/" + actor.uid));
    const id = link.get("memberId");
    if (!id || typeof id !== "string" || id.includes("/")) throw Error("Acceso denegado");
    const member = await tx.get(db.doc(base + "users/" + id));
    const roles = member.get("roles");
    if (member.get("authUid") !== actor.uid || member.get("isActive") !== true ||
        !Array.isArray(roles) || !roles.includes("admin") || !roles.includes("member")) throw Error("Acceso denegado");
    const snapshot = await inspect(db, tx);
    if (!snapshot || snapshot.updates.length || !isDeepStrictEqual(snapshot.report.data(), snapshot.summary)) {
      throw Error("Conciliación pendiente");
    }
    if (portal) return portalReview(db,tx,snapshot);
    return describe(snapshot);
  }, {readOnly:true});
}
// Use the admin portal's actual weekly checks and case builder against the
// simulator clock. Firestore creation dates are wall time, outside W01.
async function portalReview(db,tx,snapshot) {
  const {labelled} = require("../../w53-develop/report/report.cjs");
  const {fingerprint} = require("../../w53-develop/audit.cjs");
  const {headers,rows,items,summary,w,now} = snapshot;
  if (w.key !== "2027-W01") throw Error("Solo W01");
  const root = "develop/collections/";
  const rejected = summary.rejected || [];
  const dated = docs=>new Map(docs.map(d=>[d.id,{...d.data(),
    created:w.start.toMillis(),updated:w.start.toMillis(),version:d.updateTime.toMillis()}]));
  const data = {
    orders:dated(headers.filter(h=>!rejected.includes(h.id))),
    lines:dated(rows),
    products:new Map([...items].map(([id,item])=>[id,item.doc.data()])),
    users:new Map((await tx.get(db.collection(root+"users"))).docs.map(d=>[d.id,d.data()])),
  };
  const model = await labelled(db,tx,data,now,null,true,root,fingerprint(data.users));
  return {...model,demo:true,rejected};
}
module.exports = {report, describe};
