package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.annotations.Header;
import cc.polyfrost.oneconfig.config.annotations.Info;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.InfoType;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.config.data.OptionSize;
import cxwb.bridgelab.BridgeLabMod;
import cxwb.bridgelab.client.ui.theme.Theme;
import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.sessions.BridgeLabDevRecorder;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine;
import cxwb.bridgelab.features.detection.GroundTruthLabel;
import cxwb.bridgelab.features.coaching.BridgeLabPracticeHelper;
import cxwb.bridgelab.features.sessions.BridgeLabSessionRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatComponentText;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Legacy/reference OneConfig-backed settings bridge for BridgeLab.
 *
 * The active in-game UI path is BridgeLabGui. This class remains for runtime
 * synchronization and fallback/reference support until OneConfig can be removed
 * safely in a later cleanup phase.
 */
public class BridgeLabOneConfig extends Config {

    private static final transient Logger LOGGER = LogManager.getLogger("BridgeLab");
    static final transient boolean DEBUG_MODE = true;
    private static final transient String ICON_PATH = "/assets/bridgelab/textures/gui/bridgelab_logo.png";
    private static final transient int ICON_RENDER_SIZE = 56;
    private static final transient String COACH = "Training";
    private static final transient String DISPLAY = "BridgeLab HUD";
    private static final transient String ACTIONS = "Practice Actions";
    private static final transient String REVIEWS = "Session Review";
    private static final transient String PROFILES = "BridgeLab Presets";
    private static final transient String DEVELOPER = "Developer";
    private static final transient int PAGE_BRIDGELAB = 0;
    private static final transient int PAGE_HUD = 1;
    private static final transient int PAGE_PRESETS = 2;
    private static final transient int PAGE_THEMES = 3;
    private static final transient int DEFAULT_ACCENT = BridgeLabUiTheme.ACCENT_GREEN;

    private static transient BridgeLabDetectionEngine engine;
    private static transient BridgeLabSessionRecorder recorder;
    private static transient BridgeLabDevRecorder devRecorder;
    private static transient BridgeLabConfig runtimeConfig;
    private static transient BridgeLabPracticeHelper practiceHelper;
    private static transient BridgeLabHud activeHud;
    private static transient BridgeLabOneConfig activeConfig;
    private static transient float lastAppliedHudScale = -1.0F;
    private static transient int lastHudX = Integer.MIN_VALUE;
    private static transient int lastHudY = Integer.MIN_VALUE;
    private static transient Theme lastAppliedTheme;
    private static transient int lastAppliedAccent = Integer.MIN_VALUE;
    private static transient boolean refreshingAppearance;
    private static transient boolean appearanceRebuildQueued;
    private static transient int pendingAppearancePage = PAGE_BRIDGELAB;
    private static transient Theme pendingAppearanceTheme = Theme.DARK;
    private static transient int pendingAppearanceAccent = DEFAULT_ACCENT;
    private static transient long lastAppearanceActionMs;
    private static transient long lastRenderLogMs;
    @Switch(
        name = "Show BridgeLab HUD",
        description = "Shows or hides the in-game BridgeLab HUD.",
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Live HUD"
    )
    public static boolean hudEnabled = false;

    @Dropdown(
        name = "Coaching Mode",
        options = {"Off", "Live Coach", "Guided Drill"},
        description = "Controls whether BridgeLab stays quiet, gives live feedback, or runs a selected guided drill.",
        size = OptionSize.DUAL,
        category = COACH,
        subcategory = "Coach"
    )
    public static int coachingMode = 0;

    @Dropdown(
        name = "Speed Profile",
        options = {"Straight", "Diagonal"},
        description = "Selects the guided speed-bridging lane.",
        size = OptionSize.DUAL,
        category = COACH,
        subcategory = "Guided Speed"
    )
    public static int speedVariant = 0;

    @Dropdown(
        name = "Jump Pattern",
        options = {"Normal", "Jump"},
        description = "Shows jump-only settings only when the jump pattern is active.",
        size = OptionSize.DUAL,
        category = COACH,
        subcategory = "Guided Speed"
    )
    public static int speedMutation = 0;

    @Slider(
        name = "Blocks Before Jump",
        min = 0f,
        max = 3f,
        step = 1,
        description = "Number of placed blocks before the jump cue in guided jump drills.",
        category = COACH,
        subcategory = "Guided Speed",
        instant = true
    )
    public static int blocksBeforeJump = 2;

    @Dropdown(
        name = "Diagonal Face",
        options = {"Face A", "Face B"},
        description = "Chooses the diagonal facing pattern for diagonal guided drills.",
        size = OptionSize.DUAL,
        category = COACH,
        subcategory = "Guided Speed"
    )
    public static int diagonalFace = 0;

    @Switch(
        name = "Cue Sound",
        description = "Plays BridgeLab timing feedback when coaching is active.",
        size = OptionSize.DUAL,
        category = COACH,
        subcategory = "Timing"
    )
    public static boolean cueSoundEnabled = true;

    @Slider(
        name = "Target Interval",
        min = 100f,
        max = 500f,
        step = 10,
        description = "Target milliseconds between bridge placements.",
        category = COACH,
        subcategory = "Timing",
        instant = true
    )
    public static int targetIntervalMs = 250;

    @Slider(
        name = "Tolerance",
        min = 5f,
        max = 50f,
        step = 1,
        description = "Allowed timing window around the target interval.",
        category = COACH,
        subcategory = "Timing",
        instant = true
    )
    public static int tolerancePercent = 20;

    @HUD(
        name = "BridgeLab HUD",
        category = DISPLAY,
        subcategory = "Advanced HUD Appearance"
    )
    public BridgeLabHud bridgeLabHud;

    @Switch(
        name = "Show CPS",
        description = "Adds clicks-per-second to the live HUD when available.",
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Advanced HUD Appearance"
    )
    public static boolean showCps = true;

    @Switch(
        name = "Show Timing",
        description = "Adds current timing and target timing to the live HUD.",
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Advanced HUD Appearance"
    )
    public static boolean showTiming = true;

    @Switch(
        name = "Advanced HUD Appearance",
        description = "Shows OneConfig's detailed HUD appearance controls.",
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Advanced HUD Appearance"
    )
    public static boolean showAdvancedHudAppearance = false;

    @Slider(
        name = "HUD Scale",
        min = 0.60f,
        max = 1.25f,
        description = "Scales the BridgeLab HUD.",
        category = DISPLAY,
        subcategory = "Live HUD",
        instant = true
    )
    public static float hudScale = 1.0f;

    @Button(
        name = "Edit HUD",
        text = "Open",
        description = "Opens the BridgeLab HUD position editor.",
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Live HUD"
    )
    public transient Runnable editHud = new Runnable() {
        @Override
        public void run() {
            openOneConfigHudEditor();
        }
    };

    public static int hudXOption = 10;
    public static int hudYOption = 10;

    @Info(
        text = "Position is saved from Edit HUD. Use Reset HUD to move it back to 10, 10.",
        type = InfoType.INFO,
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Advanced HUD Appearance"
    )
    public static boolean hudPositionSummary = false;

    @Button(
        name = "Reset HUD",
        text = "Reset",
        description = "Moves the BridgeLab HUD back to the safe top-left position.",
        size = OptionSize.DUAL,
        category = DISPLAY,
        subcategory = "Live HUD"
    )
    public transient Runnable resetHudPosition = new Runnable() {
        @Override
        public void run() {
            resetHudPosition();
        }
    };

    @Slider(
        name = "BridgeLab Page Scale",
        min = 0.80f,
        max = 1.20f,
        description = "Controls BridgeLab-owned overlays. OneConfig's shell scale is controlled by OneConfig itself.",
        category = PROFILES,
        subcategory = "Themes",
        instant = true
    )
    public static float contentScale = 1.0f;

    @Switch(
        name = "Server Safe Mode",
        description = "Blocks teleport, setup, and inventory actions on multiplayer servers.",
        size = OptionSize.DUAL,
        category = ACTIONS,
        subcategory = "Safety"
    )
    public static boolean multiplayerSafeMode = true;

    @Button(
        name = "Mark Start",
        text = "Mark",
        description = "Saves your current position, sets respawn, and resets nearby drill blocks.",
        size = OptionSize.DUAL,
        category = ACTIONS,
        subcategory = "Fast Actions"
    )
    public transient Runnable markStart = new Runnable() {
        @Override
        public void run() {
            runPracticeAction(PracticeAction.MARK_START);
        }
    };

    @Button(
        name = "Return to Start",
        text = "Return",
        description = "Teleports back to the marked practice start.",
        size = OptionSize.DUAL,
        category = ACTIONS,
        subcategory = "Fast Actions"
    )
    public transient Runnable returnToStart = new Runnable() {
        @Override
        public void run() {
            runPracticeAction(PracticeAction.RETURN_TO_START);
        }
    };

    @Button(
        name = "Reset Drill",
        text = "Reset",
        description = "Clears tracked drill blocks and returns to the marked start.",
        size = OptionSize.DUAL,
        category = ACTIONS,
        subcategory = "Fast Actions"
    )
    public transient Runnable resetDrill = new Runnable() {
        @Override
        public void run() {
            runPracticeAction(PracticeAction.RESET_DRILL);
        }
    };

    @Button(
        name = "Apply Practice Setup",
        text = "Apply",
        description = "Sets up the singleplayer practice world for clean BridgeLab drills.",
        size = OptionSize.DUAL,
        category = ACTIONS,
        subcategory = "Practice World"
    )
    public transient Runnable practiceSetup = new Runnable() {
        @Override
        public void run() {
            runPracticeAction(PracticeAction.SETUP_WORLD);
        }
    };

    @Button(
        name = "Give Blocks",
        text = "Fill",
        description = "Fills the hotbar with bridge blocks in singleplayer practice.",
        size = OptionSize.DUAL,
        category = ACTIONS,
        subcategory = "Practice World"
    )
    public transient Runnable giveBlocks = new Runnable() {
        @Override
        public void run() {
            runPracticeAction(PracticeAction.GIVE_BLOCKS);
        }
    };

    @Info(
        text = "Recording saves sessions to BridgeLab's session archive. Rich charts belong in a dedicated BridgeLab review page next.",
        type = InfoType.INFO,
        size = OptionSize.DUAL,
        category = REVIEWS,
        subcategory = "Recording"
    )
    public static boolean reviewInfo = false;

    @Info(
        text = "Profiles apply real BridgeLab training state. Appearance controls the BridgeLab shell and HUD colors.",
        type = InfoType.INFO,
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Guide"
    )
    public static boolean presetInfo = false;

