package cxwb.bridgelab.client;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import cxwb.bridgelab.BridgeLabMod;
import cxwb.bridgelab.client.input.BridgeLabKeybinds;
import cxwb.bridgelab.client.hud.BridgeLabHudRenderer;
import cxwb.bridgelab.client.ui.BridgeLabGui;
import cxwb.bridgelab.client.ui.legacy.oneconfig.BridgeLabOneConfig;
import cxwb.bridgelab.client.ui.draw.UiDraw;
import cxwb.bridgelab.client.ui.theme.UiTheme;
import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.sessions.BridgeLabDevRecorder;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.DebugSnapshot;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.PlacementEvent;
import cxwb.bridgelab.features.coaching.BridgeLabPracticeHelper;
import cxwb.bridgelab.features.sessions.BridgeLabSessionRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Event handler for BridgeLab.
 */
public class BridgeLabEventHandler {

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");
    private static final long CUE_SOUND_COOLDOWN_MS = 120L;
    private static final ResourceLocation CUE_SOUND = new ResourceLocation("note.pling");
    private final Minecraft mc;
    private final BridgeLabDetectionEngine engine;
    private final BridgeLabSessionRecorder recorder;
    private final BridgeLabDevRecorder devRecorder;
    private final BridgeLabConfig config;
    private final BridgeLabKeybinds keybinds;
    private final BridgeLabHudRenderer hudRenderer;
    private final BridgeLabPracticeHelper practiceHelper;

    private long tickCounter;
    private long lastCueSoundMs;
    private boolean previousUseItemDown;
    private boolean previousCoachReady;
    private String lastWorldKey = "";

    public BridgeLabEventHandler(BridgeLabDetectionEngine engine, BridgeLabSessionRecorder recorder, BridgeLabDevRecorder devRecorder,
                           BridgeLabConfig config, BridgeLabKeybinds keybinds) {
        this.mc = Minecraft.getMinecraft();
        this.engine = engine;
        this.recorder = recorder;
        this.devRecorder = devRecorder;
        this.config = config;
        this.keybinds = keybinds;
        this.config.hideRuntimeOverlays();
        this.hudRenderer = new BridgeLabHudRenderer(engine, config);
        this.practiceHelper = new BridgeLabPracticeHelper(config, engine);
    }

    /**
     * Client tick event - START phase.
     */
    @SubscribeEvent
    public void onClientTickStart(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }

