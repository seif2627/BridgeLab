package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.SideBar;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.utils.InputHandler;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Legacy/reference OneConfig sidebar retained for fallback support.
 */
final class BridgeLabSideBar extends SideBar {

    private static final SVG BRIDGELAB_ICON = new SVG("/assets/oneconfig/icons/GaugeFill.svg");
    private static final SVG HUD_ICON = new SVG("/assets/oneconfig/icons/GearSixFill.svg");
    private static final SVG PRESETS_ICON = new SVG("/assets/oneconfig/icons/UserSwitchFill.svg");
    private static final SVG THEMES_ICON = new SVG("/assets/oneconfig/icons/PaintBrushBroadFill.svg");
    private static final int BUTTON_X = 16;
    private static final int FIRST_BUTTON_Y = 142;
    private static final int BUTTON_GAP = 44;
    private static final int CLOSE_BUTTON_Y = 748;

    private final List<BasicButton> buttons;
    private final BasicButton closeButton;
    private int selectedIndex;

    @SuppressWarnings("unchecked")
    BridgeLabSideBar(OptionPage defaultPage, int selectedPageIndex) {
        super();
        BridgeLabOneConfig.logComponentBuild("Sidebar");
        this.buttons = (List<BasicButton>) getFieldValue(SideBar.class, this, "buttons");
        this.closeButton = (BasicButton) getFieldValue(SideBar.class, this, "closeButton");
        this.selectedIndex = clampPageIndex(selectedPageIndex);

        configureButton(0, "BridgeLab", BRIDGELAB_ICON, BridgeLabCategoryPage.bridgeLab(defaultPage));
        configureButton(1, "HUD", HUD_ICON, BridgeLabCategoryPage.hud(defaultPage));
        configureButton(2, "Presets", PRESETS_ICON, BridgeLabCategoryPage.presets(defaultPage));
        configureButton(3, "Appearance", THEMES_ICON, BridgeLabCategoryPage.themes(defaultPage));
        configureButton(4, "", null, null);
        if (closeButton != null) {
            closeButton.setToggleable(false);
            closeButton.setToggled(false);
        }
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        if (buttons == null) {
            return;
        }

        int buttonY = y + FIRST_BUTTON_Y;
        for (int i = 0; i < 4 && i < buttons.size(); i++) {
            BasicButton button = buttons.get(i);
            if (button == null) {
                continue;
            }
            button.setColorPalette(i == selectedIndex
                ? BridgeLabUiTheme.primaryButtonPalette()
                : BridgeLabUiTheme.secondaryButtonPalette());
            button.draw(vg, x + BUTTON_X, buttonY, inputHandler);
            if (button.isClicked()) {
                BridgeLabOneConfig.logInput("Sidebar click received -> " + button.getText());
                selectedIndex = i;
                BridgeLabOneConfig.rememberShellPage(i);
            }
            buttonY += BUTTON_GAP;
        }

        if (closeButton != null) {
            closeButton.setColorPalette(BridgeLabUiTheme.closeButtonPalette());
            closeButton.draw(vg, x + BUTTON_X, y + CLOSE_BUTTON_Y, inputHandler);
        }
    }

    @Override
    public void pageOpened(String title) {
        pageOpened(title, false);
    }

    @Override
    public void pageOpened(String title, boolean instant) {
        if (title == null || buttons == null) {
            return;
        }
        for (int i = 0; i < 4 && i < buttons.size(); i++) {
            BasicButton button = buttons.get(i);
            if (button != null && title.equalsIgnoreCase(button.getText())) {
                selectedIndex = i;
                BridgeLabOneConfig.rememberShellPage(i);
                return;
            }
        }
    }

    private void configureButton(int index, String text, SVG icon, BridgeLabCategoryPage page) {
        if (buttons == null || index >= buttons.size()) {
            return;
        }
        BasicButton button = buttons.get(index);
        if (button == null) {
            return;
        }
        button.setText(text);
        button.setLeftIcon(icon);
        button.setRightIcon(null);
        button.setColorPalette(BridgeLabUiTheme.secondaryButtonPalette());
        button.setToggleable(false);
        button.setToggled(false);
        button.disable(page == null);
        if (page != null) {
            button.setClickAction(page);
        }
    }

    private static int clampPageIndex(int pageIndex) {
        return Math.max(0, Math.min(3, pageIndex));
    }

    private static Object getFieldValue(Class<?> owner, Object instance, String fieldName) {
        try {
            Field field = owner.getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(instance);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
