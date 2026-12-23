/* global portalEnvironment, auditTitle */
/* eslint-env browser */
/* global browserKey, controls, reviewControls */
"use strict";
const login = document.querySelector("#login");
const form = login.querySelector("form");
const submit = form.querySelector("button");
const message = login.querySelector("#message");
const bar = document.querySelector("#bar");
const mode = document.querySelector("#mode");
const view = document.querySelector("#view");
const switchView = document.querySelector("#switchView");
if (new URLSearchParams(location.search).get("view") === "review") {
  view.value = "review";
}
const toggle = document.querySelector("#toggle");
const reload = document.querySelector("#reload");
const exit = document.querySelector("#exit");
let token = "";
let timer;
let lifetime = 0;
let version = 0;

/** Drop private data and invalidate any outstanding network response.
 * @param {string} reason Status shown after leaving the report.
 */
function closeView(reason) {
  version++;
  clearTimeout(timer);
  token = "";
  lifetime = 0;
  form.reset();
  document.body.classList.remove("demo");
  document.title = "Regüerta · Revisión W53, W01 y W02";
  switchView.disabled = false;
  toggle.disabled = false;
  const next = document.createElement("main");
  next.hidden = true;
  document.querySelector("main").replaceWith(next);
  bar.hidden = true;
  login.hidden = false;
  message.textContent = reason;
  submit.disabled = false;
  submit.textContent = "Consultar informe";
  reload.disabled = false;
}

/** Every refresh rechecks the live administrator role.
 * @param {number} current View generation requesting the data.
 * @param {string} requested Selected report mode.
 * @param {string} selected Report view.
 */
async function loadReport(current, requested, selected = view.value) {
  switchView.disabled = true;
  toggle.disabled = true;
  reload.disabled = true;
  try {
    const url = location.pathname + "?mode=" + requested + "&view=" + selected;
    const response = await fetch(url, {
      method: "POST",
      headers: {Authorization: "Bearer " + token},
      credentials: "omit",
      cache: "no-store",
      redirect: "error",
    });
    if (version !== current) return;
    if (response.status === 401 || response.status === 403) {
      closeView("Verifica tu correo y tu acceso al portal en " +
        portalEnvironment + ".");
      return;
    }
    if (!response.ok) throw new Error();
    const result = await response.json();
    if (version !== current) return;
    if (Date.now() >= lifetime) {
      closeView("Sesión caducada. Vuelve a entrar.");
      return;
    }
    if (result.mode !== requested) throw new Error();
    if ((result.view || "audit") !== selected) throw new Error();
    view.value = selected;
    switchView.disabled = false;
    switchView.textContent = selected === "review" ?
      auditTitle : "Revisión previa al reparto";
    const demo = requested === "demo";
    document.body.classList.toggle("demo", demo);
    document.title = (demo ? "ENSAYO" : portalEnvironment) +
      " · W53, W01 y W02";
    mode.value = requested;
    toggle.hidden = result.demoOnly === true;
    toggle.textContent = demo ? "Volver a pedidos reales" : "Abrir ensayo";
    toggle.disabled = false;
    const next = document.createElement("main");
    next.innerHTML = result.html;
    document.querySelector("main").replaceWith(next);
    login.hidden = true;
    bar.hidden = false;
    reload.disabled = false;
    if (result.beforeClose) return;
    if (selected === "review") {
      reviewControls(requested);
    } else {
      controls();
      bindAdjustments(next, requested);
    }
  } catch {
    if (version === current) {
      closeView("No se pudo generar el informe. Vuelve a intentarlo.");
    }
  }
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  if (submit.disabled) return;
  const current = ++version;
  submit.disabled = true;
  submit.textContent = "Consultando…";
  message.textContent = "";
  try {
    const url = "https://identitytoolkit.googleapis.com/v1/" +
      "accounts:signInWithPassword?key=" + encodeURIComponent(browserKey);
    const pass = document.querySelector("#pass");
    const request = fetch(url, {
      method: "POST",
      headers: {"Content-Type": "application/json"},
      credentials: "omit",
      redirect: "error",
      body: JSON.stringify({
        email: document.querySelector("#mail").value.trim(),
        password: pass.value,
        returnSecureToken: true,
      }),
    });
    pass.value = "";
    const response = await request;
    if (!response.ok) throw new Error();
    const {idToken} = await response.json();
    if (current !== version) return;
    if (!idToken) throw new Error();
    token = idToken;
    const requested = mode.value;
    const selected = view.value;
    form.reset();
    lifetime = Date.now() + 900000;
    timer = setTimeout(() => closeView("Sesión caducada."), 900000);
    await loadReport(current, requested, selected);
  } catch {
    if (version === current) {
      closeView("No se pudo iniciar sesión. Revisa tus datos de acceso.");
    }
  }
});
switchView.addEventListener("click", () => {
  loadReport(version, mode.value, view.value === "audit" ? "review" : "audit");
});
reload.addEventListener("click", () => loadReport(version, mode.value));
toggle.addEventListener("click", () => {
  const requested = mode.value === "demo" ? "live" : "demo";
  loadReport(version, requested);
});
exit.addEventListener("click", () => closeView("Sesión cerrada."));
window.addEventListener("pagehide", () => closeView(""));
document.addEventListener("visibilitychange", () => {
  if (lifetime && Date.now() >= lifetime) closeView("Sesión caducada.");
});

