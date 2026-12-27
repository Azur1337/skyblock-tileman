package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.client.tileman.BlockCoord;
import com.azur.skyblocktileman.client.tileman.TilemanState;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonData;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonFloor;
import com.azur.skyblocktileman.client.tileman.milestone.MilestoneData;
import com.azur.skyblocktileman.client.tileman.slayer.SlayerData;
import com.azur.skyblocktileman.client.tileman.ui.Fmt;
import com.azur.skyblocktileman.client.tileman.ui.Theme;
import com.azur.skyblocktileman.client.tileman.ui.TilemanChestScreen;
import com.azur.skyblocktileman.client.tileman.ui.TilemanHubScreen;
import com.azur.skyblocktileman.client.tileman.ui.TilemanItem;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// Lifetime profile stats as a chest menu with a custom surveyor's-chart band:
// portrait plaque, name/badge/island column and a live schematic of the
// unlocked footprint, plus etched page plates. See UI-DESIGN.md section 11c.
public class ProfileScreen extends TilemanChestScreen {

    public enum Page {
        PROFILE(Items.PLAYER_HEAD, "Profile"),
        SKILLS(Items.DIAMOND_SWORD, "Skills"),
        COMBAT(Items.WITHER_SKELETON_SKULL, "Combat"),
        AWARDS(Items.BOOK, "Awards");

        final Item icon;
        final String label;

        Page(Item icon, String label) {
            this.icon = icon;
            this.label = label;
        }
    }

    private static final int PANEL_FILL = 0x232323;
    private static final int PANEL_EDGE = 0x171717;
    private static final int PANEL_LIGHT = 0x3D3D3D;
    private static final int PANEL_GRID = 0x2A2A2A;
    private static final int PLATE = 0x8B8B8B;
    private static final int PLATE_SELECTED = 0xC6C6C6;
    private static final int GLYPH_DARK = 0x3D3D3D;
    private static final int GLYPH_LIGHT = 0xFFFFFF;
    private static final int TILE_LIT = 0x2ECC5E;
    private static final int WHITE = 0xFFFFFF;
    private static final int GRAY = 0xAAAAAA;
    private static final int GREEN = 0x55FF55;
    private static final int RED = 0xFF5555;

    // schematic box inside the panel, right half
    private static final int MAP_W = 44;
    private static final int MAP_H = 40;

    private Page page = Page.PROFILE;

