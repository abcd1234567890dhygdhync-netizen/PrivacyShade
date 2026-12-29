package com.privacyshade.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

public final class Prefs {
    public static final String PREF_NAME = "privacy_shade_prefs";

    public static final int MODE_SIDES = 0;
    public static final int MODE_BAND = 1;
    public static final int MODE_FRAME = 2;
    public static final int MODE_MESH = 3;

    public static final int COLOR_BLACK = 0;
    public static final int COLOR_NAVY = 1;
    public static final int COLOR_SLATE = 2;
    public static final int COLOR_WARM = 3;

    private static final String KEY_MODE = "mode";
    private static final String KEY_OPACITY = "opacity";       // 10..95
    private static final String KEY_WIDTH = "width";           // 8..44 (% each side or half-band)
    private static final String KEY_SOFTNESS = "softness";     // 0..100
    private static final String KEY_BAND_POS = "band_pos";     // 10..90
    private static final String KEY_EXTRA_DIM = "extra_dim";   // 0..55
    private static final String KEY_COLOR_ID = "color_id";     // 0..3
    private static final String KEY_BUBBLE = "show_bubble";
    private static final String KEY_SAFE_TOUCH = "safe_touch";
    private static final String KEY_ACTIVE = "is_active";
    private static final String KEY_PAUSED = "is_paused";
    private static final String KEY_BUBBLE_Y = "bubble_y";
    private static final String KEY_BUBBLE_LEFT = "bubble_left";

    private Prefs() {}

    public static SharedPreferences get(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getMode(Context ctx) {
        return get(ctx).getInt(KEY_MODE, MODE_SIDES);
    }

    public static void setMode(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_MODE, value).apply();
    }

    public static int getOpacity(Context ctx) {
        return get(ctx).getInt(KEY_OPACITY, 78);
    }

    public static void setOpacity(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_OPACITY, clamp(value, 10, 95)).apply();
    }

    public static int getWidth(Context ctx) {
        return get(ctx).getInt(KEY_WIDTH, 28);
    }

    public static void setWidth(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_WIDTH, clamp(value, 8, 44)).apply();
    }

    public static int getSoftness(Context ctx) {
        return get(ctx).getInt(KEY_SOFTNESS, 65);
    }

    public static void setSoftness(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_SOFTNESS, clamp(value, 0, 100)).apply();
    }

    public static int getBandPos(Context ctx) {
        return get(ctx).getInt(KEY_BAND_POS, 52);
    }

    public static void setBandPos(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_BAND_POS, clamp(value, 10, 90)).apply();
    }

    public static int getExtraDim(Context ctx) {
        return get(ctx).getInt(KEY_EXTRA_DIM, 0);
    }

    public static void setExtraDim(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_EXTRA_DIM, clamp(value, 0, 55)).apply();
    }

    public static int getColorId(Context ctx) {
        return get(ctx).getInt(KEY_COLOR_ID, COLOR_BLACK);
    }

    public static void setColorId(Context ctx, int value) {
        get(ctx).edit().putInt(KEY_COLOR_ID, clamp(value, 0, 3)).apply();
    }

    public static int getBaseRgb(int colorId) {
        switch (colorId) {
            case COLOR_NAVY:
                return Color.rgb(6, 12, 26);
            case COLOR_SLATE:
                return Color.rgb(18, 22, 28);
            case COLOR_WARM:
                return Color.rgb(24, 15, 7);
            case COLOR_BLACK:
            default:
                return Color.rgb(0, 0, 0);
        }
    }

    public static boolean isBubbleEnabled(Context ctx) {
        return get(ctx).getBoolean(KEY_BUBBLE, true);
    }

    public static void setBubbleEnabled(Context ctx, boolean value) {
        get(ctx).edit().putBoolean(KEY_BUBBLE, value).apply();
    }

    public static boolean isSafeTouchEnabled(Context ctx) {
        return get(ctx).getBoolean(KEY_SAFE_TOUCH, true);
    }

    public static void setSafeTouchEnabled(Context ctx, boolean value) {
        get(ctx).edit().putBoolean(KEY_SAFE_TOUCH, value).apply();
    }

    public static boolean isActive(Context ctx) {
        return get(ctx).getBoolean(KEY_ACTIVE, false);
    }

    public static void setActive(Context ctx, boolean value) {
        get(ctx).edit().putBoolean(KEY_ACTIVE, value).apply();
    }

    public static boolean isPaused(Context ctx) {
        return get(ctx).getBoolean(KEY_PAUSED, false);
    }

    public static void setPaused(Context ctx, boolean value) {
        get(ctx).edit().putBoolean(KEY_PAUSED, value).apply();
    }

    public static int getBubbleY(Context ctx, int defaultY) {
        return get(ctx).getInt(KEY_BUBBLE_Y, defaultY);
    }

    public static void setBubbleY(Context ctx, int y) {
        get(ctx).edit().putInt(KEY_BUBBLE_Y, y).apply();
    }

    public static boolean isBubbleLeft(Context ctx) {
        return get(ctx).getBoolean(KEY_BUBBLE_LEFT, false);
    }

    public static void setBubbleLeft(Context ctx, boolean left) {
        get(ctx).edit().putBoolean(KEY_BUBBLE_LEFT, left).apply();
    }

    public static void applyPreset(Context ctx, int presetIndex) {
        SharedPreferences.Editor ed = get(ctx).edit();
        switch (presetIndex) {
            case 0: // Transit (مواصلات)
                ed.putInt(KEY_MODE, MODE_SIDES);
                ed.putInt(KEY_OPACITY, 86);
                ed.putInt(KEY_WIDTH, 31);
                ed.putInt(KEY_SOFTNESS, 55);
                ed.putInt(KEY_EXTRA_DIM, 8);
                ed.putInt(KEY_COLOR_ID, COLOR_BLACK);
                break;
            case 1: // Office (مكتب)
                ed.putInt(KEY_MODE, MODE_SIDES);
                ed.putInt(KEY_OPACITY, 62);
                ed.putInt(KEY_WIDTH, 22);
                ed.putInt(KEY_SOFTNESS, 80);
                ed.putInt(KEY_EXTRA_DIM, 0);
                ed.putInt(KEY_COLOR_ID, COLOR_SLATE);
                break;
            case 2: // Night (ليلي)
                ed.putInt(KEY_MODE, MODE_FRAME);
                ed.putInt(KEY_OPACITY, 84);
                ed.putInt(KEY_WIDTH, 26);
                ed.putInt(KEY_SOFTNESS, 90);
                ed.putInt(KEY_EXTRA_DIM, 28);
                ed.putInt(KEY_COLOR_ID, COLOR_WARM);
                break;
            case 3: // Secret Typing (كتابة سرية)
                ed.putInt(KEY_MODE, MODE_BAND);
                ed.putInt(KEY_OPACITY, 88);
                ed.putInt(KEY_WIDTH, 32);
                ed.putInt(KEY_SOFTNESS, 40);
                ed.putInt(KEY_BAND_POS, 58);
                ed.putInt(KEY_EXTRA_DIM, 5);
                ed.putInt(KEY_COLOR_ID, COLOR_BLACK);
                break;
        }
        ed.apply();
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
