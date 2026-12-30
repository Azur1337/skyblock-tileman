package com.azur.skyblocktileman.client.tileman;

import com.azur.skyblocktileman.client.tileman.ui.SessionSummaryScreen;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

// Tracks one connection as a session: snapshots the profile counters at JOIN,
// latches whether we were on Hypixel Skyblock, and diffs at DISCONNECT to build
// the summary. All state is transient; nothing here is written to the save.
public final class SessionTracker {

    // display order for the five token skills
    private static final String[] SKILLS = {
        "Combat",
        "Mining",
        "Foraging",
        "Farming",
        "Fishing",
    };

    // let the client settle on the main menu before the summary takes over
    private static final int SUMMARY_DELAY_TICKS = 20;

    private static SessionTracker instance;

    private Snapshot snapshot;
    private long sessionStartMs;
    private SessionSummary lastSummary;
    private SessionSummary pendingSummary;
    private int pendingTicks;
    private boolean wasOnHypixel;
    private boolean connected;

    private SessionTracker() {}

    public static SessionTracker getInstance() {
        if (instance == null) {
            instance = new SessionTracker();
        }
        return instance;
    }

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register(SessionTracker::onJoin);
        ClientPlayConnectionEvents.DISCONNECT.register(
            SessionTracker::onDisconnect
        );
        ClientTickEvents.END_CLIENT_TICK.register(SessionTracker::onTick);
    }

    private static void onJoin(
        ClientPacketListener handler,
        PacketSender sender,
        Minecraft client
    ) {
        SessionTracker tracker = getInstance();
        tracker.connected = true;
        tracker.wasOnHypixel = false;
        tracker.sessionStartMs = System.currentTimeMillis();
        tracker.snapshot = tracker.takeSnapshot();
        tracker.pendingSummary = null;
        tracker.pendingTicks = 0;
    }

    private static void onDisconnect(
        ClientPacketListener handler,
        Minecraft client
    ) {
        SessionTracker tracker = getInstance();
        tracker.connected = false;
        if (
            tracker.wasOnHypixel &&
            tracker.snapshot != null &&
            TilemanConfig.getInstance().isSessionSummaryEnabled()
        ) {
            tracker.lastSummary = tracker.buildSummary(
                System.currentTimeMillis()
            );
            tracker.pendingSummary = tracker.lastSummary;
            tracker.pendingTicks = SUMMARY_DELAY_TICKS;
        }
    }

    private static void onTick(Minecraft client) {
        SessionTracker tracker = getInstance();
        if (tracker.connected && TilemanIslandHandler.isInSkyblock()) {
            tracker.wasOnHypixel = true;
        }
        if (tracker.pendingSummary != null) {
            if (--tracker.pendingTicks <= 0) {
                SessionSummary summary = tracker.pendingSummary;
                tracker.pendingSummary = null;
                SessionSummaryScreen.open(summary);
            }
        }
    }

    private Snapshot takeSnapshot() {
        TilemanState state = TilemanState.getInstance();
        Map<String, Long> skillXp = new HashMap<>();
        for (String skill : SKILLS) {
            skillXp.put(skill, state.getSkillXp(skill));
        }
        return new Snapshot(
            state.getTokensEarned(),
            state.getTokensSpent(),
            state.getRuleBreaks(),
            state.getTotalUnlockedBlocks(),
            state.getMilestones().getLuckyProcsThisSession(),
            state.getDungeonData().getTotalCompletions(),
            state.getSlayerData().getTotalCompletions(),
            skillXp
        );
    }

    // diff of the snapshot against the live counters; null if no session ran
    public SessionSummary buildSummary(long endTimeMs) {
        Snapshot s = snapshot;
        if (s == null) {
            return null;
        }
        TilemanState state = TilemanState.getInstance();
        Map<String, Long> xpGained = new HashMap<>();
        for (String skill : SKILLS) {
            long gained =
                state.getSkillXp(skill) - s.skillXp.getOrDefault(skill, 0L);
            xpGained.put(skill, Math.max(0, gained));
        }
        return new SessionSummary(
            Math.max(0, endTimeMs - sessionStartMs),
            Math.max(0, state.getTotalUnlockedBlocks() - s.totalUnlockedBlocks),
            Math.max(0, state.getRuleBreaks() - s.ruleBreaks),
            Math.max(0, state.getTokensEarned() - s.tokensEarned),
            Math.max(0, state.getTokensSpent() - s.tokensSpent),
            Math.max(
                0,
                state.getMilestones().getLuckyProcsThisSession() - s.luckyProcs
            ),
            Math.max(
                0,
                state.getDungeonData().getTotalCompletions() -
                    s.dungeonCompletions
            ),
            Math.max(
                0,
                state.getSlayerData().getTotalCompletions() - s.slayerKills
            ),
            xpGained
        );
    }

    // what /tileman session shows: live progress mid Hypixel session, else the
    // last completed one, else a live build from the current snapshot
    public SessionSummary summaryForManualView() {
        if (connected && wasOnHypixel) {
            return buildSummary(System.currentTimeMillis());
        }
        if (lastSummary != null) {
            return lastSummary;
        }
        return buildSummary(System.currentTimeMillis());
    }

    private record Snapshot(
        int tokensEarned,
        int tokensSpent,
        int ruleBreaks,
        int totalUnlockedBlocks,
        int luckyProcs,
        int dungeonCompletions,
        int slayerKills,
        Map<String, Long> skillXp
    ) {}
}