    public static void open(Runnable back) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        client.schedule(() -> {
            ProfileScreen screen = new ProfileScreen();
            screen.setReturnTo(back);
            screen.loadView();
            client.gui.setScreen(screen);
        });
    }

    private ProfileScreen() {
        super(6, Component.literal("Tileman Profile"));
    }

    @Override
    protected void refresh() {
        loadView();
    }

    private void loadView() {
        buildFrame();
        addBack(TilemanHubScreen::open);
        addClose();

        // rows 0-2 and the tab slots are a custom-drawn canvas: invisible air
        // keeps the slots clickable through the routing table
        for (int row = 0; row <= 2; row++) {
            for (int col = 1; col <= 7; col++) {
                setItem(slot(row, col), new ItemStack(Items.AIR));
            }
        }

        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            Page chosen = pages[i];
            int slotId = slot(3, 2 + i);
            setItem(slotId, new ItemStack(Items.AIR));
            onClick(slotId, () -> {
                if (chosen != page) {
                    page = chosen;
                    playNav();
                    loadView();
                }
            });
        }
        setItem(
            slot(3, 6),
            TilemanItem.of(Items.PAPER)
                .name(Theme.NAME + page.label)
                .blank()
                .desc("Current page")
                .build()
        );

        List<StatLine> lines = linesFor(page);
        for (int i = 0; i < lines.size() && i < 7; i++) {
            StatLine line = lines.get(i);
            setItem(slot(4, 1 + i), statItem(line));
        }
    }

    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        renderChart(graphics);
        renderTabs(graphics);
    }

    // surveyor's chart: dark graph-paper panel with portrait plaque, name
    // column and the live unlocked-footprint schematic
    private void renderChart(GuiGraphicsExtractor graphics) {
        int px0 = leftPos + 18;
        int px1 = px0 + 126;
        int py0 = topPos + 2;
        int py1 = topPos + 52;

        graphics.fill(px0 - 1, py0 - 1, px1 + 1, py1 + 1, PANEL_EDGE);
        graphics.fill(px0, py0, px1, py1, PANEL_FILL);
        graphics.fill(px0, py0, px1, py0 + 1, PANEL_LIGHT);
        for (int gx = px0 + 8; gx < px1; gx += 8) {
            graphics.fill(gx, py0 + 1, gx + 1, py1, PANEL_GRID);
        }
        for (int gy = py0 + 8; gy < py1; gy += 8) {
            graphics.fill(px0 + 1, gy, px1, gy + 1, PANEL_GRID);
        }

        // portrait plaque: head at 2x inside a dark frame
        graphics.item(new ItemStack(Items.PLAYER_HEAD), px0 + 4, py0 + 4, 2);
        graphics.fill(px0 + 3, py0 + 3, px0 + 37, py0 + 4, PANEL_EDGE);
        graphics.fill(px0 + 3, py0 + 36, px0 + 37, py0 + 37, PANEL_EDGE);
        graphics.fill(px0 + 3, py0 + 3, px0 + 4, py0 + 37, PANEL_EDGE);
        graphics.fill(px0 + 36, py0 + 3, px0 + 37, py0 + 37, PANEL_EDGE);

        TilemanState state = TilemanState.getInstance();
        String name = minecraft.getGameProfile().name();
        int nameX = px0 + 40;
        int nameMax = px1 - MAP_W - 8 - nameX;
        graphics.text(
            font,
            Component.literal(truncate(name, nameMax)),
            nameX,
            py0 + 6,
            WHITE
        );

        boolean optedIn = Boolean.TRUE.equals(state.getTilemanMode());
        String badge = optedIn ? "ACTIVE" : "NOT OPTED IN";
        int badgeColor = optedIn ? GREEN : RED;
        graphics.fill(nameX, py0 + 17, nameX + 34, py0 + 27, PANEL_EDGE);
        graphics.text(
            font,
            Component.literal(badge),
            nameX + 2,
            py0 + 19,
            badgeColor
        );
        graphics.text(
            font,
            Component.literal(truncate(state.getActiveIsland(), nameMax)),
            nameX,
            py0 + 30,
            GRAY
        );

        renderSchematic(graphics, px1 - MAP_W - 4, py0 + 4);
    }

    // the unlocked footprint of the active island, lit cells on graph paper
    private void renderSchematic(
        GuiGraphicsExtractor graphics,
        int mx,
        int my
    ) {
        for (int gx = mx; gx <= mx + MAP_W; gx += 4) {
            graphics.fill(gx, my, gx + 1, my + MAP_H, PANEL_GRID);
        }
        for (int gy = my; gy <= my + MAP_H; gy += 4) {
            graphics.fill(mx, gy, mx + MAP_W, gy + 1, PANEL_GRID);
        }

        TilemanState state = TilemanState.getInstance();
        Set<BlockCoord> blocks = state.getUnlockedBlocks(
            state.getActiveProfileId(),
            state.getActiveIsland()
        );
        if (blocks.isEmpty()) {
            return;
        }
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockCoord coord : blocks) {
            minX = Math.min(minX, coord.x());
            maxX = Math.max(maxX, coord.x());
            minZ = Math.min(minZ, coord.z());
            maxZ = Math.max(maxZ, coord.z());
        }
        int spanX = maxX - minX + 1;
        int spanZ = maxZ - minZ + 1;
        int cell = Math.max(1, Math.min(MAP_W / spanX, MAP_H / spanZ));
        int offsetX = mx + (MAP_W - spanX * cell) / 2;
        int offsetY = my + (MAP_H - spanZ * cell) / 2;
        for (BlockCoord coord : blocks) {
            int cx = offsetX + (coord.x() - minX) * cell;
            int cz = offsetY + (coord.z() - minZ) * cell;
            graphics.fill(cx, cz, cx + cell, cz + cell, TILE_LIT);
        }
    }

    // etched stone plates with chunky pixel glyphs, inverted when selected
    private void renderTabs(GuiGraphicsExtractor graphics) {
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            int x = leftPos + 18 * (2 + i);
            int y = topPos + 3 * 18;
            boolean selected = pages[i] == page;
            graphics.fill(
                x + 1,
                y + 1,
                x + 17,
                y + 17,
                selected ? PLATE_SELECTED : PLATE
            );
            graphics.fill(
                x + 1,
                y + 1,
                x + 17,
                y + 2,
                selected ? PANEL_LIGHT : PANEL_GRID
            );
            graphics.fill(
                x + 1,
                y + 16,
                x + 17,
                y + 17,
                selected ? PANEL_LIGHT : PANEL_GRID
            );
            if (selected) {
                graphics.fill(x, y, x + 18, y + 1, GLYPH_LIGHT);
                graphics.fill(x, y + 17, x + 18, y + 18, GLYPH_LIGHT);
                graphics.fill(x, y, x + 1, y + 18, GLYPH_LIGHT);
                graphics.fill(x + 17, y, x + 18, y + 18, GLYPH_LIGHT);
            }
            int glyph = selected ? GLYPH_LIGHT : GLYPH_DARK;
            drawGlyph(graphics, x + 5, y + 5, i, glyph);
        }
    }

    private void drawGlyph(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int kind,
        int color
    ) {
        switch (kind) {
            case 0 -> {
                // portrait: head outline
                graphics.fill(x + 1, y, x + 7, y + 1, color);
                graphics.fill(x + 1, y + 7, x + 7, y + 8, color);
                graphics.fill(x, y + 1, x + 1, y + 7, color);
                graphics.fill(x + 7, y + 1, x + 8, y + 7, color);
            }
            case 1 -> {
                // skills: sword
                graphics.fill(x + 3, y, x + 5, y + 5, color);
                graphics.fill(x + 1, y + 5, x + 7, y + 6, color);
                graphics.fill(x + 3, y + 6, x + 5, y + 8, color);
            }
            case 2 -> {
                // combat: skull
                graphics.fill(x + 1, y, x + 7, y + 5, color);
                graphics.fill(x + 2, y + 2, x + 3, y + 3, PANEL_FILL);
                graphics.fill(x + 5, y + 2, x + 6, y + 3, PANEL_FILL);
                graphics.fill(x + 2, y + 6, x + 3, y + 7, color);
                graphics.fill(x + 5, y + 6, x + 6, y + 7, color);
            }
            default -> {
                // awards: book
                graphics.fill(x + 1, y, x + 7, y + 1, color);
                graphics.fill(x + 1, y + 7, x + 7, y + 8, color);
                graphics.fill(x + 1, y + 1, x + 2, y + 7, color);
                graphics.fill(x + 6, y + 1, x + 7, y + 7, color);
                graphics.fill(x + 3, y + 1, x + 4, y + 7, color);
            }
        }
    }

    private record StatLine(
        Item icon,
        String label,
        String value,
        String color
    ) {}

    private static ItemStack statItem(StatLine line) {
        TilemanItem item = TilemanItem.of(line.icon)
            .name(Theme.NAME + line.label)
            .blank();
        switch (line.color) {
            case "gold" -> item.value(line.value);
            case "green" -> item.good(line.value);
            case "red" -> item.bad(line.value);
            default -> item.line(Theme.NAME + line.value);
        }
        return item.build();
    }

    private List<StatLine> linesFor(Page page) {
        List<StatLine> lines = new ArrayList<>();
        TilemanState state = TilemanState.getInstance();
        switch (page) {
            case PROFILE -> {
                lines.add(
                    new StatLine(
                        Items.STONE_BRICKS,
                        "Tiles unlocked",
                        count(state.getTotalUnlockedBlocks()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.GOLD_INGOT,
                        "Tokens earned",
                        count(state.getTokensEarned()),
                        "gold"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.TRIPWIRE_HOOK,
                        "Tokens spent",
                        count(state.getTokensSpent()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.GOLD_NUGGET,
                        "Balance",
                        count(state.getTokens()),
                        "green"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.BARRIER,
                        "Rule breaks",
                        count(state.getRuleBreaks()),
                        "red"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.MAP,
                        "Islands explored",
                        count(state.getExploredIslandCount()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.CLOCK,
                        "Tileman since",
                        installDate(state.getFirstInstallMs()),
                        "white"
                    )
                );
            }
            case SKILLS -> {
                Item[] icons = {
                    Items.DIAMOND_SWORD,
                    Items.DIAMOND_PICKAXE,
                    Items.DIAMOND_AXE,
                    Items.DIAMOND_HOE,
                    Items.FISHING_ROD,
                };
                String[] skills = {
                    "Combat",
                    "Mining",
                    "Foraging",
                    "Farming",
                    "Fishing",
                };
                for (int i = 0; i < skills.length; i++) {
                    long xp = state.getSkillXp(skills[i]);
                    lines.add(
                        new StatLine(
                            icons[i],
                            skills[i],
                            "Lv " +
                                state.getSkillLevel(skills[i]) +
                                " - " +
                                Fmt.xp(xp) +
                                " XP",
                            "white"
                        )
                    );
                }
            }
            case COMBAT -> {
                DungeonData dungeons = state.getDungeonData();
                lines.add(
                    new StatLine(
                        Items.WITHER_SKELETON_SKULL,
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
                        Items.WITHER_SKELETON_SKULL,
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
                        Items.DIAMOND,
                        "Dungeon completions",
                        count(dungeons.getTotalCompletions()),
                        "white"
                    )
                );
                SlayerData slayers = state.getSlayerData();
                lines.add(
                    new StatLine(
                        Items.IRON_SWORD,
                        "Slayer kills",
                        count(slayers.getTotalCompletions()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.NETHER_STAR,
                        "T4+ slayer kills",
                        count(slayers.getTotalT4PlusKills()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.BOOK,
                        "Best flawless streak",
                        count(slayers.getBestFlawlessStreak()),
                        "green"
                    )
                );
            }
            case AWARDS -> {
                MilestoneData milestones = state.getMilestones();
                lines.add(
                    new StatLine(
                        Items.BOOK,
                        "Milestones completed",
                        count(milestones.getCompletedMilestoneCount()),
                        "green"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.GOLD_INGOT,
                        "Tokens from milestones",
                        count(milestones.getTotalTokensFromMilestones()),
                        "gold"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.EMERALD,
                        "Spent in shop",
                        count(milestones.getTotalShopSpent()),
                        "white"
                    )
                );
                lines.add(
                    new StatLine(
                        Items.NETHER_STAR,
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