/** Require a separate, explicit submission for each adjustment.
 * @param {HTMLElement} main Current private report.
 * @param {string} requested Report mode fixed at render time.
 */
function bindAdjustments(main, requested) {
  for (const edit of main.querySelectorAll(".adjust form")) {
    const panel = edit.closest("details");
    const note = panel.querySelector("[role=status]");
    edit.querySelector(".cancel").onclick = () => {
      edit.reset();
      panel.open = false;
    };
    edit.onsubmit = async (event) => {
      event.preventDefault();
      if (reload.disabled || edit.hidden || !edit.reportValidity() ||
          requested !== edit.dataset.mode || mode.value !== requested ||
          Date.now() >= lifetime) return;
      const current = version;
      const {product, revision} = edit.dataset;
      const body = {mode: requested, product, revision,
        target: edit.elements.target.valueAsNumber,
        reason: edit.elements.reason.value,
        confirm: edit.elements.confirm.checked};
      edit.hidden = true;
      switchView.disabled = reload.disabled = toggle.disabled = true;
      note.textContent = "Comprobando el saldo…";
      try {
        const url = location.pathname + "?action=adjust&mode=" + requested;
        const response = await fetch(url, {
          method: "POST",
          headers: {"Authorization": "Bearer " + token,
            "Content-Type": "application/json"},
          body: JSON.stringify(body), credentials: "omit",
          cache: "no-store", redirect: "error",
        });
        if (version !== current) return;
        if ([401, 403].includes(response.status)) {
          closeView("Verifica tu acceso al portal en " +
            portalEnvironment + ".");
          return;
        }
        if (response.status === 409) {
          note.textContent = "Los datos han cambiado o el ajuste ya no " +
            "es válido. Actualiza el informe antes de continuar.";
          return;
        }
        if (!response.ok) throw new Error();
        const result = await response.json();
        if (version !== current || result.mode !== requested) return;
        const history = main.querySelector(".history");
        history.querySelector("ol").insertAdjacentHTML("afterbegin",
          result.html);
        history.open = true;
        const demo = requested === "demo";
        const status = demo ? "Simulado" : "Registrado";
        panel.querySelector("summary").textContent = status;
        const card = panel.closest("article");
        card.querySelector(".badge").textContent = status;
        note.textContent = (demo ? "Ensayo sin guardar. " :
          "Consulta el historial y actualiza el informe. ") +
          "Saldo autorizado · " + body.target + " unidades.";
      } catch {
        note.textContent = "Resultado sin confirmar. Actualiza el informe " +
          "y consulta el historial antes de repetir.";
      } finally {
        if (version === current) {
          switchView.disabled = reload.disabled = toggle.disabled = false;
        }
      }
    };
  }
}
