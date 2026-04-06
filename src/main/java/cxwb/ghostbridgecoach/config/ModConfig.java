package cxwb.ghostbridgecoach.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

import cxwb.ghostbridgecoach.client.ui.Theme;
import cxwb.ghostbridgecoach.client.ui.UiTheme;
import cxwb.ghostbridgecoach.features.GroundTruthLabel;

/**
 * Configuration manager for Ghost Bridge Coach.
 */
public class ModConfig {

    private static final int PANEL_TAB_COUNT = 5;

    public enum CoachingMode {
        OFF("off", "Off"),
        AUTO_DETECT("auto_detect", "Auto Detect"),
        GUIDED("guided", "Guided");

        private final String id;
        private final String displayName;

        CoachingMode(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static CoachingMode fromString(String value, CoachingMode fallback) {
            if (value != null) {
                for (CoachingMode mode : values()) {
                    if (mode.id.equalsIgnoreCase(value) || mode.name().equalsIgnoreCase(value)) {
                        return mode;
                    }
                }
            }
            return fallback == null ? OFF : fallback;
        }
    }

    public enum GuidedTrainingFamily {
        SPEED("speed", "Speed Bridge");

        private final String id;
        private final String displayName;

        GuidedTrainingFamily(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static GuidedTrainingFamily fromString(String value, GuidedTrainingFamily fallback) {
            if (value != null) {
                for (GuidedTrainingFamily family : values()) {
                    if (family.id.equalsIgnoreCase(value) || family.name().equalsIgnoreCase(value)) {
                        return family;
                    }
                }
            }
            return fallback == null ? SPEED : fallback;
        }
    }

    public enum GuidedSpeedVariantGroup {
        STRAIGHT("straight", "Straight"),
        DIAGONAL("diagonal", "Diagonal");

        private final String id;
        private final String displayName;

        GuidedSpeedVariantGroup(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static GuidedSpeedVariantGroup fromString(String value, GuidedSpeedVariantGroup fallback) {
            if (value != null) {
                for (GuidedSpeedVariantGroup variantGroup : values()) {
                    if (variantGroup.id.equalsIgnoreCase(value) || variantGroup.name().equalsIgnoreCase(value)) {
                        return variantGroup;
                    }
                }
            }
            return fallback == null ? STRAIGHT : fallback;
        }
    }

    public enum GuidedSpeedMutation {
        NORMAL("normal", "Normal"),
        JUMP("jump", "Jump");

        private final String id;
        private final String displayName;

        GuidedSpeedMutation(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static GuidedSpeedMutation fromString(String value, GuidedSpeedMutation fallback) {
            if (value != null) {
                for (GuidedSpeedMutation mutation : values()) {
                    if (mutation.id.equalsIgnoreCase(value) || mutation.name().equalsIgnoreCase(value)) {
                        return mutation;
                    }
                }
            }
            return fallback == null ? NORMAL : fallback;
        }
    }

    private final File configDirectory;
    private final File configFile;
    private final File worldStartDirectory;

    private boolean hudEnabled = false;
    private int hudX = 10;
    private int hudY = 10;
    private float hudScale = 1.0f;
    private boolean showCps = true;
    private boolean showTiming = true;

    private int panelX = 0;
    private int panelY = 0;
    private int panelWidth = UiTheme.DEFAULT_PANEL_WIDTH;
    private int panelHeight = UiTheme.DEFAULT_PANEL_HEIGHT;
    private float contentScale = 1.0f;