    @Button(
        name = "Recording",
        text = "Start / Stop",
        description = "Starts or stops the active practice recording.",
        size = OptionSize.DUAL,
        category = REVIEWS,
        subcategory = "Recording"
    )
    public transient Runnable toggleSessionRecording = new Runnable() {
        @Override
        public void run() {
            toggleSessionRecording();
        }
    };

    @Button(
        name = "Save Current Session",
        text = "Save",
        description = "Saves the current session without leaving the OneConfig UI.",
        size = OptionSize.DUAL,
        category = REVIEWS,
        subcategory = "Recording"
    )
    public transient Runnable saveCurrentSession = new Runnable() {
        @Override
        public void run() {
            saveCurrentSession();
        }
    };

    @Button(
        name = "Review Latest Session",
        text = "Latest",
        description = "Prints the latest saved session summary until the BridgeLab review page is added.",
        size = OptionSize.DUAL,
        category = REVIEWS,
        subcategory = "Review"
    )
    public transient Runnable reviewLatestSession = new Runnable() {
        @Override
        public void run() {
            showLatestSessionSummary();
        }
    };

    @Button(
        name = "Clear Current Session",
        text = "Clear",
        description = "Clears only the current live session. Saved sessions stay archived.",
        size = OptionSize.DUAL,
        category = REVIEWS,
        subcategory = "Recording"
    )
    public transient Runnable clearSession = new Runnable() {
        @Override
        public void run() {
            clearCurrentSession();
        }
    };

    @Slider(
        name = "Review Segment Seconds",
        min = 1f,
        max = 8f,
        step = 1,
        description = "Bucket size used by BridgeLab review graphs.",
        category = REVIEWS,
        subcategory = "Review",
        instant = true
    )
    public static int reviewSegmentSeconds = 3;

    @Button(
        name = "Straight Bridging Profile",
        text = "Apply",
        description = "Applies the fast straight-bridging guided setup.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Profiles"
    )
    public transient Runnable applyStraightProfile = new Runnable() {
        @Override
        public void run() {
            applyGuidedProfile(BridgeLabConfig.GuidedPreset.STRAIGHT_NORMAL);
        }
    };

    @Button(
        name = "Diagonal Bridging Profile",
        text = "Apply",
        description = "Applies the diagonal guided setup.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Profiles"
    )
    public transient Runnable applyDiagonalProfile = new Runnable() {
        @Override
        public void run() {
            applyGuidedProfile(BridgeLabConfig.GuidedPreset.DIAGONAL_NORMAL);
        }
    };

    @Button(
        name = "Straight Jump Profile",
        text = "Apply",
        description = "Applies the straight jump guided setup using the current jump spacing.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Profiles"
    )
    public transient Runnable applyStraightJumpProfile = new Runnable() {
        @Override
        public void run() {
            applyGuidedProfile(resolveStraightJumpPreset());
        }
    };

    @Dropdown(
        name = "Theme Mode",
        options = {"Dark", "Light"},
        description = "Switches the BridgeLab shell between dark and light mode.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Appearance"
    )
    public static int themeMode = 0;

    @Button(
        name = "Custom Accent Color",
        text = "Edit",
        description = "Opens BridgeLab's opaque accent color picker.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Appearance"
    )
    public transient Runnable openAccentColorPicker = new Runnable() {
        @Override
        public void run() {
            openAccentColorPicker();
        }
    };

    @Button(
        name = "Reset Appearance",
        text = "Reset",
        description = "Restores only Dark mode and the default BridgeLab accent.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Appearance"
    )
    public transient Runnable resetAppearance = new Runnable() {
        @Override
        public void run() {
            resetAppearance();
        }
    };

    @Switch(
        name = "Blur Backgrounds",
        description = "Used by BridgeLab custom screens where supported.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Themes"
    )
    public static boolean blurEnabled = false;

    @Switch(
        name = "Drag Preview Hint",
        description = "Shows BridgeLab drag hints on custom HUD/review editing surfaces.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Themes"
    )
    public static boolean dragPreviewHintEnabled = true;

    @Button(
        name = "Reset BridgeLab UI",
        text = "Reset",
        description = "Restores BridgeLab UI, HUD, theme, and layout settings without changing training settings.",
        size = OptionSize.DUAL,
        category = PROFILES,
        subcategory = "Themes"
    )
    public transient Runnable resetBridgeLabUi = new Runnable() {
        @Override
        public void run() {
            resetBridgeLabUi();
        }
    };

    @Switch(
        name = "Developer Mode",
        description = "Reveals BridgeLab debugging and recorder controls.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Access"
    )
    public static boolean developerModeEnabled = false;

    @Switch(
        name = "Debug Logging",
        description = "Writes BridgeLab debug events when developer mode is active.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Debug"
    )
    public static boolean debugLoggingEnabled = true;

    @Switch(
        name = "Dev Overlay",
        description = "Shows the developer overlay while developer mode is active.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Overlay"
    )
    public static boolean devOverlayEnabled = false;

    @Slider(
        name = "Dev Overlay Scale",
        min = 0.75f,
        max = 1.25f,
        description = "Scales the developer overlay immediately.",
        category = DEVELOPER,
        subcategory = "Overlay",
        instant = true
    )
    public static float devOverlayScale = 1.0f;

    @Switch(
        name = "Verbose Tick Logging",
        description = "Captures high-volume per-tick recorder details.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Recorder"
    )
    public static boolean devVerboseTickLogging = true;

    @Switch(
        name = "Use Gzip Logs",
        description = "Compresses developer recorder output.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Recorder"
    )
    public static boolean devUseGzip = false;

    @Dropdown(
        name = "Ground Truth Label",
        options = {"Speed Bridge", "One Stack"},
        description = "Labels new developer recorder samples.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Recorder"
    )
    public static int devCurrentLabel = 0;

    @Button(
        name = "Reset Dev Logs",
        text = "Reset",
        description = "Deletes stored developer recorder logs.",
        size = OptionSize.DUAL,
        category = DEVELOPER,
        subcategory = "Recorder"
    )
    public transient Runnable resetDevLogs = new Runnable() {
        @Override
        public void run() {
            resetDevLogs();
        }
    };

    public BridgeLabOneConfig(BridgeLabConfig config) {
        super(new Mod(BridgeLabMod.NAME, ModType.UTIL_QOL, ICON_PATH, ICON_RENDER_SIZE, ICON_RENDER_SIZE),
            BridgeLabMod.MODID + ".json");
        activeConfig = this;
        runtimeConfig = config;
        seedFromRuntime(config);
        BridgeLabUiTheme.apply(themeFromIndex(themeMode), effectiveAccentColor());
        bridgeLabHud = new BridgeLabHud(hudEnabled, config == null ? 10 : config.getHudX(),
            config == null ? 10 : config.getHudY(), hudScale);
        bridgeLabHud.applyBridgeLabStyle(themeFromIndex(themeMode), effectiveAccentColor());
        activeHud = bridgeLabHud;
        initialize();
        seedFromRuntime(config);
        BridgeLabUiTheme.apply(themeFromIndex(themeMode), effectiveAccentColor());
        if (config != null && !config.isHudEnabled()) {
            hudEnabled = false;
            bridgeLabHud.setBridgeLabEnabled(false);
        }
        bridgeLabHud.setBridgeLabPosition(hudXOption, hudYOption);
        bridgeLabHud.applyBridgeLabStyle(themeFromIndex(themeMode), effectiveAccentColor());
        lastAppliedTheme = themeFromIndex(themeMode);
        lastAppliedAccent = effectiveAccentColor();
        bridgeLabHud.clampBridgeLabAppearance();
        activeHud = bridgeLabHud;
        runtimeConfig = config;
        configureVisibility();
        configureListeners();
        syncToRuntime();
    }

    @Override
    public void openGui() {
        openGuiAt(getRememberedShellPage());
    }

    public void openMainGui() {
        openGuiAt(PAGE_BRIDGELAB);
    }

    public static BridgeLabOneConfig getActiveConfig() {
        return activeConfig;
    }

    public static void openActiveGui() {
        if (activeConfig != null) {
            syncToRuntime();
            activeConfig.openGui();
        }
    }

    public static void openActiveMainGui() {
        if (activeConfig != null) {
            syncToRuntime();
            activeConfig.openMainGui();
        }
    }

    private void openGuiAt(int pageIndex) {
        syncToRuntime();
        Theme theme = runtimeConfig == null ? themeFromIndex(themeMode) : runtimeConfig.getTheme();
        int accent = runtimeConfig == null ? effectiveAccentColor() : runtimeConfig.getAccentColor();
        openGuiAtWithAppearance(pageIndex, theme, accent, false);
    }

    private void openGuiAtWithAppearance(int pageIndex, Theme theme, int accent, boolean rebuildOptions) {
        applyOneConfigRuntimePreferences();
        ensureOneConfigLwjglBootstrap();
        if (mod == null || mod.defaultPage == null) {
            return;
        }
        int clampedPage = clampShellPageIndex(pageIndex);
        applyAppearance(theme, accent);
        if (rebuildOptions) {
            rebuildBridgeLabOptionTree(theme, accent);
        }
        BridgeLabOneConfigGui screen = new BridgeLabOneConfigGui(
            pageForIndex(mod.defaultPage, clampedPage),
            mod.defaultPage,
            clampedPage
        );
        logUi("Opening config screen \u2192 " + screen.getClass().getSimpleName());
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.displayGuiScreen(screen);
        try {
            minecraft.setIngameNotInFocus();
        } catch (Throwable ignored) {
        }
        logUi("Current screen after open \u2192 "
            + (minecraft.currentScreen == null ? "null" : minecraft.currentScreen.getClass().getSimpleName()));
    }

    static void rememberShellPage(int pageIndex) {
        int clampedPage = clampShellPageIndex(pageIndex);
        if (runtimeConfig == null || runtimeConfig.getLastPanelTab() == clampedPage) {
            return;
        }
        runtimeConfig.setLastPanelTab(clampedPage);
        runtimeConfig.save();
    }

    public static void bindRuntime(BridgeLabDetectionEngine detectionEngine, BridgeLabSessionRecorder sessionRecorder,
                                   BridgeLabDevRecorder recorderInstance, BridgeLabConfig config) {
        engine = detectionEngine;
        recorder = sessionRecorder;
        devRecorder = recorderInstance;
        runtimeConfig = config;
        practiceHelper = new BridgeLabPracticeHelper(config, detectionEngine);
        syncToRuntime();
    }

    public static boolean isOneConfigHudActive() {
        return activeHud != null && activeHud.isEnabled();
    }

