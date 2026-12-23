/* eslint-env browser */
"use strict";
const byId = (id) => document.getElementById(id);
const date = (ms) => new Date(ms).toLocaleString("es-ES",
  {timeZone: "Europe/Madrid"}) + " · Madrid";
let token = "";
const add = (parent, tag, text) => {
  const child = document.createElement(tag);
  child.textContent = text;
  parent.append(child);
  return child;
};
const request = async (path, data) => {
  const response = await fetch(path, {method: data ? "POST" : "GET",
    headers: {"Content-Type": "application/json",
      "Authorization": "Bearer " + token},
    body: JSON.stringify(data)});
  if (!response.ok) {
    throw Error(response.status === 409 ?
      "Actualiza y revisa la entrega, el horario y los pedidos." :
      "Acceso o solicitud rechazados. Comprueba tu sesión.");
  }
  return response.json();
};
const card = (parent, row) => {
  const article = add(parent, "article", "");
  const head = add(article, "div", "");
  add(head, "h3", row.name + " · " + row.units + " ud.");
  add(head, "p", "Productor · " + row.producer);
  add(head, "small", "Albarán · " + row.slip);
  return article;
};
const controls = (article, {id, name, units, slip}) => {
  const form = add(article, "form", "");
  form.className = "adjust";
  const label = add(form, "label", "Observaciones obligatorias");
  const note = add(label, "textarea", "");
  note.required = true;
  note.maxLength = 240;
  add(form, "button", "Confirmar entrega").value = "confirmed";
  const discard = add(form, "button", "Descartar");
  discard.value = "dismissed";
  discard.className = "cancel";
  form.onsubmit = async (event) => {
    event.preventDefault();
    const decision = event.submitter.value;
    if (!note.value.trim()) return show("Escribe una observación.");
    const title = [event.submitter.textContent, slip, name, units + " ud."];
    if (!confirm(title.join(" · "))) return;
    for (const button of form.querySelectorAll("button")) {
      button.disabled = true;
    }
    try {
      await request("/supply", {id, units, decision, note: note.value.trim()});
      await refresh();
      show("Decisión registrada en el historial.");
    } catch (error) {
      show(error.message + " Consulta el historial antes de reintentar.");
    }
  };
};
const show = (text) => {
  byId("message").textContent = text;
};
const refresh = async () => {
  const data = await request("/supply");
  byId("login").hidden = true;
  byId("panel").hidden = false;
  const own = data.role === "producer";
  byId("guide").hidden = own;
  const form = byId("delivery");
  form.hidden = !own || !data.open;
  if (own) {
    const list = form.elements.productId;
    const selected = list.value;
    list.replaceChildren(new Option("Selecciona un producto", ""));
    for (const item of data.products) {
      const title = [item.name, item.format].filter(Boolean).join(" · ");
      list.add(new Option(title, item.id));
    }
    list.value = selected;
  }
  byId("access").textContent = !data.open ? "Ventana cerrada" :
    own ? "Productor" :
      data.role === "admin" ? "Administración" : "Solo lectura";
  for (const key of ["pending", "history"]) {
    const parent = byId(key);
    parent.replaceChildren();
    if (!data[key].length) {
      add(parent, "p", key === "pending" ? "Sin reposiciones pendientes." :
        "Sin decisiones registradas.").className = "hint";
    }
    for (const row of data[key]) {
      const article = card(parent, row);
      if (key === "pending") {
        add(article.firstChild, "small", date(row.time));
        if (data.open && data.role === "admin") controls(article, row);
      } else {
        const info = add(article, "div", "");
        add(info, "strong", row.decision === "confirmed" ?
          "Confirmada" : "Descartada");
        if (own) {
          add(info, "small", date(row.at));
          continue;
        }
        add(info, "p", "Saldo registrado en ese momento · " +
          row.before + " → " + row.after);
        add(info, "p", row.note);
        add(info, "small", row.actor + " · " + date(row.at));
      }
    }
  }
  show("");
};
byId("login").onsubmit = async (event) => {
  event.preventDefault();
  try {
    const data = Object.fromEntries(new FormData(event.target));
    token = (await request("/login", data)).token;
    event.target.reset();
    await refresh();
  } catch (error) {
    show(error.message);
  }
};
byId("refresh").onclick = () => refresh().catch((error) => show(error.message));
byId("exit").onclick = () => location.reload();

byId("delivery").onsubmit = async (event) => {
  event.preventDefault();
  const form = event.target;
  const data = Object.fromEntries(new FormData(form));
  data.units = Number(data.units);
  if (!/^[A-Za-z0-9_-]{1,60}$/.test(data.slip.trim())) {
    show("Usa letras sin tilde, números, guiones o guiones bajos.");
    return;
  }
  const button = form.querySelector("button");
  button.disabled = true;
  try {
    const result = await request("/supply", {...data, action: "submit"});
    await refresh();
    form.reset();
    show(result.repeated ? "Albarán ya registrado. Consulta su estado." :
      "Entrega pendiente de revisión.");
  } catch (error) {
    show(error instanceof TypeError ?
      "Sin respuesta. Conserva la página y reintenta con el mismo albarán." :
      error.message);
  } finally {
    button.disabled = false;
  }
};
