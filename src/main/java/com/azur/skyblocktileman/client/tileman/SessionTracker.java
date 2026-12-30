package com.azur.skyblocktileman.client.tileman;

import com.azur.skyblocktileman.client.tileman.ui.SessionSummaryScreen;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

// Tracks one connection as a session: JOIN snapshot vs DISCONNECT diff. State is transient.
public final class SessionTracker {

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
        // a fast reconnect cancels the pending popup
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
            SessionSummary summary = tracker.buildSummary(
                System.currentTimeMillis()
            );
            if (summary != null) {
                tracker.lastSummary = summary;
                tracker.pendingSummary = summary;
                tracker.pendingTicks = SUMMARY_DELAY_TICKS;
            }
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
        for (String skill : TilemanState.TOKEN_SKILLS) {
            skillXp.put(skill, state.getSkillXp(skill));
        }
        return new Snapshot(
            state.getActiveProfileId(),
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

    // delta of the JOIN snapshot against the live counters
    public SessionSummary buildSummary(long endTimeMs) {
        if (snapshot == null) {
            return null;
        }
        return diff(snapshot, takeSnapshot(), sessionStartMs, endTimeMs);
    }

    // pure counter diff; null when the profile changed mid-session
    static SessionSummary diff(
        Snapshot from,
        Snapshot to,
        long startMs,
        long endMs
    ) {
        // an "unknown" baseline predates profile detection and stays best-effort
        if (
            !from.profileId.equals("unknown") &&
            !from.profileId.equals(to.profileId)
        ) {
            return null;
        }
        Map<String, Long> xpGained = new HashMap<>();
        for (Map.Entry<String, Long> entry : to.skillXp.entrySet()) {
            long gained =
                entry.getValue() -
                from.skillXp.getOrDefault(entry.getKey(), 0L);
            xpGained.put(entry.getKey(), Math.max(0, gained));
        }
        return new SessionSummary(
            Math.max(0, endMs - startMs),
            Math.max(0, to.totalUnlockedBlocks - from.totalUnlockedBlocks),
            Math.max(0, to.ruleBreaks - from.ruleBreaks),
            Math.max(0, to.tokensEarned - from.tokensEarned),
            Math.max(0, to.tokensSpent - from.tokensSpent),
            Math.max(0, to.luckyProcs - from.luckyProcs),
            Math.max(0, to.dungeonCompletions - from.dungeonCompletions),
            Math.max(0, to.slayerKills - from.slayerKills),
            xpGained
        );
    }

    // manual view: live progress mid session, else the last completed one
    public SessionSummary summaryForManualView() {
        if (connected && wasOnHypixel) {
            SessionSummary live = buildSummary(System.currentTimeMillis());
            if (live != null) {
                return live;
            }
        }
        if (lastSummary != null) {
            return lastSummary;
        }
        return buildSummary(System.currentTimeMillis());
    }

    record Snapshot(
        String profileId,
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
