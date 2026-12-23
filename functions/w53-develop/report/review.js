/* global portalEnvironment */
/* global requested, reload, version, lifetime, token */
/* global switchView, toggle, closeView */
/* eslint-env browser */
const main = document.querySelector("main");
const group = main.querySelector("#group");
const filter = main.querySelector("#statusFilter");
const week = main.querySelector("#week");
/** Filter saved reviews without a network request. */
function filterReview() {
  const rejected = main.querySelector("[data-rejected]");
  if (rejected) {
    rejected.hidden = !!(filter.value || group.value ||
      (week.value && week.value !== "W01"));
  }
  let total = 0;
  for (const section of main.querySelectorAll("section")) {
    const rows = section.querySelectorAll("article");
    let count = 0;
    for (const row of rows) {
      row.hidden = !!(group.value && row.dataset.group !== group.value ||
        week.value && row.dataset.week !== week.value ||
        (filter.value === "open" ? row.dataset.state === "clarified" :
          filter.value && row.dataset.state !== filter.value));
      if (!row.hidden) count++;
    }
    section.hidden = count === 0;
    section.querySelector("header span").textContent = count+" de "+rows.length;
    total += count;
  }
  const done = main.querySelectorAll(
    "article[data-state=clarified]").length;
  main.querySelector("output").textContent = total+
    (total === 1 ? " visible · " : " visibles · ")+done+
    (done === 1 ? " aclarada en total" : " aclaradas en total");
  main.querySelector("#empty").hidden = total > 0;
  main.querySelector("#printFilter").textContent =
    group.selectedOptions[0].text+" · "+week.selectedOptions[0].text+
    " · "+filter.selectedOptions[0].text+" · "+total+
    (total === 1 ? " ficha" : " fichas");
}
main.addEventListener("change", (event) => {
  if (group.value === "stock" && week.value) {
    if (event.target === week) group.value = "";
    else week.value = "";
  }
  filterReview();
});
main.querySelector("nav button").onclick = () => window.print();
filterReview();
main.addEventListener("reset", (event) => {
  event.target.closest("details").open = false;
});
main.addEventListener("submit", async (event) => {
  event.preventDefault();
  const edit = event.target;
  const panel = edit.closest(".tracking");
  const row = panel.closest("article");
  const note = panel.querySelector(":scope > [role=status]");
  if (reload.disabled || Date.now() >= lifetime) return;
  const current = version;
  const {id, revision} = panel.dataset;
  const fields = edit.elements;
  const body = {id, revision, version: Number(panel.dataset.version),
    mode: requested, state: fields.state.value,
    owner: fields.owner.value.trim(),
    note: fields.note.value.trim().replace(/\s+/g, " ")};
  if (!body.owner || !body.note) {
    note.textContent = "Indica responsable y observaciones.";
    return;
  }
  switchView.disabled = reload.disabled = toggle.disabled = true;
  edit.hidden = true;
  note.textContent = "Guardando…";
  try {
    const response = await fetch(location.pathname +
      "?view=review&action=saveReview&mode=" + requested, {
      method: "POST", cache: "no-store", credentials: "omit", redirect: "error",
      headers: {"Authorization": "Bearer " + token,
        "Content-Type": "application/json"},
      body: JSON.stringify(body),
    });
    if (version !== current) return;
    if ([401, 403].includes(response.status)) {
      closeView("Verifica tu acceso al portal en " +
        portalEnvironment + ".");
      return;
    }
    if (response.status === 409) {
      note.textContent = "La ficha ha cambiado. Actualiza antes de continuar.";
      return;
    }
    if (!response.ok) throw new Error();
    const result = await response.json();
    if (version !== current || requested !== result.mode) return;
    panel.outerHTML = result.html;
    row.dataset.state = result.state;
    filterReview();
    main.querySelector("output").textContent += " · Seguimiento guardado";
  } catch {
    note.textContent = "Guardado sin confirmar. Actualiza antes de repetir.";
  } finally {
    edit.hidden = false;
    if (version === current) {
      switchView.disabled = reload.disabled = toggle.disabled = false;
    }
  }
});

/** Fetch previous revisions only for the selected card.
 * @param {HTMLButtonElement} button Page control.
 */
async function showHistory(button) {
  const panel = button.closest(".tracking");
  const list = button.closest(".timeline");
  const notice = list.querySelector("[role=status]");
  if (button.disabled || button.hidden || Date.now() >= lifetime) return;
  const current = version;
  button.disabled = true;
  notice.textContent = "Consultando…";
  try {
    const response = await fetch(location.pathname +
      "?view=review&action=reviewHistory&mode=" + requested, {
      method: "POST", cache: "no-store", credentials: "omit", redirect: "error",
      headers: {"Authorization": "Bearer " + token,
        "Content-Type": "application/json"},
      body: JSON.stringify({mode: requested, id: panel.dataset.id,
        version: Number(panel.dataset.version),
        cursor: Number(button.dataset.cursor)}),
    });
    if (version !== current || !panel.isConnected) return;
    if ([401, 403].includes(response.status)) {
      closeView("Verifica tu acceso al portal en " +
        portalEnvironment + ".");
      return;
    }
    if (response.status === 409) {
      notice.textContent = "La ficha ha cambiado. Actualiza el informe.";
      return;
    }
    if (!response.ok) throw new Error();
    const result = await response.json();
    if (current !== version || requested !== result.mode) return;
    list.querySelector("ol").insertAdjacentHTML("beforeend", result.html);
    button.hidden = !result.next;
    button.dataset.cursor = result.next;
    button.textContent = "Ver anteriores";
    notice.textContent = "";
  } catch {
    notice.textContent = "No se pudo consultar el historial. Reintenta.";
  } finally {
    button.disabled = false;
  }
}
main.addEventListener("toggle", (event) => {
  const list = event.target;
  if (list.matches(".timeline") && list.open && !list.querySelector("li")) {
    showHistory(list.querySelector("button"));
  }
}, true);
main.addEventListener("click", (event) => {
  const button = event.target.closest(".timeline button");
  if (button) showHistory(button);
});
