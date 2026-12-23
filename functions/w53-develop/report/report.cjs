"use strict";
const {ref: reference, reconcile, seal, unpack, path} = require("../close.cjs");
const {digest, evaluate, start, end, snapshot, fingerprint} = require("../audit.cjs");

const madrid = new Intl.DateTimeFormat("es-ES", {
  timeZone: "Europe/Madrid", dateStyle: "short", timeStyle: "short",
});
const actions = {
  missingChoice: ["Falta cesta o renuncia", "Confirmar con el socio qué opción eligió antes de preparar."],
  bothChoices: ["Cesta y renuncia juntas", "Aclarar cuál de las dos opciones debe mantenerse."],
  reviewMultipleWaivers: ["Varias renuncias", "Comprobar cantidades y posibles duplicados antes de contabilizar."],
  wrongProducer: ["Productor fuera de turno", "Contrastar la línea marcada con el turno del productor antes de separar mercancía."],
  unresolvedLine: ["Línea sin verificar", "Comprobar producto, cantidad, productor y socio de la línea original."],
  unknownConsumer: ["Compromiso desconocido", "Verificar la ficha del socio antes de decidir si corresponde cesta."],
  emptyHeader: ["Pedido sin líneas", "Confirmar si el socio llegó a enviar el pedido."],
  orphanLines: ["Líneas sin pedido", "Localizar la cabecera y contrastar las líneas antes de preparar."],
  ambiguousCycle: ["Semana por confirmar", "Contrastar fechas y año del pedido. Separar posibles líneas históricas."],
};

function collect(data, now, expected, saved, review = false) {
  const cases = [];
  const inspect = (entry) => {
    if (!review && entry.state === "ok" && !entry.waivers) return;
    cases.push(entry);
  };
  // Preserve every original version in the stock adjustment revision below.
  const visible = data.rejected?.length ? {...data,orders:new Map(data.orders)} : data;
  for (const id of data.rejected || []) visible.orders.delete(id);
  const summary = saved ? reconcile(saved, visible, now, expected, inspect) :
    evaluate(visible, now, expected, inspect, true);
  const orders = new Map(), products = new Map();
  if (saved) {
    for (const [id, order] of data.orders) orders.set(reference(order.week, id), id);
    for (const id of data.products.keys()) products.set(reference("product", id), id);
  }
  // Include document versions so even a change followed by a reversal invalidates review.
  const versions = (map) => [...map].map(([id, d]) => [id, d.version ?? d.updated]).sort();
  const revision = saved && digest(JSON.stringify([saved.sha256, versions(data.orders), versions(data.lines)]));
  return {cases, summary, orders, products, revision};
}

function proposal(data, selected, item, now) {
  if (now < start || now >= end + 86400000 || item.reason !== "stockMismatch" ||
      !Number.isSafeInteger(item.expected) || item.expected < 0 || item.initial < 0 ||
      !Number.isSafeInteger(item.observed) || item.observed < 0 || item.expected === item.observed ||
      selected.summary.changes.some((change) => change.reasons.includes("unresolvedMovement"))) return;
  const id = selected.products.get(item.product);
  const target = data.products.get(id);
  if (!target) return;
  const buyers = new Set();
  for (const line of data.lines.values()) {
    if (line.productId !== id) continue;
    const parent = data.orders.get(line.orderId);
    const key = JSON.stringify([line.week, line.userId]);
    if (!parent || !line.userId || parent.userId !== line.userId || parent.week !== line.week ||
        !Number.isSafeInteger(line.quantity) || line.quantity < 1 || buyers.has(key)) return;
    buyers.add(key);
  }
  return digest(JSON.stringify([selected.revision, item.product, target.version ?? target.updated,
    item.observed, item.expected]));
}

