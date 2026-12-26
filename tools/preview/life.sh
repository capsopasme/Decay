#!/usr/bin/env bash
# 《百岁》出画面。用法: tools/preview/life.sh 输出(.mp4 或目录) [时长秒] [帧率] [脚本] [缩放]
# 环境变量: AGE 从几岁开始  ONLY 只排哪一种路(见 Fate)  REGION 待在哪处地界(0 田野 1 水乡 2 竹海 3 石林)  FROM 从第几秒录  SEED  BOT=false 不要机器人  TITLE=1 标题  FRESH=1 头一世带教学  WAV=文件 把声音也录下来
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TMP="${TMPDIR:-/tmp}/decay-life${SLOT:-}"
mkdir -p "$TMP/out"
rm -rf "$TMP/out" "$TMP/frames.bin"
javac -encoding UTF-8 -d "$TMP/out" "$ROOT"/app/src/main/java/io/github/capsopasme/decay/game/*.java "$ROOT"/tools/preview/*.java
java -Dage="${AGE:-0}" -Donly="${ONLY:--1}" -Dregion="${REGION:--1}" -Dfrom="${FROM:-0}" -Dseed="${SEED:-4}" -Dbot="${BOT:-true}" -Dbest="${BEST:-0}" ${TITLE:+-Dtitle=1} ${FRESH:+-Dfresh=1} ${WAV:+-Dwav=$WAV} \
  -cp "$TMP/out" LifePreview "$ROOT/app/src/main/assets/art" "$TMP/frames.bin" "${2:-6}" "${3:-60}" "${4:-}"
FPS="${3:-60}" python3 "$ROOT/tools/preview/render.py" "$TMP/frames.bin" "$ROOT/app/src/main/assets/art" "$1" "${5:-1}"
