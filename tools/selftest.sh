#!/usr/bin/env bash
# Plays through the mod in a real client. Usage: tools/selftest.sh 26.4.1-fabric
# SCP97_BENCH=1 takes close-ups and measures the frame rate instead.
# Results: "SELFTEST" lines on stdout, screenshots in versions/<target>/run/screenshots.
set -u
cd "$(dirname "$0")/.."
target=$1; run=versions/$target/run
mkdir -p "$run/screenshots" .gradle/logs; rm -f "$run"/screenshots/selftest_*.png; rm -rf "$run"/saves/selftest-*
cat > "$run/options.txt" <<'O'
pauseOnLostFocus:false
onboardAccessibility:false
soundCategory_master:0.0
renderDistance:6
simulationDistance:6
maxFps:60
narrator:0
tutorialStep:none
joinedFirstServer:true
O
if [ -n "${SCP97_BENCH:-}" ]; then
  sed -i 's/^maxFps:60/maxFps:260\nenableVsync:false\noverrideWidth:1600\noverrideHeight:900/' "$run/options.txt"
fi
log=.gradle/logs/selftest-$target.log
JAVA_TOOL_OPTIONS=-Xmx1500m timeout "${LIMIT:-540}" ./gradlew ":$target:runClient" -Pselftest --console=plain > "$log" 2>&1
echo "exit $?"
grep -E 'SELFTEST (PASS|FAIL|DONE)|FAILURE|What went wrong|error:|Mixin apply.*failed|InvalidMixin|InvalidInjection|Reported exception|Exception in thread|scp97.*(ERROR|WARN)|(ERROR|WARN).*scp97' "$log" | cut -c1-260 | head -60
