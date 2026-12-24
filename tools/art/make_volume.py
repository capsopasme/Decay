#!/usr/bin/env python3
"""给角色的各个部件算“体积图”。用法: python3 tools/art/make_volume.py

把平面的部件当成一只充了气的软模：轮廓处厚度为零，越往里越鼓（解一次泊松方程，再开方），
叠上原画明暗带来的褶皱起伏，得到每个像素的法线和厚度。着色器拿它做真正的打光，
平面贴图才有立体的体积感。

产物 *_v.webp：R、G 是法线 x、y（128 为零，y 向下），B 是厚度（0 边缘，255 最鼓），不透明。
"""
import os

import cv2
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ART = os.path.join(os.path.dirname(os.path.dirname(HERE)), "app/src/main/assets/art")

# 部件: (鼓的程度, 褶皱起伏的强度, 贴图边界算不算轮廓, 上下各多少像素接着别的部件)
PARTS = {
    "hat": (0.80, 0.9, True), "head": (0.9, 0.8, True), "torso": (1.0, 1.1, True), "forearm": (1.0, 0.8, True, 20),
    "hand": (1.0, 0.9, True), "limb": (1.0, 0.8, False, 16),
    "cape": (0.22, 0.9, True), "shawl": (0.7, 0.9, True), "shaft": (0.9, 0.7, True), "foot": (0.9, 0.7, True),
}


def poisson(mask, edge, rounds=900):
    """∇²h = -1，轮廓外 h = 0；edge 为假时贴图边界不算轮廓（那里还连着别的布）"""
    m = mask.astype(np.float32)
    pad = 1
    m = cv2.copyMakeBorder(m, pad, pad, pad, pad, cv2.BORDER_CONSTANT if edge else cv2.BORDER_REPLICATE)
    h = np.zeros_like(m)
    kernel = np.array([[0, 1, 0], [1, 0, 1], [0, 1, 0]], np.float32) / 4
    for _ in range(rounds):
        h = (cv2.filter2D(h, -1, kernel, borderType=cv2.BORDER_REPLICATE) + 0.25) * m
    return h[pad:-pad, pad:-pad]


def volume(name, puff, bump, edge, joint=0):
    rgba = np.asarray(Image.open(os.path.join(ART, name + ".webp")).convert("RGBA")).astype(np.float32)
    a = rgba[..., 3] / 255
    solid = cv2.GaussianBlur(a, (0, 0), 1.2) > 0.45
    if joint:
        ys = np.where(solid.any(axis=1))[0]
        lo, hi = ys[0] + joint, ys[-1] - joint
        solid[:lo] = solid[lo]
        solid[hi:] = solid[hi]
    h = np.sqrt(np.maximum(poisson(solid, edge), 0))
    top = np.percentile(h[solid], 97)
    round_ = np.minimum(h / top, 1.15)
    # 褶皱：原画亮的地方当作凸起；去掉大块明暗，只留中频
    lum = (rgba[..., 0] * 0.3 + rgba[..., 1] * 0.5 + rgba[..., 2] * 0.2) / 255
    lum = np.where(a > 0.05, lum, 0)
    w = np.maximum(cv2.GaussianBlur(a, (0, 0), 7), 1e-3)
    fine = cv2.GaussianBlur(lum * a, (0, 0), 1.1) / np.maximum(cv2.GaussianBlur(a, (0, 0), 1.1), 1e-3)
    broad = cv2.GaussianBlur(lum * a, (0, 0), 7) / w
    detail = np.clip((fine - broad) * 5.5, -1, 1)
    size = top * puff
    field = round_ * size + detail * bump * 1.25
    field = cv2.GaussianBlur(field, (0, 0), 1.3)
    gx = cv2.Sobel(field, cv2.CV_32F, 1, 0, ksize=3) / 8
    gy = cv2.Sobel(field, cv2.CV_32F, 0, 1, ksize=3) / 8
    n = np.dstack([-gx, -gy, np.ones_like(gx)])
    n /= np.linalg.norm(n, axis=2, keepdims=True)
    # 轮廓外延续最近的法线，采样到边缘时不会突然变平
    out = (~solid).astype(np.uint8)
    if out.any():
        _, lab = cv2.distanceTransformWithLabels(out, cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
        ys, xs = np.where(out == 0)
        table = np.zeros((lab.max() + 1, 2), np.int32)
        table[lab[ys, xs]] = np.stack([ys, xs], 1)
        src = table[lab]
        n = n[src[..., 0], src[..., 1]]
    img = np.dstack([n[..., 0] * 127 + 128, n[..., 1] * 127 + 128, np.clip(round_, 0, 1) * 255])
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB").convert("RGBA").save(
        os.path.join(ART, name + "_v.webp"), lossless=True, method=6)
    print("%-8s %4dx%-4d" % (name, a.shape[1], a.shape[0]))
    return img


if __name__ == "__main__":
    for part, args in PARTS.items():
        volume(part, *args)
