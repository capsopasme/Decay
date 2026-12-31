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
    if name == 'icefall':  # 上头透一点天光，垂到底下才实
        u = 1 - np.arange(a.shape[0]) / a.shape[0]
        a[..., 3] *= (0.80 + 0.20 * np.clip((0.30 - u) / 0.25, 0, 1))[:, None]
    if name.endswith('_stone'):
        a[..., :3] *= (1.0, 0.99, 0.88)
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(os.path.join(ART, name + '.png'))
    print(name, a.shape[1], a.shape[0])
