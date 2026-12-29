# Beyond the first look: the finger lets the owner in, staying inside never locks, leaving does.
finger_in() { sleep 0.2; tap $P; sleep 5; adb emu finger touch 1 >/dev/null; sleep 0.4; adb emu finger remove 1 >/dev/null; }
home; film 4-finger 11 finger_in
sleep 25; adb exec-out screencap -p > film/5-still-inside.png
recents() { sh_ input keyevent KEYCODE_APP_SWITCH; sleep 2; sh_ input tap 540 1100; }
home; film 6-recents 9 recents
cancel() { tap $P; sleep 5; sh_ input keyevent KEYCODE_BACK; }
home; film 7-cancel 10 cancel
# The way of the code: "use code" in Android's window, then 2580 on our keypad (OneUI design on a 1080x2400 screen).
code() { tap $P; sleep 6; tap 180 2250; sleep 2.5; adb exec-out screencap -p > film/8-keypad.png; tap 540 1078; tap 540 1314; tap 540 1550; tap 540 1800; }
home; film 8-code 14 code
