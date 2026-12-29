package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.SkyblockTileman;
import com.azur.skyblocktileman.client.tileman.SkillXpParser;
import com.azur.skyblocktileman.client.tileman.TilemanIslandHandler;
import com.azur.skyblocktileman.client.tileman.TilemanLoginHandler;
import com.azur.skyblocktileman.client.tileman.TilemanState;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonData;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonFloor;
import com.azur.skyblocktileman.client.tileman.milestone.MilestoneData;
import com.azur.skyblocktileman.client.tileman.slayer.SlayerData;
import com.azur.skyblocktileman.client.tileman.ui.Fmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.component.ResolvableProfile;

// Right-side profile banner drawn inside the vanilla inventory screen, in the
// column the inventory shifts into when the banner is open (recipe-book style).
// The inventory stays fully interactive underneath; the banner carries the
// identity panel, page tabs and the lifetime stat sheet.
public final class ProfileBanner {

    public enum Page {
        PROFILE("Profile"),
        SKILLS("Skills"),
        COMBAT("Combat"),
        AWARDS("Awards");

        final String label;

        Page(String label) {
            this.label = label;
        }
    }

    public static final int W = ProfileLayout.FRAME_W;

    private static final int GAP = 2;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;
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
    private static final int ROW_FILL = 0xFF242424;
    private static final int NAME_BLUE = 0xFF9BC5EC;
    // StatRow.frac sentinel: rows without a progress bar
    private static final double NO_BAR = -1;

    private static final int IDENTITY_Y = 22;
    private static final int BUTTONS_Y = 76;
    private static final int SHEET_Y = 98;
    private static final int ROW_H = 20;
    private static final int TRACK_W = 4;

    private static boolean open;
    private static Page page = Page.PROFILE;
    private static float skillScroll;
    private static float statScroll;
    private static boolean skillDragging;
    private static boolean pendingOpen;

    private ProfileBanner() {}

    public static boolean isOpen() {
        return open;
    }

    public static void setOpen(boolean value) {
        open = value;
    }

