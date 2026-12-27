#!/usr/bin/env python3
"""Generates the profile GUI pieces: dark panel, button plates, tab glyphs.

Authored pixel art, Pillow only. Sizes and offsets are mirrored in
client/tileman/ui/profile/ProfileLayout.java; change both together.
Run from the repo root: python3 tools/gen_profile_textures.py
"""

import os

from PIL import Image

OUT = "src/main/resources/assets/skyblocktileman/textures/gui/profile"

PANEL_W, PANEL_H = 126, 50
STATS_W, STATS_H = 200, 64
BTN = 18
SLOT = 18
ICON = 9

# --- palette ---
PANEL_FILL = (43, 43, 43, 255)
PANEL_EDGE = (23, 23, 23, 255)
PANEL_LIGHT = (61, 61, 61, 255)
PANEL_DARK = (16, 16, 16, 255)

BTN_FACE = (168, 168, 168, 255)
BTN_LIGHT = (198, 198, 198, 255)
BTN_DARK = (110, 110, 110, 255)
BTN_EDGE = (30, 30, 30, 255)

SEL_FACE = (198, 198, 198, 255)
SEL_LIGHT = (255, 255, 255, 255)

GLYPH = (74, 74, 74, 255)
CLEAR = (0, 0, 0, 0)


def rect(px, x0, y0, x1, y1, color):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[x, y] = color


def panel(w, h):
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    rect(px, 0, 0, w, h, PANEL_EDGE)
    rect(px, 1, 1, w - 1, h - 1, PANEL_FILL)
    rect(px, 1, 1, w - 1, 2, PANEL_LIGHT)
    rect(px, 1, 1, 2, h - 1, PANEL_LIGHT)
    rect(px, 1, h - 2, w - 1, h - 1, PANEL_DARK)
    rect(px, w - 2, 1, w - 1, h - 1, PANEL_DARK)
    return img


def slot():
    # recessed empty inventory cell: dark top-left bevel, light bottom-right
    img = Image.new("RGBA", (SLOT, SLOT), CLEAR)
    px = img.load()
    rect(px, 0, 0, SLOT, SLOT, BTN_EDGE)
    rect(px, 1, 1, SLOT - 1, SLOT - 1, (139, 139, 139, 255))
    rect(px, 1, 1, SLOT - 1, 2, (85, 85, 85, 255))
    rect(px, 1, 1, 2, SLOT - 1, (85, 85, 85, 255))
    rect(px, 1, SLOT - 2, SLOT - 1, SLOT - 1, (198, 198, 198, 255))
    rect(px, SLOT - 2, 1, SLOT - 1, SLOT - 1, (198, 198, 198, 255))
    return img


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


# 9x9 glyphs, '.' transparent, '#' glyph color
GLYPHS = {
    "profile": [
        "..#####..",
        ".#.....#.",
        ".#.###.#.",
        ".#.....#.",
        ".#.....#.",
        ".#.....#.",
        ".#.....#.",
        "..#####..",
        ".........",
    ],
    "skills": [
        "....#....",
        "....#....",
        "....#....",
        "....#....",
        ".#######.",
        "....#....",
        "....#....",
        "....#....",
        ".........",
    ],
    "combat": [
        ".#######.",
        ".#######.",
        ".##...##.",
        ".#######.",
        "..#####..",
        "...###...",
        "..#.#.#..",
        ".........",
        ".........",
    ],
    "awards": [
        "..#####..",
        ".#..#..#.",
        ".#..#..#.",
        ".#..#..#.",
        ".#..#..#.",
        "..#####..",
        "....#....",
        "..#####..",
        ".........",
    ],
}


def glyph(name):
    img = Image.new("RGBA", (ICON, ICON), CLEAR)
    px = img.load()
    for y, row in enumerate(GLYPHS[name]):
        for x, ch in enumerate(row):
            if ch == "#":
                px[x, y] = GLYPH
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    panel(PANEL_W, PANEL_H).save(os.path.join(OUT, "panel.png"))
    panel(STATS_W, STATS_H).save(os.path.join(OUT, "stats_panel.png"))
    slot().save(os.path.join(OUT, "slot.png"))
    button(False).save(os.path.join(OUT, "btn.png"))
    button(True).save(os.path.join(OUT, "btn_sel.png"))
    for name in GLYPHS:
        glyph(name).save(os.path.join(OUT, "icon_" + name + ".png"))
    print("wrote panel, btn, btn_sel and", len(GLYPHS), "icons to", OUT)


if __name__ == "__main__":
    main()
