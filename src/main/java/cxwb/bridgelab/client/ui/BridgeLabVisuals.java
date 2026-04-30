package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;

import java.util.HashMap;
import java.util.Map;

/**
 * Small BridgeLab UI drawing and animation helpers inspired by OneConfig's
 * ColorAnimation/BasicButton visual behavior.
 */
public final class BridgeLabVisuals {

    private static final Map<String, Float> MOTION = new HashMap<String, Float>();

    private BridgeLabVisuals() {
    }

    public static float textBaseline(float y, float height, float fontSize) {
        return y + height / 2.0F + fontSize / 8.0F;
    }

    public static void drawCenteredText(long vg, String text, float x, float y, float width, float height,
                                        int color, float fontSize, Font font) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        String safeText = text == null ? "" : text;
        float textWidth = renderer.getTextWidth(vg, safeText, fontSize, font);
        renderer.drawText(vg, safeText, x + (width - textWidth) / 2.0F,
            textBaseline(y, height, fontSize), color, fontSize, font);
    }

    public static float motion(String key, float target) {
        Float current = MOTION.get(key);
        float value = current == null ? 0.0F : current.floatValue();
        value += (target - value) * 0.24F;
        if (Math.abs(value - target) < 0.01F) {
            value = target;
        }
        MOTION.put(key, Float.valueOf(value));
        return value;
    }

    public static int mix(int from, int to, float amount) {
        float t = clamp(amount, 0.0F, 1.0F);
        int a = lerp((from >>> 24) & 0xFF, (to >>> 24) & 0xFF, t);
        int r = lerp((from >>> 16) & 0xFF, (to >>> 16) & 0xFF, t);
        int g = lerp((from >>> 8) & 0xFF, (to >>> 8) & 0xFF, t);
        int b = lerp(from & 0xFF, to & 0xFF, t);
        return a << 24 | r << 16 | g << 8 | b;
    }

    public static int withAlpha(int color, int alpha) {
        return (clamp(alpha, 0, 255) << 24) | (color & 0x00FFFFFF);
    }

    public static float clamp01(float value) {
        return clamp(value, 0.0F, 1.0F);
    }

    public static void drawChevron(long vg, float x, float y, float size, boolean up, int color) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float leftX = x + size * 0.28F;
        float centerX = x + size * 0.50F;
        float rightX = x + size * 0.72F;
        float topY = y + size * 0.38F;
        float bottomY = y + size * 0.62F;
        if (up) {
            renderer.drawLine(vg, leftX, bottomY, centerX, topY, 2.0F, color);
            renderer.drawLine(vg, centerX, topY, rightX, bottomY, 2.0F, color);
        } else {
            renderer.drawLine(vg, leftX, topY, centerX, bottomY, 2.0F, color);
            renderer.drawLine(vg, centerX, bottomY, rightX, topY, 2.0F, color);
        }
    }

    public static void drawSearchIcon(long vg, float x, float y, float size, int color) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float centerX = x + size * 0.45F;
        float centerY = y + size * 0.44F;
        renderer.drawHollowEllipse(vg, centerX, centerY, size * 0.28F, size * 0.28F, color, 1.7F);
        renderer.drawLine(vg, x + size * 0.63F, y + size * 0.64F,
            x + size * 0.82F, y + size * 0.83F, 1.9F, color);
    }

    private static int lerp(int from, int to, float amount) {
        return Math.round(from + (to - from) * amount);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
