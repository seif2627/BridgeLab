/*
 * Adapted from OneConfig 0.2.2-alpha228 ColorPalette.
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

/**
 * BridgeLab-owned immutable palette object for UI elements.
 */
public final class BridgeLabPalette {

    public static final BridgeLabPalette TRANSPARENT = new BridgeLabPalette(
        "Transparent",
        BridgeLabColors.TRANSPARENT,
        BridgeLabColors.TRANSPARENT,
        BridgeLabColors.TRANSPARENT
    );
    public static final BridgeLabPalette PRIMARY = new BridgeLabPalette(
        "Primary",
        BridgeLabColors.ACCENT,
        BridgeLabColors.ACCENT_HOVER,
        BridgeLabColors.ACCENT_ACTIVE
    );
    public static final BridgeLabPalette SECONDARY = new BridgeLabPalette(
        "Secondary",
        BridgeLabColors.FIELD,
        BridgeLabColors.FIELD_HOVER,
        BridgeLabColors.BORDER
    );
    public static final BridgeLabPalette TERTIARY = new BridgeLabPalette(
        "Tertiary",
        BridgeLabColors.WHITE_80,
        BridgeLabColors.WHITE,
        BridgeLabColors.WHITE_60
    );
    public static final BridgeLabPalette DESTRUCTIVE = new BridgeLabPalette(
        "Destructive",
        BridgeLabColors.DANGER,
        BridgeLabColors.DANGER,
        BridgeLabColors.DANGER
    );

    private final String name;
    private final int normal;
    private final int hovered;
    private final int pressed;
    private final float[] normalf;
    private final float[] hoveredf;
    private final float[] pressedf;

    public BridgeLabPalette(String name, int normal, int hovered, int pressed) {
        this.name = name == null ? "Unnamed" : name;
        this.normal = normal;
        this.hovered = hovered;
        this.pressed = pressed;
        this.normalf = toFloatColor(normal);
        this.hoveredf = toFloatColor(hovered);
        this.pressedf = toFloatColor(pressed);
    }

    public int getNormalColor() {
        return normal;
    }

    public int getHoveredColor() {
        return hovered;
    }

    public int getPressedColor() {
        return pressed;
    }

    public float[] getNormalColorf() {
        return normalf.clone();
    }

    public float[] getHoveredColorf() {
        return hoveredf.clone();
    }

    public float[] getPressedColorf() {
        return pressedf.clone();
    }

    private static float[] toFloatColor(int color) {
        return new float[] {
            ((color >> 16) & 0xFF) / 255.0F,
            ((color >> 8) & 0xFF) / 255.0F,
            (color & 0xFF) / 255.0F,
            ((color >> 24) & 0xFF) / 255.0F
        };
    }

    @Override
    public String toString() {
        return "BridgeLabPalette(name=" + name
            + ", normal=" + normal
            + ", hovered=" + hovered
            + ", pressed=" + pressed + ")";
    }
}
