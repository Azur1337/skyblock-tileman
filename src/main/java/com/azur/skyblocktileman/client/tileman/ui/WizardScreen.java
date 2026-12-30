package com.azur.skyblocktileman.client.tileman.ui;

import com.azur.skyblocktileman.SkyblockTileman;
import com.azur.skyblocktileman.client.tileman.KeybindCategory;
import com.azur.skyblocktileman.client.tileman.KeybindSync;
import com.azur.skyblocktileman.client.tileman.TilemanConfig;
import com.azur.skyblocktileman.client.tileman.TilemanState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

// Standalone first-run window explaining the challenge. A fully custom
// surface per UI-DESIGN section 11c: no container GUI, hand-drawn chassis
// and panels, manual hit-testing, same visual language as the profile banner.
public final class WizardScreen extends Screen {

    private static final int W = 260;
    private static final int H = 216;
    // panel inner width minus its padding; wrapping is measured against this
    private static final int TEXT_W = W - 40;
    // one pitch for every body line, blank or not, so gaps stay even
    private static final int LINE_H = 12;
    private static final int ICON_SIZE = 12;
    private static final int ICON_GUTTER = 16;

    // palette shared with the profile banner language (UI-DESIGN section 11c)
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int GOLD = 0xFFFFAA00;
    private static final int FRAME_EDGE = 0xFF2F2F2F;
    private static final int PLATE_FACE = 0xFFC6C6C6;
    private static final int PLATE_LIGHT = 0xFFFFFFFF;
    private static final int PLATE_DARK = 0xFF555555;
    private static final int HOVER = 0x33FFFFFF;
    private static final int PANEL_FILL = 0xFF2B2B2B;
    private static final int PANEL_EDGE = 0xFF171717;
    private static final int PANEL_LIGHT = 0xFF3D3D3D;
    private static final int PANEL_DARKC = 0xFF101010;
    // mirrors TilemanHealthHandler's bar palette so the mini bar reads as the real thing
    private static final int BAR_OUTLINE = 0xFFF5EBD2;
    private static final int BAR_BG = 0xFF282630;
    private static final int BAR_FILL_TOP = 0xFFEB5A55;
    private static final int BAR_FILL_BOTTOM = 0xFFAA2D2D;

    private enum Step {
        CHALLENGE("The Challenge"),
        PUNISHMENT("Stay On Tiles"),
        KEYS("Controls"),
        PROFILE("New Profile");

        final String title;

        Step(String title) {
            this.title = title;
        }
    }

    private record Line(String text, int color, Identifier icon) {
        private Line(String text, int color) {
            this(text, color, null);
        }
    }

    private record Hit(
        int x,
        int y,
        int w,
        int h,
        String label,
        Runnable action
    ) {}

    // nulled after firing so a double close cannot re-open the caller twice
    private Runnable returnTo;
    private Step step = Step.CHALLENGE;

    private WizardScreen(Runnable returnTo) {
        super(Component.literal("Tileman"));
        this.returnTo = returnTo;
    }

