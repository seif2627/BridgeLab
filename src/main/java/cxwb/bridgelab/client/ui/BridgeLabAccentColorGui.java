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
    private static final int SLIDER_WIDTH = 340;
    private static final int[] PRESETS = {
        0xFF22C55E, 0xFF14B8A6, 0xFF3B82F6, 0xFF8B5CF6, 0xFFF59E0B, 0xFFEF4444
    };

    private final GuiScreen parent;
    private int red;
    private int green;
    private int blue;
    private boolean hexFocused;
    private String hexText;

    BridgeLabAccentColorGui(GuiScreen parent) {
        this.parent = parent;
        int color = BridgeLabUiSettingsBridge.currentAccentColor();
        this.red = (color >> 16) & 0xFF;
        this.green = (color >> 8) & 0xFF;
        this.blue = color & 0xFF;
        this.hexText = toHex(currentColor());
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
        float x = (screenWidth - WIDTH) / 2.0F;
        float y = (screenHeight - HEIGHT) / 2.0F;

        renderer.drawRoundedRect(vg, 0, 0, screenWidth, screenHeight,
            BridgeLabVisuals.withAlpha(BridgeLabColors.BACKGROUND, 218), 0.0F);
        renderer.drawDropShadow(vg, x, y, WIDTH, HEIGHT, 36.0F, 0.0F, 12.0F);
        renderer.drawRoundedRect(vg, x, y, WIDTH, HEIGHT, BridgeLabColors.PANEL, 18.0F);
        renderer.drawHollowRoundRect(vg, x, y, WIDTH, HEIGHT, BridgeLabColors.BORDER_SOFT, 18.0F, 1.0F);

        renderer.drawText(vg, "Accent Color", x + 28.0F, y + 42.0F,
            BridgeLabColors.TEXT, 22.0F, Fonts.SEMIBOLD);
        renderer.drawText(vg, "BridgeLab UI", x + 28.0F, y + 66.0F,
            BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);

        float swatchX = x + 28.0F;
        float swatchY = y + 94.0F;
        renderer.drawRoundedRect(vg, swatchX, swatchY, 96.0F, 96.0F, currentColor(), 18.0F);
        renderer.drawHollowRoundRect(vg, swatchX, swatchY, 96.0F, 96.0F, BridgeLabColors.BORDER_SOFT, 18.0F, 1.0F);
        renderer.drawText(vg, hexText, swatchX, y + 218.0F, BridgeLabColors.TEXT, 16.0F, Fonts.SEMIBOLD);

        float sliderX = x + 164.0F;
        drawChannel(vg, mouse, "Red", sliderX, y + 98.0F, red, 0xFFEF4444);
        drawChannel(vg, mouse, "Green", sliderX, y + 150.0F, green, 0xFF22C55E);
        drawChannel(vg, mouse, "Blue", sliderX, y + 202.0F, blue, 0xFF3B82F6);

        drawHexField(vg, mouse, x + 28.0F, y + 254.0F);
        drawPresets(vg, mouse, x + 28.0F, y + 314.0F);
        drawButton(vg, mouse, "Reset", x + WIDTH - 252.0F, y + HEIGHT - 58.0F, 104.0F, false);
        drawButton(vg, mouse, "Done", x + WIDTH - 132.0F, y + HEIGHT - 58.0F, 104.0F, true);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        if (!hexFocused) {
            super.onKeyPressed(keyCode, typedChar, modifiers);
            return;
        }
        if (keyCode == Keyboard.KEY_BACK) {
            if (hexText.length() > 1) {
                hexText = hexText.substring(0, hexText.length() - 1);
                applyHexIfComplete();
            }
            return;
        }
        if (typedChar == '#') {
            hexText = "#";
            return;
        }
        if (isHexChar(typedChar) && hexText.length() < 7) {
            if (hexText.length() == 0) {
                hexText = "#";
            }
            hexText += Character.toUpperCase(typedChar);
            applyHexIfComplete();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void drawChannel(long vg, BridgeLabMouseState mouse, String label, float x, float y, int value, int color) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, label, x, y + 15.0F, BridgeLabColors.TEXT_MUTED, 13.0F, Fonts.MEDIUM);
        float trackX = x + 66.0F;
        float trackY = y + 8.0F;
        String dragKey = "Accent " + label;
        if (mouse.beginDrag(dragKey, trackX, trackY - 10.0F, SLIDER_WIDTH, 28.0F) || mouse.isDragging(dragKey)) {
            int next = Math.round(clamp((mouse.mouseX() - trackX) / SLIDER_WIDTH, 0.0F, 1.0F) * 255.0F);
            setChannel(label, next);
        }
        renderer.drawRoundedRect(vg, trackX, trackY, SLIDER_WIDTH, 6.0F, BridgeLabColors.CONTROL_TRACK, 3.0F);
        renderer.drawRoundedRect(vg, trackX, trackY, SLIDER_WIDTH * value / 255.0F, 6.0F, color, 3.0F);
        renderer.drawCircle(vg, trackX + SLIDER_WIDTH * value / 255.0F, trackY + 3.0F, 9.0F, BridgeLabColors.WHITE);
        String display = Integer.toString(value);
        float textWidth = renderer.getTextWidth(vg, display, 12.0F, Fonts.MEDIUM);
        renderer.drawText(vg, display, x + 426.0F - textWidth, y + 15.0F,
            BridgeLabColors.TEXT, 12.0F, Fonts.MEDIUM);
    }

    private void drawHexField(long vg, BridgeLabMouseState mouse, float x, float y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouse.isHovered(x, y, 220.0F, 40.0F);
        if (mouse.consumeClick("Accent Hex", x, y, 220.0F, 40.0F)) {
            hexFocused = true;
        } else if (mouse.hasAvailableClick() && !hovered) {
            hexFocused = false;
        }
        renderer.drawRoundedRect(vg, x, y, 220.0F, 40.0F, hovered ? BridgeLabColors.FIELD_HOVER : BridgeLabColors.FIELD, 10.0F);
        renderer.drawHollowRoundRect(vg, x, y, 220.0F, 40.0F,
            hexFocused ? BridgeLabColors.ACCENT : BridgeLabColors.BORDER_SOFT, 10.0F, hexFocused ? 1.35F : 1.0F);
        renderer.drawText(vg, hexText, x + 14.0F, BridgeLabVisuals.textBaseline(y, 40.0F, 13.0F),
            BridgeLabColors.TEXT, 13.0F, Fonts.MEDIUM);
    }

    private void drawPresets(long vg, BridgeLabMouseState mouse, float x, float y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, "Presets", x, y - 10.0F, BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);
        for (int i = 0; i < PRESETS.length; i++) {
            float swatchX = x + i * 42.0F;
            boolean hovered = mouse.isHovered(swatchX, y, 30.0F, 30.0F);
            renderer.drawRoundedRect(vg, swatchX, y, 30.0F, 30.0F, PRESETS[i], 9.0F);
            renderer.drawHollowRoundRect(vg, swatchX, y, 30.0F, 30.0F,
                hovered ? BridgeLabColors.TEXT : BridgeLabColors.BORDER_SOFT, 9.0F, 1.0F);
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
        float textWidth = renderer.getTextWidth(vg, label, 13.0F, Fonts.MEDIUM);
        renderer.drawText(vg, label, x + (width - textWidth) / 2.0F,
            BridgeLabVisuals.textBaseline(y, 34.0F, 13.0F), text, 13.0F, Fonts.MEDIUM);
        if (mouse.consumeClick(label, x, y, width, 34.0F)) {
            if ("Reset".equals(label)) {
                setColor(BridgeLabUiSettingsBridge.DEFAULT_ACCENT);
            } else {
                close();
            }
        }
    }

    private void setChannel(String label, int value) {
        int clamped = Math.max(0, Math.min(255, value));
        if ("Red".equals(label)) {
            if (red == clamped) {
                return;
            }
            red = clamped;
        } else if ("Green".equals(label)) {
            if (green == clamped) {
                return;
            }
            green = clamped;
        } else {
            if (blue == clamped) {
                return;
            }
            blue = clamped;
        }
        hexText = toHex(currentColor());
        BridgeLabUiSettingsBridge.setAccentColor(currentColor());
    }

    private void setColor(int color) {
        int normalized = 0xFF000000 | (color & 0x00FFFFFF);
        if (currentColor() == normalized) {
            return;
        }
        red = (normalized >> 16) & 0xFF;
        green = (normalized >> 8) & 0xFF;
        blue = normalized & 0xFF;
        hexText = toHex(currentColor());
        BridgeLabUiSettingsBridge.setAccentColor(currentColor());
    }

    private void applyHexIfComplete() {
        if (hexText.length() != 7) {
            return;
        }
        try {
            setColor(0xFF000000 | Integer.parseInt(hexText.substring(1), 16));
        } catch (NumberFormatException ignored) {
        }
    }

    private int currentColor() {
        return 0xFF000000 | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
    }

    private void close() {
        Minecraft.getMinecraft().displayGuiScreen(parent == null ? new BridgeLabGui() : parent);
    }

    private static boolean isHexChar(char ch) {
        return (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
    }

    private static String toHex(int color) {
        return String.format(Locale.US, "#%06X", Integer.valueOf(color & 0x00FFFFFF));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
