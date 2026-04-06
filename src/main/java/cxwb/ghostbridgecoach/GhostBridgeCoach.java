package cxwb.ghostbridgecoach;

import java.io.File;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import cxwb.ghostbridgecoach.client.GhostCoachKeybinds;
import cxwb.ghostbridgecoach.config.ModConfig;
import cxwb.ghostbridgecoach.events.ModEventHandler;
import cxwb.ghostbridgecoach.features.DevRecorder;
import cxwb.ghostbridgecoach.features.DetectionEngine;
import cxwb.ghostbridgecoach.features.SessionRecorder;

/**
 * Ghost Bridge Coach - A Minecraft mod for bridging practice.
 *
 * Tracks player bridging stats and provides real-time feedback.
 *
 * @author cxwb
 */
@Mod(modid = GhostBridgeCoach.MODID,
      name = GhostBridgeCoach.NAME,
      version = GhostBridgeCoach.VERSION,
      guiFactory = "cxwb.ghostbridgecoach.client.config.GhostBridgeCoachGuiFactory",
      useMetadata = true)
public class GhostBridgeCoach {

    public static final String MODID = "ghostbridgecoach";
    public static final String NAME = "Ghost Bridge Coach";
    public static final String VERSION = "1.0.0";

    private static GhostBridgeCoach instance;

    private ModConfig config;
    private DetectionEngine engine;
    private SessionRecorder recorder;
    private DevRecorder devRecorder;
    private GhostCoachKeybinds keybinds;
    private ModEventHandler eventHandler;

    /**
     * Gets mod instance.
     */
    public static GhostBridgeCoach getInstance() {
        return instance;
    }

    /**
     * Gets config.
     */
    public ModConfig getConfig() {
        return config;
    }

    /**
     * Gets detection engine.
     */
    public DetectionEngine getEngine() {
        return engine;
    }

    /**
     * Gets session recorder.
     */
    public SessionRecorder getRecorder() {
        return recorder;
    }

    /**
     * Gets dev recorder.
     */
    public DevRecorder getDevRecorder() {
        return devRecorder;
    }

    /**
     * Gets event handler.
     */
    public ModEventHandler getEventHandler() {
        return eventHandler;
    }

    public GhostCoachKeybinds getKeybinds() {
        return keybinds;
    }

    /**
     * Pre-initialization.
     */
    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        instance = this;
        config = new ModConfig(event.getModConfigurationDirectory());
        File runtimeRoot = event.getModConfigurationDirectory().getParentFile();
        File dataDirectory = runtimeRoot == null
            ? new File(GhostBridgeCoach.MODID)
            : new File(runtimeRoot, GhostBridgeCoach.MODID);
        engine = new DetectionEngine(config);
        recorder = new SessionRecorder(dataDirectory);
        devRecorder = new DevRecorder(config, engine, dataDirectory);
        keybinds = new GhostCoachKeybinds(config);
    }

    /**
     * Initialization.
     */
    @EventHandler
    public void init(FMLInitializationEvent event) {
        keybinds.registerAll();
        eventHandler = new ModEventHandler(engine, recorder, devRecorder, config, keybinds);
        MinecraftForge.EVENT_BUS.register(eventHandler);
    }
}
