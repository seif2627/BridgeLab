package cxwb.ghostbridgecoach.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import cxwb.ghostbridgecoach.GhostBridgeCoach;
import cxwb.ghostbridgecoach.client.ui.Theme;
import cxwb.ghostbridgecoach.client.ui.UiDraw;
import cxwb.ghostbridgecoach.client.ui.UiTheme;
import cxwb.ghostbridgecoach.config.ModConfig;
import cxwb.ghostbridgecoach.features.DevRecorder;
import cxwb.ghostbridgecoach.features.DetectionEngine;
import cxwb.ghostbridgecoach.features.GroundTruthLabel;
import cxwb.ghostbridgecoach.features.PracticeHelper;
import cxwb.ghostbridgecoach.features.SessionRecorder;
import cxwb.ghostbridgecoach.features.SessionRecorder.ReviewStats;
import cxwb.ghostbridgecoach.features.SessionRecorder.SavedSession;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/**
 * BridgeLab's dedicated OneConfig-style config UI.
 *
 * This screen intentionally uses a shell/page/row layout. It does not use the
 * old tab/card flow helpers that previously drove the custom panel.
 */
public class PanelGui extends GuiScreen {

    private static final ResourceLocation BRAND_LOGO =
        new ResourceLocation(GhostBridgeCoach.MODID, "textures/gui/bl_logo.png");
    private static final int BRAND_LOGO_TEXTURE_SIZE = 2048;

    private static final int PAGE_DASHBOARD = 0;
    private static final int PAGE_TRAINING = 1;
    private static final int PAGE_DISPLAY = 2;
    private static final int PAGE_SESSIONS = 3;
    private static final int PAGE_REVIEWS = 4;
    private static final int PAGE_COMPARE = 5;
    private static final int PAGE_DEVELOPER = 6;
    private static final int PAGE_KEYBINDS = 7;
    private static final int PAGE_COUNT = 8;

    private static final String[] PAGE_LABELS = {
        "Dashboard", "Training", "Display", "Sessions", "Reviews", "Compare", "Developer", "Keybinds"
    };

    private static final int[] BRIDGELAB_PAGES = {
        PAGE_DASHBOARD, PAGE_TRAINING, PAGE_DISPLAY, PAGE_SESSIONS, PAGE_REVIEWS
    };
    private static final int[] ADVANCED_PAGES = {
        PAGE_COMPARE, PAGE_DEVELOPER, PAGE_KEYBINDS
    };

    private static final int DESIGN_WIDTH = 1391;
    private static final int DESIGN_HEIGHT = 700;
    private static final int SIDEBAR_WIDTH = 264;
    private static final int SIDEBAR_INSET = 20;
    private static final int NAV_WIDTH = 225;
    private static final int NAV_HEIGHT = 33;
    private static final int NAV_GAP = 8;
    private static final int HEADER_HEIGHT = 36;
    private static final int SHELL_PADDING = 25;
    private static final int PAGE_TOP = 80;
    private static final int FOOTER_HEIGHT = 73;
    private static final int CLOSE_SIZE = 20;
    private static final int SEARCH_WIDTH = 256;
    private static final int SEARCH_HEIGHT = 32;
    private static final int ROW_HEIGHT = 48;
    private static final int ROW_COMPACT = 36;
    private static final int GROUP_GAP = 20;
    private static final int GROUP_TITLE_HEIGHT = 28;
    private static final int BUTTON_HEIGHT = 24;
    private static final int BUTTON_GAP = 8;
    private static final int STATUS_CHIP_HEIGHT = 22;
    private static final int MODAL_WIDTH = 390;
    private static final int CHART_HEIGHT = 70;
    private static final int SCALE_BAR_WIDTH = 116;
    private static final float SCALE_STEP = 0.05F;
    private static final float MIN_SCALE = 0.75F;
    private static final float MAX_SCALE = 1.50F;

    private static final ModConfig.GuidedPreset[] STRAIGHT_PRESETS = {
        ModConfig.GuidedPreset.STRAIGHT_NORMAL,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_0,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_1,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_2,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_3
    };
    private static final ModConfig.GuidedPreset[] DIAGONAL_PRESETS = {
        ModConfig.GuidedPreset.DIAGONAL_NORMAL,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_0,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_1,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_2,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_3
    };
    private static final ModConfig.CoreActionKeybind[] CORE_ACTIONS = {
        ModConfig.CoreActionKeybind.MARK_START,
        ModConfig.CoreActionKeybind.RESET_DRILL,
        ModConfig.CoreActionKeybind.RETURN_TO_START
    };

    private final DetectionEngine engine;
    private final SessionRecorder recorder;
    private final DevRecorder devRecorder;
    private final ModConfig config;
    private final GhostCoachKeybinds keybinds;
    private final PracticeHelper practiceHelper;
    private final List<ClickTarget> clickTargets = new ArrayList<ClickTarget>();
    private final int[] pageScroll = new int[PAGE_COUNT];
    private final int[] pageContentHeight = new int[PAGE_COUNT];
    private final List<Integer> history = new ArrayList<Integer>();

    private int currentPage = PAGE_DASHBOARD;
    private int historyIndex = -1;
    private DragMode dragMode = DragMode.NONE;
    private int dragOffsetX;
    private int dragOffsetY;
    private String selectedReviewId = "";
    private String selectedReviewAId = "";
    private String selectedReviewBId = "";
    private boolean compareActive;
    private String statusText = "";
    private long statusUntilMs;
    private boolean closeRequested;

    private boolean capturingOpenKey;
    private ModConfig.GuidedPreset capturingPreset;
    private ModConfig.CoreActionKeybind capturingAction;

    private ModalType activeModal = ModalType.NONE;
    private String modalSessionId = "";
    private GuiTextField modalNameField;
    private GuiTextField modalNoteField;

    private enum DragMode {
        NONE,
        PANEL,
        HUD_SCALE,
        DEV_OVERLAY_SCALE
    }

    private enum ModalType {
        NONE,
        START_SESSION,
        RENAME_SESSION,
        DELETE_SESSION,
        RESET_MOD_DATA,
        ADVANCED_MULTIPLAYER
    }

    private static final class ClickTarget {
        private final String id;
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final Object payload;

        private ClickTarget(String id, int x, int y, int width, int height) {
            this(id, x, y, width, height, null);
        }

