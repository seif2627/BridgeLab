package cxwb.bridgelab.client.ui.draw;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import cxwb.bridgelab.client.ui.theme.UiTheme;
import org.lwjgl.opengl.GL11;

/**
 * UI drawing utilities for BridgeLab.
 */
public final class UiDraw {

    private static final int CIRCLE_SEGMENTS = 28;
    private static final int GLOW_SEGMENTS = 36;

    private UiDraw() {
    }

    public static void drawRect(int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Gui.drawRect(x, y, x + width, y + height, color);
    }

    public static void drawRectOutline(int x, int y, int width, int height, int thickness, int color) {
        if (thickness <= 0 || width <= 0 || height <= 0) {
            return;
        }

        drawRect(x, y, width, thickness, color);
        drawRect(x, y + height - thickness, width, thickness, color);
        drawRect(x, y, thickness, height, color);
        drawRect(x + width - thickness, y, thickness, height, color);
    }

    public static void drawRoundedRect(int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }

        int limitedRadius = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (limitedRadius == 0) {
            drawRect(x, y, width, height, color);
            return;
        }

        Gui.drawRect(x + limitedRadius, y, x + width - limitedRadius, y + height, color);
        Gui.drawRect(x, y + limitedRadius, x + width, y + height - limitedRadius, color);

