package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cxwb.bridgelab.client.ui.theme.Theme;

import java.awt.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

final class BridgeLabUiTheme {

    static final int ACCENT_GREEN = 0xFF22C55E;
    static final int ACCENT_RED = 0xFFEF4444;

    private static final String COLORS_CLASS = "cc.polyfrost.oneconfig.internal.assets.Colors";

    private static Palette currentPalette = Palette.create(Theme.DARK, ACCENT_GREEN);
    private static ColorPalette primaryPalette = createPalette("BridgeLab Primary",
        currentPalette.accentPrimary, currentPalette.accentHover, currentPalette.accentActive);
    private static ColorPalette secondaryPalette = createPalette("BridgeLab Secondary",
        currentPalette.field, currentPalette.fieldHover, currentPalette.sidebarHover);
    private static ColorPalette closePalette = createPalette("BridgeLab Close",
        currentPalette.closeNormal, currentPalette.closeHover, currentPalette.closeHover);

    private BridgeLabUiTheme() {
    }

    static Palette current() {
        return currentPalette;
    }

    static ColorPalette primaryButtonPalette() {
        return primaryPalette;
    }

    static ColorPalette secondaryButtonPalette() {
        return secondaryPalette;
    }

    static ColorPalette closeButtonPalette() {
        return closePalette;
    }

    static void apply(Theme theme, int accentColor) {
        Theme effectiveTheme = theme == null ? Theme.DARK : theme;
        Palette palette = Palette.create(effectiveTheme, normalizeAccent(accentColor));
        currentPalette = palette;
        primaryPalette = createPalette("BridgeLab Primary", palette.accentPrimary, palette.accentHover, palette.accentActive);
        secondaryPalette = createPalette("BridgeLab Secondary", palette.field, palette.fieldHover, palette.sidebarHover);
        closePalette = createPalette("BridgeLab Close", palette.closeNormal, palette.closeHover, palette.closeHover);
        try {
            Class<?> colorsClass = Class.forName(COLORS_CLASS);
            setInt(colorsClass, "BLACK", palette.background);
            setInt(colorsClass, "GRAY_900", palette.background);
            setInt(colorsClass, "GRAY_900_80", withAlpha(palette.background, 204));
            setInt(colorsClass, "GRAY_800", palette.panel);
            setInt(colorsClass, "GRAY_800_95", withAlpha(palette.sidebar, 242));
            setInt(colorsClass, "GRAY_850", palette.topBar);
            setInt(colorsClass, "GRAY_700", palette.card);
            setInt(colorsClass, "GRAY_600", palette.field);
            setInt(colorsClass, "GRAY_500", palette.fieldHover);
            setInt(colorsClass, "GRAY_500_80", withAlpha(palette.fieldHover, 204));
            setInt(colorsClass, "GRAY_400", palette.border);
            setInt(colorsClass, "GRAY_400_40", withAlpha(palette.border, 102));
            setInt(colorsClass, "GRAY_400_60", withAlpha(palette.border, 153));
            setInt(colorsClass, "GRAY_400_80", withAlpha(palette.border, 204));
            setInt(colorsClass, "GRAY_300", palette.mutedText);
            setInt(colorsClass, "PRIMARY_800", palette.accentActive);
            setInt(colorsClass, "PRIMARY_700", palette.accentActive);
            setInt(colorsClass, "PRIMARY_700_80", withAlpha(palette.accentActive, 204));
            setInt(colorsClass, "PRIMARY_600", palette.accentPrimary);
            setInt(colorsClass, "PRIMARY_500", palette.accentHover);
            setInt(colorsClass, "PRIMARY_400", palette.accentHover);
            setInt(colorsClass, "WHITE_50", withAlpha(palette.disabledText, 127));
            setInt(colorsClass, "WHITE_60", withAlpha(palette.mutedText, 153));
            setInt(colorsClass, "WHITE_80", withAlpha(palette.text, 204));
            setInt(colorsClass, "WHITE_90", withAlpha(palette.text, 229));
            setInt(colorsClass, "WHITE_95", withAlpha(palette.text, 242));
            setInt(colorsClass, "WHITE", palette.text);
            patchPalettes(palette);
        } catch (Throwable ignored) {
        }
    }

    static int normalizeAccent(int color) {
        return 0xFF000000 | (color & 0x00FFFFFF);
    }

    static int readableAccent(int color) {
        return ensureContrast(normalizeAccent(color), 0xFFFFFFFF, 4.5F);
    }

    static int lightenOpaque(int color, float amount) {
        return lighten(normalizeAccent(color), amount);
    }

    static int darkenOpaque(int color, float amount) {
        return darken(normalizeAccent(color), amount);
    }

