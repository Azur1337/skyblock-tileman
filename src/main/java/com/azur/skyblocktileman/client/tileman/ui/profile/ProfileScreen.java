package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.SkyblockTileman;
import com.azur.skyblocktileman.client.tileman.TilemanState;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonData;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonFloor;
import com.azur.skyblocktileman.client.tileman.milestone.MilestoneData;
import com.azur.skyblocktileman.client.tileman.slayer.SlayerData;
import com.azur.skyblocktileman.client.tileman.ui.Fmt;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// Lifetime profile stats composed from single UI components on a plain Screen:
// dim backdrop, title tab, identity panel, button row, text stat sheet and a
// hand-drawn inventory strip. No vanilla container GUI anywhere. See
// UI-DESIGN.md section 11c.
public class ProfileScreen extends Screen {

    public enum Page {
        PROFILE("profile", "Profile"),
        SKILLS("skills", "Skills"),
        COMBAT("combat", "Combat"),
        AWARDS("awards", "Awards");

        final String texture;
        final String label;

        Page(String texture, String label) {
            this.texture = texture;
            this.label = label;
        }
    }

    private static final Identifier ICON_TOKENS = SkyblockTileman.id(
        "textures/hud/tokens.png"
    );
    private static final Identifier ICON_UNLOCKED = SkyblockTileman.id(
        "textures/hud/unlocked.png"
    );
    private static final Identifier ICON_RULE_BROKEN = SkyblockTileman.id(
        "textures/hud/rule_broken.png"
    );

    private static final int DIM = 0xA0000000;
    private static final int WHITE = 0xFFFFFF;
    private static final int GRAY = 0xAAAAAA;
    private static final int GREEN = 0x55FF55;
    private static final int RED = 0xFF5555;
    private static final int GOLD = 0xFFAA00;
    private static final int PLATE_FACE = 0xC6C6C6;
    private static final int PLATE_EDGE = 0x1E1E1E;
    private static final int PLATE_LIGHT = 0xFFFFFF;
    private static final int PLATE_DARK = 0x555555;

    private Page page = Page.PROFILE;
    private Runnable returnTo;