    private CoachingMode coachingMode = CoachingMode.OFF;
    private GuidedTrainingFamily guidedTrainingFamily = GuidedTrainingFamily.SPEED;
    private GuidedSpeedVariantGroup guidedSpeedVariantGroup = GuidedSpeedVariantGroup.STRAIGHT;
    private GuidedSpeedMutation guidedSpeedMutation = GuidedSpeedMutation.NORMAL;
    private int guidedBlocksBeforeJump = 2;
    private boolean cueSoundEnabled = true;
    private long targetIntervalMs = 250L;
    private double tolerancePercent = 0.20D;
    private boolean firstRunHint = true;
    private boolean debugLoggingEnabled = true;
    private Theme theme = Theme.GLASS;
    private boolean blurEnabled = false;
    private boolean dragPreviewHintEnabled = true;
    private boolean developerModeEnabled = false;
    private boolean devRecordingEnabled = false;
    private boolean devOverlayEnabled = false;
    private boolean devVerboseTickLogging = true;
    private GroundTruthLabel devCurrentLabel = GroundTruthLabel.SPEED_BRIDGE;
    private boolean devUseGzip = false;
    private int lastPanelTab = 0;
    private final int[] tabScrollOffsets = new int[PANEL_TAB_COUNT];
    private int reviewSegmentSeconds = 3;
    private String activeWorldKey = "";
    private boolean markedStartSet = false;
    private double markedStartX = 0.0D;
    private double markedStartY = 0.0D;
    private double markedStartZ = 0.0D;
    private float markedStartYaw = 0.0F;
    private float markedStartPitch = 0.0F;

    public ModConfig(File rootConfigDir) {
        this.configDirectory = new File(rootConfigDir, "ghostbridgecoach");
        this.configFile = new File(configDirectory, "settings.properties");
        this.worldStartDirectory = new File(configDirectory, "worldstarts");
        applyDefaults();
        load();
    }

    private void applyDefaults() {
        hudEnabled = false;
        hudX = 10;
        hudY = 10;
        hudScale = 1.0f;
        showCps = true;
        showTiming = true;
        panelX = 0;
        panelY = 0;
        panelWidth = UiTheme.DEFAULT_PANEL_WIDTH;
        panelHeight = UiTheme.DEFAULT_PANEL_HEIGHT;
        contentScale = 1.0f;
        coachingMode = CoachingMode.OFF;
        guidedTrainingFamily = GuidedTrainingFamily.SPEED;
        guidedSpeedVariantGroup = GuidedSpeedVariantGroup.STRAIGHT;
        guidedSpeedMutation = GuidedSpeedMutation.NORMAL;
        guidedBlocksBeforeJump = 2;
        cueSoundEnabled = true;
        targetIntervalMs = 250L;
        tolerancePercent = 0.20D;
        firstRunHint = true;
        debugLoggingEnabled = true;
        theme = Theme.GLASS;
        blurEnabled = false;
        dragPreviewHintEnabled = true;
        developerModeEnabled = false;
        devRecordingEnabled = false;
        devOverlayEnabled = false;
        devVerboseTickLogging = true;
        devCurrentLabel = GroundTruthLabel.SPEED_BRIDGE;
        devUseGzip = false;
        lastPanelTab = 0;
        for (int index = 0; index < tabScrollOffsets.length; index++) {
            tabScrollOffsets[index] = 0;
        }
        reviewSegmentSeconds = 3;
        activeWorldKey = "";
        markedStartSet = false;
        markedStartX = 0.0D;
        markedStartY = 0.0D;
        markedStartZ = 0.0D;
        markedStartYaw = 0.0F;
        markedStartPitch = 0.0F;
    }

    private void load() {
        if (!configFile.isFile()) {
            save();
            return;
        }

        Properties properties = new Properties();
        FileInputStream input = null;

        try {
            input = new FileInputStream(configFile);
            properties.load(input);
        } catch (IOException ignored) {
            return;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException ignored) {
                }
            }
        }

        boolean persistedHudEnabled = getBoolean(properties, "hudEnabled", false);
        boolean persistedDevRecordingEnabled = getBoolean(properties, "devRecordingEnabled", false);
        boolean persistedDevOverlayEnabled = getBoolean(properties, "devOverlayEnabled", false);
        boolean hasLegacyGlobalStartKeys = properties.containsKey("markedStartSet")
            || properties.containsKey("markedStartX")
            || properties.containsKey("markedStartY")
            || properties.containsKey("markedStartZ")
            || properties.containsKey("markedStartYaw")
            || properties.containsKey("markedStartPitch");

