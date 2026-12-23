"use strict";
const fs = require("node:fs");
const path = require("node:path");
const esc = (x) => String(x).replace(/[&<>"']/g, (c) =>
  ({"&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"}[c]));
function entry(e) {
  const state = {check: "Revisar", pending: "Esperar", ok: "Informativa"}[e.state];
  const tags = [e.state, e.waivers && "waiver", e.reasons.includes("wrongProducer") && "vendor"]
    .filter(Boolean).join(" ");
  const choices = e.baskets == null ? "" :
    ` · Cestas <b>${e.baskets}</b> · Renuncias <b>${e.waivers}</b>`;
  return `<article data-tags="${tags}">
    <div><span class="badge ${e.state}">${state}</span>
    <h3>${esc(e.member)}</h3><code>${esc(e.id)}</code>
    <small>Ref. ${esc(e.ref)}</small></div>
    <div><small>Compromiso · ${e.obligation}${choices}</small>
    ${e.checks.map(([reason, action]) => `<p><b>${esc(reason)}</b><br>${esc(action)}</p>`).join("")}
    ${e.details.map((d) => `<div class="line${d.wrong ? " wrong" : ""}">${esc(d.quantity)} × ${esc(d.name)} · ${esc(d.vendor)}${d.wrong ? " · Fuera de turno" : ""}</div>`).join("")}</div>
    <label><input type="checkbox"> Revisado</label></article>`;
}

const changes = {
  headerCreated: "Pedido añadido", headerDeleted: "Pedido retirado de W53",
  headerUpdated: "Pedido modificado", lineCreated: "Línea añadida",
  lineUpdated: "Línea modificada", lineDeleted: "Línea retirada del ámbito revisado",
  lineMoved: "Cambio de pedido o semana", unresolvedMovement: "Movimiento sin verificar",
  wrongProducerAtWrite: "Productor fuera de turno al guardar",
  unresolvedProducer: "Productor sin verificar", verifyWriteWindow: "Verificar fecha de escritura",
  orphanLines: "Línea sin pedido",
};
const review = '<label><input type="checkbox"> Revisado</label>';
function product(item) {
  if (!item.product) return "";
  return `<p>${esc(item.label?.name || "Producto sin identificar")} · ${esc(item.label?.companyName || "Productor sin identificar")}</p>
    <small>Ref. producto ${esc(item.product)}</small>`;
}

function movement(item) {
  const wrong = item.reasons.includes("wrongProducerAtWrite");
  return `<article data-tags="change check${wrong ? " vendor" : ""}">
    <div><span class="badge check">Tras el cierre</span>
    <h3>${esc(item.member || "Sin identificar")}</h3><code>${esc(item.id || "")}</code>
    <small>Ref. pedido ${esc(item.ref)}</small></div>
    <div><b>${item.reasons.map((key) => esc(changes[key] || key)).join(" · ")}</b>
    ${item.activeWeek ? "<p>Guardado en W0" + esc(item.activeWeek) + "</p>" : ""}
    ${item.line ? "<small>Ref. línea " + esc(item.line) + "</small>" : ""}
    ${product(item)}</div>${review}</article>`;
}

const {reasons: adjustmentReasons} = require("./adjust.cjs");
function recordHtml(r) {
  const date = new Intl.DateTimeFormat("es-ES", {timeZone: "Europe/Madrid",
    dateStyle: "short", timeStyle: "medium"}).format(r.at);
  return `<li><b>${esc(r.name)} · ${esc(r.before)} → ${esc(r.after)} unidades</b>
    <br>${esc(r.reason)}<br><small>${esc(date)} Madrid · Admin ${esc(r.actor)} · Ref. ${esc(r.revision.slice(0, 12))}
    <br>Producto ${esc(r.product)} · Cierre ${esc(r.opening)} · Unidades netas ${esc(r.units)}</small></li>`;
}

function adjustment(item, demo) {
  if (!item.revision || !item.label?.name) {
    return '<p class="attention">Sin autorización disponible. Verifica los datos y actualiza el informe.</p>';
  }
  return `<details class="adjust"><summary>${demo ? "Ensayar corrección" : "Revisar corrección"}</summary>
    <form data-revision="${esc(item.revision)}" data-product="${esc(item.product)}" data-mode="${demo ? "demo" : "live"}">
    <p><b>${demo ? "Simulación sin guardar" : "Ajuste real en Develop"} · ${esc(item.observed)} → ${esc(item.expected)} unidades</b></p>
    <p>Comprueba el recuento, las reposiciones, las mermas y los pedidos pendientes. Si el saldo previsto no coincide, cancela.</p>
    <label>Motivo<select required name="reason"><option value="">Elige una comprobación</option>
    ${[...adjustmentReasons].map(([value, name]) => `<option value="${value}">${esc(name)}</option>`).join("")}</select></label>
    <label>Escribe el saldo comprobado<input name="target" type="number" step="1" min="${item.expected}" max="${item.expected}" required></label>
    <label><input name="confirm" type="checkbox" required> Confirmo el saldo y el motivo</label>
    <p><button type="submit">${demo ? "Simular autorización" : "Autorizar y guardar ajuste"}</button>
    <button class="cancel" type="button">Cancelar</button></p></form>
    <p role="status"></p></details>`;
}

function balance(items, demo, records) {
  const reasons = {negativeStock: "Existencias negativas", stockMismatch: "Descuadre",
    unresolvedStock: "Saldo sin verificar", pendingStock: "Esperar diez minutos"};
  return `<section data-week="stock"><header><h2>Existencias</h2><span>Balance conjunto · W53, W01 y W02</span></header>
    <p class="note">Al saldo de cierre se le restan las unidades netas pedidas desde entonces. La diferencia es el saldo actual menos el previsto. Un guion indica un dato sin verificar. Contrasta también las reposiciones y los ajustes manuales.</p>
    ${items.map((item) => {
    const pending = item.reason === "pendingStock";
    const diff = item.difference;
    return `<article data-tags="stock ${pending ? "pending" : "check"}">
      <div><span class="badge ${pending ? "pending" : "check"}">${reasons[item.reason]}</span>${product(item)}</div>
      <div><h3>Diferencia · ${diff == null ? "Sin calcular" : (diff > 0 ? "+" : "") + esc(diff)}</h3>
      <p>Cierre ${esc(item.initial ?? "—")} · Unidades netas ${esc(item.netUnits ?? "—")}<br>
      Previsto ${esc(item.expected ?? "—")} · Actual ${esc(item.observed ?? "—")}</p>
      ${item.orders.length ? "<small>Ref. de pedidos relacionados (hasta 10) · " + item.orders.map(esc).join(", ") + "</small>" : ""}
      ${records ? adjustment(item, demo) : ""}
      </div>${review}</article>`;
  }).join("") || '<div class="empty">Sin diferencias de existencias detectadas.</div>'}
    <div class="nomatch" hidden>No hay casos para este filtro.</div></section>`;
}

function section(w, entries, demo, comparison, production) {
  const movements = comparison?.changes.filter((item) => item.week === w.week) || [];
  const week = w.week === 53 ? "W53" : "W0" + w.week;
  const dates = w.week === 53 ? "28 dic 2026 – 3 ene 2027" :
    w.week === 1 ? "4 – 10 enero 2027" : "11 – 17 enero 2027";
  const turn = w.week === 1 ? "par" : "impar";
  const items = entries.filter((e) => e.week === w.week);
  const counters = [["Analizados", w.reviewed], ["Con cesta", w.baskets],
    ["Con renuncia", w.waivers], ["Opcionales¹", w.optionalWaivers],
    ["Incidencias²", w.flagged], ["En espera", w.pending]];
  const empty = w.reviewed ? "Sin incidencias ni renuncias que revisar." :
    "Aún no hay pedidos evaluables de esta semana.";
  return `<section data-week="${week}">
    <header><h2>${week}</h2><strong>${dates}</strong><span>${demo ? "ENSAYO · " : ""}Turno ${turn} de 2026 + semanales</span></header>
    <div class="counts">${counters.map(([k, v], i) =>
      `<div class="${i === 4 && v ? "attention" : ""}"><strong>${v}</strong>${k}</div>`).join("")}</div>
    ${movements.map(movement).join("")}
    ${items.map(entry).join("") || (movements.length ? "" : `<div class="empty"><b>${empty}</b><br>${w.historical} cabeceras históricas excluidas. Generar otra copia antes del reparto.</div>`)}
    <div class="nomatch" hidden>No hay casos para este filtro.</div>
    <footer>${demo ? "Ensayo · Datos ficticios" : (production ? "Producción · " : "Develop · ") + w.historical + " cabeceras históricas excluidas"} · ${week} &nbsp; / &nbsp; Uso interno</footer></section>`;
}

function render(report) {
  const mark = report.demo ? "ENSAYO · PEDIDOS FICTICIOS" : "DEVELOP · SOLO LECTURA";
  const style = fs.readFileSync(path.join(__dirname, "style.css"), "utf8");
  const script = fs.readFileSync(path.join(__dirname, "controls.js"), "utf8");
  return `<!doctype html><html lang="es"><meta charset="utf-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
  <title>Regüerta · ${mark} · W53, W01 y W02</title><style>${style}</style>
  <body class="${report.demo ? "demo" : ""}"><main>
${fragment(report)}</main>
  <script>${script}</script></body></html>`;
}
function fragment(report, records) {
  const mark = report.demo ? "ENSAYO · PEDIDOS FICTICIOS" :
    report.production ? "PRODUCCIÓN · SOLO LECTURA" : records ? "DEVELOP · ADMINISTRACIÓN" : "DEVELOP · SOLO LECTURA";
  return `  <div class="brand"><b>Regüerta</b><span>${mark}</span></div>
  <h1>Revisión antes del reparto</h1>
  <p class="meta">Administración · ${report.demo ? "Fecha simulada" : "Copia generada"} el ${esc(report.time)} · Madrid</p>
  <p class="guide">${report.demo ? "Simulación fija con datos ficticios. Las marcas son temporales y el pedido en espera no cambia al actualizar. " : ""}Contrasta cada incidencia con el pedido original. Confirma la elección del socio antes de retirar una cesta. La revisión semanal espera diez minutos tras cada guardado. Los cambios desde el cierre se muestran de inmediato.</p>
  <p class="note ${report.comparison ? "" : "attention"}"><b>Cierre de W53 · 4 ene 2027, 00:00 Madrid</b><br>
  ${report.comparison ? `Cambios en pedidos y líneas · ${report.comparison.changes.length} · Productos para revisar · ${report.comparison.stock.length}. Cada cambio se muestra por separado del recuento semanal.` :
    report.beforeClose ? "Cierre pendiente. Los cambios y las existencias se compararán cuando esté disponible la referencia." :
      "Comparación incompleta. Falta una referencia válida. Verifica la auditoría antes del reparto."}</p>
  ${report.rejected?.length ? require("./review.cjs").rejectedDrafts(report.rejected) : ""}
  <nav aria-label="Filtros">
    <select aria-label="Semana" id="week"><option value="">Todas las semanas</option><option>W53</option><option>W01</option><option>W02</option></select>
    <select aria-label="Motivo" id="kind"><option value="">Todos los casos</option><option value="change">Cambios tras el cierre</option><option value="stock">Existencias</option><option value="check">Incidencias</option><option value="waiver">Renuncias</option><option value="vendor">Productor fuera de turno</option><option value="pending">En espera</option><option value="ok">Informativas</option></select>
    <output aria-live="polite"></output><button type="button">Imprimir / PDF</button>
  </nav>
  <p class="hint">El balance conjunto solo se muestra con todas las semanas. Las marcas de revisión duran hasta recargar la página. Imprime la selección para conservarlas.</p>
  <div id="printFilter"></div>
  ${report.weeks.map((w) => section(w, report.entries, report.demo, report.comparison, report.production)).join("")}
  ${report.comparison ? balance(report.comparison.stock, report.demo, records) : ""}
  ${records ? `<details class="history"><summary>${report.demo ? "Registro de ensayo · Temporal" : "Historial de ajustes · Últimos 30"}</summary>
    <p>${report.demo ? "Se borra al actualizar, cambiar de modo o salir." : "Cada autorización guarda el saldo anterior, el nuevo, el motivo y la referencia del administrador."}</p>
    <ol>${records.map(recordHtml).join("")}</ol><p class="emptyLog">Sin ajustes registrados.</p></details>` : ""}
  <aside>¹ Renuncias de socios sin obligación esa semana. No implican incumplimiento.<br>
  ² Pedidos o casos que requieren revisión, contados una vez aunque tengan varios motivos. Las cifras de cesta y renuncia cuentan pedidos y pueden coincidir.<br>
  ${records ? "Revisado es una marca temporal. Solo una autorización expresa en Develop modifica existencias. Los pedidos permanecen intactos." : "Esta copia no se actualiza sola. No modifica pedidos, existencias ni penalizaciones."}</aside>`;
}
module.exports = {render, fragment, recordHtml};
