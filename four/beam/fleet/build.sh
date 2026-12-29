set -eu
cp dispatcher.gleam ../src/
(cd .. && ../gleam build --target erlang)
mkdir -p ebin
cp ../build/dev/erlang/*/ebin/*.beam ebin/
erlc -o ebin spool.erl
