package cxwb.ghostbridgecoach.client.config;

import java.io.IOException;
import java.util.Locale;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import cxwb.ghostbridgecoach.GhostBridgeCoach;
import cxwb.ghostbridgecoach.client.ui.Theme;
import cxwb.ghostbridgecoach.config.ModConfig;

/**
 * Forge Mods-menu config screen backed by a runtime ModConfig instance.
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
    private static final int BUTTON_GUIDED_VARIANT = 14;
    private static final int BUTTON_GUIDED_MUTATION = 15;
    private static final int BUTTON_GUIDED_BLOCKS_BEFORE_JUMP = 16;

    private static final float[] HUD_SCALE_OPTIONS = {0.75F, 1.0F, 1.25F, 1.5F};
    private static final long[] TARGET_INTERVAL_OPTIONS = {150L, 175L, 200L, 225L, 250L, 275L, 300L, 350L};
    private static final double[] TOLERANCE_OPTIONS = {0.10D, 0.15D, 0.20D, 0.25D, 0.30D, 0.35D};
    private static final int[] REVIEW_SEGMENT_OPTIONS = {1, 2, 3, 4, 5, 6, 8};
    private static final int[] GUIDED_BLOCKS_BEFORE_JUMP_OPTIONS = {0, 1, 2, 3};

    private static final int BUTTON_SAVE = 1000;
    private static final int BUTTON_BACK = 1001;
    private static final int BUTTON_RESET = 1002;

    private final GuiScreen parentScreen;
    private final ModConfig config;

    private boolean hudEnabled;
    private float hudScale;
    private boolean showCps;
    private boolean showTiming;
    private ModConfig.CoachingMode coachingMode;
    private ModConfig.GuidedSpeedVariantGroup guidedSpeedVariantGroup;
    private ModConfig.GuidedSpeedMutation guidedSpeedMutation;
    private int guidedBlocksBeforeJump;
    private boolean cueSoundEnabled;
    private long targetIntervalMs;
    private double tolerancePercent;
    private Theme theme;
    private boolean blurEnabled;
    private int reviewSegmentSeconds;
    private boolean debugLoggingEnabled;
    private boolean developerModeEnabled;

    private boolean dirty;

    public GhostBridgeCoachConfigScreen(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        GhostBridgeCoach mod = GhostBridgeCoach.getInstance();
        this.config = mod == null ? null : mod.getConfig();
        loadFromConfig();
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int buttonWidth = 152;
        int buttonHeight = 20;
        int gap = 8;
        int leftX = width / 2 - buttonWidth - gap / 2;
        int rightX = width / 2 + gap / 2;
        int y = height / 4;

        buttonList.add(new GuiButton(BUTTON_HUD_ENABLED, leftX, y, buttonWidth, buttonHeight, "HUD: " + hudEnabled));
        buttonList.add(new GuiButton(BUTTON_HUD_SCALE, rightX, y, buttonWidth, buttonHeight, "HUD Scale: " + hudScale));
        buttonList.add(new GuiButton(BUTTON_SHOW_CPS, leftX, y + 24, buttonWidth, buttonHeight, "Show CPS: " + showCps));
        buttonList.add(new GuiButton(BUTTON_SHOW_TIMING, rightX, y + 24, buttonWidth, buttonHeight, "Show Timing: " + showTiming));
        buttonList.add(new GuiButton(BUTTON_GUIDED_MODE, leftX, y + 48, buttonWidth, buttonHeight, "Coaching Mode: " + coachingMode.getDisplayName()));
        buttonList.add(new GuiButton(BUTTON_CUE_SOUND, rightX, y + 48, buttonWidth, buttonHeight, "Cue Sound: " + cueSoundEnabled));
        buttonList.add(new GuiButton(BUTTON_GUIDED_VARIANT, leftX, y + 72, buttonWidth, buttonHeight,
            "Guided Variant: " + guidedSpeedVariantGroup.getDisplayName()));
        buttonList.add(new GuiButton(BUTTON_GUIDED_MUTATION, rightX, y + 72, buttonWidth, buttonHeight,
            "Guided Mutation: " + guidedSpeedMutation.getDisplayName()));
        buttonList.add(new GuiButton(BUTTON_GUIDED_BLOCKS_BEFORE_JUMP, leftX, y + 96, buttonWidth, buttonHeight,
            "Blocks Before Jump: " + guidedBlocksBeforeJump));
        buttonList.add(new GuiButton(BUTTON_TARGET_INTERVAL, rightX, y + 96, buttonWidth, buttonHeight, "Target Interval: " + targetIntervalMs));
        buttonList.add(new GuiButton(BUTTON_TOLERANCE, leftX, y + 120, buttonWidth, buttonHeight, "Tolerance: " + tolerancePercent));
        buttonList.add(new GuiButton(BUTTON_THEME, rightX, y + 120, buttonWidth, buttonHeight, "Theme: " + theme));
        buttonList.add(new GuiButton(BUTTON_BLUR, leftX, y + 144, buttonWidth, buttonHeight, "Blur: " + blurEnabled));
        buttonList.add(new GuiButton(BUTTON_REVIEW_SEGMENT, rightX, y + 144, buttonWidth, buttonHeight, "Review Segment: " + reviewSegmentSeconds));
        buttonList.add(new GuiButton(BUTTON_DEBUG_LOGGING, leftX, y + 168, buttonWidth, buttonHeight, "Debug Logging: " + debugLoggingEnabled));
        buttonList.add(new GuiButton(BUTTON_DEVELOPER_MODE, rightX, y + 168, buttonWidth, buttonHeight, "Developer Mode: " + developerModeEnabled));

        int footerY = height - 60;
        buttonList.add(new GuiButton(BUTTON_SAVE, leftX, footerY, buttonWidth, buttonHeight, "Save"));
        buttonList.add(new GuiButton(BUTTON_BACK, rightX, footerY, buttonWidth, buttonHeight, "Back"));
        buttonList.add(new GuiButton(BUTTON_RESET, width / 2 - buttonWidth / 2, footerY + 24, buttonWidth, buttonHeight, "Defaults"));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Ghost Bridge Coach Config", width / 2, 20, 0xFFFFFF);
        drawCenteredString(fontRendererObj, dirty ? "Unsaved changes" : "Synced with in-game panel settings",
                width / 2, 36, dirty ? 0xFFDA8A : 0x9FA7B3);
        drawCenteredString(fontRendererObj,
            "Open UI key: " + getOpenUiKeyText(),
            width / 2, 48, 0x9FA7B3);
        drawCenteredString(fontRendererObj,
            "Preset hotkeys are edited inside the in-game panel Keybinds section.",
            width / 2, 60, 0x9FA7B3);
        if (config != null && !config.isAutoDetectAvailable()) {
            drawCenteredString(fontRendererObj,
                "Auto Detect is hidden in this release. Guided is the supported live mode.",
                width / 2, 72, 0x9FA7B3);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) {
            return;
        }

        if (button.id == BUTTON_SAVE) {
            saveToConfig();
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
            initGui();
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
                coachingMode = cycleCoachingMode(coachingMode, reverse);
                break;
            case BUTTON_CUE_SOUND:
                cueSoundEnabled = !cueSoundEnabled;
                break;
            case BUTTON_GUIDED_VARIANT:
                guidedSpeedVariantGroup = cycleGuidedSpeedVariantGroup(guidedSpeedVariantGroup, reverse);
                break;
            case BUTTON_GUIDED_MUTATION:
                guidedSpeedMutation = cycleGuidedSpeedMutation(guidedSpeedMutation, reverse);
                break;
            case BUTTON_GUIDED_BLOCKS_BEFORE_JUMP:
                guidedBlocksBeforeJump = cycleInt(guidedBlocksBeforeJump, GUIDED_BLOCKS_BEFORE_JUMP_OPTIONS, reverse);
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
        initGui();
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
        coachingMode = config.getCoachingMode();
        guidedSpeedVariantGroup = config.getGuidedSpeedVariantGroup();
        guidedSpeedMutation = config.getGuidedSpeedMutation();
        guidedBlocksBeforeJump = config.getGuidedBlocksBeforeJump();
        cueSoundEnabled = config.isCueSoundEnabled();
        targetIntervalMs = config.getTargetIntervalMs();
        tolerancePercent = config.getTolerancePercent();
        theme = config.getTheme();
        blurEnabled = config.isBlurEnabled();
        reviewSegmentSeconds = config.getReviewSegmentSeconds();
        debugLoggingEnabled = config.isDebugLoggingEnabled();
        developerModeEnabled = config.isDeveloperModeEnabled();
        dirty = false;
    }

    private void saveToConfig() {
        if (config == null) {
            return;
        }
        config.setHudEnabled(hudEnabled);
        config.setHudScale(hudScale);
        config.setShowCps(showCps);
        config.setShowTiming(showTiming);
        config.setCoachingMode(coachingMode);
        config.setGuidedSpeedVariantGroup(guidedSpeedVariantGroup);
        config.setGuidedSpeedMutation(guidedSpeedMutation);
        config.setGuidedBlocksBeforeJump(guidedBlocksBeforeJump);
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

    private void loadDefaults() {
        hudEnabled = true;
        hudScale = 1.0F;
        showCps = true;
        showTiming = true;
        coachingMode = ModConfig.CoachingMode.OFF;
        guidedSpeedVariantGroup = ModConfig.GuidedSpeedVariantGroup.STRAIGHT;
        guidedSpeedMutation = ModConfig.GuidedSpeedMutation.NORMAL;
        guidedBlocksBeforeJump = 2;
        cueSoundEnabled = true;
        targetIntervalMs = 200L;
        tolerancePercent = 0.20D;
        theme = Theme.GLASS;
        blurEnabled = false;
        reviewSegmentSeconds = 3;
        debugLoggingEnabled = false;
        developerModeEnabled = false;
    }

    private String getOpenUiKeyText() {
        GhostBridgeCoach mod = GhostBridgeCoach.getInstance();
        if (mod != null && mod.getKeybinds() != null) {
            return mod.getKeybinds().getOpenPanelKeyName();
        }
        if (config == null) {
            return "=";
        }
        String keyName = org.lwjgl.input.Keyboard.getKeyName(config.getOpenPanelKeyCode());
        if (keyName == null || keyName.trim().isEmpty()) {
            return "Key " + config.getOpenPanelKeyCode();
        }
        return "EQUALS".equalsIgnoreCase(keyName) ? "=" : keyName;
    }

    private float cycleFloat(float current, float[] options, boolean reverse) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) {
                int next = reverse ? (i - 1 + options.length) % options.length : (i + 1) % options.length;
                return options[next];
            }
        }
        return options[0];
    }

    private long cycleLong(long current, long[] options, boolean reverse) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) {
                int next = reverse ? (i - 1 + options.length) % options.length : (i + 1) % options.length;
                return options[next];
            }
        }
        return options[0];
    }

    private double cycleDouble(double current, double[] options, boolean reverse) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) {
                int next = reverse ? (i - 1 + options.length) % options.length : (i + 1) % options.length;
                return options[next];
            }
        }
        return options[0];
    }

    private int cycleInt(int current, int[] options, boolean reverse) {
        for (int i = 0; i < options.length; i++) {
            if (options[i] == current) {
                int next = reverse ? (i - 1 + options.length) % options.length : (i + 1) % options.length;
                return options[next];
            }
        }
        return options[0];
    }

    private Theme cycleTheme(Theme current, boolean reverse) {
        Theme[] themes = Theme.values();
        for (int i = 0; i < themes.length; i++) {
            if (themes[i] == current) {
                int next = reverse ? (i - 1 + themes.length) % themes.length : (i + 1) % themes.length;
                return themes[next];
            }
        }
        return Theme.GLASS;
    }

    private ModConfig.CoachingMode cycleCoachingMode(ModConfig.CoachingMode current, boolean reverse) {
        ModConfig.CoachingMode[] modes = config != null && !config.isAutoDetectAvailable()
            ? new ModConfig.CoachingMode[] {ModConfig.CoachingMode.OFF, ModConfig.CoachingMode.GUIDED}
            : ModConfig.CoachingMode.values();
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == current) {
                int next = reverse ? (i - 1 + modes.length) % modes.length : (i + 1) % modes.length;
                return modes[next];
            }
        }
        return ModConfig.CoachingMode.OFF;
    }

    private ModConfig.GuidedSpeedVariantGroup cycleGuidedSpeedVariantGroup(ModConfig.GuidedSpeedVariantGroup current,
                                                                           boolean reverse) {
        ModConfig.GuidedSpeedVariantGroup[] values = ModConfig.GuidedSpeedVariantGroup.values();
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                int next = reverse ? (i - 1 + values.length) % values.length : (i + 1) % values.length;
                return values[next];
            }
        }
        return ModConfig.GuidedSpeedVariantGroup.STRAIGHT;
    }

    private ModConfig.GuidedSpeedMutation cycleGuidedSpeedMutation(ModConfig.GuidedSpeedMutation current,
                                                                  boolean reverse) {
        ModConfig.GuidedSpeedMutation[] values = ModConfig.GuidedSpeedMutation.values();
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                int next = reverse ? (i - 1 + values.length) % values.length : (i + 1) % values.length;
                return values[next];
            }
        }
        return ModConfig.GuidedSpeedMutation.NORMAL;
    }
}
