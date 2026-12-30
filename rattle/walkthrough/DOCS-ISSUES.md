# Concrete verified docs issues — Rattle #796

Snapshot: 2026-12-30T04:11Z (UTC). Checked live docs, docs source, live installers and Preview 4 release data. No installation or build was run by this lane.

Sources:

- Issue #796: https://github.com/rattle-foundation/rattle/issues/796 (open; 8 comments; latest 2026-12-29T20:25:42Z).
- Docs repo HEAD: `df413fc9af57b223e7738ca0fff1d8c275bcefe6`, 2026-12-29T20:14:57Z ("First proof: Preview 4's words, src/main.rt in the Markdown copy, what the installer uses"). https://github.com/rattle-foundation/docs
- Live docs: https://docs.rattlefoundation.org/docs/install, `/docs/first-proof`, `/docs/windows` (raw `.md` endpoints and docs source `.mdx` agree; snapshots retained locally).
- Live installers: https://rattlefoundation.org/install.sh and https://rattlefoundation.org/install.ps1 (snapshots retained locally).
- Release data: https://rattlefoundation.org/release.json and GitHub release `v0.1.0-preview.4`; `SHA256SUMS` matches site metadata.

## Open issues verified against current live material

### R796-D1 — Install page example output is still Preview 3 (medium/low)

- Live `/docs/install` line 42: `cargo rattle 0.1.0-preview.3+5e4eded2ac55`.
- Live `/docs/install` line 57: `7 crates in ~/.rattle/versions/v0.1.0-preview.3/std` (and doctor example uses preview.3 paths).
- Docs source files `examples/output/hello/version.txt` line 2 and `examples/output/hello/doctor.txt` lines 5, 7, 8, 13 still contain `0.1.0-preview.3` / `v0.1.0-preview.3`; `doctor.txt` line 14 also shows old `Toolchain - none active (use cargo rattle toolchain)`.
- Current release: site `release.json` tag `v0.1.0-preview.4`; GitHub release published 2026-12-27. Issue comment by feanor5555 (2026-12-29T16:00:57Z) reports installed `cargo rattle 0.1.0-preview.4+9e57822798fe`; maintainer AlxcBTW (2026-12-29T16:03:25Z) says the install page gets the new version together with 0.1.0.
- Impact: a newcomer installs Preview 4, then sees Preview 3 in the "Check that it works" example and may wonder if the wrong version was installed. Cosmetic, not blocking.
- Suggested fix: regenerate the recorded `hello/version.txt` and `hello/doctor.txt` outputs for Preview 4 (or the 0.1.0 release) so version, paths, AVX2/proof-kit/toolchain lines match the current release.
- Status: already acknowledged by maintainer as pending; not fixed on live docs at this snapshot.

### R796-D2 — Install page Windows section gives no download size or disk requirement (medium/low)

- Live `/docs/install` lines 12–16 (Linux) state `about 4 GB of free disk` and `The download is 314 MB`.
- Live `/docs/install` lines 17–27 (Windows) state only `You need Python 3.11 or newer. Then open a new terminal.` — no size or disk requirement.
- Site `release.json`: `windows_bytes` = 65,695,894 (about 66 MB), `windows_unpacked_bytes` = 184,468,675 (about 184 MB); combined disk need about 250 MB.
- `install.ps1` lines 95–98 format sizes (`Get-Human`), line 335 prints `Downloading Rattle ... $size`, and lines 319–324 check free disk and print `not enough free disk ... are needed (download and unpacked)`. Issue comment feanor5555 (2026-12-29T16:00:57Z) also reports Windows download is 66 MB and docs say nothing about size/disk.
- Impact: Windows users on metered connections or small disks get no warning before a 66 MB download; Linux section gives both numbers.
- Suggested fix: add the Windows download size and about 250 MB free disk requirement to the Windows tab of `/docs/install`.
- Status: already acknowledged by maintainer as pending; not fixed on live docs at this snapshot.

### R796-D3 — Linux dependency list is stricter than the live installer (low, new)

