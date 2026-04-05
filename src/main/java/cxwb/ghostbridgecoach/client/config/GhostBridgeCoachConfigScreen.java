package cxwb.ghostbridgecoach.client.config;

import java.io.IOException;
import java.util.Locale;

import org.lwjgl.input.Keyboard;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import cxwb.ghostbridgecoach.GhostBridgeCoach;
import cxwb.ghostbridgecoach.client.ui.Theme;
import cxwb.ghostbridgecoach.config.ModConfig;

/**
 * Forge Mods-menu config screen backed by the runtime ModConfig instance.
 */
@SideOnly(Side.CLIENT)
public class GhostBridgeCoachConfigScreen extends GuiScreen {

    private static final int BUTTON_HUD_ENABLED = 1;
    private static final int BUTTON_HUD_SCALE = 2;
    private static final int BUTTON_SHOW_CPS = 3;
    private static final int BUTTON_SHOW_TIMING = 4;
    private static final int BUTTON_GUIDED_MODE = 5;
    private static final int BUTTON_CUE_SOUND = 6;
    private static final int BUTTON_TARGET_INTERVAL = 7;
    private static final int BUTTON_TOLERANCE = 8;
    private static final int BUTTON_THEME = 9;
    private static final int BUTTON_BLUR = 10;
    private static final int BUTTON_REVIEW_SEGMENT = 11;
    private static final int BUTTON_DEBUG_LOGGING = 12;
    private static final int BUTTON_DEVELOPER_MODE = 13;

    private static final int BUTTON_SAVE = 1000;
    private static final int BUTTON_BACK = 1001;
    private static final int BUTTON_RESET = 1002;

    private static final float[] HUD_SCALE_OPTIONS = {0.75F, 1.0F, 1.25F, 1.5F};
    private static final long[] TARGET_INTERVAL_OPTIONS = {150L, 175L, 200L, 225L, 250L, 275L, 300L, 350L};
    private static final double[] TOLERANCE_OPTIONS = {0.10D, 0.15D, 0.20D, 0.25D, 0.30D, 0.35D};
    private static final int[] REVIEW_SEGMENT_OPTIONS = {1, 2, 3, 4, 5, 6, 8};

    private final GuiScreen parentScreen;
    private final ModConfig config;

    private boolean hudEnabled;
    private float hudScale;
    private boolean showCps;
    private boolean showTiming;
    private boolean guidedModeEnabled;
    private boolean cueSoundEnabled;
    private long targetIntervalMs;
    private double tolerancePercent;
    private Theme theme;
    private boolean blurEnabled;
    private int reviewSegmentSeconds;
    private boolean debugLoggingEnabled;
    private boolean developerModeEnabled;
    private boolean dirty;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int columnWidth;
    private int leftColumnX;
    private int rightColumnX;
    private int displaySectionY;
    private int coachingSectionY;
    private int reviewSectionY;

    public GhostBridgeCoachConfigScreen() {
        this(null);
    }

    public GhostBridgeCoachConfigScreen(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        GhostBridgeCoach mod = GhostBridgeCoach.getInstance();
        this.config = mod == null ? null : mod.getConfig();
    }

    @Override
    public void initGui() {
        buttonList.clear();
        layoutScreen();

        if (config == null) {
            buttonList.add(new GuiButton(BUTTON_BACK, panelX + 18, panelY + panelHeight - 30, panelWidth - 36, 20, "Back"));
            return;
        }

        loadFromConfig();
        dirty = false;

        addSectionButtons(displaySectionY,
            BUTTON_HUD_ENABLED, BUTTON_HUD_SCALE,
            BUTTON_SHOW_CPS, BUTTON_SHOW_TIMING,
            BUTTON_THEME, BUTTON_BLUR);
        addSectionButtons(coachingSectionY,
            BUTTON_GUIDED_MODE, BUTTON_CUE_SOUND,
            BUTTON_TARGET_INTERVAL, BUTTON_TOLERANCE,
            -1, -1);
        addSectionButtons(reviewSectionY,
            BUTTON_REVIEW_SEGMENT, BUTTON_DEBUG_LOGGING,
            BUTTON_DEVELOPER_MODE, -1,
            -1, -1);

        int footerY = panelY + panelHeight - 32;
        int footerGap = 8;
        int footerWidth = (panelWidth - 36 - footerGap * 2) / 3;
        int footerX = panelX + 18;
        buttonList.add(new GuiButton(BUTTON_SAVE, footerX, footerY, footerWidth, 20, "Save"));
        buttonList.add(new GuiButton(BUTTON_BACK, footerX + footerWidth + footerGap, footerY, footerWidth, 20, "Back"));
        buttonList.add(new GuiButton(BUTTON_RESET, footerX + (footerWidth + footerGap) * 2, footerY, footerWidth, 20, "Defaults"));

        refreshButtonLabels();
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) {
            return;
        }

