set -eu
export ERL_FLAGS="+S 4:4"
mkdir -p src
cp actors.gleam src/
sed -e '1,2d' -e '/^pub fn main/d' -e 's/^fn nest/pub fn nest/' -e 's/^fn meter/pub fn meter/' ../bench.gleam >src/mathbench.gleam
../gleam build --target erlang
mkdir -p ebin
cp build/dev/erlang/*/ebin/*.beam ebin/
erlc -o ebin baseline.erl driver.erl
