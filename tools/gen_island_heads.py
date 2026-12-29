#!/usr/bin/env python3
"""Renders Hypixel island warp heads as mini cube icons.

Texture ids come from /devtools dumpheads on the island warp menu. Each skin
is projected into a 16x16 isometric cube (top, side, front faces) so the icon
reads like a player head item in a slot, not a flat face sticker. The side
face is darkened for depth. Run from the repo root:
python3 tools/gen_island_heads.py
"""

import io
import os
import urllib.request

from PIL import Image

OUT = "src/main/resources/assets/skyblocktileman/textures/gui/profile"

IDS = {
    "private_island": "35f4b40cef9e017cd4112d26b62557f8c1d5b189da2e99534222bc8cec7d9196",
    "hub": "d7cc6687423d0570d556ac53e0676cb563bbdd9717cd8269bdebed6f6d4e7bf8",
    "dungeon_hub": "9b56895b9659896ad647f58599238af532d46db9c1b0389b8bbeb70999dab33d",
    "galatea": "1d0f7add6063bf27dadb2b62ed0efa809ef28d96b896bf1ee675b4f7b5b1282e",
    "golemforge": "c82ff06fd33802aabfb557775a7e5acd2ac721d07f711b13e5907ee3d8517373",
    "dwarven_mines": "6b20b23c1aa2be0270f016b4c90d6ee6b8330a17cfef87869d6ad60b2ffbf3b5",
    "crystal_hollows": "21dbe30b027acbceb612563bd877cd7ebb719ea6ed1399027dcee58bb9049d4a",
    "spiders_den": "2ff708485e8630e6a54da44c995461619d378dfcf5cf714bc22a069a386a3df2",
    "end": "1cab25554cc4fb74518073f0a96c59905c014e5cf638420e46f3ec47f1cfae68",
    "crimson_isle": "64457b2d7acf522d1912f0d6c6139440ba9d333a6bf61a2e9440e7fb3788939e",
    "garden": "8a4ff17e84583b4a62005a3e81fbc22f6aee594efe5294b06f3eeffcdf3af282",
    "rift": "f769bbb9fb2316808131e6c2d02ce14e3aab674deb4b558bb265c3141d199b08",
}

# face name: (skin source box, dest corners TL TR BR BL of the parallelogram);
# kept narrow and tall so the cube does not read stretched wide
FACES = {
    "top": ((8, 0, 16, 8), [(8, 0), (14, 3), (8, 6), (2, 3)]),
    "side": ((0, 8, 8, 16), [(2, 3), (8, 6), (8, 13), (2, 10)]),
    "front": ((8, 8, 16, 16), [(8, 6), (14, 3), (14, 10), (8, 13)]),
}


def warp(skin, box, corners, factor):
    """Rasterize an 8x8 skin region onto its dest parallelogram pixel by
    pixel; PIL affine transforms kept misplacing the faces."""
    tl, tr, bl = corners[0], corners[1], corners[3]
    ex = ((tr[0] - tl[0]) / 8.0, (tr[1] - tl[1]) / 8.0)
    ey = ((bl[0] - tl[0]) / 8.0, (bl[1] - tl[1]) / 8.0)
    det = ex[0] * ey[1] - ex[1] * ey[0]
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = out.load()
    src = skin.load()
    for y in range(16):
        for x in range(16):
            dx = x + 0.5 - tl[0]
            dy = y + 0.5 - tl[1]
            u = (ey[1] * dx - ey[0] * dy) / det
            v = (-ex[1] * dx + ex[0] * dy) / det
            if 0 <= u < 8 and 0 <= v < 8:
                r, g, b, a = src[box[0] + int(u), box[1] + int(v)]
                px[x, y] = (int(r * factor), int(g * factor), int(b * factor), a)
    return out


def main():
    os.makedirs(OUT, exist_ok=True)
    for key, tid in IDS.items():
        url = "https://textures.minecraft.net/texture/" + tid
        skin = Image.open(
            io.BytesIO(urllib.request.urlopen(url, timeout=20).read())
        ).convert("RGBA")
        canvas = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for name, (box, corners) in FACES.items():
            factor = 0.8 if name == "side" else 1.0
            canvas = Image.alpha_composite(canvas, warp(skin, box, corners, factor))
        canvas.save(os.path.join(OUT, "island_" + key + ".png"))
        print("wrote island_" + key + ".png")


if __name__ == "__main__":
    main()
