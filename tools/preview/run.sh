#!/usr/bin/env bash
# 一键预览。用法: tools/preview/run.sh 输出(.mp4 或目录) [时长秒] [帧率] [脚本] [缩放]
# 姿势放大表: POSES=run,flip,vault,air,ground,cut,cast [CAPE=true] tools/preview/run.sh 目录
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TMP="${TMPDIR:-/tmp}/decay-preview"
mkdir -p "$TMP/out"
rm -rf "$TMP/out" "$TMP/frames.bin"
javac -encoding UTF-8 -d "$TMP/out" "$ROOT"/app/src/main/java/io/github/capsopasme/decay/game/*.java \
  "$ROOT"/tools/preview/*.java
java ${POSES:+-Dposes=$POSES} ${CHART:+-Dchart="$CHART"} ${AT:+-Dat=$AT} ${DUEL:+-Dduel=$DUEL} ${ABYSS:+-Dabyss=$ABYSS} -Dcape="${CAPE:-false}" -Dstir="${STIR:-0.1}" -Dfrom="${FROM:-0}" -Dseed="${SEED:-4}" -cp "$TMP/out" Preview "$ROOT/app/src/main/assets/art" "$TMP/frames.bin" \
  "${2:-6}" "${3:-60}" "${4:-}"
FPS="${3:-60}" python3 "$ROOT/tools/preview/render.py" "$TMP/frames.bin" "$ROOT/app/src/main/assets/art" "$1" "${5:-1}"
