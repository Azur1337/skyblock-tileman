package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Save round-trip and migration integrity, using the same Gson setup as
// TilemanState. The save graph (ProfileData, ShopData, MilestoneData,
// DungeonData, SlayerData) is plain data, so this runs headless.
class TilemanSaveDataTest {

    private static final Gson GSON = new GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping()
        .create();

    @Test
    void saveRoundTripsThroughDisk(@TempDir Path dir) throws Exception {
        TilemanSaveData data = new TilemanSaveData();
        data.setSaveVersion(SaveMigrations.CURRENT_SAVE_VERSION);
        data.setFirstInstallMs(123456789L);
        data.setLastActiveProfileId("abc123");
        data.setLastActiveIsland("hub");

        ProfileData profile = data.getOrCreateProfile("abc123");
        profile.setTilemanMode(true);
        profile.setSkillXp("Farming", 9925);
        profile.addAwardedXp("Farming", 9925);
        profile.addOffTileXp("Farming", 1200);
        profile.setTokenPool("Farming", 425);
        profile.addTokensEarned(99);
        profile.addTokensSpent(40);
        profile.addRuleBreak();

        Path file = dir.resolve("tileman_data.json");
        Files.writeString(file, GSON.toJson(data));
        TilemanSaveData loaded = GSON.fromJson(
            Files.readString(file),
            TilemanSaveData.class
        );

        assertEquals(
            SaveMigrations.CURRENT_SAVE_VERSION,
            loaded.getSaveVersion()
        );
        assertEquals(123456789L, loaded.getFirstInstallMs());
        assertEquals("abc123", loaded.getLastActiveProfileId());
        assertEquals("hub", loaded.getLastActiveIsland());

        ProfileData back = loaded.getOrCreateProfile("abc123");
        assertEquals(Boolean.TRUE, back.getTilemanMode());
        assertEquals(9925, back.getSkillXp("Farming"));
        assertEquals(9925, back.getAwardedXp("Farming"));
        assertEquals(1200, back.getOffTileXp("Farming"));
        assertEquals(425, back.getTokenPool("Farming"));
        assertEquals(99, back.getTokensEarned());
        assertEquals(40, back.getTokensSpent());
        assertEquals(1, back.getRuleBreaks());
    }

    @Test
    void roundTripIsByteStable() {
        TilemanSaveData data = new TilemanSaveData();
        data.getOrCreateProfile("p1").setSkillXp("Mining", 500);
        String json1 = GSON.toJson(data);
        TilemanSaveData again = GSON.fromJson(json1, TilemanSaveData.class);
        assertEquals(json1, GSON.toJson(again));
    }

    @Test
    void legacySaveMigratesAndPreservesData() {
        // v0 save: no saveVersion field, carries the legacy earned counter
        String legacyJson = """
            {
              "profiles": {
                "old": {
                  "tilemanMode": true,
                  "skillXp": {"Farming": 5000},
                  "lifetimeTokensEarned": 42
                }
              },
              "lastActiveProfileId": "old",
              "firstInstallMs": 111
            }
            """;
        TilemanSaveData data = GSON.fromJson(legacyJson, TilemanSaveData.class);
        assertEquals(0, data.getSaveVersion());

        assertTrue(SaveMigrations.migrate(data));
        assertEquals(SaveMigrations.CURRENT_SAVE_VERSION, data.getSaveVersion());

        ProfileData old = data.getOrCreateProfile("old");
        assertEquals(5000, old.getSkillXp("Farming"));
        // legacy earned tokens migrate into the earned counter on read
        assertEquals(42, old.getTokensEarned());
        // backfill treats legacy totals as awarded, so the reconciler
        // does not re-pay history
        assertTrue(old.backfillAwardedXp());
        assertEquals(5000, old.getAwardedXp("Farming"));
    }

    @Test
    void migrateIsIdempotentAndGuardsNewerVersions() {
        TilemanSaveData data = new TilemanSaveData();
        data.setSaveVersion(SaveMigrations.CURRENT_SAVE_VERSION);
        assertFalse(SaveMigrations.migrate(data));

        data.setSaveVersion(SaveMigrations.CURRENT_SAVE_VERSION + 5);
        assertFalse(SaveMigrations.migrate(data));
        assertEquals(
            SaveMigrations.CURRENT_SAVE_VERSION + 5,
            data.getSaveVersion()
        );
    }

    @Test
    void blankLegacySaveMigrates() {
        TilemanSaveData data = GSON.fromJson("{}", TilemanSaveData.class);
        assertEquals(0, data.getSaveVersion());
        assertTrue(SaveMigrations.migrate(data));
        assertEquals(1, data.getSaveVersion());
    }
}
