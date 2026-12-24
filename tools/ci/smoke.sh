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

# 接管后用手势出招
read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
echo "屏幕 ${W}x${H}"
X=$((W / 2)); Y=$((H / 2))
adb shell input tap $X $Y; sleep 1
shot 2-jump
adb shell input tap $X $Y; adb shell input tap $X $Y
shot 3-flip
sleep 2
adb shell input swipe $X $Y $((X + W / 4)) $Y 80
shot 4-dash
sleep 2
adb shell input swipe $X $Y $X $((Y + H / 4)) 80
shot 5-slide
sleep 2
adb shell input swipe $X $Y $X $Y 1200
shot 6-hold
sleep 3
check "手势"

# 右下角的技能键：普攻三连、三个小招、大招（坐标按 720 高的游戏画面换算）
read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
key() { adb shell input tap $((W - (26 + $1) * H / 720)) $(($2 * H / 720)); }
key 84 612; key 84 612; key 84 612
shot 8-combo
sleep 2
key 232 650; shot 9-hat
key 232 650; shot 9-swap   # 斗笠还在外面时再点：换影
sleep 1
key 208 540; shot 10-ghost
sleep 1
key 96 476; shot 11-lotus
sleep 1
key 62 360
for i in 1 2 3 4 5 6; do sleep 9; shot "12-eclipse-$i"; done # 模拟器很慢，大招要放很久，隔一会儿拍一张
check "技能键"

adb shell dumpsys gfxinfo "$PKG" | sed -n '1,30p' > shots/gfxinfo.txt || true

# 切到后台再回来
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am start -W -n "$PKG/.app.MainActivity"
sleep 3
shot 7-resume
check "切后台"

echo "冒烟测试通过"
