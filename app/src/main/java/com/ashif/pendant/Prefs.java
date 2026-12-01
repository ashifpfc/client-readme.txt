package com.ashif.pendant;

import android.content.Context;
import android.content.SharedPreferences;

/** Single place where every setting is stored and read from. */
public final class Prefs {

    public static final String FILE = "pendant_prefs";

    // Master
    public static final String K_ENABLED = "enabled";

    // Content
    public static final String K_MODE = "mode";
    public static final String K_NAME = "name";
    public static final String K_FONT = "font";
    public static final String K_TEXT_COLOR = "text_color";
    public static final String K_TEXT_SIZE = "text_size";
    public static final String K_PILL_COLOR = "pill_color";
    public static final String K_PILL_ALPHA = "pill_alpha";
    public static final String K_IMG_SHAPE = "img_shape";
    public static final String K_IMG_SIZE = "img_size";
    public static final String K_BORDER = "border";
    public static final String K_STRING_COLOR = "string_color";

    // Geometry
    public static final String K_OFF_X = "off_x";
    public static final String K_OFF_Y = "off_y";
    public static final String K_STRING_LEN = "string_len";
    public static final String K_SCALE = "scale";

    // Motion
    public static final String K_SWAY = "sway";
    public static final String K_SENS = "sens";

    // Mode values
    public static final int MODE_TEXT = 0;
    public static final int MODE_IMAGE = 1;

    public static final int SHAPE_CIRCLE = 0;
    public static final int SHAPE_PILL = 1;

    public static final int SWAY_OFF = 0;
    public static final int SWAY_IDLE = 1;
    public static final int SWAY_MOTION = 2;

    /** Y offset value meaning "work it out from the screen cut-out". */
    public static final int Y_AUTO = -1;

    public static final String IMAGE_FILE = "pendant_image.png";

    private Prefs() {
    }

    public static SharedPreferences get(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- typed readers with sensible defaults ----

    public static boolean enabled(Context c) {
        return get(c).getBoolean(K_ENABLED, false);
    }

    public static int mode(Context c) {
        return get(c).getInt(K_MODE, MODE_TEXT);
    }

    public static String name(Context c) {
        String s = get(c).getString(K_NAME, "Ashif Rizve");
        return s == null ? "" : s;
    }

    public static int font(Context c) {
        return get(c).getInt(K_FONT, 1);
    }

    public static int textColor(Context c) {
        return get(c).getInt(K_TEXT_COLOR, 0xFFFFFFFF);
    }

    /** Text size in dp. */
    public static int textSize(Context c) {
        return get(c).getInt(K_TEXT_SIZE, 10);
    }

    public static int pillColor(Context c) {
        return get(c).getInt(K_PILL_COLOR, 0xFF14161A);
    }

    /** 0..255 */
    public static int pillAlpha(Context c) {
        return get(c).getInt(K_PILL_ALPHA, 225);
    }

    public static int imgShape(Context c) {
        return get(c).getInt(K_IMG_SHAPE, SHAPE_CIRCLE);
    }

    /** Badge height in dp for image mode. */
    public static int imgSize(Context c) {
        return get(c).getInt(K_IMG_SIZE, 26);
    }

    public static boolean border(Context c) {
        return get(c).getBoolean(K_BORDER, true);
    }

    public static int stringColor(Context c) {
        return get(c).getInt(K_STRING_COLOR, 0xFFB9BDC6);
    }

    /** Horizontal nudge in dp, positive moves right. */
    public static int offX(Context c) {
        return get(c).getInt(K_OFF_X, 0);
    }

    /** Distance in dp from the very top of the screen to the string's top. */
    public static int offY(Context c) {
        return get(c).getInt(K_OFF_Y, Y_AUTO);
    }

    /** String length in dp. */
    public static int stringLen(Context c) {
        return get(c).getInt(K_STRING_LEN, 14);
    }

    /** Overall scale, stored as percent (50..200). */
    public static int scalePercent(Context c) {
        return get(c).getInt(K_SCALE, 100);
    }

    public static int sway(Context c) {
        return get(c).getInt(K_SWAY, SWAY_MOTION);
    }

    /** Swing sensitivity as percent (0..200). */
    public static int sensitivity(Context c) {
        return get(c).getInt(K_SENS, 100);
    }
}
