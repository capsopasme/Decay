# 雕刻场景素材

场景里的石头、树、山、云都是算出来的：C 写的有向距离场光线步进，把主光、天光（含遮蔽）、材质分别烤进 R、G、B，覆盖率放 A；再过一遍 Kuwahara 滤波，出笔触。手机上由 `RELIEF` 着色器按当时的天色上色，所以同一张图能在四处天地里用。

中间文件很多，拷到仓库外头跑：

```
mkdir -p /tmp/sculpt && cp tools/sculpt/* /tmp/sculpt && cd /tmp/sculpt
for x in a b c d grass range kuwa; do gcc -O3 -march=native -ffast-math -fopenmp $x.c -o $x -lm; done
./a && ./b && ./c && ./d && ./range && ./grass    # 带上名字只烤一件，如 ./a cliff
./kuwa 4 8 *.pam                                         # 写出 k_*.pam
SKIM=仓库路径 python3 build.py
```

`a` 风原，`b` 镜海，`c` 荧林，`d` 霜境，`range` 冲刷出来的远山，`grass` 地面的草和雪边。`build.py` 照 `sets.txt` 拼图集、写 webp，并生成 `game/Cut.java`（别手改它）。

下面这一路怪物零件游戏里已经不用了（小怪、精英、头目现在都是画好的拆件图，见 `tools/art/`），留着备查。

怪物的零件是另一路：`m1.c`（小怪和精英）、`m2.c`（三个头目）烤的不是光，是法线、遮蔽和料子，手机上由 `LIMB` 着色器现打光，所以零件怎么转明暗都对。

```
gcc -O3 -march=native -ffast-math -fopenmp m1.c -o m1 -lm && gcc -O3 -march=native -ffast-math -fopenmp m2.c -o m2 -lm
QUICK=1.3 FINE=2 ./m1 && QUICK=1.3 FINE=2 ./m2    # 带上名字只烤一件；FINE=1 是草样
python3 look.py 出图.png 1800 iron w_helm r_hood:bone   # 看看样子
PPU=70.2 SKIM=仓库路径 python3 mpack.py              # 拼图集，生成 game/Limb.java；PPU 是 54 乘 QUICK
```
