package cxwb.ghostbridgecoach.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * UI drawing utilities for Ghost Bridge Coach.
 */
public final class UiDraw {

    private static final int CIRCLE_SEGMENTS = 28;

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

    public static void drawShadow(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawRoundedRect(x - 3, y + 7, width + 6, height + 8, radius + 3, theme.shadowSoft);
        drawRoundedRect(x - 1, y + 3, width + 2, height + 4, radius + 1, theme.shadowHard);
        drawRoundedRect(x, y + 1, width, height + 1, radius, theme.panelShadow);
    }

    public static void drawPanelSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawShadow(theme, x, y, width, height, radius);
        drawRoundedRect(x, y, width, height, radius, theme.panelFill);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(56, height - 2), theme.panelHighlightStart, theme.panelHighlightEnd);
        drawInnerBorder(x, y, width, height, radius, theme.panelBorder);
        if (theme.glass) {
            drawNoiseOverlay(x + 2, y + 2, width - 4, height - 4, theme.noiseColor, 8, 9);
        }
    }

    public static void drawCardSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawRoundedRect(x, y, width, height, radius, theme.cardFill);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(38, height - 2), theme.cardHighlightStart, theme.cardHighlightEnd);
        drawInnerBorder(x, y, width, height, radius, theme.cardBorder);
        if (!theme.glass) {
            drawRectOutline(x, y, width, height, 1, theme.cardBorder);
        }
    }

    public static void drawSoftCardSurface(UiTheme theme, int x, int y, int width, int height, int radius) {
        drawRoundedRect(x, y, width, height, radius, theme.cardFill);
        drawVerticalGradient(x + 1, y + 1, width - 2, Math.min(30, height - 2), theme.cardHighlightStart, theme.cardHighlightEnd);
        drawRect(x + 1, y + 1, width - 2, 1, theme.cardBorder);
        drawRect(x + 1, y + height - 2, width - 2, 1, withAlpha(theme.cardBorder, 80));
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

        int columnGap = 1;
        int columnWidth = Math.max(tileSize, (width - (values.length - 1) * columnGap) / values.length);
        int maxTiles = Math.max(1, height / tileSize);

        for (int index = 0; index < values.length; index++) {
            int columnX = x + index * (columnWidth + columnGap);
            int columnHeight = Math.min(height, maxTiles * tileSize);
            drawRect(columnX, y, columnWidth, columnHeight, emptyColor);

            if (maxValue <= 0 || values[index] <= 0) {
                continue;
            }

            double ratio = Math.min(1.0D, values[index] / (double) maxValue);
            int fillTiles = Math.max(1, (int) Math.round(ratio * maxTiles));
            int fillHeight = Math.min(columnHeight, fillTiles * tileSize);
            drawRect(columnX, y + columnHeight - fillHeight, columnWidth, fillHeight, fillColor);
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
        int columnGap = 1;
        int groupWidth = Math.max(tileSize * 2 + 1, (width - (length - 1) * columnGap) / length);
        int barWidth = Math.max(tileSize, (groupWidth - 1) / 2);
        int maxTiles = Math.max(1, height / tileSize);

        for (int index = 0; index < length; index++) {
            int groupX = x + index * (groupWidth + columnGap);
            int columnHeight = Math.min(height, maxTiles * tileSize);

            drawRect(groupX, y, barWidth, columnHeight, emptyColor);
            drawRect(groupX + barWidth + 1, y, barWidth, columnHeight, emptyColor);

            if (maxValue > 0 && index < first.length && first[index] > 0) {
                int fillTiles = Math.max(1, (int) Math.round(Math.min(1.0D, first[index] / (double) maxValue) * maxTiles));
                int fillHeight = Math.min(columnHeight, fillTiles * tileSize);
                drawRect(groupX, y + columnHeight - fillHeight, barWidth, fillHeight, firstColor);
            }

            if (maxValue > 0 && index < second.length && second[index] > 0) {
                int fillTiles = Math.max(1, (int) Math.round(Math.min(1.0D, second[index] / (double) maxValue) * maxTiles));
                int fillHeight = Math.min(columnHeight, fillTiles * tileSize);
                drawRect(groupX + barWidth + 1, y + columnHeight - fillHeight, barWidth, fillHeight, secondColor);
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
