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
 * BridgeLab-owned accent picker.
 */
public final class BridgeLabAccentColorGui extends OneUIScreen {

    private static final int WIDTH = 560;
    private static final int HEIGHT = 420;
    private static final float CARD_MARGIN = 24.0F;
    private static final float CARD_MIN_WIDTH = 500.0F;
    private static final float CARD_MIN_HEIGHT = 390.0F;
    private static final float CARD_INSET = 28.0F;
    private static final int[] PRESETS = {
        0xFF22C55E, 0xFF14B8A6, 0xFF3B82F6, 0xFF8B5CF6, 0xFFF59E0B, 0xFFEF4444
    };

    private final GuiScreen parent;
    private final BridgeLabTextInputState hexInput = BridgeLabTextInputState.hexColor();
    private int red;
    private int green;
    private int blue;
    private String activeChannelDrag;
    private boolean channelDragDirty;

    BridgeLabAccentColorGui(GuiScreen parent) {
        this.parent = parent;
        int color = BridgeLabUiSettingsBridge.currentAccentColor();
        this.red = (color >> 16) & 0xFF;
        this.green = (color >> 8) & 0xFF;
        this.blue = color & 0xFF;
        this.hexInput.setText(toHex(currentColor()));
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
        float cardW = Math.max(CARD_MIN_WIDTH, Math.min(WIDTH, screenWidth - CARD_MARGIN * 2.0F));
        float cardH = Math.max(CARD_MIN_HEIGHT, Math.min(HEIGHT, screenHeight - CARD_MARGIN * 2.0F));
        float x = (screenWidth - cardW) / 2.0F;
        float y = (screenHeight - cardH) / 2.0F;

        renderer.drawRoundedRect(vg, 0, 0, screenWidth, screenHeight,
            BridgeLabVisuals.withAlpha(BridgeLabColors.BACKGROUND, 218), 0.0F);
        renderer.drawDropShadow(vg, x, y, cardW, cardH, 36.0F, 0.0F, 12.0F);
        renderer.drawRoundedRect(vg, x, y, cardW, cardH, BridgeLabColors.PANEL, 18.0F);
        renderer.drawHollowRoundRect(vg, x, y, cardW, cardH, BridgeLabColors.BORDER_SOFT, 18.0F, 1.0F);

        renderer.drawText(vg, "Accent Color", x + CARD_INSET, y + 42.0F,
            BridgeLabColors.TEXT, 22.0F, Fonts.SEMIBOLD);
        renderer.drawText(vg, "BridgeLab UI", x + CARD_INSET, y + 66.0F,
            BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);

        float swatchX = x + CARD_INSET;
        float swatchY = y + 94.0F;
        renderer.drawRoundedRect(vg, swatchX, swatchY, 96.0F, 96.0F, currentColor(), 18.0F);
        renderer.drawHollowRoundRect(vg, swatchX, swatchY, 96.0F, 96.0F, BridgeLabColors.BORDER_SOFT, 18.0F, 1.0F);
        renderer.drawText(vg, hexInput.getText(), swatchX, y + 218.0F, BridgeLabColors.TEXT, 16.0F, Fonts.SEMIBOLD);

        float sliderX = x + 164.0F;
        float valueW = 40.0F;
        float valueX = x + cardW - CARD_INSET - valueW;
        float trackX = sliderX + 66.0F;
        float trackW = Math.max(140.0F, valueX - 18.0F - trackX);
        drawChannel(vg, mouse, "Red", sliderX, y + 98.0F, red, 0xFFEF4444, trackW, valueX, valueW);
        drawChannel(vg, mouse, "Green", sliderX, y + 150.0F, green, 0xFF22C55E, trackW, valueX, valueW);
        drawChannel(vg, mouse, "Blue", sliderX, y + 202.0F, blue, 0xFF3B82F6, trackW, valueX, valueW);

        drawHexField(vg, mouse, x + CARD_INSET, y + 254.0F);
        drawPresets(vg, mouse, x + CARD_INSET, y + 314.0F);
        drawButton(vg, mouse, "Reset", x + cardW - 252.0F, y + cardH - 58.0F, 104.0F, false);
        drawButton(vg, mouse, "Done", x + cardW - 132.0F, y + cardH - 58.0F, 104.0F, true);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        if (!hexInput.isFocused()) {
            super.onKeyPressed(keyCode, typedChar, modifiers);
            return;
        }
        if (hexInput.handleKey(keyCode, typedChar)) {
            applyHexIfComplete();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void drawChannel(long vg, BridgeLabMouseState mouse, String label, float x, float y, int value,
                             int color, float trackW, float valueX, float valueW) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, label, x, y + 15.0F, BridgeLabColors.TEXT_MUTED, 13.0F, Fonts.MEDIUM);
        float trackX = x + 66.0F;
        float trackY = y + 8.0F;
        String dragKey = "Accent " + label;
        boolean dragStarted = mouse.beginDrag(dragKey, trackX, trackY - 10.0F, trackW, 28.0F);
        if (dragStarted) {
            activeChannelDrag = dragKey;
            channelDragDirty = false;
        }
        boolean dragging = mouse.isDragging(dragKey) || (dragKey.equals(activeChannelDrag) && mouse.isMouseDown());
        if (dragStarted || dragging) {
            int next = Math.round(clamp((mouse.mouseX() - trackX) / trackW, 0.0F, 1.0F) * 255.0F);
            if (setChannel(label, next)) {
                channelDragDirty = true;
            }
        }
        if (dragKey.equals(activeChannelDrag) && mouse.isReleasedThisFrame()) {
            if (channelDragDirty) {
                BridgeLabUiSettingsBridge.logAccentChanged(currentColor());
            }
            activeChannelDrag = null;
            channelDragDirty = false;
        }
        float knobX = trackX + trackW * value / 255.0F;
        renderer.drawRoundedRect(vg, trackX, trackY, trackW, 6.0F, BridgeLabColors.CONTROL_TRACK, 3.0F);
        renderer.drawRoundedRect(vg, trackX, trackY, knobX - trackX, 6.0F, color, 3.0F);
        renderer.drawCircle(vg, knobX, trackY + 3.0F, 9.0F, BridgeLabColors.WHITE);
        String display = Integer.toString(value);
        BridgeLabVisuals.drawCenteredText(vg, display, valueX, y, valueW, 22.0F,
            BridgeLabColors.TEXT, 12.0F, Fonts.MEDIUM);
    }

