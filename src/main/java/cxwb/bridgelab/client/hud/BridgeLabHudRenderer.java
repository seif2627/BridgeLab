package cxwb.bridgelab.client.hud;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cxwb.bridgelab.client.ui.BridgeLabGui;
import cxwb.bridgelab.client.ui.BridgeLabVisuals;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;
import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.BridgingState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * BridgeLab-owned HUD renderer for live gameplay and the HUD editor preview.
 */
public class BridgeLabHudRenderer {

    private static final float UI_REFERENCE_SCALE_FACTOR = 2.0F;
    private static final int HUD_MARGIN = 8;
    private static final int HUD_MIN_WIDTH = 238;
    private static final int HUD_MAX_WIDTH = 300;
    private static final int HUD_MAX_HINT_LINES = 2;
    private static final int HUD_PADDING = 12;
    private static final int HUD_RADIUS = 11;
    private static final int LINE_GAP = 13;

    public static final class HudBounds {
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        public HudBounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    public static final class HudCard {
        public final int rawWidth;
        public final int rawHeight;
        public final int scaledWidth;
        public final int scaledHeight;
        public final float renderScale;
        public final String title;
        public final String stateText;
        public final String primaryText;
        public final String secondaryText;
        public final List<String> hintLines;
        public final int stateColor;

        private HudCard(int rawWidth, int rawHeight, float renderScale, String title, String stateText,
                        String primaryText, String secondaryText, List<String> hintLines, int stateColor) {
            this.rawWidth = rawWidth;
            this.rawHeight = rawHeight;
            this.renderScale = renderScale;
            this.scaledWidth = Math.round(rawWidth * renderScale);
            this.scaledHeight = Math.round(rawHeight * renderScale);
            this.title = title;
            this.stateText = stateText;
            this.primaryText = primaryText;
            this.secondaryText = secondaryText;
            this.hintLines = hintLines;
            this.stateColor = stateColor;
        }
    }

    private final Minecraft mc;
    private final BridgeLabDetectionEngine engine;
    private final BridgeLabConfig config;

    public BridgeLabHudRenderer(BridgeLabDetectionEngine engine, BridgeLabConfig config) {
        this.mc = Minecraft.getMinecraft();
        this.engine = engine;
        this.config = config;
    }