        private ClickTarget(String id, int x, int y, int width, int height, Object payload) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.payload = payload;
        }
    }

    public PanelGui(DetectionEngine engine, SessionRecorder recorder, DevRecorder devRecorder,
                    ModConfig config, GhostCoachKeybinds keybinds) {
        this.engine = engine;
        this.recorder = recorder;
        this.devRecorder = devRecorder;
        this.config = config;
        this.keybinds = keybinds;
        this.practiceHelper = new PracticeHelper(config, engine);
    }

    @Override
    public void initGui() {
        recorder.reloadSavedSessions();
        currentPage = clamp(config.getLastPanelTab(), 0, PAGE_COUNT - 1);
        resetHistory(currentPage);
        for (int i = 0; i < pageScroll.length; i++) {
            pageScroll[i] = Math.max(0, config.getTabScrollOffset(i));
        }
        clampPanelToScreen();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        syncScrollToConfig();
        config.setLastPanelTab(currentPage);
        config.save();
    }

    public void requestToggleClose() {
        closeRequested = true;
    }

    public void onWorldContextChanged() {
        recorder.reloadSavedSessions();
        selectedReviewId = "";
        selectedReviewAId = "";
        selectedReviewBId = "";
        compareActive = false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || activeModal != ModalType.NONE) {
            return;
        }
        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (!isInside(mouseX, mouseY, getViewportX(), getViewportY(), getViewportWidth(), getViewportHeight())) {
            return;
        }
        int maxScroll = getMaxScroll();
        if (maxScroll <= 0) {
            pageScroll[currentPage] = 0;
            return;
        }
        pageScroll[currentPage] = clamp(pageScroll[currentPage] + (wheel > 0 ? -34 : 34), 0, maxScroll);
        config.setTabScrollOffset(currentPage, pageScroll[currentPage]);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (closeRequested) {
            closeRequested = false;
            mc.displayGuiScreen(null);
            return;
        }

        practiceHelper.syncWorldContext();
        updateDrag(mouseX, mouseY);
        clampPanelToScreen();

        UiTheme theme = UiTheme.resolve(config.getTheme());
        clickTargets.clear();

        drawGradientRect(0, 0, width, height, theme.overlay, UiDraw.withAlpha(0xFF000000, 185));

        int panelX = getPanelX();
        int panelY = getPanelY();
        int panelWidth = getPanelWidth();
        int panelHeight = getPanelHeight();

        UiDraw.drawPanelSurface(theme, panelX, panelY, panelWidth, panelHeight, UiTheme.PANEL_RADIUS);
        drawShell(theme, mouseX, mouseY);

        if (activeModal != ModalType.NONE) {
            drawModal(theme, mouseX, mouseY);
        }
    }

    private void drawShell(UiTheme theme, int mouseX, int mouseY) {
        int panelX = getPanelX();
        int panelY = getPanelY();
        int panelWidth = getPanelWidth();
        int panelHeight = getPanelHeight();

        UiDraw.drawSidebarSurface(theme, panelX, panelY, SIDEBAR_WIDTH, panelHeight, UiTheme.PANEL_RADIUS);
        UiDraw.drawPageSurface(theme, panelX + SIDEBAR_WIDTH, panelY, panelWidth - SIDEBAR_WIDTH, panelHeight,
            UiTheme.PANEL_RADIUS);

        drawSidebar(theme, mouseX, mouseY);
        drawHeader(theme, mouseX, mouseY);

        int viewportX = getViewportX();
        int viewportY = getViewportY();
        int viewportWidth = getViewportWidth();
        int viewportHeight = getViewportHeight();
        int contentY = viewportY - pageScroll[currentPage];

        UiDraw.beginScissor(mc, viewportX, viewportY, viewportWidth, viewportHeight);
        int contentHeight = drawCurrentPage(theme, viewportX, contentY, viewportWidth, mouseX, mouseY);
        UiDraw.endScissor();

        pageContentHeight[currentPage] = contentHeight;
        clampCurrentScroll();
        drawScrollBar(theme);
    }

    private void drawSidebar(UiTheme theme, int mouseX, int mouseY) {
        int x = getPanelX() + SIDEBAR_INSET;
        int y = getPanelY() + 28;

        drawBrandMark(theme, x, y);
        drawText("BridgeLab", x + 46, y + 7, theme.text);
        fontRendererObj.drawString("cxwb", x + 46, y + 22, theme.muted);

        int cursorY = getPanelY() + 120;
        cursorY = drawNavGroup(theme, "BridgeLab", BRIDGELAB_PAGES, x, cursorY, mouseX, mouseY);
        cursorY += 18;
        drawNavGroup(theme, "Advanced", ADVANCED_PAGES, x, cursorY, mouseX, mouseY);

        int footerY = getPanelY() + getPanelHeight() - FOOTER_HEIGHT;
        UiDraw.drawDivider(x, footerY, NAV_WIDTH, UiDraw.withAlpha(theme.separator, 96));
        fontRendererObj.drawString("BridgeLab", x, footerY + 16, theme.text);
        fontRendererObj.drawString(getFooterLine(), x, footerY + 30, theme.muted);
        drawChip(theme, x, footerY + 46, getStatusLabel(), getStatusColor(theme), false);
    }

    private int drawNavGroup(UiTheme theme, String title, int[] pages, int x, int y, int mouseX, int mouseY) {
        fontRendererObj.drawString(title.toUpperCase(Locale.ROOT), x + 6, y, theme.muted);
        y += 22;
        for (int i = 0; i < pages.length; i++) {
            int page = pages[i];
            boolean active = currentPage == page;
            boolean hovered = isInside(mouseX, mouseY, x, y, NAV_WIDTH, NAV_HEIGHT);
            int fill = active ? UiDraw.withAlpha(theme.accentStrong, 42)
                : hovered ? UiDraw.withAlpha(theme.fieldFill, 238) : 0x00000000;
            int border = active ? UiDraw.withAlpha(theme.accentStrong, 220)
                : hovered ? UiDraw.withAlpha(theme.text, 30) : 0x00000000;
            UiDraw.drawChipSurface(theme, x, y, NAV_WIDTH, NAV_HEIGHT, UiTheme.NAV_RADIUS, fill, border,
                active ? UiDraw.withAlpha(theme.accentSoft, 40) : 0);
            drawNavIcon(theme, x + 12, y + 9, page, active || hovered);
            fontRendererObj.drawString(PAGE_LABELS[page], x + 34, y + 12,
                active || hovered ? theme.text : theme.subtle);
            addTarget("nav." + page, x, y, NAV_WIDTH, NAV_HEIGHT);
            y += NAV_HEIGHT + NAV_GAP;
        }
        return y;
    }

    private void drawHeader(UiTheme theme, int mouseX, int mouseY) {
        int x = getHeaderX();
        int y = getHeaderY();
        int width = getHeaderWidth();
        int right = x + width;
        int navY = y + (HEADER_HEIGHT - 20) / 2;
        drawHeaderButton(theme, x, navY, "<", canNavigateBack(), mouseX, mouseY, "history.back");
        drawHeaderButton(theme, x + 28, navY, ">", canNavigateForward(), mouseX, mouseY, "history.forward");

        int titleX = x + 68;
        drawText(getPageTitle(), titleX, y + 4, theme.text);
        fontRendererObj.drawString(getPageSubtitle(), titleX, y + 22, theme.subtle);

        int closeX = right - CLOSE_SIZE;
        drawHeaderButton(theme, closeX, navY, "x", true, mouseX, mouseY, "shell.close");

        String badge = getStatusLabel();
        int badgeWidth = Math.max(80, fontRendererObj.getStringWidth(badge) + 20);
        drawChip(theme, closeX - badgeWidth - 12, y + 7, badge, getStatusColor(theme), false);

        int searchWidth = Math.min(SEARCH_WIDTH, Math.max(150, closeX - badgeWidth - titleX - 220));
        int searchX = closeX - badgeWidth - 24 - searchWidth;
        if (searchWidth > 130) {
            drawField(theme, searchX, y + 2, searchWidth, SEARCH_HEIGHT, getHeaderContext(), mouseX, mouseY);
        }
        UiDraw.drawDivider(x, y + HEADER_HEIGHT + 14, width, UiDraw.withAlpha(theme.separator, 95));
    }

    private int drawCurrentPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        if (currentPage == PAGE_DASHBOARD) {
            return drawDashboardPage(theme, x, y, width, mouseX, mouseY);
        }
        if (currentPage == PAGE_TRAINING) {
            return drawTrainingPage(theme, x, y, width, mouseX, mouseY);
        }
        if (currentPage == PAGE_DISPLAY) {
            return drawDisplayPage(theme, x, y, width, mouseX, mouseY);
        }
        if (currentPage == PAGE_SESSIONS) {
            return drawSessionsPage(theme, x, y, width, mouseX, mouseY);
        }
        if (currentPage == PAGE_REVIEWS) {
            return drawReviewsPage(theme, x, y, width, mouseX, mouseY);
        }
        if (currentPage == PAGE_COMPARE) {
            return drawComparePage(theme, x, y, width, mouseX, mouseY);
        }
        if (currentPage == PAGE_DEVELOPER) {
            return drawDeveloperPage(theme, x, y, width, mouseX, mouseY);
        }
        return drawKeybindsPage(theme, x, y, width, mouseX, mouseY);
    }

    private int drawDashboardPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        cursor = groupTitle(theme, x, cursor, "Live Status", "Current BridgeLab runtime state");
        cursor = statRow(theme, x, cursor, width, "State", DetectionEngine.getStateDisplayName(engine.getState()),
            getStateColor(theme), mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Placements/sec", Integer.toString(engine.getPlacementsPerSecond()),
            theme.text, mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Coach", engine.getCoachStatusText(), theme.subtle, mouseX, mouseY);
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "Fast Controls", "Common actions without entering the advanced pages");
        cursor = toggleRow(theme, x, cursor, width, "dashboard.hud", "HUD", "Show live BridgeLab feedback in-game",
            config.isHudEnabled(), mouseX, mouseY);
        cursor = actionRow(theme, x, cursor, width,
            recorder.isRecording() ? "Stop Recording" : "Start Recording",
            recorder.isRecording() ? "Save the current named run" : "Create a named run for review",
            recorder.isRecording() ? "session.stop" : "session.start", mouseX, mouseY);
        cursor = multiButtonRow(theme, x, cursor, width, "Practice", "Server-safe drill helpers",
            new String[] {"Mark Start", "Reset Drill", "Return"},
            new String[] {"practice.markStart", "practice.reset", "practice.return"}, mouseX, mouseY);
        return cursor - y + 24;
    }

    private int drawTrainingPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        cursor = groupTitle(theme, x, cursor, "Coaching Mode", "Choose how BridgeLab guides the drill");
        cursor = segmentedRow(theme, x, cursor, width, "Mode", "Controls ghost guidance and HUD status",
            new String[] {"Off", "Auto Detect", "Guided"},
            new String[] {"training.mode.off", "training.mode.auto", "training.mode.guided"},
            new boolean[] {
                config.getCoachingMode() == ModConfig.CoachingMode.OFF,
                config.getCoachingMode() == ModConfig.CoachingMode.AUTO_DETECT,
                config.getCoachingMode() == ModConfig.CoachingMode.GUIDED
            }, mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "training.cue", "Cue Sound",
            "Play the timing cue while guided training is active", config.isCueSoundEnabled(), mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "training.safeMode", "Server Safe Mode",
            "Blocks practice commands until explicitly disabled", config.isMultiplayerSafeMode(), mouseX, mouseY);
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "Guided Speed Drill", "Explicit drill selection, not inferred intent");
        cursor = segmentedRow(theme, x, cursor, width, "Bridge Path", "Straight or diagonal guided speed bridge",
            new String[] {"Straight", "Diagonal"},
            new String[] {"training.variant.straight", "training.variant.diagonal"},
            new boolean[] {
                config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.STRAIGHT,
                config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.DIAGONAL
            }, mouseX, mouseY);
        cursor = segmentedRow(theme, x, cursor, width, "Mutation", "Normal or jump timing drill",
            new String[] {"Normal", "Jump"},
            new String[] {"training.mutation.normal", "training.mutation.jump"},
            new boolean[] {
                config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.NORMAL,
                config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.JUMP
            }, mouseX, mouseY);
        cursor = stepperRow(theme, x, cursor, width, "Blocks Before Jump", "Jump-drill timing window",
            Integer.toString(config.getGuidedBlocksBeforeJump()), "training.jump.dec", "training.jump.inc", mouseX, mouseY);
        cursor = actionRow(theme, x, cursor, width, "Diagonal Face", "Current: " + config.getGuidedDiagonalFace().getDisplayName(),
            "training.diagonalFace", mouseX, mouseY);
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "Practice Setup", "World and start-marker actions");
        cursor = multiButtonRow(theme, x, cursor, width, "World", getPracticeNote(),
            new String[] {"Setup", "Blocks", "Day", "Weather"},
            new String[] {"practice.setup", "practice.blocks", "practice.day", "practice.weather"}, mouseX, mouseY);
        cursor = multiButtonRow(theme, x, cursor, width, "Start Point",
            config.hasMarkedStartPoint() ? formatMarkedStart() : "No marked start point",
            new String[] {"Mark Start", "Return", "Clear"},
            new String[] {"practice.markStart", "practice.return", "practice.clearStart"}, mouseX, mouseY);
        return cursor - y + 24;
    }

    private int drawDisplayPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        cursor = groupTitle(theme, x, cursor, "HUD", "Live overlay controls");
        cursor = toggleRow(theme, x, cursor, width, "display.hud", "HUD Enabled",
            "Show BridgeLab while playing", config.isHudEnabled(), mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "display.cps", "Show CPS",
            "Include click rate in HUD text", config.showCps(), mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "display.timing", "Show Timing",
            "Include timing confidence in HUD text", config.showTiming(), mouseX, mouseY);
        cursor = scaleRow(theme, x, cursor, width, "HUD Scale", "Size of the live HUD", config.getHudScale(),
            "display.hudScale.dec", "display.hudScale.inc", "display.hudScale.drag", DragMode.HUD_SCALE, mouseX, mouseY);
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "BridgeLab UI", "Visual settings for this config screen");
        cursor = actionRow(theme, x, cursor, width, "Theme", config.getTheme().getDisplayName(),
            "display.theme", mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "display.blur", "Blur",
            "Use the dimmed BridgeLab backdrop", config.isBlurEnabled(), mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "display.dragPreview", "Drag Preview Hint",
            "Show compact layout feedback while moving UI elements", config.isDragPreviewHintEnabled(), mouseX, mouseY);
        cursor = actionRow(theme, x, cursor, width, "Panel Layout",
            getPanelWidth() + " x " + getPanelHeight(), "display.panel.reset", mouseX, mouseY);
        return cursor - y + 24;
    }

    private int drawSessionsPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        cursor = groupTitle(theme, x, cursor, "Current Session", "Named recordings become reviewable runs");
        ReviewStats live = recorder.getReviewStats();
        cursor = statRow(theme, x, cursor, width, "Recording",
            recorder.isRecording() ? recorder.getDisplaySessionName() : "Not recording",
            recorder.isRecording() ? theme.success : theme.subtle, mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Placements", Integer.toString(live.placements), theme.text, mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Average Pace",
            formatDouble(live.averagePlacementsPerSecond) + " p/s", theme.text, mouseX, mouseY);
        cursor = multiButtonRow(theme, x, cursor, width, "Actions", recorder.getCurrentSessionNote(),
            recorder.isRecording()
                ? new String[] {"Stop", "Discard"}
                : new String[] {"Start Recording", "Clear Current"},
            recorder.isRecording()
                ? new String[] {"session.stop", "session.clear"}
                : new String[] {"session.start", "session.clear"}, mouseX, mouseY);
        if (recorder.hasData()) {
            cursor = chartRow(theme, x, cursor, width, "Live Pace",
                recorder.getCurrentPlacementsPerSecondSeries(config.getReviewSegmentSeconds()), theme.success);
        }
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "Recent Runs", recorder.getArchiveStatusText());
        List<SavedSession> sessions = recorder.getSavedSessions();
        if (sessions.isEmpty()) {
            cursor = statRow(theme, x, cursor, width, "Saved Sessions", "No saved review yet", theme.muted, mouseX, mouseY);
        } else {
            int limit = Math.min(6, sessions.size());
            for (int i = 0; i < limit; i++) {
                SavedSession session = sessions.get(i);
                cursor = savedSessionRow(theme, x, cursor, width, session, mouseX, mouseY, false);
            }
        }
        return cursor - y + 24;
    }

    private int drawReviewsPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        List<SavedSession> sessions = recorder.getSavedSessions();
        cursor = groupTitle(theme, x, cursor, "Saved Reviews", "Open, rename, compare, or delete recorded runs");
        if (sessions.isEmpty()) {
            cursor = statRow(theme, x, cursor, width, "Reviews", "Stop a named recording to create one", theme.muted, mouseX, mouseY);
        } else {
            for (int i = 0; i < sessions.size(); i++) {
                cursor = savedSessionRow(theme, x, cursor, width, sessions.get(i), mouseX, mouseY, true);
            }
        }

        SavedSession selected = recorder.findSavedSession(selectedReviewId);
        cursor += GROUP_GAP;
        cursor = groupTitle(theme, x, cursor, "Review Detail", selected == null ? "Select a saved run" : selected.displayName);
        if (selected == null) {
            cursor = statRow(theme, x, cursor, width, "Detail", "No review selected", theme.muted, mouseX, mouseY);
        } else {
            ReviewStats stats = recorder.getReviewStats(selected);
            cursor = statRow(theme, x, cursor, width, "Placements", Integer.toString(stats.placements), theme.text, mouseX, mouseY);
            cursor = statRow(theme, x, cursor, width, "Speed Bridge", formatPercent(stats.getSpeedBridgePercent()), theme.success,
                mouseX, mouseY);
            cursor = statRow(theme, x, cursor, width, "Average Confidence", formatPercent(stats.averageConfidence * 100.0D),
                theme.text, mouseX, mouseY);
            cursor = chartRow(theme, x, cursor, width, "Pace Timeline",
                recorder.getSavedPlacementsPerSecondSeries(selected, config.getReviewSegmentSeconds()), theme.success);
        }
        cursor += GROUP_GAP;
        cursor = groupTitle(theme, x, cursor, "Mod Data", "Permanent data actions");
        cursor = actionRow(theme, x, cursor, width, "Reset BridgeLab Data",
            "Clears config, sessions, review picks, and dev logs", "reviews.resetAll", mouseX, mouseY);
        return cursor - y + 24;
    }

    private int drawComparePage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        SavedSession sessionA = recorder.findSavedSession(selectedReviewAId);
        SavedSession sessionB = recorder.findSavedSession(selectedReviewBId);
        cursor = groupTitle(theme, x, cursor, "Compare Runs", "Pick Review A and Review B from Reviews");
        cursor = statRow(theme, x, cursor, width, "Review A", sessionA == null ? "None selected" : sessionA.displayName,
            sessionA == null ? theme.muted : theme.success, mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Review B", sessionB == null ? "None selected" : sessionB.displayName,
            sessionB == null ? theme.muted : theme.warning, mouseX, mouseY);
        cursor = multiButtonRow(theme, x, cursor, width, "Actions", "Compare selected saved runs",
            new String[] {"Compare", "Clear", "Reload"},
            new String[] {"compare.start", "compare.clear", "compare.reload"}, mouseX, mouseY);

        if (compareActive && sessionA != null && sessionB != null) {
            cursor += GROUP_GAP;
            ReviewStats a = recorder.getReviewStats(sessionA);
            ReviewStats b = recorder.getReviewStats(sessionB);
            cursor = groupTitle(theme, x, cursor, "Summary", buildCompareSummary(a, b));
            cursor = statRow(theme, x, cursor, width, "A Pace", formatDouble(a.averagePlacementsPerSecond) + " p/s",
                theme.success, mouseX, mouseY);
            cursor = statRow(theme, x, cursor, width, "B Pace", formatDouble(b.averagePlacementsPerSecond) + " p/s",
                theme.warning, mouseX, mouseY);
            cursor = overlayChartRow(theme, x, cursor, width, "Pace Overlay",
                recorder.getSavedPlacementsPerSecondSeries(sessionA, config.getReviewSegmentSeconds()),
                recorder.getSavedPlacementsPerSecondSeries(sessionB, config.getReviewSegmentSeconds()));
        }
        return cursor - y + 24;
    }

    private int drawDeveloperPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        DetectionEngine.DebugSnapshot debug = engine.getLastDebugSnapshot();
        cursor = groupTitle(theme, x, cursor, "Developer Mode", "Advanced instrumentation and debug tools");
        cursor = toggleRow(theme, x, cursor, width, "developer.enabled", "Developer Mode",
            "Unlock debug pages, recorder, and overlay", config.isDeveloperModeEnabled(), mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "developer.debugLogging", "Debug Logging",
            "Write additional BridgeLab diagnostic logs", config.isDebugLoggingEnabled(), mouseX, mouseY);
        cursor = toggleRow(theme, x, cursor, width, "developer.overlay", "Dev Overlay",
            "Show classifier metrics in-game", config.isDevOverlayEnabled(), mouseX, mouseY);
        cursor = scaleRow(theme, x, cursor, width, "Dev Overlay Scale", "Size of the developer overlay",
            config.getDevOverlayScale(), "developer.scale.dec", "developer.scale.inc", "developer.scale.drag",
            DragMode.DEV_OVERLAY_SCALE, mouseX, mouseY);
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "Recorder", devRecorder.getLastStatusText());
        cursor = segmentedRow(theme, x, cursor, width, "Ground Truth", "Label captured samples",
            new String[] {"Speed Bridge", "One Stack"},
            new String[] {"developer.label.speed", "developer.label.one"},
            new boolean[] {
                config.getDevCurrentLabel() == GroundTruthLabel.SPEED_BRIDGE,
                config.getDevCurrentLabel() == GroundTruthLabel.ONE_STACK
            }, mouseX, mouseY);
        cursor = multiButtonRow(theme, x, cursor, width, "Log Session",
            devRecorder.isRecording() ? devRecorder.getCurrentLogPath() : "Not recording",
            devRecorder.isRecording()
                ? new String[] {"Stop Log", "Reset Logs"}
                : new String[] {"Start Log", "Reset Logs"},
            devRecorder.isRecording()
                ? new String[] {"developer.stopLog", "developer.resetLogs"}
                : new String[] {"developer.startLog", "developer.resetLogs"}, mouseX, mouseY);
        cursor += GROUP_GAP;

        cursor = groupTitle(theme, x, cursor, "Classifier Snapshot", debug.reason);
        cursor = statRow(theme, x, cursor, width, "Mode", DetectionEngine.getModeDisplayName(debug.state),
            theme.text, mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Confidence", formatPercent(debug.confidence * 100.0D),
            theme.text, mouseX, mouseY);
        cursor = statRow(theme, x, cursor, width, "Interval", debug.intervalMs + " ms", theme.text, mouseX, mouseY);
        return cursor - y + 24;
    }

    private int drawKeybindsPage(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int cursor = y;
        cursor = groupTitle(theme, x, cursor, "Open BridgeLab", "Right Shift is the default open key");
        cursor = keybindRow(theme, x, cursor, width, "Open UI", keybinds.getOpenPanelKeyName(), "keybind.open", mouseX, mouseY);

        cursor += GROUP_GAP;
        cursor = groupTitle(theme, x, cursor, "Guided Presets", "One key can activate each guided drill");
        for (ModConfig.GuidedPreset preset : STRAIGHT_PRESETS) {
            cursor = presetKeybindRow(theme, x, cursor, width, preset, mouseX, mouseY);
        }
        for (ModConfig.GuidedPreset preset : DIAGONAL_PRESETS) {
            cursor = presetKeybindRow(theme, x, cursor, width, preset, mouseX, mouseY);
        }

        cursor += GROUP_GAP;
        cursor = groupTitle(theme, x, cursor, "Core Actions", "Gameplay-safe drill actions");
        for (ModConfig.CoreActionKeybind action : CORE_ACTIONS) {
            cursor = actionKeybindRow(theme, x, cursor, width, action, mouseX, mouseY);
        }
        return cursor - y + 24;
    }

    private int groupTitle(UiTheme theme, int x, int y, String title, String subtitle) {
        drawText(title, x, y + 2, theme.text);
        fontRendererObj.drawString(trimToWidth(subtitle, getViewportWidth() - 4), x, y + 18, theme.muted);
        return y + GROUP_TITLE_HEIGHT;
    }

    private int statRow(UiTheme theme, int x, int y, int width, String title, String value, int valueColor,
                        int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_COMPACT, mouseX, mouseY);
        fontRendererObj.drawString(title, x + 14, y + 14, theme.subtle);
        fontRendererObj.drawString(trimToWidth(value, width / 2), x + width - 16 - fontRendererObj.getStringWidth(trimToWidth(value, width / 2)),
            y + 14, valueColor);
        return y + ROW_COMPACT;
    }

    private int toggleRow(UiTheme theme, int x, int y, int width, String id, String title, String subtitle,
                          boolean enabled, int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, title, subtitle, width - 130);
        int switchX = x + width - 70;
        int switchY = y + 14;
        drawSwitch(theme, switchX, switchY, enabled, isInside(mouseX, mouseY, switchX, switchY, 42, 21));
        addTarget(id, switchX - 8, y, 78, ROW_HEIGHT);
        return y + ROW_HEIGHT;
    }

    private int actionRow(UiTheme theme, int x, int y, int width, String title, String subtitle, String actionId,
                          int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, title, subtitle, width - 170);
        int buttonWidth = Math.min(138, Math.max(92, fontRendererObj.getStringWidth("Open") + 54));
        drawButton(theme, x + width - buttonWidth - 14, y + 12, buttonWidth, BUTTON_HEIGHT, "Open", actionId, true,
            mouseX, mouseY);
        return y + ROW_HEIGHT;
    }

    private int stepperRow(UiTheme theme, int x, int y, int width, String title, String subtitle, String value,
                           String decId, String incId, int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, title, subtitle, width - 190);
        int right = x + width - 14;
        drawButton(theme, right - 28, y + 12, 28, BUTTON_HEIGHT, "+", incId, true, mouseX, mouseY);
        int valueWidth = 46;
        UiDraw.drawFieldSurface(theme, right - 28 - BUTTON_GAP - valueWidth, y + 12, valueWidth, BUTTON_HEIGHT,
            UiTheme.CONTROL_RADIUS, false, false);
        drawCenteredText(value, right - 28 - BUTTON_GAP - valueWidth, y + 12, valueWidth, BUTTON_HEIGHT, theme.text);
        drawButton(theme, right - 28 - BUTTON_GAP - valueWidth - BUTTON_GAP - 28, y + 12, 28, BUTTON_HEIGHT, "-",
            decId, true, mouseX, mouseY);
        return y + ROW_HEIGHT;
    }

    private int segmentedRow(UiTheme theme, int x, int y, int width, String title, String subtitle,
                             String[] labels, String[] ids, boolean[] selected, int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, title, subtitle, width - 320);
        int totalWidth = Math.min(310, width / 2);
        int segmentWidth = Math.max(54, (totalWidth - (labels.length - 1) * BUTTON_GAP) / labels.length);
        int sx = x + width - totalWidth - 14;
        for (int i = 0; i < labels.length; i++) {
            drawSegment(theme, sx, y + 12, segmentWidth, BUTTON_HEIGHT, labels[i], ids[i], selected[i], mouseX, mouseY);
            sx += segmentWidth + BUTTON_GAP;
        }
        return y + ROW_HEIGHT;
    }

    private int multiButtonRow(UiTheme theme, int x, int y, int width, String title, String subtitle,
                               String[] labels, String[] ids, int mouseX, int mouseY) {
        int rowHeight = Math.max(ROW_HEIGHT, labels.length > 3 ? 72 : ROW_HEIGHT);
        drawRowBase(theme, x, y, width, rowHeight, mouseX, mouseY);
        drawRowText(theme, x, y, title, subtitle, width - 380);
        int buttonArea = Math.min(360, width / 2);
        int buttonWidth = Math.max(62, (buttonArea - (labels.length - 1) * BUTTON_GAP) / labels.length);
        int bx = x + width - buttonArea - 14;
        for (int i = 0; i < labels.length; i++) {
            drawButton(theme, bx, y + 12, buttonWidth, BUTTON_HEIGHT, labels[i], ids[i], true, mouseX, mouseY);
            bx += buttonWidth + BUTTON_GAP;
        }
        return y + rowHeight;
    }

    private int scaleRow(UiTheme theme, int x, int y, int width, String title, String subtitle, float scale,
                         String decId, String incId, String dragId, DragMode drag, int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, title, subtitle, width - 260);
        int barX = x + width - 190;
        int barY = y + 22;
        drawButton(theme, barX - 38, y + 12, 28, BUTTON_HEIGHT, "-", decId, true, mouseX, mouseY);
        drawButton(theme, barX + SCALE_BAR_WIDTH + 10, y + 12, 28, BUTTON_HEIGHT, "+", incId, true, mouseX, mouseY);
        UiDraw.drawRoundedRect(barX, barY, SCALE_BAR_WIDTH, 5, 3, theme.pill);
        int fill = Math.round((clampFloat(scale, MIN_SCALE, MAX_SCALE) - MIN_SCALE) / (MAX_SCALE - MIN_SCALE) * SCALE_BAR_WIDTH);
        UiDraw.drawRoundedRect(barX, barY, Math.max(4, fill), 5, 3, theme.accentStrong);
        UiDraw.drawCircle(barX + fill, barY + 2, 6, theme.text);
        fontRendererObj.drawString(String.format(Locale.ROOT, "%.2fx", scale), barX + 38, y + 9, theme.subtle);
        addTarget(dragId, barX, y, SCALE_BAR_WIDTH, ROW_HEIGHT, drag);
        return y + ROW_HEIGHT;
    }

    private int keybindRow(UiTheme theme, int x, int y, int width, String title, String value, String id,
                           int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, title, isCapturing(id) ? "Press a key, Backspace clears, Esc cancels" : "Click to rebind",
            width - 230);
        int buttonWidth = 150;
        drawButton(theme, x + width - buttonWidth - 14, y + 12, buttonWidth, BUTTON_HEIGHT,
            isCapturing(id) ? "Listening..." : value, id, true, mouseX, mouseY);
        return y + ROW_HEIGHT;
    }

    private int presetKeybindRow(UiTheme theme, int x, int y, int width, ModConfig.GuidedPreset preset,
                                 int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        String note = preset.usesDiagonalFace() ? config.getGuidedPresetFace(preset).getDisplayName() : "Straight preset";
        drawRowText(theme, x, y, preset.getDisplayName(), note, width - 270);
        String base = "keybind.preset";
        int clearW = 40;
        drawButton(theme, x + width - clearW - 14, y + 12, clearW, BUTTON_HEIGHT, "Clear",
            "keybind.preset.clear", true, mouseX, mouseY, preset);
        drawButton(theme, x + width - clearW - 14 - BUTTON_GAP - 150, y + 12, 150, BUTTON_HEIGHT,
            capturingPreset == preset ? "Listening..." : keybinds.getPresetKeyName(preset), base, true, mouseX, mouseY, preset);
        if (preset.usesDiagonalFace()) {
            drawButton(theme, x + width - clearW - 14 - BUTTON_GAP - 150 - BUTTON_GAP - 64, y + 12, 64, BUTTON_HEIGHT,
                config.getGuidedPresetFace(preset).getDisplayName(), "keybind.preset.face", true, mouseX, mouseY, preset);
        }
        return y + ROW_HEIGHT;
    }

    private int actionKeybindRow(UiTheme theme, int x, int y, int width, ModConfig.CoreActionKeybind action,
                                 int mouseX, int mouseY) {
        drawRowBase(theme, x, y, width, ROW_HEIGHT, mouseX, mouseY);
        drawRowText(theme, x, y, action.getDisplayName(), "Core drill action", width - 230);
        int clearW = 40;
        drawButton(theme, x + width - clearW - 14, y + 12, clearW, BUTTON_HEIGHT, "Clear",
            "keybind.action.clear", true, mouseX, mouseY, action);
        drawButton(theme, x + width - clearW - 14 - BUTTON_GAP - 150, y + 12, 150, BUTTON_HEIGHT,
            capturingAction == action ? "Listening..." : keybinds.getActionKeyName(action), "keybind.action", true, mouseX, mouseY, action);
        return y + ROW_HEIGHT;
    }

    private int savedSessionRow(UiTheme theme, int x, int y, int width, SavedSession session, int mouseX, int mouseY,
                                boolean fullActions) {
        int rowHeight = fullActions ? 68 : ROW_HEIGHT;
        drawRowBase(theme, x, y, width, rowHeight, mouseX, mouseY);
        boolean selected = session.id != null && session.id.equals(selectedReviewId);
        if (selected) {
            UiDraw.drawRect(x, y, 3, rowHeight, theme.accentStrong);
        }
        String title = session.displayName == null || session.displayName.isEmpty() ? session.id : session.displayName;
        drawRowText(theme, x, y, title, session.placementCount + " placements  |  " + formatSeconds(session.duration),
            width - 410);
        if (!fullActions) {
            drawButton(theme, x + width - 100, y + 12, 86, BUTTON_HEIGHT, "Open", "review.open", true, mouseX, mouseY, session);
            return y + rowHeight;
        }
        int bx = x + width - 338;
        drawButton(theme, bx, y + 12, 58, BUTTON_HEIGHT, "Open", "review.open", true, mouseX, mouseY, session);
        drawButton(theme, bx + 66, y + 12, 58, BUTTON_HEIGHT, "A", "review.pickA", true, mouseX, mouseY, session);
        drawButton(theme, bx + 132, y + 12, 58, BUTTON_HEIGHT, "B", "review.pickB", true, mouseX, mouseY, session);
        drawButton(theme, bx + 198, y + 12, 62, BUTTON_HEIGHT, "Rename", "review.rename", true, mouseX, mouseY, session);
        drawButton(theme, bx + 268, y + 12, 58, BUTTON_HEIGHT, "Delete", "review.delete", true, mouseX, mouseY, session);
        return y + rowHeight;
    }

    private int chartRow(UiTheme theme, int x, int y, int width, String title, int[] values, int color) {
        drawRowBase(theme, x, y, width, CHART_HEIGHT + 42, -1, -1);
        drawText(title, x + 14, y + 10, theme.text);
        int max = max(values);
        UiDraw.drawBlockyColumns(x + 14, y + 34, width - 28, CHART_HEIGHT, values, Math.max(1, max), color, theme.pill, 4);
        return y + CHART_HEIGHT + 42;
    }

    private int overlayChartRow(UiTheme theme, int x, int y, int width, String title, int[] first, int[] second) {
        drawRowBase(theme, x, y, width, CHART_HEIGHT + 42, -1, -1);
        drawText(title, x + 14, y + 10, theme.text);
        UiDraw.drawBlockyOverlayColumns(x + 14, y + 34, width - 28, CHART_HEIGHT, first, second,
            Math.max(1, Math.max(max(first), max(second))), theme.success, theme.warning, theme.pill, 4);
        return y + CHART_HEIGHT + 42;
    }

    private void drawRowBase(UiTheme theme, int x, int y, int width, int height, int mouseX, int mouseY) {
        boolean hovered = isInside(mouseX, mouseY, x, y, width, height);
        int fill = hovered ? UiDraw.withAlpha(theme.controlFill, 230) : UiDraw.withAlpha(theme.controlFill, 200);
        UiDraw.drawBorderedRoundedRect(x, y, width, height, UiTheme.CONTROL_RADIUS, fill, theme.controlBorder);
        UiDraw.drawDivider(x + 14, y + height - 1, width - 28, UiDraw.withAlpha(theme.separator, 54));
    }

    private void drawRowText(UiTheme theme, int x, int y, String title, String subtitle, int maxWidth) {
        fontRendererObj.drawString(trimToWidth(title, maxWidth), x + 14, y + 12, theme.text);
        fontRendererObj.drawString(trimToWidth(subtitle == null ? "" : subtitle, maxWidth), x + 14, y + 28, theme.muted);
    }

    private void drawButton(UiTheme theme, int x, int y, int width, int height, String label, String id, boolean enabled,
                            int mouseX, int mouseY) {
        drawButton(theme, x, y, width, height, label, id, enabled, mouseX, mouseY, null);
    }

    private void drawButton(UiTheme theme, int x, int y, int width, int height, String label, String id, boolean enabled,
                            int mouseX, int mouseY, Object payload) {
        boolean hovered = enabled && isInside(mouseX, mouseY, x, y, width, height);
        UiDraw.drawControlSurface(theme, x, y, width, height, UiTheme.CONTROL_RADIUS, hovered);
        drawCenteredText(trimToWidth(label, width - 10), x, y, width, height, enabled ? theme.text : theme.muted);
        if (enabled) {
            addTarget(id, x, y, width, height, payload);
        }
    }

    private void drawSegment(UiTheme theme, int x, int y, int width, int height, String label, String id,
                             boolean selected, int mouseX, int mouseY) {
        boolean hovered = isInside(mouseX, mouseY, x, y, width, height);
        int fill = selected ? UiDraw.withAlpha(theme.accentStrong, 54)
            : hovered ? UiDraw.withAlpha(theme.controlFill, 244) : theme.controlFill;
        int border = selected ? UiDraw.withAlpha(theme.accentStrong, 230)
            : hovered ? UiDraw.withAlpha(theme.text, 34) : theme.controlBorder;
        UiDraw.drawChipSurface(theme, x, y, width, height, UiTheme.CONTROL_RADIUS, fill, border,
            selected ? UiDraw.withAlpha(theme.accentSoft, 46) : 0);
        drawCenteredText(trimToWidth(label, width - 8), x, y, width, height, selected ? theme.text : theme.subtle);
        addTarget(id, x, y, width, height);
    }

    private void drawSwitch(UiTheme theme, int x, int y, boolean checked, boolean hovered) {
        int track = checked ? theme.accentStrong : theme.pill;
        int border = hovered ? UiDraw.withAlpha(theme.text, 45) : UiDraw.withAlpha(theme.fieldBorder, 160);
        UiDraw.drawBorderedRoundedRect(x, y, 42, 21, 11, track, border);
        int knobX = checked ? x + 24 : x + 3;
        UiDraw.drawCircle(knobX + 7, y + 10, 7, theme.text);
    }

    private void drawField(UiTheme theme, int x, int y, int width, int height, String text, int mouseX, int mouseY) {
        UiDraw.drawFieldSurface(theme, x, y, width, height, UiTheme.NAV_RADIUS, false,
            isInside(mouseX, mouseY, x, y, width, height));
        drawSearchGlyph(theme, x + 12, y + 9);
        fontRendererObj.drawString(trimToWidth(text, width - 40), x + 30, y + 11, theme.subtle);
    }

    private void drawChip(UiTheme theme, int x, int y, String text, int color, boolean selected) {
        int width = Math.max(72, fontRendererObj.getStringWidth(text) + 18);
        int fill = selected ? UiDraw.withAlpha(color, 56) : UiDraw.withAlpha(color, 36);
        UiDraw.drawChipSurface(theme, x, y, width, STATUS_CHIP_HEIGHT, STATUS_CHIP_HEIGHT / 2, fill,
            UiDraw.withAlpha(color, 120), 0);
        drawCenteredText(text, x, y, width, STATUS_CHIP_HEIGHT, color);
    }

    private void drawHeaderButton(UiTheme theme, int x, int y, String label, boolean enabled, int mouseX, int mouseY,
                                  String id) {
        drawButton(theme, x, y, 20, 20, label, id, enabled, mouseX, mouseY);
    }

    private void drawBrandMark(UiTheme theme, int x, int y) {
        UiDraw.drawBorderedRoundedRect(x, y, 36, 36, 10, UiDraw.withAlpha(theme.paneFill, 220), theme.paneBorder);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        mc.getTextureManager().bindTexture(BRAND_LOGO);
        drawScaledCustomSizeModalRect(x + 4, y + 4, 0.0F, 0.0F, BRAND_LOGO_TEXTURE_SIZE, BRAND_LOGO_TEXTURE_SIZE,
            28, 28, BRAND_LOGO_TEXTURE_SIZE, BRAND_LOGO_TEXTURE_SIZE);
    }

    private void drawNavIcon(UiTheme theme, int x, int y, int page, boolean active) {
        int color = active ? theme.text : UiDraw.withAlpha(theme.subtle, 185);
        if (page == PAGE_COMPARE) {
            UiDraw.drawRect(x, y + 8, 3, 8, color);
            UiDraw.drawRect(x + 5, y + 4, 3, 12, color);
            UiDraw.drawRect(x + 10, y + 10, 3, 6, color);
            return;
        }
        if (page == PAGE_DEVELOPER) {
            UiDraw.drawBorderedRoundedRect(x, y + 2, 13, 13, 4, UiDraw.withAlpha(color, 20), UiDraw.withAlpha(color, 160));
            UiDraw.drawRect(x + 6, y + 4, 1, 9, color);
            UiDraw.drawRect(x + 3, y + 7, 7, 1, color);
            return;
        }
        UiDraw.drawBorderedRoundedRect(x, y + 2, 13, 13, 4, UiDraw.withAlpha(color, 20), UiDraw.withAlpha(color, 160));
        UiDraw.drawRect(x + 3, y + 5, 7, page == PAGE_SESSIONS ? 6 : 4, color);
        UiDraw.drawRect(x + 3, y + 11, 7, 2, color);
    }

    private void drawSearchGlyph(UiTheme theme, int x, int y) {
        UiDraw.drawRoundedOutline(x, y, 8, 8, 4, UiDraw.withAlpha(theme.muted, 190));
        UiDraw.drawRect(x + 6, y + 7, 4, 1, theme.muted);
        UiDraw.drawRect(x + 7, y + 6, 1, 4, theme.muted);
    }

    private void drawModal(UiTheme theme, int mouseX, int mouseY) {
        int modalHeight = getModalHeight();
        int x = width / 2 - MODAL_WIDTH / 2;
        int y = height / 2 - modalHeight / 2;
        drawRect(0, 0, width, height, UiDraw.withAlpha(0xFF000000, 145));
        UiDraw.drawPaneSurface(theme, x, y, MODAL_WIDTH, modalHeight, 12);
        drawText(getModalTitle(), x + 18, y + 18, theme.text);
        fontRendererObj.drawString(trimToWidth(getModalMessage(), MODAL_WIDTH - 36), x + 18, y + 38, theme.muted);

        if (activeModal == ModalType.START_SESSION || activeModal == ModalType.RENAME_SESSION) {
            ensureModalFields(x, y);
            modalNameField.drawTextBox();
            if (activeModal == ModalType.START_SESSION) {
                modalNoteField.drawTextBox();
            }
        }

        int buttonY = y + modalHeight - 42;
        drawButton(theme, x + MODAL_WIDTH - 188, buttonY, 78, 24, "Cancel", "modal.cancel", true, mouseX, mouseY);
        drawButton(theme, x + MODAL_WIDTH - 98, buttonY, 78, 24, getModalConfirmLabel(), "modal.confirm", true, mouseX, mouseY);
    }

    private void ensureModalFields(int modalX, int modalY) {
        if (modalNameField == null) {
            modalNameField = new GuiTextField(100, fontRendererObj, modalX + 18, modalY + 66, MODAL_WIDTH - 36, 20);
            modalNameField.setMaxStringLength(64);
            modalNameField.setFocused(true);
        } else {
            modalNameField.xPosition = modalX + 18;
            modalNameField.yPosition = modalY + 66;
            modalNameField.width = MODAL_WIDTH - 36;
        }
        if (modalNoteField == null) {
            modalNoteField = new GuiTextField(101, fontRendererObj, modalX + 18, modalY + 94, MODAL_WIDTH - 36, 20);
            modalNoteField.setMaxStringLength(160);
        } else {
            modalNoteField.xPosition = modalX + 18;
            modalNoteField.yPosition = modalY + 94;
            modalNoteField.width = MODAL_WIDTH - 36;
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        if (activeModal != ModalType.NONE) {
            if (modalNameField != null) {
                modalNameField.mouseClicked(mouseX, mouseY, mouseButton);
            }
            if (modalNoteField != null) {
                modalNoteField.mouseClicked(mouseX, mouseY, mouseButton);
            }
            ClickTarget target = findTarget(mouseX, mouseY);
            if (target != null) {
                if ("modal.cancel".equals(target.id)) {
                    closeModal();
                } else if ("modal.confirm".equals(target.id)) {
                    confirmModal();
                }
            }
            return;
        }

        ClickTarget target = findTarget(mouseX, mouseY);
        if (target != null) {
            handleTarget(target, mouseX, mouseY);
            return;
        }

        if (isInside(mouseX, mouseY, getHeaderX(), getHeaderY(), getHeaderWidth(), HEADER_HEIGHT)) {
            dragMode = DragMode.PANEL;
            dragOffsetX = mouseX - getPanelX();
            dragOffsetY = mouseY - getPanelY();
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        updateDrag(mouseX, mouseY);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        dragMode = DragMode.NONE;
        config.save();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (activeModal != ModalType.NONE) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                closeModal();
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                confirmModal();
                return;
            }
            if (keyCode == Keyboard.KEY_TAB) {
                if (modalNameField != null && modalNoteField != null) {
                    boolean nameFocused = modalNameField.isFocused();
                    modalNameField.setFocused(!nameFocused);
                    modalNoteField.setFocused(nameFocused);
                }
                return;
            }
            if (modalNameField != null) {
                modalNameField.textboxKeyTyped(typedChar, keyCode);
            }
            if (modalNoteField != null) {
                modalNoteField.textboxKeyTyped(typedChar, keyCode);
            }
            return;
        }

        if (isCapturingKeybind()) {
            handleCapturedKey(keyCode);
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private void handleTarget(ClickTarget target, int mouseX, int mouseY) {
        String id = target.id;
        if (id.startsWith("nav.")) {
            navigateTo(parseInt(id.substring(4), PAGE_DASHBOARD), true);
        } else if ("history.back".equals(id)) {
            navigateHistory(-1);
        } else if ("history.forward".equals(id)) {
            navigateHistory(1);
        } else if ("shell.close".equals(id)) {
            mc.displayGuiScreen(null);
        } else if (id.startsWith("training.")) {
            handleTrainingTarget(id);
        } else if (id.startsWith("practice.")) {
            handlePracticeTarget(id);
        } else if (id.startsWith("display.") || id.startsWith("dashboard.")) {
            handleDisplayTarget(id, target, mouseX);
        } else if (id.startsWith("session.")) {
            handleSessionTarget(id);
        } else if (id.startsWith("review.") || id.startsWith("reviews.")) {
            handleReviewTarget(id, target);
        } else if (id.startsWith("compare.")) {
            handleCompareTarget(id);
        } else if (id.startsWith("developer.")) {
            handleDeveloperTarget(id, target, mouseX);
        } else if (id.startsWith("keybind.")) {
            handleKeybindTarget(id, target);
        }
        config.save();
    }

    private void handleTrainingTarget(String id) {
        if ("training.mode.off".equals(id)) {
            config.setCoachingMode(ModConfig.CoachingMode.OFF);
        } else if ("training.mode.auto".equals(id)) {
            if (config.isAutoDetectAvailable()) {
                config.setCoachingMode(ModConfig.CoachingMode.AUTO_DETECT);
            } else {
                setStatus("Auto Detect is not available yet.");
            }
        } else if ("training.mode.guided".equals(id)) {
            config.setCoachingMode(ModConfig.CoachingMode.GUIDED);
        } else if ("training.cue".equals(id)) {
            config.setCueSoundEnabled(!config.isCueSoundEnabled());
        } else if ("training.safeMode".equals(id)) {
            if (config.isMultiplayerSafeMode()) {
                openModal(ModalType.ADVANCED_MULTIPLAYER, null);
            } else {
                config.setMultiplayerSafeMode(true);
                setStatus("Server Safe Mode enabled.");
            }
        } else if ("training.variant.straight".equals(id)) {
            config.setGuidedSpeedVariantGroup(ModConfig.GuidedSpeedVariantGroup.STRAIGHT);
        } else if ("training.variant.diagonal".equals(id)) {
            config.setGuidedSpeedVariantGroup(ModConfig.GuidedSpeedVariantGroup.DIAGONAL);
        } else if ("training.mutation.normal".equals(id)) {
            config.setGuidedSpeedMutation(ModConfig.GuidedSpeedMutation.NORMAL);
        } else if ("training.mutation.jump".equals(id)) {
            config.setGuidedSpeedMutation(ModConfig.GuidedSpeedMutation.JUMP);
        } else if ("training.jump.dec".equals(id)) {
            config.setGuidedBlocksBeforeJump(config.getGuidedBlocksBeforeJump() - 1);
        } else if ("training.jump.inc".equals(id)) {
            config.setGuidedBlocksBeforeJump(config.getGuidedBlocksBeforeJump() + 1);
        } else if ("training.diagonalFace".equals(id)) {
            config.toggleGuidedDiagonalFace();
        }
    }

    private void handlePracticeTarget(String id) {
        PracticeHelper.Result result;
        if ("practice.setup".equals(id)) {
            result = practiceHelper.applyPracticeWorldSetup();
        } else if ("practice.blocks".equals(id)) {
            result = practiceHelper.giveBlocks();
        } else if ("practice.day".equals(id)) {
            result = practiceHelper.setTimeDay();
        } else if ("practice.weather".equals(id)) {
            result = practiceHelper.clearWeather();
        } else if ("practice.markStart".equals(id)) {
            result = practiceHelper.markStartPoint();
        } else if ("practice.return".equals(id)) {
            result = practiceHelper.resetToMarkedStart();
        } else if ("practice.reset".equals(id)) {
            result = practiceHelper.resetGuidedDrill();
        } else if ("practice.clearStart".equals(id)) {
            result = practiceHelper.clearMarkedStartPoint();
        } else {
            result = PracticeHelper.Result.failure("Unknown practice action.");
        }
        practiceHelper.showResult(result);
        setStatus(result.message);
    }

    private void handleDisplayTarget(String id, ClickTarget target, int mouseX) {
        if ("dashboard.hud".equals(id) || "display.hud".equals(id)) {
            config.toggleHud();
        } else if ("display.cps".equals(id)) {
            config.setShowCps(!config.showCps());
        } else if ("display.timing".equals(id)) {
            config.setShowTiming(!config.showTiming());
        } else if ("display.blur".equals(id)) {
            config.setBlurEnabled(!config.isBlurEnabled());
        } else if ("display.dragPreview".equals(id)) {
            config.setDragPreviewHintEnabled(!config.isDragPreviewHintEnabled());
        } else if ("display.theme".equals(id)) {
            config.setTheme(config.getTheme().next());
        } else if ("display.panel.reset".equals(id)) {
            config.setPanelWidth(UiTheme.DEFAULT_PANEL_WIDTH);
            config.setPanelHeight(UiTheme.DEFAULT_PANEL_HEIGHT);
            config.setPanelX(0);
            config.setPanelY(0);
            setStatus("BridgeLab panel layout reset.");
        } else if ("display.hudScale.dec".equals(id)) {
            config.setHudScale(config.getHudScale() - SCALE_STEP);
        } else if ("display.hudScale.inc".equals(id)) {
            config.setHudScale(config.getHudScale() + SCALE_STEP);
        } else if ("display.hudScale.drag".equals(id)) {
            dragMode = DragMode.HUD_SCALE;
            setScaleFromMouse(DragMode.HUD_SCALE, target, mouseX);
        }
    }

    private void handleSessionTarget(String id) {
        if ("session.start".equals(id)) {
            openModal(ModalType.START_SESSION, null);
        } else if ("session.stop".equals(id)) {
            SavedSession saved = recorder.stopSession(config);
            recorder.reloadSavedSessions();
            setStatus(saved == null ? "No session data saved." : "Saved " + saved.displayName + ".");
        } else if ("session.clear".equals(id)) {
            recorder.clearSession();
            setStatus("Current session cleared.");
        }
    }

    private void handleReviewTarget(String id, ClickTarget target) {
        if ("reviews.resetAll".equals(id)) {
            openModal(ModalType.RESET_MOD_DATA, null);
            return;
        }
        SavedSession session = target.payload instanceof SavedSession ? (SavedSession) target.payload : null;
        if (session == null) {
            return;
        }
        if ("review.open".equals(id)) {
            selectedReviewId = session.id;
            navigateTo(PAGE_REVIEWS, true);
        } else if ("review.pickA".equals(id)) {
            selectedReviewAId = session.id;
            setStatus("Selected Review A.");
        } else if ("review.pickB".equals(id)) {
            selectedReviewBId = session.id;
            setStatus("Selected Review B.");
        } else if ("review.rename".equals(id)) {
            selectedReviewId = session.id;
            openModal(ModalType.RENAME_SESSION, session);
        } else if ("review.delete".equals(id)) {
            selectedReviewId = session.id;
            openModal(ModalType.DELETE_SESSION, session);
        }
    }

    private void handleCompareTarget(String id) {
        if ("compare.start".equals(id)) {
            compareActive = recorder.findSavedSession(selectedReviewAId) != null
                && recorder.findSavedSession(selectedReviewBId) != null;
            if (!compareActive) {
                setStatus("Pick Review A and Review B first.");
            }
        } else if ("compare.clear".equals(id)) {
            selectedReviewAId = "";
            selectedReviewBId = "";
            compareActive = false;
        } else if ("compare.reload".equals(id)) {
            recorder.reloadSavedSessions();
            compareActive = false;
        }
    }

    private void handleDeveloperTarget(String id, ClickTarget target, int mouseX) {
        if ("developer.enabled".equals(id)) {
            config.setDeveloperModeEnabled(!config.isDeveloperModeEnabled());
        } else if ("developer.debugLogging".equals(id)) {
            config.setDebugLoggingEnabled(!config.isDebugLoggingEnabled());
        } else if ("developer.overlay".equals(id)) {
            config.setDevOverlayEnabled(!config.isDevOverlayEnabled());
        } else if ("developer.scale.dec".equals(id)) {
            config.setDevOverlayScale(config.getDevOverlayScale() - SCALE_STEP);
        } else if ("developer.scale.inc".equals(id)) {
            config.setDevOverlayScale(config.getDevOverlayScale() + SCALE_STEP);
        } else if ("developer.scale.drag".equals(id)) {
            dragMode = DragMode.DEV_OVERLAY_SCALE;
            setScaleFromMouse(DragMode.DEV_OVERLAY_SCALE, target, mouseX);
        } else if ("developer.label.speed".equals(id)) {
            config.setDevCurrentLabel(GroundTruthLabel.SPEED_BRIDGE);
            devRecorder.setCurrentLabel(GroundTruthLabel.SPEED_BRIDGE);
        } else if ("developer.label.one".equals(id)) {
            config.setDevCurrentLabel(GroundTruthLabel.ONE_STACK);
            devRecorder.setCurrentLabel(GroundTruthLabel.ONE_STACK);
        } else if ("developer.startLog".equals(id)) {
            devRecorder.startSession(config.getDevCurrentLabel());
        } else if ("developer.stopLog".equals(id)) {
            devRecorder.stopSession();
        } else if ("developer.resetLogs".equals(id)) {
            setStatus(devRecorder.resetStoredLogs() ? "Dev logs reset." : "No dev logs to reset.");
        }
    }

    private void handleKeybindTarget(String id, ClickTarget target) {
        clearKeybindCapture();
        if ("keybind.open".equals(id)) {
            capturingOpenKey = true;
        } else if ("keybind.preset".equals(id) && target.payload instanceof ModConfig.GuidedPreset) {
            capturingPreset = (ModConfig.GuidedPreset) target.payload;
        } else if ("keybind.preset.clear".equals(id) && target.payload instanceof ModConfig.GuidedPreset) {
            keybinds.setPresetKeyBinding((ModConfig.GuidedPreset) target.payload, Keyboard.KEY_NONE);
        } else if ("keybind.preset.face".equals(id) && target.payload instanceof ModConfig.GuidedPreset) {
            config.toggleGuidedPresetFace((ModConfig.GuidedPreset) target.payload);
        } else if ("keybind.action".equals(id) && target.payload instanceof ModConfig.CoreActionKeybind) {
            capturingAction = (ModConfig.CoreActionKeybind) target.payload;
        } else if ("keybind.action.clear".equals(id) && target.payload instanceof ModConfig.CoreActionKeybind) {
            keybinds.setActionKeyBinding((ModConfig.CoreActionKeybind) target.payload, Keyboard.KEY_NONE);
        }
    }

    private void handleCapturedKey(int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            clearKeybindCapture();
            return;
        }
        int key = keyCode == Keyboard.KEY_BACK || keyCode == Keyboard.KEY_DELETE ? Keyboard.KEY_NONE : keyCode;
        if (capturingOpenKey) {
            keybinds.setOpenPanelKeyBinding(key, true);
        } else if (capturingPreset != null) {
            GhostCoachKeybinds.ReboundBinding rebound = keybinds.setPresetKeyBinding(capturingPreset, key);
            if (rebound != null && !rebound.getDisplayName().isEmpty()) {
                setStatus("Cleared duplicate: " + rebound.getDisplayName());
            }
        } else if (capturingAction != null) {
            GhostCoachKeybinds.ReboundBinding rebound = keybinds.setActionKeyBinding(capturingAction, key);
            if (rebound != null && !rebound.getDisplayName().isEmpty()) {
                setStatus("Cleared duplicate: " + rebound.getDisplayName());
            }
        }
        clearKeybindCapture();
        config.save();
    }

    private void confirmModal() {
        if (activeModal == ModalType.START_SESSION) {
            String name = modalNameField == null ? "" : modalNameField.getText();
            String note = modalNoteField == null ? "" : modalNoteField.getText();
            recorder.startSession(name, note);
            devRecorder.setSessionContextName(recorder.getDisplaySessionName());
            setStatus("Recording started.");
        } else if (activeModal == ModalType.RENAME_SESSION) {
            String name = modalNameField == null ? "" : modalNameField.getText();
            if (recorder.renameSavedSession(modalSessionId, name)) {
                recorder.reloadSavedSessions();
                setStatus("Review renamed.");
            }
        } else if (activeModal == ModalType.DELETE_SESSION) {
            if (recorder.deleteSavedSession(modalSessionId)) {
                recorder.reloadSavedSessions();
                if (modalSessionId.equals(selectedReviewId)) {
                    selectedReviewId = "";
                }
                setStatus("Review deleted.");
            }
        } else if (activeModal == ModalType.RESET_MOD_DATA) {
            config.resetModData();
            recorder.resetAllData();
            devRecorder.resetStoredLogs();
            engine.reset();
            selectedReviewId = "";
            selectedReviewAId = "";
            selectedReviewBId = "";
            compareActive = false;
            setStatus("BridgeLab data reset.");
        } else if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            config.setMultiplayerSafeMode(false);
            setStatus("Server Safe Mode disabled.");
        }
        closeModal();
        config.save();
    }

    private void openModal(ModalType type, SavedSession session) {
        activeModal = type;
        modalSessionId = session == null ? "" : session.id;
        modalNameField = new GuiTextField(100, fontRendererObj, 0, 0, MODAL_WIDTH - 36, 20);
        modalNameField.setMaxStringLength(64);
        modalNameField.setFocused(true);
        modalNoteField = new GuiTextField(101, fontRendererObj, 0, 0, MODAL_WIDTH - 36, 20);
        modalNoteField.setMaxStringLength(160);
        if (type == ModalType.START_SESSION) {
            modalNameField.setText(recorder.suggestSessionName(engine.getState()));
            modalNoteField.setText("");
        } else if (type == ModalType.RENAME_SESSION && session != null) {
            modalNameField.setText(session.displayName == null ? "" : session.displayName);
        }
    }

    private void closeModal() {
        activeModal = ModalType.NONE;
        modalSessionId = "";
        modalNameField = null;
        modalNoteField = null;
    }

    private void updateDrag(int mouseX, int mouseY) {
        if (!Mouse.isButtonDown(0)) {
            return;
        }
        if (dragMode == DragMode.PANEL) {
            config.setPanelX(mouseX - dragOffsetX);
            config.setPanelY(mouseY - dragOffsetY);
        } else if (dragMode == DragMode.HUD_SCALE) {
            config.setHudScale(config.getHudScale());
        } else if (dragMode == DragMode.DEV_OVERLAY_SCALE) {
            config.setDevOverlayScale(config.getDevOverlayScale());
        }
    }

    private void setScaleFromMouse(DragMode mode, ClickTarget target, int mouseX) {
        float ratio = clampFloat((mouseX - target.x) / (float) Math.max(1, target.width), 0.0F, 1.0F);
        float scale = MIN_SCALE + ratio * (MAX_SCALE - MIN_SCALE);
        if (mode == DragMode.HUD_SCALE) {
            config.setHudScale(scale);
        } else if (mode == DragMode.DEV_OVERLAY_SCALE) {
            config.setDevOverlayScale(scale);
        }
    }

    private void navigateTo(int page, boolean record) {
        page = clamp(page, 0, PAGE_COUNT - 1);
        if (record) {
            if (historyIndex < history.size() - 1) {
                history.subList(historyIndex + 1, history.size()).clear();
            }
            if (history.isEmpty() || history.get(history.size() - 1).intValue() != page) {
                history.add(Integer.valueOf(page));
            }
            historyIndex = history.size() - 1;
        }
        currentPage = page;
        config.setLastPanelTab(page);
        clampCurrentScroll();
    }

    private void navigateHistory(int delta) {
        int next = historyIndex + delta;
        if (next < 0 || next >= history.size()) {
            return;
        }
        historyIndex = next;
        currentPage = history.get(historyIndex).intValue();
        config.setLastPanelTab(currentPage);
    }

    private void resetHistory(int page) {
        history.clear();
        history.add(Integer.valueOf(page));
        historyIndex = 0;
    }

    private boolean canNavigateBack() {
        return historyIndex > 0;
    }

    private boolean canNavigateForward() {
        return historyIndex >= 0 && historyIndex < history.size() - 1;
    }

    private void addTarget(String id, int x, int y, int width, int height) {
        addTarget(id, x, y, width, height, null);
    }

    private void addTarget(String id, int x, int y, int width, int height, Object payload) {
        clickTargets.add(new ClickTarget(id, x, y, width, height, payload));
    }

    private ClickTarget findTarget(int x, int y) {
        for (int i = clickTargets.size() - 1; i >= 0; i--) {
            ClickTarget target = clickTargets.get(i);
            if (isInside(x, y, target.x, target.y, target.width, target.height)) {
                return target;
            }
        }
        return null;
    }

    private void clampCurrentScroll() {
        pageScroll[currentPage] = clamp(pageScroll[currentPage], 0, getMaxScroll());
        config.setTabScrollOffset(currentPage, pageScroll[currentPage]);
    }

    private int getMaxScroll() {
        return Math.max(0, pageContentHeight[currentPage] - getViewportHeight());
    }

    private void syncScrollToConfig() {
        for (int i = 0; i < pageScroll.length; i++) {
            config.setTabScrollOffset(i, pageScroll[i]);
        }
    }

    private void drawScrollBar(UiTheme theme) {
        int maxScroll = getMaxScroll();
        if (maxScroll <= 0) {
            return;
        }
        int viewportX = getViewportX();
        int viewportY = getViewportY();
        int viewportHeight = getViewportHeight();
        int x = viewportX + getViewportWidth() + 8;
        int thumbHeight = Math.max(36, viewportHeight * viewportHeight / Math.max(viewportHeight, pageContentHeight[currentPage]));
        int thumbY = viewportY + (viewportHeight - thumbHeight) * pageScroll[currentPage] / maxScroll;
        UiDraw.drawRoundedRect(x, viewportY, 4, viewportHeight, 2, theme.scrollTrack);
        UiDraw.drawRoundedRect(x, thumbY, 4, thumbHeight, 2, theme.scrollThumb);
    }

    private int getPanelWidth() {
        return clamp(config.getPanelWidth(), Math.min(900, Math.max(420, width - 24)), Math.max(420, width - 24));
    }

    private int getPanelHeight() {
        return clamp(config.getPanelHeight(), Math.min(452, Math.max(300, height - 24)), Math.max(300, height - 24));
    }

    private int getPanelX() {
        int panelWidth = getPanelWidth();
        int x = config.getPanelX();
        if (x == 0) {
            x = (width - panelWidth) / 2;
        }
        return clamp(x, 12, Math.max(12, width - panelWidth - 12));
    }

    private int getPanelY() {
        int panelHeight = getPanelHeight();
        int y = config.getPanelY();
        if (y == 0) {
            y = (height - panelHeight) / 2;
        }
        return clamp(y, 12, Math.max(12, height - panelHeight - 12));
    }

    private void clampPanelToScreen() {
        config.setPanelX(getPanelX());
        config.setPanelY(getPanelY());
    }

    private int getHeaderX() {
        return getPanelX() + SIDEBAR_WIDTH + SHELL_PADDING;
    }

    private int getHeaderY() {
        return getPanelY() + 19;
    }

    private int getHeaderWidth() {
        return getPanelWidth() - SIDEBAR_WIDTH - SHELL_PADDING * 2;
    }

    private int getViewportX() {
        return getHeaderX();
    }

    private int getViewportY() {
        return getPanelY() + PAGE_TOP;
    }

    private int getViewportWidth() {
        return getHeaderWidth() - 12;
    }

    private int getViewportHeight() {
        return getPanelY() + getPanelHeight() - getViewportY() - 24;
    }

    private String getPageTitle() {
        return PAGE_LABELS[currentPage];
    }

    private String getPageSubtitle() {
        if (currentPage == PAGE_DASHBOARD) {
            return "Live status and common actions";
        }
        if (currentPage == PAGE_TRAINING) {
            return "Guided drills and practice controls";
        }
        if (currentPage == PAGE_DISPLAY) {
            return "HUD and BridgeLab visual settings";
        }
        if (currentPage == PAGE_SESSIONS) {
            return "Named recordings and recent runs";
        }
        if (currentPage == PAGE_REVIEWS) {
            return "Saved session review tools";
        }
        if (currentPage == PAGE_COMPARE) {
            return "A/B review comparison";
        }
        if (currentPage == PAGE_DEVELOPER) {
            return "Advanced debug and capture tools";
        }
        return "BridgeLab keybinds";
    }

    private String getHeaderContext() {
        if (isCapturingKeybind()) {
            return "Press any key";
        }
        if (statusText != null && !statusText.isEmpty() && Minecraft.getSystemTime() < statusUntilMs) {
            return statusText;
        }
        if (recorder.isRecording()) {
            return "Recording " + recorder.getDisplaySessionName();
        }
        return "Search for settings";
    }

    private String getStatusLabel() {
        if (recorder.isRecording()) {
            return "Recording";
        }
        return config.getCoachingMode().getDisplayName();
    }

    private int getStatusColor(UiTheme theme) {
        if (recorder.isRecording()) {
            return theme.success;
        }
        return getStateColor(theme);
    }

    private int getStateColor(UiTheme theme) {
        DetectionEngine.BridgingState state = engine.getState();
        if (state == DetectionEngine.BridgingState.SPEED_BRIDGE || state == DetectionEngine.BridgingState.ONE_STACK) {
            return theme.success;
        }
        if (state == DetectionEngine.BridgingState.STACK_UP) {
            return theme.hold;
        }
        return theme.muted;
    }

    private String getFooterLine() {
        return "Press " + keybinds.getOpenPanelKeyName();
    }

    private String getPracticeNote() {
        return config.isMultiplayerSafeMode() ? "Server Safe Mode is on" : "Practice commands enabled";
    }

    private String formatMarkedStart() {
        return String.format(Locale.ROOT, "%.1f, %.1f, %.1f",
            config.getMarkedStartX(), config.getMarkedStartY(), config.getMarkedStartZ());
    }

    private String buildCompareSummary(ReviewStats a, ReviewStats b) {
        double paceDelta = a.averagePlacementsPerSecond - b.averagePlacementsPerSecond;
        if (Math.abs(paceDelta) < 0.05D) {
            return "Pace is close. Compare confidence and mode stability.";
        }
        return paceDelta > 0.0D ? "Review A is faster on average." : "Review B is faster on average.";
    }

    private String getModalTitle() {
        if (activeModal == ModalType.START_SESSION) {
            return "Start Recording";
        }
        if (activeModal == ModalType.RENAME_SESSION) {
            return "Rename Review";
        }
        if (activeModal == ModalType.DELETE_SESSION) {
            return "Delete Review";
        }
        if (activeModal == ModalType.RESET_MOD_DATA) {
            return "Reset BridgeLab Data";
        }
        if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            return "Disable Server Safe Mode";
        }
        return "";
    }

    private String getModalMessage() {
        if (activeModal == ModalType.START_SESSION) {
            return "Name this run so it is easy to review later.";
        }
        if (activeModal == ModalType.RENAME_SESSION) {
            return "Choose a new display name for this saved run.";
        }
        if (activeModal == ModalType.DELETE_SESSION) {
            return "This saved run will be removed from disk.";
        }
        if (activeModal == ModalType.RESET_MOD_DATA) {
            return "This clears BridgeLab config, sessions, review picks, and dev logs.";
        }
        if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            return "Practice commands may be unsafe on multiplayer servers.";
        }
        return "";
    }

    private String getModalConfirmLabel() {
        if (activeModal == ModalType.DELETE_SESSION || activeModal == ModalType.RESET_MOD_DATA) {
            return "Delete";
        }
        if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            return "Disable";
        }
        return "Save";
    }

    private int getModalHeight() {
        if (activeModal == ModalType.START_SESSION) {
            return 166;
        }
        if (activeModal == ModalType.RENAME_SESSION) {
            return 136;
        }
        return 126;
    }

    private boolean isCapturingKeybind() {
        return capturingOpenKey || capturingPreset != null || capturingAction != null;
    }

    private boolean isCapturing(String id) {
        return "keybind.open".equals(id) && capturingOpenKey;
    }

    private void clearKeybindCapture() {
        capturingOpenKey = false;
        capturingPreset = null;
        capturingAction = null;
    }

    private void setStatus(String status) {
        statusText = status == null ? "" : status;
        statusUntilMs = Minecraft.getSystemTime() + 3500L;
    }

    private void drawText(String text, int x, int y, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.scale(1.08F, 1.08F, 1.0F);
        fontRendererObj.drawString(text, Math.round(x / 1.08F), Math.round(y / 1.08F), color);
        GlStateManager.popMatrix();
    }

    private void drawCenteredText(String text, int x, int y, int width, int height, int color) {
        int textWidth = fontRendererObj.getStringWidth(text);
        fontRendererObj.drawString(text, x + (width - textWidth) / 2, y + (height - 8) / 2, color);
    }

    private String trimToWidth(String text, int width) {
        String safe = text == null ? "" : text;
        if (fontRendererObj.getStringWidth(safe) <= width) {
            return safe;
        }
        return fontRendererObj.trimStringToWidth(safe, Math.max(4, width - fontRendererObj.getStringWidth(".."))) + "..";
    }

    private String formatDouble(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private String formatPercent(double value) {
        return String.format(Locale.ROOT, "%.0f%%", value);
    }

    private String formatSeconds(double seconds) {
        return String.format(Locale.ROOT, "%.1fs", seconds);
    }

    private int max(int[] values) {
        int max = 0;
        if (values != null) {
            for (int value : values) {
                max = Math.max(max, value);
            }
        }
        return max;
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private boolean isInside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private float clampFloat(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
