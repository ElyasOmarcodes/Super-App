#!/usr/bin/env bash
# Runs on an emulator: opens a locked app the way an owner would and films it.
# film/<name>.png is the screen, 20 pictures a second, from just before the tap.
set -u
mkdir -p film
PKG=com.elyas.tamarkuz
SVC=$PKG/$PKG.service.AppBlockerService
TARGET=com.google.android.youtube
NAME=YouTube

sh_() { adb shell "$@"; }
home() { sh_ input keyevent KEYCODE_HOME; sleep 1.5; }
dump() { sh_ uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb exec-out cat /sdcard/u.xml; }
# Prints "x y", the middle of the first thing with this text or description.
where() {
  python3 - "$1" <(dump) <<'PY'
import re,sys
name=sys.argv[1]; s=open(sys.argv[2],encoding='utf-8').read()
for n in re.findall(r'<node [^>]*>',s):
    a=dict(re.findall(r'([\w-]+)="([^"]*)"',n))
    if name in (a.get('text'),a.get('content-desc')):
        x1,y1,x2,y2=map(int,re.findall(r'\d+',a['bounds'])); print((x1+x2)//2,(y1+y2)//2); break
PY
}
# film <name> <seconds> <command...>: records the screen while the command runs.
film() {
  local name=$1 secs=$2; shift 2
  adb logcat -c
  adb shell screenrecord --bit-rate 12000000 --time-limit "$secs" /sdcard/$name.mp4 &
  local rec=$!
  sleep 1.2
  # Android blacks its own prompt out of recordings; the emulator itself can still see it.
  (sleep 5; adb emu screenrecord screenshot "$PWD/film/$name-prompt.png") >/dev/null 2>&1 &
  "$@"
  wait $rec; sleep 1
  adb pull -q /sdcard/$name.mp4 film/$name.mp4 >/dev/null
  adb logcat -d -v time -s Tamarkuz TamarkuzTest ActivityTaskManager ActivityManager:W BiometricService AndroidRuntime > film/$name.log
  ffmpeg -loglevel error -y -i film/$name.mp4 -vf "fps=20,scale=180:-1,tile=16x6" -frames:v 1 film/$name.png
  adb exec-out screencap -p > film/$name-end.png
}
tap() { sh_ input tap "${1:-0}" "${2:-0}"; }

adb wait-for-device
sh_ settings put global hide_error_dialogs 1
sleep 25
sh_ settings put global window_animation_scale 1
sh_ settings put global transition_animation_scale 1
sh_ settings put global animator_duration_scale 1
sh_ settings put system screen_off_timeout 1800000
sh_ svc power stayon true
adb install -r app/build/outputs/apk/film/app-film.apk
sh_ pm grant $PKG android.permission.POST_NOTIFICATIONS
sh_ pm grant $PKG android.permission.READ_CONTACTS
sh_ am start -W -n $PKG/.ui.MainActivity; sleep 4
sh_ am broadcast -n $PKG/.DeviceTestReceiver -a $PKG.TEST --es lock $TARGET --es theme "${THEME:-ONEUI}"
sleep 2
# Get the first-run questions of the target out of the way.
sh_ pm grant $TARGET android.permission.POST_NOTIFICATIONS
sh_ am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $TARGET; sleep 12
adb exec-out screencap -p > film/target.png
home
P=$(where $NAME); echo "icon at: $P"
adb exec-out screencap -p > film/home.png
P=${P:-910 1555}
[ -f device/finger.sh ] && . device/finger.sh

sh_ settings put secure enabled_accessibility_services $SVC
sh_ settings put secure accessibility_enabled 1
sleep 4
sh_ dumpsys accessibility | grep -i "tamarkuz" | head -3

if [ "${MODE:-curtain}" = door ]; then . device/door.sh; ls -la film; exit 0; fi
sh_ am force-stop $TARGET
home; film 1-cold 8 tap $P
home; film 2-warm 8 tap $P
home; film 3-direct 8 sh_ am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $TARGET
[ -f device/more.sh ] && . device/more.sh
ls -la film
exit 0