        drawCircle(x + limitedRadius, y + limitedRadius, limitedRadius, color);
        drawCircle(x + width - limitedRadius, y + limitedRadius, limitedRadius, color);
        drawCircle(x + limitedRadius, y + height - limitedRadius, limitedRadius, color);
        drawCircle(x + width - limitedRadius, y + height - limitedRadius, limitedRadius, color);
    }

    public static void drawBorderedRoundedRect(int x, int y, int width, int height, int radius, int fillColor, int borderColor) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if ((borderColor >>> 24) != 0) {
            drawRoundedRect(x, y, width, height, radius, borderColor);
            if (width > 2 && height > 2) {
                drawRoundedRect(x + 1, y + 1, width - 2, height - 2, Math.max(0, radius - 1), fillColor);
            }
            return;
        }
        drawRoundedRect(x, y, width, height, radius, fillColor);
    }

    public static void drawRoundedOutline(int x, int y, int width, int height, int radius, int borderColor) {
        drawBorderedRoundedRect(x, y, width, height, radius, 0x00000000, borderColor);
    }

    public static void drawCircle(int centerX, int centerY, int radius, int color) {
        if (radius <= 0) {
            return;
        }

        float alpha = (float) (color >> 24 & 255) / 255.0F;
        float red = (float) (color >> 16 & 255) / 255.0F;
        float green = (float) (color >> 8 & 255) / 255.0F;
        float blue = (float) (color & 255) / 255.0F;

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glColor4f(red, green, blue, alpha);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(centerX, centerY);

        for (int index = 0; index <= CIRCLE_SEGMENTS; index++) {
            double angle = Math.PI * 2.0D * index / CIRCLE_SEGMENTS;
            GL11.glVertex2d(centerX + Math.cos(angle) * radius, centerY + Math.sin(angle) * radius);
        }

        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void drawRadialGlow(int centerX, int centerY, int radius, int color) {
        if (radius <= 0 || (color >>> 24) == 0) {
            return;
        }

        float alpha = (float) (color >> 24 & 255) / 255.0F;
        float red = (float) (color >> 16 & 255) / 255.0F;
        float green = (float) (color >> 8 & 255) / 255.0F;
        float blue = (float) (color & 255) / 255.0F;

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(red, green, blue, alpha);
        GL11.glVertex2f(centerX, centerY);

        for (int index = 0; index <= GLOW_SEGMENTS; index++) {
            double angle = Math.PI * 2.0D * index / GLOW_SEGMENTS;
            GL11.glColor4f(red, green, blue, 0.0F);
            GL11.glVertex2d(centerX + Math.cos(angle) * radius, centerY + Math.sin(angle) * radius);
        }

        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void drawShadow(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawRoundedRect(x - 10, y + 14, width + 20, height + 24, radius + 8, theme.shadowSoft);
        drawRoundedRect(x - 4, y + 8, width + 8, height + 12, radius + 4, theme.shadowHard);
        drawRoundedRect(x, y + 3, width, height + 4, radius + 1, theme.panelShadow);
    }

    public static void drawPanelSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawShadow(theme, x, y, width, height, radius);
        drawBorderedRoundedRect(x, y, width, height, radius, theme.panelFill, theme.panelBorder);
        drawRadialGlow(x + 172, y - 12, Math.min(280, Math.max(156, width / 2)), withAlpha(theme.accentSoft, 66));
        drawRadialGlow(x + width - 154, y + 46, Math.min(248, Math.max(140, width / 3)), withAlpha(theme.text, 10));
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(58, height - 2), theme.panelHighlightStart, theme.panelHighlightEnd);
        drawRoundedRect(x + 1, y + 1, width - 2, 1, radius, withAlpha(theme.separator, 56));
    }

    private static void drawLeftFlattenedRoundedRect(int x, int y, int width, int height, int radius, int color) {
        drawRoundedRect(x, y, width, height, radius, color);
        drawRect(x + Math.max(0, width - radius), y, radius, height, color);
    }

    private static void drawRightFlattenedRoundedRect(int x, int y, int width, int height, int radius, int color) {
        drawRoundedRect(x, y, width, height, radius, color);
        drawRect(x, y, radius, height, color);
    }

    public static void drawSidebarSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawLeftFlattenedRoundedRect(x, y, width, height, radius, theme.sidebarFill);
        drawVerticalGradient(x, y, Math.min(width, 92), height, theme.panelHighlightStart, theme.panelHighlightEnd);
        drawRadialGlow(x + Math.min(118, width / 2), y + 18, Math.min(210, Math.max(116, height / 3)), withAlpha(theme.accentSoft, 28));
        drawRect(x + width, y + 1, 1, Math.max(1, height - 2), withAlpha(theme.sidebarBorder, 190));
    }

    public static void drawPageSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawRightFlattenedRoundedRect(x, y, width, height, radius, theme.pageFill);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(48, height - 2), theme.panelHighlightStart, theme.panelHighlightEnd);
        drawRadialGlow(x + 96, y + 2, Math.min(248, Math.max(128, width / 3)), withAlpha(theme.text, 9));
        drawRect(x, y + 1, 1, Math.max(1, height - 2), withAlpha(theme.pageBorder, 170));
    }

    public static void drawCardSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawBorderedRoundedRect(x, y, width, height, radius, theme.cardFill, theme.cardBorder);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(30, height - 2), theme.cardHighlightStart, theme.cardHighlightEnd);
        drawRoundedRect(x + 1, y + 1, width - 2, 1, Math.max(0, radius - 1), withAlpha(theme.separator, 44));
    }

    public static void drawSoftCardSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawBorderedRoundedRect(x, y, width, height, radius, withAlpha(theme.cardFill, 210), withAlpha(theme.cardBorder, 160));
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(22, height - 2), theme.cardHighlightStart, theme.cardHighlightEnd);
        drawRoundedRect(x + 1, y + 1, width - 2, 1, Math.max(0, radius - 1), withAlpha(theme.separator, 42));
    }

    public static void drawPaneSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawBorderedRoundedRect(x, y, width, height, radius, theme.paneFill, theme.paneBorder);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(34, height - 2), theme.paneHighlightStart, theme.paneHighlightEnd);
        drawRoundedRect(x + 1, y + 1, width - 2, 1, Math.max(0, radius - 1), withAlpha(theme.separator, 54));
    }

    public static void drawSectionSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawRoundedRect(x, y, width, height, radius, withAlpha(theme.paneFill, 108));
        drawRoundedRect(x, y, 3, height, Math.min(2, radius), withAlpha(theme.separator, 70));
        drawRect(x + 12, y + 30, Math.max(1, width - 24), 1, withAlpha(theme.separator, 42));
    }

    public static void drawControlSurface(UiTheme theme, int x, int y, int width, int height, int radius, boolean hovered) {
        int fill = hovered ? withAlpha(theme.controlFill, 245) : theme.controlFill;
        int border = hovered ? withAlpha(theme.text, 32) : theme.controlBorder;
        drawBorderedRoundedRect(x, y, width, height, radius, fill, border);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(18, height - 2), theme.cardHighlightStart, theme.cardHighlightEnd);
    }

    public static void drawFieldSurface(UiTheme theme, int x, int y, int width, int height, int radius, boolean focused, boolean hovered) {
        int fill = hovered ? withAlpha(theme.fieldFill, 245) : theme.fieldFill;
        int border = focused ? withAlpha(theme.accentStrong, 190) : hovered ? withAlpha(theme.text, 34) : theme.fieldBorder;
        drawBorderedRoundedRect(x, y, width, height, radius, fill, border);
        drawRoundedRect(x + 1, y + 1, width - 2, 1, Math.max(0, radius - 1), withAlpha(theme.separator, 38));
    }

    public static void drawChipSurface(UiTheme theme, int x, int y, int width, int height, int radius,
                                       int fillColor, int borderColor, int glowColor) {
        drawBorderedRoundedRect(x, y, width, height, radius, fillColor, borderColor);
        if ((glowColor >>> 24) != 0) {
            drawRadialGlow(x + width / 2, y + height / 3, Math.max(height + 8, width / 2), glowColor);
        }
        drawRoundedRect(x + 1, y + 1, width - 2, 1, Math.max(0, radius - 1), withAlpha(theme.separator, 38));
    }

    public static void drawDivider(int x, int y, int width, int color) {
        if (width <= 0) {
            return;
        }
        drawRect(x, y, width, 1, color);
    }

    public static void drawVerticalGradient(int x, int y, int width, int height, int startColor, int endColor) {
        if (width <= 0 || height <= 0) {
            return;
        }

        float startA = (float) (startColor >> 24 & 255) / 255.0F;
        float startR = (float) (startColor >> 16 & 255) / 255.0F;
        float startG = (float) (startColor >> 8 & 255) / 255.0F;
        float startB = (float) (startColor & 255) / 255.0F;
        float endA = (float) (endColor >> 24 & 255) / 255.0F;
        float endR = (float) (endColor >> 16 & 255) / 255.0F;
        float endG = (float) (endColor >> 8 & 255) / 255.0F;
        float endB = (float) (endColor & 255) / 255.0F;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        worldRenderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        worldRenderer.pos(x, y, 0.0D).color(startR, startG, startB, startA).endVertex();
        worldRenderer.pos(x, y + height, 0.0D).color(endR, endG, endB, endA).endVertex();
        worldRenderer.pos(x + width, y + height, 0.0D).color(endR, endG, endB, endA).endVertex();
        worldRenderer.pos(x + width, y, 0.0D).color(startR, startG, startB, startA).endVertex();
        tessellator.draw();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
    }

    public static void drawInnerBorder(int x, int y, int width, int height, int radius, int color) {
        if (width <= 2 || height <= 2) {
            return;
        }
        int inset = radius > 0 ? 1 : 0;
        drawRectOutline(x + inset, y + inset, width - inset * 2, height - inset * 2, 1, color);
    }

    public static void drawNoiseOverlay(int x, int y, int width, int height, int color, int tileSize, int salt) {
        if (width <= 0 || height <= 0) {
            return;
        }

        int size = Math.max(2, tileSize);
        for (int drawY = y; drawY < y + height; drawY += size) {
            for (int drawX = x; drawX < x + width; drawX += size) {
                int noise = hash(drawX, drawY, salt);
                if ((noise & 7) < 2) {
                    int alpha = 6 + (noise & 3) * 4;
                    drawRect(drawX, drawY, Math.min(1, x + width - drawX), Math.min(1, y + height - drawY), withAlpha(color, alpha));
                }
            }
        }
    }

    public static void drawBlockyColumns(int x, int y, int width, int height, int[] values, int maxValue,
                                         int fillColor, int emptyColor, int tileSize) {
        if (values == null || values.length == 0 || width <= 0 || height <= 0) {
            return;
        }

        int columnGap = 2;
        int columnWidth = Math.max(Math.max(3, tileSize), (width - (values.length - 1) * columnGap) / values.length);

        for (int index = 0; index < values.length; index++) {
            int columnX = x + index * (columnWidth + columnGap);
            drawRoundedRect(columnX, y, columnWidth, height, Math.min(3, columnWidth / 2), emptyColor);

            if (maxValue <= 0 || values[index] <= 0) {
                continue;
            }

            double ratio = Math.min(1.0D, values[index] / (double) maxValue);
            int fillHeight = Math.max(2, Math.min(height, (int) Math.round(ratio * height)));
            drawRoundedRect(columnX, y + height - fillHeight, columnWidth, fillHeight,
                Math.min(3, columnWidth / 2), fillColor);
        }
    }

    public static void drawBlockyOverlayColumns(int x, int y, int width, int height, int[] firstValues,
                                                int[] secondValues, int maxValue, int firstColor,
                                                int secondColor, int emptyColor, int tileSize) {
        if ((firstValues == null || firstValues.length == 0)
            && (secondValues == null || secondValues.length == 0)) {
            return;
        }

        int length = Math.max(firstValues == null ? 0 : firstValues.length,
            secondValues == null ? 0 : secondValues.length);
        if (length <= 0 || width <= 0 || height <= 0) {
            return;
        }

        int[] first = firstValues == null ? new int[length] : firstValues;
        int[] second = secondValues == null ? new int[length] : secondValues;
        int columnGap = 2;
        int groupWidth = Math.max(tileSize * 2 + 2, (width - (length - 1) * columnGap) / length);
        int barWidth = Math.max(Math.max(3, tileSize), (groupWidth - 2) / 2);

        for (int index = 0; index < length; index++) {
            int groupX = x + index * (groupWidth + columnGap);
            int secondX = groupX + barWidth + 2;

            drawRoundedRect(groupX, y, barWidth, height, Math.min(3, barWidth / 2), emptyColor);
            drawRoundedRect(secondX, y, barWidth, height, Math.min(3, barWidth / 2), emptyColor);

            if (maxValue > 0 && index < first.length && first[index] > 0) {
                int fillHeight = Math.max(2, Math.min(height,
                    (int) Math.round(Math.min(1.0D, first[index] / (double) maxValue) * height)));
                drawRoundedRect(groupX, y + height - fillHeight, barWidth, fillHeight,
                    Math.min(3, barWidth / 2), firstColor);
            }

            if (maxValue > 0 && index < second.length && second[index] > 0) {
                int fillHeight = Math.max(2, Math.min(height,
                    (int) Math.round(Math.min(1.0D, second[index] / (double) maxValue) * height)));
                drawRoundedRect(secondX, y + height - fillHeight, barWidth, fillHeight,
                    Math.min(3, barWidth / 2), secondColor);
            }
        }
    }

    public static void beginScissor(Minecraft mc, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        ScaledResolution scaledResolution = new ScaledResolution(mc);
        int scaleFactor = scaledResolution.getScaleFactor();
        int scissorX = x * scaleFactor;
        int scissorY = mc.displayHeight - (y + height) * scaleFactor;
        int scissorWidth = width * scaleFactor;
        int scissorHeight = height * scaleFactor;

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(scissorX, scissorY, scissorWidth, scissorHeight);
    }

    public static void beginScaledScissor(Minecraft mc, int panelX, int panelY, int localX, int localY,
                                          int width, int height, float scale) {
        int scaledX = panelX + Math.round(localX * scale);
        int scaledY = panelY + Math.round(localY * scale);
        int scaledWidth = Math.round(width * scale);
        int scaledHeight = Math.round(height * scale);
        beginScissor(mc, scaledX, scaledY, scaledWidth, scaledHeight);
    }

    public static void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static int withAlpha(int color, int alpha) {
        int clampedAlpha = Math.max(0, Math.min(255, alpha));
        return color & 0x00FFFFFF | clampedAlpha << 24;
    }

    public static int lighten(int color, float factor) {
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;

        red = Math.min(255, (int) (red + (255 - red) * factor));
        green = Math.min(255, (int) (green + (255 - green) * factor));
        blue = Math.min(255, (int) (blue + (255 - blue) * factor));
        return color & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    public static int darken(int color, float factor) {
        int red = (int) ((color >> 16 & 255) * factor);
        int green = (int) ((color >> 8 & 255) * factor);
        int blue = (int) ((color & 255) * factor);
        return color & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static int hash(int x, int y, int salt) {
        int value = x * 73428767 ^ y * 912931 ^ salt * 19349663;
        value ^= value >>> 13;
        value *= 1274126177;
        return value;
    }
}