        if (button.id == BUTTON_SAVE) {
            applyChanges();
            mc.displayGuiScreen(parentScreen);
            return;
        }

        if (button.id == BUTTON_BACK) {
            mc.displayGuiScreen(parentScreen);
            return;
        }

        if (button.id == BUTTON_RESET) {
            loadDefaults();
            dirty = true;
            refreshButtonLabels();
            return;
        }

        boolean reverse = GuiScreen.isShiftKeyDown();

        switch (button.id) {
            case BUTTON_HUD_ENABLED:
                hudEnabled = !hudEnabled;
                break;
            case BUTTON_HUD_SCALE:
                hudScale = cycleFloat(hudScale, HUD_SCALE_OPTIONS, reverse);
                break;
            case BUTTON_SHOW_CPS:
                showCps = !showCps;
                break;
            case BUTTON_SHOW_TIMING:
                showTiming = !showTiming;
                break;
            case BUTTON_GUIDED_MODE:
                guidedModeEnabled = !guidedModeEnabled;
                break;
            case BUTTON_CUE_SOUND:
                cueSoundEnabled = !cueSoundEnabled;
                break;
            case BUTTON_TARGET_INTERVAL:
                targetIntervalMs = cycleLong(targetIntervalMs, TARGET_INTERVAL_OPTIONS, reverse);
                break;
            case BUTTON_TOLERANCE:
                tolerancePercent = cycleDouble(tolerancePercent, TOLERANCE_OPTIONS, reverse);
                break;
            case BUTTON_THEME:
                theme = cycleTheme(theme, reverse);
                break;
            case BUTTON_BLUR:
                blurEnabled = !blurEnabled;
                break;
            case BUTTON_REVIEW_SEGMENT:
                reviewSegmentSeconds = cycleInt(reviewSegmentSeconds, REVIEW_SEGMENT_OPTIONS, reverse);
                break;
            case BUTTON_DEBUG_LOGGING:
                debugLoggingEnabled = !debugLoggingEnabled;
                break;
            case BUTTON_DEVELOPER_MODE:
                developerModeEnabled = !developerModeEnabled;
                break;
            default:
                return;
        }

        dirty = true;
        refreshButtonLabels();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawGradientRect(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xD0161A20, 0xD0101318);
        drawRect(panelX + 1, panelY + 1, panelX + panelWidth - 1, panelY + panelHeight - 1, 0xE0282F38);
        drawRect(panelX + 2, panelY + 2, panelX + panelWidth - 2, panelY + panelHeight - 2, 0xD81B2027);
        drawRect(panelX + 2, panelY + 30, panelX + panelWidth - 2, panelY + 31, 0x6B4C5A69);

        drawCenteredString(fontRendererObj, "Ghost Bridge Coach Config", width / 2, panelY + 10, 0xFFFFFF);
        drawCenteredString(fontRendererObj, dirty ? "Unsaved changes" : "Synced with the in-game panel settings",
            width / 2, panelY + 24, dirty ? 0xFFDA8A : 0x9FA7B3);

        if (config == null) {
            drawCenteredString(fontRendererObj, "Config is not available yet.", width / 2, panelY + panelHeight / 2 - 8, 0xFF8080);
            super.drawScreen(mouseX, mouseY, partialTicks);
            return;
        }

        drawSection(displaySectionY, 86, "Display", "HUD presentation and visual style");
        drawSection(coachingSectionY, 62, "Coaching", "Timing guidance and practice cues");
        drawSection(reviewSectionY, 62, "Session & Advanced", "Session review buckets and developer-only tools");

        drawCenteredString(fontRendererObj,
            "Shift-click cycles values backwards. World tools and advanced review controls stay in the panel UI.",
            width / 2, panelY + panelHeight - 46, 0x7F8792);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void layoutScreen() {
        panelWidth = Math.min(404, width - 24);
        panelHeight = Math.min(328, height - 20);
        panelX = (width - panelWidth) / 2;
        panelY = Math.max(10, (height - panelHeight) / 2);
        columnWidth = (panelWidth - 46) / 2;
        leftColumnX = panelX + 16;
        rightColumnX = leftColumnX + columnWidth + 14;
        displaySectionY = panelY + 42;
        coachingSectionY = displaySectionY + 94;
        reviewSectionY = coachingSectionY + 70;
    }

