package cxwb.ghostbridgecoach.events;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import cxwb.ghostbridgecoach.client.GhostCoachKeybinds;
import cxwb.ghostbridgecoach.client.LiveHudRenderer;
import cxwb.ghostbridgecoach.client.PanelGui;
import cxwb.ghostbridgecoach.client.ui.UiTheme;
import cxwb.ghostbridgecoach.config.ModConfig;
import cxwb.ghostbridgecoach.features.DevRecorder;
import cxwb.ghostbridgecoach.features.DetectionEngine;
import cxwb.ghostbridgecoach.features.DetectionEngine.DebugSnapshot;
import cxwb.ghostbridgecoach.features.DetectionEngine.PlacementEvent;
import cxwb.ghostbridgecoach.features.PracticeHelper;
import cxwb.ghostbridgecoach.features.SessionRecorder;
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
 * Event handler for Ghost Bridge Coach.
 */
public class ModEventHandler {

    private static final Logger LOGGER = LogManager.getLogger("GhostBridgeCoach");
    private static final long CUE_SOUND_COOLDOWN_MS = 120L;
    private static final ResourceLocation CUE_SOUND = new ResourceLocation("note.pling");
    private final Minecraft mc;
    private final DetectionEngine engine;
    private final SessionRecorder recorder;
    private final DevRecorder devRecorder;
    private final ModConfig config;
    private final GhostCoachKeybinds keybinds;
    private final LiveHudRenderer hudRenderer;
    private final PracticeHelper practiceHelper;

    private long tickCounter;
    private long lastCueSoundMs;
    private boolean previousUseItemDown;
    private boolean previousCoachReady;
    private String lastWorldKey = "";

