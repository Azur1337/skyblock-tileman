package com.azur.skyblocktileman.client.tileman.ui;

import com.azur.skyblocktileman.client.tileman.SessionSummary;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

// Session readout shown on Hypixel disconnect and via /tileman session. A fully
// custom surface per UI-DESIGN section 11c, same language as the wizard: two
// page tabs (Overview / Skills) over a dark stat panel, manual hit-testing.
public final class SessionSummaryScreen extends Screen {

    private static final int W = 260;
    private static final int H = 248;
    private static final int TABS_Y = 18;
    private static final int TAB_H = 16;
    private static final int PANEL_Y = 42;
    private static final int PANEL_H = 172;
    private static final int ROW_H = 20;

    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;
    private static final int ROW_FILL = 0xFF242424;
    private static final int NAME_BLUE = 0xFF9BC5EC;

    // display order for the five token skills
    private static final String[] SKILLS = {
        "Combat",
        "Mining",
        "Foraging",
        "Farming",
        "Fishing",
    };

    private enum Page {
        OVERVIEW("Overview"),
        SKILLS("Skills");

        final String label;

        Page(String label) {
            this.label = label;
        }
    }

    private record Row(String label, String value, int color) {}

    private record Hit(
        int x,
        int y,
        int w,
        int h,
        String label,
        Runnable action
    ) {}

    private final SessionSummary summary;
    private Page page = Page.OVERVIEW;

    private SessionSummaryScreen(SessionSummary summary) {
        super(Component.literal("Tileman Session Summary"));
        this.summary = summary;
    }

    public static void open(SessionSummary summary) {
        Minecraft client = Minecraft.getInstance();
        client.schedule(() ->
            client.gui.setScreen(new SessionSummaryScreen(summary))
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // opened on disconnect the client sits at the main menu, so closing must go
    // back there; opened in a world the default close returns to the game
    @Override
    public void onClose() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            client.gui.setScreen(new TitleScreen());
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Hit hit : hits()) {
                if (contains(event.x(), event.y(), hit)) {
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        graphics.fillGradient(0, 0, width, height, 0xB0101010, 0xB0101010);
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        SurfaceKit.drawChassis(graphics, x, y, W, H);
        SurfaceKit.renderTitleTab(
            graphics,
            font,
            "Session Summary",
            x + W / 2,
            y
        );
        renderTabs(graphics, x, y, mouseX, mouseY);
        int panelX = x + 10;
        int panelY = y + PANEL_Y;
        SurfaceKit.drawPanel(graphics, panelX, panelY, W - 20, PANEL_H);
        renderRows(graphics, panelX, panelY);
        renderClose(graphics, x, y, mouseX, mouseY);
    }

    private List<Hit> hits() {
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        List<Hit> hits = new ArrayList<>();
        int ty = y + TABS_Y;
        int w = tabW();
        int[] xs = tabXs(x);
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            Page p = pages[i];
            hits.add(
                new Hit(xs[i], ty, w, TAB_H, p.label, () -> selectPage(p))
            );
        }
        String closeLabel = "Close";
        int cw = Math.max(48, font.width(closeLabel) + 16);
        int cx = x + (W - cw) / 2;
        int cy = y + H - 26;
        hits.add(new Hit(cx, cy, cw, 16, closeLabel, this::onClose));
        return hits;
    }

    private void selectPage(Page target) {
        if (target != page) {
            page = target;
            playNav();
        }
    }

    private int tabW() {
        return Math.max(font.width("Overview"), font.width("Skills")) + 16;
    }

    private int[] tabXs(int x) {
        int w = tabW();
        int gap = 8;
        int total = w * 2 + gap;
        int startX = x + (W - total) / 2;
        return new int[] { startX, startX + w + gap };
    }

    private void renderTabs(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int mouseX,
        int mouseY
    ) {
        int ty = y + TABS_Y;
        int w = tabW();
        int[] xs = tabXs(x);
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            Page p = pages[i];
            boolean selected = p == page;
            boolean hover =
                !selected && contains(mouseX, mouseY, xs[i], ty, w, TAB_H);
            if (selected) {
                drawPressedPlate(graphics, xs[i], ty, w, TAB_H);
            } else {
                SurfaceKit.drawPlate(graphics, xs[i], ty, w, TAB_H, hover);
            }
            graphics.text(
                font,
                Component.literal(p.label),
                xs[i] + (w - font.width(p.label)) / 2,
                ty + (TAB_H - font.lineHeight) / 2,
                SurfaceKit.WHITE
            );
        }
    }

