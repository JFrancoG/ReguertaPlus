"use strict";
const {randomBytes, createHash} = require("node:crypto");
const {readFileSync} = require("node:fs");
const path = require("node:path");
const {project,digest} = require("./audit.cjs");
const {develop, rehearsal} = require("./report/report.cjs");
const {apply, simulate, history, valid} = require("./report/adjust.cjs");
const {reviewHistory,loadReviews,saveReview,validReview} = require("./report/followup.cjs");
const {review,followup,historyHtml} = require("./report/review.cjs");
const {fragment, recordHtml} = require("./report/render.cjs");

const asset = (file) => readFileSync(path.join(__dirname, "report", file), "utf8");
const policy = (nonce) => [
  "default-src 'none'", "base-uri 'none'", "form-action 'none'", "frame-ancestors 'none'",
  "script-src 'nonce-" + nonce + "'", "style-src 'nonce-" + nonce + "'",
  "connect-src 'self' https://identitytoolkit.googleapis.com",
].join("; ");

function page(key, nonce, demo, production) {
  if (!/^[\w-]{25,60}$/.test(key || "")) throw new Error("Missing browser configuration");
  const environment = production ? "Producción" : "Develop";
  const auditTitle = production ? "Auditoría" : "Auditoría y ajustes";
  const access = production ? "Pedidos y existencias de solo lectura." :
    "Solo se modifica el stock si autorizas un ajuste en Develop.";
  return `<!doctype html><html lang="es"><meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Regüerta · Revisión W53, W01 y W02</title>
  <style nonce="${nonce}">${asset("style.css")}
  #login{max-width:510px;margin:6vh auto;padding:24px}
  #login h1{font-size:35px}
  #login form{background:white;border:1px solid #d6dfd8;border-radius:14px;padding:24px;margin-top:22px}
  #login input{display:block;width:100%;height:auto;padding:12px;border:1px solid #829e91;border-radius:6px;margin:6px 0 16px;font:inherit}
  #login select,#login button{width:100%}#login select{margin:6px 0 18px}
  #toggle{background:#89400c}.demo #toggle{background:#16553f}
  #login button{width:100%}#login p{margin-top:16px}
  #message{color:#8f3610;font-weight:600}
  #bar{display:flex;flex-wrap:wrap;gap:12px;max-width:1020px;width:94%;margin:24px auto}
  #bar span{align-self:center;font-size:14px}#exit{background:#fff;color:#164f40;border:1px solid #164f40}
  button:disabled{opacity:.68}
  @media print{#bar{display:none!important}}
  </style><body>
  <div id="login"><div class="brand"><b>Regüerta</b><span>${environment.toUpperCase()}</span></div>
  <h1>Revisión antes del reparto</h1>
  <p>W53, W01 y W02 · Diciembre 2026 – enero 2027</p>
  <p>Acceso para ${production ? "administradores y responsable técnico" : "administradores"} de ${environment} con correo verificado. El informe se genera al entrar.</p>
  <form><label>Correo electrónico<input id="mail" type="email" required autocomplete="username"></label>
  <label>Contraseña<input id="pass" type="password" required autocomplete="current-password"></label>
  <label>Modo del informe<select id="mode">
  <option value="live">${environment} · Pedidos reales</option>
  <option value="demo" ${demo ? "selected" : ""}>Ensayo · Pedidos ficticios</option>
  </select></label>
  <label>Vista<select id="view"><option value="audit">${auditTitle}</option><option value="review">Revisión previa al reparto · Seguimiento</option></select></label>
  <button type="submit">Consultar informe</button>
  <p id="message" role="status" aria-live="polite"></p></form>
  <p class="meta">${access} El seguimiento del ensayo se guarda por separado. Los ajustes del ensayo son temporales. Las credenciales se envían directamente a Firebase Authentication.</p></div>
  <div id="bar" hidden><button id="toggle">Abrir ensayo</button><button id="switchView">Revisión previa al reparto</button><button id="reload">Actualizar informe</button><button id="exit">Salir</button>
  <span>La vista se cierra a los 15 minutos. Guarda cada ficha antes de actualizar o salir.</span></div>
  <main hidden></main>
  <script nonce="${nonce}">"use strict";
  const browserKey = ${JSON.stringify(key)};
  const portalEnvironment = ${JSON.stringify(environment)};
  const auditTitle = ${JSON.stringify(auditTitle)};
  function controls() {
    ${asset("controls.js")}
  }
  function reviewControls(requested) {
    ${asset("review.js")}
  }
  ${asset("portal.js")}
  </script></body></html>`;
}

async function authorized(db, actor, allowed, transaction) {
  if (!actor || actor.disabled !== false || actor.emailVerified !== true || !actor.email ||
      !actor.uid || actor.uid.includes("/") || db.projectId !== project) return false;
  const email = actor.email.trim().toLowerCase();
  const check = async (tx) => {
    const link = await tx.get(db.doc((db.memberPath || "develop/plus-collections/") + "authLinks/" + actor.uid));
    const id = link.get("memberId");
    if (typeof id !== "string" || !id || id.includes("/")) return false;
    // The compatibility rules can allow edits to profile data. Require an
    // independent deployment-time grant in addition to the live membership.
    const pin = createHash("sha256").update(JSON.stringify([actor.uid, id, email])).digest("hex");
    if (!allowed.has(pin)) return false;
    const member = await tx.get(db.doc((db.memberPath || "develop/plus-collections/") + "users/" + id));
    const roles = member.get("roles");
    return member.get("authUid") === actor.uid && member.get("isActive") === true &&
      member.get("normalizedEmail") === email && Array.isArray(roles) &&
      roles.includes("member") && roles.includes("admin") &&
      roles.every((role) => ["member", "producer", "admin"].includes(role));
  };
  return transaction ? check(transaction) : db.runTransaction(check, {readOnly: true});
}

