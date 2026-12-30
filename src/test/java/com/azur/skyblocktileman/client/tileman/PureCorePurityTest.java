package com.azur.skyblocktileman.client.tileman;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

// Boundary lint for the pure core: the files the economy tests load without a
// game runtime must never import Minecraft or Fabric. A missing file fails the
// gate instead of silently skipping it.
class PureCorePurityTest {

    private static final Path MAIN_ROOT = Path.of(
        "src/main/java/com/azur/skyblocktileman/client/tileman"
    );

    private static final List<Path> PURE_CORE_FILES = List.of(
        MAIN_ROOT.resolve("TokenEconomy.java"),
        MAIN_ROOT.resolve("ProfileData.java"),
        MAIN_ROOT.resolve("SaveMigrations.java"),
        MAIN_ROOT.resolve("TilemanSaveData.java")
    );

    @Test
    void pureCoreFilesExist() {
        for (Path file : PURE_CORE_FILES) {
            assertTrue(
                Files.isRegularFile(file),
                "pure core file missing, gate cannot run: " + file
            );
        }
    }

    @Test
    void pureCoreHasNoMinecraftOrFabricReferences() throws IOException {
        for (Path file : PURE_CORE_FILES) {
            String source = Files.readString(file);
            assertFalse(
                source.contains("net.minecraft"),
                file + " references Minecraft"
            );
            assertFalse(
                source.contains("net.fabricmc"),
                file + " references Fabric"
            );
        }
    }

    @Test
    void tokenEconomyStaysFreeOfWorldAndBalance() throws IOException {
        // TokenEconomy must stay loadable without FabricLoader: no Balance
        // (its static init reaches TilemanState) and no TilemanState itself
        String source = Files.readString(MAIN_ROOT.resolve("TokenEconomy.java"));
        assertFalse(source.contains("Balance."), "TokenEconomy reads Balance");
        assertFalse(
            source.contains("TilemanState"),
            "TokenEconomy references TilemanState"
        );
    }
}
