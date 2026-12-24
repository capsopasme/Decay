#!/usr/bin/env python3
"""从抠好的斗笠头素材做启动图标前景。用法: python3 tools/art/make_icon.py"""
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
head = Image.open(os.path.join(ROOT, "app/src/main/assets/art/head.webp")).convert("RGBA")
head = head.crop(head.getbbox())
size = 432
icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
# 自适应图标只保证中间 66% 可见
scale = min(size * 0.70 / head.width, size * 0.62 / head.height)
head = head.resize((round(head.width * scale), round(head.height * scale)), Image.LANCZOS)
glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
ImageDraw.Draw(glow).ellipse([size * 0.24, size * 0.24, size * 0.76, size * 0.76], fill=(122, 58, 214, 80))
icon.alpha_composite(glow.filter(ImageFilter.GaussianBlur(34)))
icon.alpha_composite(head, ((size - head.width) // 2, (size - head.height) // 2))
icon.save(os.path.join(ROOT, "app/src/main/res/drawable-nodpi/ic_fg.png"))
