package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.SkyblockTileman;
import net.minecraft.resources.Identifier;

// Geometry and texture ids for the profile GUI pieces. Mirrors
// tools/gen_profile_textures.py; change both together.
public final class ProfileLayout {

    public static final int PANEL_W = 126;
    public static final int PANEL_H = 50;
    public static final int STATS_W = 200;
    public static final int STATS_H = 64;
    public static final int BTN = 18;
    public static final int SLOT = 18;
    public static final int ICON = 9;

    // whole-device stack height: title 14 + panel 50 + buttons 18 + stats 64 +
    // inventory 72 plus gaps
    public static final int STACK_H = 234;

    public static final Identifier PANEL = SkyblockTileman.id(
        "textures/gui/profile/panel.png"
    );
    public static final Identifier STATS_PANEL = SkyblockTileman.id(
        "textures/gui/profile/stats_panel.png"
    );
    public static final Identifier SLOT_CELL = SkyblockTileman.id(
        "textures/gui/profile/slot.png"
    );
    public static final Identifier BTN_PLATE = SkyblockTileman.id(
        "textures/gui/profile/btn.png"
    );
    public static final Identifier BTN_SELECTED = SkyblockTileman.id(
        "textures/gui/profile/btn_sel.png"
    );

    private ProfileLayout() {}
}
