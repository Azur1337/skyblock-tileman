package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Guards the pure session diff: per-counter deltas, clamps and profile-change suppression.
class SessionTrackerDiffTest {

    private static SessionTracker.Snapshot snap(
        String profileId,
        int tokensEarned,
        int tokensSpent,
        int ruleBreaks,
        int tiles,
        int lucky,
        int dungeons,
        int slayers,
        Map<String, Long> xp
    ) {
        return new SessionTracker.Snapshot(
            profileId,
            tokensEarned,
            tokensSpent,
            ruleBreaks,
            tiles,
            lucky,
            dungeons,
            slayers,
            xp
        );
    }

    private static Map<String, Long> xp(String skill, long value) {
        Map<String, Long> map = new HashMap<>();
        map.put(skill, value);
        return map;
    }

    @Test
    void deltasAreComputedPerCounter() {
        SessionTracker.Snapshot from = snap(
            "p1",
            100,
            50,
            2,
            10,
            1,
            3,
            2,
            xp("Combat", 1000)
        );
        Map<String, Long> toXp = new HashMap<>();
        toXp.put("Combat", 1500L);
        toXp.put("Farming", 200L);
        SessionTracker.Snapshot to = snap("p1", 180, 75, 5, 14, 4, 4, 5, toXp);

        SessionSummary summary = SessionTracker.diff(from, to, 1000, 4000);

        assertNotNull(summary);
        assertEquals(3000, summary.durationMs());
        assertEquals(4, summary.tilesUnlocked());
        assertEquals(3, summary.ruleBreaks());
        assertEquals(80, summary.tokensEarned());
        assertEquals(25, summary.tokensSpent());
        assertEquals(3, summary.luckyProcs());
        assertEquals(1, summary.dungeonCompletions());
        assertEquals(3, summary.slayerKills());
        assertEquals(500L, summary.skillXpGained().get("Combat").longValue());
        assertEquals(200L, summary.skillXpGained().get("Farming").longValue());
    }

    @Test
    void negativeDeltasClampToZero() {
        SessionTracker.Snapshot from = snap(
            "p1",
            180,
            75,
            5,
            14,
            4,
            4,
            5,
            xp("Combat", 1500)
        );
        SessionTracker.Snapshot to = snap(
            "p1",
            100,
            50,
            2,
            10,
            1,
            3,
            2,
            xp("Combat", 1000)
        );

        SessionSummary summary = SessionTracker.diff(from, to, 0, 1000);

        assertNotNull(summary);
        assertEquals(0, summary.tilesUnlocked());
        assertEquals(0, summary.ruleBreaks());
        assertEquals(0, summary.tokensEarned());
        assertEquals(0, summary.tokensSpent());
        assertEquals(0, summary.luckyProcs());
        assertEquals(0, summary.dungeonCompletions());
        assertEquals(0, summary.slayerKills());
        assertEquals(0L, summary.skillXpGained().get("Combat").longValue());
    }

    @Test
    void durationIsEndMinusStartAndNeverNegative() {
        SessionTracker.Snapshot s = snap(
            "p1",
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            new HashMap<>()
        );

        assertEquals(2500, SessionTracker.diff(s, s, 1000, 3500).durationMs());
        // a clock jump backwards must not produce a negative duration
        assertEquals(0, SessionTracker.diff(s, s, 5000, 4000).durationMs());
    }

    @Test
    void missingSkillKeyUsesZeroBaseline() {
        SessionTracker.Snapshot from = snap(
            "p1",
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            new HashMap<>()
        );
        SessionTracker.Snapshot to = snap(
            "p1",
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            xp("Mining", 50)
        );

        SessionSummary summary = SessionTracker.diff(from, to, 0, 1000);

        assertNotNull(summary);
        assertEquals(50L, summary.skillXpGained().get("Mining").longValue());
    }

    @Test
    void profileChangeMidSessionSuppressesSummary() {
        SessionTracker.Snapshot from = snap(
            "old-profile",
            100,
            0,
            0,
            0,
            0,
            0,
            0,
            new HashMap<>()
        );
        SessionTracker.Snapshot to = snap(
            "new-profile",
            500,
            0,
            0,
            0,
            0,
            0,
            0,
            new HashMap<>()
        );

        assertNull(SessionTracker.diff(from, to, 0, 1000));
    }

    @Test
    void unknownBaselineStaysBestEffort() {
        // a fresh install snapshots before detection, so "unknown" stays best-effort
        SessionTracker.Snapshot from = snap(
            "unknown",
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            new HashMap<>()
        );
        SessionTracker.Snapshot to = snap(
            "real-profile",
            42,
            7,
            1,
            3,
            0,
            0,
            1,
            xp("Fishing", 90)
        );

        SessionSummary summary = SessionTracker.diff(from, to, 0, 1000);

        assertNotNull(summary);
        assertEquals(42, summary.tokensEarned());
        assertEquals(7, summary.tokensSpent());
        assertEquals(1, summary.ruleBreaks());
        assertEquals(3, summary.tilesUnlocked());
        assertEquals(1, summary.slayerKills());
        assertEquals(90L, summary.skillXpGained().get("Fishing").longValue());
    }
}
