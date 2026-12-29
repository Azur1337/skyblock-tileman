package com.azur.tilemandevtools;

import com.google.common.collect.Multimap;
import com.mojang.authlib.properties.Property;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;

// Debug-only utilities for Tileman development. Installed next to the main mod
// in test instances only; never part of a player-facing release.
public class TilemanDevTools implements ClientModInitializer {

    private static boolean dumpArmed;
    private static Object lastDumpedScreen;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register(
            (dispatcher, registryAccess) ->
                dispatcher.register(
                    ClientCommands.literal("devtools").then(
                        ClientCommands.literal("dumpheads")
                            .executes(context -> dumpHeads())
                            .then(
                                ClientCommands.literal("arm").executes(
                                    context -> {
                                        dumpArmed = true;
                                        lastDumpedScreen = null;
                                        info(
                                            "armed: open any chest menu to dump its heads"
                                        );
                                        return 1;
                                    }
                                )
                            )
                            .then(
                                ClientCommands.literal("off").executes(
                                    context -> {
                                        dumpArmed = false;
                                        lastDumpedScreen = null;
                                        info("disarmed");
                                        return 1;
                                    }
                                )
                            )
                    )
                )
        );

        // chat cannot open over a chest GUI, so arming watches for the next
        // container screen and dumps it the moment it appears
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (
                !dumpArmed ||
                !(client.gui.screen() instanceof
                    AbstractContainerScreen<?> container)
            ) {
                return;
            }
            if (client.gui.screen() == lastDumpedScreen) {
                return;
            }
            lastDumpedScreen = client.gui.screen();
            dumpHeadsFrom(container.getMenu().getItems());
        });
    }

    private static int dumpHeads() {
        Minecraft client = Minecraft.getInstance();
        if (
            client.gui.screen() instanceof
                AbstractContainerScreen<?> container &&
            client.player != null
        ) {
            dumpHeadsFrom(container.getMenu().getItems());
            return 1;
        }
        info("no container menu open");
        return 0;
    }

    private static void dumpHeadsFrom(List<ItemStack> items) {
        StringBuilder fileLines = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            ResolvableProfile head = stack.get(DataComponents.PROFILE);
            if (head == null) {
                continue;
            }
            String value = textureId(head);
            String line =
                "[devtools] slot " +
                i +
                " '" +
                stack.getHoverName().getString() +
                "' " +
                value;
            info(line.substring("[devtools] ".length()));
            fileLines.append(line).append('\n');
        }
        if (fileLines.length() == 0) {
            info("no player heads in this menu");
            return;
        }
        try {
            Path path = FabricLoader.getInstance()
                .getConfigDir()
                .resolve("tileman")
                .resolve("head_dump.txt");
            Files.createDirectories(path.getParent());
            Files.writeString(
                path,
                fileLines.toString(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
            );
            info("appended to config/tileman/head_dump.txt");
        } catch (IOException e) {
            info("could not write dump file: " + e);
        }
    }

    // resolved skins expose the patch directly; unresolved ones (what servers
    // send) keep the base64 texture property on the partial profile instead
    private static String textureId(ResolvableProfile head) {
        var body = head.skinPatch().body();
        if (body.isPresent()) {
            return body.get().id().toString();
        }
        var profile = head.partialProfile();
        if (profile == null || profile.properties() == null) {
            return "<no texture>";
        }
        Multimap<String, Property> properties = (Multimap<
            String,
            Property
        >) profile.properties();
        Collection<Property> textures = properties.get("textures");
        if (textures.isEmpty()) {
            return "<no texture property>";
        }
        String json = new String(
            Base64.getDecoder().decode(textures.iterator().next().value()),
            StandardCharsets.UTF_8
        );
        String marker = "textures.minecraft.net/texture/";
        int start = json.indexOf(marker);
        if (start < 0) {
            return json;
        }
        start += marker.length();
        int end = json.indexOf('"', start);
        return json.substring(start, end < 0 ? json.length() : end);
    }

    private static void info(String message) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendSystemMessage(
                Component.literal("[devtools] " + message)
            );
        }
    }
}
