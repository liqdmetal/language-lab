# Pocket Lab

Native Android debug application, API 26 and above. No network permission, remote service, analytics, account or downloaded model. The screen starts with editable examples. Use Numbers to enter 1 to 12 space-separated signed whole numbers, then tap Sum or Average and review the selection before approving. Averages use exact fractions. Web and Phone accept typed or pasted element roles and on/off states. The app does not inspect other apps or automate the device.

The screen keeps edits in memory. Changing a field replaces the preview. The calculation checks the selection and operation again on approval. This is a standalone read-only port. It does not include the Python review queue, timestamp tracking, model fallback, live observations or desktop executors.

## How it works

[generate.py](generate.py) requires the checked-in trees to match retraining. It turns token splits into Java branches and enumerates Quod's generated predicate for the finite domain of full selections. The app checks a human-readable operation against the predicted label and a precomputed permission mask. The mask describes structural validity. User approval is separate. Java does the arithmetic locally. Quod does not prove the UI, classification or Java arithmetic.

## Build

Use a Linux build host with JDK 17, API 36 android.jar, D8 and apksigner from Android build tools 36.0.0, aapt2 on PATH and Quod 1.10.0. From the repository root, set ANDROID_JAR, D8_JAR and SIGNER_JAR to the respective files. Set POCKET_DEBUG_KEY to a private debug keystore outside the repo if rebuilding for an existing installation. The default debug key is generated under the ignored output folder. Do not use it for release signing.

```sh
quod build micro/policy.quod --output-file micro/policy.py
python3 -m micro.tree --check
sh micro/android/build.sh
```

The script runs the Java engine checks, builds and verifies out/PocketLab.apk. Use the same signing key to update an existing debug installation. The signed binary and keystore are excluded from Git.

## Phone measurements

[Recorded run](pixel.json) on one Pixel 9 Pro, Android API 37. The installed package matched the signed binary by SHA-256. All six example results were checked on screen. App launch used am start -W. The 20 approval samples use Android input taps from ADB and measure ACTION_UP event time to the first pre-draw callback. Median 15 ms, range 10 to 20 ms. This does not include display scanout, the initial shortcut tap or user review time. Fourteen taps alternated the two Web tasks. One cold launch took 485 ms. No user input values are logged by the timer.

The separate engine test ran the installed DEX with app_process, after 600 warmups. It checks validation, preview, approval and computation, with no UI. It also tests mismatched data, unsupported instructions and all finite policy combinations including adjacent invalid sizes. Two dumpsys meminfo samples of the foreground application showed about 118 to 121 MiB PSS, including Android runtime and rendering. These results do not predict budget-device performance.

```sh
adb shell 'p=$(pm path lab.pocket | cut -d: -f2); CLASSPATH=$p app_process /system/bin lab.pocket.Bench'
```