function describe(data, selected, labels, now, demo, review = false) {
  const entries = selected.cases.map((e) => {
    const {id, week, reasons, waivers, baskets, state, consumer, required} = e;
    const ref = reference(week, id);
    const member = labels.orders.get(id) || "Sin identificar";
    const details = [];
    if (state !== "pending" && !reasons.includes("ambiguousCycle")) {
      for (const row of e.rows) {
        const product = data.products.get(row.productId);
        const vendor = data.users.get(product?.userId);
        const parity = vendor?.typeProducer;
        const wrong = ["par", "impar"].includes(parity) && parity !== e.due;
        const choice = ["Compromiso", "Renuncia"].includes(product?.container);
        if (!review && !choice && !wrong && !reasons.includes("unresolvedLine") &&
            !reasons.includes("orphanLines")) continue;
        const label = labels.products.get(row.productId);
        details.push({name: label?.name || product?.container || "Producto sin identificar",
          vendor: label?.companyName || "Productor sin identificar", wrong,
          quantity: Number.isSafeInteger(row.quantity) ? row.quantity : "?"});
      }
    }
    if (review) {
      const closed = now >= start + (week === 53 ? 0 : week) * 7 * 86400000;
      return {id, week, member, ref, state, reasons, details, closed,
        source: digest(JSON.stringify([e.order,e.rows])), lineCount: e.rows.length, rows: e.rows};
    }
    const checks = reasons.map((reason) => actions[reason]);
    if (state === "pending") checks.push(["Guardado reciente",
      demo ? "Caso simulado. En un pedido real, esperar diez minutos desde el último cambio." :
        "Volver a generar el informe a partir del " + madrid.format(e.latest + 600000) + "."]);
    if (state === "ok") checks.push([required ? "Renuncia registrada" : "Renuncia opcional",
      required ? "Comprobar que no se prepare una cesta para este pedido." :
        "Fuera del turno obligatorio. No contabilizar como incumplimiento."]);
    return {id, week, member, ref, state, reasons, details, checks, waivers, baskets,
      obligation: !["normal", "sin", "par", "impar"].includes(consumer) ?
        "Por determinar" : required ? "Obligatorio" : "Opcional"};
  });
  const rank = {check: 0, pending: 1, ok: 2};
  entries.sort((a, b) => a.week - b.week || rank[a.state] - rank[b.state] || a.id.localeCompare(b.id));
  const {weeks, changes, stock} = selected.summary;
  if (review) {
    const seen = new Set(), suspect = new Map(), sources = new Map();
    for (const e of entries) {
      for (const row of e.rows) {
        const id = row.productId;
        const productKey = reference("product", id);
        if (!sources.has(productKey)) sources.set(productKey, []);
        sources.get(productKey).push([e.source, data.products.get(id)?.version]);
        const key = JSON.stringify([e.week, row.userId, id]);
        if (seen.has(key)) suspect.set(id, "Posible duplicado");
        if (e.reasons.some(reason => ["ambiguousCycle", "unresolvedLine", "orphanLines"].includes(reason))) {
          suspect.set(id, "Línea sin validar");
        }
        seen.add(key);
      }
      delete e.rows;
    }
    const balances = new Map((stock || []).map(item => [item.product, item]));
    for (const [id, warning] of suspect) {
      if (!id) continue;
      const key = reference("product", id);
      balances.set(key, {product: key, warning, label: labels.products.get(id)});
    }
    return {demo, time:madrid.format(now), entries, beforeClose:now < start, available:!!stock,
      balances:[...balances.values()].map(item => ({...item, source:digest(JSON.stringify(sources.get(item.product) || [])),
        label:item.label || labels.products.get(selected.products.get(item.product))}))};
  }
  const product = (key) => labels.products.get(selected.products.get(key));
  const comparison = !changes ? null : {
    changes: changes.map((item) => {
      const id = selected.orders.get(item.ref);
      return {...item, id, member: labels.orders.get(id), label: product(item.product)};
    }),
    stock: stock.map((item) => ({...item, label: product(item.product),
      revision: proposal(data, selected, item, now)})),
  };
  return {demo, time: madrid.format(now), weeks, entries, comparison, beforeClose: now < start};
}

// Only resolve names needed for the private report, in the same read-only transaction.
async function develop(db, review = false, transaction) {
  return snapshot(db, async (data, tx) => {
    const now = Date.now();
    let saved;
    if (now >= start) {
      const doc = await tx.get(db.doc(path));
      if (doc.exists) {
        const value = doc.data();
        try {
          unpack(value);
          saved = value;
        } catch {
          // Keep the weekly checks available, explicitly mark reconciliation unavailable.
        }
      }
    }
    const {liveRejections} = require("./live-rejection.cjs");
    const rejected = await liveRejections(db,tx,data,now);
    const model = await labelled(db,tx,{...data,rejected},now,saved,review,"develop/collections/");
    return {...model,rejected};
  }, {includeClose: true, transaction});
}

async function labelled(db, tx, data, now, saved, review, root, expected) {
  const selected = collect(data, now, expected, saved, review);
  const orders = new Set(), products = new Set();
  for (const e of selected.cases) {
    if (e.state === "pending" || e.reasons.includes("ambiguousCycle")) continue;
    if (e.order) orders.add(e.id);
    for (const row of e.rows) {
      if (data.products.has(row.productId)) products.add(row.productId);
    }
  }
  for (const item of selected.summary.changes || []) {
    const id = selected.orders.get(item.ref);
    if (id) orders.add(id);
  }
  for (const list of [selected.summary.changes, selected.summary.stock]) {
    for (const item of list || []) {
      const id = selected.products.get(item.product);
      if (id) products.add(id);
    }
  }
  async function labels(collection, ids, fields, project) {
    const result = new Map();
    const refs = [...ids].map((id) => db.collection(root + collection).doc(id));
    for (let i = 0; i < refs.length; i += 100) {
      const docs = await tx.getAll(...refs.slice(i, i + 100), {fieldMask: fields});
      for (const doc of docs) if (doc.exists) result.set(doc.id, project(doc.data()));
    }
    return result;
  }
  return describe(data, selected, {
    orders: await labels("orders", orders, ["name", "surname"],
      (d) => [d.name, d.surname].filter(Boolean).join(" ")),
    products: await labels("products", products, ["name", "companyName"], (d) => d),
  }, now, false, review);
}

