set -eu
mkdir -p bin mooncase g/src
echo 'name = "benchcase"' > g/gleam.toml
echo 'export function emit(x){console.log(x)}' > g/src/out.mjs
echo 'name = "lab/bench"' > mooncase/moon.mod
echo 'options("is-main": true)' > mooncase/moon.pkg
for c in nest meter replay; do
  sed "s/CASE/$c/" bench.zig > run.zig
  zig build-exe run.zig -O ReleaseFast -mcpu=x86_64_v3 -femit-bin=bin/zig-$c
  sed "s/CASE/$c/" bench.mojo > run.mojo
  "${MOJO:-mojo}" build --target-cpu x86-64-v3 run.mojo -o bin/mojo-$c
  if [ "$c" = replay ]; then continue; fi
  sed "s/CASE/$c/" bench.mbt > mooncase/main.mbt
  (cd mooncase && moon build --target native --release)
  cp "$(find mooncase/_build -name '*.exe' | head -1)" bin/moon-$c
  args='0,0'
  if [ "$c" = meter ]; then args='0,0,0,0,0,0,0'; fi
  sed "s/CASE/$c($args)/" bench.gleam > g/src/benchcase.gleam
  (cd g && ../gleam build --target javascript)
  cp g/build/dev/javascript/benchcase/benchcase.mjs bin/$c.mjs
  echo 'main();' >> bin/$c.mjs
  cp g/build/dev/javascript/benchcase/{out,gleam}.mjs bin/
done
cp g/build/dev/javascript/prelude.mjs .
ldd bin/mojo-nest | awk '$3 ~ /modular\/lib/ {print $3}' | while read -r lib; do cp "$lib" bin/; done
