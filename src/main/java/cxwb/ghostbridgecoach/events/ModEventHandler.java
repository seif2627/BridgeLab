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
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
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
    private final Minecraft mc;
    private final DetectionEngine engine;
    private final SessionRecorder recorder;
    private final DevRecorder devRecorder;
    private final ModConfig config;
    private final GhostCoachKeybinds keybinds;
    private final LiveHudRenderer hudRenderer;
    private final PracticeHelper practiceHelper;

    private long tickCounter;
    private boolean previousUseItemDown;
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
            ModConfig.GuidedPreset preset;
            while ((preset = keybinds.consumeTriggeredPreset()) != null) {
                config.applyGuidedPreset(preset);
                showKeybindStatus("Guided preset: " + preset.getDisplayName());
            }
            return;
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

    private void renderDevOverlay() {
        if (!config.isDeveloperModeEnabled() || !config.isDevOverlayEnabled() || mc.fontRendererObj == null) {
            return;
        }
        if (mc.currentScreen instanceof PanelGui) {
            return;
        }

        UiTheme theme = UiTheme.resolve(config.getTheme());
        DebugSnapshot snapshot = engine.getLastDebugSnapshot();
        String[] lines = {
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
        int boxWidth = 0;
        for (String line : lines) {
            boxWidth = Math.max(boxWidth, mc.fontRendererObj.getStringWidth(line));
        }

        int padding = 6;
        int lineHeight = mc.fontRendererObj.FONT_HEIGHT + 2;
        int height = lines.length * lineHeight + padding * 2 - 2;
        ScaledResolution resolution = new ScaledResolution(mc);
        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        int x = 8;
        int y = 8;

        if (config.isHudEnabled()) {
            LiveHudRenderer.HudBounds hudBounds = hudRenderer.getHudBounds();
            if (rectanglesOverlap(x, y, boxWidth + padding * 2, height, hudBounds.x, hudBounds.y, hudBounds.width, hudBounds.height)) {
                int rightX = hudBounds.x + hudBounds.width + 8;
                int leftX = hudBounds.x - (boxWidth + padding * 2) - 8;
                int belowY = hudBounds.y + hudBounds.height + 8;
                if (rightX + boxWidth + padding * 2 <= screenWidth - 8) {
                    x = rightX;
                    y = hudBounds.y;
                } else if (belowY + height <= screenHeight - 8) {
                    y = belowY;
                } else if (leftX >= 8) {
                    x = leftX;
                    y = hudBounds.y;
                } else {
                    y = Math.max(8, screenHeight - height - 8);
                }
            }
        }

        x = Math.max(8, Math.min(x, screenWidth - (boxWidth + padding * 2) - 8));
        y = Math.max(8, Math.min(y, screenHeight - height - 8));

        Gui.drawRect(x, y, x + boxWidth + padding * 2, y + height, theme.cardFill);
        Gui.drawRect(x, y, x + boxWidth + padding * 2, y + 1, theme.cardBorder);
        Gui.drawRect(x, y + height - 1, x + boxWidth + padding * 2, y + height, theme.cardBorder);
        Gui.drawRect(x, y, x + 1, y + height, theme.cardBorder);
        Gui.drawRect(x + boxWidth + padding * 2 - 1, y, x + boxWidth + padding * 2, y + height, theme.cardBorder);

        for (int index = 0; index < lines.length; index++) {
            mc.fontRendererObj.drawString(lines[index], x + padding, y + padding + index * lineHeight, theme.text);
        }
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

    private boolean rectanglesOverlap(int ax, int ay, int aw, int ah, int bx, int by, int bw, int bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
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
}