- Live `/docs/install` line 12 lists `curl` as required; line 16 lists `sha256sum` as required.
- Live `install.sh` line 59 (`--help`/header `Needs`) says: `curl or GNU Wget, sha256sum (or shasum or openssl)`. `pick_fetcher()` lines 68–78 accepts GNU Wget when curl is absent; `sha256_of()` lines 136–141 accepts `sha256sum`, `shasum -a 256`, or `openssl dgst -sha256`; preflight line 432 checks those three.
- The script's preflight also checks `uname grep cat chmod ln ls mkdir mv readlink rm rmdir` (line 420) and `tar` (line 431); docs line 16 summarizes these as "the usual file tools" and omits `uname`.
- Impact: low. A user on a minimal system with GNU Wget and `shasum`/`openssl` but without `curl` or `sha256sum` may think install is impossible although the script supports it. The script still names missing tools before download, as docs promise.
- Suggested fix: change docs wording to `curl or GNU Wget` and `sha256sum (or shasum or openssl)` (or point to the script's own dependency list); optionally mention `uname`.
- Status: new (not in #796 comments as far as the snapshot shows).

### R796-D4 — `/docs/windows` says Python 3.11 must be on PATH, but installer also accepts the py launcher (low, new)

- Live `/docs/windows` line 9: `irm https://rattlefoundation.org/install.ps1 | iex` in PowerShell "(it needs Python 3.11 or later on `PATH`)".
- Live `install.ps1` lines 228–242: checks `python.exe` on PATH **or** `py.exe -3`; its own error text says `as python.exe on your PATH or through the py launcher`. Comment in script lines 228–229 says this matches python.org's installer default.
- Impact: low. A user who installed Python from python.org without adding `python.exe` to PATH may think the installer is unsupported, even though `py.exe -3` works.
- Suggested fix: say "Python 3.11 or newer, as `python.exe` on PATH or through the `py` launcher" in `/docs/windows` (and consider the same note in `/docs/install` Windows tab).
- Status: new (not in #796 comments as far as the snapshot shows).

### R796-D5 — Linux download size differs between docs and installer output (trivial/low, new)

- Live `/docs/install` line 12: `The download is 314 MB`.
- `release.json` `linux_bytes` = 314,175,884 bytes (= 314.18 MB decimal / 299.6 MiB).
- Live `install.sh` `human()` lines 171–177 rounds up: `(bytes + 999999) / 1000000` → prints `315 MB` in `Downloading Rattle ...` (line 549). Issue comment feanor5555 confirms the installer showed 315 MB.
- Impact: cosmetic mismatch during install; not blocking.
- Suggested fix: either state `about 314 MB (the installer shows 315 MB)` or use the same rounding in docs/script.
- Status: new (minor; not a blocker).

## Checked and already fixed on live docs — do not report as open

- `/docs/first-proof` now shows `error: the proof of \`mid\` failed` (matching Preview 4) and says `line 8 of \`src/main.rt\`` instead of `overflow.rt`. Verified in live `.md` lines 93 and 99 and docs commit `df413fc9`.
- Maintainer comment (2026-12-29T20:25:42Z) says the `awk` dependency was removed from `install.sh`, missing tools are named before download, and the install page lists what it uses. Current live `install.sh` was inspected: no `awk`, `sed`, `tr`, `cut`, or `head` command use found; preflight `need`/`have` checks run before download; docs line 16 lists the tools. (Not runtime-tested by this lane.)
- Links from the walkthrough pages checked: `/docs/package-layout` and `/docs/reference` return HTTP 200; `/docs/install.md`, `/docs/windows.md`, `/docs/first-proof.md` return HTTP 200.
- `/docs/install` note that `cargo rattle` and `cargo-rattle` are the same program is present (lines 62–64). Fine.

## Notes and limits

- No commands from the walkthrough were executed here (no clean environment; install/download forbidden). Runtime wording in `doctor`, `run`, `prove`, or Windows `prove` was not re-measured by this lane; only docs/scripts/release data and issue comments were verified.
- The previously reported NixOS, Windows 11 + WSL 2, and openSUSE results are issue-comment evidence, not fresh runs by this lane.
- The Windows docs page (`/docs/windows`) is a Preview 4 reference page from the Rattle repo, not part of the initial Start walkthrough; issues there are lower priority than `/docs/install` and `/docs/first-proof`.
