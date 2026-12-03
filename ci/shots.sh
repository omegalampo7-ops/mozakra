#!/bin/bash
set +e
PKG=com.mozakra.app
OUT=/tmp/shots; mkdir -p $OUT
exec 3>&1
exec > $OUT/script.log 2>&1
sudo apt-get install -y libpulse0 libnss3 libxkbfile1 libgl1 >/dev/null 2>&1
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
export ANDROID_SDK_ROOT=$ANDROID_HOME
export ANDROID_AVD_HOME=$HOME/.android/avd; mkdir -p $ANDROID_AVD_HOME
SDKM=$ANDROID_HOME/cmdline-tools/latest/bin
yes | $SDKM/sdkmanager --licenses >/dev/null 2>&1
timeout 600 $SDKM/sdkmanager "emulator" "platform-tools" "system-images;android-34;google_apis;x86_64" 2>&1 | tail -2
echo no | $SDKM/avdmanager create avd -n t -k "system-images;android-34;google_apis;x86_64" -d pixel_6 --force
nohup $ANDROID_HOME/emulator/emulator -avd t -no-window -no-audio -gpu swiftshader_indirect -no-snapshot -no-boot-anim > $OUT/emu.log 2>&1 &
ADB=$ANDROID_HOME/platform-tools/adb
timeout 120 $ADB wait-for-device
for i in $(seq 1 60); do [ "$($ADB shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break; sleep 4; done
sleep 5
(NO_ADS=1 ./gradlew assembleDebug -q --console=plain) >> $OUT/rebuild.log 2>&1
$ADB install -r app/build/outputs/apk/debug/*.apk
$ADB shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
$ADB shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 15
dump() { rm -f /tmp/ui.xml; for i in 1 2 3; do $ADB shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; $ADB pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; [ -s /tmp/ui.xml ] && break; sleep 2; done; }
tapText() {
  dump
  local coords
  coords=$(python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
needle = sys.argv[1].lower()
try: root = ET.parse('/tmp/ui.xml').getroot()
except Exception:
    print(''); raise SystemExit
for node in root.iter('node'):
    for attr in ('text', 'content-desc'):
        if needle in (node.get(attr) or '').lower():
            b = [int(x) for x in re.findall(r'\d+', node.get('bounds', '[0,0][0,0]'))]
            print((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); raise SystemExit
print('')
PY
)
  if [ -z "$coords" ]; then echo "MISS $1" >> $OUT/tour.log; return 1; fi
  echo "TAP $1 -> $coords" >> $OUT/tour.log
  $ADB shell input tap $coords; sleep ${2:-4}
}
shot() { $ADB exec-out screencap -p > $OUT/$1.png; echo "SHOT $1" >> $OUT/tour.log; }
shot 01-home-ar
tapText "الجداول" 5; shot 02-plans
tapText "علمي علوم" 4; shot 03-template-science
tapText "استخدم النموذج ده" 6; shot 04-home-with-plan
tapText "مهام النهاردة" 2
dump
if grep -q "مراجعة خفيفة أو راحة" /tmp/ui.xml; then
  echo "today is rest day, no checkbox to tap" >> $OUT/tour.log
else
  tapText "1 ساعة" 3; shot 05-task-checked
fi
$ADB shell wm size; $ADB shell wm density
tapText "الإعدادات" 5; shot 06-settings
dump; cp /tmp/ui.xml $OUT/dump-settings.xml
tapText "English" 8
echo "prefs after English tap:" >> $OUT/tour.log; $ADB shell run-as $PKG cat /data/data/$PKG/shared_prefs/mozakra.xml >> $OUT/tour.log 2>&1
dump; cp /tmp/ui.xml $OUT/dump-after-english.xml
if grep -q 'text="Home"' /tmp/ui.xml; then echo "english switch ok" >> $OUT/tour.log; else echo "ENGLISH SWITCH FAILED" >> $OUT/tour.log; fi
tapText "Home" 4; shot 07-home-english
tapText "Settings" 4; tapText "العربية" 4
$ADB logcat -d | grep -iE "AndroidRuntime|mozakra" | tail -30 > $OUT/log.txt
echo "=== TOUR LOG ===" >&3; cat $OUT/tour.log >&3 2>&1
cd $GITHUB_WORKSPACE
git config user.name "ci"; git config user.email "ci@example.com"
git checkout --orphan shots-out; git rm -rf . >/dev/null 2>&1; git clean -fdx >/dev/null 2>&1
cp $OUT/* . ; git add -A; git commit -qm shots
git push -f origin shots-out > $OUT/push.log 2>&1
echo "PUSH EXIT $?" >&3; cat $OUT/push.log >&3
