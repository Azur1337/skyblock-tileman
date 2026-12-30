package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Guards the token band table and the max-yield normalization. Runs without
// any Minecraft or Fabric runtime: TokenEconomy is pure by design.
class TokenEconomyTest {

    @Test
    void bandCostsMatchDesignTable() {
        assertEquals(6, TokenEconomy.bandCount());
        assertEquals(100, TokenEconomy.baseBandCost(0));
        assertEquals(800, TokenEconomy.baseBandCost(1));
        assertEquals(3100, TokenEconomy.baseBandCost(2));
        assertEquals(4800, TokenEconomy.baseBandCost(3));
        assertEquals(6200, TokenEconomy.baseBandCost(4));
        assertEquals(8500, TokenEconomy.baseBandCost(5));
    }

    @Test
    void bandCostsAreNonDecreasing() {
        assertTrue(TokenEconomy.bandCount() >= 2, "band table collapsed");
        for (int band = 1; band < TokenEconomy.bandCount(); band++) {
            assertTrue(
                TokenEconomy.baseBandCost(band) >=
                    TokenEconomy.baseBandCost(band - 1),
                "band " + band + " is cheaper than band " + (band - 1)
            );
        }
    }

    @Test
    void minTokenCostStaysBelowEveryBandCost() {
        for (int band = 0; band < TokenEconomy.bandCount(); band++) {
            assertTrue(
                TokenEconomy.baseBandCost(band) > TokenEconomy.MIN_TOKEN_COST,
                "band " + band + " at or below the token cost floor"
            );
        }
    }

    @ParameterizedTest
    @CsvSource({
        "0, 0",
        "9, 0",
        "10, 1",
        "19, 1",
        "20, 2",
        "30, 3",
        "40, 4",
        "50, 5",
        "54, 5",
        "59, 5",
        "60, 5",
        "100, 5"
    })
    void bandForLevelMapsLevelToBandAndClamps(int level, int expectedBand) {
        assertEquals(expectedBand, TokenEconomy.bandForLevel(level));
    }

    @Test
    void tokensAtMaxYieldMatchesNormalizationTarget() {
        long total = TokenEconomy.tokensAtMaxYield();
        // hand-computed from the band table and the XP curve:
        // Combat/Mining/Farming (60) 18232 each + Foraging (54) 13820 + Fishing (50) 11585
        assertEquals(80101L, total);
        // documented normalization: ~80.5k tokens across the five token skills
        assertTrue(
            total > 78_000 && total < 82_500,
            "normalization drifted out of the ~80.5k band: " + total
        );
    }
}