    public void render() {
        if (mc.gameSettings.hideGUI || mc.thePlayer == null) {
            return;
        }
        if (mc.currentScreen instanceof BridgeLabGui) {
            return;
        }

        if (!config.isHudEnabled()) {
            renderFirstRunHint();
            return;
        }

        BridgeLabColors.apply(config.getTheme(), config.getAccentColor());
        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, new LongConsumer() {
                @Override
                public void accept(long vg) {
                    HudCard card = measureHudCard(config.getHudScale());
                    HudBounds bounds = clampHudBounds(config.getHudX(), config.getHudY(), card);
                    drawHudCard(vg, card, bounds.x, bounds.y, card.renderScale, false, false);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void renderFirstRunHint() {
        if (!config.isFirstRunHintEnabled()) {
            return;
        }

        BridgeLabColors.apply(config.getTheme(), config.getAccentColor());
        String text = "BridgeLab - Press " + describeKey(config.getOpenPanelKeyCode());
        final int hintWidth = Math.round(Math.max(190.0F, estimateTextWidth(text, 12.0F) + 18.0F));
        final int hintX = scaleBaseUiCoordinate(mc, 10);
        final int hintY = scaleBaseUiCoordinate(mc, 10);
        try {
            NanoVGHelper.INSTANCE.setupAndDraw(true, new LongConsumer() {
                @Override
                public void accept(long vg) {
                    NanoVGHelper renderer = NanoVGHelper.INSTANCE;
                    renderer.drawDropShadow(vg, hintX, hintY, hintWidth, 22.0F, 10.0F, 0.0F, 4.0F);
                    renderer.drawRoundedRect(vg, hintX, hintY, hintWidth, 22.0F,
                        BridgeLabVisuals.withAlpha(BridgeLabColors.CARD, 236), 8.0F);
                    renderer.drawHollowRoundRect(vg, hintX, hintY, hintWidth, 22.0F,
                        BridgeLabColors.BORDER_SOFT, 8.0F, 1.0F);
                    renderer.drawRoundedRect(vg, hintX, hintY, 3.0F, 22.0F, BridgeLabColors.ACCENT, 8.0F);
                    renderer.drawText(vg, text, hintX + 9.0F, hintY + 14.5F,
                        BridgeLabColors.TEXT, 12.0F, Fonts.MEDIUM);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    public HudCard measureHudCard(float configuredScale) {
        BridgingState state = engine == null ? BridgingState.IDLE : engine.getState();
        BridgeLabDetectionEngine.DebugSnapshot snapshot = engine == null ? null : engine.getLastDebugSnapshot();
        return measureHudCard(state, snapshot, configuredScale, false);
    }

    public HudCard measureEditorPreviewCard(float configuredScale) {
        BridgingState state = engine == null ? BridgingState.IDLE : engine.getState();
        BridgeLabDetectionEngine.DebugSnapshot snapshot = engine == null ? null : engine.getLastDebugSnapshot();
        return measureHudCard(state, snapshot, configuredScale, true);
    }

    public HudBounds getHudBounds() {
        return clampHudBounds(config.getHudX(), config.getHudY(), measureHudCard(config.getHudScale()));
    }

    public HudBounds getHudBoundsFor(int x, int y, float scale) {
        return clampHudBounds(x, y, measureHudCard(scale));
    }

    public HudBounds clampHudBounds(int x, int y, HudCard card) {
        ScaledResolution resolution = new ScaledResolution(mc);
        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        int margin = Math.max(4, HUD_MARGIN);
        int maxX = Math.max(margin, screenWidth - card.scaledWidth - margin);
        int maxY = Math.max(margin, screenHeight - card.scaledHeight - margin);
        return new HudBounds(clamp(x, margin, maxX), clamp(y, margin, maxY), card.scaledWidth, card.scaledHeight);
    }

    public static void drawHudCard(long vg, HudCard card, float x, float y, float stageScale,
                                   boolean selected, boolean showOutline) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float width = card.rawWidth * stageScale;
        float height = card.rawHeight * stageScale;
        float radius = HUD_RADIUS * stageScale;
        float padding = HUD_PADDING * stageScale;
        float logo = 22.0F * stageScale;
        float accentW = 4.0F * stageScale;
        float headerY = y + padding;
        float textX = x + padding + logo + 9.0F * stageScale;
        float titleSize = 15.0F * stageScale;
        float bodySize = 12.0F * stageScale;
        float smallSize = 11.0F * stageScale;
        float pillW = Math.max(58.0F * stageScale,
            renderer.getTextWidth(vg, card.stateText, smallSize, Fonts.MEDIUM) + 18.0F * stageScale);
        float pillX = x + width - padding - pillW;
        float pillY = y + padding + 2.0F * stageScale;

        renderer.drawDropShadow(vg, x, y, width, height, 16.0F * stageScale, 0.0F, 7.0F * stageScale);
        renderer.drawRoundedRect(vg, x, y, width, height, BridgeLabVisuals.withAlpha(BridgeLabColors.CARD, 236), radius);
        renderer.drawHollowRoundRect(vg, x, y, width, height, BridgeLabColors.BORDER_SOFT, radius, Math.max(1.0F, stageScale));
        renderer.drawRoundedRect(vg, x, y, accentW, height, BridgeLabColors.ACCENT, radius);
        renderer.drawRoundedRect(vg, x + padding, headerY, logo, logo,
            BridgeLabVisuals.withAlpha(BridgeLabColors.ACCENT, 40), 7.0F * stageScale);
        renderer.drawText(vg, "BL", x + padding + 4.0F * stageScale,
            headerY + 15.0F * stageScale, BridgeLabColors.ACCENT, 11.0F * stageScale, Fonts.SEMIBOLD);
        renderer.drawText(vg, card.title, textX, headerY + 15.0F * stageScale,
            BridgeLabColors.TEXT, titleSize, Fonts.SEMIBOLD);
        renderer.drawRoundedRect(vg, pillX, pillY, pillW, 18.0F * stageScale,
            BridgeLabVisuals.withAlpha(card.stateColor, 42), 9.0F * stageScale);
        renderer.drawHollowRoundRect(vg, pillX, pillY, pillW, 18.0F * stageScale,
            BridgeLabVisuals.withAlpha(card.stateColor, 115), 9.0F * stageScale, Math.max(1.0F, stageScale));
        renderer.drawText(vg, card.stateText,
            pillX + (pillW - renderer.getTextWidth(vg, card.stateText, smallSize, Fonts.MEDIUM)) / 2.0F,
            pillY + 12.5F * stageScale, card.stateColor, smallSize, Fonts.MEDIUM);
        renderer.drawRoundedRect(vg, x + padding, y + 38.0F * stageScale,
            width - padding * 2.0F, Math.max(1.0F, stageScale),
            BridgeLabVisuals.withAlpha(BridgeLabColors.BORDER, 76), 0.0F);
        renderer.drawText(vg, card.primaryText, x + padding, y + 61.0F * stageScale,
            BridgeLabColors.TEXT, bodySize, Fonts.MEDIUM);
        if (card.secondaryText != null && !card.secondaryText.isEmpty()) {
            renderer.drawText(vg, card.secondaryText, x + width - padding
                - renderer.getTextWidth(vg, card.secondaryText, smallSize, Fonts.MEDIUM),
                y + 61.0F * stageScale, BridgeLabColors.TEXT_MUTED, smallSize, Fonts.MEDIUM);
        }
        for (int index = 0; index < card.hintLines.size(); index++) {
            renderer.drawText(vg, card.hintLines.get(index), x + padding,
                y + (78.0F + index * LINE_GAP) * stageScale,
                BridgeLabColors.TEXT_MUTED, smallSize, Fonts.MEDIUM);
        }
        if (showOutline) {
            int color = selected ? BridgeLabColors.ACCENT : BridgeLabVisuals.withAlpha(BridgeLabColors.ACCENT, 128);
            renderer.drawHollowRoundRect(vg, x, y, width, height, color, radius, Math.max(1.5F, 1.5F * stageScale));
        }
    }

    private HudCard measureHudCard(BridgingState state, BridgeLabDetectionEngine.DebugSnapshot snapshot,
                                   float configuredScale, boolean editorPreview) {
        float renderScale = normalizedHudScale(configuredScale);
        int contentMaxWidth = HUD_MAX_WIDTH - HUD_PADDING * 2;
        boolean developerMode = config != null && config.isDeveloperModeEnabled();
        String title = "BridgeLab";
        String stateText = trimToWidth(BridgeLabDetectionEngine.getStateDisplayName(state), 68, 11.0F);
        String secondaryText = developerMode
            ? snapshot != null && snapshot.confidence > 0.0D
                ? Integer.toString((int) Math.round(snapshot.confidence * 100.0D)) + "%"
                : ""
            : config != null && config.getCoachingMode() == BridgeLabConfig.CoachingMode.OFF ? "Off"
                : engine != null && engine.isCoachReady() ? "Go" : "Hold";
        float secondaryWidth = secondaryText == null || secondaryText.isEmpty()
            ? 0.0F
            : estimateTextWidth(secondaryText, 11.0F);
        int primaryMaxWidth = Math.max(86, Math.round(contentMaxWidth - (secondaryWidth <= 0.0F ? 0.0F : secondaryWidth + 12.0F)));
        String primaryText = developerMode
            ? trimToWidth((engine == null ? 0 : engine.getPlacementsPerSecond()) + " placements/s", primaryMaxWidth, 12.0F)
            : trimToWidth((config == null ? "Guided" : config.getCoachingMode().getDisplayName()) + "  |  "
                + (engine == null ? "Ready" : engine.getCoachPatternText()), primaryMaxWidth, 12.0F);
        String hintText = developerMode
            ? (state == BridgingState.IDLE ? "Place a few blocks to lock in" : engine == null ? "" : engine.getHintText())
            : engine == null ? "" : engine.getCoachStatusText();
        if (editorPreview && (hintText == null || hintText.trim().isEmpty())) {
            hintText = "Live HUD preview";
        }
        List<String> hintLines = hintText == null || hintText.isEmpty()
            ? Collections.<String>emptyList()
            : wrapToWidth(hintText, contentMaxWidth, 11.0F);
        if (hintLines.size() > HUD_MAX_HINT_LINES) {
            hintLines = new ArrayList<String>(hintLines.subList(0, HUD_MAX_HINT_LINES));
            int lastIndex = hintLines.size() - 1;
            hintLines.set(lastIndex, trimToWidth(hintLines.get(lastIndex), contentMaxWidth - 8, 11.0F));
        }

        int pillWidth = Math.max(58, Math.round(estimateTextWidth(stateText, 11.0F) + 18.0F));
        int rawWidth = Math.max(HUD_MIN_WIDTH,
            Math.max(Math.round(estimateTextWidth(title, 15.0F)) + HUD_PADDING * 2 + 40 + pillWidth,
                Math.max(Math.round(estimateTextWidth(primaryText, 12.0F) + secondaryWidth + 12.0F),
                    Math.max(Math.round(secondaryWidth), getLongestLineWidth(hintLines))) + HUD_PADDING * 2));
        rawWidth = Math.min(HUD_MAX_WIDTH, rawWidth);
        int rawHeight = hintLines.isEmpty() ? 74 : 92 + (hintLines.size() - 1) * LINE_GAP;
        return new HudCard(rawWidth, rawHeight, renderScale, title, stateText, primaryText, secondaryText,
            hintLines, getStateColor(state));
    }

    private String describeKey(int keyCode) {
        if (keyCode == Keyboard.KEY_NONE) {
            return "Unbound";
        }
        String keyName = Keyboard.getKeyName(keyCode);
        if (keyName == null || keyName.trim().isEmpty()) {
            return "Key " + keyCode;
        }
        if ("EQUALS".equalsIgnoreCase(keyName)) {
            return "=";
        }
        if ("ESCAPE".equalsIgnoreCase(keyName)) {
            return "Esc";
        }
        return keyName;
    }

    private int getStateColor(BridgingState state) {
        if (state == BridgingState.ONE_STACK) {
            return 0xFFF59E0B;
        }
        if (state == BridgingState.SPEED_BRIDGE) {
            return BridgeLabColors.ACCENT;
        }
        return BridgeLabColors.TEXT_MUTED;
    }

    public static float getUiScaleCompensation(Minecraft mc) {
        if (mc == null) {
            return 1.0F;
        }
        ScaledResolution resolution = new ScaledResolution(mc);
        return UI_REFERENCE_SCALE_FACTOR / Math.max(1, resolution.getScaleFactor());
    }

    public static float getHudRenderScale(Minecraft mc, BridgeLabConfig config) {
        float configuredScale = config == null ? 1.0F : config.getHudScale();
        return normalizedHudScale(configuredScale);
    }

    public static float normalizedHudScale(float configuredScale) {
        return Math.max(0.60F, Math.min(1.25F, configuredScale));
    }

    public static float getDevOverlayRenderScale(Minecraft mc, BridgeLabConfig config) {
        float configuredScale = config == null ? 1.0F : config.getDevOverlayScale();
        return Math.max(0.75F, configuredScale) * getUiScaleCompensation(mc);
    }

    public static int scaleBaseUiCoordinate(Minecraft mc, int baseValue) {
        return Math.round(baseValue * getUiScaleCompensation(mc));
    }

    public static int unscaleBaseUiCoordinate(Minecraft mc, int runtimeValue) {
        float compensation = getUiScaleCompensation(mc);
        if (compensation <= 0.0001F) {
            return runtimeValue;
        }
        return Math.round(runtimeValue / compensation);
    }

    private int getLongestLineWidth(List<String> lines) {
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, Math.round(estimateTextWidth(line, 11.0F)));
        }
        return width;
    }

    private String trimToWidth(String text, int width, float fontSize) {
        if (text == null) {
            return "";
        }
        if (estimateTextWidth(text, fontSize) <= width) {
            return text;
        }
        String suffix = "..";
        int maxWidth = Math.max(8, Math.round(width - estimateTextWidth(suffix, fontSize)));
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (estimateTextWidth(builder.toString() + character, fontSize) > maxWidth) {
                break;
            }
            builder.append(character);
        }
        return builder.toString().trim() + suffix;
    }

    private List<String> wrapToWidth(String text, int width, float fontSize) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> lines = new ArrayList<String>();
        String[] words = text.trim().split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String candidate = line.length() == 0 ? word : line.toString() + " " + word;
            if (estimateTextWidth(candidate, fontSize) <= width) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }
            if (line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (estimateTextWidth(word, fontSize) > width) {
                lines.add(trimToWidth(word, width, fontSize));
            } else {
                line.append(word);
            }
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    private static float estimateTextWidth(String text, float fontSize) {
        if (text == null || text.isEmpty()) {
            return 0.0F;
        }
        float units = 0.0F;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == ' ') {
                units += 0.30F;
            } else if ("ilI.,:;|'!".indexOf(character) >= 0) {
                units += 0.28F;
            } else if ("mwMW@#%&".indexOf(character) >= 0) {
                units += 0.78F;
            } else if (Character.isUpperCase(character)) {
                units += 0.62F;
            } else {
                units += 0.54F;
            }
        }
        return units * fontSize;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
