# Beyond the first look: the finger lets the owner in, staying inside never locks, leaving does.
finger_in() { sleep 0.2; tap $P; sleep 5; adb emu finger touch 1 >/dev/null; sleep 0.4; adb emu finger remove 1 >/dev/null; }
home; film 4-finger 11 finger_in
sleep 25; adb exec-out screencap -p > film/5-still-inside.png
recents() { sh_ input keyevent KEYCODE_APP_SWITCH; sleep 2; sh_ input tap 540 1100; }
home; film 6-recents 9 recents
cancel() { tap $P; sleep 5; sh_ input keyevent KEYCODE_BACK; }
home; film 7-cancel 10 cancel
