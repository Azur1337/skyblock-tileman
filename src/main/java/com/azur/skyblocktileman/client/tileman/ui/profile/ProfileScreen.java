package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.SkyblockTileman;
import com.azur.skyblocktileman.client.tileman.TilemanConfig;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// Lifetime profile stats styled after the reference profile GUI: vanilla chest
// chassis, raised title tab, dark identity panel with portrait plaque and status
// icon column, etched button row for pages, stat items in the grid. See
// UI-DESIGN.md section 11c.
public class ProfileScreen extends TilemanChestScreen {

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

    private static final int WHITE = 0xFFFFFF;
    private static final int GRAY = 0xAAAAAA;
    private static final int GREEN = 0x55FF55;
    private static final int RED = 0xFF5555;
    private static final int PLATE_FACE = 0xC6C6C6;
    private static final int PLATE_EDGE = 0x1E1E1E;
    private static final int PLATE_LIGHT = 0xFFFFFF;
    private static final int PLATE_DARK = 0x555555;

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
        // the custom title tab replaces the vanilla label
        super(6, Component.empty());
    }

    @Override
    protected void refresh() {
        loadView();
    }

    private void loadView() {
        buildFrame();
        addBack(TilemanHubScreen::open);
        addClose();

        // rows 0-2 are a custom-drawn canvas: invisible air keeps slots clickable
        for (int row = 0; row <= 2; row++) {
            for (int col = 1; col <= 7; col++) {
                setItem(slot(row, col), new ItemStack(Items.AIR));
            }
        }
        setItem(slot(0, 8), new ItemStack(Items.AIR));
        onClick(slot(0, 8), this::openConfig);

        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            Page chosen = pages[i];
            int slotId = slot(2, 2 + i);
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
            slot(2, 6),
            TilemanItem.of(Items.PAPER)
                .name(Theme.NAME + page.label)
                .blank()
                .desc("Current page")
                .build()
        );

        List<StatLine> lines = linesFor(page);
        for (int i = 0; i < lines.size() && i < 14; i++) {
            StatLine line = lines.get(i);
            setItem(slot(3 + i / 7, 1 + (i % 7)), statItem(line));
        }
    }

    private void openConfig() {
        playNav();
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            client.gui.setScreen(null);
            TilemanConfig.getInstance().openConfigScreen();
        });
    }

    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        renderTitleTab(graphics);
        renderPanel(graphics);
        renderTabs(graphics);
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            ProfileLayout.BTN_PLATE,
            leftPos + 144,
            topPos + 1,
            0,
            0,
            ProfileLayout.BTN,
            ProfileLayout.BTN,
            ProfileLayout.BTN,
            ProfileLayout.BTN
        );
    }

    private void renderTitleTab(GuiGraphicsExtractor graphics) {
        String title = "Tileman Profile";
        int w = font.width(title) + 16;
        int x = leftPos + 81 - w / 2;
        int y = topPos - 10;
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
    private void renderPanel(GuiGraphicsExtractor graphics) {
        int px0 = leftPos + 18;
        int py0 = topPos + 2;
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
    private void renderTabs(GuiGraphicsExtractor graphics) {
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            int x = leftPos + 18 * (2 + i);
            int y = topPos + 36;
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
        switch (page.name()) {
            case "PROFILE" -> {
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
            case "SKILLS" -> {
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
            case "COMBAT" -> {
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
            default -> {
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
