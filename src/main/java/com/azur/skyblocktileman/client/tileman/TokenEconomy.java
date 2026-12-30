package com.azur.skyblocktileman.client.tileman;

// Pure token economy math: band costs and the max-yield normalization.
// No Minecraft, no FabricLoader, no Balance, so tests load this class directly.

public final class TokenEconomy {

    // token cost per skill-level band (level / 10), sqrt-scaled; balance.json can override
    private static final int[] TOKEN_BAND_COSTS = {
        100, // levels 0-10
        800, // levels 10-20
        3100, // levels 20-30
        4800, // levels 30-40
        6200, // levels 40-50
        8500, // levels 50-60
    };

    // token cost never drops below this, even with Efficient Scaling or a bad balance.json
    public static final int MIN_TOKEN_COST = 50;
    public static final int LEVELS_PER_BAND = 10;

    private TokenEconomy() {}

    public static int bandCount() {
        return TOKEN_BAND_COSTS.length;
    }

    // hardcoded default for a band, before any balance.json override
    public static int baseBandCost(int band) {
        return TOKEN_BAND_COSTS[band];
    }

    public static int bandForLevel(int level) {
        return Math.min(level / LEVELS_PER_BAND, TOKEN_BAND_COSTS.length - 1);
    }

    // tokens the five token skills yield grinding 0 -> max level. Integer
    // division per band mirrors the onXpGained pool loop.
    // Normalization target is ~80.5k tokens; a band-cost edit moves this.
    public static long tokensAtMaxYield() {
        long total = 0;
        for (String skill : SkillXpParser.tokenSkills()) {
            int maxLevel = SkillXpParser.maxLevel(skill);
            for (int band = 0; band < bandCount(); band++) {
                int from = band * LEVELS_PER_BAND;
                int to = Math.min(from + LEVELS_PER_BAND, maxLevel);
                if (to <= from) {
                    continue;
                }
                long bandXp =
                    SkillXpParser.cumulativeXpAt(to) -
                    SkillXpParser.cumulativeXpAt(from);
                total += bandXp / baseBandCost(band);
            }
        }
        return total;
    }
}
