// Run from the repository root with playwright-core and Chrome installed.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");

async function test() {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const page = await browser.newPage({ isMobile: true, hasTouch: true });
    page.setDefaultTimeout(4000);
    let state = "off", reply = 200, cached = false;
    const log = [], errors = [];
    page.on("pageerror", error => errors.push(error.message));
    await page.addInitScript(() => { localStorage.lume = "x".repeat(32); });
    await page.route("**/*", async route => {
      const req = route.request();
      if (req.url().endsWith("/"))
        return route.fulfill({ path: "assets/index.html", contentType: "text/html" });
      const cmd = req.postData();
      if (cmd === "ping") return route.fulfill({ body: cached ? state : "checking" });
      if (cmd === "lightStatus") {
        cached = true;
        return route.fulfill({ body: state });
      }
      if (cmd === "lightOn" || cmd === "lightOff") {
        assert.equal(req.headers()["x-lume"], "x".repeat(32));
        log.push(cmd);
        await new Promise(resolve => setTimeout(resolve, 150));
        if (reply === 200) state = cmd === "lightOn" ? "on" : "off";
        return route.fulfill({ status: reply, body: reply === 200 ? state : "unavailable" });
      }
      return route.fulfill({ body: "" });
    });
    await page.goto("http://lume.test/");
    await page.waitForSelector("#light:enabled");
    for (const [width, height] of [[320,568],[360,640],[390,844],[412,915],[640,320],[740,360],[844,390]]) {
      await page.setViewportSize({ width, height });
      for (const mode of [0, 1, 2]) {
        await page.tap('[data-mode="' + mode + '"]');
        const fits = await page.evaluate(() => document.body.scrollWidth <= innerWidth &&
            document.querySelector("#light").getBoundingClientRect().bottom <= innerHeight);
        assert(fits, [width, height, mode].join("/"));
      }
    }
    await page.setViewportSize({ width: 390, height: 844 });
    await page.evaluate(() => {
      document.querySelector("#light").click();
      document.querySelector("#light").click();
    });
    await page.waitForSelector('#light[aria-checked="true"]:enabled');
    await page.reload();
    await page.waitForSelector('#light[aria-checked="true"]:enabled');
    await page.tap("#light");
    await page.waitForSelector('#light[aria-checked="false"]:enabled');
    assert.deepEqual(log, ["lightOn", "lightOff"]);
    state = "";
    await page.reload();
    await page.waitForSelector('#light:disabled:has-text("Atualize")');
    state = "restore";
    await page.reload();
    await page.waitForSelector('#light:enabled:has-text("restaurar")');
    reply = 503;
    await page.tap("#light");
    await page.waitForSelector('#light:disabled:has-text("Indisponível")');
    state = "off";
    reply = 401;
    await page.reload();
    await page.tap("#light:enabled");
    await page.waitForSelector("#pair:visible");
    assert.deepEqual(errors, []);
    console.log("OK — imagem, sincronização, pareamento e telas compactas.");
  } finally {
    await browser.close();
  }
}
test().catch(error => { console.error(error); process.exitCode = 1; });
