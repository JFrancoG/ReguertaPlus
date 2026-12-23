"use strict";
// Optional local check using an existing Playwright installation. No network.
const assert = require("node:assert/strict");
const {chromium} = require("playwright-core");
const {review} = require("../../w53-develop/report/review.cjs");
async function run() {
  const browser = await chromium.launch({executablePath:process.env.CHROME_BIN});
  try {
    const page = await browser.newPage({offline:true,viewport:{width:390,height:844}});
    const errors = [];
    page.on("pageerror",error=>errors.push(error.message));
    const data = require("../../w53-develop/report/report.cjs").rehearsal(true,true);
    await page.setContent('<main>'+review(data)+'</main>');
    await page.addStyleTag({path:require.resolve("../../w53-develop/report/style.css")});
    await page.addScriptTag({path:require.resolve("../../w53-develop/report/review.js")});
    const rejected = page.locator("[data-rejected]");
    await rejected.locator("summary").click({timeout:3000});
    assert(await page.getByText("RECHAZADO-01").isVisible());
    assert.equal(await page.locator("article:visible").count(),data.entries.length+data.balances.length);
    assert(await page.getByText("Sin líneas al cierre").isVisible());
    await page.selectOption("#week","W02");
    assert(!await rejected.isVisible());
    assert(!await page.getByText("VACIO-01").isVisible());
    await page.selectOption("#week","W01");
    assert(await rejected.isVisible());
    await page.selectOption("#statusFilter","open");
    assert(!await rejected.isVisible());
    assert(await page.getByText("VACIO-01").isVisible());
    assert.deepEqual(errors,[]);
    console.log("PASS offline portal filters");
  } finally {await browser.close();}
}
run().catch(error=>{console.error(error);process.exitCode=1;});