    public static boolean isRealOneConfigActive() {
        return activeHud != null;
    }

    public static void fillHudLines(List<String> lines, boolean example) {
        if (lines == null) {
            return;
        }
        if (example || runtimeConfig == null || engine == null) {
            lines.add("BridgeLab");
            lines.add("Guided | Ready");
            lines.add("Timing 250ms +/-20%");
            return;
        }

        lines.add("BridgeLab");
        lines.add(runtimeConfig.getCoachingMode().getDisplayName() + " | "
            + (engine.isCoachReady() ? "Go" : "Hold"));
        if (showTiming) {
            lines.add(engine.getCoachPatternText() + " | " + engine.getCoachTargetText());
        }
        BridgeLabDetectionEngine.DebugSnapshot snapshot = engine.getLastDebugSnapshot();
        if (showCps && snapshot != null && snapshot.intervalMs > 0L) {
            lines.add(String.format(Locale.US, "%.1f CPS", Double.valueOf(1000.0D / snapshot.intervalMs)));
        }
        if (runtimeConfig.isDeveloperModeEnabled() && snapshot != null) {
            lines.add("Confidence " + Math.round(snapshot.confidence * 100.0D) + "%");
        }
    }

    public static void syncToRuntime() {
        if (runtimeConfig == null) {
            return;
        }

        syncHudFromOneConfig();

        setCoachingModeIfChanged(toCoachingMode(coachingMode));
        setVariantIfChanged(speedVariant == 1
            ? BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL
            : BridgeLabConfig.GuidedSpeedVariantGroup.STRAIGHT);
        setMutationIfChanged(speedMutation == 1
            ? BridgeLabConfig.GuidedSpeedMutation.JUMP
            : BridgeLabConfig.GuidedSpeedMutation.NORMAL);
        setBlocksBeforeJumpIfChanged(blocksBeforeJump);
        setDiagonalFaceIfChanged(diagonalFace == 1
            ? BridgeLabConfig.GuidedDiagonalFace.FACE_B
            : BridgeLabConfig.GuidedDiagonalFace.FACE_A);
        setBooleanIfChanged(RuntimeBoolean.HUD_ENABLED, hudEnabled);
        setBooleanIfChanged(RuntimeBoolean.SHOW_CPS, showCps);
        setBooleanIfChanged(RuntimeBoolean.SHOW_TIMING, showTiming);
        setFloatIfChanged(RuntimeFloat.HUD_SCALE, hudScale);
        setFloatIfChanged(RuntimeFloat.CONTENT_SCALE, contentScale);
        setBooleanIfChanged(RuntimeBoolean.CUE_SOUND, cueSoundEnabled);
        setBooleanIfChanged(RuntimeBoolean.SERVER_SAFE, multiplayerSafeMode);
        setTargetIntervalIfChanged(targetIntervalMs);
        setToleranceIfChanged(tolerancePercent / 100.0D);
        syncHudPositionToRuntime();
        if (activeHud != null) {
            activeHud.clampBridgeLabAppearance();
        }
        setBooleanIfChanged(RuntimeBoolean.BLUR, blurEnabled);
        setBooleanIfChanged(RuntimeBoolean.DRAG_PREVIEW_HINT, dragPreviewHintEnabled);
        setBooleanIfChanged(RuntimeBoolean.DEVELOPER_MODE, developerModeEnabled);
        setBooleanIfChanged(RuntimeBoolean.DEBUG_LOGGING, debugLoggingEnabled);
        setBooleanIfChanged(RuntimeBoolean.DEV_OVERLAY, developerModeEnabled && devOverlayEnabled);
        setFloatIfChanged(RuntimeFloat.DEV_OVERLAY_SCALE, devOverlayScale);
        setBooleanIfChanged(RuntimeBoolean.DEV_VERBOSE_TICK, devVerboseTickLogging);
        setBooleanIfChanged(RuntimeBoolean.DEV_USE_GZIP, devUseGzip);
        setDevLabelIfChanged(devCurrentLabel == 1 ? GroundTruthLabel.ONE_STACK : GroundTruthLabel.SPEED_BRIDGE);
        setReviewSegmentSecondsIfChanged(reviewSegmentSeconds);
        applyOneConfigRuntimePreferences();
    }

    private void configureVisibility() {
        hideIf("speedVariant", () -> !isGuidedTrainingSelected());
        hideIf("speedMutation", () -> !isGuidedTrainingSelected());
        hideIf("blocksBeforeJump", () -> !isGuidedJumpSelected());
        hideIf("diagonalFace", () -> !isGuidedDiagonalSelected());
        hideIf("showCps", () -> !isHudRelevant() || !showAdvancedHudAppearance);
        hideIf("showTiming", () -> !isHudRelevant() || !showAdvancedHudAppearance);
        hideIf("bridgeLabHud", () -> true);
        hideIf("hudScale", () -> !isHudRelevant());
        hideIf("debugLoggingEnabled", () -> !developerModeEnabled);
        hideIf("devOverlayEnabled", () -> !developerModeEnabled);
        hideIf("devOverlayScale", () -> !developerModeEnabled || !devOverlayEnabled);
        hideIf("devVerboseTickLogging", () -> !developerModeEnabled);
        hideIf("devUseGzip", () -> !developerModeEnabled);
        hideIf("devCurrentLabel", () -> !developerModeEnabled);
        hideIf("resetDevLogs", () -> !developerModeEnabled);
    }

    private void configureListeners() {
        addSyncListener("coachingMode");
        addSyncListener("speedVariant");
        addSyncListener("speedMutation");
        addSyncListener("blocksBeforeJump");
        addSyncListener("diagonalFace");
        addSyncListener("cueSoundEnabled");
        addSyncListener("targetIntervalMs");
        addSyncListener("tolerancePercent");
        addSyncListener("showCps");
        addSyncListener("showTiming");
        addSyncListener("showAdvancedHudAppearance");
        addSyncListener("hudEnabled");
        addSyncListener("hudScale");
        addSyncListener("hudXOption");
        addSyncListener("hudYOption");
        addSyncListener("contentScale");
        addSyncListener("multiplayerSafeMode");
        addSyncListener("reviewSegmentSeconds");
        addListener("themeMode", new Runnable() {
            @Override
            public void run() {
                logCallback("themeMode");
                syncAppearanceAndRebuild();
            }
        });
        addSyncListener("blurEnabled");
        addSyncListener("dragPreviewHintEnabled");
        addSyncListener("developerModeEnabled");
        addSyncListener("debugLoggingEnabled");
        addSyncListener("devOverlayEnabled");
        addSyncListener("devOverlayScale");
        addSyncListener("devVerboseTickLogging");
        addSyncListener("devUseGzip");
        addSyncListener("devCurrentLabel");
    }

    private void addSyncListener(final String optionName) {
        addListener(optionName, new Runnable() {
            @Override
            public void run() {
                logCallback(optionName);
                syncToRuntime();
            }
        });
    }

    private static boolean isGuidedTrainingSelected() {
        return toCoachingMode(coachingMode) == BridgeLabConfig.CoachingMode.GUIDED;
    }

    private static boolean isGuidedJumpSelected() {
        return isGuidedTrainingSelected() && speedMutation == 1;
    }

    private static boolean isGuidedDiagonalSelected() {
        return isGuidedTrainingSelected() && speedVariant == 1;
    }

    private static boolean isHudRelevant() {
        return hudEnabled;
    }

    private static void syncHudFromOneConfig() {
        if (activeHud == null) {
            return;
        }

        activeHud.setBridgeLabEnabled(hudEnabled);
        if (!hudEnabled && runtimeConfig != null && runtimeConfig.isFirstRunHintEnabled()) {
            runtimeConfig.dismissFirstRunHint();
        }
        float editedScale = clampFloat(activeHud.getScale(), 0.60F, 1.25F);
        if (lastAppliedHudScale >= 0.0F && Float.compare(editedScale, lastAppliedHudScale) != 0) {
            hudScale = editedScale;
        }
        hudScale = clampFloat(hudScale, 0.60F, 1.25F);
        boolean positionChangedBySettings = lastHudX != Integer.MIN_VALUE
            && (hudXOption != lastHudX || hudYOption != lastHudY);
        if (positionChangedBySettings) {
            hudXOption = clampInt(hudXOption, 0, 800);
            hudYOption = clampInt(hudYOption, 0, 450);
            activeHud.setBridgeLabPosition(hudXOption, hudYOption);
        }

        activeHud.setScale(hudScale, false);
        activeHud.clampBridgeLabAppearance();
        hudScale = activeHud.getScale();
        lastAppliedHudScale = hudScale;

        int hudX = clampInt(Math.round(activeHud.getHudX()), 0, 800);
        int hudY = clampInt(Math.round(activeHud.getHudY()), 0, 450);
        hudXOption = hudX;
        hudYOption = hudY;
        boolean moved = hudX != lastHudX || hudY != lastHudY;
        boolean runtimeMoved = runtimeConfig.getHudX() != hudX || runtimeConfig.getHudY() != hudY;
        if (moved && runtimeMoved) {
            runtimeConfig.setHudX(hudX);
            runtimeConfig.setHudY(hudY);
            runtimeConfig.save();
        }
        lastHudX = hudX;
        lastHudY = hudY;
    }

    private static void seedFromRuntime(BridgeLabConfig config) {
        if (config == null) {
            return;
        }
        coachingMode = toCoachingModeIndex(config.getCoachingMode());
        speedVariant = config.getGuidedSpeedVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL ? 1 : 0;
        speedMutation = config.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP ? 1 : 0;
        blocksBeforeJump = config.getGuidedBlocksBeforeJump();
        diagonalFace = config.getGuidedDiagonalFace() == BridgeLabConfig.GuidedDiagonalFace.FACE_B ? 1 : 0;
        cueSoundEnabled = config.isCueSoundEnabled();
        multiplayerSafeMode = config.isMultiplayerSafeMode();
        targetIntervalMs = (int) config.getTargetIntervalMs();
        tolerancePercent = (int) Math.round(config.getTolerancePercent() * 100.0D);
        hudEnabled = config.isHudEnabled();
        showCps = config.showCps();
        showTiming = config.showTiming();
        hudScale = clampFloat(config.getHudScale(), 0.60F, 1.25F);
        hudXOption = clampInt(config.getHudX(), 0, 800);
        hudYOption = clampInt(config.getHudY(), 0, 450);
        contentScale = clampFloat(config.getContentScale(), 0.80F, 1.20F);
        themeMode = themeToIndex(config.getTheme());
        blurEnabled = config.isBlurEnabled();
        dragPreviewHintEnabled = config.isDragPreviewHintEnabled();
        developerModeEnabled = config.isDeveloperModeEnabled();
        debugLoggingEnabled = config.isDebugLoggingEnabled();
        devOverlayEnabled = config.isDevOverlayEnabled();
        devOverlayScale = clampFloat(config.getDevOverlayScale(), 0.75F, 1.25F);
        devVerboseTickLogging = config.isDevVerboseTickLogging();
        devUseGzip = config.isDevUseGzip();
        devCurrentLabel = config.getDevCurrentLabel() == GroundTruthLabel.ONE_STACK ? 1 : 0;
        reviewSegmentSeconds = config.getReviewSegmentSeconds();
    }

