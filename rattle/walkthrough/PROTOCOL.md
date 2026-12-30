# Reproducible fresh-machine walkthrough protocol — Rattle #796

Purpose: produce a trustworthy first-install report for Rattle issue #796 ("Try the first pages on your machine and say where you got stuck"). A run is valid only on a genuinely clean supported environment. Do not label a reused machine as fresh.

This protocol is prepared by the Freebuff fresh-machine docs lane. It was **not executed** here because no clean environment is available under the task constraints (see `ENVIRONMENT.md`). An operator with a clean VM can follow it as written.

## 1. Freshness and support gate (run before opening the docs)

Create a new disposable VM (or a new container on a clean host) for this run. Do not reuse a machine or distro that was used before, even if Rattle is not installed. Record the answers; stop if any freshness check fails.

### 1.1 Supported environment

- **Linux:** x86-64 with AVX2; Python 3.11 or newer; `curl` or GNU Wget; `tar`; `xz` (or Python `lzma`); `sha256sum` (or `shasum` or `openssl`); `grep`; usual file tools; about 4 GB free disk; no root needed.
- **Windows:** Windows 10 or Windows 11, x86-64, 64-bit PowerShell; Python 3.11 or newer (`python.exe` on PATH or `py.exe -3`); no admin needed. Windows compiles and runs programs but cannot prove them yet.
- **macOS:** not supported for the Rattle compiler in Preview 4 (AnTT only). Do not use for this walkthrough.
- **WSL 2:** usable only on a fresh Windows host with a fresh distro that never had Rattle; record it as "Windows host + WSL 2", not as native Windows or as a standalone Linux machine.

### 1.2 Freshness evidence to capture

Run and save the exact output and UTC time:

**Linux / WSL (as the walkthrough user):**
```sh
date -u
cat /etc/os-release
uname -a
uname -m
python3 --version
grep -qw avx2 /proc/cpuinfo && echo AVX2=yes || echo AVX2=no
test ! -e "$HOME/.rattle" && echo NO_RATTLE_HOME || echo RATTLE_HOME_EXISTS
! command -v cargo-rattle >/dev/null 2>&1 && echo NO_CARGO_RATTLE || echo CARGO_RATTLE_FOUND
! command -v rattle >/dev/null 2>&1 && echo NO_RATTLE || echo RATTLE_FOUND
grep -F "added by the Rattle installer" "$HOME/.profile" "$HOME/.bashrc" "$HOME/.bash_profile" "$HOME/.zshenv" 2>/dev/null || echo NO_INSTALLER_LINES
df -Pk "$HOME" | tail -1
```

**Windows (PowerShell):**
```powershell
Get-Date -Format o
Get-CimInstance Win32_OperatingSystem | Select-Object Caption,Version,BuildNumber,OSArchitecture
$PSVersionTable.PSVersion
Get-Command python.exe, py.exe -ErrorAction SilentlyContinue | Select-Object Name,Source
python --version; py -3 --version
Test-Path "$env:USERPROFILE\.rattle"
Get-Command cargo-rattle, cargo-rattle.exe, rattle -ErrorAction SilentlyContinue
[System.IO.DriveInfo]::new([System.IO.Path]::GetPathRoot($env:USERPROFILE)).AvailableFreeSpace
```

Record also: VM/hypervisor type, CPU model and AVX2 support, network type, free disk, and any pre-existing Rattle checkout or source tree. If the machine is reused in any way, say so plainly in the report; do not call it fresh.

**Gate result:** `FRESH=PASS` only if the environment is new and no Rattle artifacts exist. Otherwise stop, mark `FRESH=FAIL`, and do not present the run as a fresh-machine walkthrough.

## 2. Run setup

1. Start a fresh browser profile with only `https://docs.rattlefoundation.org` open. Use only the public docs; do not read repository scripts or source unless disclosed as an extra action (and then record that you looked it up).
2. Capture a terminal transcript and timestamps. Linux: `script -q -k walkthrough.log` if available, or copy each command and output into the record. Windows PowerShell: `Start-Transcript -Path .\walkthrough.log`.
3. Start a wall-clock timer at the first install command. Keep reading time separate if possible; record machine times with UTC or local timezone.
4. Write down every stop, guess, or external lookup at the moment it happens: page URL, quoted sentence or command, what you saw, what you did, how long it took.

## 3. Walkthrough A — Linux (install to first proof)

Follow the live pages in this order: `/docs/install`, then `/docs/first-proof`.

