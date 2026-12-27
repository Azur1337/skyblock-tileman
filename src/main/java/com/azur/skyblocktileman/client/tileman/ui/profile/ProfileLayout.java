package com.azur.skyblocktileman.client.tileman.ui.profile;

// Geometry of textures/gui/profile/device.png. Mirrors tools/gen_profile_textures.py;
// change both together. Plain ints: no rect type needed for four fixed regions.
public final class ProfileLayout {

    public static final int DEVICE_W = 300;
    public static final int DEVICE_H = 236;

    // name plate on the screen, text is drawn over it by the screen
    public static final int BANNER_X = 92;
    public static final int BANNER_Y = 34;
    public static final int BANNER_W = 80;
    public static final int BANNER_H = 16;

    // status row under the banner: icon, then its value to the right
    public static final int STATUS_ICON_Y = 96;
    public static final int[] STATUS_ICON_XS = { 92, 122, 152 };
    public static final int STATUS_VALUE_OFFSET = 18;

    // four page tabs in the right-hand panel
    public static final int TAB_X = 228;
    public static final int TAB_SIZE = 20;
    public static final int[] TAB_YS = { 23, 47, 71, 95 };

    public static final int CLOSE_X = 12;
    public static final int CLOSE_Y = 122;
    public static final int CLOSE_W = 20;
    public static final int CLOSE_H = 20;

    // readout panel at the bottom: stat lines live here
    public static final int CONTENT_X = 20;
    public static final int CONTENT_Y = 152;
    public static final int CONTENT_RIGHT = 280;
    public static final int LINE_HEIGHT = 10;

    public static boolean contains(
        int x,
        int y,
        int rx,
        int ry,
        int rw,
        int rh
    ) {
        return x >= rx && y >= ry && x < rx + rw && y < ry + rh;
    }

    private ProfileLayout() {}
}
