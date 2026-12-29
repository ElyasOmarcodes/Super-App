# Gives the emulator a lock and one finger, so that Android's own prompt can be filmed too.
sh_ locksettings set-pin 1111
sh_ am start -a android.settings.FINGERPRINT_ENROLL >/dev/null; sleep 3
sh_ input text 1111; sh_ input keyevent KEYCODE_ENTER; sleep 3
for round in 1 2 3 4 5 6 7 8 9 10 11 12; do
  sh_ dumpsys fingerprint | grep -q '"count":1' && break
  for label in "I agree" "I AGREE" "Agree" "More" "MORE" "Next" "Start"; do
    B=$(where "$label"); [ -n "$B" ] && { sh_ input tap $B; sleep 1.5; break; }
  done
  for t in 1 2 3; do adb emu finger touch 1 >/dev/null; sleep 0.4; adb emu finger remove 1 >/dev/null; sleep 0.4; done
done
adb exec-out screencap -p > film/finger.png
sh_ dumpsys fingerprint | grep -o '"count":[0-9]*' | head -1
home