| Step | Action from docs | Expected result to compare | Record |
|---|---|---|---|
| A1 | Run `curl -fsSL https://rattlefoundation.org/install.sh | sh` | Checksum ok; installed under `~/.rattle/versions/<tag>`; PATH line added; no root | Exact output, duration, download size shown, files changed by installer |
| A2 | Run `. ~/.rattle/env` | This terminal finds `cargo-rattle` | Any error or prompt |
| A3 | Run `cargo-rattle --version` | Docs currently show `0.1.0-preview.3+...`; live release is `v0.1.0-preview.4`. Record actual value and whether docs differ | Exact version string; note mismatch if docs still show preview.3 |
| A4 | Run `cargo-rattle doctor` | Builds/proves trial package; missing C compiler warning is documented as fine | Exact output, duration, warnings, versions in paths |
| A5 | Run `cargo-rattle new mid`; `cd mid` | Package created; docs list AGENTS.md, CLAUDE.md, GEMINI.md note | Exact output |
| A6 | Replace all of `src/main.rt` with the `midpoint` code from `/docs/first-proof` | No guessing; copy `≤` from docs | Note any character/encoding or copy issue |
| A7 | Run `cargo-rattle run` | Prints 15, 50, 7, then panics at `src/main.rt:8:6` with `attempt to add with overflow` | Exact output, exit/signal, duration |
| A8 | Run `cargo-rattle prove` | Refuses; names line 8 and values `a = 2147483648, b = 2147483648`; `goal overflow_add-result`; error line `the proof of \`mid\` failed` | Exact output, duration, wording differences |
| A9 | Change line 8 to `a + (b - a) / 2`; run `cargo-rattle prove` | Proved `mid`; writes `target/prove/bin/mid` | Exact output, steps/time, duration |
| A10 | Run `target/prove/bin/mid` | Prints 15, 50, 7, 4000000050 | Exact output |
| A11 | Optional weak-contract section: replace `midpoint` with the one returning `a` and only `ensures upper`; run `cargo-rattle prove` | Proved | Exact output; note if skipped |
| A12 | Optional "Try it" box; do not skip without recording it | Record result or "not tried" | Exact outcome |

Stop at the first real failure or blocker. Save the exact command, full stderr/stdout, and quoted docs text that led to it.

## 4. Walkthrough B — Windows native (install to first program)

Use only if the target is a fresh Windows 10/11 x64 VM. Windows cannot prove programs in Preview 4; this run stops after the first compile/run (the issue's "up to your first program").

| Step | Action from docs | Expected result to compare | Record |
|---|---|---|---|
| B1 | In PowerShell, run `irm https://rattlefoundation.org/install.ps1 | iex` | Checksum ok; installs under `%USERPROFILE%\.rattle`; updates user PATH; no admin | Exact output, duration, download size shown, whether current window finds command |
| B2 | Open a new terminal; run `cargo-rattle --version` | Actual Preview 4 version vs docs preview.3 example | Exact version string; note mismatch |
| B3 | Run `cargo-rattle doctor` | Trial build ok; observe any WSL note/other warnings | Exact output, duration |
| B4 | From `/docs/windows` for a project (or the `/docs/first-proof` program on Windows): `cargo-rattle new hello`; `cd hello`; `cargo-rattle run` | First program builds and runs; if using the `midpoint` code, the fourth call panics with overflow as documented | Exact output, duration, which page and commands used |
| B5 | Run `cargo-rattle prove` | Documented: prove is for Linux only; nothing proved on Windows; exits 1 (verify actual message/exit code and record) | Exact output and exit code |
| B6 | Record where docs said to go next and whether that was clear from `/docs/install` (the "Next: your first proof" link is Linux-only) | Note stop/guess if any | Exact URL and quote |

## 5. Optional Walkthrough C — Windows host + WSL 2

Only on a fresh Windows host with a fresh WSL 2 distro that never had Rattle. Record `wsl --version`, `wsl -l -v`, distro release, kernel, Python, AVX2, and confirm no `~/.rattle` inside the distro. Run the Linux table above inside WSL 2. Label the report "Windows host + WSL 2", not native Windows. This host is not eligible: its WSL `~/.rattle` already exists.

## 6. Report format (for issue #796 or FleetMail)

Use this structure and keep exact outputs separate from interpretation:

```text
System: <OS and exact build/version>; <architecture>; <AVX2 yes/no>; <Python version>; <shell/VM type>
Freshness: FRESH=PASS; evidence: <commands and outputs>; disclosure: <anything reused>
Start/end (UTC or local + timezone): <timestamps>; total time: <duration>; reading time separate if known
Outcome: PASS | PASS WITH FRICTION | BLOCKED

Step table:
| Step | Page | Command/action | Duration | Expected | Observed | Outcome (ok/stop/guess/lookup) |

Where I stopped, guessed, or looked something up:
1. <page URL and exact quote> — <what I saw> — <what I did> — <duration>

Differences from docs text (even if not blocking):
- <quoted docs text> vs <observed text/output>

Not tried:
- <items skipped, e.g. "Try it" box, uninstall, typing ≤ by hand>
```

Rules for the report:

- An "it just worked, eight minutes, Windows 11" report is useful too. Include the system, time, and freshness evidence.
- Do not hide own harness failures; separate them from docs friction.
- Do not say "fresh" if the machine was used before. State reuse explicitly.
- Do not post externally from the Freebuff lane; this assignment forbids external posts. Deliver to codex via FleetMail under task `rattle-lab-796`; only authorized maintainers post to GitHub.

## 7. Timing and pass criteria

- Wall-clock time: from the first install command to the last command of the walkthrough (do not include VM provisioning or report writing). If reading time is measured, report it separately.
- `PASS`: all documented commands produce the documented results on the fresh supported environment with no place where the user had to guess or look outside the docs.
- `PASS WITH FRICTION`: task completes, but stops, guesses, or doc differences are found; list each one.
- `BLOCKED`: cannot complete; save exact error and docs quote.

## 8. Current status of this lane

- Protocol prepared and saved here.
- Execution: **not run — concrete blocker**: no genuinely clean supported environment locally; current host and WSL are reused; creating/installing one is forbidden by task constraints. See `ENVIRONMENT.md`.
- Verified docs issues found statically are in `DOCS-ISSUES.md`; raw snapshots are retained locally.
