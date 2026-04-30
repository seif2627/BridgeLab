package cxwb.bridgelab.client.ui;

import cxwb.bridgelab.BridgeLabMod;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;
import cxwb.bridgelab.client.ui.legacy.oneconfig.BridgeLabOneConfig;
import cxwb.bridgelab.client.ui.theme.Theme;
import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Locale;

/**
 * Single BridgeLab UI bridge to real runtime settings. Drawing code should
 * call this instead of scattering config writes.
 */
public final class BridgeLabUiSettingsBridge {

    public static final String COACHING_MODE = "coachingMode";
    public static final String SPEED_PROFILE = "speedProfile";
    public static final String JUMP_PATTERN = "jumpPattern";
    public static final String CUE_SOUND = "cueSound";
    public static final String SERVER_SAFE_MODE = "serverSafeMode";
    public static final String TARGET_INTERVAL = "targetInterval";
    public static final String TOLERANCE = "tolerance";
    public static final String HUD_ENABLED = "hudEnabled";
    public static final String HUD_SCALE = "hudScale";
    public static final String EDIT_HUD = "editHud";
    public static final String RESET_HUD = "resetHud";
    public static final String PRESET_STRAIGHT = "presetStraight";
    public static final String PRESET_DIAGONAL = "presetDiagonal";
    public static final String PRESET_STRAIGHT_JUMP = "presetStraightJump";
    public static final String THEME_MODE = "themeMode";
    public static final String ACCENT = "accent";
    public static final String ACCENT_PICKER = "accentPicker";
    public static final String RESET_APPEARANCE = "resetAppearance";

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");
    static final int DEFAULT_ACCENT = 0xFF22C55E;

    private BridgeLabUiSettingsBridge() {
    }

    public static void applyBridgeLabThemeFromRuntime() {
        BridgeLabConfig config = config();
        Theme theme = config == null ? Theme.DARK : config.getTheme();
        int accent = config == null ? DEFAULT_ACCENT : config.getAccentColor();
        BridgeLabColors.apply(theme, accent);
    }

    public static Theme currentTheme() {
        BridgeLabConfig config = config();
        return config == null ? Theme.DARK : config.getTheme();
    }

    public static int currentAccentColor() {
        BridgeLabConfig config = config();
        return config == null ? DEFAULT_ACCENT : config.getAccentColor();
    }

