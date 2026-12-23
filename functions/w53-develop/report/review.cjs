"use strict";
const {actions} = require("./report.cjs");
const esc = value => String(value).replace(/[&<>"']/g, c =>
  ({"&":"&amp;", "<":"&lt;", ">":"&gt;", '"':"&quot;", "'":"&#39;"}[c]));
const groups = {orders:"Pedidos y líneas",stock:"Existencias",verify:"Pedidos por confirmar"};
function order(e) {
  const has = reason => e.reasons.includes(reason);
  const week = "W" + String(e.week).padStart(2,"0");
  const pending = e.state === "pending" || (!e.closed && has("emptyHeader"));
  const uncertain = has("orphanLines") || has("ambiguousCycle") || has("unresolvedLine");
  const verify = !pending && !uncertain && e.lineCount > 0;
  const badge = pending ? "En espera" : has("emptyHeader") ? "Sin líneas al cierre" :
    uncertain ? actions[e.reasons[0]][0] : e.closed ? "Por confirmar" : "Semana abierta";
  const action = pending ? "Espera al cierre y deja pasar diez minutos desde el último cambio." :
    has("emptyHeader") ? "Puede ser un carrito abandonado. Confirma con el socio si intentó comprar." :
    verify ? "Contrasta las líneas recibidas con el socio si hay dudas. El carrito original no indica cuántas esperaba guardar." : "";
  const checks = pending ? [] : e.reasons.filter(r=>r!=="emptyHeader")
    .map(r=>actions[r].join(" · "));
  return {week, group:verify?"verify":"orders", badge, title:e.member, id:e.id,
    info:week+" · Ref. "+e.ref+" · Líneas recibidas "+e.lineCount,
    action, details:[...checks,...e.details.map(d=>d.quantity+" × "+d.name+" · "+d.vendor)]};
}
function stock(s) {
  const pending = s.reason === "pendingStock";
  const unknown = !!s.warning || s.difference == null;
  const deficit = !unknown && s.expected < 0;
  const badge = s.warning || (pending ? "En espera" : unknown ? "Sin verificar" :
    deficit ? "Faltan "+(-s.expected)+" uds." : s.observed < 0 ? "Saldo negativo" : "Descuadre");
  const action = pending ? "Actualiza el informe en diez minutos." :
    unknown ? "Revisa las líneas, la semana y el producto antes de contar unidades." :
      deficit ? "Confirma con el productor qué cantidad puede entregar." :
        "Comprueba el recuento físico, las reposiciones y los ajustes con el productor.";
  return {group:"stock", week:"", badge, id:s.product, title:s.label?.name || "Producto sin identificar",
    info:s.label?.companyName || "Productor sin identificar", action,
    values:unknown ? null : [s.initial,s.netUnits,s.expected,s.observed,s.difference],
    details:s.orders?.length ? ["Referencias relacionadas · "+s.orders.join(", ")] : []};
}
const {cases,states} = require("./followup.cjs");
function status(c,r) {
  return r?.revision === c.revision ? r.state : "pending";
}
const timestamp = new Intl.DateTimeFormat("es-ES",{dateStyle:"medium",timeStyle:"medium",
  timeZone:"Europe/Madrid"});
function historyHtml(rows,viewer) {
  return rows.map(r=>{
    const author = r.actor === viewer ? "Tú" : r.editor || "Administrador";
    const change = !r.from ? (r.version === 1 ? "Registro inicial" : "Última revisión conservada") :
      r.from === r.state ? "Sin cambio de estado" : states[r.from]+" → "+states[r.state];
    return `<li><strong>V${esc(r.version)} · ${change}${!r.from || r.from===r.state ? " · "+states[r.state] : ""}</strong>
      <small>${esc(timestamp.format(r.at))} Madrid · Autor · ${esc(author)} (${esc(r.actor)})</small>
      ${r.changedSource ? "<small>Los datos cambiaron y la ficha volvió a pendiente antes de esta revisión.</small>" : ""}
      <div>Responsable · ${esc(r.owner)}</div><p>${esc(r.note)}</p>
      ${r.version>1 && !r.historyStart ? "<small>Las revisiones anteriores no están disponibles.</small>" : ""}</li>`;
  }).join("");
}
function followup(c,r,readOnly=false) {
  const state = status(c,r);
  const stale = r && r.revision !== c.revision;
  const stamp = r && timestamp.format(r.at);
  return `<div class="tracking" data-id="${c.id}" data-revision="${c.revision}" data-version="${r?.version || 0}">
    <strong>${states[state]}</strong>
    ${stale ? '<p class="attention">Han cambiado los datos. Revisa de nuevo. Seguimiento anterior · '+states[r.state]+'</p>' : ""}
    ${r ? `<small>Responsable · ${esc(r.owner)} · ${esc(stamp)} Madrid</small><p>${esc(r.note)}</p>` : "<small>Sin asignar</small>"}
    ${r ? `<details class="timeline"><summary>Historial de cambios</summary><ol></ol>
      <button type="button" data-cursor="${r.version}">Consultar historial</button>
      <small role="status"></small></details>` : "<small>Sin revisiones guardadas</small>"}
    ${readOnly ? "" : `<details><summary>Editar seguimiento</summary>
    <form><label>Estado<select name="state">${Object.entries(states).map(([v,label])=>
      '<option value="'+v+'"'+(state===v?' selected':'')+'>'+label+'</option>').join("")}</select></label>
    <label>Responsable<input name="owner" required maxlength="60" autocomplete="off" placeholder="Turno o alias" value="${esc(r?.owner || "")}"></label>
    <label>Observaciones<textarea required name="note" maxlength="500" rows="3" placeholder="Evidencia y siguiente paso. Evita datos personales.">${esc(stale ? "" : r?.note || "")}</textarea></label>
    <button>Guardar seguimiento</button> <button type="reset">Cancelar</button></form></details>
    <p role="status"></p>`}</div>`;
}
function card(e,readOnly) {
  const numbers = e.values?.map((n,i)=>`<div><strong>${esc(n)}</strong>${["Cierre","Uds. netas","Previsto","Actual","Diferencia"][i]}</div>`).join("");
  return `<article data-state="${status(e.c,e.r)}" data-group="${e.group}" data-week="${e.week}">
    <div><span class="badge ${e.group==="verify"?"pending":"check"}">${esc(e.badge)}</span>
    <h3>${esc(e.title)}</h3><code>${esc(e.id)}</code></div>
    <div><small>${esc(e.info)}</small>${numbers?'<div class="counts">'+numbers+'</div>':""}
    <p>${esc(e.action)}</p>${e.details.map(s=>'<div class="line">'+esc(s)+'</div>').join("")}</div>
    ${followup(e.c,e.r,readOnly)}</article>`;
}
// This list is informational. Keep it outside cases(), review state and notifications.
function rejectedDrafts(ids) {
  if (!ids?.length) return "";
  return `<details data-rejected class="note"><summary>W01 · Borradores rechazados por falta de existencias (${ids.length})</summary>
    <p>La compra no se guardó. No prepares unidades ni contactes con el socio por este rechazo.</p>
    <ul>${ids.map(id=>`<li>Pedido <code>${esc(id)}</code></li>`).join("")}</ul></details>`;
}
function review(data,saved=new Map(),readOnly=false) {
  const cards = cases(data).map(c=>({... (c.item.ref ? order(c.item) : stock(c.item)),c,r:saved.get(c.id)}));
  const sections = Object.entries(groups).map(([key,title]) => {
    const rows = cards.filter(c=>c.group===key);
    return `<section><header><h2>${title}</h2><span></span></header>${rows.map(e=>card(e,readOnly)).join("")}</section>`;
  });
  const note = data.available ?
    "El saldo previsto se obtiene restando al cierre de W53 las unidades netas posteriores. Diferencia = actual − previsto. Las reposiciones requieren contraste manual." :
    data.beforeClose ? "Cierre pendiente · 4 de enero de 2027, 00:00 Madrid. Aún no se pueden comparar existencias." :
      "Falta una referencia de cierre válida. No se pueden verificar los saldos.";
  return `<div class="brand"><b>Regüerta</b><span>${data.demo?"ENSAYO · PEDIDOS FICTICIOS":data.production?"PRODUCCIÓN · SEGUIMIENTO":"DEVELOP · SEGUIMIENTO"}</span></div>
    <h1>Revisión previa al reparto</h1>
    <p class="meta">W53, W01 y W02 · ${data.demo?"Fecha simulada":"Consulta"} · ${esc(data.time)} Madrid</p>
    <p class="note ${data.available?"":"attention"}">${note}</p>
    ${rejectedDrafts(data.rejected)}
    <nav aria-label="Filtros de reparto">
    <select id="group" aria-label="Grupo"><option value="">Todos los grupos</option>
    ${Object.entries(groups).map(([k,g])=>'<option value="'+k+'">'+g+' ('+cards.filter(c=>c.group===k).length+')</option>').join("")}</select>
    <select id="week" aria-label="Semana"><option value="">Todas las semanas</option><option>W53</option><option>W01</option><option>W02</option></select>
    <select aria-label="Estado guardado" id="statusFilter"><option value="">Todos los estados</option><option value="open">Sin aclarar</option><option value="pending">Pendiente</option><option value="escalated">Escalada</option><option value="clarified">Aclarada</option></select><button>Imprimir selección</button><output aria-live="polite"></output></nav>
    <p class="hint">Las existencias se muestran con todas las semanas. ${readOnly?"Consulta el historial de cada ficha.":data.demo?"El seguimiento ficticio se guarda aparte. Usa solo datos inventados.":"El seguimiento se comparte entre administradores."} Esta vista no modifica pedidos ni existencias.</p>
    <p id="printFilter"></p><p id="empty" class="empty" hidden>Sin fichas para esta selección.</p>
    ${sections.join("")}`;
}
module.exports = {review,followup,historyHtml,rejectedDrafts};
