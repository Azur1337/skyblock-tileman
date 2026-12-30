package com.azur.skyblocktileman.client.tileman;

import java.util.Map;

// Frozen numbers for one session, diffed by SessionTracker at disconnect. The
// screen renders these values only; it never recomputes economy (UI-DESIGN 9).
public record SessionSummary(
    long durationMs,
    int tilesUnlocked,
    int ruleBreaks,
    int tokensEarned,
    int tokensSpent,
    int luckyProcs,
    int dungeonCompletions,
    int slayerKills,
    Map<String, Long> skillXpGained
) {}
