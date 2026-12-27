"""把 webp 素材转成 png，给桌面上的 Java 读（标准库不认 webp）。用法：art.py 素材目录 输出目录"""
import glob
import os
import sys

from PIL import Image

for f in glob.glob(sys.argv[1] + '/*.webp'):
    o = os.path.join(sys.argv[2], os.path.basename(f)[:-5] + '.png')
    if not os.path.exists(o) or os.path.getmtime(o) < os.path.getmtime(f):
        Image.open(f).convert('RGBA').save(o, compress_level=1)
