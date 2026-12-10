#!/usr/bin/env bash
# End-to-end check on an emulator: install, apply modes, verify the real screen rotation.
set -u
PKG=com.example.orientationcontrol
OUT=test-out
mkdir -p "$OUT"
FAIL=0
log() { echo "$*" | tee -a "$OUT/result.txt"; }

shot() { # name -> prints "W H"
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 -c "import struct,sys;d=open(sys.argv[1],'rb').read(24);print(*struct.unpack('>II',d[16:24]))" "$OUT/$1.png"
}

expect() { # name expected(portrait|landscape)
  sleep 4
  read -r W H < <(shot "$1")
  local got=portrait; [ "$W" -gt "$H" ] && got=landscape
  if [ "$got" = "$2" ]; then log "PASS $1: ${W}x${H} ($got)"; else
    log "FAIL $1: ${W}x${H} expected $2 got $got"; FAIL=1
    adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp|mRotation=|mLastOrientation|mOrientation" | head -10 | tee -a "$OUT/result.txt"
  fi
}

home() { adb shell input keyevent KEYCODE_HOME; }
mode() { adb shell am start -n "$PKG/.ModeShortcutActivity" --es mode "$1" >/dev/null; }

tap_desc() { # tap a node by content-desc in the current UI
  local xy="" try
  for try in 1 2; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml "$OUT/ui-$2.xml" >/dev/null
  xy=$(python3 - "$OUT/ui-$2.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).iter('node'):
    if n.get('content-desc') == sys.argv[2]:
        a, b, c, d = map(int, re.findall(r'\d+', n.get('bounds')))
        print((a + c) // 2, (b + d) // 2); break
PY
)
  [ -n "$xy" ] && break
  # Notification may be below the fold (e.g. landscape): scroll the shade and retry.
  read -r W H < <(shot "scroll-$2")
  adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*35/100)) 400; sleep 2
  done
  if [ -z "$xy" ]; then
    log "FAIL could not find notification button '$1'"; FAIL=1
    python3 -c "import sys,xml.etree.ElementTree as E;print('visible:',[n.get('content-desc') or n.get('text') for n in E.parse(sys.argv[1]).iter('node') if n.get('content-desc') or n.get('text')][:60])" "$OUT/ui-$2.xml" | tee -a "$OUT/result.txt"
    return 1
  fi
  adb shell input tap $xy
}

adb install -r -g app.apk || { log "FAIL install"; exit 1; }
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0
adb logcat -c

# 1. Main screen opens
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 4
shot 01-main >/dev/null
adb shell dumpsys activity activities | grep -q "$PKG/.MainActivity" && log "PASS main screen opened" || { log "FAIL main screen"; FAIL=1; }
home

# 2. Modes forced on the home screen (launcher is portrait-only by itself)
expect 02-baseline portrait
mode LANDSCAPE; home; expect 03-landscape landscape
mode PORTRAIT; home; expect 04-portrait portrait
mode REVERSE_LANDSCAPE; home; expect 05-reverse-landscape landscape
mode SYSTEM; home; expect 06-system portrait

# 3. Notification panel exists and its buttons work
adb shell dumpsys notification --noredact | grep -q "pkg=$PKG" && log "PASS notification posted" || { log "FAIL notification missing"; FAIL=1; }
adb shell cmd statusbar expand-notifications; sleep 3
shot 07-shade >/dev/null
tap_desc "가로" shade1 && OK=1 || OK=0
adb shell cmd statusbar collapse
[ $OK = 1 ] && expect 08-notif-landscape landscape
adb shell cmd statusbar expand-notifications; sleep 3
tap_desc "세로" shade2 && OK=1 || OK=0
adb shell cmd statusbar collapse
[ $OK = 1 ] && expect 09-notif-portrait portrait

# 4. Main screen also follows the forced mode
mode LANDSCAPE
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
expect 10-main-landscape landscape
mode SYSTEM; home

# 5. No crashes
adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|Bad notification|ForegroundServiceStartNotAllowed" "$OUT/logcat.txt" | grep -q .; then
  log "FAIL crash found in logcat"; grep -A15 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -60 | tee -a "$OUT/result.txt"; FAIL=1
else
  log "PASS no crash"
fi

log "RESULT: $([ $FAIL = 0 ] && echo ALL PASS || echo FAILED)"
exit $FAIL
