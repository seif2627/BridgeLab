package cxwb.bridgelab.features.sessions;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.ClickMode;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.PlacementEvent;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.PlacementMode;
import cxwb.bridgelab.features.detection.GroundTruthLabel;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovementInput;

/**
 * Writes structured development logs for detection tuning.
 *
 * Uses a bounded queue and background writer thread so the client thread never
 * blocks on filesystem IO.
 */
public final class BridgeLabDevRecorder {

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");

    private static final int QUEUE_CAPACITY = 8192;
    private static final int WRITER_BUFFER_SIZE = 64 * 1024;
    private static final int FLUSH_LINE_THRESHOLD = 20;
    private static final long FLUSH_INTERVAL_MS = 1000L;

    private final Minecraft mc;
    private final BridgeLabConfig config;
    private final BridgeLabDetectionEngine engine;
    private final File devLogDirectory;
    private final ArrayBlockingQueue<String> queue;
    private final StringBuilder lineBuffer;

    private volatile boolean recording;
    private volatile File currentLogFile;
    private volatile String lastStatusText;
    private volatile String sessionContextName;

    private BufferedWriter writer;
    private Thread writerThread;
    private long droppedLines;

    public BridgeLabDevRecorder(BridgeLabConfig config, BridgeLabDetectionEngine engine, File dataDirectory) {
        this.mc = Minecraft.getMinecraft();
        this.config = config;
        this.engine = engine;
        this.devLogDirectory = new File(dataDirectory, "devlogs");
        this.queue = new ArrayBlockingQueue<String>(QUEUE_CAPACITY);
        this.lineBuffer = new StringBuilder(2048);
        this.lastStatusText = "Idle";
        this.sessionContextName = "";

        if (config.isDevRecordingEnabled()) {
            config.setDevRecordingEnabled(false);
        }
    }

    public synchronized void startSession(GroundTruthLabel label) {
        stopSession();

        GroundTruthLabel activeLabel = label == null ? config.getDevCurrentLabel() : label;
        if (label != null) {
            config.setDevCurrentLabel(label);
        }

        if (!devLogDirectory.isDirectory() && !devLogDirectory.mkdirs()) {
            lastStatusText = "Unable to create devlogs directory.";
            return;
        }

        File logFile = new File(devLogDirectory, buildFileName(config.isDevUseGzip()));
        try {
            OutputStream output = new FileOutputStream(logFile);
            if (config.isDevUseGzip()) {
                output = new GZIPOutputStream(output);
            }

            writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8), WRITER_BUFFER_SIZE);
            queue.clear();
            droppedLines = 0L;
            currentLogFile = logFile;
            recording = true;
            lastStatusText = "Recording to " + logFile.getAbsolutePath();
            config.setDevRecordingEnabled(true);

            writerThread = new Thread(new WriterLoop(), "BridgeLab-BridgeLabDevRecorder");
            writerThread.setDaemon(true);
            writerThread.start();

