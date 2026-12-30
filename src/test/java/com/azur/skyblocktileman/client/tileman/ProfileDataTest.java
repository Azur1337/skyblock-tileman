package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

// Save-integrity guards on the per-profile POJO. ProfileData is pure, so
// these run without a game runtime.
class ProfileDataTest {

    @Test
    void setSkillXpClampsNegativeTotals() {
        ProfileData profile = new ProfileData();
        profile.setSkillXp("Farming", -500);
        assertEquals(0, profile.getSkillXp("Farming"));
        profile.setSkillXp("Farming", 1234);
        assertEquals(1234, profile.getSkillXp("Farming"));
    }

    @Test
    void offTileAndAwardedXpAreSeparateCounters() {
        ProfileData profile = new ProfileData();
        profile.addOffTileXp("Farming", 300);
        profile.addOffTileXp("Farming", 200);
        profile.addAwardedXp("Farming", 100);
        assertEquals(500, profile.getOffTileXp("Farming"));
        assertEquals(100, profile.getAwardedXp("Farming"));
        assertEquals(0, profile.getOffTileXp("Mining"));
        assertEquals(0, profile.getAwardedXp("Mining"));
    }

    @Test
    void backfillAwardsLegacyTotalsOnce() {
        ProfileData profile = new ProfileData();
        profile.setSkillXp("Farming", 5000);
        profile.setSkillXp("Mining", 0);

        assertTrue(profile.backfillAwardedXp());
        assertEquals(5000, profile.getAwardedXp("Farming"));
        assertEquals(0, profile.getAwardedXp("Mining"));

        // idempotent: a second pass changes nothing
        assertFalse(profile.backfillAwardedXp());
        assertEquals(5000, profile.getAwardedXp("Farming"));
    }

    @Test
    void backfillDoesNotOverwriteExistingAwarded() {
        ProfileData profile = new ProfileData();
        profile.setSkillXp("Farming", 5000);
        profile.addAwardedXp("Farming", 2000);
        profile.backfillAwardedXp();
        assertEquals(2000, profile.getAwardedXp("Farming"));
    }

    @Test
    void tokenPoolClampsAtZero() {
        ProfileData profile = new ProfileData();
        profile.setTokenPool("Farming", -100);
        assertEquals(0, profile.getTokenPool("Farming"));
        profile.setTokenPool("Farming", 250);
        assertEquals(250, profile.getTokenPool("Farming"));
    }

    @Test
    void tokensSpentNeverGoesNegative() {
        ProfileData profile = new ProfileData();
        profile.addTokensSpent(3);
        profile.addTokensSpent(-10);
        assertEquals(0, profile.getTokensSpent());
    }

    @Test
    void tokensEarnedAccumulates() {
        ProfileData profile = new ProfileData();
        profile.addTokensEarned(5);
        profile.addTokensEarned(2);
        assertEquals(7, profile.getTokensEarned());
    }
}