    public static String displayValue(String key, String fallback) {
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            return safe(fallback);
        }
        if (COACHING_MODE.equals(key)) {
            return displayCoachingMode(config.getCoachingMode());
        }
        if (SPEED_PROFILE.equals(key)) {
            return config.getGuidedSpeedVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL
                ? "Diagonal" : "Straight";
        }
        if (JUMP_PATTERN.equals(key)) {
            return config.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP ? "Jump" : "Normal";
        }
        if (CUE_SOUND.equals(key)) {
            return onOff(config.isCueSoundEnabled());
        }
        if (SERVER_SAFE_MODE.equals(key)) {
            return onOff(config.isMultiplayerSafeMode());
        }
        if (TARGET_INTERVAL.equals(key)) {
            return config.getTargetIntervalMs() + " ms";
        }
        if (TOLERANCE.equals(key)) {
            return Math.round(config.getTolerancePercent() * 100.0D) + "%";
        }
        if (HUD_ENABLED.equals(key)) {
            return onOff(config.isHudEnabled());
        }
        if (HUD_SCALE.equals(key)) {
            return String.format(Locale.US, "%.2fx", Float.valueOf(config.getHudScale()));
        }
        if (THEME_MODE.equals(key)) {
            return config.getTheme() == Theme.LIGHT ? "Light" : "Dark";
        }
        if (ACCENT.equals(key)) {
            return toHex(config.getAccentColor());
        }
        return safe(fallback);
    }

    public static boolean switchValue(String key, boolean fallback) {
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            return fallback;
        }
        if (CUE_SOUND.equals(key)) {
            return config.isCueSoundEnabled();
        }
        if (SERVER_SAFE_MODE.equals(key)) {
            return config.isMultiplayerSafeMode();
        }
        if (HUD_ENABLED.equals(key)) {
            return config.isHudEnabled();
        }
        return fallback;
    }

    public static float sliderPosition(String key, float fallback) {
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            return fallback;
        }
        if (TARGET_INTERVAL.equals(key)) {
            return clamp01((config.getTargetIntervalMs() - 100.0F) / 400.0F);
        }
        if (TOLERANCE.equals(key)) {
            return clamp01((float) ((config.getTolerancePercent() - 0.05D) / 0.45D));
        }
        if (HUD_SCALE.equals(key)) {
            return clamp01((config.getHudScale() - 0.60F) / 0.65F);
        }
        return fallback;
    }

    public static String[] options(String key, String label) {
        if (COACHING_MODE.equals(key)) {
            return new String[] {"Off", "Live Coach", "Guided Drill"};
        }
        if (SPEED_PROFILE.equals(key)) {
            return new String[] {"Straight", "Diagonal"};
        }
        if (JUMP_PATTERN.equals(key)) {
            return new String[] {"Normal", "Jump"};
        }
        if (THEME_MODE.equals(key)) {
            return new String[] {"Dark", "Light"};
        }
        return legacyOptions(label);
    }

    public static String sliderDisplay(String key, float position, String fallback) {
        float clamped = clamp01(position);
        if (TARGET_INTERVAL.equals(key)) {
            return sliderTargetInterval(clamped) + " ms";
        }
        if (TOLERANCE.equals(key)) {
            return sliderTolerance(clamped) + "%";
        }
        if (HUD_SCALE.equals(key)) {
            return String.format(Locale.US, "%.2fx", Float.valueOf(sliderHudScale(clamped)));
        }
        return safe(fallback);
    }

    public static void setDropdown(String key, String value) {
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            logNotWired(key);
            return;
        }
        if (COACHING_MODE.equals(key)) {
            BridgeLabConfig.CoachingMode mode = coachingModeFromLabel(value);
            config.setCoachingMode(mode);
            BridgeLabOneConfig.coachingMode = coachingModeIndex(mode);
            syncAndLog("coachingMode", mode.name());
            return;
        }
        if (SPEED_PROFILE.equals(key)) {
            BridgeLabConfig.GuidedSpeedVariantGroup variant = "Diagonal".equals(value)
                ? BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL
                : BridgeLabConfig.GuidedSpeedVariantGroup.STRAIGHT;
            config.setGuidedSpeedVariantGroup(variant);
            BridgeLabOneConfig.speedVariant = variant == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL ? 1 : 0;
            syncAndLog("speedProfile", variant.name());
            return;
        }
        if (JUMP_PATTERN.equals(key)) {
            BridgeLabConfig.GuidedSpeedMutation mutation = "Jump".equals(value)
                ? BridgeLabConfig.GuidedSpeedMutation.JUMP
                : BridgeLabConfig.GuidedSpeedMutation.NORMAL;
            config.setGuidedSpeedMutation(mutation);
            BridgeLabOneConfig.speedMutation = mutation == BridgeLabConfig.GuidedSpeedMutation.JUMP ? 1 : 0;
            syncAndLog("jumpPattern", mutation.name());
            return;
        }
        if (THEME_MODE.equals(key)) {
            Theme theme = "Light".equals(value) ? Theme.LIGHT : Theme.DARK;
            config.setTheme(theme);
            BridgeLabOneConfig.themeMode = theme == Theme.LIGHT ? 1 : 0;
            BridgeLabColors.apply(theme, config.getAccentColor());
            syncAndLog("themeMode", theme.name());
            return;
        }
        logNotWired(key);
    }

    public static void setSwitch(String key, boolean enabled) {
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            logNotWired(key);
            return;
        }
        if (CUE_SOUND.equals(key)) {
            config.setCueSoundEnabled(enabled);
            BridgeLabOneConfig.cueSoundEnabled = enabled;
            syncAndLog("cueSound", Boolean.toString(enabled));
            return;
        }
        if (SERVER_SAFE_MODE.equals(key)) {
            config.setMultiplayerSafeMode(enabled);
            BridgeLabOneConfig.multiplayerSafeMode = enabled;
            syncAndLog("serverSafeMode", Boolean.toString(enabled));
            return;
        }
        if (HUD_ENABLED.equals(key)) {
            config.setHudEnabled(enabled);
            BridgeLabOneConfig.hudEnabled = enabled;
            syncAndLog("hudEnabled", Boolean.toString(enabled));
            return;
        }
        logNotWired(key);
    }

    public static void setSlider(String key, float position) {
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            logNotWired(key);
            return;
        }
        float clamped = clamp01(position);
        if (TARGET_INTERVAL.equals(key)) {
            int value = sliderTargetInterval(clamped);
            config.setTargetIntervalMs(value);
            BridgeLabOneConfig.targetIntervalMs = value;
            syncAndLog("targetInterval", value + "ms");
            return;
        }
        if (TOLERANCE.equals(key)) {
            int value = sliderTolerance(clamped);
            config.setTolerancePercent(value / 100.0D);
            BridgeLabOneConfig.tolerancePercent = value;
            syncAndLog("tolerance", value + "%");
            return;
        }
        if (HUD_SCALE.equals(key)) {
            float value = sliderHudScale(clamped);
            config.setHudScale(value);
            BridgeLabOneConfig.hudScale = value;
            syncAndLog("hudScale", String.format(Locale.US, "%.2f", Float.valueOf(value)));
            return;
        }
        logNotWired(key);
    }

    public static void clickButton(String key, String label) {
        if (EDIT_HUD.equals(key)) {
            openHudEditor();
            return;
        }
        if (ACCENT_PICKER.equals(key) || ACCENT.equals(key)) {
            openAccentPicker();
            return;
        }
        BridgeLabConfig config = config();
        if (config == null || key == null) {
            logNotWired(label);
            return;
        }
        if (RESET_HUD.equals(key)) {
            config.setHudX(10);
            config.setHudY(10);
            config.setHudScale(1.0F);
            config.save();
            BridgeLabOneConfig.hudXOption = 10;
            BridgeLabOneConfig.hudYOption = 10;
            BridgeLabOneConfig.hudScale = 1.0F;
            syncAndLog("resetHud", "10,10,1.00");
            return;
        }
        if (PRESET_STRAIGHT.equals(key)) {
            applyPreset(config, BridgeLabConfig.GuidedPreset.STRAIGHT_NORMAL, "Straight Bridging Profile");
            return;
        }
        if (PRESET_DIAGONAL.equals(key)) {
            applyPreset(config, BridgeLabConfig.GuidedPreset.DIAGONAL_NORMAL, "Diagonal Bridging Profile");
            return;
        }
        if (PRESET_STRAIGHT_JUMP.equals(key)) {
            applyPreset(config, resolveStraightJumpPreset(config), "Straight Jump Profile");
            return;
        }
        if (RESET_APPEARANCE.equals(key)) {
            config.setTheme(Theme.DARK);
            config.setAccentColor(DEFAULT_ACCENT);
            BridgeLabOneConfig.themeMode = 0;
            BridgeLabColors.apply(Theme.DARK, DEFAULT_ACCENT);
            syncAndLog("resetAppearance", "Dark " + toHex(DEFAULT_ACCENT));
            return;
        }
        logNotWired(label);
    }

    public static void setAccentColor(int color) {
        BridgeLabConfig config = config();
        if (config == null) {
            logNotWired(ACCENT);
            return;
        }
        int normalized = 0xFF000000 | (color & 0x00FFFFFF);
        config.setAccentColor(normalized);
        BridgeLabColors.apply(config.getTheme(), normalized);
        syncAndLog("accentColor", toHex(normalized));
    }

    public static void setHudPositionAndScale(int x, int y, float scale) {
        BridgeLabConfig config = config();
        if (config == null) {
            logNotWired(EDIT_HUD);
            return;
        }
        int hudX = clampInt(x, 0, 800);
        int hudY = clampInt(y, 0, 450);
        float hudScale = Math.max(0.60F, Math.min(1.25F, scale));
        config.setHudX(hudX);
        config.setHudY(hudY);
        config.setHudScale(hudScale);
        config.save();
        BridgeLabOneConfig.hudXOption = hudX;
        BridgeLabOneConfig.hudYOption = hudY;
        BridgeLabOneConfig.hudScale = hudScale;
        syncAndLog("editHud", hudX + "," + hudY + "," + String.format(Locale.US, "%.2f", Float.valueOf(hudScale)));
    }

    public static int currentHudX() {
        BridgeLabConfig config = config();
        return config == null ? 10 : config.getHudX();
    }

    public static int currentHudY() {
        BridgeLabConfig config = config();
        return config == null ? 10 : config.getHudY();
    }

    public static float currentHudScale() {
        BridgeLabConfig config = config();
        return config == null ? 1.0F : config.getHudScale();
    }

    public static String accentDisplayValue() {
        return toHex(currentAccentColor());
    }

    public static void logSettingNotWired(String name) {
        logNotWired(name);
    }

    private static void openAccentPicker() {
        LOGGER.info("[BRIDGELAB_UI] Setting changed -> accentPicker=open");
        Minecraft.getMinecraft().displayGuiScreen(new BridgeLabAccentColorGui(BridgeLabGui.INSTANCE));
    }

    private static void openHudEditor() {
        LOGGER.info("[BRIDGELAB_UI] Setting changed -> editHud=open");
        Minecraft.getMinecraft().displayGuiScreen(new BridgeLabHudEditorGui(BridgeLabGui.INSTANCE));
    }

    private static void applyPreset(BridgeLabConfig config, BridgeLabConfig.GuidedPreset preset, String label) {
        if (preset == null) {
            LOGGER.info("[BRIDGELAB_UI] Preset not wired yet -> {}", label);
            return;
        }
        config.applyGuidedPreset(preset);
        mirrorTraining(config);
        BridgeLabOneConfig.syncToRuntime();
        BridgeLabDetectionEngine engine = BridgeLabMod.getInstance() == null ? null : BridgeLabMod.getInstance().getEngine();
        if (engine != null) {
            engine.resetGuidedDrillState(true);
        }
        LOGGER.info("[BRIDGELAB_UI] Setting changed -> {}={}", label, preset.getDisplayName());
    }

    private static void mirrorTraining(BridgeLabConfig config) {
        BridgeLabOneConfig.coachingMode = coachingModeIndex(config.getCoachingMode());
        BridgeLabOneConfig.speedVariant =
            config.getGuidedSpeedVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL ? 1 : 0;
        BridgeLabOneConfig.speedMutation =
            config.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP ? 1 : 0;
        BridgeLabOneConfig.blocksBeforeJump = config.getGuidedBlocksBeforeJump();
    }

    private static BridgeLabConfig config() {
        BridgeLabMod mod = BridgeLabMod.getInstance();
        return mod == null ? null : mod.getConfig();
    }

    private static void syncAndLog(String name, String value) {
        BridgeLabOneConfig.syncToRuntime();
        applyBridgeLabThemeFromRuntime();
        LOGGER.info("[BRIDGELAB_UI] Setting changed -> {}={}", name, value);
    }

    private static void logNotWired(String name) {
        LOGGER.info("[BRIDGELAB_UI] Setting not wired yet -> {}", safe(name));
    }

    private static BridgeLabConfig.CoachingMode coachingModeFromLabel(String label) {
        if ("Live Coach".equals(label)) {
            return BridgeLabConfig.CoachingMode.AUTO_DETECT;
        }
        if ("Guided Drill".equals(label)) {
            return BridgeLabConfig.CoachingMode.GUIDED;
        }
        return BridgeLabConfig.CoachingMode.OFF;
    }

    private static String displayCoachingMode(BridgeLabConfig.CoachingMode mode) {
        if (mode == BridgeLabConfig.CoachingMode.AUTO_DETECT) {
            return "Live Coach";
        }
        if (mode == BridgeLabConfig.CoachingMode.GUIDED) {
            return "Guided Drill";
        }
        return "Off";
    }

    private static int coachingModeIndex(BridgeLabConfig.CoachingMode mode) {
        if (mode == BridgeLabConfig.CoachingMode.AUTO_DETECT) {
            return 1;
        }
        if (mode == BridgeLabConfig.CoachingMode.GUIDED) {
            return 2;
        }
        return 0;
    }

    private static BridgeLabConfig.GuidedPreset resolveStraightJumpPreset(BridgeLabConfig config) {
        int blocks = config == null ? 2 : config.getGuidedBlocksBeforeJump();
        switch (blocks) {
            case 0:
                return BridgeLabConfig.GuidedPreset.STRAIGHT_JUMP_0;
            case 1:
                return BridgeLabConfig.GuidedPreset.STRAIGHT_JUMP_1;
            case 3:
                return BridgeLabConfig.GuidedPreset.STRAIGHT_JUMP_3;
            case 2:
            default:
                return BridgeLabConfig.GuidedPreset.STRAIGHT_JUMP_2;
        }
    }

    private static int sliderTargetInterval(float position) {
        return Math.round((100.0F + clamp01(position) * 400.0F) / 10.0F) * 10;
    }

    private static int sliderTolerance(float position) {
        return Math.round(5.0F + clamp01(position) * 45.0F);
    }

    private static float sliderHudScale(float position) {
        return Math.round((0.60F + clamp01(position) * 0.65F) * 100.0F) / 100.0F;
    }

    private static String[] legacyOptions(String label) {
        if ("Theme Mode".equals(label)) {
            return new String[] {"Dark", "Light"};
        }
        if ("Coaching Mode".equals(label)) {
            return new String[] {"Off", "Live Coach", "Guided Drill"};
        }
        if ("Speed Profile".equals(label)) {
            return new String[] {"Straight", "Diagonal"};
        }
        if ("Jump Pattern".equals(label)) {
            return new String[] {"Normal", "Jump"};
        }
        return new String[] {""};
    }

    private static String onOff(boolean enabled) {
        return enabled ? "On" : "Off";
    }

    private static String toHex(int color) {
        String hex = Integer.toHexString(color & 0x00FFFFFF).toUpperCase(Locale.US);
        while (hex.length() < 6) {
            hex = "0" + hex;
        }
        return "#" + hex;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
