// Run from the repository root with playwright-core and Chrome installed.
// No receiver, network access or actual APK required.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");

async function test() {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    const page = await browser.newPage({
      viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true,
    });
    page.setDefaultTimeout(5000);
    const errors = [], commands = [];
    const data = Buffer.from([80, 75, 3, 4, 1, 2]);
    let ready = 200, state = "confirm", uploads = 0;
    page.on("pageerror", error => errors.push(error.message));
    await page.addInitScript(() => {
      localStorage.lume = "x".repeat(32);
      localStorage.mode = 2;
    });
    await page.route("**/*", route => {
      const request = route.request();
      const path = new URL(request.url()).pathname;
      if (path === "/") return route.fulfill({ path: "assets/index.html", contentType: "text/html" });
      if (request.method() !== "POST") return route.fulfill({ body: "" });
      assert.equal(request.headers()["x-lume"], "x".repeat(32));
      if (path === "/apk") {
        assert.deepEqual(request.postDataBuffer(), data);
        uploads++;
        return route.fulfill({ body: "z".repeat(32) });
      }
      const cmd = request.postData();
      commands.push(cmd);
      if (cmd === "apkCheck 6")
        return route.fulfill({ status: ready, body: ready === 200 ? "ready" : "" });
      if (cmd === "apkStatus " + "z".repeat(32)) return route.fulfill({ body: state });
      return route.fulfill({ body: "" });
    });
    await page.goto("http://lume.test/");
    await page.waitForSelector("#status.on");
    const select = (name, buffer = data) =>
      page.setInputFiles("#apkFile", { name, mimeType: "application/octet-stream", buffer });
    await page.tap("#apkOpen");
    for (const name of ["app.xapk", "app.apk.zip", "app.apks", "app.aab"]) {
      await select(name);
      assert(await page.isDisabled("#sendApk"));
    }
    await select("zero.apk", Buffer.alloc(0));
    assert(await page.isDisabled("#sendApk"));
    await select("teste.apk", Buffer.alloc(6));
    await page.tap("#sendApk");
    await page.waitForSelector("#transferInfo.error");
    assert.match(await page.textContent("#transferInfo"), /APK válido/);
    await select("Exemplo.APK");
    for (ready of [400, 409, 413, 507]) {
      await page.tap("#sendApk");
      await page.waitForSelector("#transferInfo.error");
      assert.equal(uploads, 0);
    }
    await page.tap("#closeTransfer");
    await page.tap("#gear");
    await page.tap("#apkSettings");
    assert(await page.isDisabled("#sendApk"));
    await select("Exemplo.apk");
    ready = 200;
    await page.tap("#sendApk");
    await page.waitForFunction(() => document.querySelector("#installNote").textContent.includes("Confira o app"));
    assert(await page.isVisible("#circle"));
    assert.equal(uploads, 1);
    assert(commands.includes("arrows"));
    assert(!commands.includes("ok"));
    state = "installed";
    await page.waitForFunction(() => document.querySelector("#installNote").textContent.includes("instalado"));
    await page.tap("#apkOpen");
    await select("Exemplo.apk");
    ready = 401;
    await page.tap("#sendApk");
    await page.waitForSelector("#pair:visible");
    assert.equal(uploads, 1);
    assert.deepEqual(errors, []);
    console.log("OK — seleção, validação, envio, confirmação e pareamento.");
  } finally {
    await browser.close();
  }
}
test().catch(error => { console.error(error); process.exitCode = 1; });