    private void drawHexField(long vg, BridgeLabMouseState mouse, float x, float y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouse.isHovered(x, y, 220.0F, 40.0F);
        if (mouse.consumeClick("Accent Hex", x, y, 220.0F, 40.0F)) {
            hexInput.setFocused(true);
        } else if (mouse.hasAvailableClick() && !hovered) {
            hexInput.setFocused(false);
        }
        renderer.drawRoundedRect(vg, x, y, 220.0F, 40.0F, hovered ? BridgeLabColors.FIELD_HOVER : BridgeLabColors.FIELD, 10.0F);
        renderer.drawHollowRoundRect(vg, x, y, 220.0F, 40.0F,
            hexInput.isFocused() ? BridgeLabColors.ACCENT : BridgeLabColors.BORDER_SOFT,
            10.0F, hexInput.isFocused() ? 1.35F : 1.0F);
        float textX = x + 14.0F;
        hexInput.drawSelection(vg, textX, y, 40.0F, 13.0F, Fonts.MEDIUM,
            BridgeLabVisuals.withAlpha(BridgeLabColors.ACCENT, 72));
        renderer.drawText(vg, hexInput.getText(), textX, BridgeLabVisuals.textBaseline(y, 40.0F, 13.0F),
            BridgeLabColors.TEXT, 13.0F, Fonts.MEDIUM);
        if (hexInput.isFocused() && (System.currentTimeMillis() / 520L) % 2L == 0L) {
            float caretX = hexInput.caretX(vg, textX, 13.0F, Fonts.MEDIUM);
            renderer.drawLine(vg, caretX, y + 11.0F, caretX, y + 29.0F, 1.0F, BridgeLabColors.TEXT_MUTED);
        }
    }

