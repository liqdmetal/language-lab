"""Run Edict's packaged example and a negative control offline in Chrome."""
import gzip
import json
from pathlib import Path
import sys

from playwright.sync_api import sync_playwright


def main(package):
    doc = json.loads((package / "examples/hello.edict.json").read_text())
    version = json.loads((package / "package.json").read_text())["version"]
    with sync_playwright() as engine:
        browser = engine.chromium.launch(channel="chrome", args=["--disable-gpu"])
        page = browser.new_page()
        page.context.set_offline(True)
        print("Chrome", browser.version, "Edict", version)
        for name in ["browser", "browser-full"]:
            data = (package / "dist" / (name + ".bundle.js")).read_bytes()
            result = page.evaluate("""async ([source, doc]) => {
                const url = URL.createObjectURL(new Blob([source], {type: 'text/javascript'}));
                const mod = await import(url);
                const good = mod.checkBrowser(doc);
                const compiled = mod.compileBrowser?.(doc);
                const out = compiled?.ok ? await mod.runBrowserDirect(compiled.wasm) : null;
                doc.definitions[0].effects = ['pure'];
                const bad = mod.checkBrowser(doc);
                return [good.ok, bad.ok, bad.errors[0]?.error, out?.output];
            }""", [data.decode(), doc])
            print(name, len(data), len(gzip.compress(data, compresslevel=6)), result)
            expected = "Hello, World!" if name == "browser-full" else None
            if result != [True, False, "effect_in_pure", expected]:
                raise ValueError(result)
        browser.close()


if __name__ == "__main__":
    main(Path(sys.argv[1]))
