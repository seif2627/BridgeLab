package cxwb.ghostbridgecoach.client;

import cxwb.ghostbridgecoach.client.ui.UiDraw;
import cxwb.ghostbridgecoach.client.ui.UiTheme;
import cxwb.ghostbridgecoach.config.ModConfig;
import cxwb.ghostbridgecoach.features.DetectionEngine;
import cxwb.ghostbridgecoach.features.DetectionEngine.BridgingState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;

import java.util.List;

/**
 * Minimal HUD renderer for the visible gameplay states.
 */
public class LiveHudRenderer {

    private static final float UI_REFERENCE_SCALE_FACTOR = 2.0F;
    private static final int HUD_MARGIN = 10;
    private static final int HUD_MIN_WIDTH = 182;
    private static final int HUD_MAX_HINT_LINES = 2;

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

    private static final class HudLayout {
        private final int x;
        private final int y;
        private final int rawWidth;
        private final int rawHeight;
        private final int scaledWidth;
        private final int scaledHeight;
        private final String stateText;
        private final String rateText;
        private final String confidenceText;
        private final List<String> hintLines;

        private HudLayout(int x, int y, int rawWidth, int rawHeight, int scaledWidth, int scaledHeight,
                          String stateText, String rateText, String confidenceText, List<String> hintLines) {
            this.x = x;
            this.y = y;
            this.rawWidth = rawWidth;
            this.rawHeight = rawHeight;
            this.scaledWidth = scaledWidth;
            this.scaledHeight = scaledHeight;
            this.stateText = stateText;
            this.rateText = rateText;
            this.confidenceText = confidenceText;
            this.hintLines = hintLines;
        }
    }

    private final Minecraft mc;
    private final DetectionEngine engine;
    private final ModConfig config;

    public LiveHudRenderer(DetectionEngine engine, ModConfig config) {
        this.mc = Minecraft.getMinecraft();
        this.engine = engine;
        this.config = config;
    }

    public void render() {
        if (mc.gameSettings.hideGUI || mc.thePlayer == null) {
            return;
        }
        if (mc.currentScreen instanceof PanelGui) {
            return;
        }

        if (!config.isHudEnabled()) {
            renderFirstRunHint();
            return;
        }

        UiTheme theme = UiTheme.resolve(config.getTheme());
        BridgingState state = engine.getState();
        DetectionEngine.DebugSnapshot snapshot = engine.getLastDebugSnapshot();
        HudLayout layout = buildLayout(state, snapshot);
        int padding = 10;
        float hudScale = getHudRenderScale(mc, config);

        GlStateManager.pushMatrix();
        GlStateManager.translate(layout.x, layout.y, 0.0F);
        GlStateManager.scale(hudScale, hudScale, 1.0F);

        UiDraw.drawPanelSurface(theme, 0, 0, layout.rawWidth, layout.rawHeight, 8);
        UiDraw.drawRoundedRect(8, 7, 68, 12, 6, UiDraw.withAlpha(theme.accentStrong, 72));
        mc.fontRendererObj.drawString("Ghost Bridge Coach", padding, 9, theme.text);
        UiDraw.drawRoundedRect(layout.rawWidth - 62, 8, 52, 12, 6, UiDraw.withAlpha(getStateColor(theme, state), 68));
        mc.fontRendererObj.drawString(layout.stateText, layout.rawWidth - 58, 10, getStateColor(theme, state));
        mc.fontRendererObj.drawString(layout.rateText, padding, 25, theme.text);
        if (layout.confidenceText != null) {
            mc.fontRendererObj.drawString(layout.confidenceText,
                layout.rawWidth - mc.fontRendererObj.getStringWidth(layout.confidenceText) - 10, 25, theme.subtle);
        }
        for (int index = 0; index < layout.hintLines.size(); index++) {
            mc.fontRendererObj.drawString(layout.hintLines.get(index), padding, 40 + index * 10, theme.muted);
        }

        GlStateManager.popMatrix();
    }