// Standalone portal fixture. No Firestore client, order data or real profile
// is needed to reproduce the same training cases as the offline example.
function rehearsal(review = false, developTraining = false) {
  const users = new Map(), products = new Map();
  for (const type of ["par", "impar", "normal"]) {
    const userId = "vendor-" + type;
    users.set("consumer-" + type, {typeConsumer: type});
    users.set(userId, {isProducer: true, typeProducer: type});
    for (const container of ["Compromiso", "Renuncia", "kg"]) {
      products.set(container + "-" + type, {container, userId});
    }
  }
  return example({users, products}, fingerprint(users), review, developTraining);
}

function example(catalog, expected, review = false, developTraining = false) {
  const {users} = catalog;
  const products = new Map([...catalog.products].map(([id, p]) =>
    [id, {...p, stock: 20, updated: start - 1000}]));
  const data = {users, products, orders: new Map(), lines: new Map()};
  const labels = {orders: new Map(), products: new Map()};
  const now = review ? end + 3600000 : end - 3600000;
  const swapped = evaluate(data, now, expected).swapped;
  let number = 0;
  for (const week of [1, 2]) {
    const due = (week === 1) !== swapped ? "par" : "impar";
    const off = due === "par" ? "impar" : "par";
    const choose = (container, producer, name, companyName) => {
      const product = [...products].find(([, p]) => {
        const owner = users.get(p.userId);
        return owner?.isProducer && owner.typeProducer === producer &&
          (container ? p.container === container : p.container &&
           !["Compromiso", "Renuncia"].includes(p.container));
      });
      if (!product) throw new Error("Missing sample product");
      labels.products.set(product[0], {name, companyName});
      return product[0];
    };
    const field = due === "par" ? "Huerta Norte" : "Huerta Sur";
    const other = due === "par" ? "Huerta Sur" : "Huerta Norte";
    const basket = choose("Compromiso", due, "Ecocesta", field);
    const waiver = choose("Renuncia", due, "Renuncia", field);
    const wrong = choose("Renuncia", off, "Renuncia", other);
    const plain = choose(null, "normal", "Verdura", "Huerta Central");
    function add(group, items, recent = false) {
      const id = "PRUEBA-" + String(++number).padStart(2, "0");
      const userId = [...users].find(([, u]) => u.typeConsumer === group)[0];
      const created = recent ? now - 120000 : start + (week === 1 ? 2 : 9) * 86400000;
      const order = {week, userId, created, updated: created};
      data.orders.set(id, order);
      labels.orders.set(id, "Socio de prueba " + number);
      items.forEach((productId, i) => data.lines.set(id + "-" + i,
        {...order, productId, orderId: id, quantity: 1}));
    }
    add(due, [basket]);
    add(due, [waiver]);
    if (week === 1) {
      add(due, [plain]);
      add("normal", [basket, waiver]);
      add(off, [plain]);
    } else {
      add(due, [wrong]);
      add(due, [waiver, waiver]);
      add(off, [waiver]);
      add(due, [plain], !review);
    }
  }
  // Simulate one legacy order edited during W01. Only fictional stock is changed.
  const due = swapped ? "par" : "impar";
  const basket = [...labels.products].find(([id]) => products.get(id).container === "Compromiso" &&
    users.get(products.get(id).userId).typeProducer === due)[0];
  const id = "PRUEBA-53";
  const created = start - 86400000;
  const order = {week: 53, created, updated: created,
    userId: [...users].find(([, u]) => u.typeConsumer === due)[0]};
  const line = {...order, orderId: id, quantity: 1, productId: basket};
  const saved = seal({users, products, orders: new Map([[id, order]]),
    lines: new Map([["cesta", line]])}, expected);
  labels.orders.set(id, "Socio de prueba 53");
  const updated = start + 3600000;
  data.orders.set(id, {...order, updated, total: 2});
  data.lines.set("cesta", {...line, updated, quantity: 2});
  for (const row of data.lines.values()) products.get(row.productId).stock -= row.quantity;
  // One unit existed at close and another was never deducted.
  products.get(basket).stock += 2;
  if (review) {
    const source = data.orders.get("PRUEBA-01");
    data.orders.set("VACIO-01", {...source});
    labels.orders.set("VACIO-01", "Socio de prueba 12");
    data.lines.set("SIN-CABECERA", {...source, orderId: "AUSENTE-01", productId: basket, quantity: 1});
    products.get(basket).stock -= 1;
    const product = products.get("kg-normal");
    product.stock -= 3;
  }
  if (review && developTraining) {
    const {trainingEvidence,classifyTraining} = require("./rejection.cjs");
    const id = "RECHAZADO-01";
    const draft = {...data.orders.get("VACIO-01"),userId:"buyerios",weekKey:"2027-W01"};
    data.orders.set(id,draft);
    const evidence = new Map([[id,trainingEvidence(id,draft)]]);
    const {orders,rejected} = classifyTraining(data,evidence);
    const visible = {...data,orders};
    const selected = collect(visible,now,expected,saved,true);
    return {...describe(visible,selected,labels,now,true,true),rejected};
  }
  return describe(data, collect(data, now, expected, saved, review), labels, now, true, review);
}

module.exports = {labelled, proposal, develop, rehearsal, example, collect, describe, actions};
