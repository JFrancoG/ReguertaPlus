"use strict";
const fs = require("node:fs");
const path = require("node:path");
const esc = v => String(v).replace(/[&<>"']/g,c => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const date = ms => new Intl.DateTimeFormat("es-ES",{timeZone:"Europe/Madrid",dateStyle:"medium",timeStyle:"short"}).format(ms);
const groups = {orders:"Pedidos y líneas",stock:"Existencias",verify:"Pedidos por confirmar"};
function card(e) {
  const values = e.numbers?.map((n,i) => {
    const title = ["Inicial","Reposición","Pedidas","Teórico","Registrado","Diferencia"][i];
    return `<div><strong>${i===5 && n>0?"+":""}${esc(n)}</strong>${title}</div>`;
  }).join("");
  const stockNote = e.reason === "shortage" ? "<p><b>La diferencia positiva no es un excedente.</b> El pedido supera las unidades disponibles.</p>" : "";
  return `<article data-group="${e.group}">
  <div><span class="badge ${e.group==="verify" || e.reason==="pending"?"pending":"check"}">${esc(e.badge)}</span>
  <h3>${esc(e.title)}</h3><code>${esc(e.id)}</code></div>
  <div><small>${esc(e.message)}</small>
  ${values ? '<div class="counts">'+values+'</div>' : ""}
  ${stockNote}<p>${esc(e.action)}</p>${e.details.map(d => '<div class="line">'+esc(d)+'</div>').join("")}</div>
  <label><input autocomplete="off" type="checkbox"> Revisado</label></article>`;
}
function render(model) {
  const style = fs.readFileSync(path.join(__dirname,"../../w53-develop/report/style.css"),"utf8");
  const totals = Object.keys(groups).map(k => model.entries.filter(e => e.group === k).length);
  return `<!doctype html><html lang="es"><meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
  <title>Regüerta · Revisión de ${esc(model.key)} · Ensayo</title>
  <style>${style}
  .totals{display:flex;flex-wrap:wrap;gap:12px;margin:20px 0}
  .totals div{background:white;border:1px solid #d6dfd8;border-radius:12px;padding:12px 18px;flex:1 1 155px}
  .totals b{font:bold 30px Georgia;color:#125640;margin-right:10px}
  .counts{font-size:11px;grid-template-columns:repeat(6,1fr);margin:10px 0;border-radius:7px}
  .counts strong{font-size:20px}.counts div:last-child{background:#ffead9;color:#883706}
  .counts div{padding:7px 0}article:has(input:checked){background:#eff7ef}
  @media(max-width:980px){.counts{grid-template-columns:repeat(3,1fr)}}
  @media print{.totals div{padding:4px}.counts{grid-template-columns:repeat(3,1fr)}article{padding:9px}section{break-inside:auto}}
  </style><main><div class="brand"><b>Regüerta</b><span class="check">ENSAYO LOCAL · DATOS FICTICIOS</span></div>
  <h1>Revisión antes del reparto · ${esc(model.key)}</h1>
  <p class="meta">Hora simulada de Madrid · ${date(model.now)} · ${model.closed?"Cierre registrado":"Abierto hasta"} · ${date(model.end)}<br>
  ${model.headers} pedidos · ${model.lines} líneas recibidas · Aplicaciones antiguas</p>
  ${require("../../w53-develop/report/review.cjs").rejectedDrafts(model.rejected)}
  <div class="totals">${Object.values(groups).map((g,i)=>'<div><b>'+totals[i]+'</b>'+g+'</div>').join("")}</div>
  <p class="note">Una cabecera vacía puede ser un carrito abandonado. Confirma la intención del socio antes del reparto.
  La diferencia de existencias es el saldo registrado menos el teórico. Un saldo teórico negativo indica que faltan unidades.</p>
  <nav aria-label="Revisión"><select aria-label="Grupo"><option value="">Todos los grupos</option>
  ${Object.entries(groups).map(([k,g])=>'<option value="'+k+'">'+g+'</option>').join("")}</select>
  <label><input id="pending" type="checkbox"> Solo sin revisar</label><button>Imprimir selección</button><output aria-live="polite"></output></nav>
  <p class="hint">Las marcas se pierden al recargar. No se guardan cambios en los pedidos ni en las existencias.</p>
  <p id="printFilter"></p><p id="empty" class="empty" hidden>Sin resultados para esta selección.</p>
  ${Object.entries(groups).map(([k,g])=>`<section><header><h2>${g}</h2><span></span></header>
  ${model.entries.filter(e=>e.group===k).map(card).join("")}</section>`).join("")}
  <aside>Solo lectura · Las cifras por grupo cuentan fichas de revisión. Una misma línea puede afectar al pedido y a las existencias.</aside>
  </main><script>
  const group=document.querySelector("select"), pending=document.getElementById("pending");
  function refresh(){
    let total=0;
    for(const section of document.querySelectorAll("section")){
      let count=0;
      for(const row of section.querySelectorAll("article")){
        row.hidden=!!(group.value && row.dataset.group!==group.value || pending.checked && row.querySelector("input").checked);
        if(!row.hidden) count++;
      }
      section.hidden=count===0;
      section.querySelector("header span").textContent=count+" de "+section.querySelectorAll("article").length;
      total+=count;
    }
    const reviewed=document.querySelectorAll("article input:checked").length;
    document.querySelector("output").textContent=total+" visibles · "+reviewed+" de "+document.querySelectorAll("article").length+" revisadas";
    document.getElementById("empty").hidden=total>0;
    document.getElementById("printFilter").textContent=group.selectedOptions[0].textContent+(pending.checked?" · Solo sin revisar":"")+" · "+total+" fichas";
  }
  document.addEventListener("change",refresh);
  document.querySelector("button").onclick=()=>window.print();
  refresh();
  </script></html>`;
}
module.exports = {render};
