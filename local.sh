#!/bin/sh
# Offline Ubuntu x86-64 runner. Keep toolchains out of the source tree.
set -eu
cd "$(dirname "$0")"
tools=${LAB_TOOLS:-"$HOME/language-lab-tools"}
blood=${BLOOD_DIR:-"$HOME/blood-probe/v24"}
case "${FIRE_BUILD:-release}" in
    release) fire="$tools/fire-release" ;;
    fix) fire="$tools/fire-fix" ;;
    current) fire="$tools/fire-current" ;;
    *) echo "FIRE_BUILD must be release, fix or current" >&2; exit 2 ;;
esac
export PATH="$fire:$tools:$tools/quod-1.10.0-linux-x64:$tools/intentc-v0.4.0-linux-amd64:$blood:$PATH"
export LD_LIBRARY_PATH="$tools/fire-release/.fire-build${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
if [ ! -x "$fire/fire" ]; then echo "Missing selected Fire installation" >&2; exit 2; fi
for tool in taskset python3; do
    command -v "$tool" >/dev/null || { echo "Missing $tool" >&2; exit 2; }
done
exec taskset -c "${LAB_CPUS:-0-3}" python3 check.py "$@"
