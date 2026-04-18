package cxwb.ghostbridgecoach.client;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import cxwb.ghostbridgecoach.GhostBridgeCoach;
import cxwb.ghostbridgecoach.client.ui.Theme;
import cxwb.ghostbridgecoach.client.ui.UiDraw;
import cxwb.ghostbridgecoach.client.ui.UiTheme;
import cxwb.ghostbridgecoach.config.ModConfig;
import cxwb.ghostbridgecoach.features.DevRecorder;
import cxwb.ghostbridgecoach.features.DetectionEngine;
import cxwb.ghostbridgecoach.features.DetectionEngine.BridgingState;
import cxwb.ghostbridgecoach.features.DetectionEngine.PlacementClassification;
import cxwb.ghostbridgecoach.features.GroundTruthLabel;
import cxwb.ghostbridgecoach.features.PracticeHelper;
import cxwb.ghostbridgecoach.features.SessionRecorder;
import cxwb.ghostbridgecoach.features.SessionRecorder.ReviewStats;
import cxwb.ghostbridgecoach.features.SessionRecorder.SavedSession;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Main overlay panel for Ghost Bridge Coach.
 */
public class PanelGui extends GuiScreen {

    private static final int TAB_LIVE = 0;
    private static final int TAB_SESSION = 1;
    private static final int TAB_REVIEWS = 2;
    private static final int TAB_COMPARE = 3;
    private static final int TAB_DEV = 4;
    private static final String[] TAB_LABELS = {"Live", "Session", "Reviews", "Compare", "Dev"};
    private static final int[] PLAYER_TAB_IDS = {TAB_LIVE, TAB_SESSION};
    private static final int[] DEVELOPER_TAB_IDS = {TAB_LIVE, TAB_SESSION, TAB_REVIEWS, TAB_COMPARE, TAB_DEV};

    private static final int HEADER_HEIGHT = 60;
    private static final int TAB_HEIGHT = 24;
    private static final int CONTENT_TOP = 96;
    private static final int CONTENT_BOTTOM = 16;
    private static final int CONTENT_PADDING = 16;
    private static final int CLOSE_SIZE = 16;
    private static final int RESIZE_SIZE = 14;
    private static final int ROW_ACTION_HEIGHT = 20;
    private static final int SESSION_ROW_HEIGHT = 102;
    private static final int SESSION_ROW_BODY_HEIGHT = 56;
    private static final int RESET_ROW_HEIGHT = 92;
    private static final int REVIEWS_HEADER_HEIGHT = 86;
    private static final int LIVE_DISPLAY_CARD_HEIGHT = 266;
    private static final int LIVE_PREVIEW_CARD_HEIGHT = 164;
    private static final int LIVE_REVIEW_CHART_HEIGHT = 56;
    private static final int REVIEW_CHART_HEIGHT = 60;
    private static final int MODAL_WIDTH = 340;
    private static final int PRACTICE_TOOL_COLUMNS = 3;
    private static final int PRACTICE_TOOL_BUTTON_HEIGHT = 22;
    private static final int PRACTICE_TOOL_BUTTON_GAP = 6;
    private static final int PRACTICE_TOOL_BUTTON_TOP = 28;
    private static final float MIN_SCALE = 0.75F;
    private static final float MAX_SCALE = 1.50F;
    private static final float MIN_HUD_SCALE = 0.75F;
    private static final float MAX_HUD_SCALE = 1.50F;
    private static final int MIN_SEGMENT_SECONDS = 1;
    private static final int MAX_SEGMENT_SECONDS = 8;
    private static final float SCALE_STEP = 0.05F;
    private static final int CHART_COLUMN_GAP = 1;
    private static final int CHART_TILE_SIZE = 4;
    private static final int TIMELINE_MIN_WINDOW_BUCKETS = 14;
    private static final int TIMELINE_MAX_WINDOW_BUCKETS = 28;
    private static final int KEYBIND_BUTTON_HEIGHT = 22;
    private static final int KEYBIND_BUTTON_GAP = 6;
    private static final int KEYBIND_FACE_BUTTON_WIDTH = 54;
    private static final int KEYBIND_CLEAR_BUTTON_WIDTH = 18;
    private static final int KEYBIND_GROUP_GAP = 10;
    private static final int UI_EDITOR_SCALE_BUTTON_SIZE = 16;
    private static final int UI_EDITOR_SCALE_LABEL_WIDTH = 34;
    private static final int UI_EDITOR_SCALE_CONTROL_GAP = 4;
    private static final int UI_EDITOR_MARGIN = 8;
    private static final int UI_EDITOR_SNAP_DISTANCE = 12;
    private static final int UI_EDITOR_GRID_SIZE = 8;
    private static final ModConfig.GuidedPreset[] STRAIGHT_PRESET_LAYOUT = {
        ModConfig.GuidedPreset.STRAIGHT_NORMAL,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_0,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_1,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_2,
        ModConfig.GuidedPreset.STRAIGHT_JUMP_3
    };
    private static final ModConfig.GuidedPreset[] DIAGONAL_PRESET_LAYOUT = {
        ModConfig.GuidedPreset.DIAGONAL_NORMAL,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_0,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_1,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_2,
        ModConfig.GuidedPreset.DIAGONAL_JUMP_3
    };
    private static final ModConfig.CoreActionKeybind[] CORE_ACTION_LAYOUT = {
        ModConfig.CoreActionKeybind.MARK_START,
        ModConfig.CoreActionKeybind.RESET_DRILL,
        ModConfig.CoreActionKeybind.RETURN_TO_START
    };

    private final DetectionEngine engine;
    private final SessionRecorder recorder;
    private final DevRecorder devRecorder;
    private final ModConfig config;
    private final GhostCoachKeybinds keybinds;
    private final LiveHudRenderer hudRenderer;
    private final PracticeHelper practiceHelper;
    private final BlurController blurController;

    private final int[] tabScroll = new int[TAB_LABELS.length];
    private final int[] tabContentHeights = new int[TAB_LABELS.length];

    private int currentTab = TAB_LIVE;
    private DragMode dragMode = DragMode.NONE;
    private int dragOffsetX;
    private int dragOffsetY;
    private int resizeStartMouseX;
    private int resizeStartMouseY;
    private int resizeStartWidth;
    private int resizeStartHeight;
    private int segmentSliderX;
    private int segmentSliderY;
    private int segmentSliderWidth;

    private String selectedReviewId = "";
    private String openedReviewId = "";
    private String selectedReviewAId = "";
    private String selectedReviewBId = "";
    private boolean compareActive;
    private boolean lightweightFrame;
    private int liveSelectionStartBucket = -1;
    private int liveSelectionEndBucket = -1;
    private int liveTimelineOffset;
    private String reviewSelectionSessionId = "";
    private int reviewSelectionStartBucket = -1;
    private int reviewSelectionEndBucket = -1;
    private int reviewTimelineOffset;
    private boolean capturingOpenPanelKeybind;
    private ModConfig.GuidedPreset capturingPresetKeybind;
    private ModConfig.CoreActionKeybind capturingActionKeybind;
    private boolean editUiMode;
    private String keybindStatusText = "";
    private int uiEditorSnapGuideX = Integer.MIN_VALUE;
    private int uiEditorSnapGuideY = Integer.MIN_VALUE;

