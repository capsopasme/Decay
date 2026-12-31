#!/usr/bin/env python3
"""首领和精英用的那几件烘焙件（石绣球、雪团、冰帘、贴地涌的冰棱和石板）：过一遍手绘笔触，存成 make_lords.py 要收的 png。
BAKE_OUT=烘出来的图在哪儿 ART=存到哪儿 python3 tools/art/bake/looks.py"""
import os, sys
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from post import post
ART = os.environ.get('ART') or os.path.dirname(HERE)
ICE = dict(r=2, gain=1.0, gamma=1.08, line=0.55, sat=0.95); STONE = dict(ICE, sat=0.45)
LOOK = dict(gate_ball=dict(r=2, gain=1.5, gamma=0.9, sat=0.45), snowball=dict(r=3, gain=0.95, gamma=1.18, line=0.6, sat=0.8), icefall=dict(r=3, gain=1.0, gamma=1.05, line=0.6, sat=0.95),
            surge_ice=ICE, spire_ice=ICE, surge_stone=STONE, spire_stone=STONE)
for name, look in LOOK.items():
    a = post(name, **look).astype(float)
    if name == 'icefall':  # 两边别像刀切的：顺着冰柱的势头有进有出
        a[:6] = a[6]  # 顶上那道勾边去掉，游戏里要倒着再接一幅
        h, w = a.shape[:2]; t = np.arange(h) / h; x = np.arange(w)[None]
        for side, q in ((0, 1.3), (1, 4.1)):
            cut = 9 + 6 * np.sin(t * 9 + q) + 4 * np.sin(t * 23 + q * 2) + 2.5 * np.sin(t * 57 + q * 3)
            d = x - cut[:, None] if side == 0 else w - 1 - x - cut[:, None]
            a[..., 3] *= np.clip(d / 1.6, 0, 1)
            ink = np.exp(-np.clip(d - 1, 0, None) / 2.2)[..., None] * 0.55  # 边上收一道深蓝
            a[..., :3] = a[..., :3] * (1 - ink) + np.array([34, 62, 104.]) * ink
    if name.endswith('_stone'):
        a[..., :3] *= (1.0, 0.99, 0.88)
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(os.path.join(ART, name + '.png'))
    print(name, a.shape[1], a.shape[0])
