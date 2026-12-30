package com.azur.skyblocktileman.client.tileman;

import com.azur.skyblocktileman.client.tileman.dungeon.DungeonTracker;
import com.azur.skyblocktileman.client.tileman.ui.ConfirmScreen;
import com.azur.skyblocktileman.client.tileman.ui.Fmt;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// fetches skill xp baseline from hypixel api on join
public final class TilemanLoginHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
        "TilemanLoginHandler"
    );
    private static final String API_KEY_ENV = "TILEMAN_HYPIXEL_API_KEY";
    private static final String API_KEY_PROP = "tileman.hypixelApiKey";

    private static UUID cachedPlayerUuid;
    private static String cachedApiKey;
    // last profile id we ran a baseline fetch for; island warps re-fire JOIN for the
    // same profile, so we only hit the API when the active profile actually changes
    private static String lastFetchedProfileId = null;
    private static HypixelApiClient.ProfilesResult lastProfilesResult = null;
    private static String promptedProfileId = null;

    private TilemanLoginHandler() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register(TilemanLoginHandler::onJoin);
    }

    public static String getApiKey() {
        return cachedApiKey;
    }

    private static void onJoin(
        ClientPacketListener handler,
        PacketSender sender,
        Minecraft client
    ) {
        TilemanConfig config = TilemanConfig.getInstance();
        if (!config.isEnabled() || !HypixelUtil.isConnectedToHypixel(client)) {
            return;
        }

        String apiKey = resolveApiKey();
        cachedApiKey = apiKey;
        cachedPlayerUuid = handler.getLocalGameProfile().id();
        lastProfilesResult = null;
        promptedProfileId = null;

        if (apiKey == null) {
            TilemanLog.debug(
                DebugCategory.PROFILE,
                "No app API key found (property, env, .env, or bundled), skipping baseline fetch."
            );
            return;
        }

        // one profiles request covers baseline xp, collections and dungeon completions
        fetchBaselineIfNeeded();
    }

    // only refetch on a real profile change: island warps re-fire JOIN and would burn the shared key
    public static void fetchBaselineIfNeeded() {
        String apiKey = cachedApiKey;
        UUID playerUuid = cachedPlayerUuid;
        if (apiKey == null || playerUuid == null) {
            return;
        }
        String activeProfile = TilemanState.getInstance().getActiveProfileId();
        // skip only when the profile is known-decided; an undecided profile must re-fetch,
        // else a reconnect leaves it un-promptable until restart. Awaiting a profile id from
        // chat also forces the fetch: the switch happened, the ID line just got eaten.
        if (
            activeProfile.equals(lastFetchedProfileId) &&
            TilemanState.getInstance().getTilemanMode() != null &&
            !TilemanProfileDetector.isAwaitingProfileId()
        ) {
            return;
        }
        // profile genuinely changed: never serve the previous profile's cached payload
        HypixelApiClient.invalidateCache();
        lastProfilesResult = null;
        Minecraft client = Minecraft.getInstance();
        HypixelApiClient.getProfiles(playerUuid, apiKey, 0).thenAccept(result ->
            client.execute(() -> applyProfilesResult(result))
        );
    }

    // resolution order: jvm property, env var, .env in game dir, .env bundled into the jar
    private static String resolveApiKey() {
        String fromProperty = System.getProperty(API_KEY_PROP);
        if (fromProperty != null && !fromProperty.isBlank()) {
            return fromProperty.trim();
        }
        String fromEnv = System.getenv(API_KEY_ENV);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        String fromFile = readApiKeyFrom(
            FabricLoader.getInstance().getGameDir().resolve(".env")
        );
        if (fromFile != null) {
            return fromFile;
        }
        try (
            InputStream in = TilemanLoginHandler.class.getResourceAsStream(
                "/tileman.env"
            )
        ) {
            if (in != null) {
                return extractApiKey(
                    new String(in.readAllBytes(), StandardCharsets.UTF_8)
                );
            }
        } catch (IOException ignored) {}
        return null;
    }

    private static String readApiKeyFrom(Path file) {
        try {
            if (Files.isRegularFile(file)) {
                return extractApiKey(Files.readString(file));
            }
        } catch (IOException ignored) {}
        return null;
    }

    // minimal dotenv parsing: KEY=VALUE lines, # comments, optional quotes
    private static String extractApiKey(String content) {
        for (String line : content.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int eq = trimmed.indexOf('=');
            if (eq < 0) {
                continue;
            }
            if (!trimmed.substring(0, eq).trim().equals(API_KEY_ENV)) {
                continue;
            }
            String value = trimmed.substring(eq + 1).trim();
            if (
                value.length() >= 2 &&
                ((value.startsWith("\"") && value.endsWith("\"")) ||
                    (value.startsWith("'") && value.endsWith("'")))
            ) {
                value = value.substring(1, value.length() - 1);
            }
            if (!value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static void applyProfilesResult(
        HypixelApiClient.ProfilesResult result
    ) {
        if (!result.success()) {
            LOGGER.warn(
                "Could not fetch Tileman profiles baseline: {}",
                result.errorMessage()
            );
            TilemanChat.warn(
                "Could not fetch Skill XP baseline: " + result.errorMessage()
            );
            return;
        }

        TilemanState state = TilemanState.getInstance();
        // the API's selected profile is authoritative; adopt through the shared idempotent
        // path so a switch survives chat mods eating the switch lines and locraw alike
        TilemanProfileDetector.handleProfileId(
            result.profileId(),
            result.cuteName(),
            "api"
        );
        lastFetchedProfileId = result.profileId();
        lastProfilesResult = result;

        // the opt-in question waits until we know the player is really on Skyblock
        maybeHandleOptIn();

        // stored XP anchoring and drift awards both happen in XpReconciler.reconcile, which
        // the dungeon result path at the end of this method runs for us on the client thread
        TilemanLog.debug(
            DebugCategory.PROFILE,
            "Loaded Tileman baseline: profile {} ({}), total Skill XP = {}, tokens = {}",
            result.cuteName(),
            result.profileId(),
            result.totalSkillXp(),
            state.getTokens()
        );
        if (state.isTilemanActive()) {
            TilemanChat.info(
                "Loaded baseline for profile " +
                    result.cuteName() +
                    ": " +
                    Fmt.xp(result.totalSkillXp()) +
                    " total Skill XP, " +
                    state.getTokens() +
                    " token(s) available."
            );
        }

        DungeonTracker.getInstance().applyProfilesResult(result);
    }

    // true only if the API told us the active profile was created after Tileman was installed
    // opt-in stays open for ten minutes after profile creation; XP earned
    // before that moment is treated like off-tile XP and never awarded
    public static final long OPT_IN_WINDOW_MS = 10L * 60L * 1000L;

    public static boolean canOptInAt(long createdAtMs, long firstInstallMs) {
        return (
            createdAtMs > 0 &&
            createdAtMs >= firstInstallMs &&
            System.currentTimeMillis() - createdAtMs <= OPT_IN_WINDOW_MS
        );
    }

    // called from the baseline fetch and from /locraw Skyblock detection; either may arrive second
    public static void maybeHandleOptIn() {
        if (!TilemanIslandHandler.isInSkyblock()) {
            return;
        }
        HypixelApiClient.ProfilesResult result = lastProfilesResult;
        if (result == null || !result.success()) {
            return;
        }
        TilemanState state = TilemanState.getInstance();
        if (!result.profileId().equals(state.getActiveProfileId())) {
            return;
        }
        state.rememberProfileCreatedAt(result.createdAtMs());
        // one prompt per profile per connection; re-opening would fire onClose on the old screen
        if (result.profileId().equals(promptedProfileId)) {
            return;
        }
        handleOptInDecision(result);
    }

    // Tileman only runs on profiles created after the mod was installed; new ones get asked once
    private static void handleOptInDecision(
        HypixelApiClient.ProfilesResult result
    ) {
        TilemanState state = TilemanState.getInstance();
        if (state.getTilemanMode() != null) {
            return;
        }

        long createdAtMs = result.createdAtMs();
        if (createdAtMs <= 0) {
            TilemanLog.debug(
                DebugCategory.PROFILE,
                "No profile creation date from API, postponing opt-in decision."
            );
            return;
        }

        if (createdAtMs < state.getFirstInstallMs()) {
            state.setTilemanMode(false);
            TilemanChat.warn(
                "Tileman mode is not available on profile " +
                    result.cuteName() +
                    ": it was created before Tileman was installed. No retroactive rewards."
            );
            return;
        }

        if (!canOptInAt(createdAtMs, state.getFirstInstallMs())) {
            state.setTilemanMode(false);
            TilemanLog.debug(
                DebugCategory.PROFILE,
                "Opt-in window closed for {}, declining without prompt.",
                result.cuteName()
            );
            return;
        }

        // only burn the once-per-connection flag when the prompt really shows, not when
        // a missing creation date postpones the decision
        promptedProfileId = result.profileId();
        openOptInPrompt(result);
    }

    // /tileman optin re-asks instead of toggling; eligibility mirrors the auto path
    public static void requestOptInPrompt() {
        if (!TilemanIslandHandler.isInSkyblock()) {
            TilemanChat.warn(
                "The opt-in question needs a live Skyblock session."
            );
            return;
        }
        HypixelApiClient.ProfilesResult result = lastProfilesResult;
        if (result == null || !result.success()) {
            TilemanChat.warn(
                "No profile data from the API yet; join a world and retry."
            );
            return;
        }
        TilemanState state = TilemanState.getInstance();
        if (!result.profileId().equals(state.getActiveProfileId())) {
            TilemanChat.warn(
                "The active profile has no API data yet; retry shortly."
            );
            return;
        }
        if (Minecraft.getInstance().gui.screen() instanceof ConfirmScreen) {
            TilemanChat.warn("Answer or close the open question first.");
            return;
        }
        long createdAtMs = result.createdAtMs();
        if (createdAtMs <= 0) {
            TilemanChat.warn(
                "The API did not report a creation date for this profile."
            );
            return;
        }
        if (createdAtMs < state.getFirstInstallMs()) {
            TilemanChat.warn(
                "Tileman mode is not available on profiles created before the mod was installed."
            );
            return;
        }
        if (
            !canOptInAt(createdAtMs, state.getFirstInstallMs()) &&
            !state.hasProgress()
        ) {
            TilemanChat.warn("The opt-in window for this profile has closed.");
            return;
        }
        promptedProfileId = result.profileId();
        openOptInPrompt(result);
    }

    private static void openOptInPrompt(
        HypixelApiClient.ProfilesResult result
    ) {
        TilemanState state = TilemanState.getInstance();
        String detail =
            state.getTilemanMode() == null
                ? "New profile detected. You may only stand on blocks you unlock with tokens, earned from XP from now on."
                : "You can change the Tileman answer for this profile here.";
        ConfirmScreen.open(
            "Enable Tileman mode?",
            detail,
            () -> {
                boolean alreadyOn = Boolean.TRUE.equals(state.getTilemanMode());
                // XP banked before opting in counts as off-tile XP: never minted
                if (!alreadyOn) {
                    HypixelApiClient.ProfilesResult snap = lastProfilesResult;
                    if (snap != null && snap.skillXp() != null) {
                        for (Map.Entry<String, Long> entry : snap
                            .skillXp()
                            .entrySet()) {
                            state.setSkillXp(entry.getKey(), entry.getValue());
                            state.addOffTileXp(
                                entry.getKey(),
                                entry.getValue()
                            );
                        }
                    } else {
                        // without the snapshot the reconciler would award all API
                        // XP retroactively; make that failure visible
                        TilemanLog.debug(
                            DebugCategory.PROFILE,
                            "Opt-in confirmed without a profiles snapshot; pre-challenge XP cannot be excluded."
                        );
                    }
                }
                state.setTilemanMode(true);
                TilemanChat.info(
                    "Tileman mode enabled for profile " +
                        result.cuteName() +
                        ". Good luck."
                );
            },
            () -> {
                state.setTilemanMode(false);
                TilemanChat.warn(
                    "Tileman mode declined for profile " +
                        result.cuteName() +
                        ". Use /tileman optin to change your mind."
                );
            }
        );
    }
}