    private static void patchPalettes(Palette palette) {
        patchPalette("PRIMARY", primaryPalette);
        patchPalette("SECONDARY", secondaryPalette);
        patchPalette("TERTIARY", createPalette("BridgeLab Tertiary",
            palette.field, palette.fieldHover, palette.field));
        patchPalette("PRIMARY_DESTRUCTIVE", createPalette("BridgeLab Destructive",
            palette.danger, lighten(palette.danger, 0.08F), darken(palette.danger, 0.12F)));
        patchPalette("SECONDARY_DESTRUCTIVE", createPalette("BridgeLab Secondary Destructive",
            palette.field, mix(palette.danger, palette.field, 0.76F), mix(palette.danger, palette.field, 0.64F)));
        patchPalette("TERTIARY_DESTRUCTIVE", createPalette("BridgeLab Tertiary Destructive",
            withAlpha(palette.text, 229), withAlpha(palette.danger, 204), withAlpha(palette.danger, 204)));
    }

    private static void patchPalette(String fieldName, ColorPalette replacement) {
        try {
            Field field = ColorPalette.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object existing = field.get(null);
            if (existing instanceof ColorPalette) {
                mutatePalette((ColorPalette) existing, replacement);
            }
            setField(field, null, replacement);
        } catch (Throwable ignored) {
        }
    }

    private static ColorPalette createPalette(String name, int normal, int hovered, int pressed) {
        return new ColorPalette(name, normal, hovered, pressed);
    }

    private static void mutatePalette(ColorPalette palette, ColorPalette source) throws Exception {
        setInstanceField(palette, "name", getInstanceField(source, "name"));
        setInstanceField(palette, "colorNormal", getInstanceField(source, "colorNormal"));
        setInstanceField(palette, "colorHovered", getInstanceField(source, "colorHovered"));
        setInstanceField(palette, "colorPressed", getInstanceField(source, "colorPressed"));
        setInstanceField(palette, "colorNormalf", getInstanceField(source, "colorNormalf"));
        setInstanceField(palette, "colorHoveredf", getInstanceField(source, "colorHoveredf"));
        setInstanceField(palette, "colorPressedf", getInstanceField(source, "colorPressedf"));
    }

    private static Object getInstanceField(Object target, String fieldName) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setInt(Class<?> owner, String fieldName, int value) throws Exception {
        Field field = owner.getDeclaredField(fieldName);
        field.setAccessible(true);
        setField(field, null, Integer.valueOf(value));
    }

