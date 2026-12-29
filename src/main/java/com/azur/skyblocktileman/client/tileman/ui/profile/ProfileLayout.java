package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.SkyblockTileman;
import net.minecraft.resources.Identifier;

// Geometry and texture ids for the profile GUI pieces. Mirrors
// tools/gen_profile_textures.py; change both together.
public final class ProfileLayout {

    // outer chassis width; the banner fills the inventory column height
    public static final int FRAME_W = 176;
    public static final int PANEL_W = 160;
    public static final int PANEL_H = 50;
    public static final int BTN = 18;
    public static final int ICON = 12;

    public static final Identifier BTN_PLATE = SkyblockTileman.id(
        "textures/gui/profile/btn.png"
    );
    public static final Identifier BTN_SELECTED = SkyblockTileman.id(
        "textures/gui/profile/btn_sel.png"
    );

    private ProfileLayout() {}
}
