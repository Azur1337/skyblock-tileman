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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// Lifetime profile stats as a retro handheld device: identity screen on top,
// stat readout below, page tabs on the right. Not a chest screen: custom surface,
// see UI-DESIGN.md section 11b.
public class ProfileScreen extends Screen {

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

    private static final Identifier DEVICE = SkyblockTileman.id(
        "textures/gui/profile/device.png"
    );
    private static final Identifier ICON_TOKENS = SkyblockTileman.id(
        "textures/hud/tokens.png"
    );
    private static final Identifier ICON_UNLOCKED = SkyblockTileman.id(
        "textures/hud/unlocked.png"
    );
    private static final Identifier ICON_RULE_BROKEN = SkyblockTileman.id(
        "textures/hud/rule_broken.png"
    );

    // Theme roles as raw colors, for direct draws outside chest items
    private static final int WHITE = 0xFFFFFF;
    private static final int GRAY = 0xAAAAAA;
    private static final int GREEN = 0x55FF55;
    private static final int RED = 0xFF5555;
    private static final int GOLD = 0xFFAA00;
    private static final int TAB_SELECTED = 0x7CC4FF;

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
        int[] origin = deviceOrigin();
        int dx = origin[0];
        int dy = origin[1];

        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            DEVICE,
            dx,
            dy,
            0,
            0,
            ProfileLayout.DEVICE_W,
            ProfileLayout.DEVICE_H,
            ProfileLayout.DEVICE_W,
            ProfileLayout.DEVICE_H
        );

        renderHeader(graphics, dx, dy);
        renderIdentity(graphics, dx, dy);
        renderTabs(graphics, dx, dy);
        renderContent(graphics, dx, dy);
        renderClose(graphics, dx, dy);
    }

    private int[] deviceOrigin() {
        return new int[] {
            (width - ProfileLayout.DEVICE_W) / 2,
            (height - ProfileLayout.DEVICE_H) / 2,
        };
    }

    private void renderHeader(GuiGraphicsExtractor graphics, int dx, int dy) {
        String title = "Tileman Profile - " + page.label;
        int textX = dx + (ProfileLayout.DEVICE_W - font.width(title)) / 2;
        graphics.text(font, Component.literal(title), textX, dy + 5, WHITE);
    }

    private void renderIdentity(GuiGraphicsExtractor graphics, int dx, int dy) {
        String name = minecraft.getGameProfile().name();
        String bannerText = truncateToWidth(name, ProfileLayout.BANNER_W - 8);
        int textX =
            dx +
            ProfileLayout.BANNER_X +
            (ProfileLayout.BANNER_W - font.width(bannerText)) / 2;
        graphics.text(
            font,
            Component.literal(bannerText),
            textX,
            dy + ProfileLayout.BANNER_Y + 4,
            WHITE
        );

        TilemanState state = TilemanState.getInstance();
        drawStatus(
            graphics,
            dx,
            dy,
            0,
            ICON_TOKENS,
            count(state.getTokens()),
            GOLD
        );
        drawStatus(
            graphics,
            dx,
            dy,
            1,
            ICON_UNLOCKED,
            count(state.getTotalUnlockedBlocks()),
            GREEN
        );
        drawStatus(
            graphics,
            dx,
            dy,
            2,
            ICON_RULE_BROKEN,
            count(state.getRuleBreaks()),
            RED
        );
    }

    private void drawStatus(
        GuiGraphicsExtractor graphics,
        int dx,
        int dy,
        int index,
        Identifier icon,
        String value,
        int color
    ) {
        int x = dx + ProfileLayout.STATUS_ICON_XS[index];
        int y = dy + ProfileLayout.STATUS_ICON_Y;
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
        graphics.text(
            font,
            Component.literal(value),
            x + ProfileLayout.STATUS_VALUE_OFFSET,
            y + 4,
            color
        );
    }

    private void renderTabs(GuiGraphicsExtractor graphics, int dx, int dy) {
        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            int x = dx + ProfileLayout.TAB_X;
            int y = dy + ProfileLayout.TAB_YS[i];
            if (pages[i] == page) {
                graphics.outline(
                    x - 1,
                    y - 1,
                    x + ProfileLayout.TAB_SIZE + 1,
                    y + ProfileLayout.TAB_SIZE + 1,
                    TAB_SELECTED
                );
            }
            graphics.item(new ItemStack(pages[i].icon), x + 2, y + 2);
        }
    }

    private void renderClose(GuiGraphicsExtractor graphics, int dx, int dy) {
        graphics.text(
            font,
            Component.literal("X"),
            dx + ProfileLayout.CLOSE_X + ProfileLayout.CLOSE_W / 2 - 2,
            dy + ProfileLayout.CLOSE_Y + ProfileLayout.CLOSE_H / 2 - 4,
            RED
        );
    }

    private void renderContent(GuiGraphicsExtractor graphics, int dx, int dy) {
        int y = dy + ProfileLayout.CONTENT_Y;
        for (String[] line : linesFor(page)) {
            graphics.text(
                font,
                Component.literal(line[0]),
                dx + ProfileLayout.CONTENT_X,
                y,
                GRAY
            );
            int valueColor = switch (line[2]) {
                case "gold" -> GOLD;
                case "green" -> GREEN;
                case "red" -> RED;
                default -> WHITE;
            };
            int valueX = dx + ProfileLayout.CONTENT_RIGHT - font.width(line[1]);
            graphics.text(
                font,
                Component.literal(line[1]),
                valueX,
                y,
                valueColor
            );
            y += ProfileLayout.LINE_HEIGHT;
        }
    }

    // each line: label, value, color role name
    private List<String[]> linesFor(Page page) {
        List<String[]> lines = new ArrayList<>();
        TilemanState state = TilemanState.getInstance();
        switch (page) {
            case PROFILE -> {
                lines.add(
                    line(
                        "Tiles unlocked",
                        count(state.getTotalUnlockedBlocks()),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "Tokens earned",
                        count(state.getTokensEarned()),
                        "gold"
                    )
                );
                lines.add(
                    line("Tokens spent", count(state.getTokensSpent()), "white")
                );
                lines.add(line("Balance", count(state.getTokens()), "green"));
                lines.add(
                    line("Rule breaks", count(state.getRuleBreaks()), "red")
                );
                lines.add(
                    line(
                        "Islands explored",
                        count(state.getExploredIslandCount()),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "Tileman since",
                        installDate(state.getFirstInstallMs()),
                        "white"
                    )
                );
            }
            case SKILLS -> {
                for (String skill : new String[] {
                    "Combat",
                    "Mining",
                    "Foraging",
                    "Farming",
                    "Fishing",
                }) {
                    long xp = state.getSkillXp(skill);
                    lines.add(
                        line(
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
            case COMBAT -> {
                DungeonData dungeons = state.getDungeonData();
                lines.add(
                    line(
                        "Normal floors",
                        floors(
                            dungeons.getUnlockedNormalFloorCount(),
                            DungeonFloor.getNormalFloors().length
                        ),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "Master floors",
                        floors(
                            dungeons.getUnlockedMasterModeFloorCount(),
                            DungeonFloor.getMasterModeFloors().length
                        ),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "Dungeon completions",
                        count(dungeons.getTotalCompletions()),
                        "white"
                    )
                );
                SlayerData slayers = state.getSlayerData();
                lines.add(
                    line(
                        "Slayer kills",
                        count(slayers.getTotalCompletions()),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "T4+ slayer kills",
                        count(slayers.getTotalT4PlusKills()),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "Best flawless streak",
                        count(slayers.getBestFlawlessStreak()),
                        "green"
                    )
                );
            }
            case AWARDS -> {
                MilestoneData milestones = state.getMilestones();
                lines.add(
                    line(
                        "Milestones completed",
                        count(milestones.getCompletedMilestoneCount()),
                        "green"
                    )
                );
                lines.add(
                    line(
                        "Tokens from milestones",
                        count(milestones.getTotalTokensFromMilestones()),
                        "gold"
                    )
                );
                lines.add(
                    line(
                        "Spent in shop",
                        count(milestones.getTotalShopSpent()),
                        "white"
                    )
                );
                lines.add(
                    line(
                        "Flawless T4+ slayers",
                        count(state.getSlayerData().getTotalFlawlessT4Plus()),
                        "green"
                    )
                );
            }
        }
        return lines;
    }

    private static String[] line(String label, String value, String color) {
        return new String[] { label, value, color };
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

    private String truncateToWidth(String text, int maxWidth) {
        while (font.width(text) > maxWidth && text.length() > 1) {
            text = text.substring(0, text.length() - 1);
        }
        return font.width(text) > maxWidth ? text + ".." : text;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        int[] origin = deviceOrigin();
        int lx = (int) event.x() - origin[0];
        int ly = (int) event.y() - origin[1];

        Page[] pages = Page.values();
        for (int i = 0; i < pages.length; i++) {
            if (
                ProfileLayout.contains(
                    lx,
                    ly,
                    ProfileLayout.TAB_X,
                    ProfileLayout.TAB_YS[i],
                    ProfileLayout.TAB_SIZE,
                    ProfileLayout.TAB_SIZE
                )
            ) {
                if (pages[i] != page) {
                    page = pages[i];
                    playNav();
                }
                return true;
            }
        }
        if (
            ProfileLayout.contains(
                lx,
                ly,
                ProfileLayout.CLOSE_X,
                ProfileLayout.CLOSE_Y,
                ProfileLayout.CLOSE_W,
                ProfileLayout.CLOSE_H
            )
        ) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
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
