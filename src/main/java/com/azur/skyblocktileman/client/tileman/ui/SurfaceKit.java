package com.azur.skyblocktileman.client.tileman.ui;

import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

// Shared draw primitives for custom GUI surfaces (UI-DESIGN section 11c).
public final class SurfaceKit {

    public static final int WHITE = 0xFFFFFFFF;
    public static final int GRAY = 0xFFAAAAAA;
    public static final int GOLD = 0xFFFFAA00;
    public static final int GREEN = 0xFF55FF55;
    public static final int RED = 0xFFFF5555;
    public static final int FRAME_EDGE = 0xFF2F2F2F;
    public static final int PLATE_FACE = 0xFFC6C6C6;
    public static final int PLATE_LIGHT = 0xFFFFFFFF;
    public static final int PLATE_DARK = 0xFF555555;
    public static final int HOVER = 0x33FFFFFF;
    public static final int PANEL_FILL = 0xFF2B2B2B;
    public static final int PANEL_EDGE = 0xFF171717;
    public static final int PANEL_LIGHT = 0xFF3D3D3D;
    public static final int PANEL_DARKC = 0xFF101010;
    public static final int ROW_FILL = 0xFF242424;
    public static final int NAME_BLUE = 0xFF9BC5EC;

    private SurfaceKit() {}

    // light beveled chassis with chamfered corners so the window reads rounded
    public static void drawChassis(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h
    ) {
        fillRounded(graphics, x, y, w, h, FRAME_EDGE);
        fillRounded(graphics, x + 1, y + 1, w - 2, h - 2, PLATE_FACE);
        graphics.fill(x + 2, y + 1, x + w - 2, y + 2, PLATE_LIGHT);
        graphics.fill(x + 1, y + 2, x + 2, y + h - 2, PLATE_LIGHT);
        graphics.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, PLATE_DARK);
        graphics.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, PLATE_DARK);
    }

    // dark beveled panel with square corners; only the outer chassis rounds
    public static void drawPanel(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h
    ) {
        int x1 = x + w;
        int y1 = y + h;
        graphics.fill(x, y, x1, y1, PANEL_EDGE);
        graphics.fill(x + 1, y + 1, x1 - 1, y1 - 1, PANEL_FILL);
        graphics.fill(x + 1, y + 1, x1 - 1, y + 2, PANEL_LIGHT);
        graphics.fill(x + 1, y + 1, x + 2, y1 - 1, PANEL_LIGHT);
        graphics.fill(x + 1, y1 - 2, x1 - 1, y1 - 1, PANEL_DARKC);
        graphics.fill(x1 - 2, y + 1, x1 - 1, y1 - 1, PANEL_DARKC);
    }

    // gray beveled button plate: light top-left, dark bottom-right, dark outline
    public static void drawPlate(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h,
        boolean hover
    ) {
        graphics.fill(x, y, x + w, y + h, FRAME_EDGE);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, PLATE_FACE);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, PLATE_LIGHT);
        graphics.fill(x + 1, y + 1, x + 2, y + h - 1, PLATE_LIGHT);
        graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, PLATE_DARK);
        graphics.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, PLATE_DARK);
        if (hover) {
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, HOVER);
        }
    }

    // flush dark stat band: fill, bottom divider, inset top/left highlight
    public static void drawRowBand(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h,
        boolean hover
    ) {
        graphics.fill(x, y, x + w, y + h - 1, ROW_FILL);
        graphics.fill(x, y + h - 1, x + w, y + h, PANEL_DARKC);
        if (hover) {
            graphics.fill(x + 2, y + 2, x + w - 1, y + h - 1, HOVER);
        }
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, PANEL_LIGHT);
        graphics.fill(x + 1, y + 1, x + 2, y + h - 1, PANEL_LIGHT);
    }

    // rect whose four corners step in by one pixel per row, a cheap chamfer
    public static void fillRounded(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h,
        int color
    ) {
        graphics.fill(x + 2, y, x + w - 2, y + 1, color);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        graphics.fill(x, y + 2, x + w, y + h - 2, color);
        graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        graphics.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    // raised tab above the chassis top edge, text is the screen or page title
    public static void renderTitleTab(
        GuiGraphicsExtractor graphics,
        Font font,
        String title,
        int cx,
        int topPos
    ) {
        String upper = title.toUpperCase(Locale.ROOT);
        int w = font.width(upper) + 16;
        int x = cx - w / 2;
        int y = topPos - 7;
        graphics.fill(x, y, x + w, y + 14, PANEL_FILL);
        graphics.fill(x, y, x + w, y + 1, PANEL_LIGHT);
        graphics.fill(x, y + 13, x + w, y + 14, PANEL_DARKC);
        graphics.fill(x, y, x + 1, y + 14, PANEL_LIGHT);
        graphics.fill(x + w - 1, y, x + w, y + 14, PANEL_DARKC);
        graphics.text(font, Component.literal(upper), x + 8, y + 3, WHITE);
    }

    public static void blitIcon(
        GuiGraphicsExtractor graphics,
        Identifier icon,
        int x,
        int y,
        int size
    ) {
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            icon,
            x,
            y,
            0,
            0,
            size,
            size,
            size,
            size
        );
    }
}
