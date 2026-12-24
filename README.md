# Decay

横屏动作跑酷。角色由三层实时叠成：**本体**（3D 骨架 + 原画部件）、**长披风**（质点布料）、**护身死气**（流体烟场 + AGSL 水墨着色器），姿态一变三者跟着变。

需要安卓 13 及以上。离线，只用震动权限。

## 操作

| 手势 | 招式 |
|---|---|
| 点一下 | 跃空 |
| 空中再点 | 侧空翻 |
| 按住 | 御风（滑翔） |
| 空中下滑 | 坠星（下冲） |
| 地面下滑 | 掠地（滑铲） |
| 右滑 | 瞬步 |

开场是自动演示，轻触接管。右上角：「演」重新看演示，「慢」0.3 倍速看动作细节。

## 拿 APK

- 每次推送，Actions 里下载 `Decay-apk` 产物；
- 要发 Release：推一个 `v*` 标签，或在 Actions 里手动运行并勾选 release。

签名用仓库 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。

## 代码结构

- `app/src/main/java/.../game/`：纯 Java 游戏逻辑与画法（不依赖安卓）
  - `Rig` `Pose` `Hero`：骨架、姿态、招式
  - `HeroBody`：本体、袖、眼光；`Band` `Skirt` `Sleeve` `Streamer`：布料
  - `Smoke` `Wisps` `Shaders`：护身死气
- `app/src/main/java/.../app/`：安卓外壳（Canvas + AGSL）
- `tools/preview/`：电脑上出画面和视频（需要 `skia-python`、`ffmpeg`）
  `tools/preview/run.sh out.mp4 10 60`
- `tools/sim/`：逻辑压力测试
- `tools/art/make_art.py`：从原画抠部件。原图没有放进仓库，要重新抠图时放到 `tools/art/hero.jpeg`