    private static void runPracticeAction(PracticeAction action) {
        syncToRuntime();
        if (practiceHelper == null || action == null) {
            showStatus("BridgeLab runtime is not ready yet.");
            return;
        }
        if (runtimeConfig != null && runtimeConfig.isMultiplayerSafeMode()
            && (action == PracticeAction.MARK_START
            || action == PracticeAction.RETURN_TO_START
            || action == PracticeAction.RESET_DRILL
            || action == PracticeAction.SETUP_WORLD
            || action == PracticeAction.GIVE_BLOCKS)) {
            showStatus("Disabled in Server Safe Mode.");
            return;
        }
        BridgeLabPracticeHelper.Result result;
        switch (action) {
            case MARK_START:
                result = practiceHelper.markStartPoint();
                break;
            case RETURN_TO_START:
                result = practiceHelper.resetToMarkedStart();
                break;
            case RESET_DRILL:
                result = practiceHelper.resetGuidedDrill();
                break;
            case SETUP_WORLD:
                result = practiceHelper.applyPracticeWorldSetup();
                break;
            case GIVE_BLOCKS:
                result = practiceHelper.giveBlocks();
                break;
            default:
                return;
        }
        if ((action == PracticeAction.RETURN_TO_START || action == PracticeAction.RESET_DRILL)
            && result != null && result.success) {
            practiceHelper.showReturnResult(result, recorder);
        } else {
            practiceHelper.showResult(result);
        }
    }

    private static void resetHudPosition() {
        hudXOption = 10;
        hudYOption = 10;
        if (activeHud != null) {
            activeHud.setBridgeLabPosition(hudXOption, hudYOption);
        }
        syncToRuntime();
        showStatus("HUD position reset.");
    }

    private static void openOneConfigHudEditor() {
        try {
            rememberShellPage(PAGE_HUD);
            syncToRuntime();
            if (activeHud != null) {
                activeHud.setScale(hudScale, false);
                activeHud.setBridgeLabPosition(hudXOption, hudYOption);
                activeHud.clampBridgeLabAppearance();
            }
            Minecraft.getMinecraft().displayGuiScreen(new BridgeLabHudPositionGui());
        } catch (Throwable ignored) {
            showStatus("HUD editor is unavailable in this OneConfig runtime.");
        }
    }

    private static void openAccentColorPicker() {
        rememberShellPage(PAGE_THEMES);
        int currentAccent = runtimeConfig == null ? BridgeLabUiTheme.ACCENT_GREEN : runtimeConfig.getAccentColor();
        Minecraft.getMinecraft().displayGuiScreen(new BridgeLabAccentColorGui(currentAccent));
    }

    private static void applyAccentColorFromPicker(int color) {
        int accent = BridgeLabUiTheme.normalizeAccent(color);
        logTheme("Accent color updated \u2192 " + formatColor(accent));
        Theme targetTheme = runtimeConfig == null ? themeFromIndex(themeMode) : runtimeConfig.getTheme();
        requestAppearanceRebuild(targetTheme, accent, PAGE_THEMES, false);
    }

    private static void syncAppearanceAndRebuild() {
        Theme oldTheme = lastAppliedTheme == null ? (runtimeConfig == null ? themeFromIndex(themeMode) : runtimeConfig.getTheme()) : lastAppliedTheme;
        Theme newTheme = themeFromIndex(themeMode);
        logTheme("Theme change requested \u2192 " + formatTheme(oldTheme) + " \u2192 " + formatTheme(newTheme));
        int accent = runtimeConfig == null ? effectiveAccentColor() : runtimeConfig.getAccentColor();
        requestAppearanceRebuild(newTheme, accent, getRememberedShellPage(), false);
    }

    private static void syncAppearanceAndRebuild(int pageIndex) {
        Theme targetTheme = runtimeConfig == null ? themeFromIndex(themeMode) : runtimeConfig.getTheme();
        int accent = runtimeConfig == null ? effectiveAccentColor() : runtimeConfig.getAccentColor();
        requestAppearanceRebuild(targetTheme, accent, pageIndex, false);
    }