    // selected tab reads pressed-in: bevel inverted against drawPlate
    private static void drawPressedPlate(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h
    ) {
        graphics.fill(x, y, x + w, y + h, SurfaceKit.FRAME_EDGE);
        graphics.fill(
            x + 1,
            y + 1,
            x + w - 1,
            y + h - 1,
            SurfaceKit.PLATE_FACE
        );
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, SurfaceKit.PLATE_DARK);
        graphics.fill(x + 1, y + 1, x + 2, y + h - 1, SurfaceKit.PLATE_DARK);
        graphics.fill(
            x + 1,
            y + h - 2,
            x + w - 1,
            y + h - 1,
            SurfaceKit.PLATE_LIGHT
        );
        graphics.fill(
            x + w - 2,
            y + 1,
            x + w - 1,
            y + h - 1,
            SurfaceKit.PLATE_LIGHT
        );
    }

    private void renderRows(
        GuiGraphicsExtractor graphics,
        int panelX,
        int panelY
    ) {
        List<Row> rows = rowsFor(page);
        int bandX = panelX + 4;
        int bandW = W - 28;
        int rowY = panelY + 6;
        for (Row row : rows) {
            drawRowBand(graphics, bandX, rowY, bandW);
            int textY = rowY + (ROW_H - font.lineHeight) / 2;
            graphics.text(
                font,
                Component.literal(row.label),
                bandX + 6,
                textY,
                NAME_BLUE
            );
            graphics.text(
                font,
                Component.literal(row.value),
                bandX + bandW - 6 - font.width(row.value),
                textY,
                row.color
            );
            rowY += ROW_H;
        }
    }

    // flush dark stat band like the profile banner: fill, bottom divider,
    // inset top/left highlight
    private static void drawRowBand(
        GuiGraphicsExtractor graphics,
        int x0,
        int rowY,
        int w
    ) {
        graphics.fill(x0, rowY, x0 + w, rowY + ROW_H - 1, ROW_FILL);
        graphics.fill(
            x0,
            rowY + ROW_H - 1,
            x0 + w,
            rowY + ROW_H,
            SurfaceKit.PANEL_DARKC
        );
        graphics.fill(
            x0 + 1,
            rowY + 1,
            x0 + w - 1,
            rowY + 2,
            SurfaceKit.PANEL_LIGHT
        );
        graphics.fill(
            x0 + 1,
            rowY + 1,
            x0 + 2,
            rowY + ROW_H - 1,
            SurfaceKit.PANEL_LIGHT
        );
    }

    private List<Row> rowsFor(Page page) {
        List<Row> rows = new ArrayList<>();
        if (page == Page.OVERVIEW) {
            rows.add(
                new Row(
                    "Time Played",
                    formatDuration(summary.durationMs()),
                    SurfaceKit.WHITE
                )
            );
            rows.add(
                new Row(
                    "Tiles Unlocked",
                    count(summary.tilesUnlocked()),
                    SurfaceKit.WHITE
                )
            );
            rows.add(
                new Row(
                    "Rules Broken",
                    count(summary.ruleBreaks()),
                    summary.ruleBreaks() > 0 ? RED : GREEN
                )
            );
            rows.add(
                new Row(
                    "Tokens Earned",
                    count(summary.tokensEarned()),
                    SurfaceKit.GOLD
                )
            );
            rows.add(
                new Row(
                    "Tokens Spent",
                    count(summary.tokensSpent()),
                    SurfaceKit.GOLD
                )
            );
            rows.add(
                new Row(
                    "Lucky Procs",
                    count(summary.luckyProcs()),
                    SurfaceKit.GOLD
                )
            );
            rows.add(
                new Row(
                    "Dungeon Completions",
                    count(summary.dungeonCompletions()),
                    SurfaceKit.WHITE
                )
            );
            rows.add(
                new Row(
                    "Slayer Kills",
                    count(summary.slayerKills()),
                    SurfaceKit.WHITE
                )
            );
        } else {
            for (String skill : SKILLS) {
                long xp = summary.skillXpGained().getOrDefault(skill, 0L);
                rows.add(new Row(skill, Fmt.xp(xp) + " XP", SurfaceKit.WHITE));
            }
        }
        return rows;
    }

    private void renderClose(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int mouseX,
        int mouseY
    ) {
        String label = "Close";
        int w = Math.max(48, font.width(label) + 16);
        int bx = x + (W - w) / 2;
        int by = y + H - 26;
        boolean hover = contains(mouseX, mouseY, bx, by, w, 16);
        SurfaceKit.drawPlate(graphics, bx, by, w, 16, hover);
        graphics.text(
            font,
            Component.literal(label),
            bx + (w - font.width(label)) / 2,
            by + (16 - font.lineHeight) / 2,
            SurfaceKit.WHITE
        );
    }

    private static boolean contains(
        double mx,
        double my,
        int x,
        int y,
        int w,
        int h
    ) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static boolean contains(double mx, double my, Hit hit) {
        return contains(mx, my, hit.x(), hit.y(), hit.w(), hit.h());
    }

    private static String formatDuration(long ms) {
        long totalSeconds = ms / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }

    private static String count(int value) {
        return String.format(java.util.Locale.US, "%,d", value);
    }

    private void playNav() {
        if (minecraft.player != null) {
            minecraft.player.playSound(
                SoundEvents.UI_BUTTON_CLICK.value(),
                1.0f,
                1.0f
            );
        }
    }
}
