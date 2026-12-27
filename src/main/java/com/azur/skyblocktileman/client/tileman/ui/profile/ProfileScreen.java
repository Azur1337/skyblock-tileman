package com.azur.skyblocktileman.client.tileman.ui.profile;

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
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// Lifetime profile stats as a chest menu: custom identity band across the top
// row, page tabs, stat items, and the vanilla inventory below. See UI-DESIGN 11b.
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

    private static final int BAND_COLOR = 0x3A3A3A;
    private static final int BAND_EDGE = 0x171717;
    private static final int BAND_LIGHT = 0x5A5A5A;
    private static final int CONTENT_COLS = 7;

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

        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            Page chosen = pages[i];
            int slotId = slot(1, 2 + i);
            TilemanItem tab = TilemanItem.of(chosen.icon).name(
                Theme.NAME + chosen.label
            );
            if (chosen == page) {
                tab.glint();
            }
            setItem(slotId, tab.build());
            onClick(slotId, () -> {
                if (chosen != page) {
                    page = chosen;
                    playNav();
                    loadView();
                }
            });
        }
        setItem(
            slot(1, 6),
            TilemanItem.of(Items.PAPER)
                .name(Theme.NAME + page.label)
                .blank()
                .desc("Current page")
                .build()
        );

        List<StatLine> lines = linesFor(page);
        for (int i = 0; i < lines.size(); i++) {
            StatLine line = lines.get(i);
            setItem(
                slot(2 + i / CONTENT_COLS, 1 + (i % CONTENT_COLS)),
                statItem(line)
            );
        }
    }

    // the identity band is drawn over row 0 panes: bevelled plate plus name
    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int x0 = leftPos + 18;
        int x1 = leftPos + 9 * 18 - 18;
        int y0 = topPos + 2;
        int y1 = topPos + 16;
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, BAND_EDGE);
        graphics.fill(x0, y0, x1, y1, BAND_COLOR);
        graphics.fill(x0, y0, x1, y0 + 1, BAND_LIGHT);
        String name = minecraft.getGameProfile().name();
        graphics.text(
            font,
            Component.literal(name),
            x0 + (x1 - x0 - font.width(name)) / 2,
            y0 + 4,
            0xFFFFFF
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
