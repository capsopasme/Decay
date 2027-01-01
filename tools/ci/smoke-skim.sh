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

# 首领模式：标题 → 择敌 → 挑牌。挑几个后来加的头目，让它们在安卓上实实在在画一遍
# 模拟器一秒只画两三帧，游戏里的时间走得很慢：择敌页要过了 0.25 秒游戏时间才认点击，头目也要一会儿才登场
# 单挑十张牌（两行五张），右边两张大牌是终极一战，版面和 Menu 里一个算法（模拟器没有挖孔，安全边距按 0）
L=$((W * 720 / H)); GAP=14; CW=$(((L - 44 - 6 * GAP) * 10 / 76)); [ "$CW" -gt 206 ] && CW=206
WIDE=$((CW * 13 / 10)); LEFT=$(((L - 5 * CW - 2 * WIDE - 6 * GAP) / 2))
cardx() { echo $((LEFT + ($1 % 5) * (CW + GAP) + CW / 2)); }
cardy() { echo $((277 + ($1 / 5) * 278)); }
frames() { adb logcat -d -s Decay:I | grep -c "首帧已绘制" || true; }
duel() { # 第几张牌（从 0 数） 名字
  adb shell am force-stop "$PKG"
  local seen; seen=$(frames)
  adb shell am start -W -n "$ACT" > /dev/null
  for _ in $(seq 1 60); do # 重启以后等它重新画出第一帧，再数秒
    [ "$(frames)" -gt "$seen" ] && break
    sleep 2
  done
  sleep 12
  at 498 478; sleep 10; shot "06-select-$2"
  at "$(cardx "$1")" "$(cardy "$1")"; sleep 45; shot "07-$2"
  check "首领模式 $2"
}
duel 3 scarab
duel 4 bell
duel 5 puppeteer
duel 6 ship
duel 7 scribe
duel 8 worm
duel 9 demon
cardx() { echo $((LEFT + 5 * (CW + GAP) + ($1 - 11) * (WIDE + GAP) + WIDE / 2)); } # 右边两张大牌
cardy() { echo 415; }
duel 11 child
duel 12 elder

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
from 17-rush 0 mode10 12 2
from 19-scarab 5 boss3 14 3
from 20-bell 6 boss4 14 3
from 21-puppeteer 9 boss5 14 2
from 22-ship 7 boss6 14 2
from 23-scribe 8 boss7 14 2
from 24-village 9 ride0 8 2
from 25-worm 10 boss8 14 3
from 26-demon 11 boss9 14 3
from 27-lion 10 mob5 10 2
from 28-stele 11 mob6 10 2
from 28a-crane 10 soar0 12 1
from 29-sword 11 soar1 10 2
from 30-dragon 10 soar2 10 2
from 31-brush 9 soar3 10 2
from 32-kun 5 soar4 10 2
from 32a-ghost 12 stare 7 3
from 33-child 0 kid1 14 3
from 34-child2 0 kid2 14 3
from 35-turn 0 kid3 16 3
from 36-end 0 kid4 14 3
from 37-elder 0 gore1 14 3
from 38-prime 0 gore2 14 3
from 39-rebirth 0 gore3 16 3
from 40-ash 0 gore4 14 3
from 18-over 0 die 6 1
adb logcat -d -s Decay:I | grep PERF | tail -12 || true
