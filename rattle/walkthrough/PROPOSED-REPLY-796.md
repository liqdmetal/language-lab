# Proposed GitHub reply — Rattle #796

Status: **draft for codex review. Not posted.**
Prepared from `DOCS-ISSUES.md` (snapshot 2026-12-30T04:11Z UTC).

## Proposed reply

I did not run a fresh-machine install here, so this is not a first-install timing report. I checked the live docs pages, both install scripts, `release.json`, `SHA256SUMS`, and the Preview 4 release against each other. The live material still has the two items already noted in this thread, plus three more mismatches between the docs and the installers.

**Still visible (already acknowledged earlier in this thread):**

- [Install — Check that it works](https://docs.rattlefoundation.org/docs/install) still shows Preview 3 in the example output: `cargo rattle 0.1.0-preview.3+5e4eded2ac55`, and `cargo-rattle doctor` shows `~/.rattle/versions/v0.1.0-preview.3/std`. Preview 4 installs correctly, so a newcomer can think they got the wrong build.
- The Windows tab of [Install](https://docs.rattlefoundation.org/docs/install) still gives no download size or disk requirement. `release.json` lists 65,695,894 bytes (about 66 MB) for the download and 184,468,675 bytes (about 184 MB) unpacked, or about 250 MB of disk in total.

**New mismatches in the live material:**

1. The Linux requirements on [Install](https://docs.rattlefoundation.org/docs/install) are stricter than `install.sh`. The page names `curl` and `sha256sum`, but the script's own “Needs” line and preflight accept `curl or GNU Wget` and `sha256sum (or shasum or openssl)`. The preflight also checks `uname`, which “the usual file tools” does not clearly cover. Suggested wording: “`curl` or GNU Wget; `sha256sum` (or `shasum` or `openssl`)”.
2. [Rattle on Windows](https://docs.rattlefoundation.org/docs/windows) says Python 3.11 or later must be on `PATH`, but `install.ps1` accepts `python.exe` on `PATH` or `py.exe -3` through the Python launcher. A python.org install that does not add `python.exe` to `PATH` still works, but the page makes it sound unsupported. Suggested wording: “Python 3.11 or newer, as `python.exe` on PATH or through the `py` launcher” (and maybe the same note in the Windows tab of Install).
3. The Linux download size differs: the page says 314 MB, while `install.sh` shows 315 MB because its `human()` helper rounds up. This is minor, but a newcomer sees the larger number during install. Suggested wording: “about 314 MB (the installer shows 315 MB)”, or use the same rounding in both places.

Checked and already fixed on the live pages, so not reporting as open: [First proof](https://docs.rattlefoundation.org/docs/first-proof) now says `the proof of \`mid\` failed` and `src/main.rt`; `awk` is gone from `install.sh`; missing tools are checked before download; and `/docs/package-layout` and `/docs/reference` return HTTP 200.

No install or build was run for this check, so I did not measure runtime output.
