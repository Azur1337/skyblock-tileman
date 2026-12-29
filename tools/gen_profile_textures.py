#!/usr/bin/env python3
"""Generates the profile tab button plates.

Authored pixel art, Pillow only. Sizes and offsets are mirrored in
client/tileman/ui/profile/ProfileLayout.java; change both together.
Run from the repo root: python3 tools/gen_profile_textures.py
"""

import os

from PIL import Image

OUT = "src/main/resources/assets/skyblocktileman/textures/gui/profile"

BTN = 18

# --- palette ---
BTN_FACE = (168, 168, 168, 255)
BTN_LIGHT = (198, 198, 198, 255)
BTN_DARK = (110, 110, 110, 255)
BTN_EDGE = (30, 30, 30, 255)

SEL_FACE = (198, 198, 198, 255)
SEL_LIGHT = (255, 255, 255, 255)

CLEAR = (0, 0, 0, 0)


def rect(px, x0, y0, x1, y1, color):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[x, y] = color


def button(selected):
    img = Image.new("RGBA", (BTN, BTN), CLEAR)
    px = img.load()
    rect(px, 0, 0, BTN, BTN, BTN_EDGE)
    rect(px, 1, 1, BTN - 1, BTN - 1, SEL_FACE if selected else BTN_FACE)
    rect(px, 1, 1, BTN - 1, 2, SEL_LIGHT if selected else BTN_LIGHT)
    rect(px, 1, 1, 2, BTN - 1, SEL_LIGHT if selected else BTN_LIGHT)
    rect(px, 1, BTN - 2, BTN - 1, BTN - 1, BTN_DARK)
    rect(px, BTN - 2, 1, BTN - 1, BTN - 1, BTN_DARK)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    button(False).save(os.path.join(OUT, "btn.png"))
    button(True).save(os.path.join(OUT, "btn_sel.png"))
    print("wrote btn, btn_sel to", OUT)


if __name__ == "__main__":
    main()
