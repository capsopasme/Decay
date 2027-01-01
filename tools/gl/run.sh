#!/usr/bin/env bash
# 在电脑上跑手机那套渲染代码（GlGfx 原样编译，android.* 用 shim 里的替身，OpenGL ES 3 用 Mesa 软件渲染），看画面、录像。
#   tools/gl/run.sh 键=值 ...
#   画面：out=前缀 from=第几秒开始 every=隔几秒 n=几张      录像：rec=几秒 out=前缀（写 前缀.mp4，声音一起录）
#   局面：lived=假装跑了多少秒 biome=0..12 only=只排哪种路 seed= god=1 nofoes=1 title=1 learned=0 calm=1（不出手） flat=1（平路）
#   叫东西出来：call=boss0..9[招][x]|mob0..6|elite0..3[招]|soar0..4|ride0..5|skill0..6|bag|fly|loot编号|elite|die|slay|stare（鬼域回头）|mode0..10 callat=第几秒 rite=第几秒放大招 then=同样的写法 thenat=第几秒再叫一回
#   一帧不落地画（拖尾、大氅才连贯，慢）：drawall=1 drawfrom=从第几秒起
#   点屏幕：tap=时刻:x:y;时刻:x:y…　打倒头目：slay=第几秒
# 需要 Linux、JDK 17、Mesa 的 EGL（libegl1 libgles2）；头一回会从 Maven 取 LWJGL。录像要 ffmpeg，转素材要 Pillow。
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
WORK="${TMPDIR:-/tmp}/skim-gl"
mkdir -p "$WORK/lib" "$WORK/art" "$WORK/out"
V=3.3.4
get() { [ -s "$WORK/lib/$2" ] || curl -fsSL -o "$WORK/lib/$2" "https://repo1.maven.org/maven2/org/lwjgl/$1/$V/$2"; }
get lwjgl "lwjgl-$V.jar"
get lwjgl "lwjgl-$V-natives-linux.jar"
get lwjgl-opengles "lwjgl-opengles-$V.jar"
get lwjgl-opengles "lwjgl-opengles-$V-natives-linux.jar"
get lwjgl-egl "lwjgl-egl-$V.jar"
CP="$(ls "$WORK"/lib/*.jar | tr '\n' ':')"
python3 "$HERE/art.py" "$ROOT/app/src/main/assets/art" "$WORK/art"
SRC="$ROOT/app/src/main/java/io/github/capsopasme/decay"
find "$HERE/shim" "$HERE/drv" -name '*.java' > "$WORK/files"
ls "$SRC"/game/*.java "$SRC/app/GlGfx.java" "$SRC/app/GlShaders.java" "$SRC/app/GlPaint.java" >> "$WORK/files"
javac -nowarn -encoding UTF-8 -cp "$CP" -d "$WORK/out" "@$WORK/files"
export EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=1
go() { java -Dart="$WORK/art" -Xmx3g -cp "$CP:$WORK/out" io.github.capsopasme.decay.game.Host "$@"; }

out=""
rec=""
for a in "$@"; do
  case "$a" in
    out=*) out="${a#out=}" ;;
    rec=*) rec=1 ;;
  esac
done
if [ -z "$rec" ]; then
  go "$@"
  exit
fi
: "${out:?录像要给 out=前缀}"
rm -f "$out.pipe"
mkfifo "$out.pipe"
ffmpeg -y -loglevel error -f image2pipe -c:v ppm -framerate 30 -i "$out.pipe" -c:v libx264 -preset veryfast -crf 19 -pix_fmt yuv420p "$out.v.mp4" &
pid=$!
exec 9> "$out.pipe"
go "$@"
exec 9>&-
wait "$pid"
ffmpeg -y -loglevel error -i "$out.v.mp4" -f f32le -ar 32000 -ac 2 -i "$out.f32" -c:v copy -c:a aac -b:a 192k -shortest "$out.mp4"
rm -f "$out.pipe" "$out.v.mp4" "$out.f32"