        engine.onClientTickStart();
    }

    /**
     * Client tick event - END phase.
     */
    @SubscribeEvent
    public void onClientTickEnd(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        syncWorldContext();
        BridgeLabOneConfig.syncToRuntime();

        boolean useItemDown = mc.gameSettings != null && mc.gameSettings.keyBindUseItem.isKeyDown();
        boolean useItemPressedEdge = useItemDown && !previousUseItemDown;
        previousUseItemDown = useItemDown;

        boolean placementDetected = engine.onClientTickEnd();
        tickCounter++;

        if (placementDetected) {
            PlacementEvent placementEvent = engine.getPlacementEvent();
            if (recorder.isRecording()) {
                recorder.recordPlacement(placementEvent);
            }
            if (config.isDeveloperModeEnabled() && devRecorder.isRecording()) {
                devRecorder.recordPlacement(placementEvent);
            }
        }

        if (engine.consumeGuidedAutoReturnRequest()) {
            boolean autoReturnSuccess = practiceHelper.autoReturnToMarkedStart();
            if (autoReturnSuccess) {
                practiceHelper.showReturnedToStart(recorder);
            }
            if (config.isDebugLoggingEnabled()) {
            LOGGER.info("BridgeLab guided auto return {}", autoReturnSuccess ? "completed" : "failed");
            }
        }

        syncCueSound(System.currentTimeMillis());

        if (config.isDeveloperModeEnabled() && devRecorder.isRecording()) {
            devRecorder.recordTick(tickCounter, useItemPressedEdge);
        }
    }

    /**
     * Render game overlay event for HUD.
     */
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT) {
            return;
        }

        hudRenderer.render();
        renderDevOverlay();
    }

    /**
     * Render world event for placement outlines.
     */
    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        engine.renderWorldOutlines(event.partialTicks);
    }

    /**
     * Key input event for toggles.
     */
    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        // Forge fires this while the current LWJGL keyboard event is already active.
        if (config.isDeveloperModeEnabled() && devRecorder.isRecording()) {
            devRecorder.recordKeyboardEvent();
        }

        int key = Keyboard.getEventKey();
        boolean state = Keyboard.getEventKeyState();

        if (state && keybinds != null && keybinds.consumeOpenPanelPress()) {
            openBridgeLabUi();
            return;
        }
        if (state && keybinds != null && keybinds.consumeBridgeLabUiAlternatePress()) {
            openBridgeLabUi();
            return;
        }

        if (!state) {
            return;
        }

        if (mc.currentScreen == null && keybinds != null) {
            boolean handled = false;
            BridgeLabConfig.GuidedPreset preset;
            while ((preset = keybinds.consumeTriggeredPreset()) != null) {
                showKeybindStatus(engine.applyGuidedPreset(preset));
                handled = true;
            }
            BridgeLabConfig.CoreActionKeybind action;
            while ((action = keybinds.consumeTriggeredAction()) != null) {
                triggerCoreAction(action);
                handled = true;
            }
            if (handled) {
                return;
            }
        }
    }

    /**
     * Mouse input event for raw event logging.
     */
    @SubscribeEvent
    public void onMouseInput(InputEvent.MouseInputEvent event) {
        // Forge fires this while the current LWJGL mouse event is already active.
        if (config.isDeveloperModeEnabled() && devRecorder.isRecording()) {
            devRecorder.recordMouseEvent();
        }
    }

    /**
     * Opens BridgeLab UI.
     */
    private void openBridgeLabUi() {
        if (mc.currentScreen != null) {
            return;
        }
        config.dismissFirstRunHint();
        LOGGER.info("[BRIDGELAB_UI] Opening BridgeLab UI");
        if (!BridgeLabGui.prepareRenderer(LOGGER)) {
            return;
        }
        mc.displayGuiScreen(new BridgeLabGui());
        try {
            mc.setIngameNotInFocus();
        } catch (Throwable ignored) {
        }
        LOGGER.info("[BRIDGELAB_UI] Current screen after open -> {}",
            mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName());
    }

    /**
     * Legacy OneConfig UI path retained for fallback/reference. It is not bound
     * to the main BridgeLab open key.
     */
    @SuppressWarnings("unused")
    private void openLegacyOneConfigUi() {
        BridgeLabMod mod = BridgeLabMod.getInstance();
        if (mod != null && mc.currentScreen == null) {
            config.dismissFirstRunHint();
            LOGGER.info("[BridgeLab] Opening legacy OneConfig UI");
            mod.openLegacyOneConfigUi();
        }
    }

    private void showKeybindStatus(String statusText) {
        if (statusText == null || statusText.isEmpty()) {
            return;
        }
        if (mc.ingameGUI != null) {
            mc.ingameGUI.setRecordPlaying(statusText, false);
        }
    }

    private void triggerCoreAction(BridgeLabConfig.CoreActionKeybind action) {
        if (action == null) {
            return;
        }
        if (config.isMultiplayerSafeMode()) {
            showKeybindStatus("Disabled in Server Safe Mode");
            return;
        }
        BridgeLabPracticeHelper.Result result;
        switch (action) {
            case MARK_START:
                result = practiceHelper.markStartPoint();
                break;
            case RESET_DRILL:
                result = practiceHelper.resetGuidedDrill();
                break;
            case RETURN_TO_START:
                result = practiceHelper.resetToMarkedStart();
                break;
            default:
                return;
        }
        if ((action == BridgeLabConfig.CoreActionKeybind.RETURN_TO_START
            || action == BridgeLabConfig.CoreActionKeybind.RESET_DRILL)
            && result != null && result.success) {
            practiceHelper.showReturnResult(result, recorder);
        } else {
            practiceHelper.showResult(result);
        }
    }

    private void renderDevOverlay() {
        if (!config.isDeveloperModeEnabled() || !config.isDevOverlayEnabled() || mc.fontRendererObj == null) {
            return;
        }

        UiTheme theme = UiTheme.resolve(config.getTheme());
        DebugSnapshot snapshot = engine.getLastDebugSnapshot();
        String[] lines = buildDevOverlayLines(snapshot);
        int padding = 9;
        int headerHeight = 24;
        int lineHeight = mc.fontRendererObj.FONT_HEIGHT + 2;
        int rawWidth = 0;
        for (String line : lines) {
            rawWidth = Math.max(rawWidth, mc.fontRendererObj.getStringWidth(line));
        }
        rawWidth = Math.max(230, rawWidth + padding * 2);
        int rawHeight = headerHeight + lines.length * lineHeight + padding * 2;
        BridgeLabHudRenderer.HudBounds bounds = getDevOverlayBounds();
        float overlayScale = BridgeLabHudRenderer.getDevOverlayRenderScale(mc, config);

        GlStateManager.pushMatrix();
        GlStateManager.translate(bounds.x, bounds.y, 0.0F);
        GlStateManager.scale(overlayScale, overlayScale, 1.0F);
        UiDraw.drawShadow(theme, 0, 0, rawWidth, rawHeight, 10);
        UiDraw.drawPaneSurface(theme, 0, 0, rawWidth, rawHeight, 10);
        UiDraw.drawRoundedRect(9, 9, 4, 14, 2, theme.accentStrong);
        mc.fontRendererObj.drawString("BridgeLab Dev", 18, 10, theme.text);
        mc.fontRendererObj.drawString("classifier", rawWidth - mc.fontRendererObj.getStringWidth("classifier") - 10,
            10, theme.muted);
        for (int index = 0; index < lines.length; index++) {
            mc.fontRendererObj.drawString(lines[index], padding, padding + headerHeight + index * lineHeight,
                index == 0 ? theme.subtle : theme.text);
        }
        GlStateManager.popMatrix();
    }

    public BridgeLabHudRenderer.HudBounds getDevOverlayBounds() {
        if (mc.fontRendererObj == null) {
            int x = BridgeLabHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayX());
            int y = BridgeLabHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayY());
            return new BridgeLabHudRenderer.HudBounds(x, y, 0, 0);
        }
        String[] lines = buildDevOverlayLines(engine.getLastDebugSnapshot());
        int boxWidth = 0;
        for (String line : lines) {
            boxWidth = Math.max(boxWidth, mc.fontRendererObj.getStringWidth(line));
        }

        int padding = 9;
        int headerHeight = 24;
        int lineHeight = mc.fontRendererObj.FONT_HEIGHT + 2;
        int rawHeight = headerHeight + lines.length * lineHeight + padding * 2;
        int rawWidth = Math.max(230, boxWidth + padding * 2);
        float overlayScale = BridgeLabHudRenderer.getDevOverlayRenderScale(mc, config);
        ScaledResolution resolution = new ScaledResolution(mc);
        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        int width = Math.round(rawWidth * overlayScale);
        int height = Math.round(rawHeight * overlayScale);
        int margin = Math.max(8, BridgeLabHudRenderer.scaleBaseUiCoordinate(mc, 8));
        int x = Math.max(margin, Math.min(BridgeLabHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayX()),
            screenWidth - width - margin));
        int y = Math.max(margin, Math.min(BridgeLabHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayY()),
            screenHeight - height - margin));
        return new BridgeLabHudRenderer.HudBounds(x, y, width, height);
    }

    private String[] buildDevOverlayLines(DebugSnapshot snapshot) {
        if (snapshot == null) {
            return new String[] {
                "Visible " + BridgeLabDetectionEngine.getStateDisplayName(engine.getState()),
                "Classifier waiting",
                "No debug snapshot yet"
            };
        }
        return new String[] {
            "Visible " + BridgeLabDetectionEngine.getStateDisplayName(engine.getState()) + " | Classifier " + BridgeLabDetectionEngine.getModeDisplayName(snapshot.state)
                + " | " + formatPercent(snapshot.confidence),
            "Horizontal " + formatDouble(snapshot.horizontalTrend) + " | Vertical " + formatDouble(snapshot.verticalTrend),
            "Crouch " + formatState(snapshot.crouchActive) + " | Jump " + formatState(snapshot.jumpActive) + " | Use " + formatState(snapshot.useItemActive),
            "Move F/B/L/R " + formatState(snapshot.forwardActive) + "/" + formatState(snapshot.backActive)
                + "/" + formatState(snapshot.leftActive) + "/" + formatState(snapshot.rightActive),
            "Crouch window " + formatPercent(snapshot.crouchRatio) + " | Rhythm " + formatPercent(snapshot.crouchRhythmConsistency),
            "Use rhythm " + formatPercent(snapshot.useRhythmConsistency) + " | Jump window " + formatPercent(snapshot.jumpRatio),
            "Outward " + formatPercent(snapshot.outwardRatio) + " | Stair " + formatPercent(snapshot.staircaseRatio)
                + " | Same column " + formatPercent(snapshot.sameColumnRatio),
            "Interval " + snapshot.intervalMs + "ms",
            "Why " + snapshot.reason
        };
    }

    private String formatPercent(double value) {
        return Integer.toString((int) Math.round(value * 100.0D)) + "%";
    }

    private String formatDouble(double value) {
        return Double.toString(Math.round(value * 100.0D) / 100.0D);
    }

    private String formatState(boolean active) {
        return active ? "On" : "Off";
    }

    /**
     * Gets HUD renderer.
     */
    public BridgeLabHudRenderer getHudRenderer() {
        return hudRenderer;
    }

    private void syncWorldContext() {
        String nextWorldKey = resolveWorldKey();
        String previousWorldKey = lastWorldKey == null ? "" : lastWorldKey;
        config.setActiveWorldKey(nextWorldKey);
        if (!previousWorldKey.equals(nextWorldKey)) {
            handleWorldContextChanged(previousWorldKey, nextWorldKey);
            lastWorldKey = nextWorldKey;
        }
    }

    private String resolveWorldKey() {
        if (mc.theWorld == null) {
            return "";
        }
        try {
            ISaveHandler saveHandler = mc.theWorld.getSaveHandler();
            if (saveHandler != null) {
                String worldDirectory = saveHandler.getWorldDirectoryName();
                return worldDirectory == null ? "" : worldDirectory.trim();
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private void handleWorldContextChanged(String previousWorldKey, String nextWorldKey) {
        previousUseItemDown = false;
        previousCoachReady = false;
        lastCueSoundMs = 0L;
        tickCounter = 0L;
        engine.reset();
        recorder.resetWorldRuntimeState(nextWorldKey.isEmpty()
            ? "Live session cleared while no world is active. Saved sessions are unchanged."
            : "Live session cleared after switching worlds. Saved sessions are unchanged.");
        devRecorder.setSessionContextName("");
        if (config.isDebugLoggingEnabled() && !previousWorldKey.equals(nextWorldKey)) {
            LOGGER.info("BridgeLab world context changed: {} -> {}", previousWorldKey, nextWorldKey);
        }
    }

    private void syncCueSound(long now) {
        boolean ready = config.isCueSoundEnabled()
            && mc.currentScreen == null
            && engine.getCoachPlan() != null
            && engine.getCoachPlan().isActive()
            && engine.isCoachReady();
        if (ready && !previousCoachReady && now - lastCueSoundMs >= CUE_SOUND_COOLDOWN_MS
            && mc.getSoundHandler() != null) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(CUE_SOUND, 1.12F));
            lastCueSoundMs = now;
        }
        previousCoachReady = ready;
    }
}
