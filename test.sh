#!/bin/bash
# Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
cd "$(dirname "$0")"
src=app/src/main/java/in/namai/halolink
manifest=app/src/main/AndroidManifest.xml
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
compile(){ javac --release 8 -Xlint:-options -encoding UTF-8 "$@"; }
# Plain logic: no Android classes involved.
compile -d "$classes" $src/{PhoneRequest,PhoneAction,RideGoal,Guard,Route,Control,PillShape,Touch,Lessons,Speech,MarkShape,Models,Recall,Boom,Form,Clip}.java tests/*.java
for suite in GuardTest RouteTest SpeechTest ControlTest PillShapeTest TouchTest DeviceMatrixTest MarkTest LessonsTest ModelsTest RecallTest BoomTest FormTest ClipTest PhoneRequestTest PhoneActionTest RideGoalTest; do java -cp "$classes" "in.namai.halolink.$suite"; done
# Production classes with Android replaced by small stubs. $1 is a folder, then fixtures, --, then classes.
stubbed(){
    local d="$classes/$1" main=$2; shift; mkdir "$d"
    while [ "$1" != -- ]; do cp "tests/$1.fixture" "$d/$1.java"; shift; done; shift
    for source in "$@"; do
        sed -E -e '/^import (android|org\.json)\./d' -e 's/android\.(os|provider|net)\.//g' "$src/$source.java" > "$d/$source.java"
    done
    compile -cp "$classes" -d "$d" "$d/"*.java
    java -cp "$d:$classes" "in.namai.halolink.$main"
}
stubbed ear EarTest -- Ear Speech
stubbed frame FrameTest Phone -- ChatLinkService ScreenEngine ScreenFrame RideScreen
stubbed replay Replay Phone -- ChatLinkService ScreenEngine ScreenFrame RideScreen
stubbed media MediaTest -- LatestImage PhotoContacts
stubbed ride RideTest -- RideScreen
stubbed apps CatalogTest -- PhoneCatalog
stubbed claude ClaudeTest -- Claude Planner
# Release guards.
fail(){ echo "Release guard: $1"; exit 1; }
if grep -rnE 'createSpeechRecognizer\(|MediaRecorder\(|MediaCodec|takeScreenshot|ACTION_WEB_SEARCH|SYSTEM_ALERT_WINDOW|simulated turn' "$src" "$manifest"; then fail "forbidden route"; fi
test "$(grep -rlE 'SpeechRecognizer|RecognizerIntent' "$src")" = "$src/Ear.java" || fail "speech outside Ear"
# The recording goes from the microphone to the recognizer in memory. It is never written down. Only Voice may send the sound of a request.
test "$(grep -rlE 'AudioRecord|AudioSource' "$src")" = "$src/Mic.java" || fail "recording outside Mic"
test "$(grep -rl 'new Mic(' "$src")" = "$src/Ear.java" || fail "another way to open the microphone"
if grep -nE 'File(Output)?Stream\(|RandomAccess|URL|Http|Socket|Shared|Media(Muxer|Store)|save' "$src/Mic.java"; then fail "the recording must stay in memory"; fi
test "$(grep -rl 'Memory.tell(' "$src")" = "$src/ScreenEngine.java" || fail "memory read outside the engine"
test "$(grep -rhoE 'GLOBAL_ACTION_[A-Z_]+' "$src" | sort -u | tr '\n' ' ')" = "GLOBAL_ACTION_BACK GLOBAL_ACTION_HOME GLOBAL_ACTION_LOCK_SCREEN GLOBAL_ACTION_NOTIFICATIONS GLOBAL_ACTION_QUICK_SETTINGS GLOBAL_ACTION_RECENTS GLOBAL_ACTION_TAKE_SCREENSHOT " || fail "system actions"
test "$(grep -rl performGlobalAction "$src")" = "$src/ScreenEngine.java" || fail "system actions outside the engine"
test "$(grep -rl '\.performAction(' "$src" | sort | xargs -n1 basename | tr '\n' ' ')" = "RideScreen.java ScreenFrame.java " || fail "app actions outside the readers"
# Touches are made in one place, asked for in one place, and only where the app itself is on top.
test "$(grep -rl 'dispatchGesture(' "$src")" = "$src/Gesture.java" || fail "touches outside Gesture"
test "$(grep -rl 'Gesture\.make(' "$src")" = "$src/ScreenEngine.java" || fail "touches from outside the engine"
test "$(grep -rl 'screen.skydive()' "$src")" = "$src/ChatLinkService.java" || fail "another way to start listening"
if grep -nE 'PROCESS_TEXT|action\.SEND"|action\.VIEW"|action\.ASSIST"' "$manifest"; then fail "outside text entry point"; fi
if grep -nE 'URL|Http|Socket' "$src"/Lesson*.java; then fail "the improvement file must not have a network route"; fi
test "$(grep -rl 'LessonProvider.FILE' "$src")" = "$src/LessonsActivity.java" || fail "sharing outside the improvement file page"
test "$(grep -rlE 'x-api-key|Halo.claude' "$src")" = "$src/Claude.java" || fail "Claude key outside Claude"
if grep -rnE 'android.util.Log|Log\.[dewiv]\(|printStackTrace|System\.(out|err)' "$src"; then fail "logging"; fi
grep 'SplitActivity' "$manifest" | grep -q 'exported="false"' || fail "split screen open to other apps"
if grep -rlE 'new [A-Za-z.]*Interpolator\(|setDuration\([0-9]' "$src" | grep -v '/Motion.java'; then fail "curves and durations belong in Motion"; fi
grep -A1 'LessonProvider' "$manifest" | grep -q 'exported="false"' || fail "improvement file open to other apps"
hosts=$(sed -E 's,^ *(//|\*).*,,' "$src"/*.java | sed -E 's,[;{}] *// .*,,' | grep -oE 'https?://[a-zA-Z0-9.-]+' | sort -u | tr '\n' ' ')
test "$hosts" = "http://127.0.0.1 https://api.anthropic.com https://api.openai.com https://auth.openai.com https://platform.claude.com https://platform.openai.com " || fail "hosts: $hosts"
# Sign-in, network, storage and the manifest have no simulation. These lines must not change by accident.
keep(){ grep -qF -- "$2" "$src/$1.java" || fail "$1 lost: $2"; }
keep PlanAuthProtocol 'MessageDigest.isEqual(bytes(expected),bytes(returned))'
keep PlanAuthProtocol 'require(sig.verify(decode(parts[2])));'
keep PlanAuthProtocol '"auth.openai.com".equals(url.getHost())'
keep PlanAuth 'require(same(state,u.getQueryParameter("state")));'
keep PlanAuth 'new ServerSocket(0,2,InetAddress.getByName("127.0.0.1"))'
keep PlanAuth 'putString("grant",seal(grant.toString()))'
keep Claude 'putString("key",PlanAuth.seal(key))'
keep HaloPlanner '!verb.matches("open|phone|tap|hold|double|swipe|drag|slide|zoom|type|enter|scroll|back|home|wait|ask|yours|done|stop|ignore")'
keep Gesture 'if (fingers == null || !clear(s, window, fingers)) return false;'
keep Gesture 'boolean go = held && still.getAsBoolean() && clear(s, window, fingers);'
keep ScreenSettings 'getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE)'
keep PhotoActivity 'getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE)'
keep SplitActivity 'if(app==null||!wanted)'
keep Approval 'getBoolean("asks", true)'
keep ScreenEngine 'return weighs(frame,item,s)&&(Approval.asked(service)||always(frame,item,s));'
test "$(grep -rl 'Approval.turn(' "$src")" = "$src/MainActivity.java" || fail "only the person turns the questions off"
if grep -rn 'postInvalidateDelayed' "$src"; then fail "use Motion.Again: each extra redraw would start another loop"; fi
keep Details 'putString("all", PlanAuth.seal(o.toString()))'
keep HaloPlanner 'Form.slots(Details.get(context)).keySet()'
keep ScreenEngine 'Form.hide(screen,Details.get(service))'
test "$(grep -rl 'Voice.better(' "$src")" = "$src/ScreenEngine.java" || fail "sound sent from outside the engine"
test "$(grep -rl 'audio/transcriptions' "$src")" = "$src/Voice.java" || fail "another way to send sound"
if grep -nE 'File(Output)?Stream\(|putString\("[^k]' "$src/Voice.java" "$src/Clip.java"; then fail "the sound must stay in memory"; fi
keep Voice 'return saved(c) && !Planner.claude(c);'
keep Voice 'putString("key", PlanAuth.seal(key))'
keep ScreenEngine 'if(sound==null||!Voice.on(service)||alone(w)||!meant(w)){take(words,words);return;}'
keep Memory 'putString("turns", PlanAuth.seal(text))'
keep Glass 'setFilterTouchesWhenObscured(true)'
test "$(grep -rl 'new Button(' "$src")" = "$src/Glass.java" || fail "buttons belong in Glass, where covered taps are blocked"
# Only Android can start the assistant, and it gets nothing from the screen.
test "$(grep -c 'BIND_VOICE_INTERACTION' "$manifest")" = 2 || fail "assistant open to other apps"
keep Assist 'setDisabledShowContext(VoiceInteractionSession.SHOW_WITH_ASSIST | VoiceInteractionSession.SHOW_WITH_SCREENSHOT)'
if grep -rnE 'onHandleAssist|onHandleScreenshot|HotwordDetector|KeyphraseEnroll' "$src"; then fail "the assistant must not read the screen or wait for a wake word"; fi
grep -q 'supportsLaunchVoiceAssistFromKeyguard="false"' app/src/main/res/xml/assist.xml || fail "assistant on the lock screen"
test "$(grep -rhoE 'setInstanceFollowRedirects\([a-z]+\)' "$src" | sort | uniq -c | tr -s ' ')" = " 4 setInstanceFollowRedirects(false)" || fail "redirects"
grep -q 'allowBackup="false"' "$manifest" && grep -q 'dataExtractionRules' "$manifest" && grep -q 'usesCleartextTraffic="false"' "$manifest" || fail "backups or cleartext"
if grep -q 'debuggable' "$manifest"; then fail "debuggable"; fi
test "$(tr '\n' ' ' < "$manifest" | grep -oE '<(activity|service|provider|receiver) [^>]*exported="true"' | grep -oE 'name="[^"]+"' | tr '\n' ' ')" = 'name=".SkydiveTile" name=".MainActivity" name=".Assist" name=".AssistSession" name=".ChatLinkService" ' || fail "exported parts"
test "$(grep -oE 'uses-permission android:name="[^"]+"' "$manifest" | sed 's/.*[.]//;s/"//' | sort | tr '\n' ' ')" = "INTERNET READ_CONTACTS READ_EXTERNAL_STORAGE READ_MEDIA_IMAGES READ_MEDIA_VISUAL_USER_SELECTED RECORD_AUDIO SET_ALARM " || fail "permissions"
# The file people install must be the one its page describes.
sum=$( (sha256sum download/SpaceDive.apk 2>/dev/null || shasum -a 256 download/SpaceDive.apk) | cut -c1-64)
grep -q "$sum" download/README.md || fail "download/README.md has another SHA-256"
echo "Release guards passed"
