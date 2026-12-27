#!/bin/sh
set -eu
cd "$(dirname "$0")"
quod build policy.quod --output-file policy.py
(
    cd blood
    BLOOD_JOBS=2 blood build . --target wasm32-unknown-unknown --emit cdylib -o ../blood.wasm
)
node ../sheet/compile.mjs
fire build reduce.fire -o fire-sum
cd ..
python3 -m unittest micro.test_runtime
