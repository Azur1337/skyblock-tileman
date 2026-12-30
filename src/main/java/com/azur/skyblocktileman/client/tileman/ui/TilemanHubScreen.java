package com.azur.skyblocktileman.client.tileman.ui;

import com.azur.skyblocktileman.client.tileman.SessionSummary;
import com.azur.skyblocktileman.client.tileman.SessionTracker;
import com.azur.skyblocktileman.client.tileman.TilemanChat;
import com.azur.skyblocktileman.client.tileman.TilemanConfig;
import com.azur.skyblocktileman.client.tileman.TilemanState;
import com.azur.skyblocktileman.client.tileman.dungeon.DungeonProgressScreen;
import com.azur.skyblocktileman.client.tileman.milestone.MilestoneScreen;
import com.azur.skyblocktileman.client.tileman.shop.TilemanShopScreen;
import com.azur.skyblocktileman.client.tileman.ui.profile.ProfileBanner;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

// Root chest menu opened by bare /tileman: entry to shop, milestones, dungeons, session and config.
public class TilemanHubScreen extends TilemanChestScreen {

    private TilemanHubScreen() {
        super(5, Component.literal("Tileman"));
    }

    public static void open() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        client.schedule(() -> {
            TilemanHubScreen screen = new TilemanHubScreen();
            screen.loadView();
            client.gui.setScreen(screen);
        });
    }

    @Override
    protected void refresh() {
        loadView();
    }

    private void loadView() {
        buildFrame();

        setItem(
            slot(1, 4),
            TilemanItem.of(Items.GOLD_INGOT)
                .name(Theme.NAME + "Your Tokens")
                .blank()
                .value(Fmt.tokens(TilemanState.getInstance().getTokens()))
                .build()
        );

        addButton(
            slot(2, 1),
            Items.PLAYER_HEAD,
            "Profile",
            "Lifetime stats for this profile",
            () -> ProfileBanner.openWithInventory()
        );
        addButton(
            slot(2, 3),
            Items.CHEST,
            "Shop",
            "Spend tokens on upgrades",
            () -> TilemanShopScreen.open(TilemanHubScreen::open)
        );
        addButton(
            slot(2, 5),
            Items.BOOK,
            "Milestones",
            "Earn tokens by hitting milestones",
            () -> MilestoneScreen.open(TilemanHubScreen::open)
        );
        addButton(
            slot(2, 7),
            Items.WITHER_SKELETON_SKULL,
            "Dungeons",
            "Unlock floors and view progress",
            () -> DungeonProgressScreen.open(TilemanHubScreen::open)
        );

        addButton(
            slot(3, 4),
            Items.CLOCK,
            "Session",
            "Recap of your current or last session",
            () -> {
                SessionSummary summary =
                    SessionTracker.getInstance().summaryForManualView();
                if (summary == null) {
                    TilemanChat.warn("No session to summarize yet.");
                } else {
                    SessionSummaryScreen.open(summary);
                }
            }
        );

        addButton(
            slot(footerRow(), 5),
            Items.WRITABLE_BOOK,
            "Rules",
            "Read how the challenge works",
            () -> WizardScreen.open(TilemanHubScreen::open)
        );

        int settings = slot(footerRow(), 8);
        setItem(settings, Theme.settings());
        onClick(settings, () -> {
            playNav();
            Minecraft client = Minecraft.getInstance();
            client.execute(() -> {
                client.gui.setScreen(null);
                TilemanConfig.getInstance().openConfigScreen();
            });
        });
    }

    private void addButton(
        int slot,
        Item icon,
        String label,
        String desc,
        Runnable action
    ) {
        setItem(
            slot,
            TilemanItem.of(icon)
                .name(Theme.NAME + label)
                .blank()
                .desc(desc)
                .action("Click to open")
                .build()
        );
        onClick(slot, () -> {
            playNav();
            action.run();
        });
    }
}
