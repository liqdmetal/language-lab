// Run in a disposable test environment with Playwright and Chromium installed.
import { chromium } from "playwright";
import { spawn, execFileSync } from "node:child_process";
import { once } from "node:events";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import assert from "node:assert/strict";

const dir = mkdtempSync(join(tmpdir(),"workbook-"));
const filename = join(dir,"test.xlsx");
const copy = join(dir,"copy.xlsx");
const python = (code, path) => execFileSync("python3", ["-c", code, path]);
python("from test_excel import fixture; import sys; open(sys.argv[1],'wb').write(fixture())", filename);
const server = spawn("python3", ["app.py","--no-browser"],{stdio:["ignore","pipe","inherit"]});
let browser;
try {
  const [line] = await once(server.stdout,"data");
  const url = line.toString().trim().split(" ")[1];
  const launch={args:["--disable-gpu","--disable-dev-shm-usage"]};
  if(process.env.CHROMIUM_PATH) launch.executablePath=process.env.CHROMIUM_PATH;
  browser=await chromium.launch(launch);
  for (const width of [1280,375]) {
    const page=await browser.newPage({viewport:{width,height:800}});
    const errors=[];
    page.on("pageerror",err=>errors.push(err.message));
    page.setDefaultTimeout(5000);
    await page.goto(url);
    await page.setInputFiles("#file",filename);
    await page.waitForSelector("#grid td");
    assert.equal(await page.locator("#sheets option").count(),2);
    const ask=async text=>{
      await page.fill("#ask",text);
      await page.press("#ask","Enter");
      await page.waitForFunction(()=>!document.body.classList.contains("busy"));
    };
    await ask("total Units by Region");
    assert.match(await page.innerText("#results"),/North\s+9/);
    await ask("set E2 to 20");
    assert.match(await page.innerText("#error"),/formula/);
    await ask("trim B2:B5");
    assert.equal(await page.locator("#review").isVisible(),true);
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),width);
    await page.click("#keep");
    await page.waitForSelector("#save");
    await ask("set C2 to 50");
    await page.click("#keep");
    await page.waitForFunction(()=>document.querySelector("#count").textContent.startsWith("2 "));
    const dl=page.waitForEvent("download");
    await page.click("#save");
    await page.waitForFunction(()=>!document.body.classList.contains("busy"));
    assert.equal(await page.innerText("#error"),"");
    await (await dl).saveAs(copy);
    python("import sys,openpyxl; w=openpyxl.load_workbook(sys.argv[1]); assert w['Sales']['B2'].value=='Ana' and w['Sales']['C2'].value==50 and w['Sales']['E2'].value=='=C2*D2'",copy);
    page.once("dialog", dialog=>dialog.accept());
    await page.click("#revert");
    await page.waitForFunction(()=>document.querySelector("#save").hidden);
    assert.equal(await page.locator('[data-addr="C2"]').textContent(),"4");
    await page.click("#close");
    await page.waitForSelector("#start");
    assert.deepEqual(errors,[]);
    await page.close();
    console.log(width,"passed");
  }
} finally {
  await browser?.close();
  server.kill();
  rmSync(dir,{recursive:true,force:true});
}