    private void addSectionButtons(int sectionY, int topLeftId, int topRightId,
                                   int middleLeftId, int middleRightId,
                                   int bottomLeftId, int bottomRightId) {
        int row1 = sectionY + 26;
        int row2 = row1 + 24;
        int row3 = row2 + 24;
        addOptionButton(topLeftId, leftColumnX, row1, columnWidth);
        addOptionButton(topRightId, rightColumnX, row1, columnWidth);
        addOptionButton(middleLeftId, leftColumnX, row2, columnWidth);
        addOptionButton(middleRightId, rightColumnX, row2, columnWidth);
        addOptionButton(bottomLeftId, leftColumnX, row3, columnWidth);
        addOptionButton(bottomRightId, rightColumnX, row3, columnWidth);
    }

    private void drawSection(int y, int height, String title, String subtitle) {
        int left = panelX + 12;
        int right = panelX + panelWidth - 12;
        drawRect(left, y, right, y + height, 0x7A101317);
        drawRect(left, y, right, y + 1, 0xA2495563);
        drawRect(left, y + height - 1, right, y + height, 0x6637424E);
        fontRendererObj.drawString(title, left + 8, y + 6, 0xE5EBF3);
        fontRendererObj.drawString(subtitle, left + 8, y + 15, 0x8A93A0);
    }

    private void addOptionButton(int id, int x, int y, int width) {
        if (id >= 0) {
            buttonList.add(new GuiButton(id, x, y, width, 20, ""));
        }
    }

    private void refreshButtonLabels() {
        setButtonText(BUTTON_HUD_ENABLED, clampWidth("HUD Overlay: " + formatToggle(hudEnabled), columnWidth - 10));
        setButtonText(BUTTON_HUD_SCALE, clampWidth("HUD Scale: " + formatScale(hudScale), columnWidth - 10));
        setButtonText(BUTTON_SHOW_CPS, clampWidth("Show CPS: " + formatToggle(showCps), columnWidth - 10));
        setButtonText(BUTTON_SHOW_TIMING, clampWidth("Show Timing: " + formatToggle(showTiming), columnWidth - 10));
        setButtonText(BUTTON_GUIDED_MODE, clampWidth("Guided Mode: " + formatToggle(guidedModeEnabled), columnWidth - 10));
        setButtonText(BUTTON_CUE_SOUND, clampWidth("Cue Sound: " + formatToggle(cueSoundEnabled), columnWidth - 10));
        setButtonText(BUTTON_TARGET_INTERVAL, clampWidth("Target Interval: " + targetIntervalMs + " ms", columnWidth - 10));
        setButtonText(BUTTON_TOLERANCE, clampWidth("Tolerance: " + formatPercent(tolerancePercent), columnWidth - 10));
        setButtonText(BUTTON_THEME, clampWidth("Theme: " + theme.getDisplayName(), columnWidth - 10));
        setButtonText(BUTTON_BLUR, clampWidth("Blur Background: " + formatToggle(blurEnabled), columnWidth - 10));
        setButtonText(BUTTON_REVIEW_SEGMENT, clampWidth("Review Segment: " + reviewSegmentSeconds + " s", columnWidth - 10));
        setButtonText(BUTTON_DEBUG_LOGGING, clampWidth("Debug Logging: " + formatToggle(debugLoggingEnabled), columnWidth - 10));
        setButtonText(BUTTON_DEVELOPER_MODE, clampWidth("Developer Mode: " + formatToggle(developerModeEnabled), columnWidth - 10));
    }

    private String clampWidth(String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        int currentWidth = fontRendererObj.getStringWidth(text);
        if (currentWidth <= maxWidth) {
            return text;
        }
        return fontRendererObj.trimStringToWidth(text, maxWidth);
    }

    private void setButtonText(int id, String text) {
        GuiButton button = getButton(id);
        if (button != null) {
            button.displayString = text;
        }
    }

    private GuiButton getButton(int id) {
        for (Object entry : buttonList) {
            GuiButton button = (GuiButton) entry;
            if (button.id == id) {
                return button;
            }
        }
        return null;
    }

    private void loadFromConfig() {
        if (config == null) {
            loadDefaults();
            return;
        }

        hudEnabled = config.isHudEnabled();
        hudScale = config.getHudScale();
        showCps = config.showCps();
        showTiming = config.showTiming();
        guidedModeEnabled = config.isGuidedModeEnabled();
        cueSoundEnabled = config.isCueSoundEnabled();
        targetIntervalMs = config.getTargetIntervalMs();
        tolerancePercent = config.getTolerancePercent();
        theme = config.getTheme();
        blurEnabled = config.isBlurEnabled();
        reviewSegmentSeconds = config.getReviewSegmentSeconds();
        debugLoggingEnabled = config.isDebugLoggingEnabled();
        developerModeEnabled = config.isDeveloperModeEnabled();
    }

