package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cxwb.bridgelab.client.ui.pages.BridgeLabPage;
import cxwb.bridgelab.client.ui.pages.BridgeLabPlaceholderPage;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/**
 * BridgeLab UI shell. It intentionally keeps the modern OneConfig-style
 * NanoVG rendering path instead of vanilla Minecraft widgets.
 */
public class BridgeLabGui extends OneUIScreen {

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");
    private static final int WINDOW_WIDTH = 1280;
    private static final int WINDOW_HEIGHT = 800;
    private static final int SIDEBAR_WIDTH = 224;
    private static final int HEADER_HEIGHT = 72;
    private static final int CONTENT_PADDING = 16;
    private static final int SEARCH_WIDTH = 248;
    private static final int SEARCH_HEIGHT = 40;
    private static final int CONTENT_WIDTH = WINDOW_WIDTH - SIDEBAR_WIDTH;

    public static BridgeLabGui INSTANCE;

    private final BridgeLabSideBarOwned sideBar;
    protected BridgeLabPage currentPage;
    private boolean searchFocused;
    private String searchText = "";

    public BridgeLabGui() {
        INSTANCE = this;
        BridgeLabUiSettingsBridge.applyBridgeLabThemeFromRuntime();
        BridgeLabPage bridgeLab = new BridgeLabPlaceholderPage("BridgeLab", "Training command center",
            BridgeLabPlaceholderPage.section("Coach",
                BridgeLabPlaceholderPage.row("Coaching Mode", "Live Coach", BridgeLabPlaceholderPage.CONTROL_DROPDOWN,
                    BridgeLabUiSettingsBridge.COACHING_MODE),
                BridgeLabPlaceholderPage.row("Server Safe Mode", "On", BridgeLabPlaceholderPage.CONTROL_SWITCH,
                    BridgeLabUiSettingsBridge.SERVER_SAFE_MODE)),
            BridgeLabPlaceholderPage.section("Guided Speed",
                BridgeLabPlaceholderPage.row("Speed Profile", "Straight", BridgeLabPlaceholderPage.CONTROL_DROPDOWN,
                    BridgeLabUiSettingsBridge.SPEED_PROFILE),
                BridgeLabPlaceholderPage.row("Jump Pattern", "Normal", BridgeLabPlaceholderPage.CONTROL_DROPDOWN,
                    BridgeLabUiSettingsBridge.JUMP_PATTERN)),
            BridgeLabPlaceholderPage.section("Timing",
                BridgeLabPlaceholderPage.row("Cue Sound", "On", BridgeLabPlaceholderPage.CONTROL_SWITCH,
                    BridgeLabUiSettingsBridge.CUE_SOUND),
                BridgeLabPlaceholderPage.row("Target Interval", "250 ms", BridgeLabPlaceholderPage.CONTROL_SLIDER,
                    BridgeLabUiSettingsBridge.TARGET_INTERVAL),
                BridgeLabPlaceholderPage.row("Tolerance", "20%", BridgeLabPlaceholderPage.CONTROL_SLIDER,
                    BridgeLabUiSettingsBridge.TOLERANCE)));
        BridgeLabPage hud = new BridgeLabPlaceholderPage("HUD", "BridgeLab HUD",
            BridgeLabPlaceholderPage.section("Live HUD",
                BridgeLabPlaceholderPage.row("Show BridgeLab HUD", "Off", BridgeLabPlaceholderPage.CONTROL_SWITCH,
                    BridgeLabUiSettingsBridge.HUD_ENABLED),
                BridgeLabPlaceholderPage.row("HUD Scale", "1.00x", BridgeLabPlaceholderPage.CONTROL_SLIDER,
                    BridgeLabUiSettingsBridge.HUD_SCALE),
                BridgeLabPlaceholderPage.row("Edit HUD", "Open", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.EDIT_HUD),
                BridgeLabPlaceholderPage.row("Reset HUD", "Reset", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.RESET_HUD)));
        BridgeLabPage presets = new BridgeLabPlaceholderPage("Presets", "BridgeLab Presets",
            BridgeLabPlaceholderPage.section("Guide",
                BridgeLabPlaceholderPage.row("Preset Info", "Static preview", BridgeLabPlaceholderPage.CONTROL_LABEL)),
            BridgeLabPlaceholderPage.section("Profiles",
                BridgeLabPlaceholderPage.row("Straight Bridging Profile", "Apply", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.PRESET_STRAIGHT),
                BridgeLabPlaceholderPage.row("Diagonal Bridging Profile", "Apply", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.PRESET_DIAGONAL),
                BridgeLabPlaceholderPage.row("Straight Jump Profile", "Apply", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.PRESET_STRAIGHT_JUMP)));
        BridgeLabPage appearance = new BridgeLabPlaceholderPage("Appearance", "BridgeLab Appearance",
            BridgeLabPlaceholderPage.section("Theme Mode",
                BridgeLabPlaceholderPage.row("Theme Mode", "Dark", BridgeLabPlaceholderPage.CONTROL_DROPDOWN,
                    BridgeLabUiSettingsBridge.THEME_MODE)),
            BridgeLabPlaceholderPage.section("Custom Accent Color",
                BridgeLabPlaceholderPage.row("Accent", "#22C55E", BridgeLabPlaceholderPage.CONTROL_COLOR,
                    BridgeLabUiSettingsBridge.ACCENT),
                BridgeLabPlaceholderPage.row("Open Color Picker", "Edit", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.ACCENT_PICKER)),
            BridgeLabPlaceholderPage.section("Reset Appearance",
                BridgeLabPlaceholderPage.row("Reset Appearance", "Reset", BridgeLabPlaceholderPage.CONTROL_BUTTON,
                    BridgeLabUiSettingsBridge.RESET_APPEARANCE)));
        this.sideBar = new BridgeLabSideBarOwned(bridgeLab, hud, presets, appearance);
        setInitialPage(bridgeLab);
    }

