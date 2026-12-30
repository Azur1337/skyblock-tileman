package com.azur.skyblocktileman.client.tileman;

import com.azur.skyblocktileman.client.tileman.milestone.MilestoneTracker;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SkillXpParser {

    private static final Pattern SKILL_XP_ABSOLUTE_PATTERN = Pattern.compile(
        "\\+([0-9,]+(?:\\.[0-9]+)?) (Farming|Mining|Combat|Foraging|Fishing|Enchanting|Alchemy|Carpentry|Runecrafting|Social|Taming|Hunting) \\(([0-9,.]+[kKmMbB]?)/([0-9,.]+[kKmMbB]?)\\)"
    );

    private static final Pattern SKILL_XP_PERCENT_PATTERN = Pattern.compile(
        "\\+([0-9,]+(?:\\.[0-9]+)?) (Farming|Mining|Combat|Foraging|Fishing|Enchanting|Alchemy|Carpentry|Runecrafting|Social|Taming|Hunting) \\(([0-9.]+)%\\)"
    );

    private static final Set<String> TOKEN_SKILLS = Set.of(
        "Combat",
        "Mining",
        "Foraging",
        "Farming",
        "Fishing"
    );

    private static final Map<String, Integer> SKILL_MAX_LEVELS = Map.ofEntries(
        Map.entry("Combat", 60),
        Map.entry("Mining", 60),
        Map.entry("Farming", 60),
        Map.entry("Foraging", 54),
        Map.entry("Fishing", 50),
        Map.entry("Enchanting", 60),
        Map.entry("Alchemy", 50),
        Map.entry("Carpentry", 50),
        Map.entry("Taming", 60),
        Map.entry("Runecrafting", 25),
        Map.entry("Social", 25)
    );

    // max level assumed for skills missing from SKILL_MAX_LEVELS
    private static final int DEFAULT_MAX_SKILL_LEVEL = 60;

    private static final long[] XP_REQUIRED = {
        0L, // 0
        50L, // 1
        125L, // 2
        200L, // 3
        300L, // 4
        500L, // 5
        750L, // 6
        1_000L, // 7
        1_500L, // 8
        2_000L, // 9
        3_500L, // 10
        5_000L, // 11
        7_500L, // 12
        10_000L, // 13
        15_000L, // 14
        20_000L, // 15
        30_000L, // 16
        50_000L, // 17
        75_000L, // 18
        100_000L, // 19
        200_000L, // 20
        300_000L, // 21
        400_000L, // 22
        500_000L, // 23
        600_000L, // 24
        700_000L, // 25
        800_000L, // 26
        900_000L, // 27
        1_000_000L, // 28
        1_100_000L, // 29
        1_200_000L, // 30
        1_300_000L, // 31
        1_400_000L, // 32
        1_500_000L, // 33
        1_600_000L, // 34
        1_700_000L, // 35
        1_800_000L, // 36
        1_900_000L, // 37
        2_000_000L, // 38
        2_100_000L, // 39
        2_200_000L, // 40
        2_300_000L, // 41
        2_400_000L, // 42
        2_500_000L, // 43
        2_600_000L, // 44
        2_750_000L, // 45
        2_900_000L, // 46
        3_100_000L, // 47
        3_400_000L, // 48
        3_700_000L, // 49
        4_000_000L, // 50
        4_300_000L, // 51
        4_600_000L, // 52
        4_900_000L, // 53
        5_200_000L, // 54
        5_500_000L, // 55
        5_800_000L, // 56
        6_100_000L, // 57
        6_400_000L, // 58
        6_700_000L, // 59
        7_000_000L, // 60
    };

    private static final long[] CUMULATIVE_XP;

    static {
        CUMULATIVE_XP = new long[XP_REQUIRED.length];
        CUMULATIVE_XP[0] = 0;
        for (int i = 1; i < XP_REQUIRED.length; i++) {
            CUMULATIVE_XP[i] = CUMULATIVE_XP[i - 1] + XP_REQUIRED[i];
        }
        // a max level beyond the table would silently clamp cumulativeXpAt
        // and render full bars with zero denominators; fail at load instead
        for (Map.Entry<String, Integer> entry : SKILL_MAX_LEVELS.entrySet()) {
            if (entry.getValue() >= CUMULATIVE_XP.length) {
                throw new IllegalStateException(
                    "XP table too short for skill " + entry.getKey()
                );
            }
        }
        if (DEFAULT_MAX_SKILL_LEVEL >= CUMULATIVE_XP.length) {
            throw new IllegalStateException(
                "XP table too short for the default max level"
            );
        }
    }

    private static final Map<Long, Integer> NEEDED_TO_LEVEL = new HashMap<>();

    static {
        for (int i = 1; i < XP_REQUIRED.length; i++) {
            NEEDED_TO_LEVEL.put(XP_REQUIRED[i], i);
        }
    }

    private SkillXpParser() {}

    public static int getLevelForXp(long totalXp) {
        for (int i = CUMULATIVE_XP.length - 1; i >= 0; i--) {
            if (totalXp >= CUMULATIVE_XP[i]) {
                return i;
            }
        }
        return 0;
    }

    public static long cumulativeXpAt(int level) {
        return CUMULATIVE_XP[
            Math.max(0, Math.min(level, CUMULATIVE_XP.length - 1))
        ];
    }

    public static int maxLevel(String skill) {
        return SKILL_MAX_LEVELS.getOrDefault(skill, DEFAULT_MAX_SKILL_LEVEL);
    }

    public static Set<String> tokenSkills() {
        return TOKEN_SKILLS;
    }

    public static void parse(String text) {
        if (!TilemanState.getInstance().isTilemanActive()) {
            return;
        }

        Matcher absoluteMatcher = SKILL_XP_ABSOLUTE_PATTERN.matcher(text);
        while (absoluteMatcher.find()) {
            try {
                long xpGainedFromBar = parseXpNumber(absoluteMatcher.group(1));
                String skill = absoluteMatcher.group(2);
                long current = parseXpNumber(absoluteMatcher.group(3));
                long needed = parseXpNumber(absoluteMatcher.group(4));

                if (!TOKEN_SKILLS.contains(skill)) {
                    continue;
                }

                long totalXp;
                int level;

                if (needed == 0) {
                    // needed == 0 means max level, where current is overflow XP past the cap
                    int maxLevel = SKILL_MAX_LEVELS.getOrDefault(
                        skill,
                        DEFAULT_MAX_SKILL_LEVEL
                    );
                    level = maxLevel;
                    totalXp = CUMULATIVE_XP[maxLevel] + current;

                    TilemanState state = TilemanState.getInstance();
                    long oldXp = state.getSkillXp(skill);

                    if (oldXp == 0) {
                        state.setSkillXp(skill, totalXp);
                        TilemanLog.debug(
                            DebugCategory.TOKENS,
                            "Initial {} XP baseline at max level set to {} (overflow: {})",
                            skill,
                            totalXp,
                            current
                        );
                        processDirectXpGain(skill, xpGainedFromBar);
                        continue;
                    }
                } else {
                    int detectedLevel = levelForNeeded(needed);
                    if (detectedLevel < 0) {
                        TilemanLog.debug(
                            DebugCategory.ACTION_BAR,
                            "Unknown XP requirement {} for {}, skipping",
                            needed,
                            skill
                        );
                        continue;
                    }
                    level = detectedLevel;
                    totalXp = CUMULATIVE_XP[level] + current;
                }

                processXpUpdate(
                    skill,
                    totalXp,
                    level,
                    current,
                    needed,
                    xpGainedFromBar
                );
            } catch (NumberFormatException ignored) {}
        }

        Matcher percentMatcher = SKILL_XP_PERCENT_PATTERN.matcher(text);
        while (percentMatcher.find()) {
            try {
                long xpGainedFromBar = parseXpNumber(percentMatcher.group(1));
                String skill = percentMatcher.group(2);
                double percent = Double.parseDouble(percentMatcher.group(3));

                if (!TOKEN_SKILLS.contains(skill)) {
                    continue;
                }

                TilemanState state = TilemanState.getInstance();
                long storedXp = state.getSkillXp(skill);

                if (storedXp == 0) {
                    TilemanLog.debug(
                        DebugCategory.ACTION_BAR,
                        "No stored XP for {}, using direct XP gain from actionbar: +{}",
                        skill,
                        xpGainedFromBar
                    );
                    processDirectXpGain(skill, xpGainedFromBar);
                    continue;
                }

                int level = getLevelForXp(storedXp);
                if (level >= XP_REQUIRED.length - 1) {
                    processDirectXpGain(skill, xpGainedFromBar);
                    continue;
                }

                long xpForNextLevel = XP_REQUIRED[level + 1];
                long currentInLevel = (long) ((percent / 100.0) *
                    xpForNextLevel);
                long totalXp = CUMULATIVE_XP[level] + currentInLevel;

                processXpUpdate(
                    skill,
                    totalXp,
                    level,
                    currentInLevel,
                    xpForNextLevel,
                    xpGainedFromBar
                );
            } catch (NumberFormatException ignored) {}
        }
    }

    // max reasonable xp gain per actionbar update when we have existing baseline
    private static final long DEFAULT_MAX_REASONABLE_XP_GAIN = 100_000;

    public static long maxReasonableXpGain() {
        return Balance.getLong(
            "xp.max_reasonable_gain",
            DEFAULT_MAX_REASONABLE_XP_GAIN,
            1000
        );
    }

    private static long skillXpCap(String skill) {
        int maxLevel = SKILL_MAX_LEVELS.getOrDefault(
            skill,
            DEFAULT_MAX_SKILL_LEVEL
        );
        return CUMULATIVE_XP[maxLevel];
    }

    public static boolean isTokenSkill(String skill) {
        return TOKEN_SKILLS.contains(skill);
    }

    public static long maxXPFor(String skill) {
        return skillXpCap(skill);
    }

    // needed is the next level cost; the player is one below it.
    // -1 when the requirement is not in the XP table.
    public static int levelForNeeded(long needed) {
        Integer detected = NEEDED_TO_LEVEL.get(needed);
        return detected == null ? -1 : detected - 1;
    }

    // Outcome of the actionbar gain policy. Pure so the economy guards
    // (baseline seeding, reasonableness bound, max-level cap) are testable
    // without a game runtime.
    public record XpGainDecision(Kind kind, long creditXp, long observedGain) {
        public enum Kind {
            NO_GAIN,
            SEED_BASELINE,
            UNREASONABLE,
            AWARD,
        }
    }

    public static XpGainDecision decideGain(
        String skill,
        long oldXp,
        long totalXp,
        long visibleGain,
        long maxReasonableGain
    ) {
        if (totalXp <= oldXp) {
            return new XpGainDecision(XpGainDecision.Kind.NO_GAIN, 0, 0);
        }
        long cap = skillXpCap(skill);
        long observedGain = Math.min(totalXp, cap) - Math.min(oldXp, cap);
        // first sight of a skill seeds the baseline and credits only the drop
        if (oldXp == 0) {
            return new XpGainDecision(
                XpGainDecision.Kind.SEED_BASELINE,
                visibleGain,
                observedGain
            );
        }
        if (observedGain > maxReasonableGain) {
            return new XpGainDecision(
                XpGainDecision.Kind.UNREASONABLE,
                0,
                observedGain
            );
        }
        return new XpGainDecision(
            XpGainDecision.Kind.AWARD,
            observedGain,
            observedGain
        );
    }

    // off-tile XP is counted for the reconciler but never mints tokens
    public static boolean withholdsFromTokens(boolean onUnlockedTile) {
        return !onUnlockedTile;
    }

    // XP beyond a skill's max level earns no tokens
    private static long cappedXp(String skill, long xp) {
        return Math.min(xp, skillXpCap(skill));
    }

    // credits only the visible drop when no absolute baseline is available
    private static void processDirectXpGain(String skill, long xpGained) {
        if (xpGained <= 0 || xpGained > maxReasonableXpGain()) {
            TilemanLog.debug(
                DebugCategory.TOKENS,
                "Skipping direct XP gain for {} (amount: {})",
                skill,
                xpGained
            );
            return;
        }

        TilemanState state = TilemanState.getInstance();
        if (state.getSkillXp(skill) >= skillXpCap(skill)) {
            TilemanLog.debug(
                DebugCategory.TOKENS,
                "Skipping direct XP gain for {} (at max level)",
                skill
            );
            return;
        }

        awardOrWithhold(skill, xpGained);

        TilemanLog.debug(
            DebugCategory.TOKENS,
            "Direct {} XP gain: +{}, tokens: {} available",
            skill,
            xpGained,
            state.getTokens()
        );

        MilestoneTracker.getInstance().onXpGained(skill, xpGained);
    }

    // off-tile XP is counted for the reconciler but does not mint tokens
    private static void awardOrWithhold(String skill, long amount) {
        TilemanState state = TilemanState.getInstance();
        if (
            withholdsFromTokens(
                TilemanPunishmentHandler.isPlayerOnUnlockedTile()
            )
        ) {
            state.addOffTileXp(skill, amount);
            TilemanLog.debug(
                DebugCategory.TOKENS,
                "Withheld {} off-tile {} XP from tokens",
                amount,
                skill
            );
            return;
        }
        state.onXpGained(skill, amount);
    }

    private static void processXpUpdate(
        String skill,
        long totalXp,
        int level,
        long current,
        long needed,
        long visibleGain
    ) {
        TilemanState state = TilemanState.getInstance();
        long oldXp = state.getSkillXp(skill);

        XpGainDecision decision = decideGain(
            skill,
            oldXp,
            totalXp,
            visibleGain,
            maxReasonableXpGain()
        );

        if (decision.kind() == XpGainDecision.Kind.NO_GAIN) {
            return;
        }

        state.setSkillXp(skill, totalXp);

        // first sight of a skill: seed the baseline and credit only the visible drop, not totalXp
        if (decision.kind() == XpGainDecision.Kind.SEED_BASELINE) {
            TilemanLog.debug(
                DebugCategory.TOKENS,
                "Initial {} XP baseline set to {} (level {}), crediting the visible drop only",
                skill,
                totalXp,
                level
            );
            processDirectXpGain(skill, decision.creditXp());
            return;
        }

        if (decision.kind() == XpGainDecision.Kind.UNREASONABLE) {
            TilemanLog.debug(
                DebugCategory.TOKENS,
                "Unusually large XP gain for {} ({} -> {}, +{}), skipping token award",
                skill,
                oldXp,
                totalXp,
                decision.observedGain()
            );
            return;
        }

        awardOrWithhold(skill, decision.creditXp());

        TilemanLog.debug(
            DebugCategory.TOKENS,
            "Detected {} XP: {} -> {} (+{}, level {}, {}/{}, tokens: {} available)",
            skill,
            oldXp,
            totalXp,
            decision.creditXp(),
            level,
            current,
            needed,
            state.getTokens()
        );

        MilestoneTracker.getInstance().onXpGained(skill, decision.creditXp());
    }

    private static long parseXpNumber(String rawText) {
        String cleaned = rawText.replace(",", "").toLowerCase();
        double multiplier = 1;
        if (cleaned.endsWith("k")) {
            multiplier = 1_000;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        } else if (cleaned.endsWith("m")) {
            multiplier = 1_000_000;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        } else if (cleaned.endsWith("b")) {
            multiplier = 1_000_000_000;
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return (long) (Double.parseDouble(cleaned) * multiplier);
    }
}
