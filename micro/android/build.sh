#!/bin/sh
# Run from the repo root after building the Quod predicate.
set -eu
: "${ANDROID_JAR:?path to API 36 android.jar}" "${D8_JAR:?path to d8.jar}" "${SIGNER_JAR:?path to apksigner.jar}"
dir=micro/android
python3 "$dir/tests/local_voice.py"
out=$dir/out
mkdir -p "$out/classes" "$out/dex"
quod build "$dir/document.quod" --output-file "$out/document.py"
quod build "$dir/statistics.quod" --output-file "$out/statistics.py"
quod build "$dir/extra.quod" --output-file "$out/extra.py"
python3 -m micro.android.train_ensemble >"$out/ExpertData.java"
python3 -m micro.android.generate >"$out/Learned.java"
javac --release 8 -encoding UTF-8 -classpath "$ANDROID_JAR" -d "$out/classes" "$dir/"*.java "$out/Learned.java" "$out/ExpertData.java"
java -cp "$out/classes" lab.pocket.Bench
java -cp "$out/classes" lab.pocket.ImportChecks
java -cp "$out/classes" lab.pocket.ExtraChecks
java -cp "$out/classes" lab.pocket.ReportChecks
java -cp "$out/classes" lab.pocket.PlanChecks
java -cp "$out/classes" lab.pocket.ShellChecks
java -cp "$out/classes" lab.pocket.MemoryChecks
java -cp "$out/classes" lab.pocket.ScheduleChecks
java -cp "$out/classes" lab.pocket.StaffChecks
java -cp "$out/classes" lab.pocket.TimeChecks
java -cp "$out/classes" lab.pocket.PaceChecks
java -cp "$out/classes" lab.pocket.FollowUpChecks
java -cp "$out/classes" lab.pocket.ExchangeChecks
java -cp "$out/classes" lab.pocket.ProjectChecks
java -cp "$out/classes" lab.pocket.SuggestionChecks
java -cp "$out/classes" lab.pocket.HabitsChecks
java -cp "$out/classes" lab.pocket.RouterChecks
java -cp "$out/classes" lab.pocket.ExpertChecks
java -cp "$out/classes" lab.pocket.DistillChecks
java -cp "$out/classes" lab.pocket.PatternChecks
java -cp "$out/classes" lab.pocket.WorkflowChecks
java -cp "$out/classes" lab.pocket.ChainChecks
java -cp "$out/classes" lab.pocket.GoalChecks
java -cp "$out/classes" lab.pocket.ReplanChecks
java -cp "$out/classes" lab.pocket.MissionChecks
java -cp "$out/classes" lab.pocket.CoordinationChecks
java -cp "$out/classes" lab.pocket.AgendaChecks
java -cp "$out/classes" lab.pocket.AvailabilityChecks
java -cp "$out/classes" lab.pocket.ProtectionChecks
java -cp "$out/classes" lab.pocket.WorkStyleChecks
java -cp "$out/classes" lab.pocket.VoiceReviewChecks
mkdir -p "$out/eval"
javac --release 8 -cp "$out/classes" -d "$out/eval" "$dir/tests/EvalExperts.java" "$dir/tests/SteeringBench.java" "$dir/tests/PhrasingChecks.java" "$dir/tests/ConceptChecks.java"
java -cp "$out/classes:$out/eval" lab.pocket.PhrasingChecks
java -cp "$out/classes:$out/eval" lab.pocket.ConceptChecks
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench context
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench clarify
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench confidence
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench distill
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench multi
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench reads
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench local
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench spoken
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench blind 38 12 2 <"$dir/tests/unseen47.tsv" >"$out/eval/unseen47.log"
tail -1 "$out/eval/unseen47.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench blind 12 7 0 <"$dir/tests/chef47.tsv" >"$out/eval/chef47.log"
tail -1 "$out/eval/chef47.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench blind 50 22 15 <"$dir/tests/blind47.tsv" >"$out/eval/blind47.log"
tail -1 "$out/eval/blind47.log"
python3 "$dir/tests/runner.py"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench base focus42 <"$dir/tests/focus42.tsv" >"$out/eval/focus42.log"
tail -3 "$out/eval/focus42.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench base transfer42 <"$dir/tests/transfer42.tsv" >"$out/eval/transfer42.log"
tail -3 "$out/eval/transfer42.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench base scope37 <"$dir/tests/scope37.tsv" >"$out/eval/scope37.log"
tail -3 "$out/eval/scope37.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench base novel37 <"$dir/tests/novel37.tsv" >"$out/eval/novel37.log"
tail -3 "$out/eval/novel37.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench base transfer36 <"$dir/tests/transfer36.tsv" >"$out/eval/transfer36.log"
tail -2 "$out/eval/transfer36.log"
for mode in base shadow; do
    java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench "$mode" check <"$dir/tests/steering.tsv" >"$out/eval/$mode.log"
    tail -2 "$out/eval/$mode.log"
