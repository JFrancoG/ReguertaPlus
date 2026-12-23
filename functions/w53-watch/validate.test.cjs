"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {createHash} = require("node:crypto");
const {cutoff, project, validate, auditStatus} = require("./validate.cjs");
const ref = "a".repeat(20);
const hash = "b".repeat(64);
const fixture = {orders: {[ref]: hash}, lines: {[ref]: {o: ref, w: 53, v: hash, p: ref, q: 1}},
  products: {[ref]: 20}};
function doc(data = fixture, change = {}, at = cutoff + 900000) {
  const payload = JSON.stringify(data);
  const time = {toMillis: () => at, isEqual: other => time === other};
  return {exists: true, createTime: time, updateTime: time, data: () => ({
    project, cutoff, schema: 2, payload, sha256: createHash("sha256").update(payload).digest("hex"), ...change})};
}
test("Madrid cutoff, schema, document version and digest", () => {
  assert.equal(cutoff, 1799017200000);
  assert.equal(validate(doc()), "OK");
  assert.equal(validate({exists: false}), "FALTA_REFERENCIA");
  for (const change of [{project: "other"}, {schema: 1}, {cutoff: cutoff + 1}]) {
    assert.equal(validate(doc(fixture, change)), "CORTE_INVALIDO");
  }
  assert.equal(validate(doc(fixture, {sha256: "wrong"})), "SHA256_INVALIDO");
  assert.equal(validate(doc(fixture, {}, cutoff + 3600000)), "FECHA_INVALIDA");
  assert.equal(validate({...doc(), updateTime: {}}), "FECHA_INVALIDA");
});
test("malformed hashes, products and lines require review", () => {
  assert.equal(validate(doc({...fixture, orders: {[ref]: 3}})), "ESTRUCTURA_INVALIDA");
  assert.equal(validate(doc({...fixture, products: {[ref]: -1}})), "REVISAR_SALDOS");
  assert.equal(validate(doc({...fixture, orders: {}})), "REVISAR_LINEAS");
});
test("only complete non-preview audits pass, findings remain distinct", () => {
  const summary = {preview: false, weeks: [53, 1, 2].map(week => ({week})),
    flagged: 0, closeChanges: 0, stockReviews: 0};
  assert.equal(auditStatus(summary), "OK");
  assert.equal(auditStatus(), "SIN_REGISTRO");
  assert.equal(auditStatus({...summary, preview: true}), "AUDITORIA_INCOMPLETA");
  assert.equal(auditStatus({...summary, weeks: []}), "AUDITORIA_INCOMPLETA");
  assert.equal(auditStatus({...summary, flagged: 1}), "REVISAR_INCIDENCIAS");
  assert.equal(auditStatus({...summary, stockReviews: undefined}), "RESUMEN_INVALIDO");
});