    public BridgeLabGui(BridgeLabPage currentPage) {
        INSTANCE = this;
        this.sideBar = new BridgeLabSideBarOwned(currentPage, null, null, null);
        setInitialPage(currentPage);
    }

    public static boolean prepareRenderer(Logger logger) {
        return BridgeLabUiBootstrap.prepareRenderer(logger);
    }

    @Override
    public void draw(long vg, float partialTicks, InputHandler inputHandler) {
        if (inputHandler == null) {
            inputHandler = new InputHandler();
            inputHandler.blockAllInput();
        }

        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float scale = getScaleFactor();
        int x = (int) ((UResolution.getWindowWidth() - WINDOW_WIDTH * scale) / 2.0F / scale);
        int y = (int) ((UResolution.getWindowHeight() - WINDOW_HEIGHT * scale) / 2.0F / scale);

        renderer.scale(vg, scale, scale);
        inputHandler.scale(scale, scale);
        BridgeLabMouseState mouseState = BridgeLabMouseState.capture(inputHandler);

        renderer.drawDropShadow(vg, x, y, WINDOW_WIDTH, WINDOW_HEIGHT, 56, 0, 16);
        renderer.drawRoundedRect(vg, x, y, WINDOW_WIDTH, WINDOW_HEIGHT, BridgeLabColors.PANEL, 20.0F);
        renderer.drawRoundedRect(vg, x, y, SIDEBAR_WIDTH + 20, WINDOW_HEIGHT, BridgeLabColors.SIDEBAR, 20.0F);
        renderer.drawRoundedRect(vg, x + SIDEBAR_WIDTH - 20, y, WINDOW_WIDTH - SIDEBAR_WIDTH + 20, WINDOW_HEIGHT,
            BridgeLabColors.PANEL, 20.0F);
        renderer.drawRoundedRect(vg, x + SIDEBAR_WIDTH, y, WINDOW_WIDTH - SIDEBAR_WIDTH, HEADER_HEIGHT,
            BridgeLabColors.TOP_BAR, 20.0F);
        renderer.drawLine(vg, x + SIDEBAR_WIDTH, y + HEADER_HEIGHT, x + WINDOW_WIDTH, y + HEADER_HEIGHT,
            1, BridgeLabColors.BORDER_SOFT);
        renderer.drawLine(vg, x + SIDEBAR_WIDTH, y + 16, x + SIDEBAR_WIDTH, y + WINDOW_HEIGHT - 16,
            1, BridgeLabColors.BORDER_SOFT);

        sideBar.draw(vg, x, y, WINDOW_HEIGHT, inputHandler, mouseState);
        drawHeader(vg, x + SIDEBAR_WIDTH, y, mouseState);

        ScissorHelper.INSTANCE.scissor(vg, x + SIDEBAR_WIDTH, y + HEADER_HEIGHT,
            WINDOW_WIDTH - SIDEBAR_WIDTH, WINDOW_HEIGHT - HEADER_HEIGHT);
        if (currentPage != null) {
            currentPage.scrollWithDraw(vg, x + SIDEBAR_WIDTH + CONTENT_PADDING,
                y + HEADER_HEIGHT + CONTENT_PADDING, inputHandler, mouseState);
        }
        ScissorHelper.INSTANCE.clearScissors(vg);
        renderer.resetTransform(vg);
    }

    public void openPage(BridgeLabPage page) {
        if (page == null) {
            return;
        }
        String previousTitle = currentPage == null ? "" : currentPage.getTitle();
        if (currentPage != null) {
            currentPage.finishUpAndClose();
        }
        if (page.parents.isEmpty()) {
            page.parents.add(page);
        }
        currentPage = page;
        currentPage.setSearchQuery(searchText);
        sideBar.pageOpened(page.parents.get(0).getTitle());
        if (!previousTitle.equals(page.getTitle())) {
            LOGGER.info("[BRIDGELAB_UI] Page changed -> {}", page.getTitle());
        }
    }

