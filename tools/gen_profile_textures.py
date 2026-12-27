#!/usr/bin/env python3
"""Generates the profile-device chassis texture used by ProfileScreen.

Retro handheld pixel art, Pillow only. Geometry constants here are mirrored in
client/tileman/ui/profile/ProfileLayout.java; change both together.
Run from the repo root: python3 tools/gen_profile_textures.py
"""

import os

from PIL import Image

OUT = "src/main/resources/assets/skyblocktileman/textures/gui/profile"

# --- geometry (mirror of ProfileLayout.java) ---
W, H = 300, 236
CHAMFER = 5

SCREEN = (12, 20, 180, 116)  # x0, y0, x1, y1 inclusive-ish (exclusive end)
PORTRAIT = (20, 28, 84, 92)
BANNER = (92, 34, 172, 50)
STATUS_ICON_Y = 96
STATUS_ICON_XS = (92, 122, 152)
TAB_PANEL = (188, 20, 288, 116)
TAB_X = 228
TAB_YS = (23, 47, 71, 95)
TAB_SIZE = 20
CLOSE_SOCKET = (12, 122, 32, 142)
BOTTOM = (12, 148, 288, 228)

# --- palette ---
BEZEL = (30, 120, 215, 255)
BEZEL_LIGHT = (90, 174, 242, 255)
BEZEL_DARK = (18, 80, 143, 255)
OUTLINE = (6, 26, 51, 255)

SCREEN_BG = (10, 22, 38, 255)
SCREEN_GRID = (19, 39, 63, 255)
INSET_DARK = (5, 25, 47, 255)
INSET_LIGHT = (47, 143, 230, 255)

PANEL_BG = (21, 95, 174, 255)
SOCKET = (10, 58, 114, 255)

PINK = (240, 81, 138, 255)
PINK_LIGHT = (255, 157, 187, 255)
PINK_DARK = (160, 37, 81, 255)
PINK_OUTLINE = (92, 16, 48, 255)

GREEN = (46, 204, 94, 255)
GREEN_HI = (125, 255, 158, 255)
GREEN_EDGE = (26, 122, 58, 255)

FILL = (15, 90, 176, 255)
FILL_GRID = (12, 74, 146, 255)
FILL_LIGHT = (47, 143, 230, 255)
FILL_DARK = (8, 58, 114, 255)


def rect(px, x0, y0, x1, y1, color):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[x, y] = color


def inset_bevel(px, box, dark, light):
    x0, y0, x1, y1 = box
    rect(px, x0, y0, x1, y0 + 1, dark)
    rect(px, x0, y0, x0 + 1, y1, dark)
    rect(px, x0, y1 - 1, x1, y1, light)
    rect(px, x1 - 1, y0, x1, y1, light)


def socket(px, box):
    inset_bevel(px, box, INSET_DARK, INSET_LIGHT)
    x0, y0, x1, y1 = box
    rect(px, x0 + 1, y0 + 1, x1 - 1, y1 - 1, SOCKET)