    private static void requestAppearanceRebuild(Theme theme, int accent, int pageIndex, boolean forceLogState) {
        Theme targetTheme = theme == null ? Theme.DARK : theme;
        int targetAccent = BridgeLabUiTheme.normalizeAccent(accent);
        themeMode = themeToIndex(targetTheme);
        if (runtimeConfig == null) {
            BridgeLabUiTheme.apply(targetTheme, targetAccent);
            return;
        }
        setThemeIfChanged(targetTheme);
        setAccentIfChanged(targetAccent);
        pendingAppearancePage = clampShellPageIndex(pageIndex);
        pendingAppearanceTheme = targetTheme;
        pendingAppearanceAccent = targetAccent;
        if (forceLogState) {
            logState("Theme state = " + formatTheme(targetTheme));
            logState("Accent state = " + formatColor(targetAccent));
        }
        if (appearanceRebuildQueued) {
            return;
        }
        appearanceRebuildQueued = true;
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                appearanceRebuildQueued = false;
                rebuildAppearancePage(pendingAppearancePage, pendingAppearanceTheme, pendingAppearanceAccent);
            }
        });
    }

    private static void resetAppearance() {
        long now = System.currentTimeMillis();
        if (now - lastAppearanceActionMs < 250L) {
            return;
        }
        lastAppearanceActionMs = now;
        themeMode = 0;
        if (runtimeConfig != null) {
            runtimeConfig.setTheme(Theme.DARK);
            runtimeConfig.setAccentColor(DEFAULT_ACCENT);
        }
        requestAppearanceRebuild(Theme.DARK, DEFAULT_ACCENT, PAGE_THEMES, true);
    }

    private static void applyAppearance(Theme theme, int accent) {
        Theme effectiveTheme = theme == null ? Theme.DARK : theme;
        int normalized = BridgeLabUiTheme.normalizeAccent(accent);
        BridgeLabUiTheme.apply(effectiveTheme, normalized);
        if (activeHud != null) {
            activeHud.applyBridgeLabStyle(effectiveTheme, normalized);
            activeHud.clampBridgeLabAppearance();
        }
        lastAppliedTheme = effectiveTheme;
        lastAppliedAccent = normalized;
        logState("Theme state = " + formatTheme(effectiveTheme));
        logState("Accent state = " + formatColor(normalized));
    }

    private static void rebuildAppearancePage(int pageIndex, Theme targetTheme, int targetAccent) {
        if (refreshingAppearance || activeConfig == null || runtimeConfig == null) {
            return;
        }
        final Theme theme = targetTheme == null ? Theme.DARK : targetTheme;
        final int accent = BridgeLabUiTheme.normalizeAccent(targetAccent);
        final int targetPage = clampShellPageIndex(pageIndex);
        final BridgeLabOneConfig oldConfig = activeConfig;
        setThemeIfChanged(theme);
        setAccentIfChanged(accent);
        themeMode = themeToIndex(theme);
        rememberShellPage(targetPage);
        applyAppearance(theme, accent);
        logUi("Rebuilding UI screen...");
        refreshingAppearance = true;
        final Minecraft minecraft = Minecraft.getMinecraft();
        logUi("Destroying old UI instance");
        minecraft.displayGuiScreen(null);
        minecraft.addScheduledTask(new Runnable() {
            @Override
            public void run() {
                try {
                    unregisterOneConfigMod(oldConfig == null ? null : oldConfig.mod);
                    logUi("Creating new UI instance");
                    BridgeLabOneConfig freshConfig = new BridgeLabOneConfig(runtimeConfig);
                    logUi("Recreated config instance old=" + identity(oldConfig)
                        + " new=" + identity(freshConfig));
                    freshConfig.openGuiAtWithAppearance(targetPage, theme, accent, false);
                } finally {
                    refreshingAppearance = false;
                }
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static void unregisterOneConfigMod(Mod oldMod) {
        if (oldMod == null) {
            return;
        }
        try {
            Class<?> configCore = Class.forName("cc.polyfrost.oneconfig.internal.config.core.ConfigCore");
            java.lang.reflect.Field modsField = configCore.getDeclaredField("mods");
            modsField.setAccessible(true);
            Object value = modsField.get(null);
            if (value instanceof List) {
                ((List<Object>) value).remove(oldMod);
            }
        } catch (Throwable ignored) {
            // Some OneConfig builds hide ConfigCore. A fresh config still works; this only prevents duplicate mod-list entries.
        }
    }

    private static String identity(Object value) {
        return value == null ? "null" : value.getClass().getSimpleName() + "@"
            + Integer.toHexString(System.identityHashCode(value));
    }

    private void rebuildBridgeLabOptionTree(Theme theme, int accent) {
        if (mod == null || mod.defaultPage == null) {
            return;
        }
        logUi("Building component \u2192 OptionTree");
        BridgeLabUiTheme.apply(theme, accent);
        optionNames.clear();
        mod.defaultPage.categories.clear();
        generateOptionList(this, mod.defaultPage, mod, false);
        logUi("Building component \u2192 BridgeLab");
        logUi("Building component \u2192 HUD");
        logUi("Building component \u2192 Presets");
        logUi("Building component \u2192 Appearance");
        configureVisibility();
        configureListeners();
    }

    static void logComponentBuild(String componentName) {
        logUi("Building component \u2192 " + componentName);
    }

    static void logRenderFrame(boolean screenInputHandler, String currentScreenName) {
        if (!DEBUG_MODE) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastRenderLogMs >= 1000L) {
            lastRenderLogMs = now;
            logRender("Rendering frame \u2192 theme=" + currentThemeName()
                + " input=" + (screenInputHandler ? "screen" : "hud")
                + " currentScreen=" + currentScreenName);
        }
    }

    static void logInput(String message) {
        logUi(message);
    }

    private static void logCallback(String optionName) {
        logUi("Callback fired \u2192 " + optionName);
    }

    private static String currentThemeName() {
        Theme theme = lastAppliedTheme == null ? themeFromIndex(themeMode) : lastAppliedTheme;
        return formatTheme(theme);
    }

    private static void logTheme(String message) {
        log("THEME", message);
    }

    private static void logUi(String message) {
        log("UI", message);
    }

    private static void logRender(String message) {
        log("RENDER", message);
    }

    private static void logState(String message) {
        log("STATE", message);
    }

    private static void log(String category, String message) {
        if (DEBUG_MODE) {
            LOGGER.info("[" + category + "] " + message);
        }
    }

    private static String formatTheme(Theme theme) {
        return theme == null ? "UNKNOWN" : theme.name();
    }

    private static String formatColor(int color) {
        return String.format("#%06X", color & 0x00FFFFFF);
    }

    private static void saveHudEditorState(int x, int y) {
        hudXOption = clampInt(x, 0, 800);
        hudYOption = clampInt(y, 0, 450);
        hudScale = clampFloat(hudScale, 0.60F, 1.25F);
        if (activeHud != null) {
            activeHud.setBridgeLabPosition(hudXOption, hudYOption);
            activeHud.setScale(hudScale, false);
            activeHud.clampBridgeLabAppearance();
            hudScale = activeHud.getScale();
        }
        if (runtimeConfig != null) {
            runtimeConfig.setHudX(hudXOption);
            runtimeConfig.setHudY(hudYOption);
            runtimeConfig.setHudScale(hudScale);
            runtimeConfig.save();
        }
        lastHudX = hudXOption;
        lastHudY = hudYOption;
        lastAppliedHudScale = hudScale;
    }

    private static BridgeLabCategoryPage pageForIndex(OptionPage page, int pageIndex) {
        switch (clampShellPageIndex(pageIndex)) {
            case PAGE_HUD:
                return BridgeLabCategoryPage.hud(page);
            case PAGE_PRESETS:
                return BridgeLabCategoryPage.presets(page);
            case PAGE_THEMES:
                return BridgeLabCategoryPage.themes(page);
            case PAGE_BRIDGELAB:
            default:
                return BridgeLabCategoryPage.bridgeLab(page);
        }
    }

    private static int getRememberedShellPage() {
        return runtimeConfig == null ? PAGE_BRIDGELAB : clampShellPageIndex(runtimeConfig.getLastPanelTab());
    }

    private static int clampShellPageIndex(int pageIndex) {
        return Math.max(PAGE_BRIDGELAB, Math.min(PAGE_THEMES, pageIndex));
    }

    private static final class BridgeLabAccentColorGui extends GuiScreen {
        private static final int PANEL_W = 360;
        private static final int PANEL_H = 286;
        private static final int SQUARE = 148;
        private static final int SQUARE_CELL = 4;
        private static final int HUE_W = 18;
        private static final int HUE_H = 148;
        private static final int HUE_CELL = 2;
        private static final int HEX_W = 116;
        private static final int HEX_H = 26;
        private static final int BUTTON_W = 82;
        private static final int BUTTON_H = 28;
        private static final int SQUARE_COLUMNS = (SQUARE + SQUARE_CELL - 1) / SQUARE_CELL;
        private static final int SQUARE_ROWS = (SQUARE + SQUARE_CELL - 1) / SQUARE_CELL;
        private static final int HUE_ROWS = (HUE_H + HUE_CELL - 1) / HUE_CELL;

        private float hue;
        private float saturation;
        private float brightness;
        private float cachedSquareHue = -1.0F;
        private String hexInput;
        private final int[] squareColors = new int[SQUARE_COLUMNS * SQUARE_ROWS];
        private final int[] hueColors = new int[HUE_ROWS];
        private boolean hexFocused;
        private boolean draggingSquare;
        private boolean draggingHue;

        private BridgeLabAccentColorGui(int initialColor) {
            int color = BridgeLabUiTheme.normalizeAccent(initialColor);
            float[] hsb = java.awt.Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
            hue = hsb[0];
            saturation = hsb[1];
            brightness = hsb[2];
            hexInput = toHexInput(color);
            refreshHueColors();
            refreshSquareColors();
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            BridgeLabUiTheme.Palette palette = BridgeLabUiTheme.current();
            drawRect(0, 0, width, height, palette.overlay);
            int panelX = getPanelX();
            int panelY = getPanelY();
            int accent = BridgeLabUiTheme.readableAccent(currentColor());

            Gui.drawRect(panelX - 4, panelY - 4, panelX + PANEL_W + 4, panelY + PANEL_H + 4,
                palette.overlay);
            Gui.drawRect(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, palette.panel);
            Gui.drawRect(panelX, panelY, panelX + PANEL_W, panelY + 2, accent);
            drawBorder(panelX, panelY, PANEL_W, PANEL_H, palette.border);

            fontRendererObj.drawString("Custom Accent Color", panelX + 22, panelY + 18, palette.text);
            fontRendererObj.drawString("Opaque global accent. No alpha or preset mode.", panelX + 22, panelY + 36, palette.mutedText);

            Gui.drawRect(getSquareX() - 8, getSquareY() - 8, getHueX() + HUE_W + 8, getSquareY() + SQUARE + 8, palette.card);
            drawBorder(getSquareX() - 8, getSquareY() - 8, getHueX() + HUE_W - getSquareX() + 16, SQUARE + 16, palette.border);
            drawColorSquare(getSquareX(), getSquareY());
            drawHueSlider(getHueX(), getHueY());
            drawPreview(panelX + 226, panelY + 74, palette.text, palette.mutedText, palette.border);
            drawHexInput(panelX + 226, panelY + 134, palette.text, palette.mutedText, palette.border);
            drawButton(getApplyX(), getButtonY(), "Apply", isApplyHovered(mouseX, mouseY), true);
            drawButton(getCancelX(), getButtonY(), "Cancel", isCancelHovered(mouseX, mouseY), false);

            super.drawScreen(mouseX, mouseY, partialTicks);
        }

        @Override
        protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
            if (mouseButton != 0) {
                super.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
            if (isApplyHovered(mouseX, mouseY)) {
                apply();
                return;
            }
            if (isCancelHovered(mouseX, mouseY)) {
                closeBack();
                return;
            }
            if (isInside(mouseX, mouseY, getSquareX(), getSquareY(), SQUARE, SQUARE)) {
                draggingSquare = true;
                updateFromSquare(mouseX, mouseY);
                return;
            }
            if (isInside(mouseX, mouseY, getHueX(), getHueY(), HUE_W, HUE_H)) {
                draggingHue = true;
                updateFromHue(mouseY);
                return;
            }
            hexFocused = isInside(mouseX, mouseY, getHexX(), getHexY(), HEX_W, HEX_H);
            super.mouseClicked(mouseX, mouseY, mouseButton);
        }

        @Override
        protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
            if (clickedMouseButton == 0 && draggingSquare) {
                updateFromSquare(mouseX, mouseY);
                return;
            }
            if (clickedMouseButton == 0 && draggingHue) {
                updateFromHue(mouseY);
                return;
            }
            super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        }

        @Override
        protected void mouseReleased(int mouseX, int mouseY, int state) {
            draggingSquare = false;
            draggingHue = false;
            super.mouseReleased(mouseX, mouseY, state);
        }

        @Override
        protected void keyTyped(char typedChar, int keyCode) throws IOException {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                closeBack();
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN) {
                apply();
                return;
            }
            if (hexFocused) {
                if (keyCode == Keyboard.KEY_BACK) {
                    if (hexInput.length() > 1) {
                        hexInput = hexInput.substring(0, hexInput.length() - 1);
                        updateFromHexIfValid();
                    }
                    return;
                }
                char upper = Character.toUpperCase(typedChar);
                if (isHexDigit(upper) && hexInput.length() < 7) {
                    hexInput = hexInput + upper;
                    updateFromHexIfValid();
                    return;
                }
            }
            super.keyTyped(typedChar, keyCode);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }

        private void drawColorSquare(int x, int y) {
            refreshSquareColors();
            int index = 0;
            for (int row = 0; row < SQUARE_ROWS; row++) {
                int sy = row * SQUARE_CELL;
                for (int column = 0; column < SQUARE_COLUMNS; column++) {
                    int sx = column * SQUARE_CELL;
                    Gui.drawRect(x + sx, y + sy, x + Math.min(SQUARE, sx + SQUARE_CELL),
                        y + Math.min(SQUARE, sy + SQUARE_CELL), squareColors[index++]);
                }
            }
            drawBorder(x, y, SQUARE, SQUARE, BridgeLabUiTheme.current().border);
            int markerX = x + Math.round(saturation * (SQUARE - 1));
            int markerY = y + Math.round((1.0F - brightness) * (SQUARE - 1));
            Gui.drawRect(markerX - 3, markerY - 3, markerX + 4, markerY + 4, BridgeLabUiTheme.current().text);
            Gui.drawRect(markerX - 2, markerY - 2, markerX + 3, markerY + 3, BridgeLabUiTheme.current().background);
        }

        private void drawHueSlider(int x, int y) {
            for (int row = 0; row < HUE_ROWS; row++) {
                int sy = row * HUE_CELL;
                Gui.drawRect(x, y + sy, x + HUE_W, y + Math.min(HUE_H, sy + HUE_CELL), hueColors[row]);
            }
            drawBorder(x, y, HUE_W, HUE_H, BridgeLabUiTheme.current().border);
            int markerY = y + Math.round(hue * (HUE_H - 1));
            Gui.drawRect(x - 2, markerY - 2, x + HUE_W + 2, markerY + 3, BridgeLabUiTheme.current().text);
            Gui.drawRect(x - 1, markerY - 1, x + HUE_W + 1, markerY + 2, BridgeLabUiTheme.current().background);
        }

        private void drawPreview(int x, int y, int text, int muted, int border) {
            fontRendererObj.drawString("Preview", x, y - 14, muted);
            Gui.drawRect(x, y, x + 72, y + 36, currentColor());
            drawBorder(x, y, 72, 36, border);
            String hex = toHexInput(currentColor());
            fontRendererObj.drawString(hex, x + (72 - fontRendererObj.getStringWidth(hex)) / 2, y + 46, text);
        }

        private void drawHexInput(int x, int y, int text, int muted, int border) {
            BridgeLabUiTheme.Palette palette = BridgeLabUiTheme.current();
            int fill = palette.field;
            Gui.drawRect(x, y, x + HEX_W, y + HEX_H, fill);
            drawBorder(x, y, HEX_W, HEX_H, hexFocused ? currentColor() : border);
            String visible = hexFocused && ((System.currentTimeMillis() / 450L) % 2L == 0L) ? hexInput + "_" : hexInput;
            int drawX = x + (HEX_W - fontRendererObj.getStringWidth(visible)) / 2;
            fontRendererObj.drawString(visible, drawX, y + 9, hexInput.length() == 7 ? text : muted);
        }

        private void drawButton(int x, int y, String label, boolean hovered, boolean primary) {
            BridgeLabUiTheme.Palette palette = BridgeLabUiTheme.current();
            int accent = BridgeLabUiTheme.readableAccent(currentColor());
            int color = primary
                ? (hovered ? BridgeLabUiTheme.lightenOpaque(accent, 0.08F) : accent)
                : (hovered ? palette.fieldHover : palette.field);
            int text = primary ? palette.buttonText : palette.text;
            Gui.drawRect(x, y, x + BUTTON_W, y + BUTTON_H, color);
            drawBorder(x, y, BUTTON_W, BUTTON_H, primary ? BridgeLabUiTheme.darkenOpaque(accent, 0.12F) : palette.border);
            drawCenteredString(fontRendererObj, label, x + BUTTON_W / 2, y + 10, text);
        }

        private void drawBorder(int x, int y, int w, int h, int color) {
            Gui.drawRect(x, y, x + w, y + 1, color);
            Gui.drawRect(x, y + h - 1, x + w, y + h, color);
            Gui.drawRect(x, y, x + 1, y + h, color);
            Gui.drawRect(x + w - 1, y, x + w, y + h, color);
        }

        private void updateFromSquare(int mouseX, int mouseY) {
            saturation = clamp01((mouseX - getSquareX()) / (float) (SQUARE - 1));
            brightness = clamp01(1.0F - (mouseY - getSquareY()) / (float) (SQUARE - 1));
            hexInput = toHexInput(currentColor());
        }

        private void updateFromHue(int mouseY) {
            hue = clamp01((mouseY - getHueY()) / (float) (HUE_H - 1));
            refreshSquareColors();
            hexInput = toHexInput(currentColor());
        }

        private void updateFromHexIfValid() {
            if (hexInput.length() != 7 || hexInput.charAt(0) != '#') {
                return;
            }
            try {
                int color = BridgeLabUiTheme.normalizeAccent((int) Long.parseLong(hexInput.substring(1), 16));
                float[] hsb = java.awt.Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
                hue = hsb[0];
                saturation = hsb[1];
                brightness = hsb[2];
                refreshSquareColors();
            } catch (NumberFormatException ignored) {
            }
        }

        private void apply() {
            updateFromHexIfValid();
            applyAccentColorFromPicker(currentColor());
        }

        private void closeBack() {
            rememberShellPage(PAGE_THEMES);
            if (activeConfig != null) {
                activeConfig.openGuiAt(PAGE_THEMES);
            } else {
                mc.displayGuiScreen(null);
            }
        }

        private int currentColor() {
            return 0xFF000000 | (java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0x00FFFFFF);
        }

        private void refreshHueColors() {
            for (int row = 0; row < HUE_ROWS; row++) {
                float sampleHue = clamp01((row * HUE_CELL) / (float) (HUE_H - 1));
                hueColors[row] = 0xFF000000 | (java.awt.Color.HSBtoRGB(sampleHue, 1.0F, 1.0F) & 0x00FFFFFF);
            }
        }

        private void refreshSquareColors() {
            if (Math.abs(cachedSquareHue - hue) < 0.0001F) {
                return;
            }
            cachedSquareHue = hue;
            int index = 0;
            for (int row = 0; row < SQUARE_ROWS; row++) {
                float sampleB = clamp01(1.0F - (row * SQUARE_CELL) / (float) (SQUARE - 1));
                for (int column = 0; column < SQUARE_COLUMNS; column++) {
                    float sampleS = clamp01((column * SQUARE_CELL) / (float) (SQUARE - 1));
                    squareColors[index++] = 0xFF000000
                        | (java.awt.Color.HSBtoRGB(hue, sampleS, sampleB) & 0x00FFFFFF);
                }
            }
        }

        private boolean isLightMode() {
            return themeFromIndex(themeMode) == Theme.LIGHT;
        }

        private int getPanelX() {
            return (width - PANEL_W) / 2;
        }

        private int getPanelY() {
            return (height - PANEL_H) / 2;
        }

        private int getSquareX() {
            return getPanelX() + 22;
        }

        private int getSquareY() {
            return getPanelY() + 74;
        }

        private int getHueX() {
            return getSquareX() + SQUARE + 14;
        }

        private int getHueY() {
            return getSquareY();
        }

        private int getHexX() {
            return getPanelX() + 226;
        }

        private int getHexY() {
            return getPanelY() + 134;
        }

        private int getApplyX() {
            return getPanelX() + PANEL_W - BUTTON_W * 2 - 28;
        }

        private int getCancelX() {
            return getPanelX() + PANEL_W - BUTTON_W - 20;
        }

        private int getButtonY() {
            return getPanelY() + PANEL_H - BUTTON_H - 20;
        }

        private boolean isApplyHovered(int mouseX, int mouseY) {
            return isInside(mouseX, mouseY, getApplyX(), getButtonY(), BUTTON_W, BUTTON_H);
        }

        private boolean isCancelHovered(int mouseX, int mouseY) {
            return isInside(mouseX, mouseY, getCancelX(), getButtonY(), BUTTON_W, BUTTON_H);
        }

        private boolean isInside(int mouseX, int mouseY, int x, int y, int w, int h) {
            return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        }

        private boolean isHexDigit(char character) {
            return (character >= '0' && character <= '9') || (character >= 'A' && character <= 'F');
        }

        private String toHexInput(int color) {
            String hex = Integer.toHexString(color & 0x00FFFFFF).toUpperCase(Locale.US);
            while (hex.length() < 6) {
                hex = "0" + hex;
            }
            return "#" + hex;
        }

        private float clamp01(float value) {
            return Math.max(0.0F, Math.min(1.0F, value));
        }
    }

    private static final class BridgeLabHudPositionGui extends GuiScreen {
        private static final int DONE_W = 86;
        private static final int DONE_H = 30;
        private boolean dragging;
        private int dragOffsetX;
        private int dragOffsetY;

        @Override
        public void initGui() {
            saveHudEditorState(clampX(hudXOption), clampY(hudYOption));
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawRect(0, 0, width, height, 0xCC000000);
            drawHeader(mouseX, mouseY);
            drawHudPreview(mouseX, mouseY);
            super.drawScreen(mouseX, mouseY, partialTicks);
        }

        @Override
        protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
            if (mouseButton == 0 && isDoneHovered(mouseX, mouseY)) {
                finish();
                return;
            }
            if (mouseButton == 0 && isHudHovered(mouseX, mouseY)) {
                dragging = true;
                dragOffsetX = mouseX - hudXOption;
                dragOffsetY = mouseY - hudYOption;
                return;
            }
            super.mouseClicked(mouseX, mouseY, mouseButton);
        }

        @Override
        protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
            if (dragging && clickedMouseButton == 0) {
                int newX = clampX(mouseX - dragOffsetX);
                int newY = clampY(mouseY - dragOffsetY);
                hudXOption = newX;
                hudYOption = newY;
                if (activeHud != null) {
                    activeHud.setBridgeLabPosition(newX, newY);
                }
                return;
            }
            super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        }

        @Override
        protected void mouseReleased(int mouseX, int mouseY, int state) {
            if (dragging) {
                dragging = false;
                saveHudEditorState(clampX(hudXOption), clampY(hudYOption));
                return;
            }
            super.mouseReleased(mouseX, mouseY, state);
        }

        @Override
        protected void keyTyped(char typedChar, int keyCode) throws IOException {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN) {
                finish();
                return;
            }
            super.keyTyped(typedChar, keyCode);
        }

        @Override
        public void onGuiClosed() {
            saveHudEditorState(clampX(hudXOption), clampY(hudYOption));
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }

        private void finish() {
            saveHudEditorState(clampX(hudXOption), clampY(hudYOption));
            rememberShellPage(PAGE_HUD);
            if (activeConfig != null) {
                activeConfig.openGuiAt(PAGE_HUD);
            } else {
                mc.displayGuiScreen(null);
            }
        }

        private void drawHeader(int mouseX, int mouseY) {
            int panelW = 330;
            Gui.drawRect(18, 18, 18 + panelW, 82, 0xEA151617);
            Gui.drawRect(18, 18, 18 + panelW, 19, 0x7722C55E);
            fontRendererObj.drawString("BridgeLab HUD Editor", 34, 36, 0xFFF8FAFC);
            fontRendererObj.drawString("Drag the HUD. Press Done, Enter, or Esc.", 34, 56, 0xFF94A3B8);

            int doneX = getDoneX();
            int doneY = getDoneY();
            Gui.drawRect(doneX, doneY, doneX + DONE_W, doneY + DONE_H,
                isDoneHovered(mouseX, mouseY) ? 0xFF22C55E : 0xFF1F2933);
            drawCenteredString(fontRendererObj, "Done", doneX + DONE_W / 2, doneY + 10, 0xFFF8FAFC);
        }

        private void drawHudPreview(int mouseX, int mouseY) {
            List<String> lines = new ArrayList<String>();
            fillHudLines(lines, true);
            int rawWidth = getPreviewRawWidth(lines);
            int rawHeight = getPreviewRawHeight(lines);
            boolean hovered = isHudHovered(mouseX, mouseY);

            GlStateManager.pushMatrix();
            GlStateManager.translate(hudXOption, hudYOption, 0.0F);
            GlStateManager.scale(hudScale, hudScale, 1.0F);
            Gui.drawRect(0, 0, rawWidth, rawHeight, 0xEB151617);
            Gui.drawRect(0, 0, rawWidth, 1, hovered || dragging ? 0xFF22C55E : 0x7722C55E);
            Gui.drawRect(0, rawHeight - 1, rawWidth, rawHeight, 0x5522C55E);
            Gui.drawRect(0, 0, 1, rawHeight, 0x5522C55E);
            Gui.drawRect(rawWidth - 1, 0, rawWidth, rawHeight, 0x5522C55E);
            Gui.drawRect(9, 9, 13, 23, 0xFF22C55E);
            fontRendererObj.drawString("BridgeLab", 20, 10, 0xFFF8FAFC);
            for (int i = 1; i < lines.size(); i++) {
                fontRendererObj.drawString(lines.get(i), 10, 25 + (i - 1) * 11, i == 1 ? 0xFFF8FAFC : 0xFF94A3B8);
            }
            GlStateManager.popMatrix();

            String meta = String.format(Locale.US, "Position %d, %d  |  Scale %.2fx", hudXOption, hudYOption, hudScale);
            fontRendererObj.drawString(meta, hudXOption, Math.max(4, hudYOption - 13), 0xFF94A3B8);
        }

        private boolean isHudHovered(int mouseX, int mouseY) {
            int previewWidth = Math.round(getPreviewRawWidth(getPreviewLines()) * hudScale);
            int previewHeight = Math.round(getPreviewRawHeight(getPreviewLines()) * hudScale);
            return mouseX >= hudXOption && mouseX <= hudXOption + previewWidth
                && mouseY >= hudYOption && mouseY <= hudYOption + previewHeight;
        }

        private List<String> getPreviewLines() {
            List<String> lines = new ArrayList<String>();
            fillHudLines(lines, true);
            return lines;
        }

        private int getPreviewRawWidth(List<String> lines) {
            int max = 0;
            for (String line : lines) {
                max = Math.max(max, fontRendererObj.getStringWidth(line));
            }
            return Math.max(190, max + 22);
        }

        private int getPreviewRawHeight(List<String> lines) {
            return 38 + Math.max(0, lines.size() - 1) * 11;
        }

        private int clampX(int x) {
            int previewWidth = Math.round(getPreviewRawWidth(getPreviewLines()) * hudScale);
            return clampInt(x, 6, Math.max(6, Math.min(800, width - previewWidth - 6)));
        }

        private int clampY(int y) {
            int previewHeight = Math.round(getPreviewRawHeight(getPreviewLines()) * hudScale);
            return clampInt(y, 6, Math.max(6, Math.min(450, height - previewHeight - 6)));
        }

        private boolean isDoneHovered(int mouseX, int mouseY) {
            int doneX = getDoneX();
            int doneY = getDoneY();
            return mouseX >= doneX && mouseX <= doneX + DONE_W && mouseY >= doneY && mouseY <= doneY + DONE_H;
        }

        private int getDoneX() {
            return width - DONE_W - 24;
        }

        private int getDoneY() {
            return 24;
        }
    }


    private static void resetBridgeLabUi() {
        hudEnabled = false;
        hudScale = 1.0F;
        hudXOption = 10;
        hudYOption = 10;
        contentScale = 1.0F;
        themeMode = 0;
        blurEnabled = false;
        dragPreviewHintEnabled = true;
        showCps = true;
        showTiming = true;
        showAdvancedHudAppearance = false;
        devOverlayEnabled = false;
        devOverlayScale = 1.0F;
        if (activeHud != null) {
            activeHud.setBridgeLabEnabled(false);
            activeHud.setBridgeLabPosition(hudXOption, hudYOption);
            activeHud.setScale(hudScale, false);
            activeHud.applyBridgeLabStyle(Theme.DARK, BridgeLabUiTheme.ACCENT_GREEN);
            activeHud.clampBridgeLabAppearance();
        }
        lastAppliedTheme = Theme.DARK;
        lastAppliedAccent = BridgeLabUiTheme.ACCENT_GREEN;
        if (runtimeConfig != null) {
            runtimeConfig.setAccentColor(BridgeLabUiTheme.ACCENT_GREEN);
        }
        syncToRuntime();
        showStatus("BridgeLab UI reset.");
    }

    private static void toggleSessionRecording() {
        syncToRuntime();
        if (recorder == null) {
            showStatus("Session recorder is not ready yet.");
            return;
        }
        if (recorder.isRecording()) {
            BridgeLabSessionRecorder.SavedSession saved = recorder.stopSession(runtimeConfig);
            showStatus(saved == null
                ? "Stopped recording with no saved placements."
                : "Saved " + saved.displayName + ". Use Review Latest Session for a quick summary.");
        } else {
            recorder.startSession("BridgeLab Practice", "");
            if (devRecorder != null) {
                devRecorder.setSessionContextName(recorder.getDisplaySessionName());
            }
            showStatus("Recording started.");
        }
    }

    private static void saveCurrentSession() {
        syncToRuntime();
        if (recorder == null) {
            showStatus("Session recorder is not ready yet.");
            return;
        }
        BridgeLabSessionRecorder.SavedSession saved = recorder.saveCurrentSession(runtimeConfig);
        showStatus(saved == null ? "No confirmed placements to save yet." : "Saved " + saved.displayName + ".");
    }

    private static void showLatestSessionSummary() {
        if (recorder == null) {
            showStatus("Session recorder is not ready yet.");
            return;
        }
        String latestId = recorder.getLastSavedSessionId();
        BridgeLabSessionRecorder.SavedSession session = recorder.findSavedSession(latestId);
        if (session == null && !recorder.getSavedSessions().isEmpty()) {
            session = recorder.getSavedSession(0);
        }
        if (session == null) {
            showStatus("No saved sessions yet.");
            return;
        }
        BridgeLabSessionRecorder.ReviewStats stats = recorder.getReviewStats(session);
        String summary = stats == null || !stats.hasData()
            ? "No review stats yet."
            : stats.summaryTag + " | " + session.placementCount + " placements.";
        showStatus(session.displayName + ": " + summary);
    }

    private static void clearCurrentSession() {
        if (recorder == null) {
            showStatus("Session recorder is not ready yet.");
            return;
        }
        recorder.clearSession();
        showStatus("Current session cleared. Saved sessions are unchanged.");
    }

    private static void resetDevLogs() {
        if (devRecorder == null) {
            showStatus("Dev recorder is not ready yet.");
            return;
        }
        showStatus(devRecorder.resetStoredLogs() ? "Dev logs reset." : "No dev logs to reset.");
    }

    private static void applyGuidedProfile(BridgeLabConfig.GuidedPreset preset) {
        if (runtimeConfig == null || preset == null) {
            showStatus("BridgeLab runtime is not ready yet.");
            return;
        }
        runtimeConfig.applyGuidedPreset(preset);
        seedFromRuntime(runtimeConfig);
        syncToRuntime();
        if (engine != null) {
            engine.resetGuidedDrillState(true);
        }
        showStatus("Applied " + preset.getDisplayName() + ".");
    }

    private static BridgeLabConfig.GuidedPreset resolveStraightJumpPreset() {
        switch (blocksBeforeJump) {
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

    private static void showStatus(String message) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.ingameGUI != null) {
            minecraft.ingameGUI.setRecordPlaying(message, false);
        }
        if (minecraft.thePlayer != null) {
            minecraft.thePlayer.addChatMessage(new ChatComponentText("[BridgeLab] " + message));
        }
    }

    private static void applyOneConfigRuntimePreferences() {
        try {
            Class<?> preferencesClass = Class.forName("cc.polyfrost.oneconfig.internal.config.Preferences");
            Object preferences = null;
            try {
                Method getInstance = preferencesClass.getMethod("getInstance");
                preferences = getInstance.invoke(null);
            } catch (Throwable ignored) {
            }
            setStaticBoolean(preferencesClass, "enableBlur", blurEnabled);
            setStaticBoolean(preferencesClass, "enableCustomScale", true);
            setStaticFloat(preferencesClass, "customScale", computeResponsiveShellScale());
            setStaticInt(preferencesClass, "openingBehavior", 2);
            setStaticBoolean(preferencesClass, "showPageAnimationOnOpen", false);
            setStaticBoolean(preferencesClass, "guiOpenAnimation", false);
            setStaticBoolean(preferencesClass, "guiClosingAnimation", false);
            setStaticFloat(preferencesClass, "animationTime", 0.12F);
            setStaticBoolean(preferencesClass, "showPageAnimations", false);
            setStaticFloat(preferencesClass, "pageAnimationDuration", 0.10F);
            setStaticBoolean(preferencesClass, "toggleSwitchBounce", false);
            clearOneConfigKeyBind(preferencesClass, preferences);
            if (preferences != null) {
                try {
                    Method save = preferences.getClass().getMethod("save");
                    save.invoke(preferences);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
            // Internal OneConfig preference classes are supplied by the runtime jar, not the compile-only API jar.
        }
    }

    private static float computeResponsiveShellScale() {
        int windowWidth = Math.max(1, UResolution.getWindowWidth());
        int windowHeight = Math.max(1, UResolution.getWindowHeight());
        float targetWidth = clampFloat(windowWidth * 0.88F, 900.0F, 1180.0F);
        float targetHeight = clampFloat(windowHeight * 0.88F, 600.0F, 760.0F);
        return clampFloat(Math.min(targetWidth / 1280.0F, targetHeight / 800.0F), 0.65F, 0.95F);
    }

    private static float clampFloat(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void clearOneConfigKeyBind(Class<?> preferencesClass, Object preferences) {
        Object keyBind = getFieldValue(preferencesClass, preferences, "oneConfigKeyBind");
        if (keyBind == null) {
            return;
        }
        try {
            Method clearKeys = keyBind.getClass().getMethod("clearKeys");
            clearKeys.invoke(keyBind);
        } catch (Throwable ignored) {
        }
    }

    private static void ensureOneConfigLwjglBootstrap() {
        try {
            Class<?> lwjglManagerClass = Class.forName("cc.polyfrost.oneconfig.renderer.LwjglManager");
            Object lwjglManager = lwjglManagerClass.getField("INSTANCE").get(null);
            if (lwjglManager == null) {
                return;
            }

            ClassLoader loader = lwjglManager.getClass().getClassLoader();
            if (loader == null) {
                return;
            }

            Method definePackage = ClassLoader.class.getDeclaredMethod("definePackage",
                String.class, String.class, String.class, String.class,
                String.class, String.class, String.class, java.net.URL.class);
            definePackage.setAccessible(true);

            definePackageIfMissing(loader, definePackage, "org.lwjgl");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.system");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.nanovg");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.actually3");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.stb");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.util.tinyfd");

            Class.forName("org.lwjgl.Version", true, loader);
        } catch (Throwable ignored) {
            // The runtime jar owns the LWJGL3 bootstrap path. If this reflection bridge fails,
            // OneConfig will continue to use its normal startup path.
        }
    }

    private static void definePackageIfMissing(ClassLoader loader, Method definePackage, String packageName)
        throws IllegalAccessException, InvocationTargetException {
        try {
            definePackage.invoke(loader, packageName, null, null, null, null, null, null, null);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (!(cause instanceof IllegalArgumentException)) {
                throw ex;
            }
        }
    }

    private static void setStaticBoolean(Class<?> owner, String fieldName, boolean value) {
        try {
            java.lang.reflect.Field field = owner.getField(fieldName);
            field.setBoolean(null, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setStaticFloat(Class<?> owner, String fieldName, float value) {
        try {
            java.lang.reflect.Field field = owner.getField(fieldName);
            field.setFloat(null, value);
        } catch (Throwable ignored) {
        }
    }

    private static void setStaticInt(Class<?> owner, String fieldName, int value) {
        try {
            java.lang.reflect.Field field = owner.getField(fieldName);
            field.setInt(null, value);
        } catch (Throwable ignored) {
        }
    }

    private static Object getFieldValue(Class<?> owner, Object instance, String fieldName) {
        try {
            java.lang.reflect.Field field = owner.getField(fieldName);
            return field.get(null);
        } catch (Throwable ignored) {
        }
        if (instance == null) {
            return null;
        }
        try {
            java.lang.reflect.Field field = owner.getField(fieldName);
            return field.get(instance);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static BridgeLabConfig.CoachingMode toCoachingMode(int index) {
        if (index == 1) {
            return BridgeLabConfig.CoachingMode.AUTO_DETECT;
        }
        if (index == 2) {
            return BridgeLabConfig.CoachingMode.GUIDED;
        }
        return BridgeLabConfig.CoachingMode.OFF;
    }

    private static int toCoachingModeIndex(BridgeLabConfig.CoachingMode mode) {
        if (mode == BridgeLabConfig.CoachingMode.AUTO_DETECT) {
            return 1;
        }
        if (mode == BridgeLabConfig.CoachingMode.GUIDED) {
            return 2;
        }
        return 0;
    }

    private static void setCoachingModeIfChanged(BridgeLabConfig.CoachingMode mode) {
        if (runtimeConfig.getCoachingMode() != mode) {
            runtimeConfig.setCoachingMode(mode);
        }
        coachingMode = toCoachingModeIndex(runtimeConfig.getCoachingMode());
    }

    private static void setVariantIfChanged(BridgeLabConfig.GuidedSpeedVariantGroup variant) {
        if (runtimeConfig.getGuidedSpeedVariantGroup() != variant) {
            runtimeConfig.setGuidedSpeedVariantGroup(variant);
        }
        speedVariant = runtimeConfig.getGuidedSpeedVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL ? 1 : 0;
    }

    private static void setMutationIfChanged(BridgeLabConfig.GuidedSpeedMutation mutation) {
        if (runtimeConfig.getGuidedSpeedMutation() != mutation) {
            runtimeConfig.setGuidedSpeedMutation(mutation);
        }
        speedMutation = runtimeConfig.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP ? 1 : 0;
    }

    private static void setBlocksBeforeJumpIfChanged(int blocks) {
        if (runtimeConfig.getGuidedBlocksBeforeJump() != blocks) {
            runtimeConfig.setGuidedBlocksBeforeJump(blocks);
        }
        blocksBeforeJump = runtimeConfig.getGuidedBlocksBeforeJump();
    }

    private static void setDiagonalFaceIfChanged(BridgeLabConfig.GuidedDiagonalFace face) {
        if (runtimeConfig.getGuidedDiagonalFace() != face) {
            runtimeConfig.setGuidedDiagonalFace(face);
        }
        diagonalFace = runtimeConfig.getGuidedDiagonalFace() == BridgeLabConfig.GuidedDiagonalFace.FACE_B ? 1 : 0;
    }

    private static void setTargetIntervalIfChanged(int interval) {
        if (runtimeConfig.getTargetIntervalMs() != interval) {
            runtimeConfig.setTargetIntervalMs(interval);
        }
        targetIntervalMs = (int) runtimeConfig.getTargetIntervalMs();
    }

    private static void setToleranceIfChanged(double tolerance) {
        if (Double.compare(runtimeConfig.getTolerancePercent(), tolerance) != 0) {
            runtimeConfig.setTolerancePercent(tolerance);
        }
        tolerancePercent = (int) Math.round(runtimeConfig.getTolerancePercent() * 100.0D);
    }

    private static void setThemeIfChanged(Theme theme) {
        if (runtimeConfig.getTheme() != theme) {
            runtimeConfig.setTheme(theme);
        }
    }

    private static void setAccentIfChanged(int accent) {
        int normalized = BridgeLabUiTheme.normalizeAccent(accent);
        if (runtimeConfig.getAccentColor() != normalized) {
            runtimeConfig.setAccentColor(normalized);
        }
    }

    private static Theme themeFromIndex(int index) {
        return index == 1 ? Theme.LIGHT : Theme.DARK;
    }

    private static int themeToIndex(Theme theme) {
        return theme == Theme.LIGHT ? 1 : 0;
    }

    private static int effectiveAccentColor() {
        return runtimeConfig == null ? BridgeLabUiTheme.ACCENT_GREEN : runtimeConfig.getAccentColor();
    }

    private static void syncHudPositionToRuntime() {
        hudXOption = clampInt(hudXOption, 0, 800);
        hudYOption = clampInt(hudYOption, 0, 450);
        if (activeHud != null) {
            activeHud.setBridgeLabPosition(hudXOption, hudYOption);
        }
        if (runtimeConfig.getHudX() != hudXOption || runtimeConfig.getHudY() != hudYOption) {
            runtimeConfig.setHudX(hudXOption);
            runtimeConfig.setHudY(hudYOption);
            runtimeConfig.save();
        }
        lastHudX = hudXOption;
        lastHudY = hudYOption;
    }

    private static void setDevLabelIfChanged(GroundTruthLabel label) {
        if (runtimeConfig.getDevCurrentLabel() != label) {
            runtimeConfig.setDevCurrentLabel(label);
        }
        if (devRecorder != null) {
            devRecorder.setCurrentLabel(runtimeConfig.getDevCurrentLabel());
        }
        devCurrentLabel = runtimeConfig.getDevCurrentLabel() == GroundTruthLabel.ONE_STACK ? 1 : 0;
    }

    private static void setReviewSegmentSecondsIfChanged(int seconds) {
        if (runtimeConfig.getReviewSegmentSeconds() != seconds) {
            runtimeConfig.setReviewSegmentSeconds(seconds);
        }
        reviewSegmentSeconds = runtimeConfig.getReviewSegmentSeconds();
    }

    private static void setBooleanIfChanged(RuntimeBoolean field, boolean value) {
        switch (field) {
            case HUD_ENABLED:
                if (runtimeConfig.isHudEnabled() != value) {
                    runtimeConfig.setHudEnabled(value);
                }
                hudEnabled = runtimeConfig.isHudEnabled();
                break;
            case SHOW_CPS:
                if (runtimeConfig.showCps() != value) {
                    runtimeConfig.setShowCps(value);
                }
                break;
            case SHOW_TIMING:
                if (runtimeConfig.showTiming() != value) {
                    runtimeConfig.setShowTiming(value);
                }
                break;
            case CUE_SOUND:
                if (runtimeConfig.isCueSoundEnabled() != value) {
                    runtimeConfig.setCueSoundEnabled(value);
                }
                break;
            case SERVER_SAFE:
                if (runtimeConfig.isMultiplayerSafeMode() != value) {
                    runtimeConfig.setMultiplayerSafeMode(value);
                }
                break;
            case BLUR:
                if (runtimeConfig.isBlurEnabled() != value) {
                    runtimeConfig.setBlurEnabled(value);
                }
                break;
            case DRAG_PREVIEW_HINT:
                if (runtimeConfig.isDragPreviewHintEnabled() != value) {
                    runtimeConfig.setDragPreviewHintEnabled(value);
                }
                break;
            case DEVELOPER_MODE:
                if (runtimeConfig.isDeveloperModeEnabled() != value) {
                    runtimeConfig.setDeveloperModeEnabled(value);
                }
                developerModeEnabled = runtimeConfig.isDeveloperModeEnabled();
                break;
            case DEBUG_LOGGING:
                if (runtimeConfig.isDebugLoggingEnabled() != value) {
                    runtimeConfig.setDebugLoggingEnabled(value);
                }
                debugLoggingEnabled = runtimeConfig.isDebugLoggingEnabled();
                break;
            case DEV_OVERLAY:
                if (runtimeConfig.isDevOverlayEnabled() != value) {
                    runtimeConfig.setDevOverlayEnabled(value);
                }
                devOverlayEnabled = runtimeConfig.isDevOverlayEnabled();
                break;
            case DEV_VERBOSE_TICK:
                if (runtimeConfig.isDevVerboseTickLogging() != value) {
                    runtimeConfig.setDevVerboseTickLogging(value);
                }
                devVerboseTickLogging = runtimeConfig.isDevVerboseTickLogging();
                break;
            case DEV_USE_GZIP:
                if (runtimeConfig.isDevUseGzip() != value) {
                    runtimeConfig.setDevUseGzip(value);
                }
                devUseGzip = runtimeConfig.isDevUseGzip();
                break;
            default:
                break;
        }
    }

    private static void setFloatIfChanged(RuntimeFloat field, float value) {
        switch (field) {
            case HUD_SCALE:
                value = clampFloat(value, 0.60F, 1.25F);
                if (Float.compare(runtimeConfig.getHudScale(), value) != 0) {
                    runtimeConfig.setHudScale(value);
                    runtimeConfig.save();
                }
                hudScale = runtimeConfig.getHudScale();
                break;
            case CONTENT_SCALE:
                value = clampFloat(value, 0.80F, 1.20F);
                if (Float.compare(runtimeConfig.getContentScale(), value) != 0) {
                    runtimeConfig.setContentScale(value);
                    runtimeConfig.save();
                }
                contentScale = runtimeConfig.getContentScale();
                break;
            case DEV_OVERLAY_SCALE:
                value = clampFloat(value, 0.75F, 1.25F);
                if (Float.compare(runtimeConfig.getDevOverlayScale(), value) != 0) {
                    runtimeConfig.setDevOverlayScale(value);
                    runtimeConfig.save();
                }
                devOverlayScale = runtimeConfig.getDevOverlayScale();
                break;
            default:
                break;
        }
    }

    private enum PracticeAction {
        MARK_START,
        RETURN_TO_START,
        RESET_DRILL,
        SETUP_WORLD,
        GIVE_BLOCKS
    }

    private enum RuntimeBoolean {
        HUD_ENABLED,
        SHOW_CPS,
        SHOW_TIMING,
        CUE_SOUND,
        SERVER_SAFE,
        BLUR,
        DRAG_PREVIEW_HINT,
        DEVELOPER_MODE,
        DEBUG_LOGGING,
        DEV_OVERLAY,
        DEV_VERBOSE_TICK,
        DEV_USE_GZIP
    }

    private enum RuntimeFloat {
        HUD_SCALE,
        CONTENT_SCALE,
        DEV_OVERLAY_SCALE
    }
}
