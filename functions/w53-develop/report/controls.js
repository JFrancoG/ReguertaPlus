/* eslint-env browser */
"use strict";
const weekFilter = document.querySelector("#week");
const category = document.querySelector("#kind");
/** Filter the visible cases without changing weekly totals.
 * @param {Event} [event] Changed control.
 */
function refresh(event) {
  if (category.value === "stock") {
    if (event?.target === weekFilter && weekFilter.value) category.value = "";
    else weekFilter.value = "";
  }
  const rejected = document.querySelector("[data-rejected]");
  if (rejected) {
    rejected.hidden = !!((weekFilter.value && weekFilter.value !== "W01") ||
      (category.value && category.value !== "ok"));
  }
  let total = 0;
  let reviewed = 0;
  for (const section of document.querySelectorAll("section")) {
    const stock = section.dataset.week === "stock";
    section.hidden = (!!weekFilter.value &&
      section.dataset.week !== weekFilter.value) ||
      (category.value === "stock" && !stock) ||
      (stock && ["vendor", "change", "waiver", "ok"].includes(category.value));
    let count = 0;
    const cases = section.querySelectorAll("article");
    for (const item of cases) {
      const tags = item.dataset.tags.split(" ");
      item.hidden = !!category.value && !tags.includes(category.value);
      if (!item.hidden && !section.hidden) {
        count++;
        if (item.querySelector(":scope > label input").checked) reviewed++;
      }
    }
    section.querySelector(".nomatch").hidden = !cases.length || count > 0;
    total += count;
  }
  const output = document.querySelector("output");
  output.textContent = reviewed + " de " + total + " revisados";
  const subtitle = document.querySelector("#printFilter");
  subtitle.textContent = weekFilter.selectedOptions[0].text +
    " · " + category.selectedOptions[0].text + " · Totales semanales completos";
}
weekFilter.closest("main").addEventListener("change", refresh);
const printButton = document.querySelector("nav button");
printButton.addEventListener("click", () => window.print());
refresh();