            enqueueSessionEvent("start", activeLabel, true);
        } catch (IOException exception) {
            closeWriterQuietly();
            currentLogFile = null;
            recording = false;
            config.setDevRecordingEnabled(false);
            lastStatusText = "Unable to open dev log file.";
            LOGGER.warn("BridgeLab dev recorder failed to start", exception);
        }
    }

    public synchronized void stopSession() {
        if (!recording && writer == null && writerThread == null) {
            return;
        }

        String stoppedPath = getCurrentLogPath();
        if (recording) {
            queue.clear();
            enqueueSessionEvent("stop", config.getDevCurrentLabel(), true);
        }
        recording = false;
        config.setDevRecordingEnabled(false);

        Thread activeWriterThread = writerThread;
        if (activeWriterThread != null && activeWriterThread != Thread.currentThread()) {
            activeWriterThread.interrupt();
        } else if (activeWriterThread == null) {
            closeWriterQuietly();
            currentLogFile = null;
        }
        lastStatusText = stoppedPath.isEmpty() ? "Idle" : "Stopped: " + stoppedPath;
    }

    public void setCurrentLabel(GroundTruthLabel label) {
        config.setDevCurrentLabel(label);
    }

    public boolean resetStoredLogs() {
        stopSession();
        boolean deletedAll = true;
        if (devLogDirectory.isDirectory()) {
            File[] files = devLogDirectory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file != null && file.isFile() && !file.delete()) {
                        deletedAll = false;
                    }
                }
            }
        }
        lastStatusText = deletedAll ? "Dev logs reset." : "Some dev logs could not be deleted.";
        return deletedAll;
    }

    public void setSessionContextName(String sessionName) {
        this.sessionContextName = sessionName == null ? "" : sessionName.trim();
    }

    public GroundTruthLabel getCurrentLabel() {
        return config.getDevCurrentLabel();
    }

    public boolean isRecording() {
        return recording;
    }

    public File getCurrentLogFile() {
        return currentLogFile;
    }

    public String getCurrentLogPath() {
        return currentLogFile == null ? "" : currentLogFile.getAbsolutePath();
    }

    public String getLastStatusText() {
        return lastStatusText;
    }

    public void recordTick(long tickCounter, boolean useItemPressedEdge) {
        if (!recording || !config.isDevVerboseTickLogging()) {
            return;
        }

        EntityPlayerSP player = mc.thePlayer;
        MovementInput movementInput = player == null ? null : player.movementInput;
        long systemTimeMs = System.currentTimeMillis();

        beginObject("tick");
        appendLongField("systemTimeMs", systemTimeMs);
        appendLongField("tickCounter", tickCounter);
        appendNullableLongField("worldTime", mc.theWorld == null ? null : Long.valueOf(mc.theWorld.getTotalWorldTime()));
        appendVec3Field("playerPos", player == null ? null : Double.valueOf(player.posX),
            player == null ? null : Double.valueOf(player.posY), player == null ? null : Double.valueOf(player.posZ));
        appendVec3Field("lastTickPos", player == null ? null : Double.valueOf(player.lastTickPosX),
            player == null ? null : Double.valueOf(player.lastTickPosY), player == null ? null : Double.valueOf(player.lastTickPosZ));
        appendVec3Field("motion", player == null ? null : Double.valueOf(player.motionX),
            player == null ? null : Double.valueOf(player.motionY), player == null ? null : Double.valueOf(player.motionZ));
        appendNullableDoubleField("yaw", player == null ? null : Double.valueOf(player.rotationYaw));
        appendNullableDoubleField("pitch", player == null ? null : Double.valueOf(player.rotationPitch));
        appendMovementInputField("movementInput", movementInput);
        appendStateFlagsField("stateFlags", player);
        appendKeyStatesField("keyStates", useItemPressedEdge);
        appendMouseSnapshotField("mouse", systemTimeMs);
        appendDetectionField("detection");
        appendRayTraceField("rayTrace", captureRayTrace(mc.objectMouseOver));
        appendStringField("groundTruthLabel", config.getDevCurrentLabel().name());
        appendStringField("sessionName", sessionContextName);
        finishLine();
    }

    public void recordMouseEvent() {
        if (!recording) {
            return;
        }

        beginObject("mouse");
        appendLongField("systemTimeMs", System.currentTimeMillis());
        appendLongField("eventNanoTime", Mouse.getEventNanoseconds());
        appendIntField("eventButton", Mouse.getEventButton());
        appendBooleanField("eventButtonState", Mouse.getEventButtonState());
        appendIntField("eventX", Mouse.getEventX());
        appendIntField("eventY", Mouse.getEventY());
        appendIntField("eventDX", Mouse.getEventDX());
        appendIntField("eventDY", Mouse.getEventDY());
        appendIntField("eventDWheel", Mouse.getEventDWheel());
        appendStringField("groundTruthLabel", config.getDevCurrentLabel().name());
        appendStringField("sessionName", sessionContextName);
        finishLine();
    }

    public void recordKeyboardEvent() {
        if (!recording) {
            return;
        }

        char eventCharacter = Keyboard.getEventCharacter();
        String eventChar = eventCharacter == Keyboard.CHAR_NONE ? null : String.valueOf(eventCharacter);

        beginObject("keyboard");
        appendLongField("systemTimeMs", System.currentTimeMillis());
        appendLongField("eventNanoTime", Keyboard.getEventNanoseconds());
        appendIntField("eventKey", Keyboard.getEventKey());
        appendBooleanField("eventKeyState", Keyboard.getEventKeyState());
        appendStringField("eventChar", eventChar);
        appendStringField("groundTruthLabel", config.getDevCurrentLabel().name());
        appendStringField("sessionName", sessionContextName);
        finishLine();
    }

    public void recordPlacement(PlacementEvent event) {
        if (!recording || event == null) {
            return;
        }

        beginObject("placement");
        appendLongField("systemTimeMs", event.timestamp);
        appendBlockPosField("placedPos", event.pos);
        appendBlockPosField("targetPos", event.targetPos);
        appendRayTraceField("lookedAt", event.lookedAt);
        appendIntField("faceHit", event.faceHit);
        appendBlockStateField(event.pos);
        appendDoubleField("dx", event.dx);
        appendDoubleField("dy", event.dy);
        appendDoubleField("dz", event.dz);
        appendDoubleField("playerOffsetX", event.playerOffsetX);
        appendDoubleField("playerOffsetY", event.playerOffsetY);
        appendDoubleField("playerOffsetZ", event.playerOffsetZ);
        appendDoubleField("horizontalDistance", event.horizontalDistance);
        appendDoubleField("verticalDelta", event.verticalDelta);
        appendDoubleField("playerHorizontalSpeed", event.playerHorizontalSpeed);
        appendDoubleField("confidence", event.confidence);
        appendLongField("intervalMs", event.interval);
        appendStringField("clickMode", event.clickMode.name());
        appendStringField("mode", event.mode.name());
        appendStringField("classificationMode", classifyPlacementMode(event.mode));
        appendStringField("classification", event.classification.name());
        appendIntField("placementsPerSecond", event.placementsPerSecond);
        appendBooleanField("crouchActive", event.crouchActive);
        appendBooleanField("jumpActive", event.jumpActive);
        appendBooleanField("useItemActive", event.useItemActive);
        appendBooleanField("forwardKeyDown", event.forwardKeyDown);
        appendBooleanField("backKeyDown", event.backKeyDown);
        appendBooleanField("leftKeyDown", event.leftKeyDown);
        appendBooleanField("rightKeyDown", event.rightKeyDown);
        appendStringField("hint", event.hint);
        appendStringField("groundTruthLabel", config.getDevCurrentLabel().name());
        appendStringField("sessionName", sessionContextName);
        finishLine();
    }

    private void enqueueSessionEvent(String action, GroundTruthLabel label, boolean force) {
        beginObject("session");
        appendLongField("systemTimeMs", System.currentTimeMillis());
        appendStringField("action", action);
        appendStringField("label", (label == null ? GroundTruthLabel.SPEED_BRIDGE : label).name());
        appendStringField("path", getCurrentLogPath());
        appendStringField("sessionName", sessionContextName);
        finishLine(force);
    }

    private void appendMovementInputField(String name, MovementInput movementInput) {
        appendFieldName(name);
        lineBuffer.append('{');
        appendObjectField("moveForward", movementInput == null ? null : Float.valueOf(movementInput.moveForward));
        appendObjectField("moveStrafe", movementInput == null ? null : Float.valueOf(movementInput.moveStrafe));
        appendObjectField("jump", movementInput == null ? null : Boolean.valueOf(movementInput.jump));
        appendObjectField("sneak", movementInput == null ? null : Boolean.valueOf(movementInput.sneak));
        lineBuffer.append('}');
    }

    private void appendStateFlagsField(String name, EntityPlayerSP player) {
        appendFieldName(name);
        lineBuffer.append('{');
        appendObjectField("isSneaking", player == null ? null : Boolean.valueOf(player.isSneaking()));
        appendObjectField("isSprinting", player == null ? null : Boolean.valueOf(player.isSprinting()));
        appendObjectField("onGround", player == null ? null : Boolean.valueOf(player.onGround));
        appendObjectField("isCollidedHorizontally", player == null ? null : Boolean.valueOf(player.isCollidedHorizontally));
        lineBuffer.append('}');
    }

    private void appendKeyStatesField(String name, boolean useItemPressedEdge) {
        appendFieldName(name);
        lineBuffer.append('{');
        appendObjectField("useItemDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindUseItem)));
        appendObjectField("useItemPressedEdge", Boolean.valueOf(useItemPressedEdge));
        appendObjectField("attackDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindAttack)));
        appendObjectField("jumpDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindJump)));
        appendObjectField("sneakDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindSneak)));
        appendObjectField("forwardDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindForward)));
        appendObjectField("backDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindBack)));
        appendObjectField("leftDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindLeft)));
        appendObjectField("rightDown", Boolean.valueOf(isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindRight)));
        lineBuffer.append('}');
    }

    private void appendMouseSnapshotField(String name, long systemTimeMs) {
        appendFieldName(name);
        lineBuffer.append('{');
        appendObjectField("systemTimeMs", Long.valueOf(systemTimeMs));
        appendObjectField("x", Integer.valueOf(Mouse.getX()));
        appendObjectField("y", Integer.valueOf(Mouse.getY()));
        appendObjectField("dx", Integer.valueOf(Mouse.getDX()));
        appendObjectField("dy", Integer.valueOf(Mouse.getDY()));
        appendObjectField("dWheel", Integer.valueOf(Mouse.getDWheel()));
        lineBuffer.append('}');
    }

    private void appendDetectionField(String name) {
        ClickMode clickMode = engine.getLastClickMode();

        appendFieldName(name);
        lineBuffer.append('{');
        appendObjectField("state", engine.getState().name());
        appendObjectField("mode", engine.getLastPlacementMode().name());
        appendObjectField("classificationMode", classifyPlacementMode(engine.getLastPlacementMode()));
        appendObjectField("classification", engine.getLastPlacementClassification().name());
        appendObjectField("clickMode", clickMode == null ? null : clickMode.name());
        appendObjectField("placementsPerSecond", Integer.valueOf(engine.getPlacementsPerSecond()));
        lineBuffer.append('}');
    }

    private void appendRayTraceField(String name, BridgeLabDetectionEngine.RayTraceSnapshot snapshot) {
        appendFieldName(name);
        if (snapshot == null) {
            lineBuffer.append("null");
            return;
        }

        lineBuffer.append('{');
        appendObjectField("typeOfHit", snapshot.typeOfHit);
        appendObjectField("blockX", snapshot.blockPos == null ? null : Integer.valueOf(snapshot.blockPos.getX()));
        appendObjectField("blockY", snapshot.blockPos == null ? null : Integer.valueOf(snapshot.blockPos.getY()));
        appendObjectField("blockZ", snapshot.blockPos == null ? null : Integer.valueOf(snapshot.blockPos.getZ()));
        appendObjectField("sideHit", Integer.valueOf(snapshot.sideHit));
        appendHitVecField("hitVec", snapshot);
        appendObjectField("subHit", snapshot.subHit);
        lineBuffer.append('}');
    }

    private void appendBlockStateField(BlockPos pos) {
        if (mc.theWorld == null || pos == null) {
            appendStringField("blockName", null);
            appendNullableIntField("blockId", null);
            appendNullableIntField("blockMeta", null);
            return;
        }

        IBlockState blockState = mc.theWorld.getBlockState(pos);
        Block block = blockState.getBlock();
        Object name = Block.blockRegistry.getNameForObject(block);
        appendStringField("blockName", name == null ? null : name.toString());
        appendIntField("blockId", Block.getIdFromBlock(block));
        appendIntField("blockMeta", block.getMetaFromState(blockState));
    }

    private BridgeLabDetectionEngine.RayTraceSnapshot captureRayTrace(MovingObjectPosition ray) {
        if (ray == null) {
            return null;
        }

        BlockPos blockPos = ray.getBlockPos() == null ? null : new BlockPos(ray.getBlockPos());
        int sideHit = ray.sideHit == null ? -1 : ray.sideHit.getIndex();
        double hitX = ray.hitVec == null ? 0.0D : ray.hitVec.xCoord;
        double hitY = ray.hitVec == null ? 0.0D : ray.hitVec.yCoord;
        double hitZ = ray.hitVec == null ? 0.0D : ray.hitVec.zCoord;
        Integer subHit = ray.typeOfHit == null ? null : Integer.valueOf(ray.subHit);
        return new BridgeLabDetectionEngine.RayTraceSnapshot(ray.typeOfHit.name(), blockPos, sideHit, hitX, hitY, hitZ, subHit);
    }

    private boolean isKeyDown(net.minecraft.client.settings.KeyBinding keyBinding) {
        return keyBinding != null && keyBinding.isKeyDown();
    }

    private String classifyPlacementMode(PlacementMode mode) {
        if (mode == PlacementMode.ONE_STACK) {
            return "ONE_STACK";
        }
        if (mode == PlacementMode.SPEED_BRIDGE) {
            return "SPEED_BRIDGE";
        }
        return "IDLE";
    }

    private void beginObject(String type) {
        lineBuffer.setLength(0);
        lineBuffer.append('{');
        appendStringField("type", type);
    }

    private void finishLine() {
        finishLine(false);
    }

    private void finishLine(boolean force) {
        lineBuffer.append('}');
        enqueueRaw(lineBuffer.toString(), force);
    }

    private void enqueueRaw(String line, boolean force) {
        if (line == null || (!recording && !force)) {
            return;
        }

        if (queue.offer(line)) {
            return;
        }

        if (force) {
            queue.poll();
            queue.offer(line);
            return;
        }

        droppedLines++;
        if (droppedLines == 1L || droppedLines % 256L == 0L) {
            LOGGER.warn("BridgeLab dev recorder queue full, dropping events ({} dropped)", Long.valueOf(droppedLines));
        }
    }

    private synchronized void handleWriterFailure(Throwable throwable) {
        File failedFile = currentLogFile;
        recording = false;
        config.setDevRecordingEnabled(false);
        lastStatusText = failedFile == null ? "Dev recorder write failed." : "Dev recorder write failed: " + failedFile.getAbsolutePath();
            LOGGER.warn("BridgeLab dev recorder writer failed", throwable);
        closeWriterQuietly();
        currentLogFile = null;
    }

    private synchronized void closeWriterQuietly() {
        if (writer == null) {
            return;
        }

        try {
            writer.flush();
        } catch (IOException ignored) {
        }

        try {
            writer.close();
        } catch (IOException ignored) {
        } finally {
            writer = null;
        }
    }

    private String buildFileName(boolean gzip) {
        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        return "dev-" + timestamp + (gzip ? ".jsonl.gz" : ".jsonl");
    }

    private void appendFieldName(String name) {
        if (lineBuffer.length() > 1) {
            lineBuffer.append(',');
        }
        appendJsonString(lineBuffer, name);
        lineBuffer.append(':');
    }

    private void appendStringField(String name, String value) {
        appendFieldName(name);
        appendStringValue(lineBuffer, value);
    }

    private void appendIntField(String name, int value) {
        appendFieldName(name);
        lineBuffer.append(value);
    }

    private void appendLongField(String name, long value) {
        appendFieldName(name);
        lineBuffer.append(value);
    }

    private void appendDoubleField(String name, double value) {
        appendFieldName(name);
        appendDoubleValue(lineBuffer, value);
    }

    private void appendBooleanField(String name, boolean value) {
        appendFieldName(name);
        lineBuffer.append(value);
    }

    private void appendNullableIntField(String name, Integer value) {
        appendFieldName(name);
        appendObjectValue(lineBuffer, value);
    }

    private void appendNullableLongField(String name, Long value) {
        appendFieldName(name);
        appendObjectValue(lineBuffer, value);
    }

    private void appendNullableDoubleField(String name, Double value) {
        appendFieldName(name);
        appendObjectValue(lineBuffer, value);
    }

    private void appendBlockPosField(String name, BlockPos pos) {
        appendFieldName(name);
        if (pos == null) {
            lineBuffer.append("null");
            return;
        }

        lineBuffer.append('{');
        appendObjectField("x", Integer.valueOf(pos.getX()));
        appendObjectField("y", Integer.valueOf(pos.getY()));
        appendObjectField("z", Integer.valueOf(pos.getZ()));
        lineBuffer.append('}');
    }

    private void appendVec3Field(String name, Double x, Double y, Double z) {
        appendFieldName(name);
        if (x == null || y == null || z == null) {
            lineBuffer.append("null");
            return;
        }

        lineBuffer.append('{');
        appendObjectField("x", x);
        appendObjectField("y", y);
        appendObjectField("z", z);
        lineBuffer.append('}');
    }

    private void appendHitVecField(String name, BridgeLabDetectionEngine.RayTraceSnapshot snapshot) {
        if (lineBuffer.charAt(lineBuffer.length() - 1) != '{') {
            lineBuffer.append(',');
        }
        appendJsonString(lineBuffer, name);
        lineBuffer.append(':');

        if (snapshot == null) {
            lineBuffer.append("null");
            return;
        }

        lineBuffer.append('{');
        appendObjectField("x", Double.valueOf(snapshot.hitX));
        appendObjectField("y", Double.valueOf(snapshot.hitY));
        appendObjectField("z", Double.valueOf(snapshot.hitZ));
        lineBuffer.append('}');
    }

    private void appendObjectField(String name, Object value) {
        if (lineBuffer.charAt(lineBuffer.length() - 1) != '{') {
            lineBuffer.append(',');
        }
        appendJsonString(lineBuffer, name);
        lineBuffer.append(':');
        appendObjectValue(lineBuffer, value);
    }

    private void appendObjectValue(StringBuilder builder, Object value) {
        if (value == null) {
            builder.append("null");
            return;
        }
        if (value instanceof String) {
            appendJsonString(builder, (String) value);
            return;
        }
        if (value instanceof Number) {
            if (value instanceof Double || value instanceof Float) {
                appendDoubleValue(builder, ((Number) value).doubleValue());
            } else {
                builder.append(value.toString());
            }
            return;
        }
        if (value instanceof Boolean) {
            builder.append(value.toString());
            return;
        }
        appendJsonString(builder, value.toString());
    }

    private void appendStringValue(StringBuilder builder, String value) {
        if (value == null) {
            builder.append("null");
        } else {
            appendJsonString(builder, value);
        }
    }

    private void appendJsonString(StringBuilder builder, String value) {
        builder.append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '\\':
                    builder.append("\\\\");
                    break;
                case '"':
                    builder.append("\\\"");
                    break;
                case '\n':
                    builder.append("\\n");
                    break;
                case '\r':
                    builder.append("\\r");
                    break;
                case '\t':
                    builder.append("\\t");
                    break;
                default:
                    if (character < 32) {
                        builder.append(String.format(Locale.US, "\\u%04x", Integer.valueOf(character)));
                    } else {
                        builder.append(character);
                    }
                    break;
            }
        }
        builder.append('"');
    }

    private void appendDoubleValue(StringBuilder builder, double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            builder.append("null");
        } else {
            builder.append(Double.toString(value));
        }
    }

    private final class WriterLoop implements Runnable {

        @Override
        public void run() {
            int pendingLines = 0;
            long lastFlushMs = System.currentTimeMillis();

            try {
                while (recording || !queue.isEmpty()) {
                    String line = pollLine();
                    BufferedWriter activeWriter = writer;
                    if (activeWriter == null) {
                        break;
                    }

                    long now = System.currentTimeMillis();
                    if (line != null) {
                        activeWriter.write(line);
                        activeWriter.newLine();
                        pendingLines++;
                    }

                    if (pendingLines > 0
                        && (pendingLines >= FLUSH_LINE_THRESHOLD
                        || now - lastFlushMs >= FLUSH_INTERVAL_MS
                        || (!recording && queue.isEmpty()))) {
                        activeWriter.flush();
                        pendingLines = 0;
                        lastFlushMs = now;
                    }
                }

                BufferedWriter activeWriter = writer;
                if (activeWriter != null) {
                    activeWriter.flush();
                }
            } catch (Throwable throwable) {
                handleWriterFailure(throwable);
            } finally {
                synchronized (BridgeLabDevRecorder.this) {
                    closeWriterQuietly();
                    currentLogFile = null;
                    writerThread = null;
                }
            }
        }

        private String pollLine() {
            try {
                return queue.poll(50L, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
                return null;
            }
        }
    }
}