done
cat "$dir/tests/ensemble_holdout.tsv" "$dir/tests/scope_rejections.tsv" >"$out/eval/cases.tsv"
java -cp "$out/classes:$out/eval" lab.pocket.EvalExperts <"$out/eval/cases.tsv" >"$out/eval/results.tsv"
tail -6 "$out/eval/results.tsv"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench base legacy <"$out/eval/cases.tsv" >"$out/eval/legacy.log"
cat "$dir/tests/steering.tsv" "$dir/tests/transfer36.tsv" "$out/eval/cases.tsv" "$dir/tests/novel37.tsv" "$dir/tests/scope37.tsv" >"$out/eval/all.tsv"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench inline <"$out/eval/all.tsv" >"$out/eval/inline.log"
java -cp "$out/classes:$out/eval" lab.pocket.SteeringBench production <"$out/eval/all.tsv"
tail -2 "$out/eval/legacy.log"
java -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 26 --lib "$ANDROID_JAR" --output "$out/dex" "$out/classes/lab/pocket/"*.class
aapt2 compile --dir "$dir/res" -o "$out/resources.zip"
manifest=$dir/AndroidManifest.xml
# Optional separate application ID for local testing without replacing an install.
if [ "${POCKET_SIDE_BY_SIDE:-0}" = 1 ]; then
    sed -e 's/package="lab.pocket"/package="lab.pocket.local"/' \
        -e 's/android:name="\./android:name="lab.pocket./g' \
        -e 's/android:label="Pocket Lab"/android:label="Pocket Lab Local"/' \
        "$manifest" >"$out/AndroidManifest.xml"
    manifest=$out/AndroidManifest.xml
fi
aapt2 link -o "$out/base.apk" --manifest "$manifest" -I "$ANDROID_JAR" "$out/resources.zip"
python3 - "$out" <<'PY'
from pathlib import Path
import os, sys, zipfile
out = Path(sys.argv[1])
with zipfile.ZipFile(out/"base.apk","a",zipfile.ZIP_DEFLATED) as z:
    z.write(out/"dex/classes.dex","classes.dex")
    if os.environ.get("POCKET_ARM64_EXPERT"):
        z.write(os.environ["POCKET_ARM64_EXPERT"],"lib/arm64-v8a/libpocket-expert.so")
        z.write(os.environ["POCKET_LLAMA_LICENSE"],"assets/llama-license.txt")
PY
key=${POCKET_DEBUG_KEY:-$out/debug.jks}
if [ ! -f "$key" ]; then
    keytool -genkeypair -keystore "$key" -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 3650 \
        -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US"
fi
java -jar "$SIGNER_JAR" sign --ks "$key" --ks-pass pass:android --out "$out/PocketLab.apk" "$out/base.apk"
java -jar "$SIGNER_JAR" verify "$out/PocketLab.apk"
ls -l "$out/PocketLab.apk"