def main():
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()

    rect(px, 0, 0, W, H, BEZEL)
    # chamfered corners
    for y in range(H):
        for x in range(W):
            if (
                x + y < CHAMFER
                or (W - 1 - x) + y < CHAMFER
                or x + (H - 1 - y) < CHAMFER
                or (W - 1 - x) + (H - 1 - y) < CHAMFER
            ):
                px[x, y] = (0, 0, 0, 0)
    # bezel shading: light top/left, dark bottom/right
    rect(px, CHAMFER, 0, W - CHAMFER, 2, BEZEL_LIGHT)
    rect(px, 0, CHAMFER, 2, H - CHAMFER, BEZEL_LIGHT)
    rect(px, CHAMFER, H - 2, W - CHAMFER, H, BEZEL_DARK)
    rect(px, W - 2, CHAMFER, W, H - CHAMFER, BEZEL_DARK)

    # screen recess with faint grid
    rect(px, *SCREEN, SCREEN_BG)
    x0, y0, x1, y1 = SCREEN
    for gx in range(x0 + 8, x1, 8):
        rect(px, gx, y0 + 1, gx + 1, y1 - 1, SCREEN_GRID)
    for gy in range(y0 + 8, y1, 8):
        rect(px, x0 + 1, gy, x1 - 1, gy + 1, SCREEN_GRID)
    inset_bevel(px, SCREEN, INSET_DARK, INSET_LIGHT)

    # portrait: unlocked-tile staircase motif on dark grid
    rect(px, *PORTRAIT, SCREEN_BG)
    px0, py0, px1, py1 = PORTRAIT
    for gx in range(px0 + 8, px1, 8):
        rect(px, gx, py0, gx + 1, py1, SCREEN_GRID)
    for gy in range(py0 + 8, py1, 8):
        rect(px, px0, gy, px1, gy + 1, SCREEN_GRID)
    path = [(1, 1), (2, 1), (2, 2), (3, 2), (3, 3), (4, 3), (4, 4), (5, 4)]
    for cx, cy in path:
        tx, ty = px0 + cx * 8, py0 + cy * 8
        rect(px, tx, ty, tx + 7, ty + 7, GREEN)
        rect(px, tx, ty, tx + 7, ty + 1, GREEN_HI)
        rect(px, tx, ty + 6, tx + 7, ty + 7, GREEN_EDGE)
    # last cell is the player's current tile: ring + bright fill
    cx, cy = path[-1]
    tx, ty = px0 + cx * 8, py0 + cy * 8
    rect(px, tx - 1, ty - 1, tx + 8, ty + 8, GREEN_EDGE)
    rect(px, tx, ty, tx + 7, ty + 7, GREEN_HI)

    # name banner plate
    rect(px, *BANNER, PINK)
    bx0, by0, bx1, by1 = BANNER
    rect(px, bx0, by0, bx1, by0 + 2, PINK_LIGHT)
    rect(px, bx0, by0, bx0 + 2, by1, PINK_LIGHT)
    rect(px, bx0, by1 - 2, bx1, by1, PINK_DARK)
    rect(px, bx1 - 2, by0, bx1, by1, PINK_DARK)
    rect(px, bx0 - 1, by0 - 1, bx1 + 1, by0, PINK_OUTLINE)
    rect(px, bx0 - 1, by1, bx1 + 1, by1 + 1, PINK_OUTLINE)
    rect(px, bx0 - 1, by0 - 1, bx0, by1 + 1, PINK_OUTLINE)
    rect(px, bx1, by0 - 1, bx1 + 1, by1 + 1, PINK_OUTLINE)

    # tab panel with four recessed sockets
    rect(px, *TAB_PANEL, PANEL_BG)
    inset_bevel(px, TAB_PANEL, INSET_DARK, INSET_LIGHT)
    for ty in TAB_YS:
        socket(px, (TAB_X, ty, TAB_X + TAB_SIZE, ty + TAB_SIZE))

    # close button socket
    socket(px, CLOSE_SOCKET)

    # bottom readout panel with inventory-style grid
    rect(px, *BOTTOM, FILL)
    fx0, fy0, fx1, fy1 = BOTTOM
    for gx in range(fx0 + 30, fx1, 30):
        rect(px, gx, fy0 + 1, gx + 1, fy1 - 1, FILL_GRID)
    for gy in range(fy0 + 20, fy1, 20):
        rect(px, fx0 + 1, gy, fx1 - 1, gy + 1, FILL_GRID)
    rect(px, fx0, fy0, fx1, fy0 + 1, FILL_LIGHT)
    rect(px, fx0, fy0, fx0 + 1, fy1, FILL_LIGHT)
    rect(px, fx0, fy1 - 1, fx1, fy1, FILL_DARK)
    rect(px, fx1 - 1, fy0, fx1, fy1, FILL_DARK)

    os.makedirs(OUT, exist_ok=True)
    img.save(os.path.join(OUT, "device.png"))
    print("wrote", os.path.join(OUT, "device.png"), img.size)


if __name__ == "__main__":
    main()
