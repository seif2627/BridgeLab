package cxwb.ghostbridgecoach.features;

import cxwb.ghostbridgecoach.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommandManager;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.BlockPos;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

/**
 * Singleplayer-only practice helpers.
 */
public class PracticeHelper {

    private final Minecraft mc;
    private final ModConfig config;
    private final DetectionEngine engine;

    public PracticeHelper(ModConfig config, DetectionEngine engine) {
        this.mc = Minecraft.getMinecraft();
        this.config = config;
        this.engine = engine;
    }

    public void syncWorldContext() {
        config.setActiveWorldKey(resolveWorldKey());
    }

    public Result applyPracticeWorldSetup() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null) {
            return Result.failure("Practice World Setup is singleplayer only.");
        }

        ICommandManager commandManager = server.getCommandManager();
        String playerName = mc.thePlayer.getName();
        execute(commandManager, server, "time set day");
        execute(commandManager, server, "weather clear 999999");
        execute(commandManager, server, "difficulty peaceful");
        execute(commandManager, server, "gamerule doDaylightCycle false");
        execute(commandManager, server, "gamerule doMobSpawning false");
        execute(commandManager, server, "gamerule keepInventory true");
        execute(commandManager, server, String.format(Locale.US, "spawnpoint %s %.0f %.0f %.0f",
            playerName,
            Math.floor(mc.thePlayer.posX),
            Math.floor(mc.thePlayer.posY),
            Math.floor(mc.thePlayer.posZ)));
        return Result.success("Practice world set to day, clear, peaceful, keepInventory, and no mob spawning.");
    }

    public Result giveBlocks() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null) {
            return Result.failure("Give Blocks is singleplayer only.");
        }

        ICommandManager commandManager = server.getCommandManager();
        String playerName = mc.thePlayer.getName();
        execute(commandManager, server, "give " + playerName + " minecraft:wool 64 0");
        execute(commandManager, server, "give " + playerName + " minecraft:wool 64 0");
        execute(commandManager, server, "give " + playerName + " minecraft:wool 64 0");
        return Result.success("Gave 3 stacks of wool blocks for practice.");
    }

    public Result setTimeDay() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null) {
            return Result.failure("Set Time Day is singleplayer only.");
        }
        execute(server.getCommandManager(), server, "time set day");
        return Result.success("Set world time to day.");
    }

    public Result clearWeather() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null) {
            return Result.failure("Clear Weather is singleplayer only.");
        }
        execute(server.getCommandManager(), server, "weather clear 999999");
        return Result.success("Cleared weather.");
    }

    public Result setPeaceful() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null) {
            return Result.failure("Set Peaceful is singleplayer only.");
        }
        execute(server.getCommandManager(), server, "difficulty peaceful");
        return Result.success("Set difficulty to peaceful. Passive animals can still remain, which is normal.");
    }

    public Result refillHotbarBlocks() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null) {
            return Result.failure("Refill Hotbar is singleplayer only.");
        }

        ICommandManager commandManager = server.getCommandManager();
        String playerName = mc.thePlayer.getName();
        for (int slot = 0; slot < 9; slot++) {
            execute(commandManager, server,
                "replaceitem entity " + playerName + " slot.hotbar." + slot + " minecraft:wool 64 0");
        }
        return Result.success("Refilled the hotbar with bridge blocks.");
    }

    public Result markStartPoint() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (mc.thePlayer == null) {
            return Result.failure("No player available to mark a start point.");
        }
        if (server == null) {
            return Result.failure("Mark Start is singleplayer only.");
        }

        int clearedBlocks = clearTrackedGuidedPracticeBlocks(server);

        config.setMarkedStartPoint(
            mc.thePlayer.posX,
            mc.thePlayer.posY,
            mc.thePlayer.posZ,
            mc.thePlayer.rotationYaw,
            mc.thePlayer.rotationPitch);
        if (engine != null) {
            engine.onMarkedStartPointChanged();
        }
        updateSpawnToMarkedStart();
        return Result.success(clearedBlocks > 0
            ? "Marked the practice start point, updated respawn, and cleared " + clearedBlocks + " tracked drill blocks."
            : "Marked the current location as the practice start point and updated the practice respawn point.");
    }

    public Result resetToMarkedStart() {
        return resetToMarkedStart(false);
    }

    public Result resetGuidedDrill() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null) {
            return Result.failure("Reset Drill is singleplayer only.");
        }
        if (!config.hasMarkedStartPoint()) {
            return Result.failure("Mark a start point first.");
        }

        int clearedBlocks = clearTrackedGuidedPracticeBlocks(server);
        if (engine != null) {
            engine.resetGuidedDrillState(true);
        }
        Result teleportResult = teleportToMarkedStart(server, false);
        if (!teleportResult.success) {
            return teleportResult;
        }
        return Result.success(clearedBlocks > 0
            ? "Reset the guided drill, cleared " + clearedBlocks + " tracked practice blocks, and returned to start."
            : "Reset the guided drill and returned to the marked practice start point.");
    }

    public boolean autoReturnToMarkedStart() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null || !config.hasMarkedStartPoint()) {
            return false;
        }
        Result result = teleportToMarkedStart(server, true);
        if (result.success && engine != null) {
            engine.onGuidedAutoReturnedToStart();
        }
        return result.success;
    }

    private Result resetToMarkedStart(boolean automatic) {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null) {
            return Result.failure("Reset To Start is singleplayer only.");
        }
        if (!config.hasMarkedStartPoint()) {
            return Result.failure("Mark a start point first.");
        }

        Result result = teleportToMarkedStart(server, automatic);
        if (result.success && engine != null) {
            engine.resetGuidedDrillState(false);
        }
        return result;
    }

    private Result teleportToMarkedStart(IntegratedServer server, boolean automatic) {
        String command = String.format(Locale.US, "tp %s %.2f %.2f %.2f %.2f %.2f",
            mc.thePlayer.getName(),
            config.getMarkedStartX(),
            config.getMarkedStartY(),
            config.getMarkedStartZ(),
            config.getMarkedStartYaw(),
            config.getMarkedStartPitch());
        execute(server.getCommandManager(), server, command);
        updateSpawnToMarkedStart();
        return Result.success(automatic
            ? "Auto returned to the marked practice start point."
            : "Returned to the marked practice start point.");
    }

    public Result clearMarkedStartPoint() {
        syncWorldContext();
        if (!config.hasMarkedStartPoint()) {
            return Result.failure("No marked practice start point to clear.");
        }
        config.clearMarkedStartPoint();
        if (engine != null) {
            engine.onMarkedStartPointChanged();
        }
        return Result.success("Cleared the marked practice start point.");
    }

    public void showResult(Result result) {
        if (result == null || result.message == null || result.message.isEmpty()) {
            return;
        }

        if (mc.ingameGUI != null) {
            mc.ingameGUI.setRecordPlaying(result.message, false);
        }
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("[Ghost Bridge Coach] " + result.message));
        }
    }

    private IntegratedServer getIntegratedServer() {
        if (!mc.isSingleplayer()) {
            return null;
        }
        return mc.getIntegratedServer();
    }

    private void execute(ICommandManager commandManager, IntegratedServer server, String command) {
        if (commandManager != null) {
            commandManager.executeCommand(server, command);
        }
    }

    private int clearTrackedGuidedPracticeBlocks(IntegratedServer server) {
        if (engine == null || server == null) {
            return 0;
        }

        List<BlockPos> trackedBlocks = engine.getTrackedGuidedPracticeBlocksSnapshot();
        if (trackedBlocks.isEmpty()) {
            return 0;
        }

        int clearedBlocks = 0;
        WorldServer worldServer = mc.theWorld == null ? null : server.worldServerForDimension(mc.theWorld.provider.getDimensionId());
        if (worldServer != null) {
            for (BlockPos blockPos : trackedBlocks) {
                if (blockPos == null) {
                    continue;
                }
                if (!worldServer.isAirBlock(blockPos)) {
                    worldServer.setBlockToAir(blockPos);
                    worldServer.markBlockForUpdate(blockPos);
                }
                clearedBlocks++;
            }
            engine.clearTrackedGuidedPracticeBlocks();
            return clearedBlocks;
        }

        ICommandManager commandManager = server.getCommandManager();
        for (BlockPos blockPos : trackedBlocks) {
            execute(commandManager, server, String.format(Locale.US, "setblock %d %d %d air 0 replace",
                Integer.valueOf(blockPos.getX()),
                Integer.valueOf(blockPos.getY()),
                Integer.valueOf(blockPos.getZ())));
            clearedBlocks++;
        }
        engine.clearTrackedGuidedPracticeBlocks();
        return clearedBlocks;
    }

    private void updateSpawnToMarkedStart() {
        syncWorldContext();
        IntegratedServer server = getIntegratedServer();
        if (server == null || mc.thePlayer == null || !config.hasMarkedStartPoint()) {
            return;
        }

        String command = String.format(Locale.US, "spawnpoint %s %.0f %.0f %.0f",
            mc.thePlayer.getName(),
            Math.floor(config.getMarkedStartX()),
            Math.floor(config.getMarkedStartY()),
            Math.floor(config.getMarkedStartZ()));
        execute(server.getCommandManager(), server, command);
    }

    private String resolveWorldKey() {
        if (mc.theWorld != null) {
            try {
                ISaveHandler saveHandler = mc.theWorld.getSaveHandler();
                if (saveHandler != null) {
                    String worldDirectory = saveHandler.getWorldDirectoryName();
                    if (worldDirectory != null && !worldDirectory.trim().isEmpty()) {
                        return worldDirectory.trim();
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        IntegratedServer server = getIntegratedServer();
        if (server == null) {
            return "";
        }

        String reflectedWorldKey = getServerString(server, "getFolderName");
        if (reflectedWorldKey.isEmpty()) {
            reflectedWorldKey = getServerString(server, "getWorldName");
        }
        return reflectedWorldKey;
    }

    private String getServerString(IntegratedServer server, String methodName) {
        try {
            Method method = server.getClass().getMethod(methodName);
            Object value = method.invoke(server);
            return value == null ? "" : value.toString().trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    public static class Result {
        public final boolean success;
        public final String message;

        private Result(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public static Result success(String message) {
            return new Result(true, message);
        }

        public static Result failure(String message) {
            return new Result(false, message);
        }
    }
}
