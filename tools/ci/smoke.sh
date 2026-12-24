#!/usr/bin/env bash
# 模拟器冒烟测试：装上 APK 实际跑一遍。着色器写错、贴图加载崩溃这类问题
# 只有在安卓上运行才会暴露。用法：bash tools/ci/smoke.sh <apk>
set -euo pipefail
PKG=io.github.capsopasme.decay
APK="$1"
mkdir -p shots

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "截图 $1"; }

check() {
  if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $PKG" ; then
    adb logcat -d | grep -A40 "FATAL EXCEPTION" | head -80
    echo "::error::应用崩溃（$1）"
    exit 1
  fi
  adb shell pidof "$PKG" > /dev/null || { echo "::error::应用进程不见了（$1）"; exit 1; }
}

adb install "$APK"
adb shell wm size 720x1600 # 模拟器没有显卡，画面小一点跑得动
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell am start -W -n "$PKG/.app.MainActivity"

for _ in $(seq 1 90); do
  if adb logcat -d -s Decay:I | grep -q "首帧已绘制"; then break; fi
  sleep 2
done
adb logcat -d -s Decay:I
adb logcat -d -s Decay:I | grep -q "首帧已绘制" || { check "启动"; echo "::error::一直没有画出第一帧"; exit 1; }

# 开场是自动演示：隔几秒截一张，能看到各种招式
for i in 1 2 3 4 5 6; do
  sleep 4
  shot "1-demo-$i"
  check "自动演示 $i"
done

# 接管：左手的摇杆、右下角的键（坐标按 720 高的游戏画面换算，和 Game 里的一致）
read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
echo "屏幕 ${W}x${H}"
at() { echo $(($1 * H / 720)); }
key() { adb shell input tap $((W - (26 + $1) * H / 720)) "$(at "$2")"; }
SX=$(at 300); SY=$(at 500)
adb shell input motionevent DOWN "$SX" "$SY"
adb shell input motionevent MOVE "$(at 385)" "$SY"; sleep 6
shot 2-right
adb shell input motionevent MOVE "$(at 210)" "$SY"; sleep 6
shot 3-left
key 218 646; shot 4-jump
key 218 646; shot 4-flip
adb shell input motionevent UP "$(at 210)" "$SY"; sleep 4
shot 5-idle
key 204 528; shot 6-dash
sleep 2
adb shell input swipe $((W * 6 / 10)) $((H / 3)) $((W * 6 / 10)) $((H * 6 / 10)) 80
shot 7-slide
sleep 2
check "走动"

key 84 612; key 84 612; key 84 612
shot 8-combo
sleep 2
key 326 634; shot 9-hat
key 326 634; shot 9-swap   # 斗笠还在外面时再点：换影
sleep 1
key 304 526; shot 10-ghost
sleep 1
key 192 420; shot 11-lotus
sleep 1
key 72 458
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do sleep 13; shot "12-eclipse-$i"; done # 模拟器很慢，大招要放很久，隔一会儿拍一张
check "技能键"
sleep 6
adb shell input tap $((W - 226 * H / 720)) "$(at 46)"; sleep 3
shot 13-map
adb shell input tap $((W / 2)) $((H / 2)); sleep 1
check "舆图"

adb shell dumpsys gfxinfo "$PKG" | sed -n '1,30p' > shots/gfxinfo.txt || true

# 直接站到某处开始：前面走不到的水面、山洞，和蚀顶的「晦」（几招各看一眼，再看它倒下）
from() { # 名字 位置 对决 隔几秒 拍几张；位置写 abyss 就直接进领域和「朔」打
  adb shell am force-stop "$PKG"
  if [ "$2" = abyss ]; then
    adb shell am start -W -n "$PKG/.app.MainActivity" --es abyss "$3" > /dev/null
  else
    adb shell am start -W -n "$PKG/.app.MainActivity" --es at "$2" ${3:+--es duel "$3"} > /dev/null
  fi
  for i in $(seq 1 "$5"); do sleep "$4"; shot "$1-$i"; done
  check "$1"
}
from 15-lake 7350,-50 "" 12 1
from 16-cave 8800,-900 "" 12 1
from 17-boss-wake 29900,2100 "" 16 5
from 18-boss-sweep 30550,2100 1,1 9 2
from 19-boss-lance 30550,2100 1,5 9 3
from 20-boss-glare 30300,2100 2,6 11 5
adb shell dumpsys gfxinfo "$PKG" | sed -n '1,30p' > shots/gfxinfo-boss.txt || true
from 21-swallow 30550,2100 2,9 13 6
from 22-shade-slash abyss 0,1 9 2
from 23-shade-split abyss 0,2 9 2
from 24-shade-maw abyss 0,4 10 3
from 25-shade-halt abyss 1,5 9 4
from 26-shade-night abyss 1,6 12 3
adb shell dumpsys gfxinfo "$PKG" | sed -n '1,30p' > shots/gfxinfo-shade.txt || true
key 344 416; sleep 1
# 格挡：按住键，看气罩和守势条
adb shell input swipe $((W - 344 * H / 720)) "$(at 416)" $((W - 344 * H / 720)) "$(at 416)" 9000 &
sleep 5; shot 27-guard; wait $!
check "格挡"
from 28-shade-fall abyss 1,9 13 5

# 切到后台再回来
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am start -W -n "$PKG/.app.MainActivity"
sleep 3
shot 14-resume
check "切后台"

echo "冒烟测试通过"
