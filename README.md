# Decay

横屏动作跑酷。角色由三层实时叠成：**本体**（3D 骨架 + 原画部件）、**长披风**（质点布料）、**护身死气**（流体烟场 + AGSL 水墨着色器），姿态一变三者跟着变。

需要安卓 13 及以上。离线，只用震动权限。

## 操作

| 手势 | 招式 |
|---|---|
| 点一下 | 跃空：又低又远的大跨步 |
| 空中再点 | 翻云：直冲高处，倒悬劈腿翻一圈 |
| 坠崖时点 | 翻崖：手撑崖沿倒翻上去（贴着崖壁滑落时也行） |
| 按住 | 御风（滑翔） |
| 空中下滑 | 坠星（下冲） |
| 地面下滑 | 掠地（滑铲） |
| 右滑 | 瞬步 |

右下角是技能键，可以一边按住御风一边点：

| 键 | 招式 |
|---|---|
| 斩 | 普攻「墨痕」三段：横抹、反撩、回锋 |
| 笠 | 笠刃：掷出斗笠，去回各割一次 |
| 噬 | 鬼面噬：披风里的鬼面扑出去 |
| 莲 | 墨莲葬：以人为心绽开墨莲，半个屏幕、四面八方都波及，越近越疼 |
| 蚀 | 大招「蚀日」：需蓄满（打中敌人蓄得快） |

除大招外，所有动作和招式随时可以互相打断；空中打中敌人，翻云和瞬步会立刻回来，可以一直连下去。

路上的纸傀是练招靶子，不还手。

开场是自动演示，轻触接管。右上角：「演」重新看演示，「慢」0.3 倍速看动作细节。

## 拿 APK

- 每次推送，Actions 里下载 `Decay-apk` 产物；
- 要发 Release：推一个 `v*` 标签，或在 Actions 里手动运行并勾选 release。

签名用仓库 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。

## 代码结构

- `app/src/main/java/.../game/`：纯 Java 游戏逻辑与画法（不依赖安卓）
  - `Rig` `Pose` `Clip` `Hero`：骨架、姿势与双腿 IK、关键帧、动作状态机
  - `Camera`：运镜（推拉、升降、倾斜、震动）
  - `HeroBody`：本体、袖、轮廓光；`Band` `Skirt` `Sleeve` `Streamer`：布料
  - `Smoke` `Wisps`：护身死气
  - `Shaders`：天色、死气、气态披风、层次水墨、墨莲、墨石、蚀日一笔、底片
  - `Combat` `Arts` `Brush`：招式判定与画法
- `app/src/main/java/.../app/`：安卓外壳（Canvas + AGSL）
- `tools/preview/`：电脑上出画面和视频（需要 `skia-python`、`ffmpeg`）
  `tools/preview/run.sh out.mp4 10 60`
  调姿势时用放大表，一张图看一组动作的轮廓：`POSES=run,flip,vault,air,ground,cut,cast tools/preview/run.sh 目录`
- `tools/sim/`：逻辑压力测试
- `tools/art/make_art.py`：从原画抠部件（`calm` 参数只重做“抹掉眼尾电光”）。原图没有放进仓库，要重新抠图时放到 `tools/art/`：`body.jpeg`（不带披风的全身）、`head.jpeg`（斗笠和头）、`cape.jpeg`（单独的披风）