function handler({db, auth, key, grants, report = develop, technicalReader, demoAdministrator, beforeClose}) {
  const production = db.reviewPath === "production/w53Audit2026";
  const allowed = new Set((grants || "").split(",").filter((s) => /^[a-f0-9]{64}$/.test(s)));
  return async (req, res) => {
    const nonce = randomBytes(18).toString("base64");
    res.set({
      "Cache-Control": "private, no-store, max-age=0", "Pragma": "no-cache",
      "Content-Security-Policy": policy(nonce), "Referrer-Policy": "no-referrer",
      "X-Frame-Options": "DENY", "X-Content-Type-Options": "nosniff",
      "X-Robots-Tag": "noindex, nofollow, noarchive",
    });
    if (db.projectId !== project || !allowed.size || !key) return res.status(503).end();
    const mode = req.query?.mode ?? "live";
    const view = req.query?.view ?? "audit";
    const adjust = req.query?.action === "adjust";
    const timeline = req.query?.action === "reviewHistory";
    const save = req.query?.action === "saveReview";
    if (!["audit","review"].includes(view) || (req.query?.action !== undefined &&
        (!(adjust && view === "audit" || (save || timeline) && view === "review") ||
         req.method !== "POST" || !req.query.mode))) return res.status(400).end();
    if (mode !== "live" && mode !== "demo") return res.status(400).end();
    if (req.method === "GET") return res.type("html").send(page(key, nonce, mode === "demo", production));
    if (req.method !== "POST") return res.status(405).end();
    const bearer = /^Bearer ([\w.-]{32,8192})$/.exec(req.get("authorization") || "");
    if (!bearer) return res.status(401).end();
    let actor;
    try {
      const token = await auth.verifyIdToken(bearer[1], true);
      if (token.email_verified !== true || token.firebase?.sign_in_provider !== "password" ||
          !Number.isInteger(token.auth_time) || token.auth_time > Date.now()/1000 + 60 ||
          Date.now()/1000 - token.auth_time > 900) {
        return res.status(403).end();
      }
      actor = await auth.getUser(token.uid);
      if (actor.uid !== token.uid || actor.email !== token.email) return res.status(403).end();
    } catch {
      return res.status(401).end();
    }
    try {
      // Training access must never fall through to membership reads or a live report.
      const demoOnly = production && demoAdministrator?.(actor) === true;
      if (demoOnly && (mode !== "demo" || technicalReader?.(actor))) return res.status(403).end();
      const admin = !demoOnly && await authorized(db, actor, allowed);
      const reader = !admin && !demoOnly && production && technicalReader?.(actor) === true;
      if (!admin && !reader && !demoOnly) return res.status(403).end();
      if (reader && (adjust || save)) return res.status(403).end();
      const banner = demoOnly ? '<p class="note">Administrador de ensayo · Solo pedidos ficticios</p>' :
        reader ? '<p class="note">Responsable técnico · Solo lectura</p>' : "";
      if (production && mode === "live" && beforeClose?.()) {
        if (adjust || save || timeline) return res.status(403).end();
        const html = banner + '<h1>Cierre de W53 pendiente</h1>' +
          '<p>El informe de producción estará disponible cuando se valide la referencia de cierre ' +
          'del 4 de enero de 2027 a las 00:00 de Madrid.</p>' +
          '<p>Selecciona «Abrir ensayo» para consultar los pedidos ficticios.</p>';
        return res.json({mode, view, beforeClose: true, html});
      }
      if (adjust) {
        if (production && mode === "live") return res.status(403).end();
        if (!req.is("application/json") || !valid(req.body, mode)) return res.status(400).end();
        const result = mode === "demo" ? {code: 200, record: simulate(req.body)} :
          await apply(db, actor, (tx) => authorized(db, actor, allowed, tx), req.body);
        if (!result.record) return res.status(result.code === 403 ? 403 : 409).end();
        return res.json({mode, html: recordHtml(result.record), repeated: !!result.repeated});
      }
      if (view === "review") {
        if (timeline) {
          if (!req.is("application/json")) return res.status(400).end();
          const result = await reviewHistory(db,mode,req.body);
          if (!result.rows) return res.status(result.code).end();
          return res.json({mode,next:result.next,html:historyHtml(result.rows,digest(actor.uid).slice(0,12))});
        }
        if (save) {
          if (!req.is("application/json") || !validReview(req.body,mode)) return res.status(400).end();
          const check = demoOnly ? () => mode === "demo" && demoAdministrator(actor) === true :
            tx => authorized(db,actor,allowed,tx);
          const result = await saveReview(db,actor,check,report,mode,req.body);
          if (!result.record) return res.status(result.code).end();
          const {id,revision} = req.body;
          return res.json({mode,html:followup({id,revision},result.record),state:result.record.state});
        }
        const data = mode === "demo" ? rehearsal(true, !production) : await report(db, true);
        return res.json({mode, view, demoOnly, html: banner + review(data,await loadReviews(db,mode,data),reader)});
      }
      const data = mode === "demo" ? rehearsal() : await report(db);
      const records = reader || (production && mode === "live") ? undefined :
        mode === "live" && !data.beforeClose && data.weeks.length ? await history(db) : [];
      return res.json({mode, demoOnly, html: banner + fragment(data, records)});
    } catch {
      return res.status(503).end();
    }
  };
}
module.exports = {handler, authorized};