    public static void open(Runnable back) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        client.schedule(() -> {
            ProfileScreen screen = new ProfileScreen();
            screen.returnTo = back;
            client.gui.setScreen(screen);
        });
    }

    private ProfileScreen() {
        super(Component.literal("Tileman Profile"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (returnTo != null) {
            Runnable target = returnTo;
            returnTo = null;
            target.run();
            return;
        }
        super.onClose();
    }

    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        graphics.fill(0, 0, width, height, DIM);

        int cx = width / 2;
        int y = (height - ProfileLayout.STACK_H) / 2;

        renderTitleTab(graphics, cx, y);
        renderIdentityPanel(graphics, cx, y + 18);
        renderButtons(graphics, cx, y + 72);
        renderStatSheet(graphics, cx, y + 94);
        renderInventory(graphics, cx, y + 162);
    }

    private void renderTitleTab(GuiGraphicsExtractor graphics, int cx, int y) {
        String title = "Tileman Profile";
        int w = font.width(title) + 16;
        int x = cx - w / 2;
        graphics.fill(x, y, x + w, y + 14, PLATE_FACE);
        graphics.fill(x, y, x + w, y + 1, PLATE_EDGE);
        graphics.fill(x, y + 13, x + w, y + 14, PLATE_EDGE);
        graphics.fill(x, y, x + 1, y + 14, PLATE_EDGE);
        graphics.fill(x + w - 1, y, x + w, y + 14, PLATE_EDGE);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, PLATE_LIGHT);
        graphics.fill(x + 1, y + 12, x + w - 1, y + 13, PLATE_DARK);
        graphics.text(font, Component.literal(title), x + 8, y + 3, PLATE_EDGE);
    }

    // dark identity panel: portrait plaque, name, badge, island, status column
    private void renderIdentityPanel(
        GuiGraphicsExtractor graphics,
        int cx,
        int py0
    ) {
        int px0 = cx - ProfileLayout.PANEL_W / 2;
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            ProfileLayout.PANEL,
            px0,
            py0,
            0,
            0,
            ProfileLayout.PANEL_W,
            ProfileLayout.PANEL_H,
            ProfileLayout.PANEL_W,
            ProfileLayout.PANEL_H
        );
        graphics.item(new ItemStack(Items.PLAYER_HEAD), px0 + 4, py0 + 4, 2);

        TilemanState state = TilemanState.getInstance();
        int nameX = px0 + 40;
        int maxW = px0 + ProfileLayout.PANEL_W - 24 - nameX;
        graphics.text(
            font,
            Component.literal(
                truncate(minecraft.getGameProfile().name(), maxW)
            ),
            nameX,
            py0 + 8,
            WHITE
        );

        boolean optedIn = Boolean.TRUE.equals(state.getTilemanMode());
        String badge = optedIn ? "ACTIVE" : "NOT OPTED IN";
        int badgeW = font.width(badge) + 8;
        graphics.fill(nameX, py0 + 18, nameX + badgeW, py0 + 28, PLATE_FACE);
        graphics.text(
            font,
            Component.literal(badge),
            nameX + 4,
            py0 + 20,
            PLATE_EDGE
        );
        graphics.text(
            font,
            Component.literal(truncate(state.getActiveIsland(), maxW)),
            nameX,
            py0 + 32,
            GRAY
        );

        int iconX = px0 + ProfileLayout.PANEL_W - 20;
        blitIcon(graphics, ICON_TOKENS, iconX, py0 + 3);
        blitIcon(graphics, ICON_UNLOCKED, iconX, py0 + 17);
        blitIcon(graphics, ICON_RULE_BROKEN, iconX, py0 + 31);
    }

    private void blitIcon(
        GuiGraphicsExtractor graphics,
        Identifier icon,
        int x,
        int y
    ) {
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            icon,
            x,
            y,
            0,
            0,
            16,
            16,
            16,
            16
        );
    }

    // etched button plates with monochrome glyphs, inverted when selected
    private void renderButtons(GuiGraphicsExtractor graphics, int cx, int y) {
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            int x = cx - 39 + i * 20;
            boolean selected = pages[i] == page;
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                selected ? ProfileLayout.BTN_SELECTED : ProfileLayout.BTN_PLATE,
                x,
                y,
                0,
                0,
                ProfileLayout.BTN,
                ProfileLayout.BTN,
                ProfileLayout.BTN,
                ProfileLayout.BTN
            );
            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                tabIcon(pages[i]),
                x + 4,
                y + 4,
                0,
                0,
                ProfileLayout.ICON,
                ProfileLayout.ICON,
                ProfileLayout.ICON,
                ProfileLayout.ICON
            );
        }
    }

    private static Identifier tabIcon(Page page) {
        return SkyblockTileman.id(
            "textures/gui/profile/icon_" + page.texture + ".png"
        );
    }

    // text stat sheet: label left, value right, role colors
    private void renderStatSheet(GuiGraphicsExtractor graphics, int cx, int y) {
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            ProfileLayout.STATS_PANEL,
            cx - ProfileLayout.STATS_W / 2,
            y,
            0,
            0,
            ProfileLayout.STATS_W,
            ProfileLayout.STATS_H,
            ProfileLayout.STATS_W,
            ProfileLayout.STATS_H
        );
        List<StatLine> lines = linesFor(page);
        int rowY = y + 6;
        for (StatLine line : lines) {
            graphics.text(
                font,
                Component.literal(line.label),
                cx - ProfileLayout.STATS_W / 2 + 6,
                rowY,
                GRAY
            );
            int color = switch (line.color) {
                case "gold" -> GOLD;
                case "green" -> GREEN;
                case "red" -> RED;
                default -> WHITE;
            };
            int valueX =
                cx + ProfileLayout.STATS_W / 2 - 6 - font.width(line.value);
            graphics.text(
                font,
                Component.literal(line.value),
                valueX,
                rowY,
                color
            );
            rowY += 8;
        }
    }

    // hand-drawn inventory strip: main grid then hotbar row
    private void renderInventory(GuiGraphicsExtractor graphics, int cx, int y) {
        if (minecraft.player == null) {
            return;
        }
        var inventory = minecraft.player.getInventory().getNonEquipmentItems();
        int startX = cx - 4 * ProfileLayout.SLOT;
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                int x = startX + col * ProfileLayout.SLOT;
                int cellY = y + row * ProfileLayout.SLOT;
                graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    ProfileLayout.SLOT_CELL,
                    x,
                    cellY,
                    0,
                    0,
                    ProfileLayout.SLOT,
                    ProfileLayout.SLOT,
                    ProfileLayout.SLOT,
                    ProfileLayout.SLOT
                );
                int index = row < 3 ? 9 + row * 9 + col : col;
                if (index < inventory.size()) {
                    ItemStack stack = inventory.get(index);
                    if (!stack.isEmpty()) {
                        graphics.item(stack, x + 1, cellY + 1);
                    }
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int cx = width / 2;
            int y = (height - ProfileLayout.STACK_H) / 2;
            int by = y + 72;
            if (event.y() >= by && event.y() < by + ProfileLayout.BTN) {
                Page[] pages = Page.values();
                for (int i = 0; i < pages.length; i++) {
                    int bx = cx - 39 + i * 20;
                    if (event.x() >= bx && event.x() < bx + ProfileLayout.BTN) {
                        if (pages[i] != page) {
                            page = pages[i];
                            playNav();
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void playNav() {
        if (minecraft.player != null) {
            minecraft.player.playSound(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(),
                1.0f,
                1.0f
            );
        }
    }

    private record StatLine(String label, String value, String color) {}

    private List<StatLine> linesFor(Page page) {
        List<StatLine> lines = new ArrayList<>();
        TilemanState state = TilemanState.getInstance();
        switch (page.name()) {
            case "PROFILE" -> {
                lines.add(
                    new StatLine(
                        "Tiles unlocked",
                        count(state.getTotalUnlockedBlocks()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "Tokens earned",
                        count(state.getTokensEarned()),
                        "gold"
                    )
                );
                lines.add(
                    new StatLine(
                        "Tokens spent",
                        count(state.getTokensSpent()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine("Balance", count(state.getTokens()), "green")
                );
                lines.add(
                    new StatLine(
                        "Rule breaks",
                        count(state.getRuleBreaks()),
                        "red"
                    )
                );
                lines.add(
                    new StatLine(
                        "Islands explored",
                        count(state.getExploredIslandCount()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "Tileman since",
                        installDate(state.getFirstInstallMs()),
                        "white"
                    )
                );
            }
            case "SKILLS" -> {
                String[] skills = {
                    "Combat",
                    "Mining",
                    "Foraging",
                    "Farming",
                    "Fishing",
                };
                for (String skill : skills) {
                    long xp = state.getSkillXp(skill);
                    lines.add(
                        new StatLine(
                            skill,
                            "Lv " +
                                state.getSkillLevel(skill) +
                                " - " +
                                Fmt.xp(xp) +
                                " XP",
                            "white"
                        )
                    );
                }
            }
            case "COMBAT" -> {
                DungeonData dungeons = state.getDungeonData();
                lines.add(
                    new StatLine(
                        "Normal floors",
                        floors(
                            dungeons.getUnlockedNormalFloorCount(),
                            DungeonFloor.getNormalFloors().length
                        ),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "Master floors",
                        floors(
                            dungeons.getUnlockedMasterModeFloorCount(),
                            DungeonFloor.getMasterModeFloors().length
                        ),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "Dungeon completions",
                        count(dungeons.getTotalCompletions()),
                        "white"
                    )
                );
                SlayerData slayers = state.getSlayerData();
                lines.add(
                    new StatLine(
                        "Slayer kills",
                        count(slayers.getTotalCompletions()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "T4+ slayer kills",
                        count(slayers.getTotalT4PlusKills()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "Best flawless streak",
                        count(slayers.getBestFlawlessStreak()),
                        "green"
                    )
                );
            }
            default -> {
                MilestoneData milestones = state.getMilestones();
                lines.add(
                    new StatLine(
                        "Milestones completed",
                        count(milestones.getCompletedMilestoneCount()),
                        "green"
                    )
                );
                lines.add(
                    new StatLine(
                        "Tokens from milestones",
                        count(milestones.getTotalTokensFromMilestones()),
                        "gold"
                    )
                );
                lines.add(
                    new StatLine(
                        "Spent in shop",
                        count(milestones.getTotalShopSpent()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        "Flawless T4+ slayers",
                        count(state.getSlayerData().getTotalFlawlessT4Plus()),
                        "green"
                    )
                );
            }
        }
        return lines;
    }

    private String truncate(String text, int maxWidth) {
        while (font.width(text) > maxWidth && text.length() > 1) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }

    private static String floors(int unlocked, int total) {
        return unlocked + " / " + total;
    }

    private static String count(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    private static String installDate(long firstInstallMs) {
        if (firstInstallMs <= 0) {
            return "-";
        }
        LocalDate date = Instant.ofEpochMilli(firstInstallMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate();
        return DateTimeFormatter.ISO_LOCAL_DATE.format(date);
    }
}
