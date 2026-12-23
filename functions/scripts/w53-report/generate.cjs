"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const {Firestore} = require("@google-cloud/firestore");
const {snapshot, project} = require("../../w53-develop/audit.cjs");
const {develop, example} = require("../../w53-develop/report/report.cjs");
const {render} = require("../../w53-develop/report/render.cjs");

async function main() {
  const [mode, dir] = process.argv.slice(2);
  assert.equal(process.argv.length, 4);
  assert.ok(["--read-develop", "--example"].includes(mode));
  assert.ok(!process.env.FIRESTORE_EMULATOR_HOST);
  assert.ok(path.isAbsolute(dir));
  const folder = fs.statSync(dir);
  assert.ok(folder.isDirectory() && !(folder.mode & 0o077), "Use a private directory");
  const db = new Firestore({projectId: project});
  try {
    const report = mode === "--example" ? example(await snapshot(db)) : await develop(db);
    const file = report.demo ? "Ensayo-W53-W01-W02.html" : "Develop-W53-W01-W02.html";
    fs.writeFileSync(path.join(dir, file), render(report), {flag: "wx", mode: 0o600});
    console.log(JSON.stringify({file, weeks: report.weeks}));
  } finally {
    await db.terminate();
  }
}
main().catch(() => {
  console.error("No se pudo completar el informe. Comprueba el acceso, la rotación y la carpeta de salida.");
  process.exitCode = 1;
});