    private void drawPresets(long vg, BridgeLabMouseState mouse, float x, float y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, "Presets", x, y - 10.0F, BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);
        for (int i = 0; i < PRESETS.length; i++) {
            float swatchX = x + i * 42.0F;
            boolean hovered = mouse.isHovered(swatchX, y, 30.0F, 30.0F);
            boolean selected = (PRESETS[i] & 0x00FFFFFF) == (currentColor() & 0x00FFFFFF);
            renderer.drawRoundedRect(vg, swatchX, y, 30.0F, 30.0F, PRESETS[i], 9.0F);
            renderer.drawHollowRoundRect(vg, swatchX, y, 30.0F, 30.0F,
                selected ? BridgeLabColors.ACCENT : (hovered ? BridgeLabColors.TEXT : BridgeLabColors.BORDER_SOFT),
                9.0F, selected ? 2.0F : 1.0F);
            if (mouse.consumeClick("Accent Preset", swatchX, y, 30.0F, 30.0F)) {
                setColor(PRESETS[i]);
            }
        }
    }

    private void drawButton(long vg, BridgeLabMouseState mouse, String label, float x, float y, float width, boolean primary) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouse.isHovered(x, y, width, 34.0F);
        int color = primary
            ? (hovered ? BridgeLabColors.ACCENT_HOVER : BridgeLabColors.ACCENT)
            : (hovered ? BridgeLabColors.FIELD_HOVER : BridgeLabColors.FIELD);
        int text = primary ? BridgeLabColors.WHITE : BridgeLabColors.TEXT;
        renderer.drawRoundedRect(vg, x, y, width, 34.0F, color, 10.0F);
        BridgeLabVisuals.drawCenteredText(vg, label, x, y, width, 34.0F, text, 13.0F, Fonts.MEDIUM);
        if (mouse.consumeClick(label, x, y, width, 34.0F)) {
            if ("Reset".equals(label)) {
                setColor(BridgeLabUiSettingsBridge.DEFAULT_ACCENT);
            } else {
                saveAndClose();
            }
        }
    }

    private boolean setChannel(String label, int value) {
        int clamped = Math.max(0, Math.min(255, value));
        if ("Red".equals(label)) {
            if (red == clamped) {
                return false;
            }
            red = clamped;
        } else if ("Green".equals(label)) {
            if (green == clamped) {
                return false;
            }
            green = clamped;
        } else {
            if (blue == clamped) {
                return false;
            }
            blue = clamped;
        }
        updateHexFromColor();
        return true;
    }

    private void setColor(int color) {
        int normalized = 0xFF000000 | (color & 0x00FFFFFF);
        if (currentColor() == normalized) {
            return;
        }
        red = (normalized >> 16) & 0xFF;
        green = (normalized >> 8) & 0xFF;
        blue = normalized & 0xFF;
        updateHexFromColor();
        BridgeLabUiSettingsBridge.logAccentChanged(currentColor());
    }

    private void applyHexIfComplete() {
        if (hexInput.getText().length() != 7) {
            return;
        }
        try {
            setColor(0xFF000000 | Integer.parseInt(hexInput.getText().substring(1), 16));
        } catch (NumberFormatException ignored) {
        }
    }

    private void updateHexFromColor() {
        hexInput.setText(toHex(currentColor()));
    }

    private int currentColor() {
        return 0xFF000000 | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
    }

    private void close() {
        Minecraft.getMinecraft().displayGuiScreen(parent == null ? new BridgeLabGui() : parent);
    }

    private void saveAndClose() {
        int color = currentColor();
        BridgeLabUiSettingsBridge.setAccentColor(color);
        BridgeLabUiSettingsBridge.logAccentSaved(color);
        close();
    }

    private static String toHex(int color) {
        return String.format(Locale.US, "#%06X", Integer.valueOf(color & 0x00FFFFFF));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
