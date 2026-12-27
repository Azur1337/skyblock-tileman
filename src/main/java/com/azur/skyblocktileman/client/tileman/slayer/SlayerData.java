package com.azur.skyblocktileman.client.tileman.slayer;

import com.azur.skyblocktileman.slayer.SlayerBoss;
import com.azur.skyblocktileman.slayer.SlayerTier;
import com.google.gson.annotations.Expose;
import java.util.HashMap;
import java.util.Map;

public class SlayerData {

    private static final SlayerStats NONE = new SlayerStats();

    @Expose
    private Map<String, SlayerStats> stats = new HashMap<>();

    @Expose
    private int currentFlawlessStreak = 0;

    @Expose
    private int bestFlawlessStreak = 0;

    @Expose
    private int totalFlawlessT4Plus = 0;

    /** Read-only: milestone progress polls this, so it must not create entries. */
    public SlayerStats getStats(SlayerBoss boss) {
        if (boss == null) {
            return NONE;
        }
        SlayerStats existing = stats.get(boss.name());
        return existing == null ? NONE : existing;
    }

    private SlayerStats getOrCreateStats(SlayerBoss boss) {
        return stats.computeIfAbsent(boss.name(), k -> new SlayerStats());
    }

    // totals across all bosses, for the profile view
    public int getTotalCompletions() {
        int total = 0;
        for (SlayerStats bossStats : stats.values()) {
            total += bossStats.totalCompletions;
        }
        return total;
    }

    public int getTotalT4PlusKills() {
        int total = 0;
        for (SlayerStats bossStats : stats.values()) {
            total += bossStats.t4PlusKills;
        }
        return total;
    }

    public int getCurrentFlawlessStreak() {
        return currentFlawlessStreak;
    }

    public int getBestFlawlessStreak() {
        return bestFlawlessStreak;
    }

    public int getTotalFlawlessT4Plus() {
        return totalFlawlessT4Plus;
    }

    public void recordFlawlessCompletion(SlayerBoss boss, SlayerTier tier) {
        if (boss == null) {
            return;
        }
        SlayerStats bossStats = getOrCreateStats(boss);
        bossStats.totalCompletions++;

        if (tier.atLeast(SlayerTier.FOUR)) {
            bossStats.t4PlusKills++;
            bossStats.flawlessT4Plus++;
            totalFlawlessT4Plus++;
            currentFlawlessStreak++;
            if (currentFlawlessStreak > bestFlawlessStreak) {
                bestFlawlessStreak = currentFlawlessStreak;
            }
            if (currentFlawlessStreak > bossStats.bestStreak) {
                bossStats.bestStreak = currentFlawlessStreak;
            }
        }
    }

    public void recordFailedQuest() {
        currentFlawlessStreak = 0;
    }

    public void recordTaintedCompletion(SlayerBoss boss, SlayerTier tier) {
        if (boss == null) {
            return;
        }
        SlayerStats bossStats = getOrCreateStats(boss);
        bossStats.totalCompletions++;

        // tainted kills still count toward kill milestones, just not flawless ones
        if (tier.atLeast(SlayerTier.FOUR)) {
            bossStats.t4PlusKills++;
            currentFlawlessStreak = 0;
        }
    }

    public static class SlayerStats {

        @Expose
        public int totalCompletions = 0;

        @Expose
        public int t4PlusKills = 0;

        @Expose
        public int flawlessT4Plus = 0;

        @Expose
        public int bestStreak = 0;
    }
}