    private void renderFirstRunHint() {
        if (!config.isFirstRunHintEnabled()) {
            return;
        }

        UiTheme theme = UiTheme.resolve(config.getTheme());
        String text = "Ghost Bridge Coach - Press " + describeKey(config.getOpenPanelKeyCode());
        int hintWidth = mc.fontRendererObj.getStringWidth(text) + 14;
        float hintScale = getUiScaleCompensation(mc);
        int hintX = scaleBaseUiCoordinate(mc, 10);
        int hintY = scaleBaseUiCoordinate(mc, 10);

        GlStateManager.pushMatrix();
        GlStateManager.translate(hintX, hintY, 0.0F);
        GlStateManager.scale(hintScale, hintScale, 1.0F);
        UiDraw.drawShadow(theme, 0, 0, hintWidth, 18, 7);
        UiDraw.drawRoundedRect(0, 0, hintWidth, 18, 7, theme.hintFill);
        UiDraw.drawRectOutline(1, 1, hintWidth - 2, 16, 1, theme.hintBorder);
        mc.fontRendererObj.drawString(text, 7, 6, theme.text);
        GlStateManager.popMatrix();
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

    private int getStateColor(UiTheme theme, BridgingState state) {
        if (state == BridgingState.ONE_STACK) {
            return theme.warning;
        }
        if (state == BridgingState.SPEED_BRIDGE) {
            return theme.toggleOn;
        }
        return theme.text;
    }

    public HudBounds getHudBounds() {
        if (mc.fontRendererObj == null) {
            return new HudBounds(config.getHudX(), config.getHudY(), 0, 0);
        }
        HudLayout layout = buildLayout(engine.getState(), engine.getLastDebugSnapshot());
        return new HudBounds(layout.x, layout.y, layout.scaledWidth, layout.scaledHeight);
    }

    private HudLayout buildLayout(BridgingState state, DetectionEngine.DebugSnapshot snapshot) {
        ScaledResolution scaledResolution = new ScaledResolution(mc);
        int screenWidth = scaledResolution.getScaledWidth();
        int screenHeight = scaledResolution.getScaledHeight();
        float hudScale = getHudRenderScale(mc, config);
        int hudMargin = Math.max(6, scaleBaseUiCoordinate(mc, HUD_MARGIN));
        int padding = 10;
        int availableRawWidth = Math.max(HUD_MIN_WIDTH,
            (int) Math.floor((screenWidth - hudMargin * 2) / Math.max(0.75F, hudScale)));
        int pillWidth = 58;
        int contentMaxWidth = Math.max(96, availableRawWidth - padding * 2);
        boolean developerMode = config.isDeveloperModeEnabled();

        String stateText = trimToWidth(DetectionEngine.getStateDisplayName(state), pillWidth - 10);
        String rateText = developerMode
            ? trimToWidth(engine.getPlacementsPerSecond() + " placements/s", contentMaxWidth)
            : trimToWidth(config.getCoachingMode().getDisplayName() + "  |  "
                + engine.getCoachPatternText(), contentMaxWidth);
        String hintText = developerMode
            ? (state == BridgingState.IDLE ? "Place a few blocks to lock in" : engine.getHintText())
            : engine.getCoachStatusText();
        List<String> hintLines = hintText == null || hintText.isEmpty()
            ? java.util.Collections.<String>emptyList()
            : mc.fontRendererObj.listFormattedStringToWidth(hintText, contentMaxWidth);
        if (hintLines.size() > HUD_MAX_HINT_LINES) {
            hintLines = new java.util.ArrayList<String>(hintLines.subList(0, HUD_MAX_HINT_LINES));
            int lastIndex = hintLines.size() - 1;
            hintLines.set(lastIndex, trimToWidth(hintLines.get(lastIndex), contentMaxWidth - 8));
        }

        String confidenceText = developerMode
            ? (snapshot.confidence > 0.0D
                ? Integer.toString((int) Math.round(snapshot.confidence * 100.0D)) + "%"
                : null)
            : config.getCoachingMode() == ModConfig.CoachingMode.OFF ? "Off"
                : engine.isCoachReady() ? "Go" : "Hold";
        int rawWidth = Math.max(HUD_MIN_WIDTH,
            Math.max(mc.fontRendererObj.getStringWidth("Ghost Bridge Coach") + padding * 2 + pillWidth,
                Math.max(mc.fontRendererObj.getStringWidth(rateText),
                    getLongestLineWidth(hintLines)) + padding * 2));
        rawWidth = Math.min(availableRawWidth, rawWidth);
        int rawHeight = 44 + hintLines.size() * 10;
        int scaledWidth = Math.round(rawWidth * hudScale);
        int scaledHeight = Math.round(rawHeight * hudScale);
        int x = clamp(scaleBaseUiCoordinate(mc, config.getHudX()), hudMargin,
            Math.max(hudMargin, screenWidth - scaledWidth - hudMargin));
        int y = clamp(scaleBaseUiCoordinate(mc, config.getHudY()), hudMargin,
            Math.max(hudMargin, screenHeight - scaledHeight - hudMargin));
        return new HudLayout(x, y, rawWidth, rawHeight, scaledWidth, scaledHeight, stateText, rateText, confidenceText, hintLines);
    }

    public static float getUiScaleCompensation(Minecraft mc) {
        if (mc == null) {
            return 1.0F;
        }
        ScaledResolution resolution = new ScaledResolution(mc);
        return UI_REFERENCE_SCALE_FACTOR / Math.max(1, resolution.getScaleFactor());
    }

    public static float getHudRenderScale(Minecraft mc, ModConfig config) {
        float configuredScale = config == null ? 1.0F : config.getHudScale();
        return Math.max(0.75F, configuredScale) * getUiScaleCompensation(mc);
    }

    public static float getDevOverlayRenderScale(Minecraft mc, ModConfig config) {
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
            width = Math.max(width, mc.fontRendererObj.getStringWidth(line));
        }
        return width;
    }

    private String trimToWidth(String text, int width) {
        if (text == null) {
            return "";
        }
        if (mc.fontRendererObj.getStringWidth(text) <= width) {
            return text;
        }
        return mc.fontRendererObj.trimStringToWidth(text, Math.max(8, width - mc.fontRendererObj.getStringWidth(".."))) + "..";
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