    private void loadDefaults() {
        hudEnabled = false;
        hudScale = 1.0F;
        showCps = true;
        showTiming = true;
        guidedModeEnabled = false;
        cueSoundEnabled = true;
        targetIntervalMs = 250L;
        tolerancePercent = 0.20D;
        theme = Theme.GLASS;
        blurEnabled = false;
        reviewSegmentSeconds = 3;
        debugLoggingEnabled = true;
        developerModeEnabled = false;
    }

    private void applyChanges() {
        if (config == null) {
            return;
        }

        config.setHudEnabled(hudEnabled);
        config.setHudScale(hudScale);
        config.setShowCps(showCps);
        config.setShowTiming(showTiming);
        config.setGuidedModeEnabled(guidedModeEnabled);
        config.setCueSoundEnabled(cueSoundEnabled);
        config.setTargetIntervalMs(targetIntervalMs);
        config.setTolerancePercent(tolerancePercent);
        config.setTheme(theme);
        config.setBlurEnabled(blurEnabled);
        config.setReviewSegmentSeconds(reviewSegmentSeconds);
        config.setDebugLoggingEnabled(debugLoggingEnabled);
        config.setDeveloperModeEnabled(developerModeEnabled);
        config.save();
        dirty = false;
    }

    private String formatToggle(boolean value) {
        return value ? "On" : "Off";
    }

    private String formatScale(float value) {
        return String.format(Locale.US, "%.2fx", value);
    }

    private String formatPercent(double value) {
        return Integer.toString((int) Math.round(value * 100.0D)) + "%";
    }

    private float cycleFloat(float current, float[] options, boolean reverse) {
        int index = findNearestIndex(current, options);
        int nextIndex = reverse ? index - 1 : index + 1;
        if (nextIndex < 0) {
            nextIndex = options.length - 1;
        } else if (nextIndex >= options.length) {
            nextIndex = 0;
        }
        return options[nextIndex];
    }

    private long cycleLong(long current, long[] options, boolean reverse) {
        int index = findNearestIndex(current, options);
        int nextIndex = reverse ? index - 1 : index + 1;
        if (nextIndex < 0) {
            nextIndex = options.length - 1;
        } else if (nextIndex >= options.length) {
            nextIndex = 0;
        }
        return options[nextIndex];
    }

    private double cycleDouble(double current, double[] options, boolean reverse) {
        int index = findNearestIndex(current, options);
        int nextIndex = reverse ? index - 1 : index + 1;
        if (nextIndex < 0) {
            nextIndex = options.length - 1;
        } else if (nextIndex >= options.length) {
            nextIndex = 0;
        }
        return options[nextIndex];
    }

    private int cycleInt(int current, int[] options, boolean reverse) {
        int index = findNearestIndex(current, options);
        int nextIndex = reverse ? index - 1 : index + 1;
        if (nextIndex < 0) {
            nextIndex = options.length - 1;
        } else if (nextIndex >= options.length) {
            nextIndex = 0;
        }
        return options[nextIndex];
    }

    private Theme cycleTheme(Theme current, boolean reverse) {
        Theme[] values = Theme.values();
        int index = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                index = i;
                break;
            }
        }

        int nextIndex = reverse ? index - 1 : index + 1;
        if (nextIndex < 0) {
            nextIndex = values.length - 1;
        } else if (nextIndex >= values.length) {
            nextIndex = 0;
        }
        return values[nextIndex];
    }

    private int findNearestIndex(float current, float[] options) {
        int nearestIndex = 0;
        float nearestDistance = Math.abs(options[0] - current);
        for (int i = 1; i < options.length; i++) {
            float distance = Math.abs(options[i] - current);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestIndex = i;
            }
        }
        return nearestIndex;
    }

    private int findNearestIndex(long current, long[] options) {
        int nearestIndex = 0;
        long nearestDistance = Math.abs(options[0] - current);
        for (int i = 1; i < options.length; i++) {
            long distance = Math.abs(options[i] - current);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestIndex = i;
            }
        }
        return nearestIndex;
    }

    private int findNearestIndex(double current, double[] options) {
        int nearestIndex = 0;
        double nearestDistance = Math.abs(options[0] - current);
        for (int i = 1; i < options.length; i++) {
            double distance = Math.abs(options[i] - current);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestIndex = i;
            }
        }
        return nearestIndex;
    }

    private int findNearestIndex(int current, int[] options) {
        int nearestIndex = 0;
        int nearestDistance = Math.abs(options[0] - current);
        for (int i = 1; i < options.length; i++) {
            int distance = Math.abs(options[i] - current);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearestIndex = i;
            }
        }
        return nearestIndex;
    }
}
