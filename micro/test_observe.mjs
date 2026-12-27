import { chromium } from "playwright";
import assert from "node:assert/strict";
import { snapshot } from "./browser.mjs";
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH,
  args: ["--disable-gpu", "--disable-dev-shm-usage"] });
try {
  const page = await browser.newPage();
  await page.setContent('<button>Outside</button><main><a href="#private">Secret</a>' +
    '<button hidden>Hidden</button><span role="button">Pay</span>' +
    '<section aria-hidden="true"><button>Nested</button></section></main>');
  const data = await snapshot(page.locator("main"));
  assert.ok(Number.isSafeInteger(data.observed_ms));
  assert.deepEqual({domain:data.domain, values:data.values}, {domain:"browser", values:["link","button"]});
  console.log(JSON.stringify(data));
  await page.setContent("<main>"+ "<button>Text</button>".repeat(13)+"</main>");
  await assert.rejects(snapshot(page.locator("main")), /1 to 12/);
} finally {
  await browser.close();
}