        hudEnabled = persistedHudEnabled;
        hudX = getInt(properties, "hudX", 10);
        hudY = getInt(properties, "hudY", 10);
        hudScale = clampScale(getFloat(properties, "hudScale", 1.0f));
        showCps = getBoolean(properties, "showCps", true);
        showTiming = getBoolean(properties, "showTiming", true);
        panelX = getInt(properties, "panelX", 0);
        panelY = getInt(properties, "panelY", 0);
        panelWidth = clampPanelWidth(getInt(properties, "panelWidth", UiTheme.DEFAULT_PANEL_WIDTH));
        panelHeight = clampPanelHeight(getInt(properties, "panelHeight", UiTheme.DEFAULT_PANEL_HEIGHT));
        contentScale = clampUiScale(getFloat(properties, "contentScale", getFloat(properties, "uiScale", 1.0f)));
        boolean legacyGuidedMode = getBoolean(properties, "guidedModeEnabled", false);
        coachingMode = CoachingMode.fromString(properties.getProperty("coachingMode"),
            legacyGuidedMode ? CoachingMode.GUIDED : CoachingMode.OFF);
        guidedTrainingFamily = GuidedTrainingFamily.fromString(properties.getProperty("guidedTrainingFamily"),
            GuidedTrainingFamily.SPEED);
        guidedSpeedVariantGroup = GuidedSpeedVariantGroup.fromString(properties.getProperty("guidedSpeedVariantGroup"),
            GuidedSpeedVariantGroup.STRAIGHT);
        guidedSpeedMutation = GuidedSpeedMutation.fromString(properties.getProperty("guidedSpeedMutation"),
            GuidedSpeedMutation.NORMAL);
        guidedBlocksBeforeJump = clampGuidedBlocksBeforeJump(getInt(properties, "guidedBlocksBeforeJump", 2));
        cueSoundEnabled = getBoolean(properties, "cueSoundEnabled", true);
        targetIntervalMs = clampTarget(getLong(properties, "targetIntervalMs", 250L));
        tolerancePercent = clampTolerance(getDouble(properties, "tolerancePercent", 0.20D));
        firstRunHint = getBoolean(properties, "firstRunHint", true);
        debugLoggingEnabled = getBoolean(properties, "debugLoggingEnabled", true);
        theme = Theme.fromString(properties.getProperty("theme"), Theme.GLASS);
        blurEnabled = getBoolean(properties, "blurEnabled", false);
        dragPreviewHintEnabled = getBoolean(properties, "dragPreviewHintEnabled", true);
        developerModeEnabled = getBoolean(properties, "developerModeEnabled", false);
        devRecordingEnabled = persistedDevRecordingEnabled;
        devOverlayEnabled = persistedDevOverlayEnabled;
        devVerboseTickLogging = getBoolean(properties, "devVerboseTickLogging", true);
        devCurrentLabel = GroundTruthLabel.fromString(properties.getProperty("devCurrentLabel"), GroundTruthLabel.SPEED_BRIDGE);
        devUseGzip = getBoolean(properties, "devUseGzip", false);
        lastPanelTab = clampPanelTab(getInt(properties, "lastPanelTab", 0));
        for (int index = 0; index < tabScrollOffsets.length; index++) {
            tabScrollOffsets[index] = Math.max(0, getInt(properties, "tabScroll." + index, 0));
        }
        reviewSegmentSeconds = clampReviewSegmentSeconds(getInt(properties, "reviewSegmentSeconds", 3));
        clearActiveWorldStartPoint();
        if (persistedHudEnabled || persistedDevOverlayEnabled || persistedDevRecordingEnabled || hasLegacyGlobalStartKeys) {
            hideRuntimeOverlays();
            save();
        } else {
            hideRuntimeOverlays();
        }
    }

