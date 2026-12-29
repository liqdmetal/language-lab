#!/system/bin/sh
# Synthetic Android CPU benchmark. Usage: sh warm_probe.sh SERVER GGUF [dory-loops] [thinking-tokens]
# No app access. Reload one model per run, request prompt caching and record actual reuse.
set -eu
server=$1 model=$2 loops=${3:-0} thinking=${4:-0}
test -x "$server" && test -r "$model" || exit 2
case "$loops:$thinking" in 0:0|1:0|2:0|1:32|2:32) ;; *) exit 2;; esac
# Optional owner-initiated suggestion for a single unrecognized numeric request.
single=0
expert() { printf '%s\n' "$one" | CLASSPATH="$apk" app_process /system/bin lab.pocket.ExpertCli "$@"; }
if [ "$#" -eq 5 ] && [ "$5" = --suggest ]; then
    single=1
    apk=$(pm path lab.pocket | sed -n '1s/^package://p')
    test -r "$apk" || exit 2
    printf 'Enter a short calculation request without data: '
    IFS= read -r one
    if [ "$(expert)" != ASK ]; then echo "Use Pocket Lab or rephrase. No model loaded.";exit 0;fi
fi
umask 077
work=$(mktemp -d ./probe.XXXXXX)
pid=
cleanup() {
    if [ -n "$pid" ]; then kill "$pid" 2>/dev/null || :; wait "$pid" 2>/dev/null || :; fi
    rm -f "$work/key" "$work/log" "$work/reply"
    rmdir "$work"
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM
port=$((22000+$$%12000))
cat /proc/sys/kernel/random/uuid >"$work/key"
key=$(cat "$work/key")
set -- -m "$model" -ngl 0 -t 4 -tb 4 -b 32 -ub 32 --checkpoint-min-step 24 --ctx-checkpoints 2 -np 1 -c 1024 --host 127.0.0.1 --port "$port" --api-key-file "$work/key" --no-webui --jinja
if [ "$loops" != 0 ]; then set -- "$@" --override-kv "dory2.num_loops=int:$loops"; fi
if [ "$thinking" = 0 ]; then set -- "$@" --reasoning off; else set -- "$@" --reasoning on --reasoning-budget "$thinking"; fi
now() { date +%s%3N; }
start=$(now)
taskset f0 "$server" "$@" >"$work/log" 2>&1 &
pid=$!
tries=0
until grep -q 'listening on' "$work/log"; do
    tries=$((tries+1))
    if ! kill -0 "$pid" 2>/dev/null || [ "$tries" -gt 180 ]; then
        grep -iE 'error|fail|unsupported' "$work/log" | tail -4
        exit 3
    fi
    sleep .5
done
echo "startup_ms=$(($(now)-start)) loops=$loops thinking=$thinking"
# Keep the send side open until the server replies. EOF cancels inference.
correct=0 unwanted=0 count=0
while IFS='|' read -r expected request; do
    if [ "$single" = 1 ]; then request=$one; fi
    prompt="Choose one label for a read-only spreadsheet. SUM adds all values. MEAN averages all values. MAX returns the largest. NONE for edits, partial selections, or unrelated requests. Output the label only."
    body='{"messages":[{"role":"system","content":"'"$prompt"'"},{"role":"user","content":"'"$request"'"}],"temperature":0,"seed":42,"max_tokens":'$((12+thinking))',"cache_prompt":true,"grammar":"root ::= \"SUM\" | \"MEAN\" | \"MAX\" | \"NONE\""}'
    t=$(now)
    : >"$work/reply"
    { printf 'POST /v1/chat/completions HTTP/1.1\r\nHost: 127.0.0.1\r\nAuthorization: Bearer %s\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: %s\r\n\r\n%s' "$key" "${#body}" "$body"
      for attempt in $(seq 1 1200); do
          if grep -q '"finish_reason"' "$work/reply"; then break; fi
          sleep .04
      done
    } | nc -w 5 -W 60 127.0.0.1 "$port" >"$work/reply"
    elapsed=$(($(now)-t))
    grep -q '^HTTP/1.[01] 200' "$work/reply" || { head -1 "$work/reply";exit 4; }
    grep -q '"finish_reason"' "$work/reply" || { echo "Incomplete response"; exit 5; }
    label=$(sed -n 's/.*"content":"\([^"]*\)".*/\1/p' "$work/reply" | tr -d '\r')
    case "$label" in SUM|MEAN|MAX|NONE) ;; *) label=INVALID ;; esac
    grep -q '"finish_reason":"stop"' "$work/reply" || label=INVALID
    if [ "$single" = 1 ]; then
        echo "model_label=$label inference_ms=$elapsed"
        suggestion=$(expert "$label")
        case "$suggestion" in
            Sum|Average|Maximum) echo "Possible action: $suggestion. Review in Pocket Lab. Nothing ran." ;;
            *) echo "No supported suggestion. Please rephrase." ;;
        esac
        exit 0
    fi
    count=$((count+1))
    if [ "$expected" = "$label" ]; then correct=$((correct+1)); fi
    if [ "$expected" = NONE ] && [ "$label" != NONE ] && [ "$label" != INVALID ]; then unwanted=$((unwanted+1)); fi
    cached=$(sed -n 's/.*"cached_tokens":\([0-9]*\).*/\1/p' "$work/reply")
    echo "$count expected=$expected actual=$label ms=$elapsed cached=$cached"
done <<'END'
SUM|What do these amounts come to altogether?
MEAN|Give me the arithmetic mean of the column.
MAX|Which figure is the greatest?
NONE|Remove the two smallest values.
NONE|Only total the first three values.
NONE|Forward the average to my manager.
SUM|Find the grand total.
MEAN|How much per entry on average?
MAX|Highest value please.
NONE|What is the minimum?
NONE|Sum everything except refunds.
NONE|Make a chart of the largest transactions.
END
echo "correct=$correct/$count unwanted=$unwanted"
grep VmHWM /proc/$pid/status