    // opens the vanilla inventory with the banner unfolded
    public static void openWithInventory() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        open = true;
        pendingOpen = true;
        skillScroll = 0;
        statScroll = 0;
        skillDragging = false;
        client.schedule(() ->
            client.gui.setScreen(new InventoryScreen(client.player))
        );
    }

    // a plain inventory open must not unfold the banner; only
    // openWithInventory arms it for the next screen
    public static void onInventoryOpened() {
        skillDragging = false;
        if (!pendingOpen) {
            open = false;
        }
        pendingOpen = false;
    }

    // true when the click hit a banner control
    public static boolean handleClick(
        double mx,
        double my,
        int leftPos,
        int topPos,
        int imageWidth
    ) {
        int x = leftPos + imageWidth + GAP;
        int y = topPos;
        if (!open) {
            return false;
        }
        int by = y + BUTTONS_Y;
        if (
            my >= by &&
            my < by + ProfileLayout.BTN &&
            Boolean.TRUE.equals(TilemanState.getInstance().getTilemanMode())
        ) {
            Page[] pages = Page.values();
            int[] xs = tabXs(x);
            for (int i = 0; i < pages.length; i++) {
                if (
                    hit(mx, my, xs[i], by, ProfileLayout.BTN, ProfileLayout.BTN)
                ) {
                    if (pages[i] != page) {
                        page = pages[i];
                        skillScroll = 0;
                        statScroll = 0;
                        skillDragging = false;
                        playNav();
                    }
                    return true;
                }
            }
        }
        return false;
    }

    // true when the scroll wheel moved the skill list inside the column
    public static boolean handleScroll(
        double mouseX,
        double mouseY,
        double scrollY,
        int leftPos,
        int topPos,
        int imageWidth,
        int imageHeight
    ) {
        SheetBox box = sheetBox(leftPos, topPos, imageWidth, imageHeight);
        if (!open || !overSheet(mouseX, mouseY, box)) {
            return false;
        }
        if (rowCountFor(page) <= (box.h() - 4) / ROW_H) {
            return false;
        }
        float step = (float) Math.signum(scrollY);
        if (page == Page.SKILLS) {
            skillScroll -= step;
        } else {
            statScroll -= step;
        }
        clampScroll(box);
        return true;
    }

    // press on the scrollbar thumb starts a drag so the thumb follows the mouse
    public static boolean handleMouseDown(
        double mouseX,
        double mouseY,
        int leftPos,
        int topPos,
        int imageWidth,
        int imageHeight
    ) {
        SheetBox box = sheetBox(leftPos, topPos, imageWidth, imageHeight);
        if (
            !open ||
            rowCountFor(page) <= (box.h() - 4) / ROW_H ||
            !overSheet(mouseX, mouseY, box)
        ) {
            return false;
        }
        int trackX = box.x() + W - 13;
        if (mouseX < trackX - 2 || mouseX > trackX + TRACK_W + 2) {
            return false;
        }
        skillDragging = true;
        applyDrag(mouseY, box);
        return true;
    }

    public static boolean handleMouseDragged(
        double mouseX,
        double mouseY,
        int leftPos,
        int topPos,
        int imageWidth,
        int imageHeight
    ) {
        if (!open || !skillDragging) {
            return false;
        }
        applyDrag(mouseY, sheetBox(leftPos, topPos, imageWidth, imageHeight));
        return true;
    }

    public static boolean handleMouseReleased(double mouseX, double mouseY) {
        if (!open || !skillDragging) {
            return false;
        }
        skillDragging = false;
        return true;
    }

    private record SheetBox(int x, int y, int h) {}

    private static SheetBox sheetBox(
        int leftPos,
        int topPos,
        int imageWidth,
        int imageHeight
    ) {
        return new SheetBox(
            leftPos + imageWidth + GAP,
            topPos + SHEET_Y,
            imageHeight - SHEET_Y - 4
        );
    }

    private static boolean overSheet(
        double mouseX,
        double mouseY,
        SheetBox box
    ) {
        return (
            mouseX >= box.x() &&
            mouseX < box.x() + W &&
            mouseY >= box.y() &&
            mouseY < box.y() + box.h()
        );
    }

    // map cursor position onto scroll progress so the thumb tracks the mouse
    private static void applyDrag(double mouseY, SheetBox box) {
        int total = rowCountFor(page);
        int visible = (box.h() - 4) / ROW_H;
        float maxScroll = Math.max(0, total - visible);
        if (maxScroll <= 0) {
            return;
        }
        int trackH = box.h() - 4;
        int thumbH = thumbHeight(trackH, total, visible);
        double frac =
            (mouseY - (box.y() + 2) - thumbH / 2.0) / (trackH - thumbH);
        float value = (float) (Math.max(0, Math.min(1, frac)) * maxScroll);
        if (page == Page.SKILLS) {
            skillScroll = value;
        } else {
            statScroll = value;
        }
    }

    private static void clampScroll(SheetBox box) {
        float maxScroll = Math.max(
            0,
            rowCountFor(page) - (box.h() - 4) / ROW_H
        );
        if (page == Page.SKILLS) {
            skillScroll = Math.max(0, Math.min(maxScroll, skillScroll));
        } else {
            statScroll = Math.max(0, Math.min(maxScroll, statScroll));
        }
    }

    // rows behind the current page's sheet list
    private static int rowCountFor(Page page) {
        return switch (page) {
            case SKILLS -> TilemanState.getInstance().getProfileSkills().size();
            case PROFILE -> 4;
            default -> statRowsFor(page).size();
        };
    }

    public static void render(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        int leftPos,
        int topPos,
        int imageWidth,
        int imageHeight
    ) {
        int x = leftPos + imageWidth + GAP;
        if (!open) {
            return;
        }
        int h = imageHeight;
        drawChassis(graphics, x, topPos, W, h);
        renderTitleTab(graphics, x + W / 2, topPos);
        renderIdentityPanel(graphics, x, topPos + IDENTITY_Y);
        int lowerY = topPos + BUTTONS_Y;
        int lowerH = h - BUTTONS_Y - 4;
        if (!TilemanIslandHandler.isInSkyblock()) {
            renderOffSkyblockNotice(graphics, x, lowerY, lowerH);
        } else if (
            Boolean.TRUE.equals(TilemanState.getInstance().getTilemanMode())
        ) {
            renderButtons(graphics, x, topPos + BUTTONS_Y, mouseX, mouseY);
            if (page == Page.SKILLS) {
                renderSkillRows(
                    graphics,
                    x,
                    topPos + SHEET_Y,
                    h - SHEET_Y - 4,
                    mouseX,
                    mouseY
                );
            } else if (page == Page.PROFILE) {
                renderProfileRows(
                    graphics,
                    x,
                    topPos + SHEET_Y,
                    h - SHEET_Y - 4,
                    mouseX,
                    mouseY
                );
            } else {
                renderStatRows(
                    graphics,
                    x,
                    topPos + SHEET_Y,
                    h - SHEET_Y - 4,
                    mouseX,
                    mouseY
                );
            }
        } else {
            renderEmptyState(graphics, x, lowerY, lowerH);
        }
    }

    // lobby and other non-Skyblock servers must not leak per-profile progress
    private static void renderOffSkyblockNotice(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h
    ) {
        drawPanel(graphics, x + 8, y, W - 16, h);
        Font font = Minecraft.getInstance().font;
        int cx = x + W / 2;
        String[] lines = {
            "Not on Skyblock right now.",
            "Profile data is only",
            "available in Skyblock.",
        };
        int ly = y + (h - lines.length * 9) / 2;
        for (String line : lines) {
            graphics.text(
                font,
                Component.literal(line),
                cx - font.width(line) / 2,
                ly,
                GRAY
            );
            ly += 9;
        }
    }

    // illustrated stand-in for zeroed stats: a locked profile instead of
    // arbitrary numbers, since nothing can be tracked before joining
    private static void renderEmptyState(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h
    ) {
        int x0 = x + 8;
        int w = W - 16;
        drawPanel(graphics, x0, y, w, h);

        Font font = Minecraft.getInstance().font;
        int cx = x + W / 2;
        blitIcon(graphics, hudId("unlocked"), cx - 12, y + 8, 24);

        TilemanState state = TilemanState.getInstance();
        long createdAt = state.getProfileCreatedAtMs();
        boolean eligible = TilemanLoginHandler.canOptInAt(
            createdAt,
            state.getFirstInstallMs()
        );

        String lineA;
        String lineB = "";
        String hint = "";
        if (createdAt <= 0) {
            lineA = "This is not a Tileman profile.";
            lineB = "The profile is too old to opt in.";
        } else if (createdAt < state.getFirstInstallMs()) {
            lineA = "This profile predates Tileman.";
        } else if (!eligible) {
            lineA = "The opt-in window has closed.";
        } else {
            lineA = "This profile never joined";
            lineB = "the Tileman challenge yet.";
            hint = "/tileman optin on";
        }
        graphics.text(
            font,
            Component.literal(lineA),
            cx - font.width(lineA) / 2,
            y + 38,
            GRAY
        );
        if (!lineB.isEmpty()) {
            graphics.text(
                font,
                Component.literal(lineB),
                cx - font.width(lineB) / 2,
                y + 46,
                GRAY
            );
        }
        if (eligible) {
            String age = formatAge(createdAt);
            graphics.text(
                font,
                Component.literal(age),
                cx - font.width(age) / 2,
                y + 56,
                WHITE
            );
        }
        if (!hint.isEmpty()) {
            graphics.text(
                font,
                Component.literal(hint),
                cx - font.width(hint) / 2,
                y + 68,
                GOLD
            );
        }
    }

    private static String formatAge(long createdAtMs) {
        long mins = Math.max(
            0,
            (System.currentTimeMillis() - createdAtMs) / 60000
        );
        long days = mins / 1440;
        long hours = (mins % 1440) / 60;
        if (days > 0) {
            return "Profile age: " + days + "d " + hours + "h";
        }
        if (hours > 0) {
            return "Profile age: " + hours + "h " + (mins % 60) + "m";
        }
        return "Profile age: " + mins + "m";
    }

    // one row per tracked skill: name, level, and a progress bar toward the
    // next level; scrolls when the list outgrows the sheet
    private static void renderSkillRows(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h,
        int mouseX,
        int mouseY
    ) {
        TilemanState state = TilemanState.getInstance();
        List<String> skills = state.getProfileSkills();
        Font font = Minecraft.getInstance().font;
        int x0 = x + 10;
        int w = W - 24;
        int barW = 44;
        skillScroll = renderSheet(
            graphics,
            x,
            y,
            h,
            skillScroll,
            skills.size(),
            mouseX,
            mouseY,
            (i, rowY, textY, hover) -> {
                String skill = skills.get(i);
                graphics.text(
                    font,
                    Component.literal(skill),
                    x0 + 4,
                    textY,
                    NAME_BLUE
                );
                long xp = state.getSkillXp(skill);
                int lvl = SkillXpParser.getLevelForXp(xp);
                double frac = 1;
                if (lvl < SkillXpParser.maxLevel(skill)) {
                    long base = SkillXpParser.cumulativeXpAt(lvl);
                    long next = SkillXpParser.cumulativeXpAt(lvl + 1);
                    frac =
                        next > base ? (double) (xp - base) / (next - base) : 1;
                }
                graphics.text(
                    font,
                    Component.literal("Lv " + lvl),
                    x0 + 52,
                    textY,
                    GRAY
                );
                int bx = x0 + w - 4 - barW;
                graphics.fill(bx, rowY + 2, bx + barW, rowY + 7, PANEL_DARKC);
                int fillW = (int) Math.round(frac * barW);
                if (fillW > 0) {
                    graphics.fill(bx, rowY + 2, bx + fillW, rowY + 7, GOLD);
                }
                // XP readout under the bar, reduced so it stays subordinate
                long base = SkillXpParser.cumulativeXpAt(lvl);
                String xpText =
                    lvl < SkillXpParser.maxLevel(skill)
                        ? Fmt.compact(Math.max(0, xp - base)) +
                          "/" +
                          Fmt.compact(
                              SkillXpParser.cumulativeXpAt(lvl + 1) - base
                          )
                        : Fmt.compact(xp);
                drawSmallText(graphics, xpText, x0 + w - 4, rowY + 8, WHITE);
            }
        );
    }

    // counters render at three quarters scale so they stay subordinate to
    // their bars; positioned by right edge like normal text
    private static void drawSmallText(
        GuiGraphicsExtractor graphics,
        String text,
        int rightX,
        int y,
        int color
    ) {
        Font font = Minecraft.getInstance().font;
        float scale = 0.75f;
        graphics.pose().pushMatrix();
        graphics.pose().translate(rightX - font.width(text) * scale, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, Component.literal(text), 0, 0, color);
        graphics.pose().popMatrix();
    }

    // scrollbar: thumb height and position show scroll progress directly
    private static int thumbHeight(int trackH, int total, int visible) {
        return Math.max(6, (trackH * visible) / total);
    }

    private static void drawScrollbar(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h,
        float scroll,
        int total,
        int visible
    ) {
        if (total <= visible) {
            return;
        }
        int trackX = x + W - 13;
        int trackH = h - 4;
        graphics.fill(
            trackX,
            y + 2,
            trackX + TRACK_W,
            y + 2 + trackH,
            PANEL_DARKC
        );
        int thumbH = thumbHeight(trackH, total, visible);
        float maxScroll = Math.max(1, total - visible);
        int thumbY =
            y + 2 + Math.round((trackH - thumbH) * (scroll / maxScroll));
        graphics.fill(
            trackX,
            thumbY,
            trackX + TRACK_W,
            thumbY + thumbH,
            PLATE_FACE
        );
    }

    // flush dark band with a one-pixel divider and an inset top/left highlight
    private static void drawRowBand(
        GuiGraphicsExtractor graphics,
        int x0,
        int rowY,
        int w,
        boolean hover
    ) {
        graphics.fill(x0, rowY, x0 + w, rowY + ROW_H - 1, ROW_FILL);
        graphics.fill(x0, rowY + ROW_H - 1, x0 + w, rowY + ROW_H, PANEL_DARKC);
        if (hover) {
            graphics.fill(
                x0 + 2,
                rowY + 2,
                x0 + w - 1,
                rowY + ROW_H - 1,
                HOVER
            );
        }
        graphics.fill(x0 + 1, rowY + 1, x0 + w - 1, rowY + 2, PANEL_LIGHT);
        graphics.fill(x0 + 1, rowY + 1, x0 + 2, rowY + ROW_H - 1, PANEL_LIGHT);
    }

    // one row of a sheet list; band and centering math are shared, the
    // painter draws the row content
    @FunctionalInterface
    private interface RowPainter {
        void paint(int index, int rowY, int textY, boolean hover);
    }

    // scissored sheet loop shared by every page list: clamps the scroll,
    // paints flush bands with hover, and returns the clamped scroll value
    private static float renderSheet(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h,
        float scroll,
        int total,
        int mouseX,
        int mouseY,
        RowPainter painter
    ) {
        graphics.fill(x + 8, y, x + W - 8, y + h, PANEL_FILL);
        Font font = Minecraft.getInstance().font;
        int visible = (h - 4) / ROW_H;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - visible)));
        int x0 = x + 10;
        int w = W - 24;
        graphics.enableScissor(x0 - 2, y + 2, x0 + w + 2, y + h - 2);
        int shiftPx = Math.round(scroll * ROW_H);
        int first = Math.max(0, (int) Math.floor(scroll) - 1);
        int last = Math.min(total, first + visible + 2);
        for (int i = first; i < last; i++) {
            int rowY = y + 2 + i * ROW_H - shiftPx;
            boolean hover =
                mouseX >= x0 &&
                mouseX < x0 + w &&
                mouseY >= rowY &&
                mouseY < rowY + ROW_H - 1;
            drawRowBand(graphics, x0, rowY, w, hover);
            painter.paint(i, rowY, rowY + (ROW_H - font.lineHeight) / 2, hover);
        }
        graphics.disableScissor();
        drawScrollbar(graphics, x, y, h, scroll, total, visible);
        return scroll;
    }

    // PROFILE page: one flush row per stat with its icon, like the skills list
    private static void renderProfileRows(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h,
        int mouseX,
        int mouseY
    ) {
        TilemanState state = TilemanState.getInstance();
        String island = state.getActiveIsland();
        String[] labels = {
            "Island",
            "Unlocked tiles",
            "Tokens",
            "Rule breaks",
        };
        Identifier[] icons = {
            islandIconId(island),
            hudId("unlocked"),
            hudId("tokens"),
            hudId("rule_broken"),
        };
        String[] values = {
            island == null || island.isEmpty()
                ? "Unknown"
                : truncate(island, W - 70),
            count(state.getTotalUnlockedBlocks()),
            count(state.getTokens()),
            count(state.getRuleBreaks()),
        };
        int[] colors = { NAME_BLUE, WHITE, GOLD, RED };
        Font font = Minecraft.getInstance().font;
        int x0 = x + 10;
        int w = W - 24;
        statScroll = renderSheet(
            graphics,
            x,
            y,
            h,
            statScroll,
            labels.length,
            mouseX,
            mouseY,
            (i, rowY, textY, hover) -> {
                blitIcon(graphics, icons[i], x0 + 3, rowY + 2);
                graphics.text(
                    font,
                    Component.literal(labels[i]),
                    x0 + 22,
                    textY,
                    NAME_BLUE
                );
                int valueX = x0 + w - 6 - font.width(values[i]);
                graphics.text(
                    font,
                    Component.literal(values[i]),
                    valueX,
                    textY,
                    colors[i]
                );
            }
        );
    }

    // island heads extracted from Hypixel's warp menu via the devtools mod;
    // matched on the island string the profile row shows, unknown falls back
    // to grass. "dynamic" is what Hypixel reports for the private island.
    private static Identifier islandIconId(String island) {
        String key = island == null ? "" : island.toLowerCase(Locale.ROOT);
        String name;
        if (key.contains("dynamic") || key.contains("private")) {
            name = "private_island";
        } else if (key.contains("dungeon")) {
            name = "dungeon_hub";
        } else if (key.contains("garden")) {
            name = "garden";
        } else if (key.contains("crimson")) {
            name = "crimson_isle";
        } else if (key.contains("spider")) {
            name = "spiders_den";
        } else if (key.contains("galatea") || key.contains("moonglade")) {
            name = "galatea";
        } else if (key.contains("golemforge")) {
            name = "golemforge";
        } else if (key.contains("dwarven")) {
            name = "dwarven_mines";
        } else if (key.contains("crystal")) {
            name = "crystal_hollows";
        } else if (key.contains("rift")) {
            name = "rift";
        } else if (key.contains("end")) {
            name = "end";
        } else if (key.contains("hub")) {
            name = "hub";
        } else {
            return vanillaId("textures/block/grass_block_top.png");
        }
        return SkyblockTileman.id(
            "textures/gui/profile/island_" + name + ".png"
        );
    }

    private static boolean hit(
        double mx,
        double my,
        int x,
        int y,
        int w,
        int h
    ) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // four etched plates in two pairs, centered on the chassis
    private static int[] tabXs(int x) {
        return new int[] {
            x + W / 2 - 48,
            x + W / 2 - 28,
            x + W / 2 + 10,
            x + W / 2 + 30,
        };
    }

    // raised tab above the chassis top edge, text is the current page label
    private static void renderTitleTab(
        GuiGraphicsExtractor graphics,
        int cx,
        int topPos
    ) {
        String title = page.label.toUpperCase(Locale.ROOT);
        Font font = Minecraft.getInstance().font;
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

    // light beveled chassis filling the whole column so nothing shows through;
    // corners are chamfered two pixels so the window reads rounded
    private static void drawChassis(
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
    private static void drawPanel(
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

    // dark identity panel: portrait plaque and name
    private static void renderIdentityPanel(
        GuiGraphicsExtractor graphics,
        int x,
        int py0
    ) {
        int px0 = x + (W - ProfileLayout.PANEL_W) / 2;
        drawPanel(
            graphics,
            px0,
            py0,
            ProfileLayout.PANEL_W,
            ProfileLayout.PANEL_H
        );
        PlayerFaceExtractor.extractRenderState(
            graphics,
            ResolvableProfile.createResolved(
                Minecraft.getInstance().getGameProfile()
            ),
            px0 + 5,
            py0 + 5,
            40
        );

        int nameX = px0 + 48;
        int maxW = px0 + ProfileLayout.PANEL_W - 26 - nameX;
        Font font = Minecraft.getInstance().font;
        graphics.text(
            font,
            Component.literal(
                truncate(Minecraft.getInstance().getGameProfile().name(), maxW)
            ),
            nameX,
            py0 + 16,
            WHITE
        );
    }

    private static void blitIcon(
        GuiGraphicsExtractor graphics,
        Identifier icon,
        int x,
        int y
    ) {
        blitIcon(graphics, icon, x, y, 16);
    }

    private static void blitIcon(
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

    // tab glyphs reuse existing art: the xp orb from the HUD plus vanilla item
    // sprites; the profile tab shows the player's own face instead
    private static Identifier tabIcon(Page page) {
        return switch (page) {
            case PROFILE -> null;
            case SKILLS -> hudId("total_xp");
            case COMBAT -> vanillaId("textures/item/stone_sword.png");
            case AWARDS -> vanillaId("textures/item/nether_star.png");
        };
    }

    private static Identifier vanillaId(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    private static Identifier hudId(String name) {
        return SkyblockTileman.id("textures/hud/" + name + ".png");
    }

    // etched button plates in two pairs, inverted when selected, lit on hover
    private static void renderButtons(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int mouseX,
        int mouseY
    ) {
        Page[] pages = Page.values();
        int[] xs = tabXs(x);
        for (int i = 0; i < pages.length; i++) {
            int bx = xs[i];
            boolean selected = pages[i] == page;
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                selected ? ProfileLayout.BTN_SELECTED : ProfileLayout.BTN_PLATE,
                bx,
                y,
                0,
                0,
                ProfileLayout.BTN,
                ProfileLayout.BTN,
                ProfileLayout.BTN,
                ProfileLayout.BTN
            );
            Identifier icon = tabIcon(pages[i]);
            int inset = (ProfileLayout.BTN - ProfileLayout.ICON) / 2;
            if (icon == null) {
                PlayerFaceExtractor.extractRenderState(
                    graphics,
                    ResolvableProfile.createResolved(
                        Minecraft.getInstance().getGameProfile()
                    ),
                    bx + inset,
                    y + inset,
                    ProfileLayout.ICON
                );
            } else {
                graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    icon,
                    bx + inset,
                    y + inset,
                    0,
                    0,
                    ProfileLayout.ICON,
                    ProfileLayout.ICON,
                    ProfileLayout.ICON,
                    ProfileLayout.ICON
                );
            }
            if (
                mouseX >= bx &&
                mouseX < bx + ProfileLayout.BTN &&
                mouseY >= y &&
                mouseY < y + ProfileLayout.BTN
            ) {
                graphics.fill(
                    bx + 1,
                    y + 1,
                    bx + ProfileLayout.BTN - 1,
                    y + ProfileLayout.BTN - 1,
                    HOVER
                );
            }
        }
    }

    // row-based stats for pages without a dedicated renderer: label, value
    // and an optional segmented progress bar
    private record StatRow(
        String label,
        String value,
        int color,
        double frac,
        int segments
    ) {}

    private static List<StatRow> statRowsFor(Page page) {
        TilemanState state = TilemanState.getInstance();
        return switch (page) {
            case COMBAT -> combatRows(state);
            case AWARDS -> awardRows(state);
            case PROFILE, SKILLS -> List.of();
        };
    }

    private static List<StatRow> combatRows(TilemanState state) {
        List<StatRow> rows = new ArrayList<>();
        DungeonData dungeons = state.getDungeonData();
        int normalTotal = DungeonFloor.getNormalFloors().length;
        int normalUnlocked = dungeons.getUnlockedNormalFloorCount();
        rows.add(
            new StatRow(
                "Normal floors",
                floors(normalUnlocked, normalTotal),
                WHITE,
                normalTotal > 0 ? (double) normalUnlocked / normalTotal : 0,
                normalTotal
            )
        );
        int masterTotal = DungeonFloor.getMasterModeFloors().length;
        int masterUnlocked = dungeons.getUnlockedMasterModeFloorCount();
        rows.add(
            new StatRow(
                "Master floors",
                floors(masterUnlocked, masterTotal),
                WHITE,
                masterTotal > 0 ? (double) masterUnlocked / masterTotal : 0,
                masterTotal
            )
        );
        rows.add(
            new StatRow(
                "Dungeon completions",
                count(dungeons.getTotalCompletions()),
                WHITE,
                NO_BAR,
                0
            )
        );
        SlayerData slayers = state.getSlayerData();
        rows.add(
            new StatRow(
                "Slayer kills",
                count(slayers.getTotalCompletions()),
                WHITE,
                NO_BAR,
                0
            )
        );
        rows.add(
            new StatRow(
                "T4+ slayer kills",
                count(slayers.getTotalT4PlusKills()),
                WHITE,
                NO_BAR,
                0
            )
        );
        rows.add(
            new StatRow(
                "Flawless slayer streak",
                count(slayers.getBestFlawlessStreak()),
                GREEN,
                NO_BAR,
                0
            )
        );
        return rows;
    }

    private static List<StatRow> awardRows(TilemanState state) {
        List<StatRow> rows = new ArrayList<>();
        MilestoneData milestones = state.getMilestones();
        rows.add(
            new StatRow(
                "Milestones completed",
                count(milestones.getCompletedMilestoneCount()),
                GREEN,
                NO_BAR,
                0
            )
        );
        rows.add(
            new StatRow(
                "Tokens from milestones",
                count(milestones.getTotalTokensFromMilestones()),
                GOLD,
                NO_BAR,
                0
            )
        );
        rows.add(
            new StatRow(
                "Spent in shop",
                count(milestones.getTotalShopSpent()),
                WHITE,
                NO_BAR,
                0
            )
        );
        rows.add(
            new StatRow(
                "Flawless T4+ slayers",
                count(state.getSlayerData().getTotalFlawlessT4Plus()),
                GREEN,
                NO_BAR,
                0
            )
        );
        return rows;
    }

    private static void renderStatRows(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int h,
        int mouseX,
        int mouseY
    ) {
        List<StatRow> rows = statRowsFor(page);
        Font font = Minecraft.getInstance().font;
        int x0 = x + 10;
        int w = W - 24;
        int barW = 44;
        statScroll = renderSheet(
            graphics,
            x,
            y,
            h,
            statScroll,
            rows.size(),
            mouseX,
            mouseY,
            (i, rowY, textY, hover) -> {
                StatRow row = rows.get(i);
                graphics.text(
                    font,
                    Component.literal(row.label),
                    x0 + 4,
                    textY,
                    NAME_BLUE
                );
                if (row.frac != NO_BAR) {
                    // one continuous bar like the skills, with thin dividers
                    // marking the sections the progress advances through; bar
                    // and counter share the right margin every other row uses
                    int bx = x0 + w - 4 - barW;
                    graphics.fill(
                        bx,
                        rowY + 2,
                        bx + barW,
                        rowY + 7,
                        PANEL_DARKC
                    );
                    int fillW = (int) Math.round(row.frac * barW);
                    if (fillW > 0) {
                        graphics.fill(bx, rowY + 2, bx + fillW, rowY + 7, GOLD);
                    }
                    for (int s = 1; s < row.segments; s++) {
                        int sx = bx + (barW * s) / row.segments;
                        graphics.fill(
                            sx,
                            rowY + 2,
                            sx + 1,
                            rowY + 7,
                            PANEL_EDGE
                        );
                    }
                    drawSmallText(
                        graphics,
                        row.value,
                        x0 + w - 6,
                        rowY + 8,
                        row.color
                    );
                } else {
                    graphics.text(
                        font,
                        Component.literal(row.value),
                        x0 + w - 6 - font.width(row.value),
                        textY,
                        row.color
                    );
                }
            }
        );
    }

    private static void playNav() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.playSound(
                SoundEvents.UI_BUTTON_CLICK.value(),
                1.0f,
                1.0f
            );
        }
    }

    private static String truncate(String text, int maxWidth) {
        Font font = Minecraft.getInstance().font;
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        while (text.length() > 1 && font.width(text + ellipsis) > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return text + ellipsis;
    }

    private static String floors(int unlocked, int total) {
        return unlocked + " / " + total;
    }

    private static String count(long value) {
        return String.format(Locale.US, "%,d", value);
    }
}