    public void save() {
        if (!configDirectory.isDirectory() && !configDirectory.mkdirs()) {
            return;
        }

        Properties properties = new Properties();
        properties.setProperty("hudEnabled", Boolean.toString(hudEnabled));
        properties.setProperty("hudX", Integer.toString(hudX));
        properties.setProperty("hudY", Integer.toString(hudY));
        properties.setProperty("hudScale", Float.toString(hudScale));
        properties.setProperty("showCps", Boolean.toString(showCps));
        properties.setProperty("showTiming", Boolean.toString(showTiming));
        properties.setProperty("panelX", Integer.toString(panelX));
        properties.setProperty("panelY", Integer.toString(panelY));
        properties.setProperty("panelWidth", Integer.toString(panelWidth));
        properties.setProperty("panelHeight", Integer.toString(panelHeight));
        properties.setProperty("contentScale", Float.toString(contentScale));
        properties.setProperty("uiScale", Float.toString(contentScale));
        properties.setProperty("coachingMode", coachingMode.getId());
        properties.setProperty("guidedModeEnabled", Boolean.toString(coachingMode == CoachingMode.GUIDED));
        properties.setProperty("guidedTrainingFamily", guidedTrainingFamily.getId());
        properties.setProperty("guidedSpeedVariantGroup", guidedSpeedVariantGroup.getId());
        properties.setProperty("guidedSpeedMutation", guidedSpeedMutation.getId());
        properties.setProperty("guidedBlocksBeforeJump", Integer.toString(guidedBlocksBeforeJump));
        properties.setProperty("cueSoundEnabled", Boolean.toString(cueSoundEnabled));
        properties.setProperty("targetIntervalMs", Long.toString(targetIntervalMs));
        properties.setProperty("tolerancePercent", Double.toString(tolerancePercent));
        properties.setProperty("firstRunHint", Boolean.toString(firstRunHint));
        properties.setProperty("debugLoggingEnabled", Boolean.toString(debugLoggingEnabled));
        properties.setProperty("theme", theme.name());
        properties.setProperty("blurEnabled", Boolean.toString(blurEnabled));
        properties.setProperty("dragPreviewHintEnabled", Boolean.toString(dragPreviewHintEnabled));
        properties.setProperty("developerModeEnabled", Boolean.toString(developerModeEnabled));
        properties.setProperty("devRecordingEnabled", Boolean.toString(devRecordingEnabled));
        properties.setProperty("devOverlayEnabled", Boolean.toString(devOverlayEnabled));
        properties.setProperty("devVerboseTickLogging", Boolean.toString(devVerboseTickLogging));
        properties.setProperty("devCurrentLabel", devCurrentLabel.name());
        properties.setProperty("devUseGzip", Boolean.toString(devUseGzip));
        properties.setProperty("lastPanelTab", Integer.toString(lastPanelTab));
        for (int index = 0; index < tabScrollOffsets.length; index++) {
            properties.setProperty("tabScroll." + index, Integer.toString(Math.max(0, tabScrollOffsets[index])));
        }
        properties.setProperty("reviewSegmentSeconds", Integer.toString(reviewSegmentSeconds));

        FileOutputStream output = null;
        try {
            output = new FileOutputStream(configFile);
            properties.store(output, "Ghost Bridge Coach settings");
        } catch (IOException ignored) {
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public CoachingMode getCoachingMode() {
        return coachingMode;
    }

    public void setCoachingMode(CoachingMode coachingMode) {
        this.coachingMode = coachingMode == null ? CoachingMode.OFF : coachingMode;
        save();
    }

    public GuidedTrainingFamily getGuidedTrainingFamily() {
        return guidedTrainingFamily;
    }

    public void setGuidedTrainingFamily(GuidedTrainingFamily guidedTrainingFamily) {
        this.guidedTrainingFamily = guidedTrainingFamily == null ? GuidedTrainingFamily.SPEED : guidedTrainingFamily;
        save();
    }

    public GuidedSpeedVariantGroup getGuidedSpeedVariantGroup() {
        return guidedSpeedVariantGroup;
    }

    public void setGuidedSpeedVariantGroup(GuidedSpeedVariantGroup guidedSpeedVariantGroup) {
        this.guidedSpeedVariantGroup = guidedSpeedVariantGroup == null
            ? GuidedSpeedVariantGroup.STRAIGHT : guidedSpeedVariantGroup;
        save();
    }

    public GuidedSpeedMutation getGuidedSpeedMutation() {
        return guidedSpeedMutation;
    }

    public void setGuidedSpeedMutation(GuidedSpeedMutation guidedSpeedMutation) {
        this.guidedSpeedMutation = guidedSpeedMutation == null ? GuidedSpeedMutation.NORMAL : guidedSpeedMutation;
        save();
    }

    public int getGuidedBlocksBeforeJump() {
        return guidedBlocksBeforeJump;
    }

    public void setGuidedBlocksBeforeJump(int guidedBlocksBeforeJump) {
        this.guidedBlocksBeforeJump = clampGuidedBlocksBeforeJump(guidedBlocksBeforeJump);
        save();
    }

    public String getGuidedTrainingDisplayName() {
        String displayName = guidedTrainingFamily.getDisplayName()
            + " "
            + guidedSpeedVariantGroup.getDisplayName()
            + " "
            + guidedSpeedMutation.getDisplayName();
        if (guidedSpeedMutation == GuidedSpeedMutation.JUMP) {
            displayName += " (" + guidedBlocksBeforeJump + " before jump)";
        }
        return displayName;
    }

    public File getConfigDirectory() {
        return configDirectory;
    }

    public boolean isHudEnabled() {
        return hudEnabled;
    }

    public void toggleHud() {
        hudEnabled = !hudEnabled;
        save();
    }

    public void setHudEnabled(boolean enabled) {
        this.hudEnabled = enabled;
        save();
    }

    public int getHudX() {
        return hudX;
    }

    public void setHudX(int x) {
        this.hudX = x;
    }

    public int getHudY() {
        return hudY;
    }

    public void setHudY(int y) {
        this.hudY = y;
    }

    public float getHudScale() {
        return hudScale;
    }

    public void setHudScale(float scale) {
        this.hudScale = clampScale(scale);
    }

    public boolean showCps() {
        return showCps;
    }

    public void setShowCps(boolean show) {
        this.showCps = show;
        save();
    }

    public boolean showTiming() {
        return showTiming;
    }

    public void setShowTiming(boolean show) {
        this.showTiming = show;
        save();
    }

    public int getPanelX() {
        return panelX;
    }

    public void setPanelX(int x) {
        this.panelX = x;
    }

    public int getPanelY() {
        return panelY;
    }

    public void setPanelY(int y) {
        this.panelY = y;
    }

    public int getPanelWidth() {
        return panelWidth;
    }

    public void setPanelWidth(int width) {
        this.panelWidth = clampPanelWidth(width);
    }

    public int getPanelHeight() {
        return panelHeight;
    }

    public void setPanelHeight(int height) {
        this.panelHeight = clampPanelHeight(height);
    }

    public float getUiScale() {
        return contentScale;
    }

    public void setUiScale(float scale) {
        this.contentScale = clampUiScale(scale);
    }

    public float getContentScale() {
        return contentScale;
    }

    public void setContentScale(float scale) {
        this.contentScale = clampUiScale(scale);
    }

    public boolean isGuidedModeEnabled() {
        return coachingMode == CoachingMode.GUIDED;
    }

    public void setGuidedModeEnabled(boolean enabled) {
        setCoachingMode(enabled ? CoachingMode.GUIDED : CoachingMode.OFF);
    }

    public boolean isCueSoundEnabled() {
        return cueSoundEnabled;
    }

    public void setCueSoundEnabled(boolean enabled) {
        this.cueSoundEnabled = enabled;
        save();
    }

    public long getTargetIntervalMs() {
        return targetIntervalMs;
    }

    public void setTargetIntervalMs(long interval) {
        this.targetIntervalMs = clampTarget(interval);
        save();
    }

    public double getTolerancePercent() {
        return tolerancePercent;
    }

    public void setTolerancePercent(double tolerance) {
        this.tolerancePercent = clampTolerance(tolerance);
        save();
    }

    public boolean isFirstRunHintEnabled() {
        return firstRunHint;
    }

    public void dismissFirstRunHint() {
        if (firstRunHint) {
            firstRunHint = false;
            save();
        }
    }

    public boolean isDebugLoggingEnabled() {
        return debugLoggingEnabled;
    }

    public void setDebugLoggingEnabled(boolean enabled) {
        this.debugLoggingEnabled = enabled;
        save();
    }

    public Theme getTheme() {
        return theme;
    }

    public void setTheme(Theme theme) {
        this.theme = theme == null ? Theme.GLASS : theme;
        save();
    }

    public boolean isBlurEnabled() {
        return blurEnabled;
    }

    public void setBlurEnabled(boolean enabled) {
        this.blurEnabled = enabled;
        save();
    }

    public boolean isDragPreviewHintEnabled() {
        return dragPreviewHintEnabled;
    }

    public void setDragPreviewHintEnabled(boolean enabled) {
        this.dragPreviewHintEnabled = enabled;
        save();
    }

    public boolean isDeveloperModeEnabled() {
        return developerModeEnabled;
    }

    public void setDeveloperModeEnabled(boolean enabled) {
        this.developerModeEnabled = enabled;
        if (!enabled) {
            devRecordingEnabled = false;
            devOverlayEnabled = false;
        }
        save();
    }

    public boolean isDevRecordingEnabled() {
        return devRecordingEnabled;
    }

    public void setDevRecordingEnabled(boolean enabled) {
        this.devRecordingEnabled = enabled;
        save();
    }

    public boolean isDevOverlayEnabled() {
        return devOverlayEnabled;
    }

    public void setDevOverlayEnabled(boolean enabled) {
        this.devOverlayEnabled = enabled;
        save();
    }

    public boolean isDevVerboseTickLogging() {
        return devVerboseTickLogging;
    }

    public void setDevVerboseTickLogging(boolean enabled) {
        this.devVerboseTickLogging = enabled;
        save();
    }

    public GroundTruthLabel getDevCurrentLabel() {
        return devCurrentLabel;
    }

    public void setDevCurrentLabel(GroundTruthLabel label) {
        this.devCurrentLabel = label == null ? GroundTruthLabel.SPEED_BRIDGE : label;
        save();
    }

    public boolean isDevUseGzip() {
        return devUseGzip;
    }

    public void setDevUseGzip(boolean enabled) {
        this.devUseGzip = enabled;
        save();
    }

    public int getLastPanelTab() {
        return lastPanelTab;
    }

    public void setLastPanelTab(int tab) {
        this.lastPanelTab = clampPanelTab(tab);
    }

    public int getTabScrollOffset(int tab) {
        int safeTab = clampPanelTab(tab);
        return Math.max(0, tabScrollOffsets[safeTab]);
    }

    public void setTabScrollOffset(int tab, int offset) {
        int safeTab = clampPanelTab(tab);
        tabScrollOffsets[safeTab] = Math.max(0, offset);
    }

    public int getReviewSegmentSeconds() {
        return reviewSegmentSeconds;
    }

    public void setReviewSegmentSeconds(int seconds) {
        this.reviewSegmentSeconds = clampReviewSegmentSeconds(seconds);
        save();
    }

    public void resetModData() {
        applyDefaults();
        deleteWorldStartFiles();
        save();
    }

    public void hideRuntimeOverlays() {
        hudEnabled = false;
        devOverlayEnabled = false;
        devRecordingEnabled = false;
    }

    public boolean hasMarkedStartPoint() {
        return markedStartSet;
    }

    public void setActiveWorldKey(String worldKey) {
        String normalizedKey = normalizeWorldKey(worldKey);
        if (normalizedKey.equals(activeWorldKey)) {
            return;
        }
        activeWorldKey = normalizedKey;
        loadActiveWorldStartPoint();
    }

    public String getActiveWorldKey() {
        return activeWorldKey;
    }

    public void setMarkedStartPoint(double x, double y, double z, float yaw, float pitch) {
        this.markedStartSet = true;
        this.markedStartX = x;
        this.markedStartY = y;
        this.markedStartZ = z;
        this.markedStartYaw = yaw;
        this.markedStartPitch = pitch;
        saveActiveWorldStartPoint();
    }

    public void clearMarkedStartPoint() {
        clearActiveWorldStartPoint();
        deleteActiveWorldStartPoint();
    }

    public double getMarkedStartX() {
        return markedStartX;
    }

    public double getMarkedStartY() {
        return markedStartY;
    }

    public double getMarkedStartZ() {
        return markedStartZ;
    }

    public float getMarkedStartYaw() {
        return markedStartYaw;
    }

    public float getMarkedStartPitch() {
        return markedStartPitch;
    }

    private int clampPanelWidth(int width) {
        return Math.max(UiTheme.MIN_PANEL_WIDTH, width);
    }

    private int clampGuidedBlocksBeforeJump(int value) {
        return Math.max(1, Math.min(5, value));
    }

    private int clampPanelHeight(int height) {
        return Math.max(UiTheme.MIN_PANEL_HEIGHT, height);
    }

    private float clampScale(float scale) {
        return Math.max(0.75f, Math.min(1.5f, scale));
    }

    private float clampUiScale(float scale) {
        return Math.max(0.75f, Math.min(1.50f, scale));
    }

    private long clampTarget(long interval) {
        return Math.max(100L, Math.min(500L, interval));
    }

    private double clampTolerance(double tolerance) {
        return Math.max(0.05D, Math.min(0.50D, tolerance));
    }

    private int clampPanelTab(int tab) {
        return Math.max(0, Math.min(4, tab));
    }

    private int clampReviewSegmentSeconds(int seconds) {
        return Math.max(1, Math.min(8, seconds));
    }

    private boolean getBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    private int getInt(Properties properties, String key, int fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private long getLong(Properties properties, String key, long fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }

        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private float getFloat(Properties properties, String key, float fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }

        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private double getDouble(Properties properties, String key, double fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }

        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void loadActiveWorldStartPoint() {
        clearActiveWorldStartPoint();
        if (activeWorldKey.isEmpty()) {
            return;
        }

        File file = getWorldStartFile(activeWorldKey);
        if (!file.isFile()) {
            return;
        }

        Properties properties = new Properties();
        FileInputStream input = null;
        try {
            input = new FileInputStream(file);
            properties.load(input);
            markedStartSet = getBoolean(properties, "markedStartSet", false);
            markedStartX = getDouble(properties, "markedStartX", 0.0D);
            markedStartY = getDouble(properties, "markedStartY", 0.0D);
            markedStartZ = getDouble(properties, "markedStartZ", 0.0D);
            markedStartYaw = getFloat(properties, "markedStartYaw", 0.0F);
            markedStartPitch = getFloat(properties, "markedStartPitch", 0.0F);
        } catch (IOException ignored) {
            clearActiveWorldStartPoint();
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void saveActiveWorldStartPoint() {
        if (activeWorldKey.isEmpty()) {
            return;
        }
        if (!worldStartDirectory.isDirectory() && !worldStartDirectory.mkdirs()) {
            return;
        }

        Properties properties = new Properties();
        properties.setProperty("markedStartSet", Boolean.toString(markedStartSet));
        properties.setProperty("markedStartX", Double.toString(markedStartX));
        properties.setProperty("markedStartY", Double.toString(markedStartY));
        properties.setProperty("markedStartZ", Double.toString(markedStartZ));
        properties.setProperty("markedStartYaw", Float.toString(markedStartYaw));
        properties.setProperty("markedStartPitch", Float.toString(markedStartPitch));

        FileOutputStream output = null;
        try {
            output = new FileOutputStream(getWorldStartFile(activeWorldKey));
            properties.store(output, "Ghost Bridge Coach world start marker");
        } catch (IOException ignored) {
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void deleteActiveWorldStartPoint() {
        if (activeWorldKey.isEmpty()) {
            return;
        }
        File file = getWorldStartFile(activeWorldKey);
        if (file.exists()) {
            file.delete();
        }
    }

    private void deleteWorldStartFiles() {
        if (!worldStartDirectory.isDirectory()) {
            return;
        }
        File[] files = worldStartDirectory.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file != null && file.isFile()) {
                file.delete();
            }
        }
    }

    private void clearActiveWorldStartPoint() {
        markedStartSet = false;
        markedStartX = 0.0D;
        markedStartY = 0.0D;
        markedStartZ = 0.0D;
        markedStartYaw = 0.0F;
        markedStartPitch = 0.0F;
    }

    private File getWorldStartFile(String worldKey) {
        return new File(worldStartDirectory, encodeWorldKey(worldKey) + ".properties");
    }

    private String normalizeWorldKey(String worldKey) {
        return worldKey == null ? "" : worldKey.trim();
    }

    private String encodeWorldKey(String worldKey) {
        String safe = normalizeWorldKey(worldKey);
        StringBuilder builder = new StringBuilder(safe.length() * 2);
        for (int index = 0; index < safe.length(); index++) {
            char character = safe.charAt(index);
            if ((character >= 'a' && character <= 'z')
                || (character >= 'A' && character <= 'Z')
                || (character >= '0' && character <= '9')
                || character == '-' || character == '_') {
                builder.append(character);
            } else {
                builder.append('_');
                builder.append(Integer.toHexString(character));
            }
        }
        return builder.length() == 0 ? "default" : builder.toString();
    }
}
