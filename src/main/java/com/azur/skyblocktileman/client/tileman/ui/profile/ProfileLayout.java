package com.azur.skyblocktileman.client.tileman.ui.profile;

import com.azur.skyblocktileman.SkyblockTileman;
import net.minecraft.resources.Identifier;

// Geometry and texture ids for the profile GUI pieces. Mirrors
// tools/gen_profile_textures.py; change both together.
public final class ProfileLayout {

    public static final int PANEL_W = 126;
    public static final int PANEL_H = 50;
    public static final int BTN = 18;
    public static final int ICON = 9;

    public static final Identifier PANEL = SkyblockTileman.id(
        "textures/gui/profile/panel.png"
    );
    public static final Identifier BTN_PLATE = SkyblockTileman.id(
        "textures/gui/profile/btn.png"
    );
    public static final Identifier BTN_SELECTED = SkyblockTileman.id(
        "textures/gui/profile/btn_sel.png"
    );

    private ProfileLayout() {}
}
