#!/bin/sh
# Build the trusted predicate and the fixed, input-free Edict module offline.
set -eu
cd "$(dirname "$0")"
quod build ../rows.quod --output-file proven.py
node compile.mjs
python3 -c 'from agent import backend; valid, add = backend("hybrid"); assert valid(1048576,1) and not valid(1048576,2) and add([1,2,-4]) == -1'
