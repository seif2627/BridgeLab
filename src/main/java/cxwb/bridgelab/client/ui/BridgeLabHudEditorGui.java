package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cxwb.bridgelab.BridgeLabMod;
import cxwb.bridgelab.client.BridgeLabEventHandler;
import cxwb.bridgelab.client.hud.BridgeLabHudRenderer;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;

import java.util.Locale;

/**
 * BridgeLab-owned HUD editor.
 */
public final class BridgeLabHudEditorGui extends OneUIScreen {

    private static final int PREVIEW_PADDING = 8;
    private static final int SNAP_THRESHOLD = 8;

    private final GuiScreen parent;
    private int hudX;
    private int hudY;
    private float hudScale;
    private boolean showVerticalGuide;
    private boolean showHorizontalGuide;

    BridgeLabHudEditorGui(GuiScreen parent) {
        this.parent = parent;
        this.hudX = BridgeLabUiSettingsBridge.currentHudX();
        this.hudY = BridgeLabUiSettingsBridge.currentHudY();
        this.hudScale = BridgeLabUiSettingsBridge.currentHudScale();
        clampHudPosition();
        BridgeLabUiSettingsBridge.applyBridgeLabThemeFromRuntime();
    }

    @Override
    public void draw(long vg, float partialTicks, InputHandler inputHandler) {
        if (inputHandler == null) {
            inputHandler = new InputHandler();
            inputHandler.blockAllInput();
        }
        BridgeLabMouseState mouse = BridgeLabMouseState.capture(inputHandler);
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        int windowWidth = UResolution.getWindowWidth();
        int windowHeight = UResolution.getWindowHeight();
        ScaledResolution gameResolution = new ScaledResolution(Minecraft.getMinecraft());
        int gameWidth = Math.max(1, gameResolution.getScaledWidth());
        int gameHeight = Math.max(1, gameResolution.getScaledHeight());
        float margin = 36.0F;
        float maxStageW = Math.max(240.0F, windowWidth - margin * 2.0F);
        float maxStageH = Math.max(180.0F, windowHeight - 142.0F);
        float stageScale = Math.min(maxStageW / gameWidth, maxStageH / gameHeight);
        stageScale = Math.max(0.50F, Math.min(1.60F, stageScale));
        float stageW = gameWidth * stageScale;
        float stageH = gameHeight * stageScale;
        float stageX = (windowWidth - stageW) / 2.0F;
        float stageY = 76.0F;

        renderer.drawRoundedRect(vg, 0, 0, windowWidth, windowHeight,
            BridgeLabVisuals.withAlpha(BridgeLabColors.BACKGROUND, 230), 0.0F);
        renderer.drawText(vg, "Edit HUD", margin, 44.0F, BridgeLabColors.TEXT, 24.0F, Fonts.SEMIBOLD);
        renderer.drawText(vg, "Drag the preview, adjust scale, then save.", margin, 66.0F,
            BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);

        renderer.drawDropShadow(vg, stageX, stageY, stageW, stageH, 20.0F, 0.0F, 8.0F);
        renderer.drawRoundedRect(vg, stageX, stageY, stageW, stageH,
            BridgeLabColors.PANEL, 14.0F);
        renderer.drawHollowRoundRect(vg, stageX, stageY, stageW, stageH,
            BridgeLabColors.BORDER_SOFT, 14.0F, 1.0F);

        clampHudPosition();
        BridgeLabHudRenderer hudRenderer = getHudRenderer();
        BridgeLabHudRenderer.HudCard card = hudRenderer.measureEditorPreviewCard(hudScale);
        float runtimeW = card.scaledWidth;
        float runtimeH = card.scaledHeight;
        float previewW = Math.max(42.0F, runtimeW / gameWidth * stageW);
        float previewH = Math.max(24.0F, runtimeH / gameHeight * stageH);
        float previewX = stageX + hudX / (float) gameWidth * stageW;
        float previewY = stageY + hudY / (float) gameHeight * stageH;
        showVerticalGuide = false;
        showHorizontalGuide = false;
        if (mouse.beginDrag("HUD Preview", previewX, previewY, previewW, previewH) || mouse.isDragging("HUD Preview")) {
            float desiredRuntimeX = (mouse.mouseX() - stageX) / Math.max(1.0F, stageW) * gameWidth - runtimeW / 2.0F;
            float desiredRuntimeY = (mouse.mouseY() - stageY) / Math.max(1.0F, stageH) * gameHeight - runtimeH / 2.0F;
            float[] snapped = applySnap(desiredRuntimeX, desiredRuntimeY, runtimeW, runtimeH, gameWidth, gameHeight);
            hudX = Math.round(snapped[0]);
            hudY = Math.round(snapped[1]);
            clampHudPosition();
            card = hudRenderer.measureEditorPreviewCard(hudScale);
            runtimeW = card.scaledWidth;
            runtimeH = card.scaledHeight;
            previewW = Math.max(42.0F, runtimeW / gameWidth * stageW);
            previewH = Math.max(24.0F, runtimeH / gameHeight * stageH);
            previewX = stageX + hudX / (float) gameWidth * stageW;
            previewY = stageY + hudY / (float) gameHeight * stageH;
        }

        if (showVerticalGuide) {
            renderer.drawLine(vg, stageX + stageW / 2.0F, stageY + 8.0F, stageX + stageW / 2.0F,
                stageY + stageH - 8.0F, 1.2F, BridgeLabVisuals.withAlpha(BridgeLabColors.ACCENT, 128));
        }
        if (showHorizontalGuide) {
            renderer.drawLine(vg, stageX + 8.0F, stageY + stageH / 2.0F, stageX + stageW - 8.0F,
                stageY + stageH / 2.0F, 1.2F, BridgeLabVisuals.withAlpha(BridgeLabColors.ACCENT, 128));
        }

        BridgeLabHudRenderer.drawHudCard(vg, card, previewX, previewY,
            card.renderScale * stageScale, mouse.isDragging("HUD Preview"), true);

        float controlsY = windowHeight - 54.0F;
        drawScaleSlider(vg, mouse, margin, controlsY);
        drawButton(vg, mouse, "Reset", windowWidth - 286.0F, controlsY - 6.0F, 104.0F, false);
        drawButton(vg, mouse, "Done", windowWidth - 166.0F, controlsY - 6.0F, 104.0F, true);

        String meta = String.format(Locale.US, "Position %d, %d  |  Scale %.2fx",
            Integer.valueOf(hudX), Integer.valueOf(hudY), Float.valueOf(hudScale));
        renderer.drawText(vg, meta, margin, windowHeight - 20.0F, BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            saveAndClose();
            return;
        }
        if (keyCode == Keyboard.KEY_C) {
            centerHud();
            return;
        }
        int step = GuiScreen.isShiftKeyDown() ? 10 : 1;
        if (keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_RIGHT
            || keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            if (keyCode == Keyboard.KEY_LEFT) {
                hudX -= step;
            } else if (keyCode == Keyboard.KEY_RIGHT) {
                hudX += step;
            } else if (keyCode == Keyboard.KEY_UP) {
                hudY -= step;
            } else {
                hudY += step;
            }
            clampHudPosition();
            return;
        }
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void drawScaleSlider(long vg, BridgeLabMouseState mouse, float x, float y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float trackX = x + 52.0F;
        float trackW = 300.0F;
        float trackY = y + 9.0F;
        if (mouse.beginDrag("HUD Scale", trackX, trackY - 10.0F, trackW, 28.0F) || mouse.isDragging("HUD Scale")) {
            float position = clamp((mouse.mouseX() - trackX) / trackW, 0.0F, 1.0F);
            hudScale = Math.round((0.60F + position * 0.65F) * 100.0F) / 100.0F;
            clampHudPosition();
        }
        float position = clamp((hudScale - 0.60F) / 0.65F, 0.0F, 1.0F);
        renderer.drawText(vg, "Scale", x, y + 15.0F, BridgeLabColors.TEXT_MUTED, 13.0F, Fonts.MEDIUM);
        renderer.drawRoundedRect(vg, trackX, trackY, trackW, 5.0F, BridgeLabColors.CONTROL_TRACK, 3.0F);
        renderer.drawRoundedRect(vg, trackX, trackY, trackW * position, 5.0F, BridgeLabColors.ACCENT, 3.0F);
        renderer.drawCircle(vg, trackX + trackW * position, trackY + 2.5F, 9.0F, BridgeLabColors.WHITE);
        renderer.drawCircle(vg, trackX + trackW * position, trackY + 2.5F, 5.0F, BridgeLabColors.ACCENT);
    }

    private void drawButton(long vg, BridgeLabMouseState mouse, String label, float x, float y, float width, boolean primary) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouse.isHovered(x, y, width, 34.0F);
        int color = primary
            ? (hovered ? BridgeLabColors.ACCENT_HOVER : BridgeLabColors.ACCENT)
            : (hovered ? BridgeLabColors.FIELD_HOVER : BridgeLabColors.FIELD);
        int text = primary ? BridgeLabColors.WHITE : BridgeLabColors.TEXT;
        renderer.drawRoundedRect(vg, x, y, width, 34.0F, color, 10.0F);
        float textWidth = renderer.getTextWidth(vg, label, 13.0F, Fonts.MEDIUM);
        renderer.drawText(vg, label, x + (width - textWidth) / 2.0F,
            BridgeLabVisuals.textBaseline(y, 34.0F, 13.0F), text, 13.0F, Fonts.MEDIUM);
        if (mouse.consumeClick(label, x, y, width, 34.0F)) {
            if ("Reset".equals(label)) {
                hudX = 10;
                hudY = 10;
                hudScale = 1.0F;
                clampHudPosition();
                BridgeLabUiSettingsBridge.setHudPositionAndScale(hudX, hudY, hudScale);
            } else {
                saveAndClose();
            }
        }
    }

