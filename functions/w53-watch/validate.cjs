"use strict";
const {createHash} = require("node:crypto");
const project = "reguerta-9f27f";
const cutoff = Date.parse("2027-01-04T00:00:00+01:00");
const ref = value => typeof value === "string" && /^[a-f0-9]{20}$/.test(value);
const hash = value => typeof value === "string" && /^[a-f0-9]{64}$/.test(value);
const map = m => m && typeof m === "object" && !Array.isArray(m) && Object.keys(m).every(ref);

function validate(doc) {
  return validateWithEvidence(doc, null);
}

// The Develop entry point retains its original 2025 exception. The separate
// production preview supplies exact line versions joined to the Plus archive.
function validateWithEvidence(doc, evidence) {
  if (!doc.exists) return "FALTA_REFERENCIA";
  const x = doc.data();
  if (x.project !== project || x.schema !== 2 || x.cutoff !== cutoff) return "CORTE_INVALIDO";
  const at = doc.createTime.toMillis();
  if (at < cutoff || at >= cutoff + 3600000 || !doc.createTime.isEqual(doc.updateTime)) return "FECHA_INVALIDA";
  if (typeof x.payload !== "string" || Buffer.byteLength(x.payload) > 950000 ||
      createHash("sha256").update(x.payload).digest("hex") !== x.sha256) return "SHA256_INVALIDO";
  let data;
  try { data = JSON.parse(x.payload); } catch { return "JSON_INVALIDO"; }
  if (!map(data?.orders) || !map(data.lines) || !map(data.products) ||
      !Object.values(data.orders).every(hash) || !Object.keys(data.products).length) return "ESTRUCTURA_INVALIDA";
  if (!Object.values(data.products).every(n => Number.isSafeInteger(n) && n >= 0)) return "REVISAR_SALDOS";
  for (const [id, l] of Object.entries(data.lines)) {
    const archived = evidence === null ? l?.archiveYear === 2025 && l.w === 2 :
      l && [1, 2].includes(l.w) && evidence?.get(id) === JSON.stringify([l.w, l.v, l.o, l.p, l.q]);
    if (!l || ![53, 1, 2].includes(l.w) || !hash(l.v) || !ref(l.o) || !ref(l.p) ||
        !Number.isSafeInteger(l.q) || l.q <= 0 || (!archived && !Object.hasOwn(data.products, l.p)) ||
        (l.w === 53 && !Object.hasOwn(data.orders, l.o))) return "REVISAR_LINEAS";
  }
  return "OK";
}

function auditStatus(log, test = false) {
  if (!log) return "SIN_REGISTRO";
  if (log.preview !== test || !Array.isArray(log.weeks) ||
      log.weeks.map(w => w?.week).join(",") !== "53,1,2") return "AUDITORIA_INCOMPLETA";
  const counts = [log.flagged, log.closeChanges, log.stockReviews];
  if (!counts.every(n => Number.isSafeInteger(n) && n >= 0)) return "RESUMEN_INVALIDO";
  return counts.some(Boolean) ? "REVISAR_INCIDENCIAS" : "OK";
}

module.exports = {validate, validateWithEvidence, project, cutoff, auditStatus};
