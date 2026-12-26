#!/usr/bin/env bash
# 《百岁》模拟器冒烟测试：装上 APK 实际跑一遍，着色器、贴图、声音线程有毛病都在这里现形。
# 用法：bash tools/ci/smoke-life.sh <apk>
set -euo pipefail
PKG=io.github.capsopasme.decay.baisui
ACT="$PKG/io.github.capsopasme.decay.app.LifeActivity"
APK="$1"
mkdir -p shots

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "截图 $1"; }

check() {
  if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $PKG|Fatal signal" ; then
    adb logcat -d | grep -A40 -E "FATAL EXCEPTION|Fatal signal" | head -80
    echo "::error::应用崩溃（$1）"
    exit 1
  fi
  adb shell pidof "$PKG" > /dev/null || { echo "::error::应用进程不见了（$1）"; exit 1; }
}

adb install "$APK"
adb shell wm size 720x1600 # 模拟器没有显卡，画面小一点跑得动
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell am start -W -n "$ACT"
for _ in $(seq 1 90); do
  if adb logcat -d -s Decay:I | grep -q "首帧已绘制"; then break; fi
  sleep 2
done
adb logcat -d -s Decay:I DecayGL:E
adb logcat -d -s Decay:I | grep -q "首帧已绘制" || { check "启动"; echo "::error::一直没有画出第一帧"; exit 1; }
sleep 4
shot 01-title-a; sleep 5; shot 01-title-b
check "标题"

# 投胎，跟着教学把四个动作各做一遍
read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
echo "屏幕 ${W}x${H}"
left() { adb shell input tap $((W / 4)) $((H * 6 / 10)); }
right() { adb shell input tap $((W * 3 / 4)) $((H * 6 / 10)); }
slide() { adb shell input swipe $((W / 4)) $((H * 4 / 10)) $((W / 4)) $((H * 7 / 10)) 90; }
left; sleep 9; shot 02-lesson-jump
left; sleep 7; shot 03-lesson-strike
right; sleep 8; shot 04-lesson-slide
slide; sleep 1; shot 05-slide; sleep 7; shot 06-lesson-gap
left; sleep 2; shot 07-lesson-flip
left; sleep 6; shot 08-after
check "教学"

# 从几岁开始、只排哪一种路、来个什么事
from() { # 名字 年龄 路 事件 等几秒 拍几张
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" --ei age "$2" --ei only "$3" ${4:+--es event "$4"} --ez perf true > /dev/null
  for i in $(seq 1 "$6"); do sleep "$5"; shot "$1-$i"; done
  check "$1"
}
from 10-spring 8 -1 "" 7 3
from 11-night 14 -1 night 5 2
from 12-loong 20 -1 loong 8 3
from 13-roofs 34 5 "" 8 2
from 14-autumn 58 13 "" 8 2
from 15-winter 84 19 "" 8 2
from 16-bells 40 9 "" 8 2
from 17-rocket 12 14 "" 7 4
from 21-duel 30 25 "" 6 4
from 22-general 44 -1 foe5 5 4
from 23-skyway 10 24 region0 7 4
from 24-gorge 60 21 region3 7 3
from 25-springs 32 22 region2 7 2
from 18-over 42 -1 die 8 2
adb logcat -d -s Decay:I | grep PERF | tail -20 > shots/perf.txt || true

# 切后台再回来：应该停在原处
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" --ei age 5 --ei only -1 > /dev/null; sleep 6
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell am start -W -n "$ACT"; sleep 4
shot 19-paused
check "切后台"
adb shell input keyevent KEYCODE_BACK; sleep 3; shot 20-back
echo "冒烟测试通过"