    private static void setInstanceField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        setField(field, target, value);
    }

    private static void setField(Field field, Object target, Object value) throws Exception {
        clearFinal(field);
        try {
            field.set(target, value);
        } catch (IllegalAccessException exception) {
            setWithUnsafe(field, target, value);
        }
    }

    private static void clearFinal(Field field) {
        try {
            Field modifiers = Field.class.getDeclaredField("modifiers");
            modifiers.setAccessible(true);
            modifiers.setInt(field, field.getModifiers() & ~Modifier.FINAL);
        } catch (Throwable ignored) {
        }
    }

    private static void setWithUnsafe(Field field, Object target, Object value) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        Object base = isStatic
            ? unsafeClass.getMethod("staticFieldBase", Field.class).invoke(unsafe, field)
            : target;
        long offset = ((Long) unsafeClass.getMethod(isStatic ? "staticFieldOffset" : "objectFieldOffset", Field.class)
            .invoke(unsafe, field)).longValue();
        if (field.getType() == Integer.TYPE) {
            unsafeClass.getMethod("putInt", Object.class, Long.TYPE, Integer.TYPE)
                .invoke(unsafe, base, Long.valueOf(offset), ((Integer) value).intValue());
        } else {
            unsafeClass.getMethod("putObject", Object.class, Long.TYPE, Object.class)
                .invoke(unsafe, base, Long.valueOf(offset), value);
        }
    }

    private static int rgb(int red, int green, int blue) {
        return rgba(red, green, blue, 255);
    }

    private static int rgba(int red, int green, int blue, int alpha) {
        return ((alpha & 0xFF) << 24)
            | ((red & 0xFF) << 16)
            | ((green & 0xFF) << 8)
            | (blue & 0xFF);
    }

    private static int withAlpha(int color, int alpha) {
        return ((alpha & 0xFF) << 24) | (color & 0x00FFFFFF);
    }

    private static int lighten(int color, float amount) {
        Color awt = new Color(color, true);
        float[] hsb = Color.RGBtoHSB(awt.getRed(), awt.getGreen(), awt.getBlue(), null);
        hsb[2] = clamp01(hsb[2] + amount);
        return 0xFF000000 | (Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0x00FFFFFF);
    }

    private static int darken(int color, float amount) {
        Color awt = new Color(color, true);
        float[] hsb = Color.RGBtoHSB(awt.getRed(), awt.getGreen(), awt.getBlue(), null);
        hsb[2] = clamp01(hsb[2] - amount);
        return 0xFF000000 | (Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0x00FFFFFF);
    }

    private static int mix(int foreground, int background, float backgroundWeight) {
        float bg = clamp01(backgroundWeight);
        float fg = 1.0F - bg;
        int red = Math.round(((foreground >> 16) & 0xFF) * fg + ((background >> 16) & 0xFF) * bg);
        int green = Math.round(((foreground >> 8) & 0xFF) * fg + ((background >> 8) & 0xFF) * bg);
        int blue = Math.round((foreground & 0xFF) * fg + (background & 0xFF) * bg);
        return rgb(red, green, blue);
    }

    private static int ensureContrast(int color, int background, float minimum) {
        int adjusted = normalizeAccent(color);
        boolean darken = relativeLuminance(background) >= relativeLuminance(adjusted);
        for (int i = 0; i < 18 && contrastRatio(adjusted, background) < minimum; i++) {
            adjusted = darken ? darken(adjusted, 0.045F) : lighten(adjusted, 0.045F);
        }
        if (contrastRatio(adjusted, background) < minimum) {
            adjusted = darken ? 0xFF0F172A : 0xFFF8FAFC;
        }
        return adjusted;
    }

    private static float contrastRatio(int first, int second) {
        float a = relativeLuminance(first) + 0.05F;
        float b = relativeLuminance(second) + 0.05F;
        return a > b ? a / b : b / a;
    }

    private static float relativeLuminance(int color) {
        float red = linearChannel((color >> 16) & 0xFF);
        float green = linearChannel((color >> 8) & 0xFF);
        float blue = linearChannel(color & 0xFF);
        return 0.2126F * red + 0.7152F * green + 0.0722F * blue;
    }

    private static float linearChannel(int value) {
        float channel = value / 255.0F;
        return channel <= 0.03928F
            ? channel / 12.92F
            : (float) Math.pow((channel + 0.055F) / 1.055F, 2.4D);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    static final class Palette {
        final int background;
        final int panel;
        final int sidebar;
        final int topBar;
        final int card;
        final int field;
        final int fieldHover;
        final int sidebarHover;
        final int border;
        final int text;
        final int mutedText;
        final int disabledText;
        final int accentPrimary;
        final int accentHover;
        final int accentActive;
        final int accentBorder;
        final int buttonText;
        final int sliderTrack;
        final int sliderHandle;
        final int closeNormal;
        final int closeHover;
        final int danger;
        final int overlay;

        private Palette(int background, int panel, int sidebar, int topBar, int card,
                        int field, int fieldHover, int sidebarHover, int border,
                        int text, int mutedText, int disabledText,
                        int accentPrimary, int accentHover, int accentActive, int accentBorder,
                        int buttonText, int sliderTrack, int sliderHandle,
                        int closeNormal, int closeHover, int danger, int overlay) {
            this.background = background;
            this.panel = panel;
            this.sidebar = sidebar;
            this.topBar = topBar;
            this.card = card;
            this.field = field;
            this.fieldHover = fieldHover;
            this.sidebarHover = sidebarHover;
            this.border = border;
            this.text = text;
            this.mutedText = mutedText;
            this.disabledText = disabledText;
            this.accentPrimary = accentPrimary;
            this.accentHover = accentHover;
            this.accentActive = accentActive;
            this.accentBorder = accentBorder;
            this.buttonText = buttonText;
            this.sliderTrack = sliderTrack;
            this.sliderHandle = sliderHandle;
            this.closeNormal = closeNormal;
            this.closeHover = closeHover;
            this.danger = danger;
            this.overlay = overlay;
        }

        private static Palette create(Theme theme, int accent) {
            int normalized = normalizeAccent(accent);
            boolean light = theme == Theme.LIGHT;
            int background = light ? rgb(246, 248, 247) : rgb(9, 12, 14);
            int panel = light ? rgb(250, 252, 251) : rgb(16, 20, 23);
            int sidebar = light ? rgb(231, 237, 234) : rgb(18, 22, 24);
            int topBar = light ? rgb(253, 254, 253) : rgb(19, 23, 26);
            int card = light ? rgb(227, 234, 230) : rgb(8, 11, 13);
            int field = light ? rgb(217, 226, 222) : rgb(43, 49, 54);
            int fieldHover = light ? rgb(204, 216, 210) : rgb(54, 61, 67);
            int border = light ? rgb(163, 177, 170) : rgb(74, 86, 94);
            int text = light ? rgb(19, 27, 23) : rgb(242, 247, 245);
            int muted = light ? rgb(70, 83, 77) : rgb(164, 174, 170);
            int disabled = light ? rgb(95, 108, 101) : rgb(132, 145, 140);
            int primary = ensureContrast(normalized, text, 4.5F);
            int hover = light ? darken(primary, 0.06F) : lighten(primary, 0.08F);
            int active = darken(primary, light ? 0.12F : 0.16F);
            int accentBorder = mix(primary, panel, light ? 0.70F : 0.55F);
            int sidebarHover = mix(primary, sidebar, light ? 0.78F : 0.72F);
            int sliderTrack = mix(primary, field, light ? 0.62F : 0.50F);
            int sliderHandle = light ? rgb(22, 30, 26) : rgb(247, 250, 249);
            int closeNormal = light ? rgb(222, 229, 225) : rgb(38, 45, 43);
            int closeHover = mix(primary, closeNormal, light ? 0.70F : 0.62F);
            return new Palette(background, panel, sidebar, topBar, card,
                field, fieldHover, sidebarHover, border,
                text, muted, disabled,
                primary, hover, active, accentBorder,
                text, sliderTrack, sliderHandle,
                closeNormal, closeHover, ACCENT_RED, light ? 0x66000000 : 0xCC000000);
        }
    }
}
