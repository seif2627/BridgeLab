package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.hud.TextHud;
import cxwb.bridgelab.client.ui.theme.Theme;

import java.util.List;

public class BridgeLabHud extends TextHud {

    public BridgeLabHud() {
        this(true, 10, 10, 1.0F);
    }

    public BridgeLabHud(boolean enabled, int x, int y, float scale) {
        super(enabled, x, y);
        this.showInChat = true;
        this.showInDebug = false;
        this.showInGuis = false;
        this.ignoreCaching = true;
        this.background = true;
        this.rounded = true;
        this.border = true;
        this.cornerRadius = 8.0F;
        this.borderSize = 1.0F;
        this.paddingX = 8.0F;
        this.paddingY = 6.0F;
        setScale(scale, false);
        applyBridgeLabStyle(Theme.DARK, BridgeLabUiTheme.ACCENT_GREEN);
    }

    @Override
    protected void getLines(List<String> lines, boolean example) {
        BridgeLabOneConfig.fillHudLines(lines, example);
    }

    public void applyBridgeLabStyle(Theme theme) {
        applyBridgeLabStyle(theme, BridgeLabUiTheme.ACCENT_GREEN);
    }

    public void applyBridgeLabStyle(Theme theme, int accentColor) {
        if (theme == Theme.LIGHT) {
            this.bgColor = new OneColor(248, 250, 252, 238);
            this.borderColor = toColor(accentColor, 125);
            this.color = new OneColor(17, 24, 39, 255);
            this.cornerRadius = 8.0F;
            this.borderSize = 1.0F;
            this.paddingX = 8.0F;
            this.paddingY = 6.0F;
            return;
        }
        this.bgColor = new OneColor(21, 22, 23, 235);
        this.borderColor = toColor(accentColor, 125);
        this.color = new OneColor(248, 250, 252, 255);
        this.cornerRadius = 8.0F;
        this.borderSize = 1.0F;
        this.paddingX = 8.0F;
        this.paddingY = 6.0F;
    }

    public void setBridgeLabEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setBridgeLabPosition(int x, int y) {
        if (position != null) {
            position.setPosition(x, y);
        }
    }

    public void clampBridgeLabAppearance() {
        setScale(clamp(scale, 0.60F, 1.25F), false);
        paddingX = clamp(paddingX, 0.0F, 12.0F);
        paddingY = clamp(paddingY, 0.0F, 12.0F);
        borderSize = clamp(borderSize, 0.0F, 3.0F);
        cornerRadius = clamp(cornerRadius, 0.0F, 12.0F);
    }

    public float getHudX() {
        return position == null ? 10.0F : position.getX();
    }

    public float getHudY() {
        return position == null ? 10.0F : position.getY();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static OneColor toColor(int color, int alpha) {
        return new OneColor((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, alpha);
    }
}
