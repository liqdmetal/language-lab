# Review a local read after a restart

Use the [build instructions](README.md) first. The [interactive stack map](map.html) illustrates the public test cases. The three domain prompts were tested with one shared model. To select weights by domain, use `--models DIR` instead of `--model FILE`. The host opens only the selected sheet.gguf, browser.gguf or phone.gguf. A missing file stops the request.

```sh
python3 -m micro.observe sheet sheet/sample.csv > snapshot.json
python3 -m micro.ask snapshot.json --model "$MODEL" --first 2 --count 4 --queue review.sqlite
# Use the returned ID in a later process
python3 -m micro.ask snapshot.json --queue review.sqlite --resume "$ID"
python3 -m micro.ask snapshot.json --queue review.sqlite --cancel "$OTHER_PENDING_ID"
```

Use a private directory. The database stores the proposal, snapshot fingerprint, backend, state and result. It does not contain the input values or prompt. A completed review returns the stored event without re-execution. Use --replay with a saved event for a separate execution with fresh approval. The snapshot fingerprint covers normalized values and domain only. Different pages with the same role sequence are indistinguishable. This scheme is for pure reads.

Declining leaves the review pending. Cancellation closes it. A committed start without a recorded outcome returns unknown and blocks automatic retry. An executor error is recorded as a final event. Check the event status even if delivery says executed.

## Inputs

- The sheet command reads the pilot CSV format of exactly 12 integers under value.
- With defusedxml 0.7.1 installed, run `python3 -m micro.observe phone dump.xml` on an exported Android hierarchy. It keeps enabled flags of clickable nodes only. It has been tested on synthetic XML.
- From Playwright import snapshot from ./micro/browser.mjs and pass a locator for a selected container. It reads rendered links and buttons in document order, including off-screen elements. No text or URLs are exported. It does not traverse frames or shadow roots. Run `node micro/test_observe.mjs` with Playwright and Chromium to emit sample JSON.
- Both UI adapters reject empty and oversized selections. Neither sends clicks, taps or keystrokes.

Run `python3 -m unittest micro.test_review` for the review and XML checks.
