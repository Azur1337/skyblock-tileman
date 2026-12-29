package com.azur.skyblocktileman.client.tileman;

// structural save migrations; no Minecraft or Fabric imports so it stays testable

public final class SaveMigrations {

    // bump together with a new step when the save shape changes
    public static final int CURRENT_SAVE_VERSION = 1;

    private SaveMigrations() {}

    // runs every missing step in order; true when the caller should persist
    public static boolean migrate(TilemanSaveData data) {
        int stored = data.getSaveVersion();
        if (stored > CURRENT_SAVE_VERSION) {
            return false;
        }
        int version = stored;
        while (version < CURRENT_SAVE_VERSION) {
            if (version == 0) {
                migrateV0ToV1(data);
            }
            version++;
            data.setSaveVersion(version);
        }
        return version != stored;
    }

    // v0 -> v1 adds the saveVersion field itself; gson defaults cover the rest
    private static void migrateV0ToV1(TilemanSaveData data) {}
}