    private ModalType activeModal = ModalType.NONE;
    private String modalSessionId = "";
    private GuiTextField modalNameField;
    private GuiTextField modalNoteField;
    private final Map<String, WrappedTextBlock> wrappedTextCache = new LinkedHashMap<String, WrappedTextBlock>(96, 0.75F, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, WrappedTextBlock> eldest) {
            return size() > 96;
        }
    };

    private enum DragMode {
        NONE,
        PANEL,
        RESIZE,
        CONTENT_SCALE,
        HUD_SCALE,
        DEV_OVERLAY_SCALE,
        HUD_EDIT,
        DEV_OVERLAY_EDIT,
        REVIEW_SEGMENT_SIZE,
        LIVE_GRAPH_SELECTION,
        REVIEW_GRAPH_SELECTION
    }

    private enum ModalType {
        NONE,
        START_SESSION,
        RENAME_SESSION,
        DELETE_SESSION,
        RESET_MOD_DATA,
        ADVANCED_MULTIPLAYER
    }

    private static final class WrappedTextBlock {
        private final List<String> lines;
        private final int height;

        private WrappedTextBlock(List<String> lines, int height) {
            this.lines = lines;
            this.height = height;
        }
    }

    private static final class SliderGeometry {
        private final int trackX;
        private final int trackY;
        private final int trackWidth;
        private final int valueX;
        private final int minusX;
        private final int plusX;
        private final int buttonY;

        private SliderGeometry(int trackX, int trackY, int trackWidth, int valueX, int minusX, int plusX, int buttonY) {
            this.trackX = trackX;
            this.trackY = trackY;
            this.trackWidth = trackWidth;
            this.valueX = valueX;
            this.minusX = minusX;
            this.plusX = plusX;
            this.buttonY = buttonY;
        }
    }

    private static final class ChartGeometry {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final int innerX;
        private final int innerY;
        private final int innerWidth;
        private final int innerHeight;

        private ChartGeometry(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.innerX = x + 4;
            this.innerY = y + 4;
            this.innerWidth = Math.max(8, width - 8);
            this.innerHeight = Math.max(8, height - 8);
        }
    }

    private static final class SeriesColumnGeometry {
        private final int columnWidth;
        private final int stepWidth;
        private final int usedWidth;

        private SeriesColumnGeometry(int columnWidth, int stepWidth, int usedWidth) {
            this.columnWidth = columnWidth;
            this.stepWidth = stepWidth;
            this.usedWidth = usedWidth;
        }
    }

    private static final class SelectionRange {
        private final long startMs;
        private final long endMs;
        private final int startBucket;
        private final int endBucket;

        private SelectionRange(long startMs, long endMs, int startBucket, int endBucket) {
            this.startMs = startMs;
            this.endMs = endMs;
            this.startBucket = startBucket;
            this.endBucket = endBucket;
        }
    }

    private static final class SegmentInsights {
        private final SessionRecorder.SessionSegment fastestSegment;
        private final SessionRecorder.SessionSegment noisiestSegment;

        private SegmentInsights(SessionRecorder.SessionSegment fastestSegment, SessionRecorder.SessionSegment noisiestSegment) {
            this.fastestSegment = fastestSegment;
            this.noisiestSegment = noisiestSegment;
        }
    }

    public PanelGui(DetectionEngine engine, SessionRecorder recorder, DevRecorder devRecorder,
                    ModConfig config, GhostCoachKeybinds keybinds) {
        this.engine = engine;
        this.recorder = recorder;
        this.devRecorder = devRecorder;
        this.config = config;
        this.keybinds = keybinds;
        this.hudRenderer = new LiveHudRenderer(engine, config);
        this.practiceHelper = new PracticeHelper(config, engine);
        this.blurController = new BlurController();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        recorder.reloadSavedSessions();
        currentTab = clamp(config.getLastPanelTab(), 0, TAB_LABELS.length - 1);
        ensureCurrentTabVisible();
        restoreTabScrollFromConfig();
        ensurePanelPosition();
        closeModal();
        clearKeybindCapture();
        reconcileReviewSelections();
        clampPanelToScreen();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        blurController.disable();
        dragMode = DragMode.NONE;
        closeModal();
        clearKeybindCapture();
        editUiMode = false;
        syncTabScrollToConfig();
        config.save();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (activeModal != ModalType.NONE) {
            return;
        }

        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }

        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (!isInsideScaledRect(mouseX, mouseY, getViewportX(), getViewportY(), getViewportWidth(), getViewportHeight())) {
            return;
        }

        int maxScroll = Math.max(0, tabContentHeights[currentTab] - getViewportHeight());
        if (maxScroll <= 0) {
            tabScroll[currentTab] = 0;
            config.setTabScrollOffset(currentTab, 0);
            return;
        }

        tabScroll[currentTab] = clamp(tabScroll[currentTab] + (wheel > 0 ? -24 : 24), 0, maxScroll);
        config.setTabScrollOffset(currentTab, tabScroll[currentTab]);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        practiceHelper.syncWorldContext();
        updateActiveDrag(mouseX, mouseY);
        clampPanelToScreen();

        UiTheme theme = UiTheme.resolve(config.getTheme());
        lightweightFrame = dragMode == DragMode.PANEL || dragMode == DragMode.RESIZE;
        syncBlur(theme);
        if (lightweightFrame) {
            drawRect(0, 0, width, height, UiDraw.withAlpha(theme.overlay, 220));
        } else {
            drawGradientRect(0, 0, width, height, theme.overlay, UiDraw.withAlpha(0xFF000000, 180));
        }

        int panelX = getPanelScreenX();
        int panelY = getPanelScreenY();
        int panelWidth = getEffectivePanelWidth();
        int panelHeight = getEffectivePanelHeight();
        float contentScale = getContentScale();
        int uiWidth = getUiWidth();
        int uiHeight = getUiHeight();
        int uiMouseX = toUiX(mouseX);
        int uiMouseY = toUiY(mouseY);

        if (lightweightFrame) {
            UiDraw.drawRoundedRect(panelX, panelY, panelWidth, panelHeight, UiTheme.PANEL_RADIUS, theme.panelFill);
            UiDraw.drawRectOutline(panelX, panelY, panelWidth, panelHeight, 1, theme.panelBorder);
        } else {
            UiDraw.drawPanelSurface(theme, panelX, panelY, panelWidth, panelHeight, UiTheme.PANEL_RADIUS);
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate(panelX, panelY, 0.0F);
        GlStateManager.scale(contentScale, contentScale, 1.0F);

        if (lightweightFrame) {
            drawLightweightPreview(theme, uiWidth, uiHeight);
        } else {
            drawHeader(theme, uiWidth, uiMouseX, uiMouseY);
            drawTabs(theme, uiWidth, uiMouseX, uiMouseY);

            int viewportX = getViewportX();
            int viewportY = getViewportY();
            int viewportWidth = getViewportWidth();
            int viewportHeight = getViewportHeight();
            int contentY = viewportY - tabScroll[currentTab];
            UiDraw.beginScaledScissor(mc, panelX, panelY, viewportX, viewportY, viewportWidth, viewportHeight, contentScale);
            int contentHeight = drawCurrentTab(theme, viewportX, contentY, viewportWidth, uiMouseX, uiMouseY);
            UiDraw.endScissor();

            tabContentHeights[currentTab] = contentHeight;
            clampScroll(currentTab);
            drawScrollBar(theme, viewportX, viewportY, viewportWidth, viewportHeight);
        }
        drawResizeHandle(theme, uiWidth, uiHeight, uiMouseX, uiMouseY);

        if (!lightweightFrame && activeModal != ModalType.NONE) {
            drawModal(theme, uiWidth, uiHeight, uiMouseX, uiMouseY);
        }

        GlStateManager.popMatrix();

        if (editUiMode && activeModal == ModalType.NONE) {
            drawUiEditorOverlay(theme, mouseX, mouseY);
        }
    }

    private int drawCurrentTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        ensureCurrentTabVisible();
        if (currentTab == TAB_LIVE) {
            return drawLiveTab(theme, x, y, width, mouseX, mouseY);
        }
        if (currentTab == TAB_SESSION) {
            return drawSessionTab(theme, x, y, width, mouseX, mouseY);
        }
        if (currentTab == TAB_REVIEWS) {
            return drawReviewsTab(theme, x, y, width, mouseX, mouseY);
        }
        if (currentTab == TAB_COMPARE) {
            return drawCompareTab(theme, x, y, width, mouseX, mouseY);
        }
        return drawDevTab(theme, x, y, width, mouseX, mouseY);
    }

    private void drawLightweightPreview(UiTheme theme, int uiWidth, int uiHeight) {
        int shellX = 16;
        int shellY = 18;
        int shellWidth = Math.max(180, uiWidth - 32);
        int shellHeight = Math.min(108, Math.max(84, uiHeight - 36));
        String action = dragMode == DragMode.RESIZE ? "Resizing panel" : "Moving panel";
        String detail = dragMode == DragMode.RESIZE || !config.isDragPreviewHintEnabled()
            ? getEffectivePanelWidth() + " x " + getEffectivePanelHeight()
            : "Release to resume the full interface";
        UiDraw.drawRoundedRect(shellX, shellY, shellWidth, shellHeight, 10, theme.cardFill);
        UiDraw.drawRectOutline(shellX, shellY, shellWidth, shellHeight, 1, theme.cardBorder);
        fontRendererObj.drawString("BridgeLab", shellX + 14, shellY + 12, theme.text);
        UiDraw.drawRoundedRect(shellX + 14, shellY + 24, fontRendererObj.getStringWidth("BridgeLab") + 4, 3, 2,
            UiDraw.withAlpha(theme.accentStrong, 110));
        fontRendererObj.drawString(TAB_LABELS[currentTab], shellX + 14, shellY + 34, theme.accentStrong);
        fontRendererObj.drawString(action, shellX + 14, shellY + 50, theme.text);
        fontRendererObj.drawString(detail, shellX + 14, shellY + 66, theme.subtle);
        UiDraw.drawRoundedRect(shellX + 14, shellY + shellHeight - 24, shellWidth - 28, 10, 5, theme.graphBackdrop);
    }

    private int getSessionOverviewHeight(int width) {
        String note = recorder.getCurrentSessionNote();
        if (note == null || note.isEmpty()) {
            return 104;
        }
        return Math.max(118, 100 + getWrappedHeight("Note: " + note, width - 28));
    }

    private int getLivePanelOpenCardHeight(int width) {
        return Math.max(100, 54 + getWrappedHeight(
            "Live coaching stays reduced while the menu is open. Use this tab to adjust settings, then close the panel to judge real movement.",
            width - 28) + 24);
    }

    private int getLiveDisplayCardY(int width) {
        return getLivePanelOpenCardHeight(width) + UiTheme.SECTION_GAP;
    }

    private int getLiveDisplayCardHeight(int width) {
        return LIVE_DISPLAY_CARD_HEIGHT;
    }

    private int getLivePreviewCardY(int width) {
        return getLiveDisplayCardY(width) + getLiveDisplayCardHeight(width) + UiTheme.SECTION_GAP;
    }

    private int getLivePreviewCardHeight(int width) {
        return LIVE_PREVIEW_CARD_HEIGHT;
    }

    private int getLiveWorldToolsCardY(int width) {
        return getLivePreviewCardY(width) + getLivePreviewCardHeight(width) + UiTheme.SECTION_GAP;
    }

    private int getLiveReviewHeight(int width) {
        String selectionText = hasLiveSelection()
            ? "Selected range: " + formatSelectionRange(getLiveSelectionRange(), recorder.getCurrentSessionStartMs())
            : "Drag across the graph to trim or remove part of this live session.";
        return 282
            + getWrappedHeight(selectionText, width - 28)
            + getWrappedHeight(recorder.getArchiveStatusText(), width - 28);
    }

    private int getReviewDetailHeight(int width, SavedSession session) {
        if (session == null) {
            return 408;
        }
        String selectionText = hasReviewSelection(session.id)
            ? "Selected range: " + formatSelectionRange(getReviewSelectionRange(session.id), session.sessionStartMs)
            : "Drag across the graph to trim or remove part of this saved review.";
        String narrative = buildReviewNarrative(session, recorder.getReviewStats(session));
        String insightText = buildSegmentInsightText(recorder.getSavedSegments(session, config.getReviewSegmentSeconds()),
            session.sessionStartMs);
        int height = 416;
        if (session.notes != null && !session.notes.isEmpty()) {
            height += getWrappedHeight("Note: " + session.notes, width - 28) + 8;
        }
        height += getWrappedHeight(selectionText, width - 28) + 30;
        height += getWrappedHeight(narrative, width - 28) + 10;
        height += getWrappedHeight(insightText, width - 28) + 16;
        return height;
    }

    private int getModalHeight() {
        if (activeModal == ModalType.START_SESSION) {
            return 196;
        }
        if (activeModal == ModalType.RESET_MOD_DATA) {
            return 156;
        }
        if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            return 156;
        }
        if (activeModal == ModalType.RENAME_SESSION) {
            return 140;
        }
        return 126;
    }

    private void drawHeader(UiTheme theme, int uiWidth, int mouseX, int mouseY) {
        UiDraw.drawSoftCardSurface(theme, 12, 10, uiWidth - 24, 44, UiTheme.CARD_RADIUS);
        UiDraw.drawRoundedRect(22, 18, 26, 26, 8, UiDraw.withAlpha(theme.accentStrong, 46));
        UiDraw.drawRoundedRect(30, 25, 10, 12, 4, theme.accentStrong);
        fontRendererObj.drawString("BridgeLab", 58, 16, theme.text);
        fontRendererObj.drawString("Train. Analyze. Improve.  cxwb", 58, 30, theme.subtle);

        int badgeX = uiWidth - 214;
        int badgeColor = recorder.isRecording() ? theme.success : getStateColor(theme, engine.getState());
        String badgeText = recorder.isRecording()
            ? "Recording"
            : DetectionEngine.getStateDisplayName(engine.getState());
        drawStatusChip(theme, badgeX, 21, 76, 18, trimToWidth(badgeText, 66), badgeColor, false);

        drawThemePill(theme, uiWidth - 138, 21, 52, Theme.GLASS, mouseX, mouseY);
        drawThemePill(theme, uiWidth - 82, 21, 48, Theme.MINECRAFT, mouseX, mouseY);
        drawCloseButton(theme, uiWidth, mouseX, mouseY);
    }

    private void drawTabs(UiTheme theme, int uiWidth, int mouseX, int mouseY) {
        int[] visibleTabs = getVisibleTabs();
        int tabY = 64;
        int gap = 8;
        int tabWidth = (uiWidth - CONTENT_PADDING * 2 - gap * (visibleTabs.length - 1)) / visibleTabs.length;
        int startX = CONTENT_PADDING;

        for (int index = 0; index < visibleTabs.length; index++) {
            int tabId = visibleTabs[index];
            int tabX = startX + index * (tabWidth + gap);
            boolean active = tabId == currentTab;
            boolean hovered = isInside(mouseX, mouseY, tabX, tabY, tabWidth, TAB_HEIGHT);
            int fill = active ? theme.accentFill : hovered ? theme.tabHover : theme.tabIdle;
            UiDraw.drawRoundedRect(tabX, tabY, tabWidth, TAB_HEIGHT, 8, fill);
            UiDraw.drawRectOutline(tabX, tabY, tabWidth, TAB_HEIGHT, 1, active ? theme.accentStrong : theme.cardBorder);
            drawCenteredString(TAB_LABELS[tabId], tabX + tabWidth / 2, tabY + 7, active ? theme.text : theme.subtle);
        }
    }

    private int drawLiveTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        if (!isDeveloperMode()) {
            return drawPlayerLiveTab(theme, x, y, width, mouseX, mouseY);
        }
        int startY = y;
        int cursorY = y;
        DetectionEngine.DebugSnapshot debug = engine.getLastDebugSnapshot();
        int panelOpenBodyHeight = getWrappedHeight(
            "Live coaching stays reduced while the menu is open. Use this tab to adjust settings, then close the panel to judge real movement.",
            width - 28);
        int panelOpenCardHeight = Math.max(100, 54 + panelOpenBodyHeight + 24);
        int classifierY = cursorY + 34 + panelOpenBodyHeight + 12;

        drawCard(theme, x, cursorY, width, panelOpenCardHeight, "Panel Open");
        drawWrappedText("Live coaching stays reduced while the menu is open. Use this tab to adjust settings, then close the panel to judge real movement.",
            x + 14, cursorY + 30, width - 28, theme.text);
        drawStatPair(theme, x + 14, classifierY, width - 28, "Classifier",
            DetectionEngine.getModeDisplayName(debug.state), getStateColor(theme, engine.getState()));
        cursorY += panelOpenCardHeight + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, getLiveDisplayCardHeight(width), "Display");
        drawStatPair(theme, x + 14, cursorY + 28, width - 28, "Theme",
            config.getTheme() == Theme.GLASS ? "BridgeLab" : "Classic", theme.text);
        drawToggle(theme, x + 14, cursorY + 50, width - 28, "HUD", config.isHudEnabled(), mouseX, mouseY);
        drawToggle(theme, x + 14, cursorY + 70, width - 28, "Dev Overlay", config.isDevOverlayEnabled(), mouseX, mouseY);
        drawToggle(theme, x + 14, cursorY + 90, width - 28, "Blur", config.isBlurEnabled(), mouseX, mouseY);
        drawToggle(theme, x + 14, cursorY + 110, width - 28, "Drag Preview Hint", config.isDragPreviewHintEnabled(), mouseX, mouseY);
        drawToggle(theme, x + 14, cursorY + 130, width - 28, getDeveloperModeLabel(), config.isDeveloperModeEnabled(), mouseX, mouseY);
        fontRendererObj.drawString("Panel Size", x + 14, cursorY + 156, theme.subtle);
        drawButton(theme, x + 88, cursorY + 152, 22, 18, "-", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 114, cursorY + 152, 54, 18, "Reset", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 172, cursorY + 152, 22, 18, "+", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        fontRendererObj.drawString(getEffectivePanelWidth() + " x " + getEffectivePanelHeight(), x + 200, cursorY + 158, theme.text);
        SliderGeometry contentScaleGeometry = getSliderGeometry(x + 14, cursorY + 180, width - 28);
        drawSlider(theme, x + 14, cursorY + 180, width - 28, "Panel Scale", config.getContentScale(), MIN_SCALE, MAX_SCALE);
        drawButton(theme, contentScaleGeometry.minusX, contentScaleGeometry.buttonY, 18, 18, "-", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, contentScaleGeometry.plusX, contentScaleGeometry.buttonY, 18, 18, "+", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        SliderGeometry hudScaleGeometry = getSliderGeometry(x + 14, cursorY + 202, width - 28);
        drawSlider(theme, x + 14, cursorY + 202, width - 28, "HUD Scale", config.getHudScale(), MIN_HUD_SCALE, MAX_HUD_SCALE);
        drawButton(theme, hudScaleGeometry.minusX, hudScaleGeometry.buttonY, 18, 18, "-", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, hudScaleGeometry.plusX, hudScaleGeometry.buttonY, 18, 18, "+", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        SliderGeometry devOverlayScaleGeometry = getSliderGeometry(x + 14, cursorY + 224, width - 28);
        drawSlider(theme, x + 14, cursorY + 224, width - 28, "Dev Overlay Scale",
            config.getDevOverlayScale(), MIN_HUD_SCALE, MAX_HUD_SCALE);
        drawButton(theme, devOverlayScaleGeometry.minusX, devOverlayScaleGeometry.buttonY, 18, 18, "-",
            ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, devOverlayScaleGeometry.plusX, devOverlayScaleGeometry.buttonY, 18, 18, "+",
            ButtonStyle.SECONDARY, mouseX, mouseY, true);
        cursorY += getLiveDisplayCardHeight(width) + UiTheme.SECTION_GAP;

        drawScalePreviewCard(theme, x, cursorY, width);
        cursorY += getLivePreviewCardHeight(width) + UiTheme.SECTION_GAP;

        drawTrainingModeCard(theme, x, cursorY, width, mouseX, mouseY);
        cursorY += getTrainingModeCardHeight(width) + UiTheme.SECTION_GAP;

        drawKeybindsCard(theme, x, cursorY, width, mouseX, mouseY);
        cursorY += getKeybindsCardHeight(width) + UiTheme.SECTION_GAP;

        int toolButtonWidth = getPracticeToolButtonWidth(width);
        boolean singleplayerPracticeAvailable = isSingleplayerPracticeAvailable();
        boolean practiceActionsAvailable = isPracticeStartActionAvailable();
        drawCard(theme, x, cursorY, width, 146, "Quick World Tools");
        drawButton(theme, x + getPracticeToolButtonX(width, 0), cursorY + getPracticeToolButtonY(0), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "World Setup", ButtonStyle.PRIMARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 1), cursorY + getPracticeToolButtonY(0), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Day", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 2), cursorY + getPracticeToolButtonY(0), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Clear", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 0), cursorY + getPracticeToolButtonY(1), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Peaceful", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 1), cursorY + getPracticeToolButtonY(1), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Give Blocks", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 2), cursorY + getPracticeToolButtonY(1), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Refill Hotbar", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 0), cursorY + getPracticeToolButtonY(2), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Mark Start", ButtonStyle.SECONDARY, mouseX, mouseY, practiceActionsAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 1), cursorY + getPracticeToolButtonY(2), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Return Start", ButtonStyle.SECONDARY, mouseX, mouseY,
            isPracticeReturnActionAvailable());
        drawButton(theme, x + getPracticeToolButtonX(width, 2), cursorY + getPracticeToolButtonY(2), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Reset Drill", ButtonStyle.DANGER, mouseX, mouseY,
            isPracticeResetActionAvailable());
        drawWrappedText(getPracticeToolsNoteText(), x + 14, cursorY + 108, width - 28, theme.muted);
        drawPracticeSafeModeTooltip(theme, mouseX, mouseY, width, cursorY);
        cursorY += 146 + UiTheme.SECTION_GAP;

        String hint = engine.getHintText();
        int hintHeight = Math.max(74, 34 + getWrappedHeight(hint, width - 28));
        drawCard(theme, x, cursorY, width, hintHeight, "Coach Hint");
        drawWrappedText(hint, x + 14, cursorY + 30, width - 28, theme.text);
        cursorY += hintHeight;

        return cursorY - startY;
    }

    private int drawSessionTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        if (!isDeveloperMode()) {
            return drawPlayerSessionTab(theme, x, y, width, mouseX, mouseY);
        }
        int startY = y;
        int cursorY = y;
        int currentSessionHeight = getSessionOverviewHeight(width);

        drawCard(theme, x, cursorY, width, currentSessionHeight, "Current Session");
        drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Name", recorder.getDisplaySessionName(), theme.text);
        drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Status",
            recorder.isRecording() ? "Recording live placements" : "Idle", recorder.isRecording() ? theme.success : theme.subtle);
        drawStatPair(theme, x + 14, cursorY + 62, width - 28, "Duration", formatDuration(recorder.getDuration()), theme.text);
        drawStatPair(theme, x + 14, cursorY + 78, width - 28, "Placements", Integer.toString(recorder.getPlacementCount()), theme.text);
        if (!recorder.getCurrentSessionNote().isEmpty()) {
            drawWrappedText("Note: " + recorder.getCurrentSessionNote(), x + 14, cursorY + 92, width - 28, theme.muted);
        }
        cursorY += currentSessionHeight + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 96, "Recording");
        drawButton(theme, x + 14, cursorY + 28, 118, 22, "Start Recording", ButtonStyle.PRIMARY, mouseX, mouseY, !recorder.isRecording());
        drawButton(theme, x + 138, cursorY + 28, 92, 22, "Stop", ButtonStyle.SECONDARY, mouseX, mouseY, recorder.isRecording());
        drawButton(theme, x + 236, cursorY + 28, 92, 22, "Clear Live", ButtonStyle.DANGER, mouseX, mouseY, recorder.hasData() || recorder.isRecording());
        drawWrappedText("Recording now asks for a session name first and completed runs auto-save on stop.",
            x + 14, cursorY + 58, width - 28, theme.muted);
        cursorY += 96 + UiTheme.SECTION_GAP;

        if (recorder.hasData()) {
            ReviewStats stats = recorder.getReviewStats();
            int segmentSeconds = config.getReviewSegmentSeconds();
            List<SessionRecorder.SessionSegment> segments = recorder.getCurrentSegments(segmentSeconds);
            int liveReviewHeight = getLiveReviewHeight(width);
            ChartGeometry chart = getLiveReviewChartGeometry(x, cursorY, width);
            int[] paceSeries = recorder.getCurrentPlacementsPerSecondSeries(segmentSeconds);
            int[] modeSeries = recorder.getCurrentDominantModeSeries(segmentSeconds);
            liveTimelineOffset = clampTimelineOffset(liveTimelineOffset, paceSeries.length, width - 28);
            int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, paceSeries.length), width - 28);
            SelectionRange selection = getLiveSelectionRange();
            String selectionText = selection == null
                ? "Drag across the graph to trim or remove part of this live session."
                : "Selected range: " + formatSelectionRange(selection, recorder.getCurrentSessionStartMs());
            int selectionTextY = chart.y + chart.height + 38;
            int editButtonY = selectionTextY + getWrappedHeight(selectionText, width - 28) + 6;

            drawCard(theme, x, cursorY, width, liveReviewHeight, "Live Review");
            drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Summary", stats.summaryTag, theme.accentStrong);
            drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Average", String.format(Locale.US, "%.1f placements/s", stats.averagePlacementsPerSecond), theme.text);
            drawStatPair(theme, x + 14, cursorY + 62, width - 28, "Distribution",
                String.format(Locale.US, "Speed %.0f%%  One %.0f%%  Idle %.0f%%",
                    stats.getSpeedBridgePercent(), stats.getOneStackPercent(), stats.getIdlePercent()), theme.subtle);
            drawStatPair(theme, x + 14, cursorY + 78, width - 28, "Segments",
                segments.size() + " x " + segmentSeconds + "s buckets", theme.subtle);
            drawTimelineNavigator(theme, x + 14, cursorY + 94, width - 28, mouseX, mouseY, liveTimelineOffset, paceSeries.length);
            drawSegmentSlider(theme, x + 14, cursorY + 118, width - 28);
            setSegmentSliderAnchor(x + 14, cursorY + 118, width - 28);
            drawSelectableSeriesChart(theme, chart.x, chart.y, chart.width, chart.height,
                paceSeries, theme.accentStrong, theme.pill,
                liveSelectionStartBucket, liveSelectionEndBucket, liveTimelineOffset, visibleBuckets);
            fontRendererObj.drawString("Mode Timeline", x + 14, chart.y + chart.height + 12, theme.subtle);
            drawModeTimeline(theme, x + 14, chart.y + chart.height + 22, width - 28, 14, modeSeries,
                liveTimelineOffset, visibleBuckets);
            drawWrappedText(selectionText, x + 14, selectionTextY, width - 28, selection == null ? theme.muted : theme.text);
            drawButton(theme, x + 14, editButtonY, 94, 18, "Delete Range", ButtonStyle.DANGER, mouseX, mouseY, selection != null);
            drawButton(theme, x + 114, editButtonY, 88, 18, "Keep Range", ButtonStyle.PRIMARY, mouseX, mouseY, selection != null);
            drawButton(theme, x + 208, editButtonY, 64, 18, "Clear", ButtonStyle.SECONDARY, mouseX, mouseY, selection != null);
            drawWrappedText(recorder.getArchiveStatusText(), x + 14, editButtonY + 24, width - 28, theme.muted);
            cursorY += liveReviewHeight;
        } else {
            drawCard(theme, x, cursorY, width, 72, "Session Notes");
            drawWrappedText("Choose Start Recording to name a new session. Canceling the modal keeps recording off.",
                x + 14, cursorY + 30, width - 28, theme.muted);
            cursorY += 72;
        }

        return cursorY - startY;
    }

    private int drawPlayerLiveTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int startY = y;
        int cursorY = y;
        String coachStatus = engine.getCoachStatusText();
        String coachTarget = engine.getCoachTargetText();
        String coachLegend = "Green ghost = current next block. Blue ghost = later in the set. Amber = wait. Red = blocked.";
        int coachBodyHeight = getWrappedHeight(coachStatus, width - 28)
            + getWrappedHeight(coachTarget, width - 28)
            + getWrappedHeight(coachLegend, width - 28);
        int coachCardHeight = Math.max(150, 78 + coachBodyHeight);

        drawCard(theme, x, cursorY, width, coachCardHeight, "Live Coach");
        drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Mode",
            config.getCoachingMode().getDisplayName(), theme.text);
        drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Guide", engine.getCoachPatternText(), theme.text);
        drawStatPair(theme, x + 14, cursorY + 62, width - 28, "Visible",
            DetectionEngine.getStateDisplayName(engine.getState()), getStateColor(theme, engine.getState()));
        int coachTextY = cursorY + 82;
        drawWrappedText(coachStatus, x + 14, coachTextY, width - 28, theme.text);
        coachTextY += getWrappedHeight(coachStatus, width - 28) + 6;
        drawWrappedText(coachTarget, x + 14, coachTextY, width - 28, theme.subtle);
        coachTextY += getWrappedHeight(coachTarget, width - 28) + 6;
        drawWrappedText(coachLegend, x + 14, coachTextY, width - 28, theme.muted);
        cursorY += coachCardHeight + UiTheme.SECTION_GAP;

        drawTrainingModeCard(theme, x, cursorY, width, mouseX, mouseY);
        cursorY += getTrainingModeCardHeight(width) + UiTheme.SECTION_GAP;

        int settingsHintHeight = getWrappedHeight(
            "Theme stays in the header. Panel Scale and HUD Scale stay independent from Minecraft GUI Scale so the mod keeps a steadier release-size footprint.",
            width - 28);
        int settingsCardHeight = Math.max(164, 126 + settingsHintHeight);
        drawCard(theme, x, cursorY, width, settingsCardHeight, "Player Settings");
        drawToggle(theme, x + 14, cursorY + 30, width - 28, "HUD Overlay", config.isHudEnabled(), mouseX, mouseY);
        drawToggle(theme, x + 14, cursorY + 50, width - 28, getDeveloperModeLabel(), config.isDeveloperModeEnabled(), mouseX, mouseY);
        drawStatPair(theme, x + 14, cursorY + 74, width - 140, "Panel Scale",
            String.format(Locale.US, "%.2fx", config.getContentScale()), theme.text);
        drawButton(theme, x + width - 74, cursorY + 70, 22, 18, "-", ButtonStyle.SECONDARY, mouseX, mouseY, config.getContentScale() > MIN_SCALE);
        drawButton(theme, x + width - 48, cursorY + 70, 22, 18, "+", ButtonStyle.SECONDARY, mouseX, mouseY, config.getContentScale() < MAX_SCALE);
        drawStatPair(theme, x + 14, cursorY + 96, width - 140, "HUD Scale",
            String.format(Locale.US, "%.2fx", config.getHudScale()), theme.text);
        drawButton(theme, x + width - 74, cursorY + 92, 22, 18, "-", ButtonStyle.SECONDARY, mouseX, mouseY, config.getHudScale() > MIN_HUD_SCALE);
        drawButton(theme, x + width - 48, cursorY + 92, 22, 18, "+", ButtonStyle.SECONDARY, mouseX, mouseY, config.getHudScale() < MAX_HUD_SCALE);
        drawWrappedText(
            "Theme stays in the header. Panel Scale and HUD Scale stay independent from Minecraft GUI Scale so the mod keeps a steadier release-size footprint.",
            x + 14, cursorY + 118, width - 28, theme.muted);
        cursorY += settingsCardHeight + UiTheme.SECTION_GAP;

        drawKeybindsCard(theme, x, cursorY, width, mouseX, mouseY);
        cursorY += getKeybindsCardHeight(width) + UiTheme.SECTION_GAP;

        int toolButtonWidth = getPracticeToolButtonWidth(width);
        boolean singleplayerPracticeAvailable = isSingleplayerPracticeAvailable();
        boolean practiceActionsAvailable = isPracticeStartActionAvailable();
        drawCard(theme, x, cursorY, width, 146, "Practice Setup");
        drawButton(theme, x + getPracticeToolButtonX(width, 0), cursorY + getPracticeToolButtonY(0), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "World Setup", ButtonStyle.PRIMARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 1), cursorY + getPracticeToolButtonY(0), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Day", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 2), cursorY + getPracticeToolButtonY(0), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Clear", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 0), cursorY + getPracticeToolButtonY(1), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Peaceful", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 1), cursorY + getPracticeToolButtonY(1), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Give Blocks", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 2), cursorY + getPracticeToolButtonY(1), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Refill Hotbar", ButtonStyle.SECONDARY, mouseX, mouseY, singleplayerPracticeAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 0), cursorY + getPracticeToolButtonY(2), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Mark Start", ButtonStyle.SECONDARY, mouseX, mouseY, practiceActionsAvailable);
        drawButton(theme, x + getPracticeToolButtonX(width, 1), cursorY + getPracticeToolButtonY(2), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Return Start", ButtonStyle.SECONDARY, mouseX, mouseY,
            isPracticeReturnActionAvailable());
        drawButton(theme, x + getPracticeToolButtonX(width, 2), cursorY + getPracticeToolButtonY(2), toolButtonWidth,
            PRACTICE_TOOL_BUTTON_HEIGHT, "Reset Drill", ButtonStyle.DANGER, mouseX, mouseY,
            isPracticeResetActionAvailable());
        drawWrappedText(getPlayerPracticeSetupNoteText(), x + 14, cursorY + 108, width - 28, theme.muted);
        drawPracticeSafeModeTooltip(theme, mouseX, mouseY, width, cursorY);
        cursorY += 146 + UiTheme.SECTION_GAP;

        int sessionIntroHeight = Math.max(74, 34 + getWrappedHeight(
            "Switch to Session to start a named practice recording and review the timeline of your current run.",
            width - 28));
        drawCard(theme, x, cursorY, width, sessionIntroHeight, "Session Flow");
        drawWrappedText("Switch to Session to start a named practice recording and review the timeline of your current run.",
            x + 14, cursorY + 30, width - 28, theme.text);
        cursorY += sessionIntroHeight;

        return cursorY - startY;
    }

    private int getTrainingModeCardHeight(int width) {
        String note = getTrainingModeStatusText();
        int layoutOffset = isMultiplayerSession() ? 14 : 0;
        boolean guided = config.getCoachingMode() == ModConfig.CoachingMode.GUIDED;
        boolean showDiagonalFaceAfterJump = guided
            && config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.DIAGONAL
            && config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.JUMP;
        int noteY = (guided ? (showDiagonalFaceAfterJump ? 230 : 206) : 116) + layoutOffset;
        return Math.max(guided ? (showDiagonalFaceAfterJump ? 266 : 242) + layoutOffset : 152 + layoutOffset,
            noteY + getWrappedHeight(note, width - 28) + 14);
    }

    private String getGuidedStartDisplayText() {
        if (config.hasMarkedStartPoint()) {
            return "Set";
        }
        return mc != null && !mc.isSingleplayer() ? "Live Optional" : "Missing";
    }

    private int getGuidedStartDisplayColor(UiTheme theme) {
        if (config.hasMarkedStartPoint()) {
            return theme.success;
        }
        return mc != null && !mc.isSingleplayer() ? theme.subtle : theme.warning;
    }

    private boolean isMultiplayerSession() {
        return mc != null && mc.theWorld != null && !mc.isSingleplayer();
    }

    private boolean isServerSafeModeActionLocked() {
        return config.isMultiplayerSafeMode();
    }

    private boolean isPracticeStartActionAvailable() {
        return isSingleplayerPracticeAvailable() && !isServerSafeModeActionLocked();
    }

    private boolean isPracticeReturnActionAvailable() {
        return isPracticeStartActionAvailable() && config.hasMarkedStartPoint();
    }

    private boolean isPracticeResetActionAvailable() {
        return isPracticeStartActionAvailable() && config.hasMarkedStartPoint();
    }

    private String getDeveloperModeLabel() {
        return config.isDeveloperModeEnabled() ? "Developer Mode (Advanced)" : "Developer Mode";
    }

    private String getTrainingModeStatusText() {
        if (config.getCoachingMode() == ModConfig.CoachingMode.GUIDED) {
            return engine.getCoachStatusText();
        }
        return "Off hides ghost blocks. Guided is the stable release mode for this build, and Auto Detect is coming soon.";
    }

    private void drawTrainingModeCard(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int height = getTrainingModeCardHeight(width);
        int innerWidth = width - 28;
        int modeGap = 4;
        int modeWidth = (innerWidth - modeGap) / 2;
        int modeY = y + 28;
        int cueY = y + 54;
        int safeModeY = y + 74;
        int layoutOffset = isMultiplayerSession() ? 14 : 0;
        int startY = y + 96 + layoutOffset;

        drawCard(theme, x, y, width, height, "Training Mode");
        drawButton(theme, x + 14, modeY, modeWidth, 20, "Off",
            config.getCoachingMode() == ModConfig.CoachingMode.OFF ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
            mouseX, mouseY, true);
        drawButton(theme, x + 14 + modeWidth + modeGap, modeY, modeWidth, 20, "Guided",
            config.getCoachingMode() == ModConfig.CoachingMode.GUIDED ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
            mouseX, mouseY, true);
        drawToggle(theme, x + 14, cueY, innerWidth, "Cue Sound", config.isCueSoundEnabled(), mouseX, mouseY);
        drawToggle(theme, x + 14, safeModeY, innerWidth, "Server Safe Mode", config.isMultiplayerSafeMode(), mouseX, mouseY);
        if (layoutOffset > 0) {
            drawWrappedText(config.isMultiplayerSafeMode()
                    ? "Multiplayer Safe Mode Active"
                    : "Some features stay disabled on servers.",
                x + 14, y + 96, innerWidth, config.isMultiplayerSafeMode() ? theme.warning : theme.subtle);
        }
        drawStatPair(theme, x + 14, startY, innerWidth, "Start Point",
            getGuidedStartDisplayText(), getGuidedStartDisplayColor(theme));

        int noteY;
        if (config.getCoachingMode() == ModConfig.CoachingMode.GUIDED) {
            int optionWidth = (innerWidth - 4) / 2;
            boolean jumpSelectorEnabled = config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.JUMP;
            boolean diagonalSelected = config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.DIAGONAL;
            drawStatPair(theme, x + 14, y + 112 + layoutOffset, innerWidth, "Family",
                config.getGuidedTrainingFamily().getDisplayName(), theme.text);
            drawButton(theme, x + 14, y + 132 + layoutOffset, optionWidth, 20, "Straight",
                config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.STRAIGHT
                    ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            drawButton(theme, x + 18 + optionWidth, y + 132 + layoutOffset, optionWidth, 20, "Diagonal",
                config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.DIAGONAL
                    ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            drawButton(theme, x + 14, y + 156 + layoutOffset, optionWidth, 20, "Normal",
                config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.NORMAL
                    ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            drawButton(theme, x + 18 + optionWidth, y + 156 + layoutOffset, optionWidth, 20, "Jump",
                config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.JUMP
                    ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            if (jumpSelectorEnabled) {
                drawButton(theme, x + 14, y + 180 + layoutOffset, 20, 20, "-", ButtonStyle.SECONDARY,
                    mouseX, mouseY, config.getGuidedBlocksBeforeJump() > 0);
                drawButton(theme, x + 38, y + 180 + layoutOffset, innerWidth - 48, 20,
                    "Blocks Before Jump: " + config.getGuidedBlocksBeforeJump(),
                    ButtonStyle.SECONDARY, mouseX, mouseY, false);
                drawButton(theme, x + 14 + innerWidth - 20, y + 180 + layoutOffset, 20, 20, "+", ButtonStyle.SECONDARY,
                    mouseX, mouseY, config.getGuidedBlocksBeforeJump() < 3);
            }
            if (diagonalSelected) {
                int faceY = jumpSelectorEnabled ? y + 204 + layoutOffset : y + 180 + layoutOffset;
                drawButton(theme, x + 14, faceY, innerWidth, 20,
                    "Diagonal Face: " + config.getGuidedDiagonalFace().getDisplayName(),
                    ButtonStyle.SECONDARY, mouseX, mouseY, true);
                noteY = jumpSelectorEnabled ? y + 230 + layoutOffset : y + 206 + layoutOffset;
            } else {
                noteY = y + 206 + layoutOffset;
            }
        } else {
            noteY = y + 116 + layoutOffset;
        }

        int noteColor = config.getCoachingMode() == ModConfig.CoachingMode.OFF ? theme.muted : theme.text;
        drawWrappedText(getTrainingModeStatusText(), x + 14, noteY, innerWidth, noteColor);
    }

    private int getPracticeToolButtonWidth(int width) {
        int innerWidth = width - 28;
        return (innerWidth - PRACTICE_TOOL_BUTTON_GAP * (PRACTICE_TOOL_COLUMNS - 1)) / PRACTICE_TOOL_COLUMNS;
    }

    private int getPracticeToolButtonX(int width, int column) {
        return 14 + column * (getPracticeToolButtonWidth(width) + PRACTICE_TOOL_BUTTON_GAP);
    }

    private int getPracticeToolButtonY(int row) {
        return PRACTICE_TOOL_BUTTON_TOP + row * (PRACTICE_TOOL_BUTTON_HEIGHT + PRACTICE_TOOL_BUTTON_GAP);
    }

    private String getPracticeSafeModeTooltip(int mouseX, int mouseY, int width, int toolsY) {
        if (!isServerSafeModeActionLocked()) {
            return "";
        }
        int buttonWidth = getPracticeToolButtonWidth(width);
        int actionRowY = toolsY + getPracticeToolButtonY(2);
        for (int column = 0; column < 3; column++) {
            if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, column), actionRowY,
                buttonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
                return "Disabled in Server Safe Mode";
            }
        }
        return "";
    }

    private void drawPracticeSafeModeTooltip(UiTheme theme, int mouseX, int mouseY, int width, int toolsY) {
        String tooltip = getPracticeSafeModeTooltip(mouseX, mouseY, width, toolsY);
        if (tooltip.isEmpty()) {
            return;
        }
        drawInlineTooltip(theme, mouseX + 8, mouseY - 20, Math.max(140, width / 2), tooltip);
    }

    private void drawInlineTooltip(UiTheme theme, int x, int y, int maxWidth, String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        int safeWidth = Math.max(96, Math.min(maxWidth, getViewportWidth() - 20));
        WrappedTextBlock wrapped = getWrappedTextBlock(text, safeWidth - 14);
        int tooltipWidth = Math.min(safeWidth,
            Math.max(96, getLongestWrappedLineWidth(wrapped) + 14));
        int tooltipHeight = Math.max(18, wrapped.height + 8);
        int tooltipX = clamp(x, 8, Math.max(8, getViewportWidth() - tooltipWidth - 8));
        int tooltipY = clamp(y, 8, Math.max(8, getViewportHeight() - tooltipHeight - 8));
        UiDraw.drawRoundedRect(tooltipX, tooltipY, tooltipWidth, tooltipHeight, 7, theme.cardFill);
        UiDraw.drawRectOutline(tooltipX, tooltipY, tooltipWidth, tooltipHeight, 1, theme.cardBorder);
        drawWrappedText(text, tooltipX + 7, tooltipY + 4, tooltipWidth - 14, theme.text);
    }

    private boolean isSingleplayerPracticeAvailable() {
        return mc != null && mc.isSingleplayer();
    }

    private String getPracticeToolsNoteText() {
        if (isSingleplayerPracticeAvailable() && !isServerSafeModeActionLocked()) {
            return "Quick Start: 1. Mark Start  2. Choose mode  3. Start bridging. Mark Start updates respawn and Reset Drill clears the current guided practice lane and sends you back to start.";
        }
        if (isSingleplayerPracticeAvailable()) {
            return "Quick Start: 1. Choose mode  2. Start bridging. Mark Start, Return to Start, and Reset Drill stay disabled while Server Safe Mode is on.";
        }
        return config.isMultiplayerSafeMode()
            ? "World helpers stay disabled on servers. Server Safe Mode keeps Guided live lanes conservative so multiplayer practice only arms from clean bridge openings."
            : "World helpers stay disabled on servers. Advanced mode relaxes Guided live-start checks, but server safety is not guaranteed.";
    }

    private String getPlayerPracticeSetupNoteText() {
        if (isSingleplayerPracticeAvailable() && !isServerSafeModeActionLocked()) {
            return "Quick Start: 1. Mark Start  2. Choose mode  3. Start bridging. Guided speed training uses Mark Start before ghosts appear and Reset Drill clears tracked practice blocks tied to this anchor.";
        }
        if (isSingleplayerPracticeAvailable()) {
            return "Quick Start: 1. Choose mode  2. Start bridging. Mark Start, Return to Start, and Reset Drill stay disabled while Server Safe Mode is on.";
        }
        return config.isMultiplayerSafeMode()
            ? "Singleplayer helpers stay disabled on servers. Guided mode can still arm a live lane from a clean bridge opening without Mark Start."
            : "Singleplayer helpers stay disabled on servers. Advanced mode keeps Guided available without Mark Start, but live-server behavior is less conservative.";
    }

    private boolean handleTrainingModeCardClick(int mouseX, int mouseY, int cardY, int width) {
        int innerWidth = width - 28;
        int modeGap = 4;
        int modeWidth = (innerWidth - modeGap) / 2;
        int modeY = cardY + 28;
        int layoutOffset = isMultiplayerSession() ? 14 : 0;
        if (isInside(mouseX, mouseY, 14, modeY, modeWidth, 20)) {
            config.setCoachingMode(ModConfig.CoachingMode.OFF);
            return true;
        }
        if (isInside(mouseX, mouseY, 14 + modeWidth + modeGap, modeY, modeWidth, 20)) {
            config.setCoachingMode(ModConfig.CoachingMode.GUIDED);
            return true;
        }
        if (isToggleHit(mouseX, mouseY, 14, cardY + 54, innerWidth)) {
            config.setCueSoundEnabled(!config.isCueSoundEnabled());
            return true;
        }
        if (isToggleHit(mouseX, mouseY, 14, cardY + 74, innerWidth)) {
            if (config.isMultiplayerSafeMode()) {
                openAdvancedMultiplayerModal();
            } else {
                config.setMultiplayerSafeMode(true);
                keybindStatusText = "Server Safe Mode re-enabled.";
            }
            return true;
        }

        if (config.getCoachingMode() != ModConfig.CoachingMode.GUIDED) {
            return false;
        }

        int optionWidth = (innerWidth - 4) / 2;
        boolean jumpSelectorEnabled = config.getGuidedSpeedMutation() == ModConfig.GuidedSpeedMutation.JUMP;
        boolean diagonalSelected = config.getGuidedSpeedVariantGroup() == ModConfig.GuidedSpeedVariantGroup.DIAGONAL;
        if (isInside(mouseX, mouseY, 14, cardY + 132 + layoutOffset, optionWidth, 20)) {
            config.setGuidedSpeedVariantGroup(ModConfig.GuidedSpeedVariantGroup.STRAIGHT);
            return true;
        }
        if (isInside(mouseX, mouseY, 18 + optionWidth, cardY + 132 + layoutOffset, optionWidth, 20)) {
            config.setGuidedSpeedVariantGroup(ModConfig.GuidedSpeedVariantGroup.DIAGONAL);
            return true;
        }
        if (isInside(mouseX, mouseY, 14, cardY + 156 + layoutOffset, optionWidth, 20)) {
            config.setGuidedSpeedMutation(ModConfig.GuidedSpeedMutation.NORMAL);
            return true;
        }
        if (isInside(mouseX, mouseY, 18 + optionWidth, cardY + 156 + layoutOffset, optionWidth, 20)) {
            config.setGuidedSpeedMutation(ModConfig.GuidedSpeedMutation.JUMP);
            return true;
        }
        if (jumpSelectorEnabled && config.getGuidedBlocksBeforeJump() > 0
            && isInside(mouseX, mouseY, 14, cardY + 180 + layoutOffset, 20, 20)) {
            config.setGuidedBlocksBeforeJump(config.getGuidedBlocksBeforeJump() - 1);
            return true;
        }
        if (jumpSelectorEnabled && config.getGuidedBlocksBeforeJump() < 3
            && isInside(mouseX, mouseY, 14 + innerWidth - 20, cardY + 180 + layoutOffset, 20, 20)) {
            config.setGuidedBlocksBeforeJump(config.getGuidedBlocksBeforeJump() + 1);
            return true;
        }
        if (diagonalSelected) {
            int faceY = jumpSelectorEnabled ? cardY + 204 + layoutOffset : cardY + 180 + layoutOffset;
            if (isInside(mouseX, mouseY, 14, faceY, innerWidth, 20)) {
                config.toggleGuidedDiagonalFace();
                return true;
            }
        }
        return false;
    }

    private int getKeybindsCardHeight(int width) {
        int presetRowsHeight = STRAIGHT_PRESET_LAYOUT.length * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP) - KEYBIND_BUTTON_GAP;
        int actionRowsHeight = CORE_ACTION_LAYOUT.length * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP) - KEYBIND_BUTTON_GAP;
        String note = getKeybindsNoteText();
        return Math.max(302, 54 + KEYBIND_BUTTON_HEIGHT + 16 + presetRowsHeight + 18 + actionRowsHeight
            + getWrappedHeight(note, width - 28) + 18);
    }

    private String getKeybindsNoteText() {
        if (capturingOpenPanelKeybind) {
            return "Press any key to set Open UI. Esc cancels and keeps the current key.";
        }
        if (capturingPresetKeybind != null) {
            return "Press any key to set " + capturingPresetKeybind.getDisplayName()
                + ". Esc cancels. Backspace or Delete clears this preset binding.";
        }
        if (capturingActionKeybind != null) {
            return "Press any key to set " + capturingActionKeybind.getDisplayName()
                + ". Esc cancels. Backspace or Delete clears this action binding.";
        }
        if (editUiMode) {
            return "Edit UI is active. Drag the HUD or Dev Overlay boxes on the game view and use +/- in each box to resize. Grid, center, edge, and overlay alignment snap when you are close.";
        }
        if (!keybindStatusText.isEmpty()) {
            return keybindStatusText;
        }
        if (!config.isOpenPanelKeyCustomized()) {
            return "Default open key is = on first launch. Click Open UI below to change it. Preset and action keys are optional and can stay unbound.";
        }
        return "Preset and action keys are optional. Click a bind to change it, use X to unbind it, and duplicate gameplay keys automatically move to the newest binding.";
    }

    private void drawKeybindsCard(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int height = getKeybindsCardHeight(width);
        int innerWidth = width - 28;
        int groupWidth = (innerWidth - KEYBIND_GROUP_GAP) / 2;
        int straightX = x + 14;
        int diagonalX = straightX + groupWidth + KEYBIND_GROUP_GAP;
        int rowY = y + 30;
        int presetRowsY = rowY + KEYBIND_BUTTON_HEIGHT + 18;
        int straightKeyWidth = groupWidth - KEYBIND_CLEAR_BUTTON_WIDTH - KEYBIND_BUTTON_GAP;
        int diagonalKeyWidth = groupWidth - KEYBIND_FACE_BUTTON_WIDTH - KEYBIND_CLEAR_BUTTON_WIDTH - KEYBIND_BUTTON_GAP * 2;
        int fullKeyWidth = innerWidth - KEYBIND_CLEAR_BUTTON_WIDTH - KEYBIND_BUTTON_GAP;

        drawCard(theme, x, y, width, height, "Keybinds");
        drawButton(theme, straightX, rowY, groupWidth, KEYBIND_BUTTON_HEIGHT,
            buildOpenPanelKeybindLabel(), capturingOpenPanelKeybind ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
            mouseX, mouseY, true);
        drawButton(theme, diagonalX, rowY, groupWidth, KEYBIND_BUTTON_HEIGHT,
            buildEditUiButtonLabel(),
            editUiMode ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
            mouseX, mouseY, true);

        fontRendererObj.drawString("Straight Presets", straightX, rowY + KEYBIND_BUTTON_HEIGHT + 6, theme.subtle);
        fontRendererObj.drawString("Diagonal Presets", diagonalX, rowY + KEYBIND_BUTTON_HEIGHT + 6, theme.subtle);

        for (int index = 0; index < STRAIGHT_PRESET_LAYOUT.length; index++) {
            ModConfig.GuidedPreset preset = STRAIGHT_PRESET_LAYOUT[index];
            int buttonY = presetRowsY + index * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP);
            boolean capturing = preset == capturingPresetKeybind;
            drawButton(theme, straightX, buttonY, straightKeyWidth, KEYBIND_BUTTON_HEIGHT,
                buildPresetKeybindLabel(preset), capturing ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            drawButton(theme, straightX + straightKeyWidth + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_CLEAR_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT, buildPresetClearLabel(),
                ButtonStyle.SECONDARY, mouseX, mouseY, keybinds == null
                    || config.getGuidedPresetKeyCode(preset) != Keyboard.KEY_NONE);
        }

        for (int index = 0; index < DIAGONAL_PRESET_LAYOUT.length; index++) {
            ModConfig.GuidedPreset preset = DIAGONAL_PRESET_LAYOUT[index];
            int buttonY = presetRowsY + index * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP);
            boolean capturing = preset == capturingPresetKeybind;
            drawButton(theme, diagonalX, buttonY, diagonalKeyWidth, KEYBIND_BUTTON_HEIGHT,
                buildPresetKeybindLabel(preset), capturing ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            drawButton(theme, diagonalX + diagonalKeyWidth + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_FACE_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT, buildPresetFaceLabel(preset),
                ButtonStyle.SECONDARY, mouseX, mouseY, true);
            drawButton(theme, diagonalX + diagonalKeyWidth + KEYBIND_BUTTON_GAP + KEYBIND_FACE_BUTTON_WIDTH
                    + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_CLEAR_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT, buildPresetClearLabel(),
                ButtonStyle.SECONDARY, mouseX, mouseY, keybinds == null
                    || config.getGuidedPresetKeyCode(preset) != Keyboard.KEY_NONE);
        }

        int presetRowsHeight = STRAIGHT_PRESET_LAYOUT.length * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP) - KEYBIND_BUTTON_GAP;
        int actionHeaderY = presetRowsY + presetRowsHeight + 10;
        int actionRowsY = actionHeaderY + 10;
        fontRendererObj.drawString("Core Actions", straightX, actionHeaderY, theme.subtle);
        for (int index = 0; index < CORE_ACTION_LAYOUT.length; index++) {
            ModConfig.CoreActionKeybind action = CORE_ACTION_LAYOUT[index];
            int buttonY = actionRowsY + index * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP);
            boolean capturing = action == capturingActionKeybind;
            drawButton(theme, straightX, buttonY, fullKeyWidth, KEYBIND_BUTTON_HEIGHT,
                buildActionKeybindLabel(action), capturing ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY,
                mouseX, mouseY, true);
            drawButton(theme, straightX + fullKeyWidth + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_CLEAR_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT, buildPresetClearLabel(),
                ButtonStyle.SECONDARY, mouseX, mouseY, keybinds == null
                    || config.getCoreActionKeyCode(action) != Keyboard.KEY_NONE);
        }

        int actionRowsHeight = CORE_ACTION_LAYOUT.length * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP) - KEYBIND_BUTTON_GAP;
        int noteY = actionRowsY + actionRowsHeight + 8;
        int noteColor = isCapturingKeybind() || editUiMode || !keybindStatusText.isEmpty() ? theme.text
            : config.isOpenPanelKeyCustomized() ? theme.muted : theme.warning;
        drawWrappedText(getKeybindsNoteText(), x + 14, noteY, width - 28, noteColor);
    }

    private String buildOpenPanelKeybindLabel() {
        if (capturingOpenPanelKeybind) {
            return "Open UI: Press a key...";
        }
        return "Open UI: " + (keybinds == null ? "=" : keybinds.getOpenPanelKeyName());
    }

    private String buildEditUiButtonLabel() {
        return editUiMode ? "Finish Editing" : "Edit UI";
    }

    private String buildPresetClearLabel() {
        return "X";
    }

    private String buildPresetKeybindLabel(ModConfig.GuidedPreset preset) {
        if (preset == null) {
            return "";
        }
        String keyName = keybinds == null ? "Unbound" : keybinds.getPresetKeyName(preset);
        if (preset == capturingPresetKeybind) {
            keyName = "Press a key...";
        }
        return buildPresetShortLabel(preset) + ": " + keyName;
    }

    private String buildPresetFaceLabel(ModConfig.GuidedPreset preset) {
        if (preset == null || !preset.usesDiagonalFace()) {
            return "";
        }
        return config.getGuidedPresetFace(preset).getDisplayName();
    }

    private String buildActionKeybindLabel(ModConfig.CoreActionKeybind action) {
        if (action == null) {
            return "";
        }
        String keyName = keybinds == null ? "Unbound" : keybinds.getActionKeyName(action);
        if (action == capturingActionKeybind) {
            keyName = "Press a key...";
        }
        return action.getDisplayName() + ": " + keyName;
    }

    private String buildPresetShortLabel(ModConfig.GuidedPreset preset) {
        if (preset == null) {
            return "";
        }
        return preset.getMutation() == ModConfig.GuidedSpeedMutation.NORMAL
            ? "Normal"
            : "Jump " + preset.getBlocksBeforeJump();
    }

    private boolean handleKeybindsCardClick(int mouseX, int mouseY, int cardY, int width) {
        int innerWidth = width - 28;
        int groupWidth = (innerWidth - KEYBIND_GROUP_GAP) / 2;
        int straightX = 14;
        int diagonalX = straightX + groupWidth + KEYBIND_GROUP_GAP;
        int straightKeyWidth = groupWidth - KEYBIND_CLEAR_BUTTON_WIDTH - KEYBIND_BUTTON_GAP;
        int diagonalKeyWidth = groupWidth - KEYBIND_FACE_BUTTON_WIDTH - KEYBIND_CLEAR_BUTTON_WIDTH - KEYBIND_BUTTON_GAP * 2;
        int fullKeyWidth = innerWidth - KEYBIND_CLEAR_BUTTON_WIDTH - KEYBIND_BUTTON_GAP;
        if (isInside(mouseX, mouseY, straightX, cardY + 30, groupWidth, KEYBIND_BUTTON_HEIGHT)) {
            beginOpenPanelKeyCapture();
            return true;
        }
        if (isInside(mouseX, mouseY, diagonalX, cardY + 30, groupWidth, KEYBIND_BUTTON_HEIGHT)) {
            clearKeybindCapture();
            keybindStatusText = "";
            editUiMode = !editUiMode;
            return true;
        }

        int presetRowsY = cardY + 30 + KEYBIND_BUTTON_HEIGHT + 18;
        for (int index = 0; index < STRAIGHT_PRESET_LAYOUT.length; index++) {
            ModConfig.GuidedPreset preset = STRAIGHT_PRESET_LAYOUT[index];
            int buttonY = presetRowsY + index * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP);
            if (isInside(mouseX, mouseY, straightX, buttonY, straightKeyWidth, KEYBIND_BUTTON_HEIGHT)) {
                beginPresetKeyCapture(preset);
                return true;
            }
            if (isInside(mouseX, mouseY, straightX + straightKeyWidth + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_CLEAR_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT)) {
                clearPresetBinding(preset);
                return true;
            }
        }

        for (int index = 0; index < DIAGONAL_PRESET_LAYOUT.length; index++) {
            ModConfig.GuidedPreset preset = DIAGONAL_PRESET_LAYOUT[index];
            int buttonY = presetRowsY + index * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP);
            if (isInside(mouseX, mouseY, diagonalX, buttonY, diagonalKeyWidth, KEYBIND_BUTTON_HEIGHT)) {
                beginPresetKeyCapture(preset);
                return true;
            }
            if (isInside(mouseX, mouseY, diagonalX + diagonalKeyWidth + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_FACE_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT)) {
                clearKeybindCapture();
                config.toggleGuidedPresetFace(preset);
                keybindStatusText = preset.getDisplayName() + ": " + buildPresetFaceLabel(preset);
                return true;
            }
            if (isInside(mouseX, mouseY,
                diagonalX + diagonalKeyWidth + KEYBIND_BUTTON_GAP + KEYBIND_FACE_BUTTON_WIDTH + KEYBIND_BUTTON_GAP,
                buttonY, KEYBIND_CLEAR_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT)) {
                clearPresetBinding(preset);
                return true;
            }
        }

        int presetRowsHeight = STRAIGHT_PRESET_LAYOUT.length * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP) - KEYBIND_BUTTON_GAP;
        int actionRowsY = cardY + 30 + KEYBIND_BUTTON_HEIGHT + 18 + presetRowsHeight + 20;
        for (int index = 0; index < CORE_ACTION_LAYOUT.length; index++) {
            ModConfig.CoreActionKeybind action = CORE_ACTION_LAYOUT[index];
            int buttonY = actionRowsY + index * (KEYBIND_BUTTON_HEIGHT + KEYBIND_BUTTON_GAP);
            if (isInside(mouseX, mouseY, straightX, buttonY, fullKeyWidth, KEYBIND_BUTTON_HEIGHT)) {
                beginActionKeyCapture(action);
                return true;
            }
            if (isInside(mouseX, mouseY, straightX + fullKeyWidth + KEYBIND_BUTTON_GAP, buttonY,
                KEYBIND_CLEAR_BUTTON_WIDTH, KEYBIND_BUTTON_HEIGHT)) {
                clearActionBinding(action);
                return true;
            }
        }
        return false;
    }

    private boolean isCapturingKeybind() {
        return capturingOpenPanelKeybind || capturingPresetKeybind != null || capturingActionKeybind != null;
    }

    private void clearKeybindCapture() {
        capturingOpenPanelKeybind = false;
        capturingPresetKeybind = null;
        capturingActionKeybind = null;
    }

    private void beginOpenPanelKeyCapture() {
        keybindStatusText = "";
        capturingOpenPanelKeybind = true;
        capturingPresetKeybind = null;
        capturingActionKeybind = null;
    }

    private void beginPresetKeyCapture(ModConfig.GuidedPreset preset) {
        keybindStatusText = "";
        capturingOpenPanelKeybind = false;
        capturingPresetKeybind = preset;
        capturingActionKeybind = null;
    }

    private void beginActionKeyCapture(ModConfig.CoreActionKeybind action) {
        keybindStatusText = "";
        capturingOpenPanelKeybind = false;
        capturingPresetKeybind = null;
        capturingActionKeybind = action;
    }

    private void clearPresetBinding(ModConfig.GuidedPreset preset) {
        if (preset == null || keybinds == null) {
            return;
        }
        clearKeybindCapture();
        keybinds.setPresetKeyBinding(preset, Keyboard.KEY_NONE);
        keybindStatusText = preset.getDisplayName() + " preset unbound.";
    }

    private void clearActionBinding(ModConfig.CoreActionKeybind action) {
        if (action == null || keybinds == null) {
            return;
        }
        clearKeybindCapture();
        keybinds.setActionKeyBinding(action, Keyboard.KEY_NONE);
        keybindStatusText = action.getDisplayName() + " action unbound.";
    }

    private void handleKeybindCapture(int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            clearKeybindCapture();
            return;
        }

        if (capturingOpenPanelKeybind) {
            if (keybinds != null) {
                keybinds.setOpenPanelKeyBinding(keyCode, true);
                keybindStatusText = "Open UI key set to " + keybinds.describeKeyCode(keyCode) + ".";
            }
            clearKeybindCapture();
            return;
        }

        if (capturingPresetKeybind != null) {
            int nextCode = (keyCode == Keyboard.KEY_BACK || keyCode == Keyboard.KEY_DELETE)
                ? Keyboard.KEY_NONE
                : keyCode;
            if (keybinds != null) {
                GhostCoachKeybinds.ReboundBinding replacedPreset = keybinds.setPresetKeyBinding(capturingPresetKeybind, nextCode);
                if (nextCode == Keyboard.KEY_NONE) {
                    keybindStatusText = capturingPresetKeybind.getDisplayName() + " preset unbound.";
                } else if (replacedPreset != null) {
                    keybindStatusText = keybinds.describeKeyCode(nextCode) + " moved from "
                        + replacedPreset.getDisplayName() + " to " + capturingPresetKeybind.getDisplayName() + ".";
                } else {
                    keybindStatusText = capturingPresetKeybind.getDisplayName() + " set to "
                        + keybinds.describeKeyCode(nextCode) + ".";
                }
            }
            clearKeybindCapture();
            return;
        }

        if (capturingActionKeybind != null) {
            int nextCode = (keyCode == Keyboard.KEY_BACK || keyCode == Keyboard.KEY_DELETE)
                ? Keyboard.KEY_NONE
                : keyCode;
            if (keybinds != null) {
                GhostCoachKeybinds.ReboundBinding replacedBinding = keybinds.setActionKeyBinding(capturingActionKeybind, nextCode);
                if (nextCode == Keyboard.KEY_NONE) {
                    keybindStatusText = capturingActionKeybind.getDisplayName() + " action unbound.";
                } else if (replacedBinding != null) {
                    keybindStatusText = keybinds.describeKeyCode(nextCode) + " moved from "
                        + replacedBinding.getDisplayName() + " to " + capturingActionKeybind.getDisplayName() + ".";
                } else {
                    keybindStatusText = capturingActionKeybind.getDisplayName() + " set to "
                        + keybinds.describeKeyCode(nextCode) + ".";
                }
            }
            clearKeybindCapture();
        }
    }

    private int drawPlayerSessionTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int startY = y;
        int cursorY = y;
        int currentSessionHeight = getSessionOverviewHeight(width);

        drawCard(theme, x, cursorY, width, currentSessionHeight, "Current Session");
        drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Name", recorder.getDisplaySessionName(), theme.text);
        drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Status",
            recorder.isRecording() ? "Recording live placements" : "Idle", recorder.isRecording() ? theme.success : theme.subtle);
        drawStatPair(theme, x + 14, cursorY + 62, width - 28, "Duration", formatDuration(recorder.getDuration()), theme.text);
        drawStatPair(theme, x + 14, cursorY + 78, width - 28, "Placements", Integer.toString(recorder.getPlacementCount()), theme.text);
        if (!recorder.getCurrentSessionNote().isEmpty()) {
            drawWrappedText("Note: " + recorder.getCurrentSessionNote(), x + 14, cursorY + 92, width - 28, theme.muted);
        }
        cursorY += currentSessionHeight + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 96, "Recording");
        drawButton(theme, x + 14, cursorY + 28, 118, 22, "Start Recording", ButtonStyle.PRIMARY, mouseX, mouseY, !recorder.isRecording());
        drawButton(theme, x + 138, cursorY + 28, 92, 22, "Stop", ButtonStyle.SECONDARY, mouseX, mouseY, recorder.isRecording());
        drawButton(theme, x + 236, cursorY + 28, 92, 22, "Clear Live", ButtonStyle.DANGER, mouseX, mouseY, recorder.hasData() || recorder.isRecording());
        drawWrappedText("Named runs auto-save when you stop recording. Keep Developer Mode off unless you want advanced compare or debug tools.",
            x + 14, cursorY + 58, width - 28, theme.muted);
        cursorY += 96 + UiTheme.SECTION_GAP;

        if (recorder.hasData()) {
            ReviewStats stats = recorder.getReviewStats();
            int segmentSeconds = config.getReviewSegmentSeconds();
            ChartGeometry chart = getLiveReviewChartGeometry(x, cursorY, width);
            int[] paceSeries = recorder.getCurrentPlacementsPerSecondSeries(segmentSeconds);
            int[] modeSeries = recorder.getCurrentDominantModeSeries(segmentSeconds);
            liveTimelineOffset = clampTimelineOffset(liveTimelineOffset, paceSeries.length, width - 28);
            int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, paceSeries.length), width - 28);
            SelectionRange selection = getLiveSelectionRange();
            String selectionText = selection == null
                ? "Drag across the timeline to keep or delete a part of this live run."
                : "Selected range: " + formatSelectionRange(selection, recorder.getCurrentSessionStartMs());
            int selectionTextY = chart.y + chart.height + 38;
            int editButtonY = selectionTextY + getWrappedHeight(selectionText, width - 28) + 6;

            drawCard(theme, x, cursorY, width, getLiveReviewHeight(width), "Live Timeline");
            drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Summary", stats.summaryTag, theme.accentStrong);
            drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Average",
                String.format(Locale.US, "%.1f placements/s", stats.averagePlacementsPerSecond), theme.text);
            drawStatPair(theme, x + 14, cursorY + 62, width - 28, "Pattern Split",
                String.format(Locale.US, "Speed %.0f%%  One %.0f%%  Idle %.0f%%",
                    stats.getSpeedBridgePercent(), stats.getOneStackPercent(), stats.getIdlePercent()), theme.subtle);
            drawTimelineNavigator(theme, x + 14, cursorY + 94, width - 28, mouseX, mouseY, liveTimelineOffset, paceSeries.length);
            drawSegmentSlider(theme, x + 14, cursorY + 118, width - 28);
            setSegmentSliderAnchor(x + 14, cursorY + 118, width - 28);
            drawSelectableSeriesChart(theme, chart.x, chart.y, chart.width, chart.height,
                paceSeries, theme.accentStrong, theme.pill,
                liveSelectionStartBucket, liveSelectionEndBucket, liveTimelineOffset, visibleBuckets);
            fontRendererObj.drawString("Mode Timeline", x + 14, chart.y + chart.height + 12, theme.subtle);
            drawModeTimeline(theme, x + 14, chart.y + chart.height + 22, width - 28, 14, modeSeries,
                liveTimelineOffset, visibleBuckets);
            drawWrappedText(selectionText, x + 14, selectionTextY, width - 28, selection == null ? theme.muted : theme.text);
            drawButton(theme, x + 14, editButtonY, 94, 18, "Delete Range", ButtonStyle.DANGER, mouseX, mouseY, selection != null);
            drawButton(theme, x + 114, editButtonY, 88, 18, "Keep Range", ButtonStyle.PRIMARY, mouseX, mouseY, selection != null);
            drawButton(theme, x + 208, editButtonY, 64, 18, "Clear", ButtonStyle.SECONDARY, mouseX, mouseY, selection != null);
            drawWrappedText(recorder.getArchiveStatusText(), x + 14, editButtonY + 24, width - 28, theme.muted);
            cursorY += getLiveReviewHeight(width) + UiTheme.SECTION_GAP;
        }

        List<SavedSession> sessions = recorder.getSavedSessions();
        if (sessions.isEmpty()) {
            drawCard(theme, x, cursorY, width, 74, "Recent Sessions");
            drawWrappedText("Saved sessions appear here after you stop a named recording.", x + 14, cursorY + 30, width - 28, theme.muted);
            cursorY += 74;
        } else {
            int visibleRows = Math.min(4, sessions.size());
            int cardHeight = 42 + visibleRows * 22 + 22;
            drawCard(theme, x, cursorY, width, cardHeight, "Recent Sessions");
            for (int index = 0; index < visibleRows; index++) {
                SavedSession session = sessions.get(index);
                ReviewStats stats = recorder.getReviewStats(session);
                int rowY = cursorY + 30 + index * 22;
                fontRendererObj.drawString(trimToWidth(session.displayName, width - 142), x + 14, rowY, theme.text);
                fontRendererObj.drawString(trimToWidth(stats.summaryTag + "  |  " + formatDuration(session.duration), 120),
                    x + width - 126, rowY, theme.subtle);
            }
            drawWrappedText("Enable Developer Mode for advanced saved-session review, compare, rename, and delete tools.",
                x + 14, cursorY + cardHeight - 20, width - 28, theme.muted);
            cursorY += cardHeight;
        }

        return cursorY - startY;
    }

    private int drawReviewsTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int startY = y;
        int cursorY = y;
        List<SavedSession> sessions = recorder.getSavedSessions();

        drawCard(theme, x, cursorY, width, REVIEWS_HEADER_HEIGHT, "Saved Sessions");
        drawWrappedText(recorder.getArchiveStatusText(), x + 14, cursorY + 30, width - 150, theme.muted);
        drawWrappedText("Selected: " + getReviewLabel(selectedReviewId) + "   Opened: " + getReviewLabel(openedReviewId),
            x + 14, cursorY + 46, width - 150, theme.subtle);
        drawButton(theme, x + width - 94, cursorY + 24, 80, 20, "Reload List", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        cursorY += REVIEWS_HEADER_HEIGHT + UiTheme.SECTION_GAP;

        if (sessions.isEmpty()) {
            drawCard(theme, x, cursorY, width, 88, "No Reviews Yet");
            drawWrappedText("Stop a named recording to save it. Saved sessions appear here with open, rename, delete, and compare actions.",
                x + 14, cursorY + 30, width - 28, theme.text);
            cursorY += 88;
        } else {
            for (SavedSession session : sessions) {
                drawSessionRow(theme, x, cursorY, width, mouseX, mouseY, session);
                cursorY += SESSION_ROW_HEIGHT + 8;
            }

            SavedSession openedSession = recorder.findSavedSession(openedReviewId);
            if (openedSession != null) {
                ReviewStats stats = recorder.getReviewStats(openedSession);
                int segmentSeconds = config.getReviewSegmentSeconds();
                List<SessionRecorder.SessionSegment> segments = recorder.getSavedSegments(openedSession, segmentSeconds);
                int[] paceSeries = recorder.getSavedPlacementsPerSecondSeries(openedSession, segmentSeconds);
                int[] modeSeries = recorder.getSavedDominantModeSeries(openedSession, segmentSeconds);
                int[] confidenceSeries = recorder.getSavedAverageConfidenceSeries(openedSession, segmentSeconds);
                reviewTimelineOffset = clampTimelineOffset(reviewTimelineOffset, paceSeries.length, width - 28);
                int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, paceSeries.length), width - 28);
                String narrative = buildReviewNarrative(openedSession, stats);
                String insightText = buildSegmentInsightText(segments, openedSession.sessionStartMs);
                ChartGeometry chart = getReviewChartGeometry(x, cursorY, width, openedSession);
                SelectionRange selection = getReviewSelectionRange(openedSession.id);
                String selectionText = selection == null
                    ? "Drag across the graph to trim or remove part of this saved review."
                    : "Selected range: " + formatSelectionRange(selection, openedSession.sessionStartMs);
                int noteY = cursorY + 126;
                int noteHeight = 0;
                if (openedSession.notes != null && !openedSession.notes.isEmpty()) {
                    noteHeight = getWrappedHeight("Note: " + openedSession.notes, width - 28) + 8;
                }
                int sliderY = noteY + noteHeight;
                int timelineY = chart.y + chart.height + 22;
                int confidenceChartY = timelineY + 30;
                int selectionY = confidenceChartY + 56;
                int buttonsY = selectionY + getWrappedHeight(selectionText, width - 28) + 6;
                int narrativeY = buttonsY + 28;
                int insightY = narrativeY + getWrappedHeight(narrative, width - 28) + 10;
                int detailHeight = getReviewDetailHeight(width, openedSession);
                drawCard(theme, x, cursorY, width, detailHeight, "Opened Review");
                drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Session", openedSession.displayName, theme.text);
                drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Created", formatTimestamp(openedSession.createdAtMs), theme.subtle);
                drawStatPair(theme, x + 14, cursorY + 62, width - 28, "Summary", stats.summaryTag, theme.accentStrong);
                drawStatPair(theme, x + 14, cursorY + 78, width - 28, "Duration", formatDuration(openedSession.duration), theme.text);
                drawStatPair(theme, x + 14, cursorY + 94, width - 28, "Average",
                    String.format(Locale.US, "%.1f placements/s  |  %.0f%% confidence",
                        stats.averagePlacementsPerSecond, stats.averageConfidence * 100.0D), theme.text);
                drawStatPair(theme, x + 14, cursorY + 110, width - 28, "Movement",
                    String.format(Locale.US, "Horiz %.2f  Vert %.2f  |  %d x %ds",
                        stats.averageHorizontalDistance, stats.averageVerticalDelta, segments.size(), segmentSeconds), theme.subtle);
                drawSelectableSeriesChart(theme, chart.x, chart.y, chart.width, chart.height,
                    paceSeries, theme.accentStrong, theme.pill,
                    selection == null ? -1 : selection.startBucket, selection == null ? -1 : selection.endBucket,
                    reviewTimelineOffset, visibleBuckets);
                if (openedSession.notes != null && !openedSession.notes.isEmpty()) {
                    drawWrappedText("Note: " + openedSession.notes, x + 14, noteY, width - 28, theme.muted);
                }
                drawSegmentSlider(theme, x + 14, sliderY, width - 28);
                setSegmentSliderAnchor(x + 14, sliderY, width - 28);
                drawTimelineNavigator(theme, x + 14, sliderY + 24, width - 28, mouseX, mouseY, reviewTimelineOffset, paceSeries.length);
                fontRendererObj.drawString("Mode Timeline", x + 14, chart.y + chart.height + 12, theme.subtle);
                drawModeTimeline(theme, x + 14, timelineY, width - 28, 14, modeSeries,
                    reviewTimelineOffset, visibleBuckets);
                fontRendererObj.drawString("Confidence", x + 14, timelineY + 20, theme.subtle);
                drawSeriesChart(theme, x + 14, confidenceChartY, width - 28, 44,
                    sliceSeries(confidenceSeries, reviewTimelineOffset, visibleBuckets),
                    theme.accentStrong, theme.graphInset);
                drawWrappedText(selectionText, x + 14, selectionY, width - 28, selection == null ? theme.muted : theme.text);
                drawButton(theme, x + 14, buttonsY, 94, 18, "Delete Range", ButtonStyle.DANGER, mouseX, mouseY, selection != null);
                drawButton(theme, x + 114, buttonsY, 88, 18, "Keep Range", ButtonStyle.PRIMARY, mouseX, mouseY, selection != null);
                drawButton(theme, x + 208, buttonsY, 64, 18, "Clear", ButtonStyle.SECONDARY, mouseX, mouseY, selection != null);
                drawWrappedText(narrative, x + 14, narrativeY, width - 28, theme.text);
                drawWrappedText(insightText, x + 14, insightY, width - 28, theme.muted);
                cursorY += detailHeight;
            }
        }

        cursorY += UiTheme.SECTION_GAP;
        drawCard(theme, x, cursorY, width, RESET_ROW_HEIGHT, "Mod Data");
        drawButton(theme, x + 14, cursorY + 28, 124, 22, "Reset Mod Data", ButtonStyle.DANGER, mouseX, mouseY, true);
        drawWrappedText("Clears Ghost Bridge Coach config, saved sessions, compare picks, panel layout state, first-run hint state, and dev logs only.",
            x + 14, cursorY + 58, width - 28, theme.muted);
        cursorY += RESET_ROW_HEIGHT;

        return cursorY - startY;
    }

    private int drawCompareTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int startY = y;
        int cursorY = y;
        SavedSession sessionA = recorder.findSavedSession(selectedReviewAId);
        SavedSession sessionB = recorder.findSavedSession(selectedReviewBId);

        drawCard(theme, x, cursorY, width, 136, "Compare");
        drawStatPair(theme, x + 14, cursorY + 30, width - 28, "Review A", sessionA == null ? "None selected" : sessionA.displayName,
            sessionA == null ? theme.muted : theme.text);
        drawStatPair(theme, x + 14, cursorY + 46, width - 28, "Review B", sessionB == null ? "None selected" : sessionB.displayName,
            sessionB == null ? theme.muted : theme.text);
        drawButton(theme, x + 14, cursorY + 72, 126, 20, "Compare Selected", ButtonStyle.PRIMARY, mouseX, mouseY,
            canCompareSelections());
        drawButton(theme, x + 146, cursorY + 72, 96, 20, "Clear A/B", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 248, cursorY + 72, 94, 20, "Reload List", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawWrappedText("Reload clears both selections and lets you pick a fresh comparison pair from disk.",
            x + 14, cursorY + 100, width - 28, theme.muted);
        cursorY += 136 + UiTheme.SECTION_GAP;

        if (!compareActive || !canCompareSelections()) {
            drawCard(theme, x, cursorY, width, 84, "Compare Summary");
            drawWrappedText("Choose Review A and Review B from the Reviews tab, then press Compare Selected.",
                x + 14, cursorY + 30, width - 28, theme.text);
            return cursorY + 84 - startY;
        }

        ReviewStats statsA = recorder.getReviewStats(sessionA);
        ReviewStats statsB = recorder.getReviewStats(sessionB);
        String compareNarrative = buildCompareNarrative(statsA, statsB);
        int summaryHeight = Math.max(112, 34 + getWrappedHeight(compareNarrative, width - 28));
        drawCard(theme, x, cursorY, width, summaryHeight, "Summary");
        drawWrappedText(compareNarrative, x + 14, cursorY + 30, width - 28, theme.text);
        cursorY += summaryHeight + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 182, "Placements Per Second");
        int[] seriesA = recorder.getSavedPlacementsPerSecondSeries(sessionA, config.getReviewSegmentSeconds());
        int[] seriesB = recorder.getSavedPlacementsPerSecondSeries(sessionB, config.getReviewSegmentSeconds());
        UiDraw.drawBlockyOverlayColumns(x + 14, cursorY + 36, width - 28, 76, seriesA, seriesB,
            Math.max(getSeriesMax(seriesA), getSeriesMax(seriesB)), theme.success, theme.warning, theme.pill, 4);
        fontRendererObj.drawString("A", x + 14, cursorY + 122, theme.success);
        fontRendererObj.drawString(sessionA.displayName, x + 26, cursorY + 122, theme.text);
        fontRendererObj.drawString("B", x + 14, cursorY + 138, theme.warning);
        fontRendererObj.drawString(sessionB.displayName, x + 26, cursorY + 138, theme.text);
        drawModeBar(theme, x + 14, cursorY + 154, (width - 36) / 2, statsA);
        drawModeBar(theme, x + 22 + (width - 36) / 2, cursorY + 154, (width - 36) / 2, statsB);
        cursorY += 182 + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 102, "Mode Timeline");
        fontRendererObj.drawString("A", x + 14, cursorY + 30, theme.success);
        fontRendererObj.drawString(trimToWidth(sessionA.displayName, width - 52), x + 26, cursorY + 30, theme.text);
        drawModeTimeline(theme, x + 14, cursorY + 42, width - 28, 16,
            recorder.getSavedDominantModeSeries(sessionA, config.getReviewSegmentSeconds()));
        fontRendererObj.drawString("B", x + 14, cursorY + 66, theme.warning);
        fontRendererObj.drawString(trimToWidth(sessionB.displayName, width - 52), x + 26, cursorY + 66, theme.text);
        drawModeTimeline(theme, x + 14, cursorY + 78, width - 28, 16,
            recorder.getSavedDominantModeSeries(sessionB, config.getReviewSegmentSeconds()));
        cursorY += 102 + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 146, "Confidence Trend");
        int[] confidenceA = recorder.getSavedAverageConfidenceSeries(sessionA, config.getReviewSegmentSeconds());
        int[] confidenceB = recorder.getSavedAverageConfidenceSeries(sessionB, config.getReviewSegmentSeconds());
        UiDraw.drawBlockyOverlayColumns(x + 14, cursorY + 34, width - 28, 68, confidenceA, confidenceB,
            100, theme.success, theme.warning, theme.pill, CHART_TILE_SIZE);
        drawWrappedText("Higher confidence means the classifier stayed more certain through each segment. Compare where one run dips even when pace looks similar.",
            x + 14, cursorY + 110, width - 28, theme.muted);
        cursorY += 146;

        return cursorY - startY;
    }

    private int drawDevTab(UiTheme theme, int x, int y, int width, int mouseX, int mouseY) {
        int startY = y;
        int cursorY = y;
        DetectionEngine.DebugSnapshot debug = engine.getLastDebugSnapshot();
        boolean speedLabelActive = config.getDevCurrentLabel() == GroundTruthLabel.SPEED_BRIDGE;
        boolean oneLabelActive = config.getDevCurrentLabel() == GroundTruthLabel.ONE_STACK;
        String currentLabelText = config.getDevCurrentLabel() == GroundTruthLabel.ONE_STACK ? "One Stack" : "Speed Bridge";
        int classifierColor = debug.state == DetectionEngine.PlacementMode.ONE_STACK
            ? theme.warning
            : debug.state == DetectionEngine.PlacementMode.SPEED_BRIDGE ? theme.success : theme.text;

        drawCard(theme, x, cursorY, width, 126, "Dev Recorder");
        drawButton(theme, x + 14, cursorY + 30, 94, 22, "Start Log", ButtonStyle.PRIMARY, mouseX, mouseY, !devRecorder.isRecording());
        drawButton(theme, x + 114, cursorY + 30, 78, 22, "Stop Log", ButtonStyle.SECONDARY, mouseX, mouseY, devRecorder.isRecording());
        drawButton(theme, x + 198, cursorY + 30, 108, 22, "Label Speed",
            speedLabelActive ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 312, cursorY + 30, 108, 22, "Label One",
            oneLabelActive ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawStatPair(theme, x + 14, cursorY + 60, width - 28, "Current Label",
            currentLabelText, config.getDevCurrentLabel() == GroundTruthLabel.ONE_STACK ? theme.warning : theme.success);
        drawToggle(theme, x + 14, cursorY + 78, width - 28, "Verbose Tick Logging", config.isDevVerboseTickLogging(), mouseX, mouseY);
        drawToggle(theme, x + 14, cursorY + 98, width - 28, "GZip Dev Logs", config.isDevUseGzip(), mouseX, mouseY);
        cursorY += 126 + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 126, "Classifier");
        drawDevStatPair(theme, x + 14, cursorY + 30, width - 28, "Mode", DetectionEngine.getModeDisplayName(debug.state), classifierColor);
        drawDevStatPair(theme, x + 14, cursorY + 46, width - 28, "Confidence", Integer.toString((int) Math.round(debug.confidence * 100.0D)) + "%", theme.accentStrong);
        drawDevStatPair(theme, x + 14, cursorY + 62, width - 28, "Horizontal / Vertical",
            String.format(Locale.US, "%.2f / %.2f", debug.horizontalTrend, debug.verticalTrend), theme.text);
        drawDevStatPair(theme, x + 14, cursorY + 78, width - 28, "Outward / Stair / Column",
            String.format(Locale.US, "%.0f%% / %.0f%% / %.0f%%", debug.outwardRatio * 100.0D,
                debug.staircaseRatio * 100.0D, debug.sameColumnRatio * 100.0D), theme.subtle);
        drawDevStatPair(theme, x + 14, cursorY + 94, width - 28, "Crouch / Use Rhythm",
            String.format(Locale.US, "%.0f%% / %.0f%%", debug.crouchRhythmConsistency * 100.0D,
                debug.useRhythmConsistency * 100.0D), theme.subtle);
        cursorY += 126 + UiTheme.SECTION_GAP;

        drawCard(theme, x, cursorY, width, 112, "Key States");
        drawDevStatPair(theme, x + 14, cursorY + 30, width - 28, "Sneak / Jump / Use",
            formatOnOff(debug.crouchActive) + " / " + formatOnOff(debug.jumpActive) + " / " + formatOnOff(debug.useItemActive), theme.text);
        drawDevStatPair(theme, x + 14, cursorY + 46, width - 28, "Forward / Back",
            formatOnOff(debug.forwardActive) + " / " + formatOnOff(debug.backActive), theme.text);
        drawDevStatPair(theme, x + 14, cursorY + 62, width - 28, "Left / Right",
            formatOnOff(debug.leftActive) + " / " + formatOnOff(debug.rightActive), theme.text);
        drawDevStatPair(theme, x + 14, cursorY + 78, width - 28, "Session Context",
            recorder.getDisplaySessionName(), theme.subtle);
        cursorY += 112 + UiTheme.SECTION_GAP;

        String latestSummary = getLatestSessionSummaryText();
        int latestHeight = Math.max(78, 34 + getWrappedHeight(latestSummary, width - 28));
        drawCard(theme, x, cursorY, width, latestHeight, "Latest Session");
        drawWrappedText(latestSummary, x + 14, cursorY + 30, width - 28, theme.text);
        cursorY += latestHeight + UiTheme.SECTION_GAP;

        int reasonHeight = Math.max(84, 34 + getWrappedHeight(debug.reason, width - 28));
        drawCard(theme, x, cursorY, width, reasonHeight, "Reason");
        drawWrappedText(debug.reason, x + 14, cursorY + 30, width - 28, theme.text);
        cursorY += reasonHeight + UiTheme.SECTION_GAP;

        String logPath = devRecorder.isRecording() ? devRecorder.getCurrentLogPath() : devRecorder.getLastStatusText();
        int pathHeight = Math.max(90, 34 + getWrappedHeight(logPath, width - 28));
        drawCard(theme, x, cursorY, width, pathHeight, "Dev Log");
        drawWrappedText(logPath == null ? "No dev log yet." : logPath, x + 14, cursorY + 30, width - 28, theme.muted);
        cursorY += pathHeight;

        return cursorY - startY;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        updateActiveDrag(mouseX, mouseY);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }

        int uiMouseX = toUiX(mouseX);
        int uiMouseY = toUiY(mouseY);

        if (activeModal != ModalType.NONE) {
            handleModalClick(uiMouseX, uiMouseY);
            return;
        }

        if (editUiMode && handleUiEditorClick(mouseX, mouseY)) {
            return;
        }

        if (!isInsidePanel(mouseX, mouseY)) {
            return;
        }

        if (isInside(uiMouseX, uiMouseY, getUiWidth() - 29, 22, CLOSE_SIZE, CLOSE_SIZE)) {
            closePanel();
            return;
        }

        if (isInside(uiMouseX, uiMouseY, getUiWidth() - RESIZE_SIZE - 10, getUiHeight() - RESIZE_SIZE - 10, RESIZE_SIZE + 4, RESIZE_SIZE + 4)) {
            dragMode = DragMode.RESIZE;
            resizeStartMouseX = mouseX;
            resizeStartMouseY = mouseY;
            resizeStartWidth = getEffectivePanelWidth();
            resizeStartHeight = getEffectivePanelHeight();
            return;
        }

        if (handleHeaderClick(uiMouseX, uiMouseY)) {
            return;
        }
        if (handleTabClick(uiMouseX, uiMouseY)) {
            return;
        }
        if (isInside(uiMouseX, uiMouseY, 12, 10, getUiWidth() - 24, 44)) {
            dragMode = DragMode.PANEL;
            dragOffsetX = mouseX - getPanelScreenX();
            dragOffsetY = mouseY - getPanelScreenY();
            return;
        }

        if (!isInside(uiMouseX, uiMouseY, getViewportX(), getViewportY(), getViewportWidth(), getViewportHeight())) {
            return;
        }

        int contentMouseX = toContentMouseX(uiMouseX);
        int contentMouseY = toContentMouseY(uiMouseY);

        if (currentTab == TAB_LIVE) {
            handleLiveClick(contentMouseX, contentMouseY);
        } else if (currentTab == TAB_SESSION) {
            handleSessionClick(contentMouseX, contentMouseY);
        } else if (currentTab == TAB_REVIEWS) {
            handleReviewsClick(contentMouseX, contentMouseY);
        } else if (currentTab == TAB_COMPARE) {
            handleCompareClick(contentMouseX, contentMouseY);
        } else {
            handleDevClick(contentMouseX, contentMouseY);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        dragMode = DragMode.NONE;
        config.save();
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) throws IOException {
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
                toggleModalFocus();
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
            handleKeybindCapture(keyCode);
            return;
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (editUiMode) {
                editUiMode = false;
                return;
            }
            closePanel();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private void handleLiveClick(int mouseX, int mouseY) {
        if (!isDeveloperMode()) {
            handlePlayerLiveClick(mouseX, mouseY);
            return;
        }
        int width = getViewportWidth();
        int displayY = getLiveDisplayCardY(width);
        int previewY = getLivePreviewCardY(width);
        int trainingY = previewY + getLivePreviewCardHeight(width) + UiTheme.SECTION_GAP;
        int keybindsY = trainingY + getTrainingModeCardHeight(width) + UiTheme.SECTION_GAP;
        int toolsY = keybindsY + getKeybindsCardHeight(width) + UiTheme.SECTION_GAP;
        SliderGeometry contentScaleGeometry = getSliderGeometry(14, displayY + 180, width - 28);
        SliderGeometry hudScaleGeometry = getSliderGeometry(14, displayY + 202, width - 28);
        SliderGeometry devOverlayScaleGeometry = getSliderGeometry(14, displayY + 224, width - 28);

        if (isToggleHit(mouseX, mouseY, 14, displayY + 50, width - 28)) {
            config.toggleHud();
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, displayY + 70, width - 28)) {
            config.setDevOverlayEnabled(!config.isDevOverlayEnabled());
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, displayY + 90, width - 28)) {
            config.setBlurEnabled(!config.isBlurEnabled());
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, displayY + 110, width - 28)) {
            config.setDragPreviewHintEnabled(!config.isDragPreviewHintEnabled());
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, displayY + 130, width - 28)) {
            config.setDeveloperModeEnabled(!config.isDeveloperModeEnabled());
            ensureCurrentTabVisible();
            return;
        }
        if (isInside(mouseX, mouseY, 88, displayY + 152, 22, 18)) {
            setEffectivePanelSize(getEffectivePanelWidth() - 40, getEffectivePanelHeight() - 28);
            clampPanelToScreen();
            return;
        }
        if (isInside(mouseX, mouseY, 114, displayY + 152, 54, 18)) {
            setEffectivePanelSize(scaleBaseUiSize(UiTheme.DEFAULT_PANEL_WIDTH), scaleBaseUiSize(UiTheme.DEFAULT_PANEL_HEIGHT));
            centerPanel();
            clampPanelToScreen();
            return;
        }
        if (isInside(mouseX, mouseY, 172, displayY + 152, 22, 18)) {
            setEffectivePanelSize(getEffectivePanelWidth() + 40, getEffectivePanelHeight() + 28);
            clampPanelToScreen();
            return;
        }
        if (isInside(mouseX, mouseY, contentScaleGeometry.minusX, contentScaleGeometry.buttonY, 18, 18)) {
            config.setContentScale(config.getContentScale() - SCALE_STEP);
            return;
        }
        if (isInside(mouseX, mouseY, contentScaleGeometry.plusX, contentScaleGeometry.buttonY, 18, 18)) {
            config.setContentScale(config.getContentScale() + SCALE_STEP);
            return;
        }
        if (isSliderHit(mouseX, mouseY, 14, displayY + 180, width - 28)) {
            dragMode = DragMode.CONTENT_SCALE;
            setScaleSliderFromMouse(DragMode.CONTENT_SCALE, mouseX + getViewportX());
            return;
        }
        if (isInside(mouseX, mouseY, hudScaleGeometry.minusX, hudScaleGeometry.buttonY, 18, 18)) {
            config.setHudScale(config.getHudScale() - SCALE_STEP);
            return;
        }
        if (isInside(mouseX, mouseY, hudScaleGeometry.plusX, hudScaleGeometry.buttonY, 18, 18)) {
            config.setHudScale(config.getHudScale() + SCALE_STEP);
            return;
        }
        if (isSliderHit(mouseX, mouseY, 14, displayY + 202, width - 28)) {
            dragMode = DragMode.HUD_SCALE;
            setScaleSliderFromMouse(DragMode.HUD_SCALE, mouseX + getViewportX());
            return;
        }
        if (isInside(mouseX, mouseY, devOverlayScaleGeometry.minusX, devOverlayScaleGeometry.buttonY, 18, 18)) {
            config.setDevOverlayScale(config.getDevOverlayScale() - SCALE_STEP);
            return;
        }
        if (isInside(mouseX, mouseY, devOverlayScaleGeometry.plusX, devOverlayScaleGeometry.buttonY, 18, 18)) {
            config.setDevOverlayScale(config.getDevOverlayScale() + SCALE_STEP);
            return;
        }
        if (isSliderHit(mouseX, mouseY, 14, displayY + 224, width - 28)) {
            dragMode = DragMode.DEV_OVERLAY_SCALE;
            setScaleSliderFromMouse(DragMode.DEV_OVERLAY_SCALE, mouseX + getViewportX());
            return;
        }

        if (handleTrainingModeCardClick(mouseX, mouseY, trainingY, width)) {
            return;
        }
        if (handleKeybindsCardClick(mouseX, mouseY, keybindsY, width)) {
            return;
        }

        boolean singleplayerPracticeAvailable = isSingleplayerPracticeAvailable();
        if (!singleplayerPracticeAvailable) {
            return;
        }

        int toolButtonWidth = getPracticeToolButtonWidth(width);
        if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 0), toolsY + getPracticeToolButtonY(0),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.applyPracticeWorldSetup());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 1), toolsY + getPracticeToolButtonY(0),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.setTimeDay());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 2), toolsY + getPracticeToolButtonY(0),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.clearWeather());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 0), toolsY + getPracticeToolButtonY(1),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.setPeaceful());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 1), toolsY + getPracticeToolButtonY(1),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.giveBlocks());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 2), toolsY + getPracticeToolButtonY(1),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.refillHotbarBlocks());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 0), toolsY + getPracticeToolButtonY(2),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT) && isPracticeStartActionAvailable()) {
            practiceHelper.showResult(practiceHelper.markStartPoint());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 1), toolsY + getPracticeToolButtonY(2),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT) && isPracticeReturnActionAvailable()) {
            practiceHelper.showResult(practiceHelper.resetToMarkedStart());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 2), toolsY + getPracticeToolButtonY(2),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT) && isPracticeResetActionAvailable()) {
            practiceHelper.showResult(practiceHelper.resetGuidedDrill());
        }
    }

    private void handlePlayerLiveClick(int mouseX, int mouseY) {
        int width = getViewportWidth();
        String coachStatus = engine.getCoachStatusText();
        String coachTarget = engine.getCoachTargetText();
        String coachLegend = "Green ghost = current next block. Blue ghost = later in the set. Amber = wait. Red = blocked.";
        int coachCardHeight = Math.max(150, 78 + getWrappedHeight(coachStatus, width - 28)
            + getWrappedHeight(coachTarget, width - 28)
            + getWrappedHeight(coachLegend, width - 28));
        int trainingY = coachCardHeight + UiTheme.SECTION_GAP;
        int settingsHintHeight = getWrappedHeight(
            "Theme stays in the header. Panel Scale and HUD Scale stay independent from Minecraft GUI Scale so the mod keeps a steadier release-size footprint.",
            width - 28);
        int settingsY = trainingY + getTrainingModeCardHeight(width) + UiTheme.SECTION_GAP;
        int settingsCardHeight = Math.max(164, 126 + settingsHintHeight);
        int keybindsY = settingsY + settingsCardHeight + UiTheme.SECTION_GAP;
        int toolsY = keybindsY + getKeybindsCardHeight(width) + UiTheme.SECTION_GAP;

        if (handleTrainingModeCardClick(mouseX, mouseY, trainingY, width)) {
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, settingsY + 30, width - 28)) {
            config.toggleHud();
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, settingsY + 50, width - 28)) {
            config.setDeveloperModeEnabled(!config.isDeveloperModeEnabled());
            ensureCurrentTabVisible();
            return;
        }
        if (isInside(mouseX, mouseY, width - 74, settingsY + 70, 22, 18) && config.getContentScale() > MIN_SCALE) {
            config.setContentScale(config.getContentScale() - SCALE_STEP);
            return;
        }
        if (isInside(mouseX, mouseY, width - 48, settingsY + 70, 22, 18) && config.getContentScale() < MAX_SCALE) {
            config.setContentScale(config.getContentScale() + SCALE_STEP);
            return;
        }
        if (isInside(mouseX, mouseY, width - 74, settingsY + 92, 22, 18) && config.getHudScale() > MIN_HUD_SCALE) {
            config.setHudScale(config.getHudScale() - SCALE_STEP);
            return;
        }
        if (isInside(mouseX, mouseY, width - 48, settingsY + 92, 22, 18) && config.getHudScale() < MAX_HUD_SCALE) {
            config.setHudScale(config.getHudScale() + SCALE_STEP);
            return;
        }
        if (handleKeybindsCardClick(mouseX, mouseY, keybindsY, width)) {
            return;
        }

        boolean singleplayerPracticeAvailable = isSingleplayerPracticeAvailable();
        if (!singleplayerPracticeAvailable) {
            return;
        }

        int toolButtonWidth = getPracticeToolButtonWidth(width);
        if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 0), toolsY + getPracticeToolButtonY(0),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.applyPracticeWorldSetup());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 1), toolsY + getPracticeToolButtonY(0),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.setTimeDay());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 2), toolsY + getPracticeToolButtonY(0),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.clearWeather());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 0), toolsY + getPracticeToolButtonY(1),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.setPeaceful());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 1), toolsY + getPracticeToolButtonY(1),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.giveBlocks());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 2), toolsY + getPracticeToolButtonY(1),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT)) {
            practiceHelper.showResult(practiceHelper.refillHotbarBlocks());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 0), toolsY + getPracticeToolButtonY(2),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT) && isPracticeStartActionAvailable()) {
            practiceHelper.showResult(practiceHelper.markStartPoint());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 1), toolsY + getPracticeToolButtonY(2),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT) && isPracticeReturnActionAvailable()) {
            practiceHelper.showResult(practiceHelper.resetToMarkedStart());
        } else if (isInside(mouseX, mouseY, getPracticeToolButtonX(width, 2), toolsY + getPracticeToolButtonY(2),
            toolButtonWidth, PRACTICE_TOOL_BUTTON_HEIGHT) && isPracticeResetActionAvailable()) {
            practiceHelper.showResult(practiceHelper.resetGuidedDrill());
        }
    }

    private void handleSessionClick(int mouseX, int mouseY) {
        if (!isDeveloperMode()) {
            handlePlayerSessionClick(mouseX, mouseY);
            return;
        }
        int width = getViewportWidth();
        int currentSessionHeight = getSessionOverviewHeight(width);
        int recordingY = currentSessionHeight + UiTheme.SECTION_GAP;

        if (isInside(mouseX, mouseY, 14, recordingY + 28, 118, 22) && !recorder.isRecording()) {
            openStartModal();
            return;
        }
        if (isInside(mouseX, mouseY, 138, recordingY + 28, 92, 22) && recorder.isRecording()) {
            SavedSession saved = recorder.stopSession(config);
            if (saved != null) {
                selectedReviewId = saved.id;
                openedReviewId = saved.id;
            }
            compareActive = false;
            return;
        }
        if (isInside(mouseX, mouseY, 236, recordingY + 28, 92, 22) && (recorder.hasData() || recorder.isRecording())) {
            recorder.clearSession();
            devRecorder.setSessionContextName("");
            clearLiveSelection();
            return;
        }

        if (!recorder.hasData()) {
            return;
        }

        int liveReviewY = recordingY + 96 + UiTheme.SECTION_GAP;
        int navigatorY = liveReviewY + 94;
        int segmentSliderY = liveReviewY + 118;
        ChartGeometry chart = getLiveReviewChartGeometry(0, liveReviewY, width);
        int[] series = recorder.getCurrentPlacementsPerSecondSeries(config.getReviewSegmentSeconds());
        liveTimelineOffset = clampTimelineOffset(liveTimelineOffset, series.length, width - 28);
        int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, series.length), width - 28);
        SelectionRange selection = getLiveSelectionRange();
        String selectionText = selection == null
            ? "Drag across the graph to trim or remove part of this live session."
            : "Selected range: " + formatSelectionRange(selection, recorder.getCurrentSessionStartMs());
        int selectionTextY = chart.y + chart.height + 38;
        int editButtonY = selectionTextY + getWrappedHeight(selectionText, width - 28) + 6;

        if (isInside(mouseX, mouseY, width - 44, navigatorY, 22, 18)) {
            shiftLiveTimeline(1, series.length, width - 28);
            return;
        }
        if (isInside(mouseX, mouseY, width - 70, navigatorY, 22, 18)) {
            shiftLiveTimeline(-1, series.length, width - 28);
            return;
        }
        setSegmentSliderAnchor(14, segmentSliderY, width - 28);
        if (isSliderHit(mouseX, mouseY, 14, segmentSliderY, width - 28)) {
            dragMode = DragMode.REVIEW_SEGMENT_SIZE;
            setSegmentSliderFromMouse(mouseX);
            return;
        }
        if (series.length > 0 && isInside(mouseX, mouseY, chart.x, chart.y, chart.width, chart.height)) {
            int bucket = getChartBucket(chart, mouseX, series.length, liveTimelineOffset, visibleBuckets);
            liveSelectionStartBucket = bucket;
            liveSelectionEndBucket = bucket;
            dragMode = DragMode.LIVE_GRAPH_SELECTION;
            return;
        }
        if (selection != null && isInside(mouseX, mouseY, 14, editButtonY, 94, 18)) {
            recorder.deleteCurrentSessionRange(selection.startMs, selection.endMs);
            clearLiveSelection();
            return;
        }
        if (selection != null && isInside(mouseX, mouseY, 114, editButtonY, 88, 18)) {
            recorder.trimCurrentSessionRange(selection.startMs, selection.endMs);
            clearLiveSelection();
            return;
        }
        if (selection != null && isInside(mouseX, mouseY, 208, editButtonY, 64, 18)) {
            clearLiveSelection();
        }
    }

    private void handlePlayerSessionClick(int mouseX, int mouseY) {
        int width = getViewportWidth();
        int currentSessionHeight = getSessionOverviewHeight(width);
        int recordingY = currentSessionHeight + UiTheme.SECTION_GAP;

        if (isInside(mouseX, mouseY, 14, recordingY + 28, 118, 22) && !recorder.isRecording()) {
            openStartModal();
            return;
        }
        if (isInside(mouseX, mouseY, 138, recordingY + 28, 92, 22) && recorder.isRecording()) {
            SavedSession saved = recorder.stopSession(config);
            if (saved != null) {
                selectedReviewId = saved.id;
                openedReviewId = saved.id;
            }
            compareActive = false;
            return;
        }
        if (isInside(mouseX, mouseY, 236, recordingY + 28, 92, 22) && (recorder.hasData() || recorder.isRecording())) {
            recorder.clearSession();
            devRecorder.setSessionContextName("");
            clearLiveSelection();
            return;
        }

        if (!recorder.hasData()) {
            return;
        }

        int liveReviewY = recordingY + 96 + UiTheme.SECTION_GAP;
        int navigatorY = liveReviewY + 94;
        int segmentSliderY = liveReviewY + 118;
        ChartGeometry chart = getLiveReviewChartGeometry(0, liveReviewY, width);
        int[] series = recorder.getCurrentPlacementsPerSecondSeries(config.getReviewSegmentSeconds());
        liveTimelineOffset = clampTimelineOffset(liveTimelineOffset, series.length, width - 28);
        int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, series.length), width - 28);
        SelectionRange selection = getLiveSelectionRange();
        String selectionText = selection == null
            ? "Drag across the timeline to keep or delete a part of this live run."
            : "Selected range: " + formatSelectionRange(selection, recorder.getCurrentSessionStartMs());
        int selectionTextY = chart.y + chart.height + 38;
        int editButtonY = selectionTextY + getWrappedHeight(selectionText, width - 28) + 6;

        if (isInside(mouseX, mouseY, width - 44, navigatorY, 22, 18)) {
            shiftLiveTimeline(1, series.length, width - 28);
            return;
        }
        if (isInside(mouseX, mouseY, width - 70, navigatorY, 22, 18)) {
            shiftLiveTimeline(-1, series.length, width - 28);
            return;
        }
        setSegmentSliderAnchor(14, segmentSliderY, width - 28);
        if (isSliderHit(mouseX, mouseY, 14, segmentSliderY, width - 28)) {
            dragMode = DragMode.REVIEW_SEGMENT_SIZE;
            setSegmentSliderFromMouse(mouseX);
            return;
        }
        if (series.length > 0 && isInside(mouseX, mouseY, chart.x, chart.y, chart.width, chart.height)) {
            int bucket = getChartBucket(chart, mouseX, series.length, liveTimelineOffset, visibleBuckets);
            liveSelectionStartBucket = bucket;
            liveSelectionEndBucket = bucket;
            dragMode = DragMode.LIVE_GRAPH_SELECTION;
            return;
        }
        if (selection != null && isInside(mouseX, mouseY, 14, editButtonY, 94, 18)) {
            recorder.deleteCurrentSessionRange(selection.startMs, selection.endMs);
            clearLiveSelection();
            return;
        }
        if (selection != null && isInside(mouseX, mouseY, 114, editButtonY, 88, 18)) {
            recorder.trimCurrentSessionRange(selection.startMs, selection.endMs);
            clearLiveSelection();
            return;
        }
        if (selection != null && isInside(mouseX, mouseY, 208, editButtonY, 64, 18)) {
            clearLiveSelection();
        }
    }

    private void handleReviewsClick(int mouseX, int mouseY) {
        int width = getViewportWidth();
        int cursorY = REVIEWS_HEADER_HEIGHT + UiTheme.SECTION_GAP;
        List<SavedSession> sessions = recorder.getSavedSessions();

        if (isInside(mouseX, mouseY, width - 94, 24, 80, 20)) {
            recorder.reloadSavedSessions();
            clearCompareSelections();
            selectedReviewId = "";
            clearReviewSelection();
            reconcileReviewSelections();
            return;
        }

        for (SavedSession session : sessions) {
            if (isInside(mouseX, mouseY, 14, cursorY + 76, 72, ROW_ACTION_HEIGHT)) {
                selectedReviewId = session.id;
                openedReviewId = session.id;
                clearReviewSelection();
                scrollReviewDetailIntoView(session.id);
                return;
            }
            if (isInside(mouseX, mouseY, 90, cursorY + 76, 44, ROW_ACTION_HEIGHT)) {
                selectedReviewAId = session.id;
                compareActive = false;
                return;
            }
            if (isInside(mouseX, mouseY, 138, cursorY + 76, 44, ROW_ACTION_HEIGHT)) {
                selectedReviewBId = session.id;
                compareActive = false;
                return;
            }
            if (isInside(mouseX, mouseY, 186, cursorY + 76, 58, ROW_ACTION_HEIGHT)) {
                openRenameModal(session);
                return;
            }
            if (isInside(mouseX, mouseY, 248, cursorY + 76, 52, ROW_ACTION_HEIGHT)) {
                openDeleteModal(session);
                return;
            }
            if (isInside(mouseX, mouseY, 10, cursorY + 8, width - 20, SESSION_ROW_BODY_HEIGHT)) {
                selectedReviewId = session.id;
                if (!openedReviewId.equals(session.id)) {
                    clearReviewSelection();
                }
                return;
            }
            cursorY += SESSION_ROW_HEIGHT + 8;
        }

        SavedSession openedSession = recorder.findSavedSession(openedReviewId);
        if (openedSession != null) {
            int segmentSliderY = cursorY + 126;
            if (openedSession.notes != null && !openedSession.notes.isEmpty()) {
                segmentSliderY += getWrappedHeight("Note: " + openedSession.notes, width - 28) + 8;
            }
            int navigatorY = segmentSliderY + 24;
            ChartGeometry chart = getReviewChartGeometry(0, cursorY, width, openedSession);
            int[] series = recorder.getSavedPlacementsPerSecondSeries(openedSession, config.getReviewSegmentSeconds());
            reviewTimelineOffset = clampTimelineOffset(reviewTimelineOffset, series.length, width - 28);
            int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, series.length), width - 28);
            SelectionRange selection = getReviewSelectionRange(openedSession.id);
            String selectionText = selection == null
                ? "Drag across the graph to trim or remove part of this saved review."
                : "Selected range: " + formatSelectionRange(selection, openedSession.sessionStartMs);
            int selectionY = chart.y + chart.height + 108;
            int buttonsY = selectionY + getWrappedHeight(selectionText, width - 28) + 6;

            if (isInside(mouseX, mouseY, width - 44, navigatorY, 22, 18)) {
                shiftReviewTimeline(1, series.length, width - 28);
                return;
            }
            if (isInside(mouseX, mouseY, width - 70, navigatorY, 22, 18)) {
                shiftReviewTimeline(-1, series.length, width - 28);
                return;
            }
            setSegmentSliderAnchor(14, segmentSliderY, width - 28);
            if (isSliderHit(mouseX, mouseY, 14, segmentSliderY, width - 28)) {
                dragMode = DragMode.REVIEW_SEGMENT_SIZE;
                setSegmentSliderFromMouse(mouseX);
                return;
            }
            if (series.length > 0 && isInside(mouseX, mouseY, chart.x, chart.y, chart.width, chart.height)) {
                int bucket = getChartBucket(chart, mouseX, series.length, reviewTimelineOffset, visibleBuckets);
                reviewSelectionSessionId = openedSession.id;
                reviewSelectionStartBucket = bucket;
                reviewSelectionEndBucket = bucket;
                dragMode = DragMode.REVIEW_GRAPH_SELECTION;
                return;
            }
            if (selection != null && isInside(mouseX, mouseY, 14, buttonsY, 94, 18)) {
                SavedSession edited = recorder.deleteSavedSessionRange(openedSession.id, selection.startMs, selection.endMs);
                clearReviewSelection();
                if (edited != null) {
                    selectedReviewId = edited.id;
                    openedReviewId = edited.id;
                }
                reconcileReviewSelections();
                return;
            }
            if (selection != null && isInside(mouseX, mouseY, 114, buttonsY, 88, 18)) {
                SavedSession edited = recorder.trimSavedSessionRange(openedSession.id, selection.startMs, selection.endMs);
                clearReviewSelection();
                if (edited != null) {
                    selectedReviewId = edited.id;
                    openedReviewId = edited.id;
                }
                reconcileReviewSelections();
                return;
            }
            if (selection != null && isInside(mouseX, mouseY, 208, buttonsY, 64, 18)) {
                clearReviewSelection();
                return;
            }
            cursorY += getOpenedReviewDetailHeight(width, openedSession);
        }

        int resetCardY = getReviewsResetCardY(width, sessions);
        if (isInside(mouseX, mouseY, 14, resetCardY + 28, 124, 22)) {
            openResetModal();
        }
    }

    private void handleCompareClick(int mouseX, int mouseY) {
        if (isInside(mouseX, mouseY, 14, 72, 126, 20) && canCompareSelections()) {
            compareActive = true;
            return;
        }
        if (isInside(mouseX, mouseY, 146, 72, 96, 20)) {
            clearCompareSelections();
            return;
        }
        if (isInside(mouseX, mouseY, 248, 72, 94, 20)) {
            recorder.reloadSavedSessions();
            clearCompareSelections();
            clearReviewSelection();
            reconcileReviewSelections();
        }
    }

    private void handleDevClick(int mouseX, int mouseY) {
        int width = getViewportWidth();

        if (isInside(mouseX, mouseY, 14, 30, 94, 22) && !devRecorder.isRecording()) {
            devRecorder.startSession(config.getDevCurrentLabel());
            return;
        }
        if (isInside(mouseX, mouseY, 114, 30, 78, 22) && devRecorder.isRecording()) {
            devRecorder.stopSession();
            return;
        }
        if (isInside(mouseX, mouseY, 198, 30, 108, 22)) {
            devRecorder.setCurrentLabel(GroundTruthLabel.SPEED_BRIDGE);
            return;
        }
        if (isInside(mouseX, mouseY, 312, 30, 108, 22)) {
            devRecorder.setCurrentLabel(GroundTruthLabel.ONE_STACK);
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, 78, width - 28)) {
            config.setDevVerboseTickLogging(!config.isDevVerboseTickLogging());
            return;
        }
        if (isToggleHit(mouseX, mouseY, 14, 98, width - 28)) {
            config.setDevUseGzip(!config.isDevUseGzip());
        }
    }

    private boolean handleHeaderClick(int mouseX, int mouseY) {
        if (isInside(mouseX, mouseY, getUiWidth() - 124, 18, 42, 18)) {
            config.setTheme(Theme.GLASS);
            return true;
        }
        if (isInside(mouseX, mouseY, getUiWidth() - 78, 18, 46, 18)) {
            config.setTheme(Theme.MINECRAFT);
            return true;
        }
        return false;
    }

    private boolean handleTabClick(int mouseX, int mouseY) {
        int[] visibleTabs = getVisibleTabs();
        int gap = 8;
        int tabWidth = (getUiWidth() - CONTENT_PADDING * 2 - gap * (visibleTabs.length - 1)) / visibleTabs.length;
        int startX = CONTENT_PADDING;

        for (int index = 0; index < visibleTabs.length; index++) {
            int tabId = visibleTabs[index];
            int tabX = startX + index * (tabWidth + gap);
            if (isInside(mouseX, mouseY, tabX, 58, tabWidth, TAB_HEIGHT)) {
                config.setTabScrollOffset(currentTab, tabScroll[currentTab]);
                currentTab = tabId;
                config.setLastPanelTab(tabId);
                tabScroll[currentTab] = Math.max(0, config.getTabScrollOffset(currentTab));
                clampScroll(tabId);
                return true;
            }
        }
        return false;
    }

    private void openStartModal() {
        activeModal = ModalType.START_SESSION;
        modalSessionId = "";
        createModalFields(recorder.suggestSessionName(engine.getState()), "");
        if (modalNameField != null) {
            modalNameField.setFocused(true);
        }
        if (modalNoteField != null) {
            modalNoteField.setFocused(false);
        }
    }

    private void openRenameModal(SavedSession session) {
        activeModal = ModalType.RENAME_SESSION;
        modalSessionId = session == null ? "" : session.id;
        createModalFields(session == null ? "" : session.displayName, "");
        if (modalNameField != null) {
            modalNameField.setFocused(true);
        }
    }

    private void openDeleteModal(SavedSession session) {
        activeModal = ModalType.DELETE_SESSION;
        modalSessionId = session == null ? "" : session.id;
        createModalFields("", "");
    }

    private void openResetModal() {
        activeModal = ModalType.RESET_MOD_DATA;
        modalSessionId = "";
        createModalFields("", "");
    }

    private void openAdvancedMultiplayerModal() {
        activeModal = ModalType.ADVANCED_MULTIPLAYER;
        modalSessionId = "";
        createModalFields("", "");
    }

    private void createModalFields(String name, String note) {
        modalNameField = new GuiTextField(0, fontRendererObj, 0, 0, 220, 18);
        modalNameField.setMaxStringLength(64);
        modalNameField.setEnableBackgroundDrawing(false);
        modalNameField.setText(name == null ? "" : name);
        modalNoteField = new GuiTextField(1, fontRendererObj, 0, 0, 220, 18);
        modalNoteField.setMaxStringLength(96);
        modalNoteField.setEnableBackgroundDrawing(false);
        modalNoteField.setText(note == null ? "" : note);
    }

    private void closeModal() {
        activeModal = ModalType.NONE;
        modalSessionId = "";
        modalNameField = null;
        modalNoteField = null;
    }

    private void confirmModal() {
        if (activeModal == ModalType.START_SESSION) {
            String name = modalNameField == null ? "" : modalNameField.getText();
            String note = modalNoteField == null ? "" : modalNoteField.getText();
            recorder.startSession(name, note);
            devRecorder.setSessionContextName(recorder.getDisplaySessionName());
            clearLiveSelection();
            currentTab = TAB_SESSION;
            config.setLastPanelTab(TAB_SESSION);
            closeModal();
            return;
        }
        if (activeModal == ModalType.RENAME_SESSION) {
            recorder.renameSavedSession(modalSessionId, modalNameField == null ? "" : modalNameField.getText());
            reconcileReviewSelections();
            closeModal();
            return;
        }
        if (activeModal == ModalType.DELETE_SESSION) {
            String deletedId = modalSessionId;
            if (recorder.deleteSavedSession(modalSessionId)) {
                if (deletedId.equals(openedReviewId)) {
                    openedReviewId = "";
                    clearReviewSelection();
                }
                if (deletedId.equals(selectedReviewId)) {
                    selectedReviewId = "";
                }
                if (deletedId.equals(selectedReviewAId) || deletedId.equals(selectedReviewBId)) {
                    clearCompareSelections();
                }
            }
            reconcileReviewSelections();
            closeModal();
            return;
        }
        if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            config.setMultiplayerSafeMode(false);
            keybindStatusText = "Advanced multiplayer mode enabled.";
            closeModal();
            return;
        }
        if (activeModal == ModalType.RESET_MOD_DATA) {
            recorder.resetAllData();
            devRecorder.resetStoredLogs();
            devRecorder.setSessionContextName("");
            clearCompareSelections();
            clearLiveSelection();
            clearReviewSelection();
            selectedReviewId = "";
            openedReviewId = "";
            compareActive = false;
            config.resetModData();
            currentTab = TAB_LIVE;
            closeModal();
            closePanel();
        }
    }

    private void toggleModalFocus() {
        if (modalNameField != null && modalNoteField != null && activeModal == ModalType.START_SESSION) {
            boolean focusName = modalNameField.isFocused();
            modalNameField.setFocused(!focusName);
            modalNoteField.setFocused(focusName);
        }
    }

    private void handleModalClick(int mouseX, int mouseY) {
        int modalWidth = MODAL_WIDTH;
        int modalHeight = getModalHeight();
        int modalX = (getUiWidth() - modalWidth) / 2;
        int modalY = (getUiHeight() - modalHeight) / 2;

        if (!isInside(mouseX, mouseY, modalX, modalY, modalWidth, modalHeight)) {
            closeModal();
            return;
        }

        if (isInside(mouseX, mouseY, modalX + 20, modalY + modalHeight - 34, 92, 20)) {
            confirmModal();
            return;
        }
        if (isInside(mouseX, mouseY, modalX + 118, modalY + modalHeight - 34, 72, 20)) {
            closeModal();
            return;
        }

        if (modalNameField != null && activeModal != ModalType.DELETE_SESSION
            && activeModal != ModalType.RESET_MOD_DATA
            && activeModal != ModalType.ADVANCED_MULTIPLAYER) {
            modalNameField.mouseClicked(mouseX, mouseY, 0);
        }
        if (modalNoteField != null && activeModal == ModalType.START_SESSION) {
            modalNoteField.mouseClicked(mouseX, mouseY, 0);
        }
    }

    private void drawModal(UiTheme theme, int uiWidth, int uiHeight, int mouseX, int mouseY) {
        int modalWidth = MODAL_WIDTH;
        int modalHeight = getModalHeight();
        int modalX = (uiWidth - modalWidth) / 2;
        int modalY = (uiHeight - modalHeight) / 2;
        UiDraw.drawRoundedRect(0, 0, uiWidth, uiHeight, 0, UiDraw.withAlpha(0xFF000000, 90));
        UiDraw.drawCardSurface(theme, modalX, modalY, modalWidth, modalHeight, 10);

        String title = activeModal == ModalType.START_SESSION ? "Start Recording"
            : activeModal == ModalType.RENAME_SESSION ? "Rename Session" : "Delete Session";
        if (activeModal == ModalType.RESET_MOD_DATA) {
            title = "Reset Mod Data";
        } else if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            title = "Enable Advanced Mode";
        }
        String subtitle = activeModal == ModalType.START_SESSION
            ? "Confirm a session name before recording begins."
            : activeModal == ModalType.RENAME_SESSION
                ? "Update the saved session display name."
                : "Delete this saved session from disk.";
        if (activeModal == ModalType.RESET_MOD_DATA) {
            subtitle = "Clear Ghost Bridge Coach data and return to a first-use state.";
        } else if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            subtitle = "Advanced multiplayer mode relaxes server-safe guardrails.";
        }
        fontRendererObj.drawString(title, modalX + 16, modalY + 16, theme.text);
        drawWrappedText(subtitle, modalX + 16, modalY + 30, modalWidth - 32, theme.subtle);

        if (activeModal == ModalType.RESET_MOD_DATA) {
            drawWrappedText("This removes Ghost Bridge Coach config, saved sessions, compare selections, panel layout state, first-run hint state, and dev logs. Minecraft settings stay untouched.",
                modalX + 16, modalY + 58, modalWidth - 32, theme.text);
        } else if (activeModal == ModalType.ADVANCED_MULTIPLAYER) {
            drawWrappedText("Safe Mode stays on by default. Turning it off can make multiplayer live-start less conservative, but server behavior is not guaranteed safe. Teleports and world-reset helpers still stay disabled on servers.",
                modalX + 16, modalY + 58, modalWidth - 32, theme.text);
        } else if (activeModal != ModalType.DELETE_SESSION) {
            fontRendererObj.drawString("Session Name", modalX + 16, modalY + 56, theme.subtle);
            drawField(theme, modalX + 16, modalY + 68, modalWidth - 32, 20, modalNameField, mouseX, mouseY);
            if (modalNameField != null) {
                modalNameField.drawTextBox();
            }

            if (activeModal == ModalType.START_SESSION) {
                fontRendererObj.drawString("Optional Note", modalX + 16, modalY + 100, theme.subtle);
                drawField(theme, modalX + 16, modalY + 112, modalWidth - 32, 20, modalNoteField, mouseX, mouseY);
                if (modalNoteField != null) {
                    modalNoteField.drawTextBox();
                }
            }
        } else {
            SavedSession session = recorder.findSavedSession(modalSessionId);
            drawWrappedText(session == null ? "Delete this saved session?" : session.displayName,
                modalX + 16, modalY + 56, modalWidth - 32, theme.text);
        }

        drawButton(theme, modalX + 20, modalY + modalHeight - 34, 92, 20,
            activeModal == ModalType.DELETE_SESSION ? "Delete"
                : activeModal == ModalType.RESET_MOD_DATA ? "Reset"
                : activeModal == ModalType.ADVANCED_MULTIPLAYER ? "Enable"
                : "Confirm",
            activeModal == ModalType.DELETE_SESSION || activeModal == ModalType.RESET_MOD_DATA || activeModal == ModalType.ADVANCED_MULTIPLAYER
                ? ButtonStyle.DANGER : ButtonStyle.PRIMARY,
            mouseX, mouseY, true);
        drawButton(theme, modalX + 118, modalY + modalHeight - 34, 72, 20, "Cancel", ButtonStyle.SECONDARY, mouseX, mouseY, true);
    }

    private void drawSessionRow(UiTheme theme, int x, int y, int width, int mouseX, int mouseY, SavedSession session) {
        ReviewStats stats = recorder.getReviewStats(session);
        boolean open = session.id.equals(openedReviewId);
        boolean selected = session.id.equals(selectedReviewId);
        boolean selectedA = session.id.equals(selectedReviewAId);
        boolean selectedB = session.id.equals(selectedReviewBId);
        if (lightweightFrame) {
            UiDraw.drawRoundedRect(x, y, width, SESSION_ROW_HEIGHT, UiTheme.CARD_RADIUS, theme.cardFill);
            UiDraw.drawRectOutline(x, y, width, SESSION_ROW_HEIGHT, 1, theme.cardBorder);
        } else {
            UiDraw.drawCardSurface(theme, x, y, width, SESSION_ROW_HEIGHT, UiTheme.CARD_RADIUS);
        }
        if (open) {
            UiDraw.drawRectOutline(x, y, width, SESSION_ROW_HEIGHT, 1, theme.toggleOn);
        } else if (selected) {
            UiDraw.drawRectOutline(x, y, width, SESSION_ROW_HEIGHT, 1, theme.cardBorder);
        }
        fontRendererObj.drawString(trimToWidth(session.displayName, width - 190), x + 14, y + 12, theme.text);
        fontRendererObj.drawString(formatTimestamp(session.createdAtMs), x + 14, y + 28, theme.subtle);
        fontRendererObj.drawString(formatDuration(session.duration) + "  |  " + session.placementCount + " placements", x + 14, y + 42, theme.subtle);
        if (session.notes != null && !session.notes.isEmpty()) {
            fontRendererObj.drawString(trimToWidth("Note: " + session.notes, width - 36), x + 14, y + 56, theme.muted);
        }
        UiDraw.drawRoundedRect(x + width - 112, y + 10, 96, 12, 6, UiDraw.withAlpha(theme.accentStrong, 70));
        drawCenteredString(trimToWidth(session.summaryTag, 90), x + width - 64, y + 14, theme.accentStrong);
        drawButton(theme, x + 14, y + 76, 72, ROW_ACTION_HEIGHT, "Open Review",
            open ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 90, y + 76, 44, ROW_ACTION_HEIGHT, "A",
            selectedA ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 138, y + 76, 44, ROW_ACTION_HEIGHT, "B",
            selectedB ? ButtonStyle.PRIMARY : ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 186, y + 76, 58, ROW_ACTION_HEIGHT, "Rename", ButtonStyle.SECONDARY, mouseX, mouseY, true);
        drawButton(theme, x + 248, y + 76, 52, ROW_ACTION_HEIGHT, "Delete", ButtonStyle.DANGER, mouseX, mouseY, true);
        int badgeRight = x + width - 14;
        if (selectedB) {
            badgeRight = drawStatusBadge(theme, badgeRight, y + 78, "B", theme.warning);
        }
        if (selectedA) {
            badgeRight = drawStatusBadge(theme, badgeRight, y + 78, "A", theme.success);
        }
        if (selected) {
            badgeRight = drawStatusBadge(theme, badgeRight, y + 78, "Selected", theme.subtle);
        }
        if (open) {
            drawStatusBadge(theme, badgeRight, y + 78, "Open", theme.accentStrong);
        }
    }

    private void drawCard(UiTheme theme, int x, int y, int width, int height, String title) {
        if (lightweightFrame) {
            UiDraw.drawRoundedRect(x, y, width, height, UiTheme.CARD_RADIUS, theme.cardFill);
            UiDraw.drawRectOutline(x, y, width, height, 1, theme.cardBorder);
        } else {
            UiDraw.drawCardSurface(theme, x, y, width, height, UiTheme.CARD_RADIUS);
        }
        fontRendererObj.drawString(title, x + UiTheme.PADDING, y + 11, theme.text);
        UiDraw.drawRoundedRect(x + UiTheme.PADDING, y + 23, 28, 2, 1, UiDraw.withAlpha(theme.accentStrong, 150));
    }

    private void drawButton(UiTheme theme, int x, int y, int width, int height, String label, ButtonStyle style,
                            int mouseX, int mouseY, boolean enabled) {
        boolean hovered = enabled && isInside(mouseX, mouseY, x, y, width, height);
        int fill = style == ButtonStyle.PRIMARY ? theme.accentFill
            : style == ButtonStyle.DANGER ? UiDraw.withAlpha(theme.error, 96)
            : theme.pill;
        if (hovered) {
            fill = UiDraw.lighten(fill, 0.12F);
        }
        if (!enabled) {
            fill = UiDraw.withAlpha(theme.pill, 70);
        }
        UiDraw.drawRoundedRect(x, y, width, height, 8, fill);
        UiDraw.drawRectOutline(x, y, width, height, 1, hovered ? UiDraw.withAlpha(theme.text, 54)
            : style == ButtonStyle.PRIMARY ? theme.accentStrong : theme.cardBorder);
        drawCenteredString(trimToWidth(label, width - 8), x + width / 2, y + 6, enabled ? theme.text : theme.muted);
    }

    private void drawToggle(UiTheme theme, int x, int y, int width, String label, boolean value, int mouseX, int mouseY) {
        boolean hovered = isToggleHit(mouseX, mouseY, x, y, width);
        UiDraw.drawRoundedRect(x, y, width, 20, 8, hovered ? theme.tabHover : theme.tabIdle);
        UiDraw.drawRectOutline(x, y, width, 20, 1, hovered ? UiDraw.withAlpha(theme.text, 38) : theme.cardBorder);
        fontRendererObj.drawString(label, x + 10, y + 7, theme.text);
        int trackColor = value ? theme.toggleOn : theme.toggleOff;
        int trackX = x + width - 44;
        UiDraw.drawRoundedRect(trackX, y + 4, 34, 12, 6, value ? UiDraw.withAlpha(trackColor, 210) : trackColor);
        UiDraw.drawRoundedRect(trackX + (value ? 20 : 2), y + 6, 8, 8, 4, theme.text);
        fontRendererObj.drawString(value ? "On" : "Off", trackX - 22, y + 7, value ? theme.accentStrong : theme.muted);
    }

    private void drawScalePreviewCard(UiTheme theme, int x, int y, int width) {
        int cardHeight = getLivePreviewCardHeight(width);
        int columnGap = 12;
        int bodyY = y + 54;
        int previewHeight = cardHeight - 68;
        int previewWidth = (width - 28 - columnGap) / 2;

        drawCard(theme, x, y, width, cardHeight, "Scale Preview");
        drawWrappedText("Preview updates live while you adjust Panel Scale and HUD Scale. The real overlay still stays hidden while the panel is open.",
            x + 14, y + 30, width - 28, theme.muted);
        drawHudPreview(theme, x + 14, bodyY, previewWidth, previewHeight);
        drawContentPreview(theme, x + 14 + previewWidth + columnGap, bodyY, previewWidth, previewHeight);
    }

    private void drawHudPreview(UiTheme theme, int x, int y, int width, int height) {
        int innerX = x + 10;
        int innerY = y + 22;
        int rawWidth = 124;
        int rawHeight = 46;
        float previewScale = Math.min((width - 20) / (float) rawWidth,
            Math.min((height - 32) / (float) rawHeight, 0.60F * config.getHudScale()));
        previewScale = Math.max(0.36F, previewScale);
        String stateText = trimToWidth(DetectionEngine.getStateDisplayName(engine.getState()), 44);
        String rateText = trimToWidth(engine.getPlacementsPerSecond() + " placements/s", 112);
        String confidenceText = Integer.toString((int) Math.round(engine.getLastDebugSnapshot().confidence * 100.0D)) + "%";

        UiDraw.drawRoundedRect(x, y, width, height, 8, theme.graphBackdrop);
        UiDraw.drawRectOutline(x, y, width, height, 1, theme.cardBorder);
        fontRendererObj.drawString("HUD Preview", x + 10, y + 8, theme.subtle);
        fontRendererObj.drawString(String.format(Locale.US, "%.2fx", config.getHudScale()), x + width - 34, y + 8, theme.text);

        GlStateManager.pushMatrix();
        GlStateManager.translate(innerX, innerY, 0.0F);
        GlStateManager.scale(previewScale, previewScale, 1.0F);
        UiDraw.drawRoundedRect(0, 0, rawWidth, rawHeight, 8, theme.cardFill);
        UiDraw.drawRectOutline(0, 0, rawWidth, rawHeight, 1, theme.cardBorder);
        UiDraw.drawRoundedRect(8, 7, 68, 12, 6, UiDraw.withAlpha(theme.accentStrong, 72));
        fontRendererObj.drawString("BridgeLab", 10, 9, theme.text);
        UiDraw.drawRoundedRect(rawWidth - 52, 8, 42, 12, 6,
            UiDraw.withAlpha(getStateColor(theme, engine.getState()), 68));
        fontRendererObj.drawString(stateText, rawWidth - 48, 10, getStateColor(theme, engine.getState()));
        fontRendererObj.drawString(rateText, 10, 25, theme.text);
        fontRendererObj.drawString(confidenceText, rawWidth - fontRendererObj.getStringWidth(confidenceText) - 10, 25, theme.subtle);
        fontRendererObj.drawString(trimToWidth("Coach hint spacing preview", rawWidth - 20), 10, 38, theme.muted);
        GlStateManager.popMatrix();
    }

    private void drawContentPreview(UiTheme theme, int x, int y, int width, int height) {
        int innerX = x + 10;
        int innerY = y + 22;
        int rawWidth = 142;
        int rawHeight = 60;
        float previewScale = Math.min((width - 20) / (float) rawWidth,
            Math.min((height - 32) / (float) rawHeight, 0.66F * config.getContentScale()));
        previewScale = Math.max(0.38F, previewScale);

        UiDraw.drawRoundedRect(x, y, width, height, 8, theme.graphBackdrop);
        UiDraw.drawRectOutline(x, y, width, height, 1, theme.cardBorder);
        fontRendererObj.drawString("Content Preview", x + 10, y + 8, theme.subtle);
        fontRendererObj.drawString(String.format(Locale.US, "%.2fx", config.getContentScale()), x + width - 34, y + 8, theme.text);

        GlStateManager.pushMatrix();
        GlStateManager.translate(innerX, innerY, 0.0F);
        GlStateManager.scale(previewScale, previewScale, 1.0F);
        UiDraw.drawRoundedRect(0, 0, rawWidth, rawHeight, 8, theme.cardFill);
        UiDraw.drawRectOutline(0, 0, rawWidth, rawHeight, 1, theme.cardBorder);
        fontRendererObj.drawString("Review Card", 10, 9, theme.text);
        fontRendererObj.drawString("Summary", 10, 24, theme.subtle);
        fontRendererObj.drawString("Speed Bridge", 64, 24, theme.accentStrong);
        UiDraw.drawRoundedRect(10, 36, 88, 6, 3, theme.scrollTrack);
        UiDraw.drawRoundedRect(10, 36, 54, 6, 3, theme.toggleOn);
        UiDraw.drawRoundedRect(104, 34, 28, 10, 5, theme.pill);
        drawCenteredString("Edit", 118, 37, theme.text);
        fontRendererObj.drawString(trimToWidth("Spacing and text wrap preview", rawWidth - 20), 10, 49, theme.muted);
        GlStateManager.popMatrix();
    }

    private void drawUiEditorOverlay(UiTheme theme, int mouseX, int mouseY) {
        if (dragMode != DragMode.HUD_EDIT && dragMode != DragMode.DEV_OVERLAY_EDIT) {
            uiEditorSnapGuideX = Integer.MIN_VALUE;
            uiEditorSnapGuideY = Integer.MIN_VALUE;
        }
        LiveHudRenderer.HudBounds hudBounds = getHudEditorBounds();
        LiveHudRenderer.HudBounds devBounds = getDevOverlayEditorBounds();
        boolean hudCenteredX = isNearEditorCenter(hudBounds.x, hudBounds.width, width);
        boolean hudCenteredY = isNearEditorCenter(hudBounds.y, hudBounds.height, height);
        boolean devCenteredX = isNearEditorCenter(devBounds.x, devBounds.width, width);
        boolean devCenteredY = isNearEditorCenter(devBounds.y, devBounds.height, height);
        int verticalGuideColor = (hudCenteredX || devCenteredX || dragMode == DragMode.HUD_EDIT || dragMode == DragMode.DEV_OVERLAY_EDIT)
            ? UiDraw.withAlpha(theme.toggleOn, 150) : UiDraw.withAlpha(theme.cardBorder, 72);
        int horizontalGuideColor = (hudCenteredY || devCenteredY || dragMode == DragMode.HUD_EDIT || dragMode == DragMode.DEV_OVERLAY_EDIT)
            ? UiDraw.withAlpha(theme.toggleOn, 150) : UiDraw.withAlpha(theme.cardBorder, 72);

        UiDraw.drawRect(width / 2, 0, 1, height, verticalGuideColor);
        UiDraw.drawRect(0, height / 2, width, 1, horizontalGuideColor);
        if (uiEditorSnapGuideX != Integer.MIN_VALUE && uiEditorSnapGuideX != width / 2) {
            UiDraw.drawRect(uiEditorSnapGuideX, 0, 1, height, UiDraw.withAlpha(theme.accentStrong, 126));
        }
        if (uiEditorSnapGuideY != Integer.MIN_VALUE && uiEditorSnapGuideY != height / 2) {
            UiDraw.drawRect(0, uiEditorSnapGuideY, width, 1, UiDraw.withAlpha(theme.accentStrong, 126));
        }
        int editHintWidth = Math.max(220, Math.min(width - 24, 350));
        UiDraw.drawRoundedRect(12, 12, editHintWidth, 20, 8, UiDraw.withAlpha(theme.cardFill, 196));
        UiDraw.drawRectOutline(12, 12, editHintWidth, 20, 1, theme.cardBorder);
        fontRendererObj.drawString(
            trimToWidth("Edit UI: drag boxes to move. Use +/- inside HUD and Dev Overlay to resize.", editHintWidth - 16),
            20, 18, theme.text);

        drawUiEditorBox(theme, hudBounds, "Main HUD" + (config.isHudEnabled() ? "" : " (hidden)"),
            dragMode == DragMode.HUD_EDIT, mouseX, mouseY, theme.toggleOn, true);
        drawUiEditorBox(theme, devBounds, "Dev Overlay" + (config.isDevOverlayEnabled() ? "" : " (hidden)"),
            dragMode == DragMode.DEV_OVERLAY_EDIT, mouseX, mouseY, theme.warning, false);
    }

    private void drawUiEditorBox(UiTheme theme, LiveHudRenderer.HudBounds bounds, String label,
                                 boolean active, int mouseX, int mouseY, int accentColor, boolean hudElement) {
        int safeWidth = Math.max(72, bounds.width);
        int safeHeight = Math.max(28, bounds.height);
        boolean hovered = isInside(mouseX, mouseY, bounds.x, bounds.y, safeWidth, safeHeight);
        int outline = active ? accentColor : hovered ? UiDraw.lighten(accentColor, 0.18F) : UiDraw.withAlpha(accentColor, 140);
        UiDraw.drawRoundedRect(bounds.x, bounds.y, safeWidth, safeHeight, 8, UiDraw.withAlpha(accentColor, active ? 48 : 28));
        UiDraw.drawRectOutline(bounds.x, bounds.y, safeWidth, safeHeight, 1, outline);
        UiDraw.drawRoundedRect(bounds.x + 6, bounds.y + 6,
            Math.min(safeWidth - 12, Math.max(70, fontRendererObj.getStringWidth(label) + 12)), 14, 6,
            UiDraw.withAlpha(theme.cardFill, 220));
        fontRendererObj.drawString(trimToWidth(label, safeWidth - 24), bounds.x + 12, bounds.y + 10, theme.text);
        drawUiEditorScaleControls(theme, bounds, accentColor, safeWidth, safeHeight,
            active ? theme.text : theme.subtle, hudElement);
    }

    private boolean handleUiEditorClick(int mouseX, int mouseY) {
        LiveHudRenderer.HudBounds hudBounds = getHudEditorBounds();
        if (handleUiEditorScaleClick(mouseX, mouseY, hudBounds, true)) {
            clearKeybindCapture();
            return true;
        }

        LiveHudRenderer.HudBounds devBounds = getDevOverlayEditorBounds();
        if (handleUiEditorScaleClick(mouseX, mouseY, devBounds, false)) {
            clearKeybindCapture();
            return true;
        }

        return beginUiEditorDrag(mouseX, mouseY);
    }

    private boolean beginUiEditorDrag(int mouseX, int mouseY) {
        LiveHudRenderer.HudBounds hudBounds = getHudEditorBounds();
        if (isInside(mouseX, mouseY, hudBounds.x, hudBounds.y, Math.max(72, hudBounds.width), Math.max(28, hudBounds.height))) {
            dragMode = DragMode.HUD_EDIT;
            dragOffsetX = mouseX - hudBounds.x;
            dragOffsetY = mouseY - hudBounds.y;
            clearKeybindCapture();
            return true;
        }

        LiveHudRenderer.HudBounds devBounds = getDevOverlayEditorBounds();
        if (isInside(mouseX, mouseY, devBounds.x, devBounds.y, Math.max(72, devBounds.width), Math.max(28, devBounds.height))) {
            dragMode = DragMode.DEV_OVERLAY_EDIT;
            dragOffsetX = mouseX - devBounds.x;
            dragOffsetY = mouseY - devBounds.y;
            clearKeybindCapture();
            return true;
        }
        return false;
    }

    private LiveHudRenderer.HudBounds getHudEditorBounds() {
        LiveHudRenderer.HudBounds bounds = hudRenderer == null ? null : hudRenderer.getHudBounds();
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0) {
            return new LiveHudRenderer.HudBounds(
                LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getHudX()),
                LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getHudY()),
                196,
                58);
        }
        return bounds;
    }

    private LiveHudRenderer.HudBounds getDevOverlayEditorBounds() {
        GhostBridgeCoach mod = GhostBridgeCoach.getInstance();
        LiveHudRenderer.HudBounds bounds = mod != null && mod.getEventHandler() != null
            ? mod.getEventHandler().getDevOverlayBounds()
            : null;
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0) {
            return new LiveHudRenderer.HudBounds(
                LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayX()),
                LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayY()),
                230,
                108);
        }
        return bounds;
    }

    private void moveUiEditorBox(DragMode mode, int mouseX, int mouseY) {
        LiveHudRenderer.HudBounds bounds = mode == DragMode.HUD_EDIT ? getHudEditorBounds() : getDevOverlayEditorBounds();
        LiveHudRenderer.HudBounds otherBounds = mode == DragMode.HUD_EDIT ? getDevOverlayEditorBounds() : getHudEditorBounds();
        uiEditorSnapGuideX = Integer.MIN_VALUE;
        uiEditorSnapGuideY = Integer.MIN_VALUE;
        int nextX = snapEditorCoordinate(mouseX - dragOffsetX, bounds.width, width, otherBounds.x, otherBounds.width, true);
        int nextY = snapEditorCoordinate(mouseY - dragOffsetY, bounds.height, height, otherBounds.y, otherBounds.height, false);
        if (mode == DragMode.HUD_EDIT) {
            config.setHudX(LiveHudRenderer.unscaleBaseUiCoordinate(mc, nextX));
            config.setHudY(LiveHudRenderer.unscaleBaseUiCoordinate(mc, nextY));
            return;
        }
        config.setDevOverlayX(LiveHudRenderer.unscaleBaseUiCoordinate(mc, nextX));
        config.setDevOverlayY(LiveHudRenderer.unscaleBaseUiCoordinate(mc, nextY));
    }

    private boolean handleUiEditorScaleClick(int mouseX, int mouseY, LiveHudRenderer.HudBounds bounds, boolean hudElement) {
        int safeWidth = Math.max(72, bounds.width);
        int safeHeight = Math.max(28, bounds.height);
        int controlsWidth = UI_EDITOR_SCALE_BUTTON_SIZE * 2 + UI_EDITOR_SCALE_LABEL_WIDTH + UI_EDITOR_SCALE_CONTROL_GAP * 2;
        int controlX = bounds.x + Math.max(8, safeWidth - controlsWidth - 8);
        int controlY = bounds.y + Math.max(8, safeHeight - UI_EDITOR_SCALE_BUTTON_SIZE - 8);
        if (isInside(mouseX, mouseY, controlX, controlY, UI_EDITOR_SCALE_BUTTON_SIZE, UI_EDITOR_SCALE_BUTTON_SIZE)) {
            if (hudElement) {
                config.setHudScale(config.getHudScale() - SCALE_STEP);
            } else {
                config.setDevOverlayScale(config.getDevOverlayScale() - SCALE_STEP);
            }
            return true;
        }
        int plusX = controlX + UI_EDITOR_SCALE_BUTTON_SIZE + UI_EDITOR_SCALE_CONTROL_GAP + UI_EDITOR_SCALE_LABEL_WIDTH
            + UI_EDITOR_SCALE_CONTROL_GAP;
        if (isInside(mouseX, mouseY, plusX, controlY, UI_EDITOR_SCALE_BUTTON_SIZE, UI_EDITOR_SCALE_BUTTON_SIZE)) {
            if (hudElement) {
                config.setHudScale(config.getHudScale() + SCALE_STEP);
            } else {
                config.setDevOverlayScale(config.getDevOverlayScale() + SCALE_STEP);
            }
            return true;
        }
        return false;
    }

    private void drawUiEditorScaleControls(UiTheme theme, LiveHudRenderer.HudBounds bounds, int accentColor,
                                           int safeWidth, int safeHeight, int textColor, boolean hudElement) {
        int controlsWidth = UI_EDITOR_SCALE_BUTTON_SIZE * 2 + UI_EDITOR_SCALE_LABEL_WIDTH + UI_EDITOR_SCALE_CONTROL_GAP * 2;
        int controlX = bounds.x + Math.max(8, safeWidth - controlsWidth - 8);
        int controlY = bounds.y + Math.max(8, safeHeight - UI_EDITOR_SCALE_BUTTON_SIZE - 8);
        float scaleValue = hudElement ? config.getHudScale() : config.getDevOverlayScale();
        drawButton(theme, controlX, controlY, UI_EDITOR_SCALE_BUTTON_SIZE, UI_EDITOR_SCALE_BUTTON_SIZE, "-",
            ButtonStyle.SECONDARY, -1, -1, true);
        int labelX = controlX + UI_EDITOR_SCALE_BUTTON_SIZE + UI_EDITOR_SCALE_CONTROL_GAP;
        UiDraw.drawRoundedRect(labelX, controlY, UI_EDITOR_SCALE_LABEL_WIDTH, UI_EDITOR_SCALE_BUTTON_SIZE, 6,
            UiDraw.withAlpha(accentColor, 56));
        UiDraw.drawRectOutline(labelX, controlY, UI_EDITOR_SCALE_LABEL_WIDTH, UI_EDITOR_SCALE_BUTTON_SIZE, 1,
            UiDraw.withAlpha(accentColor, 140));
        drawCenteredString(String.format(Locale.US, "%.2fx", scaleValue), labelX + UI_EDITOR_SCALE_LABEL_WIDTH / 2,
            controlY + 5, textColor);
        int plusX = labelX + UI_EDITOR_SCALE_LABEL_WIDTH + UI_EDITOR_SCALE_CONTROL_GAP;
        drawButton(theme, plusX, controlY, UI_EDITOR_SCALE_BUTTON_SIZE, UI_EDITOR_SCALE_BUTTON_SIZE, "+",
            ButtonStyle.SECONDARY, -1, -1, true);
    }
    private int snapEditorCoordinate(int position, int size, int screenSize,
                                     int otherPosition, int otherSize, boolean horizontal) {
        int clampedPosition = clamp(position, UI_EDITOR_MARGIN,
            Math.max(UI_EDITOR_MARGIN, screenSize - size - UI_EDITOR_MARGIN));
        int centered = Math.max(UI_EDITOR_MARGIN, (screenSize - size) / 2);
        if (Math.abs((clampedPosition + size / 2) - screenSize / 2) <= UI_EDITOR_SNAP_DISTANCE) {
            if (horizontal) {
                uiEditorSnapGuideX = screenSize / 2;
            } else {
                uiEditorSnapGuideY = screenSize / 2;
            }
            return centered;
        }

        int[] guidePositions = {
            otherPosition,
            otherPosition + otherSize / 2,
            otherPosition + otherSize
        };
        int[] alignedPositions = {
            otherPosition,
            otherPosition + otherSize / 2 - size / 2,
            otherPosition + otherSize - size
        };
        int bestAlignedPosition = Integer.MIN_VALUE;
        int bestGuidePosition = Integer.MIN_VALUE;
        int bestDelta = Integer.MAX_VALUE;
        for (int index = 0; index < guidePositions.length; index++) {
            int delta = Math.abs(clampedPosition - alignedPositions[index]);
            if (delta <= UI_EDITOR_SNAP_DISTANCE && delta < bestDelta) {
                bestDelta = delta;
                bestAlignedPosition = alignedPositions[index];
                bestGuidePosition = guidePositions[index];
            }
        }
        if (bestAlignedPosition != Integer.MIN_VALUE) {
            if (horizontal) {
                uiEditorSnapGuideX = bestGuidePosition;
            } else {
                uiEditorSnapGuideY = bestGuidePosition;
            }
            return clamp(bestAlignedPosition, UI_EDITOR_MARGIN,
                Math.max(UI_EDITOR_MARGIN, screenSize - size - UI_EDITOR_MARGIN));
        }

        int minPosition = UI_EDITOR_MARGIN;
        int maxPosition = Math.max(UI_EDITOR_MARGIN, screenSize - size - UI_EDITOR_MARGIN);
        if (Math.abs(clampedPosition - minPosition) <= UI_EDITOR_SNAP_DISTANCE) {
            if (horizontal) {
                uiEditorSnapGuideX = UI_EDITOR_MARGIN;
            } else {
                uiEditorSnapGuideY = UI_EDITOR_MARGIN;
            }
            return minPosition;
        }
        if (Math.abs(clampedPosition - maxPosition) <= UI_EDITOR_SNAP_DISTANCE) {
            if (horizontal) {
                uiEditorSnapGuideX = maxPosition + size;
            } else {
                uiEditorSnapGuideY = maxPosition + size;
            }
            return maxPosition;
        }

        return snapEditorToGrid(clampedPosition, size, screenSize, horizontal);
    }

    private int snapEditorToGrid(int position, int size, int screenSize, boolean horizontal) {
        int clampedPosition = clamp(position, UI_EDITOR_MARGIN,
            Math.max(UI_EDITOR_MARGIN, screenSize - size - UI_EDITOR_MARGIN));
        int snappedOffset = Math.round((clampedPosition - UI_EDITOR_MARGIN) / (float) UI_EDITOR_GRID_SIZE) * UI_EDITOR_GRID_SIZE;
        int snapped = clamp(UI_EDITOR_MARGIN + snappedOffset, UI_EDITOR_MARGIN,
            Math.max(UI_EDITOR_MARGIN, screenSize - size - UI_EDITOR_MARGIN));
        int guide = snapped;
        if (horizontal) {
            uiEditorSnapGuideX = guide;
        } else {
            uiEditorSnapGuideY = guide;
        }
        return snapped;
    }

    private boolean isNearEditorCenter(int position, int size, int screenSize) {
        return Math.abs((position + size / 2) - screenSize / 2) <= UI_EDITOR_SNAP_DISTANCE;
    }

    private void drawSlider(UiTheme theme, int x, int y, int width, String label, float value, float min, float max) {
        SliderGeometry geometry = getSliderGeometry(x, y, width);
        fontRendererObj.drawString(label, x, y, theme.subtle);
        UiDraw.drawRoundedRect(geometry.trackX, geometry.trackY, geometry.trackWidth, 8, 4, theme.scrollTrack);
        float normalized = (value - min) / Math.max(0.0001F, max - min);
        int fillWidth = Math.round(geometry.trackWidth * normalized);
        UiDraw.drawRoundedRect(geometry.trackX, geometry.trackY, fillWidth, 8, 4, theme.toggleOn);
        UiDraw.drawRoundedRect(geometry.trackX - 5 + fillWidth, geometry.trackY - 3, 12, 14, 6, theme.text);
        UiDraw.drawRectOutline(geometry.trackX - 5 + fillWidth, geometry.trackY - 3, 12, 14, 1, theme.accentStrong);
        fontRendererObj.drawString(String.format(Locale.US, "%.2f", value), geometry.valueX, y, theme.text);
    }

    private void drawSegmentSlider(UiTheme theme, int x, int y, int width) {
        SliderGeometry geometry = getSliderGeometry(x, y, width);
        int segmentSeconds = config.getReviewSegmentSeconds();
        fontRendererObj.drawString("Segment Size", x, y, theme.subtle);
        UiDraw.drawRoundedRect(geometry.trackX, geometry.trackY, geometry.trackWidth, 8, 4, theme.scrollTrack);
        float normalized = (segmentSeconds - MIN_SEGMENT_SECONDS)
            / (float) Math.max(1, MAX_SEGMENT_SECONDS - MIN_SEGMENT_SECONDS);
        int fillWidth = Math.round(geometry.trackWidth * normalized);
        UiDraw.drawRoundedRect(geometry.trackX, geometry.trackY, fillWidth, 8, 4, theme.toggleOn);
        UiDraw.drawRoundedRect(geometry.trackX - 5 + fillWidth, geometry.trackY - 3, 12, 14, 6, theme.text);
        UiDraw.drawRectOutline(geometry.trackX - 5 + fillWidth, geometry.trackY - 3, 12, 14, 1, theme.accentStrong);
        fontRendererObj.drawString(segmentSeconds + "s", geometry.valueX, y, theme.text);
    }

    private void drawThemePill(UiTheme theme, int x, int y, int width, Theme targetTheme, int mouseX, int mouseY) {
        boolean active = config.getTheme() == targetTheme;
        boolean hovered = isInside(mouseX, mouseY, x, y, width, 18);
        UiDraw.drawRoundedRect(x, y, width, 18, 8, active ? theme.accentFill : hovered ? theme.tabHover : theme.tabIdle);
        UiDraw.drawRectOutline(x, y, width, 18, 1, active ? theme.accentStrong : theme.cardBorder);
        drawCenteredString(targetTheme == Theme.GLASS ? "Lab" : "Classic", x + width / 2, y + 6, active ? theme.text : theme.subtle);
    }

    private void drawCloseButton(UiTheme theme, int uiWidth, int mouseX, int mouseY) {
        int x = uiWidth - 29;
        int y = 22;
        boolean hovered = isInside(mouseX, mouseY, x, y, CLOSE_SIZE, CLOSE_SIZE);
        UiDraw.drawRoundedRect(x, y, CLOSE_SIZE, CLOSE_SIZE, 8, hovered ? UiDraw.withAlpha(theme.error, 120) : theme.pill);
        drawCenteredString("X", x + 8, y + 5, hovered ? theme.error : theme.text);
    }

    private void drawResizeHandle(UiTheme theme, int uiWidth, int uiHeight, int mouseX, int mouseY) {
        int x = uiWidth - RESIZE_SIZE - 10;
        int y = uiHeight - RESIZE_SIZE - 10;
        boolean hovered = isInside(mouseX, mouseY, x, y, RESIZE_SIZE + 4, RESIZE_SIZE + 4);
        int color = hovered ? theme.accentStrong : theme.subtle;
        for (int offset = 0; offset < 3; offset++) {
            UiDraw.drawRect(x + offset * 4, y + RESIZE_SIZE - 2 - offset * 4, 10 - offset * 3, 2, color);
        }
    }

    private void drawField(UiTheme theme, int x, int y, int width, int height, GuiTextField field, int mouseX, int mouseY) {
        UiDraw.drawRoundedRect(x, y, width, height, 8, isInside(mouseX, mouseY, x, y, width, height) ? theme.tabHover : theme.tabIdle);
        UiDraw.drawRectOutline(x, y, width, height, 1, field != null && field.isFocused() ? theme.toggleOn : theme.cardBorder);
        if (field != null) {
            field.xPosition = x + 6;
            field.yPosition = y + 6;
            field.width = width - 12;
            field.height = height - 8;
        }
    }

    private int drawStatusBadge(UiTheme theme, int rightX, int y, String label, int color) {
        int badgeWidth = Math.max(16, fontRendererObj.getStringWidth(label) + 10);
        int badgeX = rightX - badgeWidth;
        UiDraw.drawRoundedRect(badgeX, y, badgeWidth, 12, 6, UiDraw.withAlpha(color, 68));
        drawCenteredString(label, badgeX + badgeWidth / 2, y + 3, color);
        return badgeX - 6;
    }

    private void drawStatusChip(UiTheme theme, int x, int y, int width, int height, String label, int color, boolean strong) {
        int fill = strong ? UiDraw.withAlpha(color, 190) : UiDraw.withAlpha(color, 46);
        UiDraw.drawRoundedRect(x, y, width, height, Math.min(8, height / 2), fill);
        UiDraw.drawRectOutline(x, y, width, height, 1, UiDraw.withAlpha(color, strong ? 210 : 100));
        drawCenteredString(trimToWidth(label, width - 8), x + width / 2, y + Math.max(5, (height - fontRendererObj.FONT_HEIGHT) / 2 + 1),
            strong ? theme.text : color);
    }

    private void drawStatPair(UiTheme theme, int x, int y, int width, String label, String value, int valueColor) {
        int labelWidth = Math.min(Math.max(74, fontRendererObj.getStringWidth(label) + 12), Math.max(92, width / 2));
        fontRendererObj.drawString(trimToWidth(label, Math.max(32, labelWidth - 8)), x, y, theme.subtle);
        int valueX = x + labelWidth;
        fontRendererObj.drawString(trimToWidth(value, Math.max(40, width - (valueX - x))), valueX, y, valueColor);
    }

    private void drawDevStatPair(UiTheme theme, int x, int y, int width, String label, String value, int valueColor) {
        int labelWidth = Math.min(132, Math.max(102, width / 3));
        int dividerX = x + labelWidth - 10;
        fontRendererObj.drawString(label, x, y, theme.subtle);
        UiDraw.drawRect(dividerX, y + 1, 1, fontRendererObj.FONT_HEIGHT + 1, UiDraw.withAlpha(theme.cardBorder, 120));
        fontRendererObj.drawString(trimToWidth(value, Math.max(40, width - labelWidth)), x + labelWidth, y, valueColor);
    }

    private void drawSeriesChart(UiTheme theme, int x, int y, int width, int height, int[] values, int fillColor, int emptyColor) {
        UiDraw.drawRoundedRect(x, y, width, height, 8, theme.graphBackdrop);
        UiDraw.drawRectOutline(x, y, width, height, 1, theme.cardBorder);
        UiDraw.drawBlockyColumns(x + 4, y + 4, width - 8, height - 8, values, getSeriesMax(values), fillColor, emptyColor, CHART_TILE_SIZE);
    }

    private void drawSelectableSeriesChart(UiTheme theme, int x, int y, int width, int height, int[] values,
                                           int fillColor, int emptyColor, int selectionStartBucket, int selectionEndBucket) {
        drawSelectableSeriesChart(theme, x, y, width, height, values, fillColor, emptyColor,
            selectionStartBucket, selectionEndBucket, 0, values == null ? 0 : values.length);
    }

    private void drawSelectableSeriesChart(UiTheme theme, int x, int y, int width, int height, int[] values,
                                           int fillColor, int emptyColor, int selectionStartBucket, int selectionEndBucket,
                                           int viewStartBucket, int viewBucketCount) {
        int[] visibleValues = sliceSeries(values, viewStartBucket, viewBucketCount);
        drawSeriesChart(theme, x, y, width, height, visibleValues, fillColor, emptyColor);
        drawChartSelection(theme, x, y, width, height, values == null ? 0 : values.length,
            selectionStartBucket, selectionEndBucket, viewStartBucket, visibleValues.length);
    }

    private void drawChartSelection(UiTheme theme, int x, int y, int width, int height, int segmentCount,
                                    int selectionStartBucket, int selectionEndBucket) {
        drawChartSelection(theme, x, y, width, height, segmentCount, selectionStartBucket, selectionEndBucket, 0, segmentCount);
    }

    private void drawChartSelection(UiTheme theme, int x, int y, int width, int height, int segmentCount,
                                    int selectionStartBucket, int selectionEndBucket,
                                    int viewStartBucket, int visibleSegmentCount) {
        if (selectionStartBucket < 0 || selectionEndBucket < 0 || segmentCount <= 0) {
            return;
        }
        int startBucket = Math.min(selectionStartBucket, selectionEndBucket);
        int endBucket = Math.max(selectionStartBucket, selectionEndBucket);
        int visibleStart = Math.max(startBucket, viewStartBucket);
        int visibleEnd = Math.min(endBucket, viewStartBucket + Math.max(0, visibleSegmentCount - 1));
        if (visibleEnd < visibleStart || visibleSegmentCount <= 0) {
            return;
        }
        ChartGeometry chart = new ChartGeometry(x, y, width, height);
        SeriesColumnGeometry columns = getSeriesColumnGeometry(chart, visibleSegmentCount);
        int selectionX = chart.innerX + (visibleStart - viewStartBucket) * columns.stepWidth;
        int visibleBucketSpan = visibleEnd - visibleStart;
        int selectionWidth = visibleBucketSpan >= 0
            ? Math.max(4, (visibleBucketSpan + 1) * columns.columnWidth + visibleBucketSpan * CHART_COLUMN_GAP)
            : columns.columnWidth;
        UiDraw.drawRoundedRect(selectionX, chart.innerY, selectionWidth, chart.innerHeight, 6, UiDraw.withAlpha(theme.accentStrong, 34));
        UiDraw.drawRectOutline(selectionX, chart.innerY, selectionWidth, chart.innerHeight, 1, UiDraw.withAlpha(theme.accentStrong, 118));
    }

    private void drawModeBar(UiTheme theme, int x, int y, int width, ReviewStats stats) {
        UiDraw.drawRoundedRect(x, y, width, 12, 6, theme.graphInset);
        int speedWidth = Math.max(0, (int) Math.round(width * (stats.getSpeedBridgePercent() / 100.0D)));
        int oneWidth = Math.max(0, (int) Math.round(width * (stats.getOneStackPercent() / 100.0D)));
        int idleWidth = Math.max(0, width - speedWidth - oneWidth);
        UiDraw.drawRoundedRect(x, y, speedWidth, 12, 6, theme.success);
        UiDraw.drawRect(x + speedWidth, y, oneWidth, 12, theme.warning);
        UiDraw.drawRect(x + speedWidth + oneWidth, y, idleWidth, 12, theme.muted);
    }

    private void drawModeTimeline(UiTheme theme, int x, int y, int width, int height, int[] values) {
        drawModeTimeline(theme, x, y, width, height, values, 0, values == null ? 0 : values.length);
    }

    private void drawModeTimeline(UiTheme theme, int x, int y, int width, int height, int[] values,
                                  int viewStartBucket, int viewBucketCount) {
        UiDraw.drawRoundedRect(x, y, width, height, 8, theme.graphBackdrop);
        UiDraw.drawRectOutline(x, y, width, height, 1, theme.cardBorder);
        int[] visibleValues = sliceSeries(values, viewStartBucket, viewBucketCount);
        if (visibleValues.length == 0) {
            return;
        }
        double segmentWidth = Math.max(1.0D, (width - 8) / (double) visibleValues.length);
        for (int index = 0; index < visibleValues.length; index++) {
            int color = visibleValues[index] == 2 ? theme.warning : visibleValues[index] == 1 ? theme.success : theme.muted;
            int startX = x + 4 + (int) Math.floor(index * segmentWidth);
            int endX = x + 4 + (int) Math.floor((index + 1) * segmentWidth);
            UiDraw.drawRect(startX, y + 4, Math.max(1, endX - startX), Math.max(4, height - 8), UiDraw.withAlpha(color, 170));
        }
    }

    private void drawWrappedText(String text, int x, int y, int width, int color) {
        if (text == null) {
            return;
        }
        WrappedTextBlock wrapped = getWrappedTextBlock(text, width);
        for (int index = 0; index < wrapped.lines.size(); index++) {
            fontRendererObj.drawString(wrapped.lines.get(index), x, y + index * (fontRendererObj.FONT_HEIGHT + 2), color);
        }
    }

    private int getWrappedHeight(String text, int width) {
        if (text == null || text.isEmpty()) {
            return fontRendererObj.FONT_HEIGHT;
        }
        return getWrappedTextBlock(text, width).height;
    }

    private int getLongestWrappedLineWidth(WrappedTextBlock wrapped) {
        if (wrapped == null || wrapped.lines.isEmpty()) {
            return 0;
        }
        int maxWidth = 0;
        for (String line : wrapped.lines) {
            maxWidth = Math.max(maxWidth, fontRendererObj.getStringWidth(line));
        }
        return maxWidth;
    }

    private void drawScrollBar(UiTheme theme, int x, int y, int width, int height) {
        int contentHeight = tabContentHeights[currentTab];
        if (contentHeight <= height) {
            return;
        }

        int barX = x + width - 4;
        int thumbHeight = Math.max(24, (int) (height * (height / (double) contentHeight)));
        int maxScroll = Math.max(1, contentHeight - height);
        int travel = height - thumbHeight;
        int thumbY = y + (int) ((tabScroll[currentTab] / (double) maxScroll) * travel);
        UiDraw.drawRoundedRect(barX, y, 3, height, 2, theme.scrollTrack);
        UiDraw.drawRoundedRect(barX, thumbY, 3, thumbHeight, 2, theme.scrollThumb);
    }

    private void updateActiveDrag(int mouseX, int mouseY) {
        if (dragMode == DragMode.PANEL) {
            setPanelScreenX(mouseX - dragOffsetX);
            setPanelScreenY(mouseY - dragOffsetY);
            clampPanelToScreen();
            return;
        }
        if (dragMode == DragMode.RESIZE) {
            setEffectivePanelSize(resizeStartWidth + (mouseX - resizeStartMouseX),
                resizeStartHeight + (mouseY - resizeStartMouseY));
            clampPanelToScreen();
            return;
        }
        if (dragMode == DragMode.CONTENT_SCALE) {
            setScaleSliderFromMouse(DragMode.CONTENT_SCALE, toUiX(mouseX));
            return;
        }
        if (dragMode == DragMode.HUD_SCALE) {
            setScaleSliderFromMouse(DragMode.HUD_SCALE, toUiX(mouseX));
            return;
        }
        if (dragMode == DragMode.DEV_OVERLAY_SCALE) {
            setScaleSliderFromMouse(DragMode.DEV_OVERLAY_SCALE, toUiX(mouseX));
            return;
        }
        if (dragMode == DragMode.HUD_EDIT || dragMode == DragMode.DEV_OVERLAY_EDIT) {
            moveUiEditorBox(dragMode, mouseX, mouseY);
            return;
        }
        if (dragMode == DragMode.REVIEW_SEGMENT_SIZE) {
            setSegmentSliderFromMouse(toContentMouseX(toUiX(mouseX)));
            return;
        }
        if (dragMode == DragMode.LIVE_GRAPH_SELECTION) {
            ChartGeometry chart = getLiveReviewChartGeometry(getViewportX(), getLiveReviewCardY(), getViewportWidth());
            int[] series = recorder.getCurrentPlacementsPerSecondSeries(config.getReviewSegmentSeconds());
            if (series.length <= 0) {
                clearLiveSelection();
                dragMode = DragMode.NONE;
                return;
            }
            liveTimelineOffset = clampTimelineOffset(liveTimelineOffset, series.length, getViewportWidth() - 28);
            int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, series.length), getViewportWidth() - 28);
            liveSelectionEndBucket = getChartBucket(chart, toUiX(mouseX), series.length, liveTimelineOffset, visibleBuckets);
            return;
        }
        if (dragMode == DragMode.REVIEW_GRAPH_SELECTION) {
            SavedSession session = recorder.findSavedSession(openedReviewId);
            if (session == null) {
                clearReviewSelection();
                return;
            }
            int detailY = getOpenedReviewDetailY(getViewportWidth(), recorder.getSavedSessions());
            ChartGeometry chart = getReviewChartGeometry(getViewportX(), detailY, getViewportWidth(), session);
            reviewSelectionSessionId = session.id;
            int[] series = recorder.getSavedPlacementsPerSecondSeries(session, config.getReviewSegmentSeconds());
            if (series.length <= 0) {
                clearReviewSelection();
                dragMode = DragMode.NONE;
                return;
            }
            reviewTimelineOffset = clampTimelineOffset(reviewTimelineOffset, series.length, getViewportWidth() - 28);
            int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, series.length), getViewportWidth() - 28);
            reviewSelectionEndBucket = getChartBucket(chart, toUiX(mouseX), series.length, reviewTimelineOffset, visibleBuckets);
        }
    }

    private SliderGeometry getSliderGeometry(int x, int y, int width) {
        int plusX = x + width - 18;
        int minusX = plusX - 22;
        int valueX = minusX - 42;
        int trackX = x + 110;
        int trackWidth = Math.max(52, valueX - 10 - trackX);
        return new SliderGeometry(trackX, y + 10, trackWidth, valueX, minusX, plusX, y - 2);
    }

    private void setScaleSliderFromMouse(DragMode scaleDragMode, int logicalMouseX) {
        int displayY = getLiveDisplayCardY(getViewportWidth());
        int sliderY = scaleDragMode == DragMode.CONTENT_SCALE ? displayY + 180
            : scaleDragMode == DragMode.HUD_SCALE ? displayY + 202 : displayY + 224;
        SliderGeometry geometry = getSliderGeometry(getViewportX() + 14, sliderY, getViewportWidth() - 28);
        int clamped = clamp(logicalMouseX - geometry.trackX, 0, geometry.trackWidth);
        float normalized = clamped / (float) Math.max(1, geometry.trackWidth);
        if (scaleDragMode == DragMode.CONTENT_SCALE) {
            config.setContentScale(MIN_SCALE + (MAX_SCALE - MIN_SCALE) * normalized);
        } else if (scaleDragMode == DragMode.HUD_SCALE) {
            config.setHudScale(MIN_HUD_SCALE + (MAX_HUD_SCALE - MIN_HUD_SCALE) * normalized);
        } else {
            config.setDevOverlayScale(MIN_HUD_SCALE + (MAX_HUD_SCALE - MIN_HUD_SCALE) * normalized);
        }
    }

    private void setSegmentSliderAnchor(int x, int y, int width) {
        segmentSliderX = x;
        segmentSliderY = y;
        segmentSliderWidth = width;
    }

    private void setSegmentSliderFromMouse(int mouseX) {
        SliderGeometry geometry = getSliderGeometry(segmentSliderX, segmentSliderY, segmentSliderWidth);
        int clamped = clamp(mouseX - geometry.trackX, 0, geometry.trackWidth);
        float normalized = clamped / (float) Math.max(1, geometry.trackWidth);
        int seconds = Math.round(MIN_SEGMENT_SECONDS + (MAX_SEGMENT_SECONDS - MIN_SEGMENT_SECONDS) * normalized);
        if (seconds != config.getReviewSegmentSeconds()) {
            config.setReviewSegmentSeconds(seconds);
            clearLiveSelection();
            clearReviewSelection();
        }
    }

    private void syncBlur(UiTheme theme) {
        boolean blurWanted = theme.glass && config.isBlurEnabled() && !lightweightFrame;
        blurController.sync(blurWanted);
        if (!blurWanted) {
            blurController.disable();
        }
    }

    private void clearCompareSelections() {
        selectedReviewAId = "";
        selectedReviewBId = "";
        compareActive = false;
    }

    private void clearLiveSelection() {
        liveSelectionStartBucket = -1;
        liveSelectionEndBucket = -1;
    }

    private void clearReviewSelection() {
        reviewSelectionSessionId = "";
        reviewSelectionStartBucket = -1;
        reviewSelectionEndBucket = -1;
    }

    private boolean hasLiveSelection() {
        return liveSelectionStartBucket >= 0 && liveSelectionEndBucket >= 0;
    }

    private boolean hasReviewSelection(String sessionId) {
        return sessionId != null
            && sessionId.equals(reviewSelectionSessionId)
            && reviewSelectionStartBucket >= 0
            && reviewSelectionEndBucket >= 0;
    }

    private String getReviewLabel(String reviewId) {
        SavedSession session = recorder.findSavedSession(reviewId);
        if (session != null) {
            return session.displayName;
        }
        return reviewId == null || reviewId.isEmpty() ? "None" : "Missing";
    }

    private void reconcileReviewSelections() {
        if (recorder.findSavedSession(selectedReviewId) == null) {
            selectedReviewId = "";
        }
        if (recorder.findSavedSession(openedReviewId) == null) {
            openedReviewId = "";
            clearReviewSelection();
        }
        if (recorder.findSavedSession(selectedReviewAId) == null) {
            selectedReviewAId = "";
        }
        if (recorder.findSavedSession(selectedReviewBId) == null) {
            selectedReviewBId = "";
        }
        if (selectedReviewId.isEmpty()) {
            List<SavedSession> sessions = recorder.getSavedSessions();
            if (!sessions.isEmpty()) {
                selectedReviewId = sessions.get(0).id;
            }
        }
        if (openedReviewId.isEmpty()) {
            openedReviewId = selectedReviewId;
        }
        if (!hasReviewSelection(openedReviewId)) {
            clearReviewSelection();
        }
        if (!canCompareSelections()) {
            compareActive = false;
        }
    }

    private boolean canCompareSelections() {
        return recorder.findSavedSession(selectedReviewAId) != null
            && recorder.findSavedSession(selectedReviewBId) != null
            && !selectedReviewAId.isEmpty()
            && !selectedReviewBId.isEmpty()
            && !selectedReviewAId.equals(selectedReviewBId);
    }

    private int[] getVisibleTabs() {
        return config.isDeveloperModeEnabled() ? DEVELOPER_TAB_IDS : PLAYER_TAB_IDS;
    }

    private boolean isDeveloperMode() {
        return config.isDeveloperModeEnabled();
    }

    private void ensureCurrentTabVisible() {
        if (!isTabVisible(currentTab)) {
            currentTab = TAB_LIVE;
            config.setLastPanelTab(currentTab);
        }
    }

    private boolean isTabVisible(int tabId) {
        int[] visibleTabs = getVisibleTabs();
        for (int index = 0; index < visibleTabs.length; index++) {
            if (visibleTabs[index] == tabId) {
                return true;
            }
        }
        return false;
    }

    private String buildCompareNarrative(ReviewStats statsA, ReviewStats statsB) {
        double deltaRate = statsA.averagePlacementsPerSecond - statsB.averagePlacementsPerSecond;
        double deltaIdle = statsA.getIdlePercent() - statsB.getIdlePercent();
        double deltaVertical = statsA.averageVerticalDelta - statsB.averageVerticalDelta;
        double deltaConfidence = statsA.averageConfidence - statsB.averageConfidence;
        String paceLine = Math.abs(deltaRate) < 0.15D
            ? "Their pace is close, so the bigger difference is stability."
            : deltaRate > 0.0D
                ? "A is faster by " + String.format(Locale.US, "%.2f placements/s.", Math.abs(deltaRate))
                : "B is faster by " + String.format(Locale.US, "%.2f placements/s.", Math.abs(deltaRate));
        String stabilityLine = Math.abs(deltaIdle) < 4.0D
            ? "Their Idle share is similar, so compare where one graph locks in earlier."
            : deltaIdle < 0.0D
                ? "A spends less time in noisy or recovery placements."
                : "B spends less time in noisy or recovery placements.";
        String patternLine = Math.abs(deltaVertical) < 0.10D
            ? "Both runs climb at a similar rate, so focus on keeping the stronger pattern active longer."
            : deltaVertical > 0.0D
                ? "A climbs more aggressively; flatten the path sooner if that run was meant to be flat speed bridge."
                : "B climbs more aggressively; flatten the path sooner if that run was meant to be flat speed bridge.";
        String confidenceLine = Math.abs(deltaConfidence) < 0.05D
            ? "Their average classifier confidence is close, so the segment charts matter more than the headline average."
            : deltaConfidence > 0.0D
                ? "A stays more readable to the classifier overall, which usually means fewer ambiguous recovery segments."
                : "B stays more readable to the classifier overall, which usually means fewer ambiguous recovery segments.";
        return "Session A reads as " + statsA.summaryTag + " and Session B reads as " + statsB.summaryTag + ". "
            + paceLine + " " + stabilityLine + " " + patternLine + " " + confidenceLine;
    }

    private String buildReviewNarrative(SavedSession session, ReviewStats stats) {
        if (session == null || stats == null || !stats.hasData()) {
            return "Open a saved review to see actionable feedback.";
        }
        if ("One Stack".equals(stats.summaryTag)) {
            return stats.getIdlePercent() >= 24.0D
                ? "This run is mostly upward staircase practice, but it still drops into Idle often. Check where direction changes or recoveries interrupt the staircase rhythm."
                : "This run is mostly upward staircase practice. If it still feels flickery in-game, compare it against a cleaner diagonal one-stack run and keep the upward rhythm uninterrupted.";
        }
        if ("Speed Bridge".equals(stats.summaryTag)) {
            return stats.averageVerticalDelta > 0.18D
                ? "This run is mostly horizontal bridge extension, but it climbs more than a clean flat bridge. Flatten the path sooner if those upward placements were accidental."
                : "This run is mostly horizontal bridge extension. Focus on the Idle share and compare against a steadier run if direction switches or recoveries are adding noise.";
        }
        if ("Idle-heavy".equals(stats.summaryTag)) {
            return "This run spends a lot of time outside a stable bridge pattern. Review where the graph flattens out and whether the sequence becomes forward placing, recovery placements, or inconsistent vertical gain.";
        }
        return "This run mixes multiple patterns. Use Compare to check whether the issue is pace, extra Idle time, or switching between flat bridge and staircase movement.";
    }

    private String buildSegmentInsightText(List<SessionRecorder.SessionSegment> segments, long baseMs) {
        SegmentInsights insights = analyzeSegments(segments);
        if (insights == null || (insights.fastestSegment == null && insights.noisiestSegment == null)) {
            return "Segment view is ready once the review has enough placements to populate time buckets.";
        }

        StringBuilder builder = new StringBuilder();
        if (insights.fastestSegment != null) {
            builder.append("Fastest segment: ")
                .append(formatRangeClock(insights.fastestSegment.startMs, insights.fastestSegment.endMs, baseMs))
                .append(" at ")
                .append(insights.fastestSegment.placementsPerSecond)
                .append(" placements/s with ")
                .append(DetectionEngine.getClassificationDisplayName(insights.fastestSegment.dominantClassification))
                .append(" dominance.");
        }
        if (insights.noisiestSegment != null) {
            if (builder.length() > 0) {
                builder.append(" ");
            }
            builder.append("Least stable segment: ")
                .append(formatRangeClock(insights.noisiestSegment.startMs, insights.noisiestSegment.endMs, baseMs))
                .append(" with ")
                .append(String.format(Locale.US, "%.0f%% Idle and %.0f%% confidence.",
                    insights.noisiestSegment.idlePercent,
                    insights.noisiestSegment.averageConfidence * 100.0D));
        }
        return builder.toString();
    }

    private SegmentInsights analyzeSegments(List<SessionRecorder.SessionSegment> segments) {
        if (segments == null || segments.isEmpty()) {
            return null;
        }

        SessionRecorder.SessionSegment fastestSegment = null;
        SessionRecorder.SessionSegment noisiestSegment = null;
        for (SessionRecorder.SessionSegment segment : segments) {
            if (segment == null || segment.placementCount <= 0) {
                continue;
            }
            if (fastestSegment == null
                || segment.placementsPerSecond > fastestSegment.placementsPerSecond
                || (segment.placementsPerSecond == fastestSegment.placementsPerSecond
                    && segment.averageConfidence > fastestSegment.averageConfidence)) {
                fastestSegment = segment;
            }
            if (noisiestSegment == null
                || segment.idlePercent > noisiestSegment.idlePercent
                || (segment.idlePercent == noisiestSegment.idlePercent
                    && segment.averageConfidence < noisiestSegment.averageConfidence)) {
                noisiestSegment = segment;
            }
        }
        return new SegmentInsights(fastestSegment, noisiestSegment);
    }

    private int getReviewsResetCardY(int width, List<SavedSession> sessions) {
        int cursorY = REVIEWS_HEADER_HEIGHT + UiTheme.SECTION_GAP;
        if (sessions == null || sessions.isEmpty()) {
            cursorY += 88;
        } else {
            cursorY += sessions.size() * (SESSION_ROW_HEIGHT + 8);
            cursorY -= 8;
            SavedSession openedSession = recorder.findSavedSession(openedReviewId);
            if (openedSession != null) {
                cursorY += getOpenedReviewDetailHeight(width, openedSession);
            }
        }
        return cursorY + UiTheme.SECTION_GAP;
    }

    private void scrollReviewDetailIntoView(String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            return;
        }
        List<SavedSession> sessions = recorder.getSavedSessions();
        int width = getViewportWidth();
        int detailY = REVIEWS_HEADER_HEIGHT + UiTheme.SECTION_GAP;
        for (SavedSession session : sessions) {
            detailY += SESSION_ROW_HEIGHT + 8;
        }
        if (!sessions.isEmpty()) {
            detailY -= 8;
        }

        SavedSession session = recorder.findSavedSession(sessionId);
        if (session != null) {
            int detailHeight = getOpenedReviewDetailHeight(width, session);
            int maxScroll = Math.max(0, getReviewsContentHeight(width) - getViewportHeight());
            int targetScroll = clamp(detailY + detailHeight - getViewportHeight() + 8, 0, maxScroll);
            tabScroll[TAB_REVIEWS] = targetScroll;
        }
    }

    private int getLiveReviewCardY() {
        return getSessionOverviewHeight(getViewportWidth()) + UiTheme.SECTION_GAP + 96 + UiTheme.SECTION_GAP;
    }

    private ChartGeometry getLiveReviewChartGeometry(int x, int cardY, int width) {
        return new ChartGeometry(x + 14, cardY + 146, width - 28, LIVE_REVIEW_CHART_HEIGHT);
    }

    private int getOpenedReviewDetailY(int width, List<SavedSession> sessions) {
        int cursorY = REVIEWS_HEADER_HEIGHT + UiTheme.SECTION_GAP;
        if (sessions == null || sessions.isEmpty()) {
            return cursorY + 88 + UiTheme.SECTION_GAP;
        }
        cursorY += sessions.size() * (SESSION_ROW_HEIGHT + 8);
        return cursorY - 8;
    }

    private ChartGeometry getReviewChartGeometry(int x, int cardY, int width, SavedSession session) {
        int noteHeight = 0;
        if (session != null && session.notes != null && !session.notes.isEmpty()) {
            noteHeight = getWrappedHeight("Note: " + session.notes, width - 28) + 8;
        }
        return new ChartGeometry(x + 14, cardY + 178 + noteHeight, width - 28, REVIEW_CHART_HEIGHT);
    }

    private int getOpenedReviewDetailHeight(int width, SavedSession session) {
        if (session == null) {
            return 0;
        }
        return getReviewDetailHeight(width, session);
    }

    private int getReviewsContentHeight(int width) {
        List<SavedSession> sessions = recorder.getSavedSessions();
        int cursorY = 0;
        cursorY += REVIEWS_HEADER_HEIGHT + UiTheme.SECTION_GAP;
        if (sessions.isEmpty()) {
            cursorY += 88;
        } else {
            cursorY += sessions.size() * (SESSION_ROW_HEIGHT + 8);
            cursorY -= 8;
            SavedSession openedSession = recorder.findSavedSession(openedReviewId);
            if (openedSession != null) {
                cursorY += getOpenedReviewDetailHeight(width, openedSession);
            }
        }
        return cursorY + UiTheme.SECTION_GAP + RESET_ROW_HEIGHT;
    }

    private int getChartBucket(ChartGeometry chart, int mouseX, int segmentCount) {
        return getChartBucket(chart, mouseX, segmentCount, 0, segmentCount);
    }

    private int getChartBucket(ChartGeometry chart, int mouseX, int segmentCount, int viewStartBucket, int visibleBucketCount) {
        if (segmentCount <= 1) {
            return 0;
        }
        int safeVisibleCount = Math.max(1, Math.min(segmentCount, visibleBucketCount));
        SeriesColumnGeometry columns = getSeriesColumnGeometry(chart, safeVisibleCount);
        int usableWidth = Math.max(1, columns.usedWidth);
        int clampedX = clamp(mouseX, chart.innerX, chart.innerX + usableWidth - 1);
        int bucket = (clampedX - chart.innerX) / Math.max(1, columns.stepWidth);
        return clamp(viewStartBucket + bucket, 0, segmentCount - 1);
    }

    private SeriesColumnGeometry getSeriesColumnGeometry(ChartGeometry chart, int segmentCount) {
        if (chart == null || segmentCount <= 0) {
            return new SeriesColumnGeometry(CHART_TILE_SIZE, CHART_TILE_SIZE + CHART_COLUMN_GAP, CHART_TILE_SIZE);
        }
        int columnWidth = Math.max(CHART_TILE_SIZE,
            (chart.innerWidth - Math.max(0, segmentCount - 1) * CHART_COLUMN_GAP) / Math.max(1, segmentCount));
        int stepWidth = columnWidth + CHART_COLUMN_GAP;
        int usedWidth = columnWidth * segmentCount + Math.max(0, segmentCount - 1) * CHART_COLUMN_GAP;
        return new SeriesColumnGeometry(columnWidth, stepWidth, usedWidth);
    }

    private int[] sliceSeries(int[] values, int viewStartBucket, int viewBucketCount) {
        if (values == null || values.length == 0 || viewBucketCount <= 0) {
            return new int[0];
        }
        int start = clamp(viewStartBucket, 0, Math.max(0, values.length - 1));
        int count = Math.min(viewBucketCount, values.length - start);
        int[] slice = new int[count];
        System.arraycopy(values, start, slice, 0, count);
        return slice;
    }

    private int getTimelineWindowBucketCount(int totalBuckets, int width) {
        int preferred = clamp((width - 92) / 12, TIMELINE_MIN_WINDOW_BUCKETS, TIMELINE_MAX_WINDOW_BUCKETS);
        return Math.max(1, Math.min(totalBuckets, preferred));
    }

    private int clampTimelineOffset(int offset, int totalBuckets, int width) {
        int visibleBuckets = getTimelineWindowBucketCount(totalBuckets, width);
        return clamp(offset, 0, Math.max(0, totalBuckets - visibleBuckets));
    }

    private String getTimelineWindowLabel(int offset, int totalBuckets, int width) {
        if (totalBuckets <= 0) {
            return "Range 0-0 / 0";
        }
        int visibleBuckets = getTimelineWindowBucketCount(totalBuckets, width);
        int start = clampTimelineOffset(offset, totalBuckets, width) + 1;
        int end = Math.min(totalBuckets, start + visibleBuckets - 1);
        return "Range " + start + "-" + end + " / " + totalBuckets;
    }

    private void drawTimelineNavigator(UiTheme theme, int x, int y, int width, int mouseX, int mouseY,
                                       int offset, int totalBuckets) {
        drawStatPair(theme, x, y + 2, width - 78, "Timeline Window", getTimelineWindowLabel(offset, totalBuckets, width), theme.text);
        drawButton(theme, x + width - 58, y, 22, 18, "<", ButtonStyle.SECONDARY, mouseX, mouseY, offset > 0);
        int visibleBuckets = getTimelineWindowBucketCount(Math.max(1, totalBuckets), width);
        drawButton(theme, x + width - 32, y, 22, 18, ">", ButtonStyle.SECONDARY, mouseX, mouseY,
            offset + visibleBuckets < totalBuckets);
    }

    private void shiftLiveTimeline(int delta, int totalBuckets, int width) {
        int step = Math.max(1, getTimelineWindowBucketCount(totalBuckets, width) / 3);
        liveTimelineOffset = clampTimelineOffset(liveTimelineOffset + delta * step, totalBuckets, width);
        clearLiveSelection();
    }

    private void shiftReviewTimeline(int delta, int totalBuckets, int width) {
        int step = Math.max(1, getTimelineWindowBucketCount(totalBuckets, width) / 3);
        reviewTimelineOffset = clampTimelineOffset(reviewTimelineOffset + delta * step, totalBuckets, width);
        clearReviewSelection();
    }

    private SelectionRange getLiveSelectionRange() {
        if (!hasLiveSelection()) {
            return null;
        }
        List<SessionRecorder.SessionSegment> segments = recorder.getCurrentSegments(config.getReviewSegmentSeconds());
        int maxBucket = Math.max(0, segments.size() - 1);
        liveSelectionStartBucket = clamp(liveSelectionStartBucket, 0, maxBucket);
        liveSelectionEndBucket = clamp(liveSelectionEndBucket, 0, maxBucket);
        return resolveSelectionRange(segments, liveSelectionStartBucket, liveSelectionEndBucket);
    }

    private SelectionRange getReviewSelectionRange(String sessionId) {
        if (!hasReviewSelection(sessionId)) {
            return null;
        }
        SavedSession session = recorder.findSavedSession(sessionId);
        if (session == null) {
            return null;
        }
        List<SessionRecorder.SessionSegment> segments = recorder.getSavedSegments(session, config.getReviewSegmentSeconds());
        int maxBucket = Math.max(0, segments.size() - 1);
        reviewSelectionStartBucket = clamp(reviewSelectionStartBucket, 0, maxBucket);
        reviewSelectionEndBucket = clamp(reviewSelectionEndBucket, 0, maxBucket);
        return resolveSelectionRange(segments, reviewSelectionStartBucket, reviewSelectionEndBucket);
    }

    private SelectionRange resolveSelectionRange(List<SessionRecorder.SessionSegment> segments,
                                                 int selectionStartBucket, int selectionEndBucket) {
        if (segments == null || segments.isEmpty() || selectionStartBucket < 0 || selectionEndBucket < 0) {
            return null;
        }
        int startBucket = Math.min(selectionStartBucket, selectionEndBucket);
        int endBucket = Math.max(selectionStartBucket, selectionEndBucket);
        if (startBucket >= segments.size() || endBucket >= segments.size()) {
            return null;
        }
        long selectedStart = segments.get(startBucket).startMs;
        long selectedEnd = segments.get(endBucket).endMs;
        return new SelectionRange(selectedStart, selectedEnd, startBucket, endBucket);
    }

    private String formatSelectionRange(SelectionRange selection, long baseMs) {
        if (selection == null) {
            return "None";
        }
        return formatRangeClock(selection.startMs, selection.endMs, baseMs)
            + " (" + (selection.startBucket + 1) + "-" + (selection.endBucket + 1) + ")";
    }

    private String formatRangeClock(long startMs, long endMs, long baseMs) {
        return formatRelativeTime(startMs, baseMs) + " to " + formatRelativeTime(endMs, baseMs);
    }

    private String formatRelativeTime(long timestampMs, long baseMs) {
        if (timestampMs <= 0L) {
            return "0.0s";
        }
        long safeBase = baseMs > 0L ? baseMs : timestampMs;
        if (safeBase <= 0L) {
            safeBase = timestampMs;
        }
        double offsetSeconds = Math.max(0.0D, (timestampMs - safeBase) / 1000.0D);
        return String.format(Locale.US, "%.1fs", offsetSeconds);
    }

    private SavedSession getLatestSessionForDev() {
        SavedSession latest = recorder.findSavedSession(recorder.getLastSavedSessionId());
        if (latest != null) {
            return latest;
        }
        List<SavedSession> sessions = recorder.getSavedSessions();
        return sessions.isEmpty() ? null : sessions.get(0);
    }

    private String getLatestSessionSummaryText() {
        SavedSession latest = getLatestSessionForDev();
        if (latest != null) {
            ReviewStats latestStats = recorder.getReviewStats(latest);
            return latest.displayName + " - " + latestStats.summaryTag + " - "
                + String.format(Locale.US, "%.1f placements/s", latestStats.averagePlacementsPerSecond);
        }
        if (recorder.hasData()) {
            ReviewStats liveStats = recorder.getReviewStats();
            return recorder.getDisplaySessionName() + " - Live - " + liveStats.summaryTag + " - "
                + String.format(Locale.US, "%.1f placements/s", liveStats.averagePlacementsPerSecond);
        }
        return "No saved review yet.";
    }

    private void ensurePanelPosition() {
        if (getPanelScreenX() == 0 && getPanelScreenY() == 0) {
            centerPanel();
        }
    }

    private void centerPanel() {
        setPanelScreenX(Math.max(8, (width - getEffectivePanelWidth()) / 2));
        setPanelScreenY(Math.max(16, (height - getEffectivePanelHeight()) / 3));
    }

    private void clampPanelToScreen() {
        int clampedWidth = clamp(getEffectivePanelWidth(),
            Math.max(160, scaleBaseUiSize(UiTheme.MIN_PANEL_WIDTH)),
            Math.max(Math.max(160, scaleBaseUiSize(UiTheme.MIN_PANEL_WIDTH)), width - 8));
        int clampedHeight = clamp(getEffectivePanelHeight(),
            Math.max(130, scaleBaseUiSize(UiTheme.MIN_PANEL_HEIGHT)),
            Math.max(Math.max(130, scaleBaseUiSize(UiTheme.MIN_PANEL_HEIGHT)), height - 8));
        setEffectivePanelSize(clampedWidth, clampedHeight);
        config.setContentScale(clamp(config.getContentScale(), MIN_SCALE, MAX_SCALE));
        config.setHudScale(clamp(config.getHudScale(), MIN_HUD_SCALE, MAX_HUD_SCALE));
        config.setDevOverlayScale(clamp(config.getDevOverlayScale(), MIN_HUD_SCALE, MAX_HUD_SCALE));
        setPanelScreenX(clamp(getPanelScreenX(), 0, Math.max(0, width - getEffectivePanelWidth())));
        setPanelScreenY(clamp(getPanelScreenY(), 0, Math.max(0, height - getEffectivePanelHeight())));
    }

    private void clampScroll(int tab) {
        tabScroll[tab] = clamp(tabScroll[tab], 0, Math.max(0, tabContentHeights[tab] - getViewportHeight()));
        config.setTabScrollOffset(tab, tabScroll[tab]);
    }

    private float getContentScale() {
        return config.getContentScale() * getUiScaleCompensation();
    }

    private int getEffectivePanelWidth() {
        return Math.max(scaleBaseUiSize(UiTheme.MIN_PANEL_WIDTH),
            Math.min(scaleBaseUiSize(config.getPanelWidth()), Math.max(scaleBaseUiSize(UiTheme.MIN_PANEL_WIDTH), width - 8)));
    }

    private int getEffectivePanelHeight() {
        return Math.max(scaleBaseUiSize(UiTheme.MIN_PANEL_HEIGHT),
            Math.min(scaleBaseUiSize(config.getPanelHeight()), Math.max(scaleBaseUiSize(UiTheme.MIN_PANEL_HEIGHT), height - 8)));
    }

    private int getUiWidth() {
        return Math.max(1, Math.round(getEffectivePanelWidth() / getContentScale()));
    }

    private int getUiHeight() {
        return Math.max(1, Math.round(getEffectivePanelHeight() / getContentScale()));
    }

    private int getViewportX() {
        return CONTENT_PADDING;
    }

    private int getViewportY() {
        return CONTENT_TOP;
    }

    private int getViewportWidth() {
        return getUiWidth() - CONTENT_PADDING * 2;
    }

    private int getViewportHeight() {
        return getUiHeight() - CONTENT_TOP - CONTENT_BOTTOM;
    }

    private int toUiX(int mouseX) {
        return (int) Math.floor((mouseX - getPanelScreenX()) / getContentScale());
    }

    private int toUiY(int mouseY) {
        return (int) Math.floor((mouseY - getPanelScreenY()) / getContentScale());
    }

    private int toContentMouseX(int uiMouseX) {
        return uiMouseX - getViewportX();
    }

    private int toContentMouseY(int uiMouseY) {
        return uiMouseY - getViewportY() + tabScroll[currentTab];
    }

    private boolean isInsidePanel(int mouseX, int mouseY) {
        return isInside(mouseX, mouseY, getPanelScreenX(), getPanelScreenY(),
            getEffectivePanelWidth(), getEffectivePanelHeight());
    }

    private boolean isInsideScaledRect(int mouseX, int mouseY, int uiX, int uiY, int uiWidth, int uiHeight) {
        int rawX = getPanelScreenX() + Math.round(uiX * getContentScale());
        int rawY = getPanelScreenY() + Math.round(uiY * getContentScale());
        int rawWidth = Math.round(uiWidth * getContentScale());
        int rawHeight = Math.round(uiHeight * getContentScale());
        return isInside(mouseX, mouseY, rawX, rawY, rawWidth, rawHeight);
    }

    private int getPanelScreenX() {
        return scaleBaseUiCoordinate(config.getPanelX());
    }

    private int getPanelScreenY() {
        return scaleBaseUiCoordinate(config.getPanelY());
    }

    private void setPanelScreenX(int screenX) {
        config.setPanelX(unscaleBaseUiCoordinate(screenX));
    }

    private void setPanelScreenY(int screenY) {
        config.setPanelY(unscaleBaseUiCoordinate(screenY));
    }

    private void setEffectivePanelSize(int screenWidth, int screenHeight) {
        config.setPanelWidth(Math.max(UiTheme.MIN_PANEL_WIDTH, unscaleBaseUiCoordinate(screenWidth)));
        config.setPanelHeight(Math.max(UiTheme.MIN_PANEL_HEIGHT, unscaleBaseUiCoordinate(screenHeight)));
    }

    private int scaleBaseUiCoordinate(int baseValue) {
        return LiveHudRenderer.scaleBaseUiCoordinate(mc, baseValue);
    }

    private int unscaleBaseUiCoordinate(int screenValue) {
        return LiveHudRenderer.unscaleBaseUiCoordinate(mc, screenValue);
    }

    private int scaleBaseUiSize(int baseSize) {
        return Math.max(1, scaleBaseUiCoordinate(baseSize));
    }

    private float getUiScaleCompensation() {
        return LiveHudRenderer.getUiScaleCompensation(mc);
    }

    private boolean isToggleHit(int mouseX, int mouseY, int x, int y, int width) {
        return isInside(mouseX, mouseY, x, y, width, 18);
    }

    private boolean isSliderHit(int mouseX, int mouseY, int x, int y, int width) {
        SliderGeometry geometry = getSliderGeometry(x, y, width);
        return isInside(mouseX, mouseY, geometry.trackX, geometry.trackY - 3, geometry.trackWidth, 12);
    }

    private boolean isInside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private int getStateColor(UiTheme theme, BridgingState state) {
        if (state == BridgingState.ONE_STACK) {
            return theme.warning;
        }
        if (state == BridgingState.SPEED_BRIDGE) {
            return theme.success;
        }
        return theme.text;
    }

    private int getSeriesMax(int[] values) {
        int max = 0;
        if (values == null) {
            return 0;
        }
        for (int value : values) {
            max = Math.max(max, value);
        }
        return max;
    }

    private String trimToWidth(String text, int width) {
        if (text == null) {
            return "";
        }
        if (fontRendererObj.getStringWidth(text) <= width) {
            return text;
        }
        String value = text;
        while (value.length() > 0 && fontRendererObj.getStringWidth(value + "...") > width) {
            value = value.substring(0, value.length() - 1);
        }
        return value + "...";
    }

    private WrappedTextBlock getWrappedTextBlock(String text, int width) {
        String safeText = text == null ? "" : text;
        int safeWidth = Math.max(40, width);
        String key = safeWidth + "\n" + safeText;
        WrappedTextBlock cached = wrappedTextCache.get(key);
        if (cached != null) {
            return cached;
        }

        List<String> rawLines = fontRendererObj.listFormattedStringToWidth(safeText, safeWidth);
        List<String> lines = rawLines == null ? new ArrayList<String>() : new ArrayList<String>(rawLines);
        if (lines.isEmpty()) {
            lines.add("");
        }
        WrappedTextBlock wrapped = new WrappedTextBlock(lines, lines.size() * (fontRendererObj.FONT_HEIGHT + 2));
        wrappedTextCache.put(key, wrapped);
        return wrapped;
    }

    private String formatDuration(double seconds) {
        if (seconds < 60.0D) {
            return String.format(Locale.US, "%.1fs", seconds);
        }
        int totalSeconds = (int) Math.round(seconds);
        return String.format(Locale.US, "%dm %02ds", totalSeconds / 60, totalSeconds % 60);
    }

    private String formatTimestamp(long timestamp) {
        if (timestamp <= 0L) {
            return "Unknown";
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        format.setTimeZone(TimeZone.getDefault());
        return format.format(new Date(timestamp));
    }

    private String formatOnOff(boolean value) {
        return value ? "On" : "Off";
    }

    private void drawCenteredString(String text, int x, int y, int color) {
        super.drawCenteredString(fontRendererObj, text, x, y, color);
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private void closePanel() {
        dragMode = DragMode.NONE;
        blurController.disable();
        config.setLastPanelTab(currentTab);
        syncTabScrollToConfig();
        config.save();
        mc.displayGuiScreen(null);
    }

    public void requestToggleClose() {
        closePanel();
    }

    public void onWorldContextChanged() {
        clearLiveSelection();
        if (currentTab == TAB_SESSION && !recorder.hasData() && !recorder.isRecording()) {
            clampScroll(TAB_SESSION);
        }
    }

    private void restoreTabScrollFromConfig() {
        for (int index = 0; index < tabScroll.length; index++) {
            tabScroll[index] = Math.max(0, config.getTabScrollOffset(index));
        }
    }

    private void syncTabScrollToConfig() {
        for (int index = 0; index < tabScroll.length; index++) {
            config.setTabScrollOffset(index, tabScroll[index]);
        }
    }

    private enum ButtonStyle {
        PRIMARY,
        SECONDARY,
        DANGER
    }
}
