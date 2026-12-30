package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Guards the action-bar gain policy: level mapping, baseline seeding, the
// reasonableness bound, the max-level cap, and off-tile routing. The pure
// helpers run without a game runtime; parse() itself stays untestable here
// because it reaches TilemanState and the punishment handler.
class SkillXpParserTest {

    // needed -> level mapping (the field-fix off-by-one)

    @ParameterizedTest
    @CsvSource({
        "50, 0",
        "3500, 9",
        "200000, 19",
        "7000000, 59"
    })
    void levelForNeededMapsNextLevelCostToOneBelow(long needed, int expected) {
        assertEquals(expected, SkillXpParser.levelForNeeded(needed));
    }

    @Test
    void levelForNeededRejectsUnknownRequirement() {
        assertEquals(-1, SkillXpParser.levelForNeeded(12345));
        assertEquals(-1, SkillXpParser.levelForNeeded(0));
        assertEquals(-1, SkillXpParser.levelForNeeded(7_000_001));
    }

    // gain bounding decision

    @Test
    void decideGainReportsNoGainWhenTotalDoesNotAdvance() {
        assertEquals(
            SkillXpParser.XpGainDecision.Kind.NO_GAIN,
            SkillXpParser.decideGain("Farming", 1000, 1000, 50, 100_000).kind()
        );
        assertEquals(
            SkillXpParser.XpGainDecision.Kind.NO_GAIN,
            SkillXpParser.decideGain("Farming", 1000, 900, 50, 100_000).kind()
        );
    }

    @Test
    void decideGainSeedsBaselineWithVisibleDropOnly() {
        // first sight: oldXp 0, bar shows +50 at (120/200) -> totalXp 120.
        // Credit the visible 50, never the whole 120.
        SkillXpParser.XpGainDecision decision = SkillXpParser.decideGain(
            "Farming",
            0,
            120,
            50,
            100_000
        );
        assertEquals(
            SkillXpParser.XpGainDecision.Kind.SEED_BASELINE,
            decision.kind()
        );
        assertEquals(50, decision.creditXp());
    }

    @Test
    void decideGainSkipsUnreasonableGains() {
        // 199k jump, above the 100k bound
        SkillXpParser.XpGainDecision decision = SkillXpParser.decideGain(
            "Mining",
            1000,
            200_001,
            199_001,
            100_000
        );
        assertEquals(
            SkillXpParser.XpGainDecision.Kind.UNREASONABLE,
            decision.kind()
        );
        assertEquals(0, decision.creditXp());
    }

    @Test
    void decideGainAwardsCappedDeltaWithinBound() {
        SkillXpParser.XpGainDecision decision = SkillXpParser.decideGain(
            "Mining",
            1000,
            1500,
            500,
            100_000
        );
        assertEquals(SkillXpParser.XpGainDecision.Kind.AWARD, decision.kind());
        assertEquals(500, decision.creditXp());
    }

    @Test
    void decideGainCreditsNothingBeyondSkillMaxLevel() {
        // Fishing caps at level 50; XP past the cap must not mint tokens
        long cap = SkillXpParser.maxXPFor("Fishing");
        SkillXpParser.XpGainDecision decision = SkillXpParser.decideGain(
            "Fishing",
            cap - 100,
            cap + 5000,
            5100,
            100_000
        );
        assertEquals(SkillXpParser.XpGainDecision.Kind.AWARD, decision.kind());
        assertEquals(100, decision.creditXp());
    }

    @Test
    void seedCheckPrecedesReasonablenessBound() {
        // baseline seeding happens before the bound; processDirectXpGain
        // re-bounds the visible drop downstream
        SkillXpParser.XpGainDecision decision = SkillXpParser.decideGain(
            "Farming",
            0,
            500_000,
            400_000,
            100_000
        );
        assertEquals(
            SkillXpParser.XpGainDecision.Kind.SEED_BASELINE,
            decision.kind()
        );
        assertEquals(400_000, decision.creditXp());
    }

    // off-tile routing

    @Test
    void offTileXpIsWithheldFromTokens() {
        assertTrue(SkillXpParser.withholdsFromTokens(false));
        assertFalse(SkillXpParser.withholdsFromTokens(true));
    }

    // existing pure helpers, regression guards

    @Test
    void levelForXpRoundTripsTheCumulativeTable() {
        for (int level = 0; level <= 60; level++) {
            assertEquals(
                level,
                SkillXpParser.getLevelForXp(
                    SkillXpParser.cumulativeXpAt(level)
                ),
                "round trip failed at level " + level
            );
        }
    }

    @Test
    void cumulativeXpAtClampsOutOfRangeLevels() {
        assertEquals(0, SkillXpParser.cumulativeXpAt(-5));
        assertEquals(
            SkillXpParser.cumulativeXpAt(60),
            SkillXpParser.cumulativeXpAt(999)
        );
    }

    @Test
    void tokenSkillsAreExactlyTheMainFive() {
        assertEquals(
            Set.of("Combat", "Mining", "Foraging", "Farming", "Fishing"),
            SkillXpParser.tokenSkills()
        );
    }

    @Test
    void maxLevelsMatchDesign() {
        assertEquals(60, SkillXpParser.maxLevel("Combat"));
        assertEquals(60, SkillXpParser.maxLevel("Mining"));
        assertEquals(60, SkillXpParser.maxLevel("Farming"));
        assertEquals(54, SkillXpParser.maxLevel("Foraging"));
        assertEquals(50, SkillXpParser.maxLevel("Fishing"));
        assertEquals(60, SkillXpParser.maxLevel("UnknownSkill"));
    }
}
