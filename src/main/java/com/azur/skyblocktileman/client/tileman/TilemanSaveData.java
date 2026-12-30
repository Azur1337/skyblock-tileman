package com.azur.skyblocktileman.client.tileman;

import java.util.HashMap;
import java.util.Map;

public class TilemanSaveData {

    private final Map<String, ProfileData> profiles = new HashMap<>();

    private String lastActiveProfileId = "unknown";
    private String lastActiveIsland = "unknown";
    private long firstInstallMs = System.currentTimeMillis();
    // 0 means written before save versioning existed
    private int saveVersion = 0;
    // 0 means the first-run wizard was never closed on this install
    private long wizardSeenMs = 0;

    public Map<String, ProfileData> getProfiles() {
        return profiles;
    }

    public ProfileData getOrCreateProfile(String profileId) {
        return profiles.computeIfAbsent(profileId, id -> new ProfileData());
    }

    public long getFirstInstallMs() {
        return firstInstallMs;
    }

    public void setFirstInstallMs(long firstInstallMs) {
        this.firstInstallMs = firstInstallMs;
    }

    public int getSaveVersion() {
        return saveVersion;
    }

    public void setSaveVersion(int saveVersion) {
        this.saveVersion = saveVersion;
    }

    public long getWizardSeenMs() {
        return wizardSeenMs;
    }

    public void setWizardSeenMs(long wizardSeenMs) {
        this.wizardSeenMs = wizardSeenMs;
    }

    public String getLastActiveProfileId() {
        return lastActiveProfileId;
    }

    public void setLastActiveProfileId(String lastActiveProfileId) {
        this.lastActiveProfileId = lastActiveProfileId;
    }

    public String getLastActiveIsland() {
        return lastActiveIsland;
    }

    public void setLastActiveIsland(String lastActiveIsland) {
        this.lastActiveIsland = lastActiveIsland;
    }
}