    public ModEventHandler(DetectionEngine engine, SessionRecorder recorder, DevRecorder devRecorder,
                           ModConfig config, GhostCoachKeybinds keybinds) {
        this.mc = Minecraft.getMinecraft();
        this.engine = engine;
        this.recorder = recorder;
        this.devRecorder = devRecorder;
        this.config = config;
        this.keybinds = keybinds;
        this.config.hideRuntimeOverlays();
        this.hudRenderer = new LiveHudRenderer(engine, config);
        this.practiceHelper = new PracticeHelper(config, engine);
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
            if (config.isDebugLoggingEnabled()) {
                LOGGER.info("GhostBridgeCoach guided auto return {}", autoReturnSuccess ? "completed" : "failed");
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
            togglePanel();
            return;
        }

        if (!state) {
            return;
        }

        if (mc.currentScreen == null && keybinds != null) {
            boolean handled = false;
            ModConfig.GuidedPreset preset;
            while ((preset = keybinds.consumeTriggeredPreset()) != null) {
                showKeybindStatus(engine.applyGuidedPreset(preset));
                handled = true;
            }
            ModConfig.CoreActionKeybind action;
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
     * Toggles panel open/closed.
     */
    private void togglePanel() {
        if (mc.currentScreen instanceof PanelGui) {
            ((PanelGui) mc.currentScreen).requestToggleClose();
            if (config.isDebugLoggingEnabled()) {
                LOGGER.info("GhostBridgeCoach panel toggled: close_requested");
            }
            return;
        } else if (mc.currentScreen == null) {
            config.dismissFirstRunHint();
            mc.displayGuiScreen(new PanelGui(engine, recorder, devRecorder, config, keybinds));
            if (config.isDebugLoggingEnabled()) {
                LOGGER.info("GhostBridgeCoach panel toggled: opened");
            }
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

    private void triggerCoreAction(ModConfig.CoreActionKeybind action) {
        if (action == null) {
            return;
        }
        PracticeHelper.Result result;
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
        practiceHelper.showResult(result);
    }

    private void renderDevOverlay() {
        if (!config.isDeveloperModeEnabled() || !config.isDevOverlayEnabled() || mc.fontRendererObj == null) {
            return;
        }
        if (mc.currentScreen instanceof PanelGui) {
            return;
        }

        UiTheme theme = UiTheme.resolve(config.getTheme());
        DebugSnapshot snapshot = engine.getLastDebugSnapshot();
        String[] lines = buildDevOverlayLines(snapshot);
        int padding = 6;
        int lineHeight = mc.fontRendererObj.FONT_HEIGHT + 2;
        int rawWidth = 0;
        for (String line : lines) {
            rawWidth = Math.max(rawWidth, mc.fontRendererObj.getStringWidth(line));
        }
        int rawHeight = lines.length * lineHeight + padding * 2 - 2;
        LiveHudRenderer.HudBounds bounds = getDevOverlayBounds();
        float overlayScale = LiveHudRenderer.getDevOverlayRenderScale(mc, config);

        GlStateManager.pushMatrix();
        GlStateManager.translate(bounds.x, bounds.y, 0.0F);
        GlStateManager.scale(overlayScale, overlayScale, 1.0F);
        Gui.drawRect(0, 0, rawWidth + padding * 2, rawHeight, theme.cardFill);
        Gui.drawRect(0, 0, rawWidth + padding * 2, 1, theme.cardBorder);
        Gui.drawRect(0, rawHeight - 1, rawWidth + padding * 2, rawHeight, theme.cardBorder);
        Gui.drawRect(0, 0, 1, rawHeight, theme.cardBorder);
        Gui.drawRect(rawWidth + padding * 2 - 1, 0, rawWidth + padding * 2, rawHeight, theme.cardBorder);
        for (int index = 0; index < lines.length; index++) {
            mc.fontRendererObj.drawString(lines[index], padding, padding + index * lineHeight, theme.text);
        }
        GlStateManager.popMatrix();
    }

    public LiveHudRenderer.HudBounds getDevOverlayBounds() {
        if (mc.fontRendererObj == null) {
            int x = LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayX());
            int y = LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayY());
            return new LiveHudRenderer.HudBounds(x, y, 0, 0);
        }
        String[] lines = buildDevOverlayLines(engine.getLastDebugSnapshot());
        int boxWidth = 0;
        for (String line : lines) {
            boxWidth = Math.max(boxWidth, mc.fontRendererObj.getStringWidth(line));
        }

        int padding = 6;
        int lineHeight = mc.fontRendererObj.FONT_HEIGHT + 2;
        int rawHeight = lines.length * lineHeight + padding * 2 - 2;
        int rawWidth = boxWidth + padding * 2;
        float overlayScale = LiveHudRenderer.getDevOverlayRenderScale(mc, config);
        ScaledResolution resolution = new ScaledResolution(mc);
        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        int width = Math.round(rawWidth * overlayScale);
        int height = Math.round(rawHeight * overlayScale);
        int margin = Math.max(8, LiveHudRenderer.scaleBaseUiCoordinate(mc, 8));
        int x = Math.max(margin, Math.min(LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayX()),
            screenWidth - width - margin));
        int y = Math.max(margin, Math.min(LiveHudRenderer.scaleBaseUiCoordinate(mc, config.getDevOverlayY()),
            screenHeight - height - margin));
        return new LiveHudRenderer.HudBounds(x, y, width, height);
    }

    private String[] buildDevOverlayLines(DebugSnapshot snapshot) {
        return new String[] {
            "Visible:" + DetectionEngine.getStateDisplayName(engine.getState()) + " Classifier:" + DetectionEngine.getModeDisplayName(snapshot.state)
                + " Confidence:" + formatPercent(snapshot.confidence),
            "Horizontal:" + formatDouble(snapshot.horizontalTrend) + " Vertical:" + formatDouble(snapshot.verticalTrend),
            "Crouch:" + formatState(snapshot.crouchActive) + " Jump:" + formatState(snapshot.jumpActive) + " Use:" + formatState(snapshot.useItemActive),
            "Move F/B/L/R:" + formatState(snapshot.forwardActive) + "/" + formatState(snapshot.backActive)
                + "/" + formatState(snapshot.leftActive) + "/" + formatState(snapshot.rightActive),
            "CrouchWin:" + formatPercent(snapshot.crouchRatio) + " Rhythm:" + formatPercent(snapshot.crouchRhythmConsistency),
            "UseRhythm:" + formatPercent(snapshot.useRhythmConsistency) + " JumpWin:" + formatPercent(snapshot.jumpRatio),
            "Outward:" + formatPercent(snapshot.outwardRatio) + " Stair:" + formatPercent(snapshot.staircaseRatio)
                + " SameColumn:" + formatPercent(snapshot.sameColumnRatio),
            "Interval:" + snapshot.intervalMs + "ms",
            "Why:" + snapshot.reason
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
    public LiveHudRenderer getHudRenderer() {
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
        if (mc.currentScreen instanceof PanelGui) {
            ((PanelGui) mc.currentScreen).onWorldContextChanged();
        }
        if (config.isDebugLoggingEnabled() && !previousWorldKey.equals(nextWorldKey)) {
            LOGGER.info("GhostBridgeCoach world context changed: {} -> {}", previousWorldKey, nextWorldKey);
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