    private void saveAndClose() {
        clampHudPosition();
        BridgeLabUiSettingsBridge.setHudPositionAndScale(hudX, hudY, hudScale);
        close();
    }

    private void close() {
        Minecraft.getMinecraft().displayGuiScreen(parent == null ? new BridgeLabGui() : parent);
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private void clampHudPosition() {
        ScaledResolution resolution = new ScaledResolution(Minecraft.getMinecraft());
        int screenWidth = Math.max(1, resolution.getScaledWidth());
        int screenHeight = Math.max(1, resolution.getScaledHeight());
        BridgeLabHudRenderer.HudCard card = getHudRenderer().measureEditorPreviewCard(hudScale);
        int runtimeW = card.scaledWidth;
        int runtimeH = card.scaledHeight;
        int minRuntimeX = PREVIEW_PADDING;
        int minRuntimeY = PREVIEW_PADDING;
        int maxRuntimeX = Math.max(minRuntimeX, screenWidth - runtimeW - PREVIEW_PADDING);
        int maxRuntimeY = Math.max(minRuntimeY, screenHeight - runtimeH - PREVIEW_PADDING);
        hudX = clampInt(hudX, minRuntimeX, maxRuntimeX);
        hudY = clampInt(hudY, minRuntimeY, maxRuntimeY);
    }

    private float[] applySnap(float runtimeX, float runtimeY, float runtimeW, float runtimeH,
                              int screenWidth, int screenHeight) {
        showVerticalGuide = false;
        showHorizontalGuide = false;
        float centerX = runtimeX + runtimeW / 2.0F;
        float centerY = runtimeY + runtimeH / 2.0F;
        float screenCenterX = screenWidth / 2.0F;
        float screenCenterY = screenHeight / 2.0F;
        if (Math.abs(centerX - screenCenterX) <= SNAP_THRESHOLD) {
            runtimeX = screenCenterX - runtimeW / 2.0F;
            showVerticalGuide = true;
        }
        if (Math.abs(centerY - screenCenterY) <= SNAP_THRESHOLD) {
            runtimeY = screenCenterY - runtimeH / 2.0F;
            showHorizontalGuide = true;
        }
        int maxX = Math.max(PREVIEW_PADDING, Math.round(screenWidth - runtimeW - PREVIEW_PADDING));
        int maxY = Math.max(PREVIEW_PADDING, Math.round(screenHeight - runtimeH - PREVIEW_PADDING));
        runtimeX = clamp(runtimeX, PREVIEW_PADDING, maxX);
        runtimeY = clamp(runtimeY, PREVIEW_PADDING, maxY);
        return new float[] {runtimeX, runtimeY};
    }

    private void centerHud() {
        ScaledResolution resolution = new ScaledResolution(Minecraft.getMinecraft());
        int screenWidth = Math.max(1, resolution.getScaledWidth());
        int screenHeight = Math.max(1, resolution.getScaledHeight());
        BridgeLabHudRenderer.HudCard card = getHudRenderer().measureEditorPreviewCard(hudScale);
        hudX = Math.round((screenWidth - card.scaledWidth) / 2.0F);
        hudY = Math.round((screenHeight - card.scaledHeight) / 2.0F);
        clampHudPosition();
    }

    private BridgeLabHudRenderer getHudRenderer() {
        BridgeLabMod mod = BridgeLabMod.getInstance();
        BridgeLabEventHandler eventHandler = mod == null ? null : mod.getEventHandler();
        if (eventHandler != null) {
            return eventHandler.getHudRenderer();
        }
        return new BridgeLabHudRenderer(mod == null ? null : mod.getEngine(), mod == null ? null : mod.getConfig());
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