    public static float getScaleFactor() {
        float scale = Math.min(UResolution.getWindowWidth() / (float) WINDOW_WIDTH,
            UResolution.getWindowHeight() / (float) WINDOW_HEIGHT);
        if (scale > 1.0F) {
            scale = 1.0F;
        }
        if (scale < 0.65F) {
            scale = 0.65F;
        }
        return (float) (Math.floor(scale / 0.05F) * 0.05F);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        if (!searchFocused) {
            super.onKeyPressed(keyCode, typedChar, modifiers);
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            searchFocused = false;
            return;
        }
        if (keyCode == Keyboard.KEY_BACK) {
            if (searchText.length() > 0) {
                setSearchText(searchText.substring(0, searchText.length() - 1));
            }
            return;
        }
        if (typedChar >= 32 && typedChar != 127 && searchText.length() < 32) {
            setSearchText(searchText + typedChar);
        }
    }

    void closeBridgeLabUi() {
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.displayGuiScreen(null);
        try {
            minecraft.setIngameFocus();
        } catch (Throwable ignored) {
        }
    }

    private void drawHeader(long vg, float x, float y, BridgeLabMouseState mouseState) {
        String title = currentPage == null ? "BridgeLab" : currentPage.getTitle();
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, title, x + CONTENT_PADDING, y + 42.0F,
            BridgeLabColors.TEXT, 24.0F, Fonts.SEMIBOLD);
        float searchX = x + CONTENT_WIDTH - CONTENT_PADDING - SEARCH_WIDTH;
        float searchY = y + 16.0F;
        boolean searchHovered = mouseState != null && mouseState.isHovered(searchX, searchY, SEARCH_WIDTH, SEARCH_HEIGHT);
        if (mouseState != null && mouseState.consumeClick("Search", searchX, searchY, SEARCH_WIDTH, SEARCH_HEIGHT)) {
            searchFocused = true;
            if (currentPage != null) {
                currentPage.setSearchQuery(searchText);
            }
        } else if (mouseState != null && mouseState.hasAvailableClick() && !searchHovered) {
            searchFocused = false;
        }
        float focusProgress = BridgeLabVisuals.motion("search-focus", searchFocused ? 1.0F : 0.0F);
        float hoverProgress = BridgeLabVisuals.motion("search-hover", searchHovered ? 1.0F : 0.0F);
        int fieldColor = BridgeLabVisuals.mix(BridgeLabColors.FIELD, BridgeLabColors.FIELD_HOVER,
            Math.max(hoverProgress, focusProgress * 0.65F));
        int borderColor = BridgeLabVisuals.mix(BridgeLabColors.BORDER_SOFT, BridgeLabColors.ACCENT,
            focusProgress * 0.72F);
        renderer.drawRoundedRect(vg, searchX, searchY, SEARCH_WIDTH, SEARCH_HEIGHT,
            fieldColor, 12.0F);
        renderer.drawHollowRoundRect(vg, searchX, searchY, SEARCH_WIDTH, SEARCH_HEIGHT,
            borderColor, 12.0F, searchFocused ? 1.35F : 1.0F);
        BridgeLabVisuals.drawSearchIcon(vg, searchX + 14.0F, searchY + 10.0F, 20.0F,
            searchFocused ? BridgeLabColors.TEXT_MUTED : BridgeLabColors.TEXT_DISABLED);
        String text = searchText.length() == 0 ? "Search..." : searchText;
        int textColor = searchText.length() == 0 ? BridgeLabColors.TEXT_DISABLED : BridgeLabColors.TEXT;
        renderer.drawText(vg, text, searchX + 46.0F,
            BridgeLabVisuals.textBaseline(searchY, SEARCH_HEIGHT, 12.0F),
            textColor, 12.0F, Fonts.MEDIUM);
        if (searchFocused && searchText.length() > 0 && (System.currentTimeMillis() / 520L) % 2L == 0L) {
            float textWidth = renderer.getTextWidth(vg, searchText, 12.0F, Fonts.MEDIUM);
            float cursorX = Math.min(searchX + SEARCH_WIDTH - 16.0F, searchX + 48.0F + textWidth);
            renderer.drawLine(vg, cursorX, searchY + 12.0F, cursorX, searchY + 28.0F,
                1.0F, BridgeLabColors.TEXT_MUTED);
        }
    }

    private void setInitialPage(BridgeLabPage page) {
        currentPage = page;
        if (currentPage != null && currentPage.parents.isEmpty()) {
            currentPage.parents.add(currentPage);
        }
        if (currentPage != null) {
            sideBar.pageOpened(currentPage.getTitle());
            currentPage.setSearchQuery(searchText);
        }
    }

    private void setSearchText(String nextText) {
        String safeText = nextText == null ? "" : nextText;
        if (safeText.length() > 32) {
            safeText = safeText.substring(0, 32);
        }
        if (safeText.equals(searchText)) {
            return;
        }
        searchText = safeText;
        if (currentPage != null) {
            currentPage.setSearchQuery(searchText);
        }
        LOGGER.info("[BRIDGELAB_UI] Search changed -> {}", searchText);
    }
}
