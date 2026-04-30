package cxwb.bridgelab;

import java.io.File;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import cxwb.bridgelab.client.input.BridgeLabKeybinds;
import cxwb.bridgelab.client.ui.legacy.oneconfig.BridgeLabOneConfig;
import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.client.BridgeLabEventHandler;
import cxwb.bridgelab.features.sessions.BridgeLabDevRecorder;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine;
import cxwb.bridgelab.features.sessions.BridgeLabSessionRecorder;

/**
 * BridgeLab - A Minecraft mod for bridging practice.
 *
 * Tracks player bridging stats and provides real-time feedback.
 *
 * @author cxwb
 */
@Mod(modid = BridgeLabMod.MODID,
      name = BridgeLabMod.NAME,
      version = BridgeLabMod.VERSION,
      guiFactory = "cxwb.bridgelab.client.ui.BridgeLabGuiFactory",
      useMetadata = true)
public class BridgeLabMod {

    public static final String MODID = "bridgelab";
    public static final String NAME = "BridgeLab";
    public static final String VERSION = "1.0.0";

    private static BridgeLabMod instance;

    private BridgeLabConfig config;
    private BridgeLabDetectionEngine engine;
    private BridgeLabSessionRecorder recorder;
    private BridgeLabDevRecorder devRecorder;
    private BridgeLabKeybinds keybinds;
    private BridgeLabEventHandler eventHandler;
    private BridgeLabOneConfig oneConfig;

    /**
     * Gets mod instance.
     */
    public static BridgeLabMod getInstance() {
        return instance;
    }

    /**
     * Gets config.
     */
    public BridgeLabConfig getConfig() {
        return config;
    }

    /**
     * Gets detection engine.
     */
    public BridgeLabDetectionEngine getEngine() {
        return engine;
    }

    /**
     * Gets session recorder.
     */
    public BridgeLabSessionRecorder getRecorder() {
        return recorder;
    }

    /**
     * Gets dev recorder.
     */
    public BridgeLabDevRecorder getBridgeLabDevRecorder() {
        return devRecorder;
    }

    /**
     * Gets event handler.
     */
    public BridgeLabEventHandler getEventHandler() {
        return eventHandler;
    }

    public BridgeLabKeybinds getKeybinds() {
        return keybinds;
    }

    public BridgeLabOneConfig getOneConfig() {
        BridgeLabOneConfig active = BridgeLabOneConfig.getActiveConfig();
        return active == null ? oneConfig : active;
    }

    /**
     * Legacy OneConfig UI retained as fallback/reference while BridgeLab UI is
     * the main in-game configuration path.
     */
    public void openLegacyOneConfigUi() {
        if (oneConfig != null || BridgeLabOneConfig.getActiveConfig() != null) {
            BridgeLabOneConfig.openActiveGui();
        }
    }

    public void openOneConfigGui() {
        openLegacyOneConfigUi();
    }

    public void openOneConfigMainGui() {
        if (oneConfig != null || BridgeLabOneConfig.getActiveConfig() != null) {
            BridgeLabOneConfig.openActiveMainGui();
        }
    }

    /**
     * Pre-initialization.
     */
    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        instance = this;
        config = new BridgeLabConfig(event.getModConfigurationDirectory());
        oneConfig = new BridgeLabOneConfig(config);
        File runtimeRoot = event.getModConfigurationDirectory().getParentFile();
        File dataDirectory = runtimeRoot == null
            ? new File(BridgeLabMod.MODID)
            : new File(runtimeRoot, BridgeLabMod.MODID);
        engine = new BridgeLabDetectionEngine(config);
        recorder = new BridgeLabSessionRecorder(dataDirectory);
        devRecorder = new BridgeLabDevRecorder(config, engine, dataDirectory);
        keybinds = new BridgeLabKeybinds(config);
    }

    /**
     * Initialization.
     */
    @EventHandler
    public void init(FMLInitializationEvent event) {
        keybinds.registerAll();
        eventHandler = new BridgeLabEventHandler(engine, recorder, devRecorder, config, keybinds);
        BridgeLabOneConfig.bindRuntime(engine, recorder, devRecorder, config);
        MinecraftForge.EVENT_BUS.register(eventHandler);
    }
}
