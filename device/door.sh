# The lock at the door: Shizuku runs, and a locked app must not start at all until its owner is known.
adb install shizuku.apk
start_shizuku() {
  local so; so=$(sh_ pm path moe.shizuku.privileged.api | head -1 | tr -d '\r' | sed 's/^package://; s#/base.apk$#/lib/x86_64/libshizuku.so#')
  echo "starting $so"; sh_ "$so" | tail -4; sleep 4
}
sh_ am start -n moe.shizuku.privileged.api/moe.shizuku.manager.MainActivity >/dev/null; sleep 5
start_shizuku
adb exec-out screencap -p > film/shizuku.png
# The owner's way: the app asks, Shizuku's window is answered.
sh_ am broadcast -n $PKG/.DeviceTestReceiver -a $PKG.TEST --ez ask true >/dev/null; sleep 4
adb exec-out screencap -p > film/ask.png
for label in "Allow all the time" "ALLOW ALL THE TIME" "Allow"; do B=$(where "$label"); [ -n "$B" ] && { sh_ input tap $B; break; }; done
sleep 5
adb logcat -d -v time -s Tamarkuz TamarkuzTest Shizuku ShizukuServer ShizukuUserServiceManager UserServiceStarter AndroidRuntime ActivityTaskManager:W > film/start.log
grep "door" film/start.log
sh_ ps -A | grep -i "tamarkuz\|shizuku"

sh_ am force-stop $TARGET
home; film 1-cold 9 tap $P
sh_ input keyevent KEYCODE_BACK; sleep 1
adb exec-out screencap -p > film/1-after-back.png
finger_in() { sleep 0.2; tap $P; sleep 4; adb emu finger touch 1 >/dev/null; sleep 0.4; adb emu finger remove 1 >/dev/null; }
home; film 2-finger 11 finger_in
sleep 12; adb exec-out screencap -p > film/3-still-inside.png
home; film 4-warm 8 tap $P
sh_ input keyevent KEYCODE_BACK; sleep 1
cancel() { tap $P; sleep 4; sh_ input keyevent KEYCODE_BACK; }
home; film 5-cancel 8 cancel
code() { tap $P; sleep 5; tap 180 2250; sleep 2.5; adb exec-out screencap -p > film/6-keypad.png; tap 540 1078; tap 540 1314; tap 540 1550; tap 540 1800; }
home; film 6-code 14 code
recents() { sh_ input keyevent KEYCODE_APP_SWITCH; sleep 2; sh_ input tap 540 1100; }
home; film 7-recents 9 recents
sh_ input keyevent KEYCODE_BACK; sleep 1
# Shizuku goes to sleep: the curtain has to take over by itself.
sh_ pkill -f shizuku_server; sleep 3
home; film 8-asleep 8 tap $P
sh_ input keyevent KEYCODE_BACK; sleep 1
# An app that is not locked opens as ever.
home; start_shizuku; home; film 9-other 6 sh_ am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p com.google.android.gm
