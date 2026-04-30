package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

import java.util.Locale;

/**
 * BridgeLab-owned HUD editor.
 */
public final class BridgeLabHudEditorGui extends OneUIScreen {

    private static final int BASE_WIDTH = 800;
    private static final int BASE_HEIGHT = 450;

    private final GuiScreen parent;
    private int hudX;
    private int hudY;
    private float hudScale;

    BridgeLabHudEditorGui(GuiScreen parent) {
        this.parent = parent;
        this.hudX = BridgeLabUiSettingsBridge.currentHudX();
        this.hudY = BridgeLabUiSettingsBridge.currentHudY();
        this.hudScale = BridgeLabUiSettingsBridge.currentHudScale();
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
        int screenWidth = UResolution.getWindowWidth();
        int screenHeight = UResolution.getWindowHeight();
        float margin = 36.0F;
        float scale = Math.min((screenWidth - margin * 2.0F) / BASE_WIDTH,
            (screenHeight - 142.0F) / BASE_HEIGHT);
        scale = Math.max(0.75F, Math.min(1.25F, scale));
        float stageX = (screenWidth - BASE_WIDTH * scale) / 2.0F;
        float stageY = 76.0F;

        renderer.drawRoundedRect(vg, 0, 0, screenWidth, screenHeight,
            BridgeLabVisuals.withAlpha(BridgeLabColors.BACKGROUND, 230), 0.0F);
        renderer.drawText(vg, "Edit HUD", margin, 44.0F, BridgeLabColors.TEXT, 24.0F, Fonts.SEMIBOLD);
        renderer.drawText(vg, "Drag the preview, adjust scale, then save.", margin, 66.0F,
            BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);

        renderer.drawDropShadow(vg, stageX, stageY, BASE_WIDTH * scale, BASE_HEIGHT * scale, 20.0F, 0.0F, 8.0F);
        renderer.drawRoundedRect(vg, stageX, stageY, BASE_WIDTH * scale, BASE_HEIGHT * scale,
            BridgeLabColors.PANEL, 14.0F);
        renderer.drawHollowRoundRect(vg, stageX, stageY, BASE_WIDTH * scale, BASE_HEIGHT * scale,
            BridgeLabColors.BORDER_SOFT, 14.0F, 1.0F);

        float previewX = stageX + hudX * scale;
        float previewY = stageY + hudY * scale;
        float previewW = 210.0F * hudScale * scale;
        float previewH = 70.0F * hudScale * scale;
        if (mouse.beginDrag("HUD Preview", previewX, previewY, previewW, previewH) || mouse.isDragging("HUD Preview")) {
            hudX = clampInt(Math.round((mouse.mouseX() - stageX - previewW / 2.0F) / scale), 0, 800);
            hudY = clampInt(Math.round((mouse.mouseY() - stageY - previewH / 2.0F) / scale), 0, 450);
        }

        renderer.drawRoundedRect(vg, previewX, previewY, previewW, previewH,
            BridgeLabVisuals.withAlpha(BridgeLabColors.CARD, 240), 10.0F);
        renderer.drawHollowRoundRect(vg, previewX, previewY, previewW, previewH,
            BridgeLabColors.ACCENT, 10.0F, 1.5F);
        renderer.drawText(vg, "BridgeLab", previewX + 14.0F * hudScale * scale,
            previewY + 24.0F * hudScale * scale, BridgeLabColors.TEXT, 14.0F * hudScale * scale, Fonts.SEMIBOLD);
        renderer.drawText(vg, "Live HUD preview", previewX + 14.0F * hudScale * scale,
            previewY + 46.0F * hudScale * scale, BridgeLabColors.TEXT_MUTED, 11.0F * hudScale * scale, Fonts.MEDIUM);

        float controlsY = screenHeight - 54.0F;
        drawScaleSlider(vg, mouse, margin, controlsY);
        drawButton(vg, mouse, "Reset", screenWidth - 286.0F, controlsY - 6.0F, 104.0F, false);
        drawButton(vg, mouse, "Done", screenWidth - 166.0F, controlsY - 6.0F, 104.0F, true);

        String meta = String.format(Locale.US, "Position %d, %d  |  Scale %.2fx",
            Integer.valueOf(hudX), Integer.valueOf(hudY), Float.valueOf(hudScale));
        renderer.drawText(vg, meta, margin, screenHeight - 20.0F, BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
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
        float trackX = x + 72.0F;
        float trackW = 300.0F;
        float trackY = y + 9.0F;
        if (mouse.beginDrag("HUD Scale", trackX, trackY - 10.0F, trackW, 28.0F) || mouse.isDragging("HUD Scale")) {
            float position = clamp((mouse.mouseX() - trackX) / trackW, 0.0F, 1.0F);
            hudScale = Math.round((0.60F + position * 0.65F) * 100.0F) / 100.0F;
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
                BridgeLabUiSettingsBridge.setHudPositionAndScale(hudX, hudY, hudScale);
            } else {
                BridgeLabUiSettingsBridge.setHudPositionAndScale(hudX, hudY, hudScale);
                close();
            }
        }
    }

    private void close() {
        Minecraft.getMinecraft().displayGuiScreen(parent == null ? new BridgeLabGui() : parent);
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
