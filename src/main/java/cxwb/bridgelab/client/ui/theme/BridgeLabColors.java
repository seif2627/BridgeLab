/*
 * Adapted from OneConfig 0.2.2-alpha228.
 *
 * Original source is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 * <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * Original OneConfig source is licensed under LGPL-3.0 and Polyfrost's
 * Additional Terms Applicable to OneConfig.
 */
package cxwb.bridgelab.client.ui.theme;

import cxwb.bridgelab.client.ui.theme.Theme;

/**
 * BridgeLab-owned color tokens for BridgeLab UI.
 *
 * This class intentionally does not reference OneConfig internal Colors.
 */
public final class BridgeLabColors {

    public static final int TRANSPARENT = 0x00000000;
    public static int BACKGROUND;
    public static int PANEL;
    public static int SIDEBAR;
    public static int TOP_BAR;
    public static int CARD;
    public static int CARD_HOVER;
    public static int ROW_HOVER;
    public static int BORDER;
    public static int BORDER_SOFT;
    public static int FIELD;
    public static int FIELD_HOVER;
    public static int FIELD_PRESSED;
    public static int TOOLTIP;
    public static int TOOLTIP_TEXT;
    public static int TOOLTIP_BORDER;
    public static int CONTROL_TRACK;
    public static int CONTROL_TRACK_FILL;
    public static int TEXT;
    public static int TEXT_MUTED;
    public static int TEXT_DISABLED;
    public static int ACCENT;
    public static int ACCENT_HOVER;
    public static int ACCENT_ACTIVE;
    public static int ACCENT_SOFT;
    public static int DANGER;
    public static int WHITE;
    public static int WHITE_80;
    public static int WHITE_60;
    public static int WHITE_50;

    static {
        apply(Theme.DARK, 0xFF22C55E);
    }

    private BridgeLabColors() {
    }

    public static void apply(Theme theme, int accentColor) {
        boolean light = theme == Theme.LIGHT;
        int accent = normalize(accentColor);
        BACKGROUND = light ? rgb(245, 248, 247) : rgb(10, 13, 15);
        PANEL = light ? rgb(252, 253, 252) : rgb(17, 21, 25);
        SIDEBAR = withAlpha(light ? rgb(238, 244, 241) : rgb(20, 25, 28), 246);
        TOP_BAR = light ? rgb(255, 255, 255) : rgb(19, 24, 28);
        CARD = light ? rgb(248, 251, 249) : rgb(23, 29, 33);
        CARD_HOVER = light ? rgb(242, 247, 244) : rgb(28, 35, 40);
        BORDER = light ? rgb(183, 199, 191) : rgb(48, 58, 65);
        BORDER_SOFT = withAlpha(BORDER, light ? 88 : 102);
        FIELD = light ? rgb(232, 239, 236) : rgb(34, 42, 47);
        FIELD_HOVER = light ? rgb(226, 235, 231) : rgb(37, 46, 51);
        FIELD_PRESSED = light ? rgb(218, 229, 224) : rgb(27, 34, 39);
        TOOLTIP = withAlpha(light ? rgb(255, 255, 255) : rgb(29, 36, 41), 248);
        TOOLTIP_TEXT = light ? rgb(24, 34, 29) : rgb(243, 247, 245);
        TOOLTIP_BORDER = withAlpha(light ? rgb(180, 195, 187) : rgb(60, 72, 80), light ? 132 : 150);
        CONTROL_TRACK = light ? rgb(200, 214, 207) : rgb(43, 53, 59);
        CONTROL_TRACK_FILL = accent;
        TEXT = light ? rgb(18, 27, 23) : rgb(243, 247, 245);
        TEXT_MUTED = light ? rgb(72, 86, 79) : rgb(178, 188, 183);
        TEXT_DISABLED = withAlpha(light ? rgb(93, 108, 100) : rgb(148, 160, 154), 128);
        ACCENT = accent;
        ACCENT_HOVER = light ? darken(accent, 0.06F) : lighten(accent, 0.08F);
        ACCENT_ACTIVE = darken(accent, light ? 0.12F : 0.16F);
        ACCENT_SOFT = withAlpha(accent, 51);
        ROW_HOVER = withAlpha(light ? mix(accent, FIELD, 0.90F) : mix(accent, FIELD, 0.80F), light ? 34 : 44);
        DANGER = 0xFFEF4444;
        WHITE = light ? 0xFF111B17 : 0xFFFFFFFF;
        WHITE_80 = withAlpha(WHITE, 204);
        WHITE_60 = withAlpha(WHITE, 153);
        WHITE_50 = withAlpha(WHITE, 128);
    }

    private static int normalize(int color) {
        return 0xFF000000 | (color & 0x00FFFFFF);
    }

    private static int rgb(int red, int green, int blue) {
        return 0xFF000000 | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
    }

    private static int withAlpha(int color, int alpha) {
        return ((alpha & 0xFF) << 24) | (color & 0x00FFFFFF);
    }

    private static int mix(int foreground, int background, float backgroundWeight) {
        float bg = Math.max(0.0F, Math.min(1.0F, backgroundWeight));
        float fg = 1.0F - bg;
        int red = Math.round(((foreground >> 16) & 0xFF) * fg + ((background >> 16) & 0xFF) * bg);
        int green = Math.round(((foreground >> 8) & 0xFF) * fg + ((background >> 8) & 0xFF) * bg);
        int blue = Math.round((foreground & 0xFF) * fg + (background & 0xFF) * bg);
        return rgb(red, green, blue);
    }

    private static int lighten(int color, float amount) {
        return adjust(color, amount);
    }

    private static int darken(int color, float amount) {
        return adjust(color, -amount);
    }

    private static int adjust(int color, float amount) {
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;
        if (amount >= 0.0F) {
            red += Math.round((255 - red) * amount);
            green += Math.round((255 - green) * amount);
            blue += Math.round((255 - blue) * amount);
        } else {
            float keep = 1.0F + amount;
            red = Math.round(red * keep);
            green = Math.round(green * keep);
            blue = Math.round(blue * keep);
        }
        return rgb(clamp(red), clamp(green), clamp(blue));
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
