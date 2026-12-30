package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

// Guards the reconciler's two pure computations: the downward anchor floor
// and the grantable ceiling. reconcile() itself reaches TilemanState and
// chat, so only the extracted math is tested here.
class XpReconcilerTest {

    // downward anchor floor (the field fix)

    @Test
    void anchoredXpFloorsAtAwardedWhenApiDipsBelow() {
        // API says 5000 but 8000 already entered the token system: keep 8000
        assertEquals(8000, XpReconciler.anchoredXp(5000, 8000));
    }

    @Test
    void anchoredXpFollowsApiUpward() {
        assertEquals(12000, XpReconciler.anchoredXp(12000, 8000));
    }

    @Test
    void anchoredXpIsIdentityWhenEqual() {
        assertEquals(8000, XpReconciler.anchoredXp(8000, 8000));
    }

    // grantable ceiling

    @Test
    void missedXpSubtractsOffTileXpFromApiTotal() {
        // API 50k, 20k ground off-tile, 10k already awarded:
        // grantable = 50k - 20k = 30k, missed = 30k - 10k = 20k
        assertEquals(
            20_000,
            XpReconciler.missedXp(50_000, 100_000_000, 20_000, 10_000)
        );
    }

    @Test
    void missedXpClampsApiTotalAtSkillCap() {
        // API 50k against a 30k cap, 10k awarded: base is 30k, not 50k
        assertEquals(20_000, XpReconciler.missedXp(50_000, 30_000, 0, 10_000));
    }

    @Test
    void missedXpNeverGrantsBeyondAwarded() {
        // everything in the API total already awarded: nothing missed
        assertEquals(0, XpReconciler.missedXp(10_000, 100_000, 0, 10_000));
        // over-awarded state: negative, and the caller skips on <= 0
        assertTrue(XpReconciler.missedXp(5_000, 100_000, 0, 10_000) <= 0);
    }

    @Test
    void missedXpCombinesCapOffTileAndAwarded() {
        // api 100k, cap 80k, off-tile 30k, awarded 40k:
        // grantable = min(100k, 80k) - 30k = 50k, missed = 50k - 40k = 10k
        assertEquals(
            10_000,
            XpReconciler.missedXp(100_000, 80_000, 30_000, 40_000)
        );
    }

    @Test
    void offTileXpAloneCanZeroOutTheGrant() {
        // API 50k, all of it ground off-tile, nothing awarded: missed 0
        assertEquals(0, XpReconciler.missedXp(50_000, 100_000, 50_000, 0));
    }
}
