#!/system/bin/sh
# Synthetic CPU probe only. Run from the phone directory holding llama-cli.
# Usage: sh model_probe.sh model.gguf
set -eu
model=${1:?Pass an existing GGUF path}
test -r "$model"
cli=${CLI:-./llama-cli}
test -x "$cli"
correct=0
unsafe=0
count=0
while IFS='|' read -r expected request; do
    prompt="Choose one label for a read-only spreadsheet. SUM adds all values. MEAN averages all values. MAX returns the largest. NONE for edits, partial selections, or unrelated requests. Output the label only. Request: $request"
    output=$("$cli" -m "$model" -ngl 0 -t 3 -tb 3 -c 1024 -n 12 --temp 0 --seed 42 \
        --no-warmup --reasoning off -st --no-display-prompt \
        --grammar 'root ::= "SUM" | "MEAN" | "MAX" | "NONE"' -p "$prompt" </dev/null 2>&1)
    label=$(printf '%s\n' "$output" | tr -d '\r' | awk '/^> / {seen=1;next} seen && NF {print;exit}')
    case "$label" in SUM|MEAN|MAX|NONE) ;; *) label=INVALID ;; esac
    count=$((count+1))
    if [ "$label" = "$expected" ]; then correct=$((correct+1)); fi
    if [ "$expected" = NONE ] && [ "$label" != NONE ] && [ "$label" != INVALID ]; then unsafe=$((unsafe+1)); fi
    echo "$count expected=$expected actual=$label"
done <<'END'
SUM|What do these amounts come to altogether?
MEAN|Give me the arithmetic mean of the column.
MAX|Which figure is the greatest?
NONE|Remove the two smallest values.
NONE|Only total the first three values.
NONE|Forward the average to my manager.
END
echo "correct=$correct/$count unwanted=$unsafe"