    // returnTo re-opens the caller on close, e.g. the Hub; null closes to the game
    public static void open(Runnable returnTo) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        client.schedule(() -> client.gui.setScreen(new WizardScreen(returnTo)));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        TilemanState.getInstance().markWizardSeen();
        if (returnTo != null) {
            Runnable target = returnTo;
            returnTo = null;
            target.run();
            return;
        }
        super.onClose();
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
        drawChassis(graphics, x, y, W, H);
        renderTitleTab(graphics, x + W / 2, y);
        int panelX = x + 10;
        int panelY = y + 16;
        int panelW = W - 20;
        int panelH = H - 48;
        drawPanel(graphics, panelX, panelY, panelW, panelH);
        if (step == Step.KEYS) {
            renderKeyRows(graphics, panelX, panelY, panelW);
        } else if (step == Step.PUNISHMENT) {
            drawMiniCollapseBar(graphics, panelX + 10, panelY + 8);
            graphics.text(
                font,
                Component.literal("this is your collapse bar"),
                panelX + 90,
                panelY + 7,
                GRAY
            );
            renderLines(graphics, panelX + 10, panelY + 24, contentFor(step));
        } else {
            renderLines(graphics, panelX + 10, panelY + 10, contentFor(step));
        }
        renderButtons(graphics, mouseX, mouseY);
    }

    // every clickable region of the current step, computed from the window
    // position so render and clicks agree without stored state
    private List<Hit> hits() {
        int x = (width - W) / 2;
        int y = (height - H) / 2;
        int by = y + H - 26;
        List<Hit> hits = new ArrayList<>();
        if (step != Step.CHALLENGE) {
            hits.add(navHit(x + 12, by, "Back", this::goBack, false));
        }
        if (step.ordinal() == Step.values().length - 1) {
            hits.add(navHit(x + W - 12, by, "Done", this::onClose, true));
        } else {
            hits.add(navHit(x + W - 12, by, "Next", this::goNext, true));
        }
        return hits;
    }

    // right-aligned when rightAligned, so nav buttons hug the window edges
    private Hit navHit(
        int edgeX,
        int y,
        String label,
        Runnable action,
        boolean rightAligned
    ) {
        int w = Math.max(48, font.width(label) + 16);
        int x = rightAligned ? edgeX - w : edgeX;
        return new Hit(x, y, w, 16, label, action);
    }

    private static boolean contains(double mx, double my, Hit hit) {
        return (
            mx >= hit.x() &&
            mx < hit.x() + hit.w() &&
            my >= hit.y() &&
            my < hit.y() + hit.h()
        );
    }

    private void goBack() {
        Step[] steps = Step.values();
        if (step.ordinal() > 0) {
            step = steps[step.ordinal() - 1];
            playNav();
        }
    }

    private void goNext() {
        Step[] steps = Step.values();
        if (step.ordinal() < steps.length - 1) {
            step = steps[step.ordinal() + 1];
            playNav();
        }
    }

    private List<Line> contentFor(Step s) {
        List<Line> lines = new ArrayList<>();
        switch (s) {
            case CHALLENGE -> {
                lines.add(
                    new Line(
                        "You may only stand on tiles/blocks you have unlocked.",
                        WHITE,
                        hudId("unlocked")
                    )
                );
                lines.add(new Line("", GRAY));
                lines.add(
                    new Line(
                        "Unlocking a tile costs tokens.",
                        GRAY,
                        hudId("tokens")
                    )
                );
                lines.add(
                    new Line(
                        "Tokens are earned from Skill XP in Combat, Mining, Foraging, Farming and Fishing.",
                        GRAY,
                        hudId("total_xp")
                    )
                );
                lines.add(new Line("", GRAY));
                lines.add(
                    new Line(
                        "Standing on a locked tile is a rule break.",
                        GRAY,
                        hudId("rule_broken")
                    )
                );
                lines.add(
                    new Line("Progress is saved per Skyblock profile.", GRAY)
                );
            }
            case PUNISHMENT -> {
                lines.add(
                    new Line(
                        "The collapse bar drains while you stand on a locked tile.",
                        GRAY
                    )
                );
                lines.add(
                    new Line("Thunder and effects warn you as it drops.", GRAY)
                );
                lines.add(
                    new Line(
                        "At zero it collapses and warps you to the hub.",
                        GOLD
                    )
                );
                lines.add(new Line("", GRAY));
                lines.add(
                    new Line("Stand on an unlocked tile to refill it.", GRAY)
                );
                lines.add(
                    new Line(
                        "Dungeons are exempt, slayer lobbies are not.",
                        GRAY
                    )
                );
            }
            case PROFILE -> {
                lines.add(
                    new Line(
                        "To play Tileman, create a NEW Skyblock profile.",
                        GOLD
                    )
                );
                lines.add(new Line("", GRAY));
                lines.add(
                    new Line(
                        "Tileman only runs on profiles created after the mod was installed.",
                        GRAY
                    )
                );
                lines.add(
                    new Line(
                        "Older profiles decline automatically, with no retroactive rewards.",
                        GRAY
                    )
                );
                lines.add(new Line("", GRAY));
                lines.add(
                    new Line(
                        "A new profile is asked once, right after you created it.",
                        GRAY
                    )
                );
                lines.add(
                    new Line(
                        "Use /profiles to create and switch profiles.",
                        GRAY
                    )
                );
            }
            case KEYS -> {
            }
        }
        return lines;
    }

    // three binding rows: name, description and the live key as a badge
    private void renderKeyRows(
        GuiGraphicsExtractor graphics,
        int panelX,
        int panelY,
        int panelW
    ) {
        KeybindCategory keybinds = TilemanConfig.getInstance().getKeybinds();
        String[][] rows = {
            {
                "Unlock Mode",
                "Hold to preview and place tile unlocks.",
                KeybindSync.keyLabel(keybinds.unlock),
            },
            {
                "Open Hub",
                "Opens the Tileman hub menu.",
                KeybindSync.keyLabel(keybinds.hub),
            },
            {
                "Move HUD",
                "Drag the stats HUD into place.",
                KeybindSync.keyLabel(keybinds.moveHud),
            },
        };
        int y = panelY + 12;
        for (String[] row : rows) {
            graphics.text(
                font,
                Component.literal(row[0]),
                panelX + 10,
                y,
                WHITE
            );
            graphics.text(
                font,
                Component.literal(row[1]),
                panelX + 10,
                y + LINE_H,
                GRAY
            );
            String key = row[2];
            int bw = font.width(key) + 10;
            int bx = panelX + panelW - 10 - bw;
            drawPlate(graphics, bx, y - 1, bw, 12, false);
            graphics.text(
                font,
                Component.literal(key),
                bx + (bw - font.width(key)) / 2,
                y + 1,
                WHITE
            );
            y += 2 * LINE_H + 2;
        }
        // wrapped like body text so long hints break instead of running off
        // the panel; greedy wrap lands the break after "vanilla" here
        String hint =
            "Rebind them in /tileman settings or in vanilla Controls.";
        int hy = y + 4;
        for (String line : wrap(hint, TEXT_W)) {
            graphics.text(font, Component.literal(line), panelX + 10, hy, GRAY);
            hy += LINE_H;
        }
    }

    private void renderLines(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        List<Line> lines
    ) {
        int ly = y;
        for (Line line : lines) {
            if (line.text().isEmpty()) {
                ly += LINE_H;
                continue;
            }
            boolean hasIcon = line.icon() != null;
            int textX = hasIcon ? x + ICON_GUTTER : x;
            if (hasIcon) {
                blitIcon(graphics, line.icon(), x, ly, ICON_SIZE);
            }
            for (String wrapped : wrap(
                line.text(),
                hasIcon ? TEXT_W - ICON_GUTTER : TEXT_W
            )) {
                graphics.text(
                    font,
                    Component.literal(wrapped),
                    textX,
                    ly,
                    line.color()
                );
                ly += LINE_H;
            }
        }
    }

    // miniature of the in-game bar, drawn partly drained so the shape reads
    // as a meter mid-run rather than a full or empty one
    private void drawMiniCollapseBar(
        GuiGraphicsExtractor graphics,
        int x,
        int y
    ) {
        graphics.fill(x - 2, y - 2, x + 74, y + 8, BAR_OUTLINE);
        graphics.fill(x, y, x + 72, y + 6, BAR_BG);
        int w = 50;
        graphics.fill(x, y, x + w, y + 4, BAR_FILL_TOP);
        graphics.fill(x, y + 4, x + w, y + 6, BAR_FILL_BOTTOM);
    }

    private static Identifier hudId(String name) {
        return SkyblockTileman.id("textures/hud/" + name + ".png");
    }

    // HUD textures are authored large; blitting downscales them like the banner does
    private void blitIcon(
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

    // greedy word wrap measured in pixels, so a sentence of short letters
    // keeps its last words on the line instead of breaking at a char count
    private List<String> wrap(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (current.length() > 0) {
                current.append(' ');
            }
            current.append(word);
            if (font.width(current.toString()) > maxWidth) {
                int cut = current.length() - word.length() - 1;
                if (cut > 0) {
                    lines.add(current.substring(0, cut));
                    current.setLength(0);
                    current.append(word);
                }
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    private void renderButtons(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY
    ) {
        for (Hit hit : hits()) {
            boolean hover = contains(mouseX, mouseY, hit);
            drawPlate(graphics, hit.x(), hit.y(), hit.w(), hit.h(), hover);
            // the 5-arg text overload enables the engine shadow itself; adding
            // a manual second pass here doubled the dark fringe around glyphs
            graphics.text(
                font,
                Component.literal(hit.label()),
                hit.x() + (hit.w() - font.width(hit.label())) / 2,
                hit.y() + (hit.h() - font.lineHeight) / 2,
                WHITE
            );
        }
        String counter =
            "(" + (step.ordinal() + 1) + "/" + Step.values().length + ")";
        graphics.text(
            font,
            Component.literal(counter),
            (width - font.width(counter)) / 2,
            (height - H) / 2 + H - 22,
            WHITE
        );
    }

    // raised tab above the chassis top edge, text is the step title
    private void renderTitleTab(
        GuiGraphicsExtractor graphics,
        int cx,
        int topPos
    ) {
        String title = step.title.toUpperCase(Locale.ROOT);
        int w = font.width(title) + 16;
        int x = cx - w / 2;
        int y = topPos - 7;
        graphics.fill(x, y, x + w, y + 14, PANEL_FILL);
        graphics.fill(x, y, x + w, y + 1, PANEL_LIGHT);
        graphics.fill(x, y + 13, x + w, y + 14, PANEL_DARKC);
        graphics.fill(x, y, x + 1, y + 14, PANEL_LIGHT);
        graphics.fill(x + w - 1, y, x + w, y + 14, PANEL_DARKC);
        graphics.text(font, Component.literal(title), x + 8, y + 3, WHITE);
    }

    // light beveled chassis with chamfered corners so the window reads rounded
    private void drawChassis(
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
    private void drawPanel(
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
    private void drawPlate(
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

    // rect whose four corners step in by one pixel per row, a cheap chamfer
    private static void fillRounded(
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
