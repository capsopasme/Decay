#!/usr/bin/env bash
# 《掠影》模拟器冒烟测试：装上 APK 实际跑一遍，着色器、贴图、声音线程有毛病都在这里现形。
# 用法：bash tools/ci/smoke-skim.sh <apk>
set -euo pipefail
PKG=io.github.capsopasme.decay.skim
ACT="$PKG/io.github.capsopasme.decay.app.SkimActivity"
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
adb logcat -d -s Decay:I DecayGL:W
adb logcat -d -s Decay:I | grep -q "首帧已绘制" || { check "启动"; echo "::error::一直没有画出第一帧"; exit 1; }
sleep 6; shot 01-title
check "标题"

# 自己动手：跳、翻、滑、出手
read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
echo "屏幕 ${W}x${H}"
at() { adb shell input tap $(($1 * H / 720)) $(($2 * H / 720)); } # 逻辑坐标（画面高记作 720）
tap() { at 216 478; }                                             # 标题上的「跑酷」
jump() { adb shell input swipe $((W * 4 / 10)) $((H * 7 / 10)) $((W * 4 / 10)) $((H * 4 / 10)) 90; }
slash() { adb shell input tap $((W - H * 142 / 720)) $((H * 588 / 720)); } # 右下角的普攻键
slide() { adb shell input swipe $((W / 4)) $((H * 4 / 10)) $((W / 4)) $((H * 7 / 10)) 90; }
tap; sleep 3; shot 02-start
jump; jump; sleep 1; shot 03-flip
slide; sleep 1; shot 04-slide
slash; sleep 1; shot 05-slash
check "手势"

# 首领模式：标题 → 择敌 → 挑第一张牌
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > /dev/null
sleep 12
at 498 478; sleep 3; shot 06-select
# 六张牌的版面和 Menu 里一个算法（模拟器没有挖孔，安全边距按 0）
L=$((W * 720 / H)); CW=$(((L - 146) / 6)); [ "$CW" -gt 286 ] && CW=286
at $(((L - 6 * CW - 90) / 2 + CW / 2)) 380; sleep 8; shot 07-boss
check "首领模式"

# 从第 60 秒的难度开始，待在哪处、叫什么出来，机器人跑
from() { # 名字 哪处 叫什么 等几秒 拍几张
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" --ei at 60 --ei place "$2" --es event "$3" --ez perf true > /dev/null
  for i in $(seq 1 "$5"); do sleep "$4"; shot "$1-$i"; done
  check "$1"
}
from 10-moor 0 ride3 8 2
from 11-sea 1 ride1 8 2
from 12-moth 2 boss0 14 3
from 13-wyrm 3 boss1 14 3
from 14-ring 1 boss2 14 3
from 15-glass 0 ride4 4 1
from 16-comet 1 ride5 4 1
from 17-rush 0 mode5 12 2
from 19-scarab 5 boss3 14 3
from 20-bell 6 boss4 14 3
from 18-over 0 die 6 1
adb logcat -d -s Decay:I | grep PERF | tail -12 || true
