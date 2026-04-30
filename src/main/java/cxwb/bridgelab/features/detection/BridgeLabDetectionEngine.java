package cxwb.bridgelab.features.detection;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.planning.BridgeLabPlanner;
import cxwb.bridgelab.features.planning.BridgeLabPlanner.CoachPlan;
import cxwb.bridgelab.features.detection.PatternWindow.Snapshot;
import cxwb.bridgelab.features.detection.PlacementFeatureExtractor.PlacementFeatures;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Confirmed-placement detector with visible states IDLE, SPEED_BRIDGE, STACK_UP, and ONE_STACK.
 */
public class BridgeLabDetectionEngine {

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");

    private static final int MAX_HISTORY_SIZE = 100;
    private static final int MAX_TRACE_SIZE = 80;
    private static final int PATTERN_WINDOW_SIZE = 10;
    private static final int MIN_PATTERN_SAMPLES = 4;
    private static final long INPUT_WINDOW_MS = 1000L;
    private static final long PLACEMENT_INACTIVITY_RESET_MS = 900L;
    private static final long TRACE_FADE_MS = 5000L;
    private static final double MODE_ENTRY_SCORE = 0.58D;
    private static final double IDLE_ENTRY_SCORE = 0.52D;
    private static final double IDLE_EARLY_ENTRY_SCORE = 0.44D;
    private static final double MODE_STAY_SCORE = 0.44D;
    private static final double IDLE_RELEASE_SCORE = 0.36D;
    private static final double MODE_SEPARATION_MARGIN = 0.06D;
    private static final double IDLE_ENTRY_MARGIN = 0.03D;
    private static final double ONE_STACK_SWITCH_MARGIN = 0.20D;
    private static final double SPEED_BRIDGE_SWITCH_MARGIN = 0.15D;
    private static final double CONFIDENCE_LERP = 0.20D;
    private static final int EARLY_ENTRY_MIN_SAMPLES = 3;
    private static final int EARLY_ENTRY_MAX_SAMPLES = 5;
    private static final long FORWARD_RUN_BLOCK_MS = 280L;
    private static final double SPEED_BRIDGE_ENTER_SCORE = 0.60D;
    private static final double SPEED_BRIDGE_STAY_SCORE = 0.50D;
    private static final double ONE_STACK_ENTER_SCORE = 0.60D;
    private static final double ONE_STACK_STAY_SCORE = 0.46D;
    private static final double MODE_MARGIN = 0.05D;
    private static final double FAST_ENTER_CONFIDENCE_THRESHOLD = 0.84D;
    private static final double EXIT_CONFIDENCE_THRESHOLD = 0.40D;
    private static final double SCORE_SMOOTHING = 0.42D;
    private static final double NON_IDLE_SWITCH_MARGIN = 0.10D;
    private static final int FAST_ENTER_CONFIRMATIONS = 1;
    private static final int ENTER_CONFIRMATIONS = 2;
    private static final int EXIT_CONFIRMATIONS = 2;
    private static final int STICKY_EXIT_CONFIRMATIONS = 3;
    private static final long GUIDED_RECENT_PLACEMENT_WINDOW_MS = 1200L;
    private static final double GUIDED_START_HORIZONTAL_RADIUS_SQ = 2.25D;
    private static final double GUIDED_START_VERTICAL_TOLERANCE = 1.35D;
    private static final double GUIDED_PLATFORM_RENDER_DISTANCE_SQ = 196.0D;
    private static final long GUIDED_PROGRESS_STALE_MS = 900L;
    private static final double GUIDED_SEQUENCE_CONTEXT_DISTANCE_SQ = 20.25D;
    private static final int GUIDED_STRAIGHT_NORMAL_PREVIEW_BLOCKS = 3;
    private static final int GUIDED_DIAGONAL_NORMAL_PREVIEW_BLOCKS = 2;
    // Source of truth: development/blockbench/final/examples/other-formats/final-bridging-seven.bbmodel
    private static final int[] GUIDED_FINAL_STRAIGHT_JUMP_PREVIEW_LENGTHS = {4, 9, 12, 15};
    private static final int[] GUIDED_FINAL_DIAGONAL_JUMP_PREVIEW_LENGTHS = {9, 10, 14, 18};
    private static final int GUIDED_PRACTICE_RESET_HORIZONTAL_RADIUS = 8;
    private static final int GUIDED_PRACTICE_RESET_VERTICAL_RADIUS = 4;
    private static final long GUIDED_AUTO_RETURN_COOLDOWN_MS = 1800L;
    private static final double GUIDED_AUTO_RETURN_Y_DROP = 1.0D;
    private static final double GUIDED_AUTO_RETURN_EARLY_Y_DROP = 1.0D;
    private static final float GUIDED_AUTO_RETURN_FALL_DISTANCE = 1.0F;
    private static final long GUIDED_LIVE_START_WINDOW_MS = 700L;

    private final Minecraft mc;
    private final BridgeLabConfig config;
    private final PlacementFeatureExtractor featureExtractor;
    private final PatternWindow patternWindow;
    private final BridgeLabPlanner coachPlanner;
    private final SpeedBridgePatternMatcher speedBridgeMatcher;
    private final Deque<Long> placementTimestamps;
    private final Deque<Long> intervalHistory;
    private final Deque<PlacementTrace> placementTraces;

    private long lastPlacementTime;
    private long lastInterval;
    private int placementsPerSecond;
    private boolean placementDetected;
    private BridgingState currentState;
    private BridgingState previousState;
    private long stateChangeTime;
    private PlacementMode pendingMode;
    private int pendingModeCount;
    private float lastPlacementYaw;
    private BlockPos lastPlacedPos;

    private BlockPos candidatePos;
    private boolean candidateWasAir;
    private boolean candidateValid;
    private RayTraceSnapshot candidateRayTrace;

    private PlacementEvent lastPlacementEvent;
    private PlacementFeatures lastFeatures;
    private Snapshot lastPatternSnapshot;
    private DebugSnapshot lastDebugSnapshot;
    private PlacementMode lastPlacementMode;
    private PlacementClassification lastPlacementClassification;
    private String lastHint;
    private CoachPlan lastCoachPlan;
    private CoachPlan lastClassifierCoachPlan;
    private SpeedBridgePatternMatcher.SpeedBridgeMatch lastSpeedBridgeMatch;
    private double smoothedSpeedBridgeScore;
    private double smoothedOneStackScore;
    private double smoothedConfidence;
    private long forwardRunBlockUntilMs;
    private BridgeLabConfig.CoachingMode lastCoachingMode;
    private boolean attackPressedEdgeThisTick;
    private boolean previousAttackKeyDown;
    private SpeedBridgePatterns.Direction guidedLockedDirection;
    private long guidedDirectionLockTime;
    private BlockPos guidedLiveStartAnchor;
    private long guidedLiveStartTime;
    private BlockPos guidedSequenceAnchor;
    private BlockPos guidedSequenceNextAnchor;
    private BlockPos guidedCursorBase;
    private int guidedJumpFlatPlacementsInCycle;
    private int guidedJumpTransitionStage;
    private boolean guidedDiagonalNextAxisIsX;
    private final List<BlockPos> guidedRemainingTargets;
    private final Set<BlockPos> guidedPracticePlacedBlocks;
    private long guidedLastProcessedPlacementTime;
    private long guidedLastProgressTime;
    private String guidedRuntimeKey;
    private boolean guidedAutoReturnPending;
    private long guidedLastAutoReturnTime;

    public enum BridgingState {
        IDLE,
        SPEED_BRIDGE,
        STACK_UP,
        ONE_STACK
    }

    public enum PlacementMode {
        IDLE,
        SPEED_BRIDGE,
        STACK_UP,
        ONE_STACK
    }

    public enum ClickMode {
        PLACEMENT
    }

    public enum PlacementClassification {
        IDLE,
        SPEED_BRIDGE,
        STACK_UP,
        ONE_STACK
    }

    public static class RayTraceSnapshot {
        public final String typeOfHit;
        public final BlockPos blockPos;
        public final int sideHit;
        public final double hitX;
        public final double hitY;
        public final double hitZ;
        public final Integer subHit;

        public RayTraceSnapshot(String typeOfHit, BlockPos blockPos, int sideHit, double hitX, double hitY, double hitZ,
                                Integer subHit) {
            this.typeOfHit = typeOfHit;
            this.blockPos = blockPos;
            this.sideHit = sideHit;
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
            this.subHit = subHit;
        }
    }

    public static class PlacementEvent {
        public final long timestamp;
        public final long interval;
        public final BlockPos pos;
        public final BlockPos targetPos;
        public final RayTraceSnapshot lookedAt;
        public final int faceHit;
        public final ClickMode clickMode;
        public final double dx;
        public final double dy;
        public final double dz;
        public final double playerOffsetX;
        public final double playerOffsetY;
        public final double playerOffsetZ;
        public final double horizontalDistance;
        public final double verticalDelta;
        public final double playerHorizontalSpeed;
        public final double confidence;
        public final PlacementMode mode;
        public final PlacementClassification classification;
        public final int placementsPerSecond;
        public final boolean crouchActive;
        public final boolean jumpActive;
        public final boolean useItemActive;
        public final boolean forwardKeyDown;
        public final boolean backKeyDown;
        public final boolean leftKeyDown;
        public final boolean rightKeyDown;
        public final String hint;

        public PlacementEvent(long timestamp, long interval, BlockPos pos, BlockPos targetPos, RayTraceSnapshot lookedAt,
                              int faceHit, ClickMode clickMode, double dx, double dy, double dz,
                              double playerOffsetX, double playerOffsetY, double playerOffsetZ,
                              double horizontalDistance, double verticalDelta, double playerHorizontalSpeed,
                              double confidence, PlacementMode mode, PlacementClassification classification,
                              int placementsPerSecond, boolean crouchActive, boolean jumpActive,
                              boolean useItemActive, boolean forwardKeyDown, boolean backKeyDown,
                              boolean leftKeyDown, boolean rightKeyDown, String hint) {
            this.timestamp = timestamp;
            this.interval = interval;
            this.pos = pos;
            this.targetPos = targetPos;
            this.lookedAt = lookedAt;
            this.faceHit = faceHit;
            this.clickMode = clickMode;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.playerOffsetX = playerOffsetX;
            this.playerOffsetY = playerOffsetY;
            this.playerOffsetZ = playerOffsetZ;
            this.horizontalDistance = horizontalDistance;
            this.verticalDelta = verticalDelta;
            this.playerHorizontalSpeed = playerHorizontalSpeed;
            this.confidence = confidence;
            this.mode = mode;
            this.classification = classification;
            this.placementsPerSecond = placementsPerSecond;
            this.crouchActive = crouchActive;
            this.jumpActive = jumpActive;
            this.useItemActive = useItemActive;
            this.forwardKeyDown = forwardKeyDown;
            this.backKeyDown = backKeyDown;
            this.leftKeyDown = leftKeyDown;
            this.rightKeyDown = rightKeyDown;
            this.hint = hint;
        }
    }

    public static final class DebugSnapshot {
        public final PlacementMode state;
        public final double confidence;
        public final double horizontalTrend;
        public final double verticalTrend;
        public final double crouchRatio;
        public final double crouchRhythmConsistency;
        public final double useRhythmConsistency;
        public final double jumpRatio;
        public final double outwardRatio;
        public final double staircaseRatio;
        public final double sameColumnRatio;
        public final long intervalMs;
        public final boolean crouchActive;
        public final boolean jumpActive;
        public final boolean useItemActive;
        public final boolean forwardActive;
        public final boolean backActive;
        public final boolean leftActive;
        public final boolean rightActive;
        public final String reason;

        public DebugSnapshot() {
            this(PlacementMode.IDLE, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0L,
                false, false, false, false, false, false, false,
                "Waiting for confirmed placements.");
        }

        public DebugSnapshot(PlacementMode state, double confidence, double horizontalTrend, double verticalTrend,
                             double crouchRatio, double crouchRhythmConsistency, double useRhythmConsistency,
                             double jumpRatio, double outwardRatio, double staircaseRatio,
                             double sameColumnRatio, long intervalMs, boolean crouchActive, boolean jumpActive,
                             boolean useItemActive, boolean forwardActive, boolean backActive,
                             boolean leftActive, boolean rightActive, String reason) {
            this.state = state;
            this.confidence = confidence;
            this.horizontalTrend = horizontalTrend;
            this.verticalTrend = verticalTrend;
            this.crouchRatio = crouchRatio;
            this.crouchRhythmConsistency = crouchRhythmConsistency;
            this.useRhythmConsistency = useRhythmConsistency;
            this.jumpRatio = jumpRatio;
            this.outwardRatio = outwardRatio;
            this.staircaseRatio = staircaseRatio;
            this.sameColumnRatio = sameColumnRatio;
            this.intervalMs = intervalMs;
            this.crouchActive = crouchActive;
            this.jumpActive = jumpActive;
            this.useItemActive = useItemActive;
            this.forwardActive = forwardActive;
            this.backActive = backActive;
            this.leftActive = leftActive;
            this.rightActive = rightActive;
            this.reason = reason;
        }
    }

    private static final class PlacementTrace {
        private final BlockPos pos;
        private final long timestamp;
        private final PlacementClassification classification;

        private PlacementTrace(BlockPos pos, long timestamp, PlacementClassification classification) {
            this.pos = pos;
            this.timestamp = timestamp;
            this.classification = classification;
        }
    }

    private static final class PlacementAnalysis {
        private final PlacementMode mode;
        private final PlacementClassification classification;
        private final String reason;
        private final double confidence;
        private final double speedBridgeScore;
        private final double oneStackScore;

        private PlacementAnalysis(PlacementMode mode, PlacementClassification classification, String reason,
                                  double confidence, double speedBridgeScore, double oneStackScore) {
            this.mode = mode;
            this.classification = classification;
            this.reason = reason;
            this.confidence = confidence;
            this.speedBridgeScore = speedBridgeScore;
            this.oneStackScore = oneStackScore;
        }
    }

    private static final class ModeScores {
        private final double speedBridgeScore;
        private final double oneStackScore;

        private ModeScores(double speedBridgeScore, double oneStackScore) {
            this.speedBridgeScore = speedBridgeScore;
            this.oneStackScore = oneStackScore;
        }
    }

    private static final class GuidedCursorState {
        private BlockPos base;
        private int jumpFlatPlacementsInCycle;
        private int jumpTransitionStage;
        private boolean diagonalNextAxisIsX;

        private GuidedCursorState(BlockPos base, int jumpFlatPlacementsInCycle,
                                  int jumpTransitionStage, boolean diagonalNextAxisIsX) {
            this.base = base == null ? null : new BlockPos(base);
            this.jumpFlatPlacementsInCycle = jumpFlatPlacementsInCycle;
            this.jumpTransitionStage = jumpTransitionStage;
            this.diagonalNextAxisIsX = diagonalNextAxisIsX;
        }

        private GuidedCursorState copy() {
            return new GuidedCursorState(base, jumpFlatPlacementsInCycle, jumpTransitionStage, diagonalNextAxisIsX);
        }
    }

    public BridgeLabDetectionEngine(BridgeLabConfig config) {
        this.mc = Minecraft.getMinecraft();
        this.config = config;
        this.featureExtractor = new PlacementFeatureExtractor();
        this.patternWindow = new PatternWindow(PATTERN_WINDOW_SIZE);
        this.coachPlanner = new BridgeLabPlanner();
        this.speedBridgeMatcher = new SpeedBridgePatternMatcher();
        this.placementTimestamps = new ArrayDeque<Long>();
        this.intervalHistory = new ArrayDeque<Long>();
        this.placementTraces = new ArrayDeque<PlacementTrace>();
        this.guidedRemainingTargets = new ArrayList<BlockPos>();
        this.guidedPracticePlacedBlocks = new LinkedHashSet<BlockPos>();
        this.currentState = BridgingState.IDLE;
        this.previousState = BridgingState.IDLE;
        this.pendingMode = PlacementMode.IDLE;
        this.pendingModeCount = 0;
        this.stateChangeTime = System.currentTimeMillis();
        this.lastPatternSnapshot = new Snapshot();
        this.lastDebugSnapshot = new DebugSnapshot();
        this.lastPlacementMode = PlacementMode.IDLE;
        this.lastPlacementClassification = PlacementClassification.IDLE;
        this.lastHint = "Waiting for confirmed placements.";
        this.lastClassifierCoachPlan = CoachPlan.none("Place a few blocks to start the coach.");
        this.lastCoachPlan = CoachPlan.none("Place a few blocks to start the coach.");
        this.smoothedSpeedBridgeScore = 0.0D;
        this.smoothedOneStackScore = 0.0D;
        this.smoothedConfidence = 0.0D;
        this.lastCoachingMode = config == null ? BridgeLabConfig.CoachingMode.OFF : config.getCoachingMode();
        this.guidedRuntimeKey = "";
    }

    public void onClientTickStart() {
        placementDetected = false;
        candidateValid = false;
        candidatePos = null;
        candidateWasAir = false;
        candidateRayTrace = captureRayTrace(mc.objectMouseOver);

        if (!hasPlayerAndWorld() || !isHoldingPlaceableBlock()) {
            return;
        }

        MovingObjectPosition ray = mc.objectMouseOver;
        if (ray == null || ray.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || ray.getBlockPos() == null || ray.sideHit == null) {
            return;
        }

        candidatePos = ray.getBlockPos().offset(ray.sideHit);
        candidateWasAir = mc.theWorld.isAirBlock(candidatePos);
        candidateValid = candidateWasAir;
    }

    public boolean onClientTickEnd() {
        long now = System.currentTimeMillis();
        boolean attackKeyDown = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindAttack);
        attackPressedEdgeThisTick = attackKeyDown && !previousAttackKeyDown;
        previousAttackKeyDown = attackKeyDown;
        if (hasPlayerAndWorld() && candidateValid && candidateWasAir && candidatePos != null
            && !mc.theWorld.isAirBlock(candidatePos)) {
            recordPlacement(now, candidatePos);
            placementDetected = true;
        }

        pruneQueues(now);
        resetPatternAfterInactivity(now);
        updateCoachPlanForMode(now);
        updateGuidedAutoReturnState(now);
        refreshDebugSnapshot(now);
        return placementDetected;
    }

    public boolean onClientTick() {
        return onClientTickEnd();
    }

    public void renderWorldOutlines(float partialTicks) {
        boolean renderCoach = shouldRenderCoachPlan();
        boolean renderGuidedStart = shouldRenderGuidedStartPlatform();
        boolean renderDeveloperTraces = config.isDeveloperModeEnabled() && !placementTraces.isEmpty();
        if (!hasPlayerAndWorld() || (!renderCoach && !renderDeveloperTraces && !renderGuidedStart)) {
            return;
        }

        long now = System.currentTimeMillis();
        double viewerX = mc.getRenderManager().viewerPosX;
        double viewerY = mc.getRenderManager().viewerPosY;
        double viewerZ = mc.getRenderManager().viewerPosZ;

        GlStateManager.pushMatrix();
        GlStateManager.translate(-viewerX, -viewerY, -viewerZ);
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        if (renderGuidedStart) {
            renderGuidedStartPlatform();
        }

        if (renderCoach) {
            renderCoachPlan(now);
        }

        if (renderDeveloperTraces) {
            for (PlacementTrace trace : placementTraces) {
                long age = now - trace.timestamp;
                if (age > TRACE_FADE_MS) {
                    continue;
                }

                AxisAlignedBB boundingBox = getBoundingBox(trace.pos);
                if (boundingBox == null) {
                    continue;
                }

                int alpha = (int) Math.max(30.0D, 255.0D * (1.0D - age / (double) TRACE_FADE_MS));
                int color = getTraceColor(trace.classification);
                RenderGlobal.drawOutlinedBoundingBox(
                    boundingBox.expand(0.002D, 0.002D, 0.002D),
                    color >> 16 & 255,
                    color >> 8 & 255,
                    color & 255,
                    alpha
                );
            }
        }

        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private void recordPlacement(long timestamp, BlockPos pos) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return;
        }

        long interval = lastPlacementTime > 0L ? timestamp - lastPlacementTime : 0L;
        boolean crouchActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindSneak);
        boolean jumpActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindJump);
        boolean useItemActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindUseItem);
        boolean forwardKeyDown = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindForward);
        boolean backKeyDown = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindBack);
        boolean leftKeyDown = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindLeft);
        boolean rightKeyDown = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindRight);
        PlacementFeatures features = featureExtractor.extract(
            timestamp,
            player,
            pos,
            lastPlacedPos,
            candidateRayTrace,
            interval,
            lastPlacementYaw,
            intervalHistory,
            lastFeatures,
            useItemActive,
            false,
            crouchActive,
            jumpActive,
            useItemActive,
            forwardKeyDown,
            backKeyDown,
            leftKeyDown,
            rightKeyDown
        );

        patternWindow.add(features);
        Snapshot snapshot = patternWindow.snapshot();
        lastSpeedBridgeMatch = config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED
            ? null : speedBridgeMatcher.recordPlacement(features);
        PlacementAnalysis analysis = analyzePlacement(snapshot, features, lastSpeedBridgeMatch);

        // Extract faceHit for ghost planner (before calling buildPlan)
        int faceHit = candidateRayTrace == null ? -1 : candidateRayTrace.sideHit;

        lastPlacementTime = timestamp;
        lastInterval = interval;
        lastPlacementYaw = player.rotationYaw;
        lastPlacedPos = new BlockPos(pos);
        lastFeatures = features;
        lastPatternSnapshot = snapshot;
        lastPlacementMode = analysis.mode;
        lastPlacementClassification = analysis.classification;
        lastHint = analysis.reason;
        lastClassifierCoachPlan = coachPlanner.buildPlan(currentState, features, snapshot, lastPlacedPos, player, faceHit,
            lastSpeedBridgeMatch);
        lastCoachPlan = lastClassifierCoachPlan;
        lastDebugSnapshot = new DebugSnapshot(
            analysis.mode,
            analysis.confidence,
            snapshot.horizontalTrend,
            snapshot.verticalTrend,
            snapshot.crouchRatio,
            snapshot.crouchRhythmConsistency,
            snapshot.useRhythmConsistency,
            snapshot.jumpRatio,
            snapshot.outwardExtensionRatio,
            snapshot.staircaseRatio,
            snapshot.sameColumnRatio,
            interval,
            features.crouchActive,
            features.jumpKeyDown,
            features.useItemActive,
            features.forwardKeyDown,
            features.backKeyDown,
            features.leftKeyDown,
            features.rightKeyDown,
            analysis.reason
        );

        placementTimestamps.addLast(Long.valueOf(timestamp));
        pruneQueue(placementTimestamps, timestamp, INPUT_WINDOW_MS);
        placementsPerSecond = placementTimestamps.size();

        if (interval > 0L) {
            intervalHistory.addLast(Long.valueOf(interval));
            while (intervalHistory.size() > MAX_HISTORY_SIZE) {
                intervalHistory.removeFirst();
            }
        }

        recordGuidedPracticePlacement(pos);

        placementTraces.addLast(new PlacementTrace(pos, timestamp, analysis.classification));
        while (placementTraces.size() > MAX_TRACE_SIZE) {
            placementTraces.removeFirst();
        }

        double playerOffsetX = pos.getX() + 0.5D - player.posX;
        double playerOffsetY = pos.getY() - (player.posY - 0.1D);
        double playerOffsetZ = pos.getZ() + 0.5D - player.posZ;
        // faceHit already extracted above (line 483)
        BlockPos targetPos = candidateRayTrace == null || candidateRayTrace.blockPos == null
            ? null : new BlockPos(candidateRayTrace.blockPos);

        lastPlacementEvent = new PlacementEvent(
            timestamp,
            interval,
            pos,
            targetPos,
            candidateRayTrace,
            faceHit,
            ClickMode.PLACEMENT,
            features.dx,
            features.dy,
            features.dz,
            playerOffsetX,
            playerOffsetY,
            playerOffsetZ,
            features.horizontalDistance,
            features.verticalDelta,
            features.playerHorizontalSpeed,
            analysis.confidence,
            analysis.mode,
            analysis.classification,
            placementsPerSecond,
            features.crouchActive,
            features.jumpKeyDown,
            features.useItemActive,
            features.forwardKeyDown,
            features.backKeyDown,
            features.leftKeyDown,
            features.rightKeyDown,
            analysis.reason
        );

        if (config.isDebugLoggingEnabled()) {
            LOGGER.info(
                "BridgeLab placement detected: mode={}, pps={}, movesPerJump={}, verticalGainRatio={}, placementStdDev={}, jumpStdDev={}, speedPattern={}, reason={}",
                analysis.mode,
                Integer.valueOf(placementsPerSecond),
                Double.valueOf(snapshot.movesPerJump),
                Double.valueOf(snapshot.verticalGainRatio),
                Double.valueOf(snapshot.placementIntervalStdDev),
                Double.valueOf(snapshot.jumpIntervalStdDev),
                lastSpeedBridgeMatch == null ? "none" : lastSpeedBridgeMatch.describe(),
                analysis.reason
            );
        }
    }

    private PlacementAnalysis analyzePlacement(Snapshot snapshot, PlacementFeatures features,
                                               SpeedBridgePatternMatcher.SpeedBridgeMatch speedBridgeMatch) {
        PlacementMode currentModeBeforeAnalysis = toMode(currentState);
        long timestamp = features == null ? System.currentTimeMillis() : features.timestamp;
        ModeScores rawScores = computeRhythmModeScores(snapshot);
        smoothedSpeedBridgeScore = lerp(smoothedSpeedBridgeScore, rawScores.speedBridgeScore, CONFIDENCE_LERP);
        smoothedOneStackScore = lerp(smoothedOneStackScore, rawScores.oneStackScore, CONFIDENCE_LERP);

        // REMOVED: Hard early commits that bypass normal rhythm scoring
        // Let the normal rhythm-based detection logic handle all cases consistently

        ModeScores stableScores = new ModeScores(smoothedSpeedBridgeScore, smoothedOneStackScore);
        ModeScores idleEntryScores = computeRhythmIdleEntryScores(snapshot, rawScores, stableScores);
        updateRhythmForwardRunLatch(snapshot, features, timestamp);
        boolean forwardRunPlacement = isRhythmForwardRunPlacement(snapshot, features, timestamp);
        PlacementMode mode = resolveRhythmStableMode(snapshot, stableScores, idleEntryScores,
            timestamp, forwardRunPlacement, speedBridgeMatch);
        double displayedModeScore = getDisplayedModeScore(mode, stableScores, idleEntryScores, snapshot,
            currentModeBeforeAnalysis == PlacementMode.IDLE);
        if (speedBridgeMatch != null) {
            displayedModeScore = Math.max(displayedModeScore, speedBridgeMatch.getConfidence());
        }
        double targetConfidence = mode == PlacementMode.IDLE
            ? clamp01(Math.max(idleEntryScores.speedBridgeScore, idleEntryScores.oneStackScore) * 0.55D)
            : displayedModeScore;
        if (speedBridgeMatch != null) {
            targetConfidence = Math.max(targetConfidence, speedBridgeMatch.getConfidence());
        }
        smoothedConfidence = lerp(smoothedConfidence, targetConfidence, CONFIDENCE_LERP);
        String reason = buildRhythmReason(mode, snapshot, stableScores, idleEntryScores, features, forwardRunPlacement,
            speedBridgeMatch);
        if (config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED) {
            reason = buildGuidedPlacementReason();
        }
        return new PlacementAnalysis(mode, mapClassification(mode), reason, smoothedConfidence,
            stableScores.speedBridgeScore, stableScores.oneStackScore);
    }

    private PlacementMode classifyMode(Snapshot snapshot, PlacementFeatures features, double speedBridgeScore,
                                       double oneStackScore, boolean forwardRunPlacement) {
        double horizontalDominance = getHorizontalDominanceRatio(snapshot);
        double verticalDominance = getVerticalDominanceRatio(snapshot);
        double verticalShare = getVerticalShare(snapshot);
        double rhythmStability = getRhythmStability(snapshot);
        boolean staircaseSignal = hasStaircaseSignal(snapshot, features, verticalShare, verticalDominance);
        boolean repeatedStaircase = hasRepeatedStaircaseEvidence(snapshot, features, rhythmStability,
            verticalShare, verticalDominance);
        boolean bridgeLikeWindow = hasBridgeLikeEvidence(snapshot, features, horizontalDominance, verticalShare);

        if (supportsImmediateOneStack(snapshot, features)
            && repeatedStaircase
            && oneStackScore + MODE_MARGIN >= speedBridgeScore) {
            return PlacementMode.ONE_STACK;
        }

        if (!forwardRunPlacement && supportsImmediateSpeedBridge(snapshot, features)
            && bridgeLikeWindow
            && speedBridgeScore + MODE_MARGIN >= oneStackScore) {
            return PlacementMode.SPEED_BRIDGE;
        }

        if (forwardRunPlacement || snapshot.sampleCount < MIN_PATTERN_SAMPLES) {
            return PlacementMode.IDLE;
        }

        double speedBridgeThreshold = currentState == BridgingState.SPEED_BRIDGE
            ? SPEED_BRIDGE_STAY_SCORE : SPEED_BRIDGE_ENTER_SCORE;
        double oneStackThreshold = currentState == BridgingState.ONE_STACK
            ? ONE_STACK_STAY_SCORE : ONE_STACK_ENTER_SCORE;
        double oneStackVerticalShareThreshold = currentState == BridgingState.ONE_STACK
            ? 0.22D
            : currentState == BridgingState.SPEED_BRIDGE ? 0.31D : 0.25D;
        double oneStackVerticalDominanceThreshold = currentState == BridgingState.ONE_STACK
            ? 0.22D
            : currentState == BridgingState.SPEED_BRIDGE ? 0.40D : 0.28D;
        double oneStackSwitchMargin = currentState == BridgingState.SPEED_BRIDGE
            ? snapshot.sampleCount < 4 ? 0.14D : 0.10D
            : currentState == BridgingState.ONE_STACK ? -0.08D : -0.02D;
        boolean speedStrong = speedBridgeScore >= speedBridgeThreshold
            && bridgeLikeWindow
            && horizontalDominance >= (currentState == BridgingState.SPEED_BRIDGE ? 1.18D : 1.28D)
            && verticalShare <= (currentState == BridgingState.SPEED_BRIDGE ? 0.48D : 0.44D);
        boolean speedMixedHold = speedBridgeScore >= SPEED_BRIDGE_STAY_SCORE
            && bridgeLikeWindow
            && horizontalDominance >= 1.56D
            && verticalShare <= 0.56D
            && snapshot.outwardExtensionRatio >= 0.12D;
        boolean oneStackStrong = oneStackScore >= oneStackThreshold
            && staircaseSignal
            && repeatedStaircase
            && verticalShare >= oneStackVerticalShareThreshold
            && verticalDominance >= oneStackVerticalDominanceThreshold
            && (rhythmStability >= 0.46D
                || snapshot.jumpRatio >= 0.30D
                || snapshot.staircaseRatio >= 0.28D);
        boolean mixedWeakWindow = !bridgeLikeWindow
            || (Math.max(speedBridgeScore, oneStackScore) < 0.56D
                && horizontalDominance < 1.18D
                && verticalDominance < 0.34D
                && snapshot.staircaseRatio < 0.16D
                && snapshot.outwardExtensionRatio < 0.12D);

        if (oneStackStrong
            && oneStackScore >= speedBridgeScore + oneStackSwitchMargin) {
            return PlacementMode.ONE_STACK;
        }

        if ((speedStrong || speedMixedHold)
            && speedBridgeScore >= oneStackScore * 1.25D) {
            return PlacementMode.SPEED_BRIDGE;
        }

        if (currentState == BridgingState.SPEED_BRIDGE
            && speedBridgeScore >= SPEED_BRIDGE_STAY_SCORE - 0.03D
            && bridgeLikeWindow
            && horizontalDominance >= 1.14D
            && (!repeatedStaircase || oneStackScore < speedBridgeScore + 0.06D)) {
            return PlacementMode.SPEED_BRIDGE;
        }

        if (currentState == BridgingState.ONE_STACK
            && oneStackScore >= ONE_STACK_STAY_SCORE - 0.04D
            && repeatedStaircase
            && verticalShare >= 0.20D
            && verticalDominance >= 0.20D) {
            return PlacementMode.ONE_STACK;
        }

        if (mixedWeakWindow) {
            return PlacementMode.IDLE;
        }

        if (speedBridgeScore >= speedBridgeThreshold + 0.05D
            && bridgeLikeWindow
            && speedBridgeScore >= oneStackScore + 0.12D) {
            return PlacementMode.SPEED_BRIDGE;
        }

        if (oneStackScore >= oneStackThreshold + 0.06D
            && repeatedStaircase
            && oneStackScore >= speedBridgeScore + 0.12D) {
            return PlacementMode.ONE_STACK;
        }

        return PlacementMode.IDLE;
    }

    private double computeSpeedBridgeScore(Snapshot snapshot, PlacementFeatures features) {
        double verticalShare = getVerticalShare(snapshot);
        double horizontalDominance = getHorizontalDominanceRatio(snapshot);
        double rhythmStability = getRhythmStability(snapshot);
        double horizontalScore = clamp01((snapshot.horizontalTrend - 0.50D) / 0.85D);
        double flatScore = clamp01(snapshot.lowVerticalRatio * 0.72D + (1.0D - clamp01(verticalShare / 0.54D)) * 0.28D);
        double supportScore = clamp01(Math.max(snapshot.outwardExtensionRatio,
            Math.max(snapshot.bridgeContextRatio,
                Math.max(snapshot.crouchRhythmConsistency * 0.75D, snapshot.useRhythmConsistency * 0.55D))));
        double dominanceScore = clamp01((horizontalDominance - 1.10D) / 1.10D);
        double score = horizontalScore * 0.36D
            + flatScore * 0.24D
            + supportScore * 0.24D
            + dominanceScore * 0.16D;
        score += clamp01((rhythmStability - 0.24D) / 0.42D) * 0.03D;
        score -= snapshot.staircaseRatio * 0.20D;
        score -= snapshot.sameColumnRatio * 0.10D;
        score -= snapshot.forwardUnderAheadRatio * 0.32D;
        score -= clamp01((verticalShare - 0.38D) / 0.28D) * 0.14D;
        if (features != null) {
            if (features.outwardExtensionPlacement) {
                score += 0.06D;
            }
            if (!features.isDiagonal
                && features.outwardExtensionPlacement
                && features.horizontalDistance >= 0.90D
                && features.verticalDelta <= 0.55D) {
                score += 0.04D;
            }
            if (features.lowVerticalPlacement) {
                score += 0.05D;
            }
            if (features.forwardUnderAheadPlacement && !features.outwardExtensionPlacement) {
                score -= 0.10D;
            }
            if (features.verticalDelta > 0.0D && features.horizontalDistance <= features.verticalDelta * 1.20D) {
                score -= 0.05D;
            }
            if (features.isDiagonal && features.staircasePlacement && features.verticalDelta > 0.0D) {
                score -= 0.08D;
            }
        }
        return clamp01(score);
    }

    private double computeOneStackScore(Snapshot snapshot, PlacementFeatures features) {
        double horizontalDominance = getHorizontalDominanceRatio(snapshot);
        double verticalDominance = getVerticalDominanceRatio(snapshot);
        double verticalShare = getVerticalShare(snapshot);
        double rhythmStability = getRhythmStability(snapshot);
        double jumpAlignment = getJumpAlignmentScore(snapshot);
        double verticalScore = clamp01((snapshot.verticalTrend - 0.10D) / 0.66D);
        double staircaseScore = clamp01((snapshot.staircaseRatio - 0.08D) / 0.44D);
        double upwardScore = clamp01((snapshot.upwardRatio - 0.14D) / 0.56D);
        double ratioScore = clamp01((verticalDominance - 0.22D) / 0.88D);
        double diagonalSupport = clamp01(Math.min(snapshot.diagonalRatio + snapshot.staircaseRatio * 0.45D + 0.10D,
            snapshot.upwardRatio + 0.16D));
        double columnScore = clamp01(snapshot.sameColumnRatio / 0.90D);
        double score = verticalScore * 0.18D
            + staircaseScore * 0.24D
            + upwardScore * 0.15D
            + ratioScore * 0.16D
            + diagonalSupport * 0.09D
            + columnScore * 0.05D
            + rhythmStability * 0.08D
            + jumpAlignment * 0.05D;
        
        // Boost diagonal staircase patterns
        if (features != null && features.isDiagonal && features.staircasePlacement) {
            score += 0.20D;
        }
        score += clamp01((verticalShare - 0.20D) / 0.38D) * 0.12D;
        score -= snapshot.lowVerticalRatio * 0.09D;
        score -= clamp01((horizontalDominance - 2.55D) / 1.55D) * 0.12D;
        score -= snapshot.forwardUnderAheadRatio * 0.06D;
        if (features != null) {
            if (features.staircasePlacement) {
                score += 0.10D;
            }
            if (features.verticalDelta > 0.0D
                && features.horizontalDistance <= 2.20D
                && !features.forwardUnderAheadPlacement) {
                score += 0.10D;
            }
            if (features.isDiagonal && features.staircasePlacement) {
                score += 0.12D;
            }
            if (features.isDiagonal && features.staircasePlacement && features.verticalDelta > 0.0D) {
                score += 0.05D;
            }
            if (features.outwardExtensionPlacement
                && !features.staircasePlacement
                && features.horizontalDistance >= 0.90D
                && features.verticalDelta < 0.80D) {
                score -= 0.06D;
            }
            if (features.lowVerticalPlacement || features.verticalDelta <= 0.0D) {
                score -= 0.06D;
            }
        }
        return clamp01(score);
    }

    private boolean supportsImmediateOneStack(Snapshot snapshot, PlacementFeatures features) {
        if (currentState == BridgingState.SPEED_BRIDGE) {
            return false;
        }
        double immediateVerticalDominanceThreshold = currentState == BridgingState.SPEED_BRIDGE ? 0.48D : 0.34D;
        double immediateUpwardRatioThreshold = currentState == BridgingState.SPEED_BRIDGE ? 0.38D : 0.30D;
        double immediateStaircaseRatioThreshold = currentState == BridgingState.SPEED_BRIDGE ? 0.28D : 0.20D;
        return features != null
            && lastFeatures != null
            && snapshot.sampleCount >= 2
            && features.staircasePlacement
            && lastFeatures.staircasePlacement
            && features.verticalDelta > 0.0D
            && lastFeatures.verticalDelta > 0.0D
            && getVerticalDominanceRatio(snapshot) >= immediateVerticalDominanceThreshold
            && (snapshot.staircaseRatio >= immediateStaircaseRatioThreshold
                || snapshot.upwardRatio >= immediateUpwardRatioThreshold
                || snapshot.diagonalRatio >= 0.18D
                || features.isDiagonal
                || lastFeatures.isDiagonal);
    }

    private boolean supportsImmediateSpeedBridge(Snapshot snapshot, PlacementFeatures features) {
        if (features == null || lastFeatures == null) {
            return false;
        }

        boolean movementSignal = features.outwardExtensionPlacement
            || lastFeatures.outwardExtensionPlacement
            || features.crouchActive
            || lastFeatures.crouchActive
            || features.isMovingBackward
            || lastFeatures.isMovingBackward
            || features.isStrafing
            || lastFeatures.isStrafing
            || features.isDiagonal
            || lastFeatures.isDiagonal;

        return snapshot.sampleCount >= 2
            && features.horizontalDistance >= 0.95D
            && lastFeatures.horizontalDistance >= 0.95D
            && features.lowVerticalPlacement
            && lastFeatures.lowVerticalPlacement
            && !features.staircasePlacement
            && !lastFeatures.staircasePlacement
            && movementSignal
            && getHorizontalDominanceRatio(snapshot) >= 1.50D
            && !isForwardRunPlacement(snapshot, features);
    }

    private boolean isForwardRunPlacement(Snapshot snapshot, PlacementFeatures features) {
        if (features == null || snapshot.sampleCount < MIN_PATTERN_SAMPLES) {
            return false;
        }

        boolean forwardMotion = snapshot.forwardRatio >= 0.55D
            || ((features.forwardKeyDown || features.moveForward > 0.35F) && !features.backKeyDown);
        boolean underOrAheadPlacement = snapshot.underAheadRatio >= 0.55D
            || features.blockPlacementDirection == PlacementFeatureExtractor.BlockPlacementDirection.UNDER
            || features.blockPlacementDirection == PlacementFeatureExtractor.BlockPlacementDirection.AHEAD;
        boolean edgeSafeBridgeSignals = snapshot.backwardRatio >= 0.28D
            || snapshot.sidewaysRatio >= 0.42D
            || snapshot.diagonalRatio >= 0.30D
            || snapshot.crouchRatio >= 0.30D
            || snapshot.outwardExtensionRatio >= 0.34D;

        return forwardMotion && underOrAheadPlacement && !edgeSafeBridgeSignals;
    }

    private double getVerticalShare(Snapshot snapshot) {
        double horizontal = Math.max(0.0D, snapshot.horizontalTrend);
        double vertical = Math.max(0.0D, snapshot.verticalTrend);
        return vertical / Math.max(0.35D, horizontal + vertical);
    }

    private double getVerticalDominanceRatio(Snapshot snapshot) {
        return Math.max(0.0D, snapshot.verticalTrend) / Math.max(0.35D, snapshot.horizontalTrend);
    }

    private double getHorizontalDominanceRatio(Snapshot snapshot) {
        return Math.max(0.0D, snapshot.horizontalTrend) / Math.max(0.25D, snapshot.verticalTrend + 0.08D);
    }

    private double getRhythmStability(Snapshot snapshot) {
        if (snapshot.sampleCount < 2) {
            return 0.0D;
        }
        double meanInterval = Math.max(1.0D, snapshot.meanInterval);
        double intervalConsistency = snapshot.meanInterval <= 0.0D
            ? 0.0D
            : clamp01(1.0D - snapshot.intervalStdDev / Math.max(36.0D, meanInterval * 0.82D));
        return clamp01(snapshot.useRhythmConsistency * 0.72D + intervalConsistency * 0.28D);
    }

    private double getJumpAlignmentScore(Snapshot snapshot) {
        if (snapshot.sampleCount < 2) {
            return 0.0D;
        }
        double jumpVsUpward = 1.0D - Math.min(1.0D, Math.abs(snapshot.jumpRatio - snapshot.upwardRatio) / 0.42D);
        double jumpVsStair = 1.0D - Math.min(1.0D, Math.abs(snapshot.jumpRatio - snapshot.staircaseRatio) / 0.48D);
        return clamp01(jumpVsUpward * 0.55D + jumpVsStair * 0.45D);
    }

    private boolean hasStaircaseSignal(Snapshot snapshot, PlacementFeatures features,
                                       double verticalShare, double verticalDominance) {
        return snapshot.staircaseRatio >= 0.14D
            || snapshot.upwardRatio >= 0.30D
            || (snapshot.diagonalRatio >= 0.18D && snapshot.upwardRatio >= 0.24D)
            || (features != null
                && features.verticalDelta > 0.0D
                && features.staircasePlacement
                && verticalShare >= 0.18D
                && verticalDominance >= 0.18D);
    }

    private boolean hasRepeatedStaircaseEvidence(Snapshot snapshot, PlacementFeatures features, double rhythmStability,
                                                 double verticalShare, double verticalDominance) {
        return snapshot.staircaseRatio >= 0.18D
            || (snapshot.upwardRatio >= 0.34D && snapshot.jumpRatio >= 0.22D && verticalShare >= 0.22D)
            || (snapshot.diagonalRatio >= 0.18D
                && snapshot.upwardRatio >= 0.24D
                && verticalDominance >= 0.24D
                && (rhythmStability >= 0.38D || snapshot.staircaseRatio >= 0.16D))
            || (features != null
                && lastFeatures != null
                && features.staircasePlacement
                && lastFeatures.staircasePlacement);
    }

    private boolean hasBridgeLikeEvidence(Snapshot snapshot, PlacementFeatures features,
                                          double horizontalDominance, double verticalShare) {
        return snapshot.outwardExtensionRatio >= 0.12D
            || snapshot.bridgeContextRatio >= 0.18D
            || snapshot.diagonalRatio >= 0.18D
            || horizontalDominance >= 1.10D
            || verticalShare >= 0.18D
            || (features != null
                && (features.outwardExtensionPlacement
                    || features.isDiagonal
                    || features.isMovingBackward
                    || features.isStrafing));
    }

    private void updateStableState(PlacementMode candidateMode, double candidateConfidence, Snapshot snapshot,
                                   PlacementFeatures features, long timestamp) {
        PlacementMode currentMode = toMode(currentState);
        if (candidateMode == currentMode) {
            pendingMode = candidateMode;
            pendingModeCount = 0;
            return;
        }

        if (candidateMode != pendingMode) {
            pendingMode = candidateMode;
            pendingModeCount = 1;
        } else {
            pendingModeCount++;
        }

        double currentModeConfidence = currentMode == PlacementMode.IDLE
            ? 0.0D : computeConfidence(snapshot, currentMode, features);
        int requiredConfirmations = getRequiredConfirmations(candidateMode, currentMode, candidateConfidence,
            currentModeConfidence, snapshot, features);

        BridgingState candidateState = toState(candidateMode);
        if (pendingModeCount >= requiredConfirmations && candidateState != currentState) {
            previousState = currentState;
            currentState = candidateState;
            stateChangeTime = timestamp;
            pendingMode = candidateMode;
            pendingModeCount = 0;
        }
    }

    private double computeConfidence(Snapshot snapshot, PlacementMode mode, PlacementFeatures features) {
        if (snapshot.sampleCount < MIN_PATTERN_SAMPLES) {
            return Math.min(0.35D, snapshot.sampleCount / (double) MIN_PATTERN_SAMPLES);
        }

        if (mode == PlacementMode.ONE_STACK) {
            return computeOneStackScore(snapshot, features);
        }

        if (mode == PlacementMode.SPEED_BRIDGE) {
            return computeSpeedBridgeScore(snapshot, features);
        }

        return clamp01(Math.max(computeSpeedBridgeScore(snapshot, features),
            computeOneStackScore(snapshot, features)) * 0.5D);
    }

    private int getRequiredConfirmations(PlacementMode candidateMode, PlacementMode currentMode, double candidateConfidence,
                                         double currentModeConfidence, Snapshot snapshot, PlacementFeatures features) {
        if (candidateMode == PlacementMode.IDLE) {
            if (currentMode == PlacementMode.IDLE) {
                return Integer.MAX_VALUE;
            }
            if (currentMode == PlacementMode.ONE_STACK
                && snapshot.upwardRatio >= 0.30D
                && (snapshot.staircaseRatio >= 0.20D || getVerticalShare(snapshot) >= 0.28D)) {
                return STICKY_EXIT_CONFIRMATIONS;
            }
            if (!isForwardRunPlacement(snapshot, features)
                && currentModeConfidence >= 0.52D
                && candidateConfidence < 0.60D) {
                return STICKY_EXIT_CONFIRMATIONS;
            }
            if (isForwardRunPlacement(snapshot, features) || currentModeConfidence < EXIT_CONFIDENCE_THRESHOLD) {
                return 1;
            }
            return EXIT_CONFIRMATIONS;
        }

        if (currentMode == PlacementMode.SPEED_BRIDGE && candidateMode == PlacementMode.ONE_STACK) {
            double rhythmStability = getRhythmStability(snapshot);
            boolean repeatedStaircase = hasRepeatedStaircaseEvidence(snapshot, features, rhythmStability,
                getVerticalShare(snapshot), getVerticalDominanceRatio(snapshot));
            boolean confidentSpeedBridge = currentModeConfidence >= 0.70D
                || (snapshot.outwardExtensionRatio >= 0.24D && getHorizontalDominanceRatio(snapshot) >= 1.35D);
            if (confidentSpeedBridge
                && (!repeatedStaircase || candidateConfidence < currentModeConfidence + 0.14D)) {
                return STICKY_EXIT_CONFIRMATIONS;
            }
            if (snapshot.sampleCount < 4
                && (!repeatedStaircase || rhythmStability < 0.44D)
                && candidateConfidence < 0.88D) {
                return STICKY_EXIT_CONFIRMATIONS;
            }
        }

        if ((candidateMode == PlacementMode.ONE_STACK && supportsImmediateOneStack(snapshot, features))
            || (candidateMode == PlacementMode.SPEED_BRIDGE && supportsImmediateSpeedBridge(snapshot, features))) {
            return 1;
        }

        if (currentMode != PlacementMode.IDLE
            && candidateMode != currentMode
            && candidateConfidence < currentModeConfidence + NON_IDLE_SWITCH_MARGIN) {
            return ENTER_CONFIRMATIONS;
        }
        if (candidateConfidence >= FAST_ENTER_CONFIDENCE_THRESHOLD && snapshot.sampleCount >= 3) {
            return FAST_ENTER_CONFIRMATIONS;
        }
        return ENTER_CONFIRMATIONS;
    }

    private ModeScores computeRhythmModeScores(Snapshot snapshot) {
        return new ModeScores(computeRhythmSpeedBridgeScore(snapshot), computeRhythmOneStackScore(snapshot));
    }

    private ModeScores computeRhythmIdleEntryScores(Snapshot snapshot, ModeScores rawScores, ModeScores stableScores) {
        double speedBridgeEntryScore = Math.max(stableScores.speedBridgeScore,
            blendIdleEntryScore(rawScores.speedBridgeScore, computeRhythmEarlySpeedBridgeScore(snapshot), snapshot));
        double oneStackEntryScore = Math.max(stableScores.oneStackScore,
            blendIdleEntryScore(rawScores.oneStackScore, computeRhythmEarlyOneStackScore(snapshot), snapshot));
        return new ModeScores(speedBridgeEntryScore, oneStackEntryScore);
    }

    private PlacementMode resolveRhythmStableMode(Snapshot snapshot, ModeScores scores, ModeScores idleEntryScores,
                                                  long timestamp, boolean forwardRunPlacement,
                                                  SpeedBridgePatternMatcher.SpeedBridgeMatch speedBridgeMatch) {
        PlacementMode currentMode = toMode(currentState);
        if (speedBridgeMatch != null) {
            if (currentMode != PlacementMode.SPEED_BRIDGE) {
                previousState = currentState;
                currentState = BridgingState.SPEED_BRIDGE;
                stateChangeTime = timestamp;
            }
            return PlacementMode.SPEED_BRIDGE;
        }
        if (forwardRunPlacement) {
            if (currentMode != PlacementMode.IDLE) {
                previousState = currentState;
                currentState = BridgingState.IDLE;
                stateChangeTime = timestamp;
            }
            return PlacementMode.IDLE;
        }

        PlacementMode dominantMode = currentMode == PlacementMode.IDLE
            ? determineRhythmIdleEntryMode(snapshot, scores, idleEntryScores)
            : determineRhythmDominantMode(snapshot, scores);
        PlacementMode nextMode = currentMode;

        if (currentMode == PlacementMode.IDLE) {
            nextMode = dominantMode;
        } else if (currentMode == PlacementMode.ONE_STACK) {
            if (isRhythmSpeedBridgePattern(snapshot)
                && scores.speedBridgeScore > scores.oneStackScore + ONE_STACK_SWITCH_MARGIN
                && scores.speedBridgeScore >= MODE_ENTRY_SCORE) {
                nextMode = PlacementMode.SPEED_BRIDGE;
            } else if (shouldRhythmReleaseToIdle(snapshot, scores, currentMode)) {
                nextMode = PlacementMode.IDLE;
            }
        } else if (currentMode == PlacementMode.SPEED_BRIDGE) {
            double speedBridgeSwitchMargin = isRhythmStrongDiagonalOneStackEvidence(snapshot)
                ? 0.08D : SPEED_BRIDGE_SWITCH_MARGIN;
            double oneStackCommitScore = isRhythmStrongDiagonalOneStackEvidence(snapshot)
                ? MODE_ENTRY_SCORE - 0.02D : MODE_ENTRY_SCORE;
            if (isRhythmOneStackPattern(snapshot)
                && scores.oneStackScore > scores.speedBridgeScore + speedBridgeSwitchMargin
                && scores.oneStackScore >= oneStackCommitScore) {
                nextMode = PlacementMode.ONE_STACK;
            } else if (shouldRhythmReleaseToIdle(snapshot, scores, currentMode)) {
                nextMode = PlacementMode.IDLE;
            }
        }

        if (nextMode != currentMode) {
            previousState = currentState;
            currentState = toState(nextMode);
            stateChangeTime = timestamp;
        }
        return nextMode;
    }

    private PlacementMode determineRhythmDominantMode(Snapshot snapshot, ModeScores scores) {
        if (isRhythmDataInsufficient(snapshot)) {
            return PlacementMode.IDLE;
        }

        boolean oneStackReady = isRhythmOneStackPattern(snapshot) && scores.oneStackScore >= MODE_ENTRY_SCORE;
        boolean speedBridgeReady = isRhythmSpeedBridgePattern(snapshot) && scores.speedBridgeScore >= MODE_ENTRY_SCORE;

        if (oneStackReady && scores.oneStackScore >= scores.speedBridgeScore + MODE_SEPARATION_MARGIN) {
            return PlacementMode.ONE_STACK;
        }
        if (speedBridgeReady && scores.speedBridgeScore >= scores.oneStackScore + MODE_SEPARATION_MARGIN) {
            return PlacementMode.SPEED_BRIDGE;
        }
        if (oneStackReady && !speedBridgeReady) {
            return PlacementMode.ONE_STACK;
        }
        if (speedBridgeReady && !oneStackReady) {
            return PlacementMode.SPEED_BRIDGE;
        }
        return PlacementMode.IDLE;
    }

    private PlacementMode determineRhythmIdleEntryMode(Snapshot snapshot, ModeScores stableScores, ModeScores idleEntryScores) {
        if (!isRhythmIdleEntryEligible(snapshot)) {
            return PlacementMode.IDLE;
        }

        boolean earlyWindow = isRhythmEarlyEntryWindow(snapshot);
        boolean diagonalOneStackStartup = isRhythmDiagonalOneStackStartup(snapshot);
        boolean strongDiagonalOneStackEvidence = isRhythmStrongDiagonalOneStackEvidence(snapshot);
        boolean oneStackPattern = isRhythmOneStackPattern(snapshot) || isRhythmEarlyOneStackPattern(snapshot);
        boolean speedBridgePattern = isRhythmSpeedBridgePattern(snapshot) || isRhythmEarlySpeedBridgePattern(snapshot);
        double requiredScore = earlyWindow ? IDLE_EARLY_ENTRY_SCORE : IDLE_ENTRY_SCORE;
        double margin = earlyWindow ? IDLE_ENTRY_MARGIN : MODE_SEPARATION_MARGIN;
        double oneStackRequiredScore = requiredScore;
        if (earlyWindow && strongDiagonalOneStackEvidence) {
            oneStackRequiredScore -= 0.03D;
        } else if (earlyWindow && diagonalOneStackStartup) {
            oneStackRequiredScore -= 0.01D;
        }
        double diagonalOneStackAllowance = 0.0D;
        if (diagonalOneStackStartup) {
            diagonalOneStackAllowance += earlyWindow ? 0.03D : 0.02D;
        }
        if (strongDiagonalOneStackEvidence) {
            diagonalOneStackAllowance += earlyWindow ? 0.05D : 0.03D;
        }
        boolean oneStackReady = oneStackPattern && idleEntryScores.oneStackScore >= oneStackRequiredScore;
        boolean speedBridgeReady = speedBridgePattern && idleEntryScores.speedBridgeScore >= requiredScore;

        if (oneStackReady
            && idleEntryScores.oneStackScore + diagonalOneStackAllowance >= idleEntryScores.speedBridgeScore + margin) {
            return PlacementMode.ONE_STACK;
        }
        if (speedBridgeReady && idleEntryScores.speedBridgeScore >= idleEntryScores.oneStackScore + margin) {
            return PlacementMode.SPEED_BRIDGE;
        }
        if (oneStackReady && !speedBridgeReady) {
            return PlacementMode.ONE_STACK;
        }
        if (speedBridgeReady && !oneStackReady) {
            return PlacementMode.SPEED_BRIDGE;
        }
        if (!earlyWindow) {
            return determineRhythmDominantMode(snapshot, stableScores);
        }
        return PlacementMode.IDLE;
    }

    private boolean shouldRhythmReleaseToIdle(Snapshot snapshot, ModeScores scores, PlacementMode currentMode) {
        if (isRhythmDataInsufficient(snapshot)) {
            return true;
        }

        double currentScore = getRhythmModeScore(scores, currentMode);
        if (currentScore >= MODE_STAY_SCORE) {
            return false;
        }

        boolean noPattern = !isRhythmOneStackPattern(snapshot) && !isRhythmSpeedBridgePattern(snapshot);
        double strongestScore = Math.max(scores.speedBridgeScore, scores.oneStackScore);
        return noPattern || strongestScore < IDLE_RELEASE_SCORE;
    }

    private boolean isRhythmIdleEntryEligible(Snapshot snapshot) {
        return snapshot.sampleCount >= EARLY_ENTRY_MIN_SAMPLES && snapshot.movementCount >= 2;
    }

    private boolean isRhythmEarlyEntryWindow(Snapshot snapshot) {
        return snapshot.sampleCount >= EARLY_ENTRY_MIN_SAMPLES && snapshot.sampleCount <= EARLY_ENTRY_MAX_SAMPLES;
    }

    private boolean isRhythmDataInsufficient(Snapshot snapshot) {
        return snapshot.sampleCount < MIN_PATTERN_SAMPLES || snapshot.movementCount < 2;
    }

    private boolean isRhythmOneStackPattern(Snapshot snapshot) {
        return snapshot.jumpCount >= 2
            && snapshot.movesPerJump >= 0.80D
            && snapshot.movesPerJump <= 1.30D
            && snapshot.verticalGainRatio >= 0.25D
            && snapshot.jumpRhythmConsistency >= 0.35D
            && snapshot.placementRhythmConsistency >= 0.35D;
    }

    private boolean isRhythmSpeedBridgePattern(Snapshot snapshot) {
        return snapshot.movementCount >= 3
            && snapshot.movesPerJump > 1.40D
            && snapshot.horizontalDominance >= 1.25D
            && (snapshot.placementIntervalStdDev >= 35.0D || snapshot.placementRhythmConsistency <= 0.55D)
            && (snapshot.verticalGainRatio <= 0.32D || snapshot.movesPerJump >= 2.0D);
    }

    private boolean isRhythmEarlyOneStackPattern(Snapshot snapshot) {
        return isRhythmIdleEntryEligible(snapshot)
            && snapshot.movesPerJump >= 0.75D
            && snapshot.movesPerJump <= 1.35D
            && snapshot.verticalGainRatio >= 0.22D
            && (snapshot.jumpCount >= 2
                || (snapshot.upwardRatio >= 0.50D && snapshot.staircaseRatio >= 0.28D)
                || isRhythmDiagonalOneStackStartup(snapshot))
            && (snapshot.placementRhythmConsistency >= 0.22D
                || snapshot.jumpRhythmConsistency >= 0.22D
                || snapshot.staircaseRatio >= 0.40D);
    }

    private boolean isRhythmEarlySpeedBridgePattern(Snapshot snapshot) {
        return isRhythmIdleEntryEligible(snapshot)
            && snapshot.movementCount >= 2
            && (snapshot.jumpCount <= 0 || snapshot.movesPerJump >= 1.55D)
            && snapshot.horizontalDominance >= 1.18D
            && snapshot.verticalGainRatio <= 0.30D
            && (snapshot.lowVerticalRatio >= 0.34D
                || snapshot.outwardExtensionRatio >= 0.24D
                || snapshot.bridgeContextRatio >= 0.35D);
    }

    private double computeRhythmSpeedBridgeScore(Snapshot snapshot) {
        if (isRhythmDataInsufficient(snapshot)) {
            return 0.0D;
        }

        double movePressureScore = snapshot.jumpCount <= 0
            ? clamp01(snapshot.movementCount / 4.0D)
            : scoreAtLeast(snapshot.movesPerJump, 1.40D, 2.60D);
        double horizontalDominanceScore = scoreAtLeast(snapshot.horizontalDominance, 1.25D, 2.30D);
        double placementIrregularityScore = Math.max(
            scoreAtLeast(snapshot.placementIntervalStdDev, 38.0D, 115.0D),
            clamp01(1.0D - snapshot.placementRhythmConsistency)
        );
        double lowVerticalScore = scoreAtMost(snapshot.verticalGainRatio, 0.15D, 0.35D);
        double flatPlacementScore = scoreAtLeast(snapshot.lowVerticalRatio, 0.45D, 0.80D);
        double balancedJumpPenalty = scoreWithinRange(snapshot.movesPerJump, 0.80D, 1.30D, 0.45D, 1.85D);
        double staircasePenalty = scoreAtLeast(snapshot.jumpRhythmConsistency, 0.72D, 0.95D)
            * scoreAtLeast(snapshot.verticalGainRatio, 0.24D, 0.38D);
        double diagonalOneStackPenalty = scoreRhythmDiagonalOneStackEvidence(snapshot)
            * scoreAtLeast(snapshot.verticalGainRatio, 0.20D, 0.36D);
        double score = movePressureScore * 0.34D
            + horizontalDominanceScore * 0.28D
            + placementIrregularityScore * 0.20D
            + lowVerticalScore * 0.10D
            + flatPlacementScore * 0.08D;
        score -= balancedJumpPenalty * 0.10D;
        score -= staircasePenalty * 0.18D;
        score -= diagonalOneStackPenalty * 0.14D;
        if (snapshot.jumpCount > 0 && snapshot.movesPerJump <= 1.10D) {
            score *= 0.65D;
        }
        return clamp01(score);
    }

    private double computeRhythmOneStackScore(Snapshot snapshot) {
        if (isRhythmDataInsufficient(snapshot)) {
            return 0.0D;
        }

        double moveJumpScore = scoreWithinRange(snapshot.movesPerJump, 0.80D, 1.30D, 0.45D, 1.85D);
        double jumpRhythmScore = snapshot.jumpCount < 2 ? 0.0D
            : Math.max(snapshot.jumpRhythmConsistency, scoreAtMost(snapshot.jumpIntervalStdDev, 40.0D, 110.0D));
        double placementRhythmScore = Math.max(snapshot.placementRhythmConsistency,
            scoreAtMost(snapshot.placementIntervalStdDev, 30.0D, 90.0D));
        double verticalGainScore = scoreAtLeast(snapshot.verticalGainRatio, 0.25D, 0.40D);
        double jumpAlignmentScore = scoreAtLeast(snapshot.jumpAlignmentRatio, 0.55D, 0.85D);
        double diagonalStaircaseSupport = scoreRhythmDiagonalOneStackEvidence(snapshot);
        
        // Boost diagonal one-stack patterns
        if (lastFeatures != null
            && Math.abs(lastFeatures.dx) == 1
            && Math.abs(lastFeatures.dz) == 1
            && lastFeatures.verticalDelta > 0.0D) {
            diagonalStaircaseSupport += 0.25D;
        }
        double horizontalPenalty = scoreAtLeast(snapshot.horizontalDominance, 1.60D, 3.00D);
        double speedPenalty = scoreAtLeast(snapshot.movesPerJump, 1.45D, 2.40D);
        double score = moveJumpScore * 0.34D
            + jumpRhythmScore * 0.24D
            + placementRhythmScore * 0.18D
            + verticalGainScore * 0.16D
            + jumpAlignmentScore * 0.06D
            + diagonalStaircaseSupport * 0.02D;
        score -= horizontalPenalty * 0.10D;
        score -= speedPenalty * 0.12D;
        if (snapshot.jumpCount < 2) {
            score *= 0.60D;
        }
        if (snapshot.verticalGainRatio < 0.18D) {
            score *= 0.55D;
        }
        if (isRhythmStrongDiagonalOneStackEvidence(snapshot)) {
            score += 0.05D;
        }
        return clamp01(score);
    }

    private double computeRhythmEarlySpeedBridgeScore(Snapshot snapshot) {
        if (!isRhythmIdleEntryEligible(snapshot)) {
            return 0.0D;
        }

        double movePressureScore = snapshot.jumpCount <= 0
            ? clamp01((snapshot.movementCount - 1.0D) / 2.0D)
            : scoreAtLeast(snapshot.movesPerJump, 1.45D, 2.40D);
        double horizontalDominanceScore = scoreAtLeast(snapshot.horizontalDominance, 1.18D, 1.95D);
        double lowVerticalScore = scoreAtMost(snapshot.verticalGainRatio, 0.16D, 0.32D);
        double continuationScore = clamp01(snapshot.lowVerticalRatio * 0.45D
            + snapshot.outwardExtensionRatio * 0.35D
            + snapshot.bridgeContextRatio * 0.20D);
        double jumpPenalty = snapshot.jumpCount > 0
            ? scoreWithinRange(snapshot.movesPerJump, 0.80D, 1.35D, 0.45D, 1.85D) * 0.20D
            : 0.0D;
        double staircasePenalty = scoreAtLeast(snapshot.staircaseRatio, 0.24D, 0.52D)
            * scoreAtLeast(snapshot.verticalGainRatio, 0.20D, 0.35D);
        double diagonalOneStackPenalty = scoreRhythmDiagonalOneStackEvidence(snapshot)
            * scoreAtLeast(snapshot.verticalGainRatio, 0.18D, 0.32D);
        double score = movePressureScore * 0.34D
            + horizontalDominanceScore * 0.26D
            + lowVerticalScore * 0.22D
            + continuationScore * 0.18D;
        score -= jumpPenalty;
        score -= staircasePenalty * 0.18D;
        score -= diagonalOneStackPenalty * 0.18D;
        return clamp01(score);
    }

    private double computeRhythmEarlyOneStackScore(Snapshot snapshot) {
        if (!isRhythmIdleEntryEligible(snapshot)) {
            return 0.0D;
        }

        double moveJumpScore = scoreWithinRange(snapshot.movesPerJump, 0.78D, 1.30D, 0.45D, 1.75D);
        double staircaseStartScore = Math.max(
            scoreAtLeast(snapshot.staircaseRatio, 0.22D, 0.55D),
            scoreAtLeast(snapshot.upwardRatio, 0.34D, 0.70D)
        );
        double verticalGainScore = scoreAtLeast(snapshot.verticalGainRatio, 0.22D, 0.38D);
        double rhythmStartScore = Math.max(
            clamp01(snapshot.placementRhythmConsistency),
            snapshot.jumpCount >= 2 ? clamp01(snapshot.jumpRhythmConsistency) : 0.0D
        );
        double jumpAlignmentScore = scoreAtLeast(snapshot.jumpAlignmentRatio, 0.42D, 0.78D);
        double diagonalStaircaseSupport = clamp01(
            scoreAtLeast(snapshot.diagonalRatio, 0.18D, 0.42D) * 0.45D
                + scoreAtLeast(snapshot.staircaseRatio, 0.24D, 0.52D) * 0.35D
                + scoreAtLeast(snapshot.jumpAlignmentRatio, 0.40D, 0.78D) * 0.20D
        );
        double speedPenalty = scoreAtLeast(snapshot.movesPerJump, 1.45D, 2.20D);
        double horizontalPenalty = scoreAtLeast(snapshot.horizontalDominance, 1.55D, 2.60D);
        double score = moveJumpScore * 0.27D
            + staircaseStartScore * 0.23D
            + verticalGainScore * 0.19D
            + rhythmStartScore * 0.12D
            + jumpAlignmentScore * 0.11D
            + diagonalStaircaseSupport * 0.08D;
        score -= speedPenalty * 0.12D;
        score -= horizontalPenalty * 0.08D;
        if (isRhythmStrongDiagonalOneStackEvidence(snapshot)) {
            score += 0.10D;
        } else if (isRhythmDiagonalOneStackStartup(snapshot)) {
            score += 0.08D;
        }
        return clamp01(score);
    }

    private boolean isRhythmDiagonalOneStackStartup(Snapshot snapshot) {
        return snapshot.diagonalRatio >= 0.16D
            && snapshot.staircaseRatio >= 0.26D
            && snapshot.verticalGainRatio >= 0.22D
            && snapshot.jumpAlignmentRatio >= 0.36D
            && snapshot.horizontalDominance <= 2.60D;
    }

    private double scoreRhythmDiagonalOneStackEvidence(Snapshot snapshot) {
        return clamp01(
            scoreAtLeast(snapshot.diagonalRatio, 0.18D, 0.42D) * 0.28D
                + scoreAtLeast(snapshot.staircaseRatio, 0.28D, 0.58D) * 0.30D
                + scoreAtLeast(snapshot.verticalGainRatio, 0.24D, 0.40D) * 0.22D
                + scoreAtLeast(snapshot.jumpAlignmentRatio, 0.40D, 0.82D) * 0.20D
        );
    }

    private boolean isRhythmStrongDiagonalOneStackEvidence(Snapshot snapshot) {
        return isRhythmDiagonalOneStackStartup(snapshot)
            && scoreRhythmDiagonalOneStackEvidence(snapshot) >= 0.62D
            && snapshot.movesPerJump <= 1.60D
            && snapshot.horizontalDominance <= 2.20D;
    }

    private void updateRhythmForwardRunLatch(Snapshot snapshot, PlacementFeatures features, long timestamp) {
        if (timestamp <= 0L) {
            return;
        }
        if (isExplicitForwardRunPlacement(features) || isWindowForwardRunPlacement(snapshot, features)) {
            forwardRunBlockUntilMs = Math.max(forwardRunBlockUntilMs, timestamp + FORWARD_RUN_BLOCK_MS);
        }
    }

    private boolean isRhythmForwardRunPlacement(Snapshot snapshot, PlacementFeatures features, long timestamp) {
        if (isExplicitForwardRunPlacement(features)) {
            return true;
        }
        if (isWindowForwardRunPlacement(snapshot, features)) {
            return true;
        }
        return timestamp > 0L
            && timestamp <= forwardRunBlockUntilMs
            && snapshot.forwardUnderAheadRatio >= 0.20D
            && snapshot.backwardRatio < 0.24D
            && snapshot.outwardExtensionRatio < 0.32D
            && !isRhythmStrongDiagonalOneStackEvidence(snapshot);
    }

    private boolean isExplicitForwardRunPlacement(PlacementFeatures features) {
        if (features == null) {
            return false;
        }
        if (features.forwardRunPlacement) {
            return true;
        }
        if (!features.forwardUnderAheadPlacement
            || features.isMovingBackward
            || features.outwardExtensionPlacement
            || features.staircasePlacement) {
            return false;
        }
        boolean forwardIntent = features.forwardKeyDown
            || features.moveForward > 0.30F
            || features.sprintingActive;
        boolean forwardMotion = features.playerForwardMotion >= 0.020D
            || (features.playerHorizontalSpeed >= 0.050D && features.playerForwardMotion >= 0.010D);
        boolean strafeIsSubordinate = Math.abs(features.playerStrafeMotion)
            <= Math.max(0.055D, features.playerForwardMotion * 0.90D);
        return forwardIntent
            && forwardMotion
            && strafeIsSubordinate
            && (!features.isDiagonal || Math.abs(features.playerForwardMotion) > Math.abs(features.playerStrafeMotion) * 0.85D);
    }

    private boolean isWindowForwardRunPlacement(Snapshot snapshot, PlacementFeatures features) {
        boolean currentForwardIntent = features != null
            && (features.forwardKeyDown || features.moveForward > 0.25F || features.sprintingActive)
            && features.playerForwardMotion >= 0.010D;
        return snapshot.sampleCount >= EARLY_ENTRY_MIN_SAMPLES
            && snapshot.forwardUnderAheadRatio >= 0.34D
            && (snapshot.forwardRunRatio >= 0.30D
                || (snapshot.forwardRatio >= 0.60D && currentForwardIntent))
            && snapshot.backwardRatio < 0.20D
            && snapshot.outwardExtensionRatio < 0.26D
            && snapshot.staircaseRatio < 0.28D
            && !isRhythmStrongDiagonalOneStackEvidence(snapshot);
    }

    private double getRhythmModeScore(ModeScores scores, PlacementMode mode) {
        if (mode == PlacementMode.ONE_STACK) {
            return scores.oneStackScore;
        }
        if (mode == PlacementMode.SPEED_BRIDGE) {
            return scores.speedBridgeScore;
        }
        return Math.max(scores.speedBridgeScore, scores.oneStackScore);
    }

    private double getDisplayedModeScore(PlacementMode mode, ModeScores stableScores, ModeScores idleEntryScores,
                                         Snapshot snapshot, boolean enteredFromIdle) {
        double stableModeScore = getRhythmModeScore(stableScores, mode);
        if (mode == PlacementMode.IDLE) {
            return Math.max(idleEntryScores.speedBridgeScore, idleEntryScores.oneStackScore);
        }
        if (enteredFromIdle && isRhythmEarlyEntryWindow(snapshot)) {
            return Math.max(stableModeScore, getRhythmModeScore(idleEntryScores, mode) * 0.78D);
        }
        return stableModeScore;
    }

    private double blendIdleEntryScore(double matureRawScore, double earlyScore, Snapshot snapshot) {
        if (!isRhythmIdleEntryEligible(snapshot)) {
            return matureRawScore;
        }
        double earlyWeight = snapshot.sampleCount <= 3 ? 0.78D
            : snapshot.sampleCount <= EARLY_ENTRY_MAX_SAMPLES ? 0.64D : 0.45D;
        return clamp01(matureRawScore * (1.0D - earlyWeight) + earlyScore * earlyWeight);
    }

    private double scoreWithinRange(double value, double preferredMin, double preferredMax,
                                    double absoluteMin, double absoluteMax) {
        if (value >= preferredMin && value <= preferredMax) {
            return 1.0D;
        }
        if (value <= absoluteMin || value >= absoluteMax) {
            return 0.0D;
        }
        if (value < preferredMin) {
            return clamp01((value - absoluteMin) / Math.max(0.0001D, preferredMin - absoluteMin));
        }
        return clamp01((absoluteMax - value) / Math.max(0.0001D, absoluteMax - preferredMax));
    }

    private double scoreAtLeast(double value, double minimumValue, double fullValue) {
        if (fullValue <= minimumValue) {
            return value >= fullValue ? 1.0D : 0.0D;
        }
        return clamp01((value - minimumValue) / (fullValue - minimumValue));
    }

    private double scoreAtMost(double value, double fullValue, double maximumValue) {
        if (maximumValue <= fullValue) {
            return value <= fullValue ? 1.0D : 0.0D;
        }
        return clamp01((maximumValue - value) / (maximumValue - fullValue));
    }

    private double lerp(double currentValue, double newValue, double factor) {
        return currentValue + (newValue - currentValue) * factor;
    }

    private double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private PlacementClassification mapClassification(PlacementMode mode) {
        if (mode == PlacementMode.STACK_UP) {
            return PlacementClassification.STACK_UP;
        }
        if (mode == PlacementMode.ONE_STACK) {
            return PlacementClassification.ONE_STACK;
        }
        if (mode == PlacementMode.SPEED_BRIDGE) {
            return PlacementClassification.SPEED_BRIDGE;
        }
        return PlacementClassification.IDLE;
    }

    private BridgingState toState(PlacementMode mode) {
        if (mode == PlacementMode.STACK_UP) {
            return BridgingState.STACK_UP;
        }
        if (mode == PlacementMode.ONE_STACK) {
            return BridgingState.ONE_STACK;
        }
        if (mode == PlacementMode.SPEED_BRIDGE) {
            return BridgingState.SPEED_BRIDGE;
        }
        return BridgingState.IDLE;
    }

    private PlacementMode toMode(BridgingState state) {
        if (state == BridgingState.STACK_UP) {
            return PlacementMode.STACK_UP;
        }
        if (state == BridgingState.ONE_STACK) {
            return PlacementMode.ONE_STACK;
        }
        if (state == BridgingState.SPEED_BRIDGE) {
            return PlacementMode.SPEED_BRIDGE;
        }
        return PlacementMode.IDLE;
    }

    private void pruneQueues(long now) {
        pruneQueue(placementTimestamps, now, INPUT_WINDOW_MS);
        placementsPerSecond = placementTimestamps.size();
        while (!placementTraces.isEmpty() && now - placementTraces.peekFirst().timestamp > TRACE_FADE_MS) {
            placementTraces.removeFirst();
        }
    }

    private void resetPatternAfterInactivity(long now) {
        if (placementDetected || lastPlacementTime <= 0L || now - lastPlacementTime < PLACEMENT_INACTIVITY_RESET_MS) {
            return;
        }

        patternWindow.clear();
        intervalHistory.clear();
        placementTimestamps.clear();
        placementsPerSecond = 0;
        lastPlacementTime = 0L;
        lastInterval = 0L;
        lastPlacementYaw = mc.thePlayer == null ? 0.0F : mc.thePlayer.rotationYaw;
        lastPlacedPos = null;
        pendingMode = PlacementMode.IDLE;
        pendingModeCount = 0;
        previousState = currentState;
        currentState = BridgingState.IDLE;
        stateChangeTime = now;
        lastFeatures = null;
        lastPatternSnapshot = new Snapshot();
        lastPlacementMode = PlacementMode.IDLE;
        lastPlacementClassification = PlacementClassification.IDLE;
        lastHint = "Idle: waiting for a stable placement pattern.";
        lastSpeedBridgeMatch = null;
        lastClassifierCoachPlan = CoachPlan.none("Place a few blocks to start the coach.");
        speedBridgeMatcher.reset();
        coachPlanner.reset();
        lastCoachPlan = CoachPlan.none("Place a few blocks to start the coach.");
        smoothedSpeedBridgeScore = 0.0D;
        smoothedOneStackScore = 0.0D;
        smoothedConfidence = 0.0D;
        forwardRunBlockUntilMs = 0L;
        lastCoachingMode = config.getCoachingMode();
        if (config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED) {
            resetGuidedSequenceProgress(getGuidedStartAnchor(System.currentTimeMillis()), false);
        } else {
            resetGuidedRuntimeState();
        }
        lastDebugSnapshot = new DebugSnapshot(
            PlacementMode.IDLE,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0L,
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindSneak),
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindJump),
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindUseItem),
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindForward),
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindBack),
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindLeft),
            isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindRight),
            lastHint
        );
    }

    private void pruneQueue(Deque<Long> queue, long now, long maxAgeMs) {
        while (!queue.isEmpty() && now - queue.peekFirst().longValue() > maxAgeMs) {
            queue.removeFirst();
        }
    }

    private boolean hasPlayerAndWorld() {
        return mc.thePlayer != null && mc.theWorld != null;
    }

    private boolean isHoldingPlaceableBlock() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return false;
        }

        ItemStack heldItem = player.getHeldItem();
        return heldItem != null && heldItem.getItem() instanceof ItemBlock;
    }

    private AxisAlignedBB getBoundingBox(BlockPos pos) {
        Block block = mc.theWorld.getBlockState(pos).getBlock();
        AxisAlignedBB boundingBox = block.getSelectedBoundingBox(mc.theWorld, pos);
        if (boundingBox != null) {
            return boundingBox;
        }
        return new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(),
            pos.getX() + 1.0D, pos.getY() + 1.0D, pos.getZ() + 1.0D);
    }

    private int getTraceColor(PlacementClassification classification) {
        if (classification == PlacementClassification.STACK_UP) {
            return 0xE91E63;
        }
        if (classification == PlacementClassification.ONE_STACK) {
            return 0xFF9800;
        }
        if (classification == PlacementClassification.SPEED_BRIDGE) {
            return 0x4CAF50;
        }
        return 0x90A4AE;
    }

    private boolean isKeyDown(net.minecraft.client.settings.KeyBinding keyBinding) {
        return keyBinding != null && keyBinding.isKeyDown();
    }

    private RayTraceSnapshot captureRayTrace(MovingObjectPosition ray) {
        if (ray == null) {
            return null;
        }

        BlockPos blockPos = ray.getBlockPos() == null ? null : new BlockPos(ray.getBlockPos());
        int sideHit = ray.sideHit == null ? -1 : ray.sideHit.getIndex();
        double hitX = ray.hitVec == null ? 0.0D : ray.hitVec.xCoord;
        double hitY = ray.hitVec == null ? 0.0D : ray.hitVec.yCoord;
        double hitZ = ray.hitVec == null ? 0.0D : ray.hitVec.zCoord;
        Integer subHit = ray.typeOfHit == null ? null : Integer.valueOf(ray.subHit);
        return new RayTraceSnapshot(ray.typeOfHit.name(), blockPos, sideHit, hitX, hitY, hitZ, subHit);
    }

    private void updateCoachPlanForMode(long now) {
        BridgeLabConfig.CoachingMode coachingMode = config.getCoachingMode();
        if (coachingMode != lastCoachingMode) {
            coachPlanner.reset();
            resetGuidedRuntimeState();
            lastCoachingMode = coachingMode;
        }

        if (coachingMode == BridgeLabConfig.CoachingMode.OFF) {
            lastCoachPlan = CoachPlan.none("Coaching mode is off.");
            return;
        }

        if (coachingMode == BridgeLabConfig.CoachingMode.GUIDED) {
            lastCoachPlan = buildGuidedCoachPlan(now);
            return;
        }
        lastCoachPlan = buildAutoDetectCoachPlan(now);
    }

    private CoachPlan buildAutoDetectCoachPlan(long now) {
        if (!config.isAutoDetectAvailable()) {
            return CoachPlan.none("Auto Detect coming soon. Guided is the stable release mode.");
        }
        if (!hasPlayerAndWorld()) {
            return CoachPlan.none("Auto Detect: waiting for a loaded world.");
        }
        if (currentState == BridgingState.STACK_UP && lastClassifierCoachPlan != null && lastClassifierCoachPlan.isActive()) {
            return lastClassifierCoachPlan;
        }
        if (currentState != BridgingState.SPEED_BRIDGE || lastPlacementTime <= 0L || lastPlacedPos == null || lastFeatures == null) {
            return CoachPlan.none("Auto Detect: waiting for a straight or diagonal bridge pattern.");
        }

        SpeedBridgePatterns.Direction direction = resolveAutoDetectDirection();
        if (direction == null) {
            return CoachPlan.none("Auto Detect: waiting for a cleaner straight or diagonal bridge lane.");
        }

        List<BlockPos> ghosts = buildAutoDetectGhosts(lastPlacedPos, direction);
        if (ghosts.isEmpty()) {
            return CoachPlan.none("Auto Detect: waiting for the next bridge lane.");
        }

        return coachPlanner.buildGuidedPreviewPlan(ghosts, direction, false, now,
            "Auto Detect " + direction.getDisplayName().toLowerCase(Locale.US) + " no-jump guide.");
    }

    private CoachPlan buildGuidedCoachPlan(long now) {
        if (!hasPlayerAndWorld()) {
            return CoachPlan.none("Guided speed training is unavailable without a loaded world.");
        }
        if (config.getGuidedTrainingFamily() != BridgeLabConfig.GuidedTrainingFamily.SPEED) {
            return CoachPlan.none("Guided training family is not available yet.");
        }

        BlockPos startAnchor = getGuidedStartAnchor(now);
        String drillName = config.getGuidedTrainingDisplayName();
        syncGuidedRuntimeState(startAnchor);
        if (startAnchor == null) {
            return CoachPlan.none(isGuidedMultiplayerLiveStartEnabled()
                ? "Guided " + drillName + ": waiting for the first valid bridge placement to arm the live lane."
                : "Guided " + drillName + " is blocked: set the start point first.");
        }
        boolean liveStartActive = isGuidedLiveStartActive(startAnchor);

        if (!isHoldingPlaceableBlock()) {
            if (!hasRecentGuidedProgress(now)) {
                resetGuidedSequenceProgress(startAnchor, false);
            }
            return CoachPlan.none(liveStartActive
                ? "Guided " + drillName + ": hold bridge blocks to continue the live lane."
                : "Guided " + drillName + ": hold bridge blocks and stand on the start guide.");
        }

        boolean nearStart = isPlayerNearGuidedStart(startAnchor);
        if (liveStartActive && guidedLockedDirection == null) {
            SpeedBridgePatterns.Direction liveDirection = resolveGuidedLiveStartDirection();
            if (liveDirection != null) {
                lockGuidedDirection(liveDirection, startAnchor);
            }
        } else if (attackPressedEdgeThisTick && nearStart) {
            SpeedBridgePatterns.Direction nextDirection = resolveGuidedLockDirection(startAnchor,
                config.getGuidedSpeedVariantGroup());
            if (nextDirection != null) {
                lockGuidedDirection(nextDirection, startAnchor);
            }
        }

        if (guidedLockedDirection == null) {
            if (liveStartActive) {
                clearGuidedLiveStartAnchor();
                resetGuidedRuntimeState();
                return CoachPlan.none("Guided " + drillName
                    + ": waiting for a clean bridge placement to lock the live lane.");
            }
            if (!nearStart) {
                return CoachPlan.none("Guided " + drillName
                    + ": stand on the start guide, then left click to set direction.");
            }
            return CoachPlan.none("Guided " + drillName + ": left click to set direction.");
        }

        boolean nearSequence = isPlayerNearGuidedSequence();
        if (nearStart && guidedSequenceAnchor != null && !startAnchor.equals(guidedSequenceAnchor)
            && !nearSequence && !hasRecentGuidedProgress(now)) {
            resetGuidedSequenceProgress(startAnchor, false);
            nearSequence = false;
        }
        if (!nearStart && !nearSequence) {
            if (!hasRecentGuidedProgress(now)) {
                if (liveStartActive) {
                    clearGuidedLiveStartAnchor();
                    resetGuidedRuntimeState();
                    return CoachPlan.none("Guided " + drillName
                        + ": live lane paused. Place the next bridge block cleanly to re-arm it.");
                }
                resetGuidedSequenceProgress(startAnchor, false);
            }
            return CoachPlan.none("Guided " + drillName + ": return to the start guide or the locked lane.");
        }

        ensureGuidedSequenceInitialized(startAnchor);
        applyGuidedPlacementProgress(now, startAnchor);
        ensureGuidedSequenceInitialized(startAnchor);
        if (guidedRemainingTargets.isEmpty()) {
            return CoachPlan.none("Guided " + drillName + ": waiting for the next guided target.");
        }

        boolean jumpSelected = config.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP;
        return coachPlanner.buildGuidedPreviewPlan(new ArrayList<BlockPos>(guidedRemainingTargets),
            guidedLockedDirection, jumpSelected, now,
            buildGuidedCoachSummary(guidedLockedDirection, guidedRemainingTargets.size(), jumpSelected));
    }

    private String buildGuidedCoachSummary(SpeedBridgePatterns.Direction direction,
                                           int remainingTargets,
                                           boolean jumpSelected) {
        String directionName = direction == null ? "current direction"
            : direction.getDisplayName().toLowerCase(Locale.US);
        if (jumpSelected) {
            return config.getGuidedTrainingDisplayName() + " locked " + directionName
                + ". Next " + remainingTargets + " target(s) visible.";
        }
        return config.getGuidedTrainingDisplayName() + " locked " + directionName
            + ". Next " + remainingTargets + " target(s) visible.";
    }

    private void syncGuidedRuntimeState(BlockPos startAnchor) {
        String nextKey = buildGuidedRuntimeKey(startAnchor);
        if (nextKey.equals(guidedRuntimeKey)) {
            return;
        }

        boolean hadRuntimeState = !guidedRuntimeKey.isEmpty();
        SpeedBridgePatterns.Direction previousDirection = guidedLockedDirection;
        BlockPos previousLiveStartAnchor = guidedLiveStartAnchor == null ? null : new BlockPos(guidedLiveStartAnchor);
        long previousLiveStartTime = guidedLiveStartTime;
        boolean preserveDirection = previousDirection != null
            && isCandidateDirectionForVariantGroup(previousDirection, config.getGuidedSpeedVariantGroup());
        resetGuidedRuntimeState();
        if (previousLiveStartAnchor != null && startAnchor != null && previousLiveStartAnchor.equals(startAnchor)) {
            guidedLiveStartAnchor = previousLiveStartAnchor;
            guidedLiveStartTime = previousLiveStartTime;
        }
        guidedRuntimeKey = nextKey;
        if (startAnchor != null) {
            resetGuidedSequenceProgress(startAnchor, true);
        }
        if (preserveDirection) {
            guidedLockedDirection = previousDirection;
            guidedDirectionLockTime = System.currentTimeMillis();
            resetGuidedSequenceProgress(startAnchor, false);
        }
        if (hadRuntimeState) {
            logGuidedState("runtime reset for {}", nextKey);
        }
    }

    private String buildGuidedRuntimeKey(BlockPos startAnchor) {
        StringBuilder builder = new StringBuilder();
        builder.append(config.getCoachingMode().getId()).append('|');
        builder.append(config.getGuidedTrainingFamily().getId()).append('|');
        builder.append(config.getGuidedSpeedVariantGroup().getId()).append('|');
        builder.append(config.getGuidedSpeedMutation().getId()).append('|');
        builder.append(config.getGuidedBlocksBeforeJump()).append('|');
        builder.append(config.getGuidedDiagonalFace().getId()).append('|');
        if (startAnchor == null) {
            builder.append("missing");
        } else {
            builder.append(startAnchor.getX()).append(',');
            builder.append(startAnchor.getY()).append(',');
            builder.append(startAnchor.getZ());
        }
        return builder.toString();
    }

    private void resetGuidedRuntimeState() {
        guidedLockedDirection = null;
        guidedDirectionLockTime = 0L;
        clearGuidedLiveStartAnchor();
        guidedSequenceAnchor = null;
        guidedSequenceNextAnchor = null;
        guidedCursorBase = null;
        guidedJumpFlatPlacementsInCycle = 0;
        guidedJumpTransitionStage = 0;
        guidedDiagonalNextAxisIsX = getInitialGuidedDiagonalAxisIsX();
        guidedRemainingTargets.clear();
        guidedLastProcessedPlacementTime = 0L;
        guidedLastProgressTime = 0L;
        guidedAutoReturnPending = false;
        guidedRuntimeKey = "";
    }

    private void resetGuidedSequenceProgress(BlockPos startAnchor, boolean clearDirectionLock) {
        if (clearDirectionLock) {
            guidedLockedDirection = null;
            guidedDirectionLockTime = 0L;
        }
        guidedRemainingTargets.clear();
        guidedSequenceAnchor = null;
        guidedSequenceNextAnchor = null;
        guidedCursorBase = startAnchor == null ? null : new BlockPos(startAnchor);
        guidedJumpFlatPlacementsInCycle = 0;
        guidedJumpTransitionStage = 0;
        guidedDiagonalNextAxisIsX = getInitialGuidedDiagonalAxisIsX();
        guidedLastProcessedPlacementTime = lastPlacementTime;
        guidedLastProgressTime = 0L;
        guidedAutoReturnPending = false;
    }

    private void lockGuidedDirection(SpeedBridgePatterns.Direction direction, BlockPos startAnchor) {
        if (direction == null) {
            return;
        }

        guidedLockedDirection = direction;
        guidedDirectionLockTime = System.currentTimeMillis();
        resetGuidedSequenceProgress(startAnchor, false);
        logGuidedState("direction locked: {} from {}", direction.getId(), formatBlockPos(startAnchor));
    }

    private boolean getInitialGuidedDiagonalAxisIsX() {
        return config.getGuidedSpeedVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL
            && config.getGuidedDiagonalFace() == BridgeLabConfig.GuidedDiagonalFace.FACE_B;
    }

    private void clearGuidedLiveStartAnchor() {
        guidedLiveStartAnchor = null;
        guidedLiveStartTime = 0L;
    }

    private boolean isGuidedMultiplayerLiveStartEnabled() {
        return hasPlayerAndWorld()
            && !mc.isSingleplayer()
            && config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED
            && config.getGuidedTrainingFamily() == BridgeLabConfig.GuidedTrainingFamily.SPEED
            && !config.hasMarkedStartPoint();
    }

    private boolean isGuidedLiveStartActive(BlockPos startAnchor) {
        return isGuidedMultiplayerLiveStartEnabled()
            && guidedLiveStartAnchor != null
            && startAnchor != null
            && startAnchor.equals(guidedLiveStartAnchor);
    }

    private BlockPos getCurrentGuidedContextStartAnchor() {
        BlockPos configuredAnchor = getConfiguredGuidedStartAnchor();
        if (configuredAnchor != null) {
            return configuredAnchor;
        }
        return guidedLiveStartAnchor == null ? null : new BlockPos(guidedLiveStartAnchor);
    }

    private BlockPos getGuidedStartAnchor(long now) {
        BlockPos configuredAnchor = getConfiguredGuidedStartAnchor();
        if (configuredAnchor != null) {
            return configuredAnchor;
        }
        if (!isGuidedMultiplayerLiveStartEnabled()) {
            clearGuidedLiveStartAnchor();
            return null;
        }

        updateGuidedLiveStartAnchor(now);
        return guidedLiveStartAnchor == null ? null : new BlockPos(guidedLiveStartAnchor);
    }

    private void updateGuidedLiveStartAnchor(long now) {
        if (guidedLiveStartAnchor != null
            && !hasRecentGuidedPlacement(now)
            && !hasRecentGuidedProgress(now)
            && !isPlayerNearGuidedSequence()) {
            clearGuidedLiveStartAnchor();
        }

        if (guidedLiveStartAnchor != null || !isGuidedLiveStartCandidate(now)) {
            return;
        }

        guidedLiveStartAnchor = new BlockPos(lastPlacedPos);
        guidedLiveStartTime = now;
        logGuidedState("live start armed from {}", formatBlockPos(guidedLiveStartAnchor));
    }

    private boolean isGuidedLiveStartCandidate(long now) {
        if (!isGuidedMultiplayerLiveStartEnabled()
            || lastPlacedPos == null
            || lastFeatures == null
            || lastPatternSnapshot == null
            || now - lastPlacementTime > GUIDED_LIVE_START_WINDOW_MS
            || !lastFeatures.useItemActive
            || !lastFeatures.movementEvent
            || lastFeatures.forwardRunPlacement
            || !lastFeatures.outwardExtensionPlacement
            || attackPressedEdgeThisTick
            || isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindAttack)) {
            return false;
        }

        boolean safeMode = config.isMultiplayerSafeMode();
        double bridgeContextFloor = safeMode ? 0.28D : 0.20D;
        double outwardFloor = safeMode ? 0.22D : 0.14D;
        double diagonalFloor = safeMode ? 0.26D : 0.18D;
        double forwardRunCeiling = safeMode ? 0.18D : 0.28D;

        if (lastPatternSnapshot.bridgeContextRatio < bridgeContextFloor
            || lastPatternSnapshot.outwardExtensionRatio < outwardFloor
            || lastPatternSnapshot.forwardRunRatio > forwardRunCeiling) {
            return false;
        }
        if (safeMode
            && lastFeatures.sprintingActive
            && !lastFeatures.crouchActive
            && !lastFeatures.isMovingBackward
            && lastFeatures.playerForwardMotion >= 0.025D) {
            return false;
        }

        if (config.getGuidedSpeedVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL) {
            SpeedBridgePatterns.Direction observedDirection = SpeedBridgePatterns.Direction.fromStep(
                Integer.signum(lastFeatures.dx), Integer.signum(lastFeatures.dz));
            return (lastFeatures.isDiagonal || lastPatternSnapshot.diagonalRatio >= diagonalFloor)
                && observedDirection != null
                && observedDirection.isDiagonal();
        }

        SpeedBridgePatterns.Direction observedDirection = SpeedBridgePatterns.Direction.fromStep(
            Integer.signum(lastFeatures.dx), Integer.signum(lastFeatures.dz));
        return observedDirection != null
            && !observedDirection.isDiagonal()
            && !lastFeatures.isDiagonal
            && lastPatternSnapshot.diagonalRatio < 0.30D;
    }

    private SpeedBridgePatterns.Direction resolveGuidedLiveStartDirection() {
        if (lastFeatures == null) {
            return null;
        }

        BridgeLabConfig.GuidedSpeedVariantGroup variantGroup = config.getGuidedSpeedVariantGroup();
        SpeedBridgePatterns.Direction placementDirection = SpeedBridgePatterns.Direction.fromStep(
            Integer.signum(lastFeatures.dx), Integer.signum(lastFeatures.dz));
        if (placementDirection != null && isCandidateDirectionForVariantGroup(placementDirection, variantGroup)) {
            return placementDirection;
        }
        if (variantGroup == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL && !lastFeatures.isDiagonal) {
            SpeedBridgePatterns.Direction mappedDirection = mapStraightDirectionToDiagonal(
                resolveGuidedDirectionFromFacing(BridgeLabConfig.GuidedSpeedVariantGroup.STRAIGHT),
                config.getGuidedDiagonalFace());
            if (mappedDirection != null) {
                return mappedDirection;
            }
        }
        return resolveGuidedDirectionFromFacing(variantGroup);
    }

    private SpeedBridgePatterns.Direction resolveGuidedLockDirection(BlockPos startAnchor,
                                                                    BridgeLabConfig.GuidedSpeedVariantGroup variantGroup) {
        RayTraceSnapshot rayTrace = candidateRayTrace == null ? captureRayTrace(mc.objectMouseOver) : candidateRayTrace;
        SpeedBridgePatterns.Direction clickDirection = resolveGuidedDirectionFromStartClick(startAnchor, rayTrace, variantGroup);
        if (clickDirection != null) {
            return clickDirection;
        }
        SpeedBridgePatterns.Direction facingDirection = resolveGuidedDirectionFromFacing(variantGroup);
        if (variantGroup == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL) {
            if (isGuidedLockRayTraceRelevant(startAnchor, rayTrace)) {
                SpeedBridgePatterns.Direction faceBasedDirection = resolveGuidedDiagonalDirectionFromRayTrace(rayTrace,
                    facingDirection);
                if (faceBasedDirection != null) {
                    return faceBasedDirection;
                }
            }
        }
        if (facingDirection != null) {
            return facingDirection;
        }
        if (variantGroup != BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL) {
            int[] faceVector = getHorizontalFaceVector(rayTrace == null ? -1 : rayTrace.sideHit);
            if (faceVector != null) {
                return SpeedBridgePatterns.Direction.fromStep(faceVector[0], faceVector[1]);
            }
        }
        return null;
    }

    private SpeedBridgePatterns.Direction resolveGuidedDirectionFromStartClick(BlockPos startAnchor,
                                                                               RayTraceSnapshot rayTrace,
                                                                               BridgeLabConfig.GuidedSpeedVariantGroup variantGroup) {
        if (!isGuidedLockRayTraceRelevant(startAnchor, rayTrace)) {
            return null;
        }

        SpeedBridgePatterns.Direction topSurfaceDirection = resolveGuidedDirectionFromTopSurfaceClick(startAnchor,
            rayTrace, variantGroup);
        if (topSurfaceDirection != null) {
            return topSurfaceDirection;
        }

        if (variantGroup == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL) {
            return resolveGuidedDiagonalDirectionFromRayTrace(rayTrace, resolveGuidedDirectionFromFacing(variantGroup));
        }

        int[] faceVector = getHorizontalFaceVector(rayTrace.sideHit);
        return faceVector == null ? null : SpeedBridgePatterns.Direction.fromStep(faceVector[0], faceVector[1]);
    }

    private SpeedBridgePatterns.Direction resolveGuidedDirectionFromTopSurfaceClick(BlockPos startAnchor,
                                                                                    RayTraceSnapshot rayTrace,
                                                                                    BridgeLabConfig.GuidedSpeedVariantGroup variantGroup) {
        if (startAnchor == null || rayTrace == null || rayTrace.blockPos == null || rayTrace.sideHit != 1
            || !startAnchor.equals(rayTrace.blockPos)) {
            return null;
        }

        double localX = rayTrace.hitX - (startAnchor.getX() + 0.5D);
        double localZ = rayTrace.hitZ - (startAnchor.getZ() + 0.5D);
        int clickX = normalizeDirectionComponent(localX);
        int clickZ = normalizeDirectionComponent(localZ);
        if (variantGroup == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL) {
            if (clickX != 0 && clickZ != 0) {
                return SpeedBridgePatterns.Direction.fromStep(clickX, clickZ);
            }
            return null;
        }

        if (Math.abs(localX) >= Math.abs(localZ) && clickX != 0) {
            return SpeedBridgePatterns.Direction.fromStep(clickX, 0);
        }
        if (clickZ != 0) {
            return SpeedBridgePatterns.Direction.fromStep(0, clickZ);
        }
        return null;
    }

    private SpeedBridgePatterns.Direction resolveGuidedDiagonalDirectionFromRayTrace(RayTraceSnapshot rayTrace,
                                                                                     SpeedBridgePatterns.Direction facingDirection) {
        int[] faceVector = getHorizontalFaceVector(rayTrace == null ? -1 : rayTrace.sideHit);
        if (faceVector == null) {
            return null;
        }

        EntityPlayerSP player = mc.thePlayer;
        if (player == null && facingDirection == null) {
            return null;
        }

        int forwardX = facingDirection == null ? 0 : facingDirection.getStepDx();
        int forwardZ = facingDirection == null ? 0 : facingDirection.getStepDz();
        if (forwardX == 0 && forwardZ == 0 && player != null) {
            double yawRad = Math.toRadians(player.rotationYaw);
            forwardX = normalizeDirectionComponent(-Math.sin(yawRad));
            forwardZ = normalizeDirectionComponent(Math.cos(yawRad));
        }
        if (faceVector[0] != 0) {
            if (forwardZ == 0) {
                forwardZ = normalizeDirectionComponent(Math.cos(Math.toRadians(config.getMarkedStartYaw())));
            }
            if (forwardZ == 0) {
                forwardZ = 1;
            }
            return SpeedBridgePatterns.Direction.fromStep(faceVector[0], forwardZ);
        }

        if (forwardX == 0) {
            forwardX = normalizeDirectionComponent(-Math.sin(Math.toRadians(config.getMarkedStartYaw())));
        }
        if (forwardX == 0) {
            forwardX = 1;
        }
        return SpeedBridgePatterns.Direction.fromStep(forwardX, faceVector[1]);
    }

    private boolean isGuidedLockRayTraceRelevant(BlockPos startAnchor, RayTraceSnapshot rayTrace) {
        return startAnchor != null
            && rayTrace != null
            && rayTrace.blockPos != null
            && Math.abs(rayTrace.blockPos.getX() - startAnchor.getX()) <= 1
            && Math.abs(rayTrace.blockPos.getY() - startAnchor.getY()) <= 1
            && Math.abs(rayTrace.blockPos.getZ() - startAnchor.getZ()) <= 1
            && getHorizontalFaceVector(rayTrace.sideHit) != null;
    }

    private int[] getHorizontalFaceVector(int sideHit) {
        switch (sideHit) {
            case 2:
                return new int[] {0, -1};
            case 3:
                return new int[] {0, 1};
            case 4:
                return new int[] {-1, 0};
            case 5:
                return new int[] {1, 0};
            default:
                return null;
        }
    }

    private int normalizeDirectionComponent(double value) {
        if (value > 0.25D) {
            return 1;
        }
        if (value < -0.25D) {
            return -1;
        }
        return 0;
    }

    private SpeedBridgePatterns.Direction resolveGuidedDirectionFromFacing(BridgeLabConfig.GuidedSpeedVariantGroup variantGroup) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return null;
        }

        double yawRad = Math.toRadians(player.rotationYaw);
        double facingX = -Math.sin(yawRad);
        double facingZ = Math.cos(yawRad);
        SpeedBridgePatterns.Direction bestDirection = null;
        double bestScore = -Double.MAX_VALUE;
        for (SpeedBridgePatterns.Direction direction : SpeedBridgePatterns.Direction.values()) {
            if (!isCandidateDirectionForVariantGroup(direction, variantGroup)) {
                continue;
            }

            double directionLength = Math.sqrt(direction.getStepDx() * direction.getStepDx()
                + direction.getStepDz() * direction.getStepDz());
            if (directionLength <= 0.0D) {
                continue;
            }

            double score = (direction.getStepDx() / directionLength) * facingX
                + (direction.getStepDz() / directionLength) * facingZ;
            if (bestDirection == null || score > bestScore) {
                bestDirection = direction;
                bestScore = score;
            }
        }
        return bestDirection;
    }

    private boolean isCandidateDirectionForVariantGroup(SpeedBridgePatterns.Direction direction,
                                                        BridgeLabConfig.GuidedSpeedVariantGroup variantGroup) {
        if (direction == null || variantGroup == null) {
            return false;
        }
        return variantGroup == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL
            ? direction.isDiagonal()
            : !direction.isDiagonal();
    }

    private SpeedBridgePatterns.Direction mapGuidedDirectionForPreset(BridgeLabConfig.GuidedPreset preset) {
        if (preset == null || guidedLockedDirection == null) {
            return null;
        }

        if (isCandidateDirectionForVariantGroup(guidedLockedDirection, preset.getVariantGroup())) {
            return guidedLockedDirection;
        }

        if (preset.getVariantGroup() == BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL) {
            return mapStraightDirectionToDiagonal(guidedLockedDirection, config.getGuidedPresetFace(preset));
        }
        return mapDiagonalDirectionToStraight(guidedLockedDirection, config.getGuidedDiagonalFace());
    }

    private SpeedBridgePatterns.Direction mapStraightDirectionToDiagonal(SpeedBridgePatterns.Direction direction,
                                                                        BridgeLabConfig.GuidedDiagonalFace face) {
        if (direction == null || direction.isDiagonal()) {
            return direction;
        }
        SpeedBridgePatterns.Direction lateral = face == BridgeLabConfig.GuidedDiagonalFace.FACE_B
            ? rotateRight(direction)
            : rotateLeft(direction);
        if (lateral == null) {
            return null;
        }
        return SpeedBridgePatterns.Direction.fromStep(
            direction.getStepDx() + lateral.getStepDx(),
            direction.getStepDz() + lateral.getStepDz());
    }

    private SpeedBridgePatterns.Direction mapDiagonalDirectionToStraight(SpeedBridgePatterns.Direction direction,
                                                                         BridgeLabConfig.GuidedDiagonalFace face) {
        if (direction == null || !direction.isDiagonal()) {
            return direction;
        }

        SpeedBridgePatterns.Direction xComponent = SpeedBridgePatterns.Direction.fromStep(
            Integer.signum(direction.getStepDx()), 0);
        SpeedBridgePatterns.Direction zComponent = SpeedBridgePatterns.Direction.fromStep(
            0, Integer.signum(direction.getStepDz()));
        if (xComponent == null || zComponent == null) {
            return null;
        }
        if (face == BridgeLabConfig.GuidedDiagonalFace.FACE_B) {
            if (rotateRight(zComponent) == xComponent) {
                return zComponent;
            }
            if (rotateRight(xComponent) == zComponent) {
                return xComponent;
            }
            return xComponent;
        }
        if (rotateLeft(zComponent) == xComponent) {
            return zComponent;
        }
        if (rotateLeft(xComponent) == zComponent) {
            return xComponent;
        }
        return zComponent;
    }

    private SpeedBridgePatterns.Direction rotateLeft(SpeedBridgePatterns.Direction direction) {
        if (direction == null || direction.isDiagonal()) {
            return null;
        }
        switch (direction) {
            case FORWARD:
                return SpeedBridgePatterns.Direction.LEFT;
            case LEFT:
                return SpeedBridgePatterns.Direction.BACKWARD;
            case BACKWARD:
                return SpeedBridgePatterns.Direction.RIGHT;
            case RIGHT:
                return SpeedBridgePatterns.Direction.FORWARD;
            default:
                return null;
        }
    }

    private SpeedBridgePatterns.Direction rotateRight(SpeedBridgePatterns.Direction direction) {
        if (direction == null || direction.isDiagonal()) {
            return null;
        }
        switch (direction) {
            case FORWARD:
                return SpeedBridgePatterns.Direction.RIGHT;
            case RIGHT:
                return SpeedBridgePatterns.Direction.BACKWARD;
            case BACKWARD:
                return SpeedBridgePatterns.Direction.LEFT;
            case LEFT:
                return SpeedBridgePatterns.Direction.FORWARD;
            default:
                return null;
        }
    }

    private SpeedBridgePatterns.Direction resolveAutoDetectDirection() {
        if (lastFeatures == null) {
            return null;
        }

        boolean diagonalContext = lastFeatures.isDiagonal
            || (lastPatternSnapshot != null && lastPatternSnapshot.diagonalRatio >= 0.30D);
        if (diagonalContext) {
            SpeedBridgePatterns.Direction diagonalDirection = SpeedBridgePatterns.Direction.fromStep(
                Integer.signum(lastFeatures.dx), Integer.signum(lastFeatures.dz));
            if (diagonalDirection != null && diagonalDirection.isDiagonal()) {
                return diagonalDirection;
            }
            return resolveGuidedDirectionFromFacing(BridgeLabConfig.GuidedSpeedVariantGroup.DIAGONAL);
        }

        int straightDx = Integer.signum(lastFeatures.dx);
        int straightDz = Integer.signum(lastFeatures.dz);
        if (Math.abs(lastFeatures.dx) >= Math.abs(lastFeatures.dz) && straightDx != 0) {
            return SpeedBridgePatterns.Direction.fromStep(straightDx, 0);
        }
        if (straightDz != 0) {
            return SpeedBridgePatterns.Direction.fromStep(0, straightDz);
        }
        return resolveGuidedDirectionFromFacing(BridgeLabConfig.GuidedSpeedVariantGroup.STRAIGHT);
    }

    private List<BlockPos> buildAutoDetectGhosts(BlockPos anchor, SpeedBridgePatterns.Direction direction) {
        if (anchor == null || direction == null) {
            return Collections.emptyList();
        }

        GuidedCursorState cursor = new GuidedCursorState(new BlockPos(anchor), 0, 0,
            shouldAutoDetectDiagonalStartOnX(direction));
        int previewLength = direction.isDiagonal()
            ? GUIDED_DIAGONAL_NORMAL_PREVIEW_BLOCKS
            : GUIDED_STRAIGHT_NORMAL_PREVIEW_BLOCKS;
        List<BlockPos> ghosts = new ArrayList<BlockPos>(previewLength);
        for (int index = 0; index < previewLength; index++) {
            BlockPos nextGhost = advanceGuidedNormalCursor(cursor, direction);
            if (nextGhost == null) {
                break;
            }
            ghosts.add(nextGhost);
        }
        return ghosts;
    }

    private boolean shouldAutoDetectDiagonalStartOnX(SpeedBridgePatterns.Direction direction) {
        if (direction == null || !direction.isDiagonal() || lastFeatures == null) {
            return false;
        }

        double sidewaysIntent = Math.abs(lastFeatures.moveStrafe) + Math.abs(lastFeatures.playerStrafeMotion);
        double forwardIntent = Math.abs(lastFeatures.moveForward) + Math.abs(lastFeatures.playerForwardMotion);
        if (Math.abs(sidewaysIntent - forwardIntent) > 0.05D) {
            return sidewaysIntent > forwardIntent;
        }
        return Math.abs(lastFeatures.dx) >= Math.abs(lastFeatures.dz);
    }

    private void ensureGuidedSequenceInitialized(BlockPos startAnchor) {
        if (guidedLockedDirection == null) {
            return;
        }
        if (startAnchor == null) {
            return;
        }
        if (guidedCursorBase == null) {
            guidedCursorBase = new BlockPos(startAnchor);
        }
        refreshGuidedPreviewTargets(startAnchor);
    }

    private void applyGuidedPlacementProgress(long now, BlockPos startAnchor) {
        if (lastPlacementTime <= 0L || lastPlacementTime == guidedLastProcessedPlacementTime || lastPlacedPos == null) {
            return;
        }

        guidedLastProcessedPlacementTime = lastPlacementTime;
        if (guidedRemainingTargets.isEmpty()) {
            return;
        }

        BlockPos expectedTarget = guidedRemainingTargets.get(0);
        if (!expectedTarget.equals(lastPlacedPos)) {
            if (!matchesGuidedPracticeLane(startAnchor, lastPlacedPos, guidedLockedDirection)
                && !hasRecentGuidedProgress(now)) {
                resetGuidedSequenceProgress(startAnchor, false);
            }
            return;
        }

        BlockPos matchedTarget = guidedRemainingTargets.remove(0);
        guidedLastProgressTime = now;
        logGuidedState("progress matched {} ({} target(s) remaining)",
            formatBlockPos(matchedTarget), Integer.valueOf(guidedRemainingTargets.size()));
        BlockPos advancedTarget = advanceGuidedCursor(guidedLockedDirection);
        if (advancedTarget != null) {
            guidedSequenceAnchor = new BlockPos(advancedTarget);
        }
        refreshGuidedPreviewTargets(startAnchor);
        if (!guidedRemainingTargets.isEmpty()) {
            logGuidedState("preview extended to {}", formatBlockPos(guidedRemainingTargets.get(0)));
        } else {
            logGuidedState("sequence advanced to {}", formatBlockPos(guidedSequenceAnchor));
        }
    }

    private void refreshGuidedPreviewTargets(BlockPos startAnchor) {
        guidedRemainingTargets.clear();
        if (startAnchor == null || guidedLockedDirection == null || guidedCursorBase == null) {
            guidedSequenceAnchor = null;
            guidedSequenceNextAnchor = null;
            return;
        }

        GuidedCursorState previewCursor = getGuidedCursorState().copy();
        int previewLength = getGuidedPreviewLength(guidedLockedDirection);
        for (int index = 0; index < previewLength; index++) {
            BlockPos target = advanceGuidedCursor(previewCursor, guidedLockedDirection);
            if (target == null) {
                break;
            }
            guidedRemainingTargets.add(target);
        }

        guidedSequenceAnchor = guidedRemainingTargets.isEmpty() ? new BlockPos(guidedCursorBase)
            : new BlockPos(guidedRemainingTargets.get(0));
        guidedSequenceNextAnchor = guidedRemainingTargets.isEmpty() ? new BlockPos(guidedCursorBase)
            : new BlockPos(guidedRemainingTargets.get(guidedRemainingTargets.size() - 1));
    }

    private int getGuidedPreviewLength(SpeedBridgePatterns.Direction direction) {
        if (direction == null) {
            return 0;
        }
        if (config.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP) {
            return getGuidedJumpPreviewLength(direction);
        }
        return direction.isDiagonal()
            ? GUIDED_DIAGONAL_NORMAL_PREVIEW_BLOCKS
            : GUIDED_STRAIGHT_NORMAL_PREVIEW_BLOCKS;
    }

    private int getGuidedJumpPreviewLength(SpeedBridgePatterns.Direction direction) {
        int cadenceIndex = getGuidedJumpCadenceIndex();
        return direction.isDiagonal()
            ? GUIDED_FINAL_DIAGONAL_JUMP_PREVIEW_LENGTHS[cadenceIndex]
            : GUIDED_FINAL_STRAIGHT_JUMP_PREVIEW_LENGTHS[cadenceIndex];
    }

    private int getGuidedJumpCadenceIndex() {
        return Math.max(0, Math.min(3, config.getGuidedBlocksBeforeJump()));
    }

    private int getGuidedJumpFlatPlacementsPerCycle(SpeedBridgePatterns.Direction direction) {
        int cadenceIndex = getGuidedJumpCadenceIndex();
        int straightFlatPlacements = cadenceIndex + 1;
        return direction != null && direction.isDiagonal()
            ? straightFlatPlacements * 2
            : straightFlatPlacements;
    }

    private GuidedCursorState getGuidedCursorState() {
        return new GuidedCursorState(guidedCursorBase, guidedJumpFlatPlacementsInCycle,
            guidedJumpTransitionStage, guidedDiagonalNextAxisIsX);
    }

    private BlockPos advanceGuidedCursor(SpeedBridgePatterns.Direction direction) {
        GuidedCursorState cursor = getGuidedCursorState();
        BlockPos nextTarget = advanceGuidedCursor(cursor, direction);
        if (nextTarget == null) {
            return null;
        }
        guidedCursorBase = cursor.base == null ? null : new BlockPos(cursor.base);
        guidedJumpFlatPlacementsInCycle = cursor.jumpFlatPlacementsInCycle;
        guidedJumpTransitionStage = cursor.jumpTransitionStage;
        guidedDiagonalNextAxisIsX = cursor.diagonalNextAxisIsX;
        return nextTarget;
    }

    private BlockPos advanceGuidedCursor(GuidedCursorState cursor, SpeedBridgePatterns.Direction direction) {
        if (cursor == null || cursor.base == null || direction == null) {
            return null;
        }
        if (config.getGuidedSpeedMutation() == BridgeLabConfig.GuidedSpeedMutation.JUMP) {
            return advanceGuidedJumpCursor(cursor, direction, getGuidedJumpFlatPlacementsPerCycle(direction));
        }
        return advanceGuidedNormalCursor(cursor, direction);
    }

    private BlockPos advanceGuidedNormalCursor(GuidedCursorState cursor, SpeedBridgePatterns.Direction direction) {
        if (direction.isDiagonal()) {
            return advanceGuidedDiagonalFlatStep(cursor, direction);
        }
        BlockPos nextTarget = offsetBlock(cursor.base, direction.getStepDx(), 0, direction.getStepDz());
        cursor.base = nextTarget;
        return nextTarget;
    }

    private BlockPos advanceGuidedJumpCursor(GuidedCursorState cursor, SpeedBridgePatterns.Direction direction,
                                             int flatBlocksBeforeJump) {
        if (cursor.jumpTransitionStage <= 0 && cursor.jumpFlatPlacementsInCycle < flatBlocksBeforeJump) {
            BlockPos nextFlatTarget = direction.isDiagonal()
                ? advanceGuidedDiagonalFlatStep(cursor, direction)
                : offsetBlock(cursor.base, direction.getStepDx(), 0, direction.getStepDz());
            cursor.base = nextFlatTarget;
            cursor.jumpFlatPlacementsInCycle++;
            if (cursor.jumpFlatPlacementsInCycle >= flatBlocksBeforeJump) {
                cursor.jumpTransitionStage = 1;
            }
            return nextFlatTarget;
        }

        BlockPos riseTarget = offsetBlock(cursor.base, 0, 1, 0);
        cursor.base = riseTarget;
        cursor.jumpFlatPlacementsInCycle = 0;
        cursor.jumpTransitionStage = 0;
        return riseTarget;
    }

    private BlockPos advanceGuidedDiagonalFlatStep(GuidedCursorState cursor, SpeedBridgePatterns.Direction direction) {
        BlockPos nextTarget = offsetBlock(cursor.base,
            cursor.diagonalNextAxisIsX ? direction.getStepDx() : 0,
            0,
            cursor.diagonalNextAxisIsX ? 0 : direction.getStepDz());
        cursor.base = nextTarget;
        cursor.diagonalNextAxisIsX = !cursor.diagonalNextAxisIsX;
        return nextTarget;
    }

    private BlockPos offsetBlock(BlockPos anchor, int xOffset, int yOffset, int zOffset) {
        return new BlockPos(anchor.getX() + xOffset, anchor.getY() + yOffset, anchor.getZ() + zOffset);
    }

    private void recordGuidedPracticePlacement(BlockPos placedPos) {
        if (placedPos == null || config.getCoachingMode() != BridgeLabConfig.CoachingMode.GUIDED || !mc.isSingleplayer()) {
            return;
        }

        BlockPos startAnchor = getConfiguredGuidedStartAnchor();
        if (startAnchor == null) {
            return;
        }

        boolean inTrackedLane = guidedLockedDirection != null
            && matchesGuidedPracticeLane(startAnchor, placedPos, guidedLockedDirection);
        if (!inTrackedLane && !isWithinGuidedPracticeResetArea(startAnchor, placedPos)) {
            return;
        }

        guidedPracticePlacedBlocks.add(new BlockPos(placedPos));
    }

    private boolean isWithinGuidedPracticeResetArea(BlockPos startAnchor, BlockPos placedPos) {
        return startAnchor != null
            && placedPos != null
            && Math.abs(placedPos.getX() - startAnchor.getX()) <= GUIDED_PRACTICE_RESET_HORIZONTAL_RADIUS
            && Math.abs(placedPos.getZ() - startAnchor.getZ()) <= GUIDED_PRACTICE_RESET_HORIZONTAL_RADIUS
            && Math.abs(placedPos.getY() - startAnchor.getY()) <= GUIDED_PRACTICE_RESET_VERTICAL_RADIUS;
    }

    private void updateGuidedAutoReturnState(long now) {
        if (!hasPlayerAndWorld()
            || !mc.isSingleplayer()
            || config.getCoachingMode() != BridgeLabConfig.CoachingMode.GUIDED
            || guidedLockedDirection == null
            || guidedAutoReturnPending
            || now - guidedLastAutoReturnTime < GUIDED_AUTO_RETURN_COOLDOWN_MS) {
            return;
        }

        BlockPos startAnchor = getConfiguredGuidedStartAnchor();
        EntityPlayerSP player = mc.thePlayer;
        if (startAnchor == null || player == null || !isGuidedAutoReturnArmed(startAnchor, now)) {
            return;
        }

        if (player.posY <= startAnchor.getY() - GUIDED_AUTO_RETURN_Y_DROP
            || (player.fallDistance >= GUIDED_AUTO_RETURN_FALL_DISTANCE
                && player.posY <= startAnchor.getY() - GUIDED_AUTO_RETURN_EARLY_Y_DROP)) {
            guidedAutoReturnPending = true;
            logGuidedState("auto return requested at y={}", Double.valueOf(player.posY));
        }
    }

    private boolean isGuidedAutoReturnArmed(BlockPos startAnchor, long now) {
        return isPlayerNearGuidedStart(startAnchor)
            || isPlayerNearGuidedSequence()
            || hasRecentGuidedProgress(now)
            || now - guidedDirectionLockTime <= 5000L
            || !guidedPracticePlacedBlocks.isEmpty();
    }

    private boolean hasRecentGuidedPlacement(long now) {
        return lastPlacementTime > 0L
            && now - lastPlacementTime <= GUIDED_RECENT_PLACEMENT_WINDOW_MS;
    }

    private boolean hasRecentGuidedProgress(long now) {
        return guidedLastProgressTime > 0L
            && now - guidedLastProgressTime <= GUIDED_PROGRESS_STALE_MS;
    }

    private boolean isPlayerNearGuidedSequence() {
        BlockPos startAnchor = getCurrentGuidedContextStartAnchor();
        boolean nearSequenceAnchor = guidedSequenceAnchor != null
            && (startAnchor == null || !guidedSequenceAnchor.equals(startAnchor))
            && isPlayerNearBlock(guidedSequenceAnchor, GUIDED_SEQUENCE_CONTEXT_DISTANCE_SQ);
        boolean nearNextAnchor = guidedSequenceNextAnchor != null
            && (startAnchor == null || !guidedSequenceNextAnchor.equals(startAnchor))
            && isPlayerNearBlock(guidedSequenceNextAnchor, GUIDED_SEQUENCE_CONTEXT_DISTANCE_SQ);
        if (nearSequenceAnchor || nearNextAnchor) {
            return true;
        }

        for (BlockPos target : guidedRemainingTargets) {
            if (isPlayerNearBlock(target, GUIDED_SEQUENCE_CONTEXT_DISTANCE_SQ)) {
                return true;
            }
        }
        return false;
    }

    private boolean isPlayerNearBlock(BlockPos blockPos, double maxDistanceSq) {
        EntityPlayerSP player = mc.thePlayer;
        return player != null && blockPos != null
            && player.getDistanceSq(blockPos.getX() + 0.5D, blockPos.getY() + 0.5D, blockPos.getZ() + 0.5D) <= maxDistanceSq;
    }

    private boolean matchesGuidedPracticeLane(BlockPos startAnchor, BlockPos candidate,
                                              SpeedBridgePatterns.Direction direction) {
        if (startAnchor == null || candidate == null || direction == null) {
            return false;
        }

        int deltaX = candidate.getX() - startAnchor.getX();
        int deltaZ = candidate.getZ() - startAnchor.getZ();
        if (deltaX == 0 && deltaZ == 0) {
            return true;
        }

        int stepX = direction.getStepDx();
        int stepZ = direction.getStepDz();
        if (stepX == 0 && stepZ == 0) {
            return false;
        }

        if (stepX != 0 && stepZ != 0) {
            int progressX = deltaX * stepX;
            int progressZ = deltaZ * stepZ;
            return progressX >= 0
                && progressZ >= 0
                && Math.abs(progressX - progressZ) <= 1;
        }

        if (stepX != 0) {
            return deltaZ == 0 && (deltaX / stepX) >= 0;
        }
        return deltaX == 0 && (deltaZ / stepZ) >= 0;
    }

    private boolean isPlayerNearGuidedStart(BlockPos startAnchor) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || startAnchor == null) {
            return false;
        }

        double centerX = startAnchor.getX() + 0.5D;
        double centerZ = startAnchor.getZ() + 0.5D;
        double deltaX = centerX - player.posX;
        double deltaZ = centerZ - player.posZ;
        return deltaX * deltaX + deltaZ * deltaZ <= GUIDED_START_HORIZONTAL_RADIUS_SQ
            && Math.abs(player.posY - (startAnchor.getY() + 1.0D)) <= GUIDED_START_VERTICAL_TOLERANCE;
    }

    private void logGuidedState(String template, Object... arguments) {
        if (config != null && config.isDebugLoggingEnabled()) {
            LOGGER.info("[guided] " + template, arguments);
        }
    }

    private String formatBlockPos(BlockPos blockPos) {
        if (blockPos == null) {
            return "null";
        }
        return blockPos.getX() + "," + blockPos.getY() + "," + blockPos.getZ();
    }

    private BlockPos getConfiguredGuidedStartAnchor() {
        if (!config.hasMarkedStartPoint()) {
            return null;
        }
        return new BlockPos(
            Math.floor(config.getMarkedStartX()),
            Math.floor(config.getMarkedStartY()) - 1.0D,
            Math.floor(config.getMarkedStartZ()));
    }

    private boolean shouldRenderGuidedStartPlatform() {
        return hasPlayerAndWorld()
            && config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED
            && getConfiguredGuidedStartAnchor() != null;
    }

    private void renderGuidedStartPlatform() {
        BlockPos startAnchor = getConfiguredGuidedStartAnchor();
        if (startAnchor == null || mc.thePlayer == null) {
            return;
        }
        if (mc.thePlayer.getDistanceSq(startAnchor.getX() + 0.5D, startAnchor.getY() + 0.5D,
            startAnchor.getZ() + 0.5D) > GUIDED_PLATFORM_RENDER_DISTANCE_SQ) {
            return;
        }

        AxisAlignedBB floorBox = new AxisAlignedBB(
            startAnchor.getX(),
            startAnchor.getY(),
            startAnchor.getZ(),
            startAnchor.getX() + 1.0D,
            startAnchor.getY() + 1.0D,
            startAnchor.getZ() + 1.0D).expand(0.002D, 0.002D, 0.002D);
        AxisAlignedBB topPlate = new AxisAlignedBB(
            startAnchor.getX() + 0.06D,
            startAnchor.getY() + 1.002D,
            startAnchor.getZ() + 0.06D,
            startAnchor.getX() + 0.94D,
            startAnchor.getY() + 1.08D,
            startAnchor.getZ() + 0.94D).expand(0.001D, 0.001D, 0.001D);
        AxisAlignedBB leftFoot = new AxisAlignedBB(
            startAnchor.getX() + 0.22D,
            startAnchor.getY() + 1.08D,
            startAnchor.getZ() + 0.32D,
            startAnchor.getX() + 0.40D,
            startAnchor.getY() + 1.16D,
            startAnchor.getZ() + 0.68D).expand(0.001D, 0.001D, 0.001D);
        AxisAlignedBB rightFoot = new AxisAlignedBB(
            startAnchor.getX() + 0.60D,
            startAnchor.getY() + 1.08D,
            startAnchor.getZ() + 0.32D,
            startAnchor.getX() + 0.78D,
            startAnchor.getY() + 1.16D,
            startAnchor.getZ() + 0.68D).expand(0.001D, 0.001D, 0.001D);
        AxisAlignedBB directionMarker = createGuidedDirectionMarkerBox(startAnchor);

        drawFilledBox(floorBox, 0x56D7FF, 24);
        RenderGlobal.drawOutlinedBoundingBox(floorBox, 0x56, 0xD7, 0xFF, 170);
        drawFilledBox(topPlate, guidedLockedDirection == null ? 0xB6F6FF : 0x8BF0A2, guidedLockedDirection == null ? 44 : 50);
        RenderGlobal.drawOutlinedBoundingBox(topPlate,
            guidedLockedDirection == null ? 0xB6 : 0x8B,
            guidedLockedDirection == null ? 0xF6 : 0xF0,
            guidedLockedDirection == null ? 0xFF : 0xA2,
            180);
        drawFilledBox(leftFoot, 0xF4FDFF, 42);
        drawFilledBox(rightFoot, 0xF4FDFF, 42);
        RenderGlobal.drawOutlinedBoundingBox(leftFoot, 0xF4, 0xFD, 0xFF, 150);
        RenderGlobal.drawOutlinedBoundingBox(rightFoot, 0xF4, 0xFD, 0xFF, 150);
        drawFilledBox(directionMarker, guidedLockedDirection == null ? 0x56D7FF : 0x71E58A,
            guidedLockedDirection == null ? 54 : 62);
        RenderGlobal.drawOutlinedBoundingBox(directionMarker,
            guidedLockedDirection == null ? 0x56 : 0x71,
            guidedLockedDirection == null ? 0xD7 : 0xE5,
            guidedLockedDirection == null ? 0xFF : 0x8A,
            210);
    }

    private AxisAlignedBB createGuidedDirectionMarkerBox(BlockPos startAnchor) {
        double minX = startAnchor.getX() + 0.41D;
        double maxX = startAnchor.getX() + 0.59D;
        double minZ = startAnchor.getZ() + 0.41D;
        double maxZ = startAnchor.getZ() + 0.59D;
        if (guidedLockedDirection != null) {
            int stepX = guidedLockedDirection.getStepDx();
            int stepZ = guidedLockedDirection.getStepDz();
            if (guidedLockedDirection.isDiagonal()) {
                minX = startAnchor.getX() + (stepX >= 0 ? 0.62D : 0.20D);
                maxX = minX + 0.18D;
                minZ = startAnchor.getZ() + (stepZ >= 0 ? 0.62D : 0.20D);
                maxZ = minZ + 0.18D;
            } else if (stepX != 0) {
                minX = startAnchor.getX() + (stepX > 0 ? 0.74D : 0.08D);
                maxX = minX + 0.18D;
                minZ = startAnchor.getZ() + 0.34D;
                maxZ = startAnchor.getZ() + 0.66D;
            } else if (stepZ != 0) {
                minZ = startAnchor.getZ() + (stepZ > 0 ? 0.74D : 0.08D);
                maxZ = minZ + 0.18D;
                minX = startAnchor.getX() + 0.34D;
                maxX = startAnchor.getX() + 0.66D;
            }
        }

        return new AxisAlignedBB(
            minX,
            startAnchor.getY() + 1.16D,
            minZ,
            maxX,
            startAnchor.getY() + 1.23D,
            maxZ).expand(0.001D, 0.001D, 0.001D);
    }

    public BridgingState getState() {
        return currentState;
    }

    public static String getStateDisplayName(BridgingState state) {
        if (state == BridgingState.STACK_UP) {
            return "Stack Up";
        }
        if (state == BridgingState.ONE_STACK) {
            return "One Stack";
        }
        if (state == BridgingState.SPEED_BRIDGE) {
            return "Speed Bridge";
        }
        return "Idle";
    }

    public static String getModeDisplayName(PlacementMode mode) {
        if (mode == PlacementMode.STACK_UP) {
            return "Stack Up";
        }
        if (mode == PlacementMode.ONE_STACK) {
            return "One Stack";
        }
        if (mode == PlacementMode.SPEED_BRIDGE) {
            return "Speed Bridge";
        }
        return "Idle";
    }

    public static String getClassificationDisplayName(PlacementClassification classification) {
        if (classification == PlacementClassification.STACK_UP) {
            return "Stack Up";
        }
        if (classification == PlacementClassification.ONE_STACK) {
            return "One Stack";
        }
        if (classification == PlacementClassification.SPEED_BRIDGE) {
            return "Speed Bridge";
        }
        return "Idle";
    }

    public BridgingState getPreviousState() {
        return previousState;
    }

    public long getStateChangeTime() {
        return stateChangeTime;
    }

    public boolean wasPlacementDetected() {
        return placementDetected;
    }

    public int getPlacementsInLastSecond() {
        return placementsPerSecond;
    }

    public int getPlacementsPerSecond() {
        pruneQueue(placementTimestamps, System.currentTimeMillis(), INPUT_WINDOW_MS);
        placementsPerSecond = placementTimestamps.size();
        return placementsPerSecond;
    }

    public double getAverageInterval() {
        if (intervalHistory.isEmpty()) {
            return 0.0D;
        }

        long total = 0L;
        for (Long interval : intervalHistory) {
            total += interval.longValue();
        }
        return (double) total / (double) intervalHistory.size();
    }

    public long getLastPlacementTime() {
        return lastPlacementTime;
    }

    public long getLastInterval() {
        return lastInterval;
    }

    public PlacementMode getLastPlacementMode() {
        return lastPlacementMode;
    }

    public PlacementClassification getLastPlacementClassification() {
        return lastPlacementClassification;
    }

    public ClickMode getLastClickMode() {
        return lastPlacementEvent == null ? null : lastPlacementEvent.clickMode;
    }

    public PlacementFeatures getLastFeatures() {
        return lastFeatures;
    }

    public Snapshot getLastPatternSnapshot() {
        return lastPatternSnapshot;
    }

    public DebugSnapshot getLastDebugSnapshot() {
        return lastDebugSnapshot;
    }

    public String getHintText() {
        return lastHint;
    }

    public CoachPlan getCoachPlan() {
        return lastCoachPlan;
    }

    public String getCoachStatusText() {
        long now = System.currentTimeMillis();
        BridgeLabConfig.CoachingMode coachingMode = config.getCoachingMode();
        if (coachingMode == BridgeLabConfig.CoachingMode.OFF) {
            return config.isAutoDetectAvailable()
                ? "Coaching mode is off. Select Auto Detect or Guided to show ghost blocks."
                : "Coaching mode is off. Guided is the stable release mode and Auto Detect is coming soon.";
        }
        if (coachingMode == BridgeLabConfig.CoachingMode.GUIDED) {
            BlockPos startAnchor = getGuidedStartAnchor(now);
            boolean liveStartEnabled = isGuidedMultiplayerLiveStartEnabled();
            if (startAnchor == null) {
                return liveStartEnabled
                    ? "Guided " + config.getGuidedTrainingDisplayName()
                        + " ready: place a clean bridge block to arm the live lane."
                    : "Guided speed training is blocked: set the start point first.";
            }
            if (lastCoachPlan != null && !lastCoachPlan.isActive() && !lastCoachPlan.summary.isEmpty()) {
                return lastCoachPlan.summary;
            }
            if (lastCoachPlan == null || !lastCoachPlan.isActive()) {
                if (!isHoldingPlaceableBlock()) {
                    return liveStartEnabled
                        ? "Guided " + config.getGuidedTrainingDisplayName()
                            + " ready: hold bridge blocks to arm the live lane."
                        : "Guided " + config.getGuidedTrainingDisplayName()
                            + " ready: hold bridge blocks and stand on the start guide.";
                }
                return liveStartEnabled
                    ? "Guided " + config.getGuidedTrainingDisplayName()
                        + " ready: place a clean bridge block to begin."
                    : "Guided " + config.getGuidedTrainingDisplayName()
                        + " ready: stand on the start guide to begin.";
            }
            if (lastPlacementTime > 0L && isCoachReady(now)) {
                return "Go: " + lastCoachPlan.summary;
            }
            if (lastPlacementTime > 0L) {
                return "Hold: " + lastCoachPlan.summary;
            }
            return "Training ready: " + lastCoachPlan.summary;
        }

        if (!config.isAutoDetectAvailable()) {
            return "Auto Detect coming soon. Guided is the stable release mode.";
        }
        if (lastCoachPlan == null || !lastCoachPlan.isActive() || currentState == BridgingState.IDLE) {
            return "Auto Detect: waiting for a straight or diagonal bridge pattern.";
        }
        if (isCoachReady(now)) {
            return "Go: " + lastCoachPlan.summary;
        }
        return "Hold: Auto Detect. " + lastCoachPlan.summary;
    }

    public String getCoachTargetText() {
        long now = System.currentTimeMillis();
        if (config.getCoachingMode() == BridgeLabConfig.CoachingMode.OFF) {
            return "Next block: coaching is off";
        }
        if (config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED) {
            BlockPos startAnchor = getGuidedStartAnchor(now);
            boolean liveStartEnabled = isGuidedMultiplayerLiveStartEnabled();
            if (startAnchor == null) {
                return liveStartEnabled
                    ? "Next block: waiting for the first valid bridge placement"
                    : "Next block: set the marked start point first";
            }
            if (guidedLockedDirection == null) {
                return liveStartEnabled
                    ? "Next block: waiting for live lane direction lock"
                    : "Next block: left click on the start guide to lock direction";
            }
            if (lastCoachPlan == null || lastCoachPlan.getPrimaryGhost() == null) {
                return isHoldingPlaceableBlock()
                    ? (liveStartEnabled
                        ? "Next block: keep the bridge context clean to extend the live lane"
                        : "Next block: stand on the start guide or locked lane to preview the drill")
                    : "Next block: hold bridge blocks to preview the drill";
            }
        }
        if (!config.isAutoDetectAvailable()) {
            return "Next block: Auto Detect coming soon";
        }
        if (lastCoachPlan == null || lastCoachPlan.getPrimaryGhost() == null) {
            return "Next block: waiting for a straight or diagonal bridge lane";
        }
        BlockPos primaryGhost = lastCoachPlan.getPrimaryGhost();
        return String.format(Locale.US, "Next block: %d, %d, %d",
            Integer.valueOf(primaryGhost.getX()),
            Integer.valueOf(primaryGhost.getY()),
            Integer.valueOf(primaryGhost.getZ()));
    }

    public String getCoachPatternText() {
        BridgeLabConfig.CoachingMode coachingMode = config.getCoachingMode();
        if (coachingMode == BridgeLabConfig.CoachingMode.OFF) {
            return "Off";
        }
        if (coachingMode == BridgeLabConfig.CoachingMode.GUIDED) {
            return config.getGuidedTrainingDisplayName();
        }
        if (!config.isAutoDetectAvailable()) {
            return "Auto Detect (Coming Soon)";
        }
        return lastCoachPlan == null || !lastCoachPlan.isActive()
            ? "Auto Detect"
            : lastCoachPlan.pattern.getDisplayName();
    }

    public boolean isCoachReady() {
        return isCoachReady(System.currentTimeMillis());
    }

    public Deque<Long> getIntervalHistory() {
        return new ArrayDeque<Long>(intervalHistory);
    }

    public PlacementEvent getPlacementEvent() {
        return placementDetected ? lastPlacementEvent : null;
    }

    public List<BlockPos> getTrackedGuidedPracticeBlocksSnapshot() {
        return new ArrayList<BlockPos>(guidedPracticePlacedBlocks);
    }

    public void clearTrackedGuidedPracticeBlocks() {
        guidedPracticePlacedBlocks.clear();
    }

    public void resetGuidedDrillState(boolean clearDirectionLock) {
        resetGuidedSequenceProgress(getGuidedStartAnchor(System.currentTimeMillis()), clearDirectionLock);
    }

    public boolean consumeGuidedAutoReturnRequest() {
        if (!guidedAutoReturnPending) {
            return false;
        }
        guidedAutoReturnPending = false;
        return true;
    }

    public void onGuidedAutoReturnedToStart() {
        guidedLastAutoReturnTime = System.currentTimeMillis();
        resetGuidedSequenceProgress(getConfiguredGuidedStartAnchor(), false);
    }

    public void onMarkedStartPointChanged() {
        clearTrackedGuidedPracticeBlocks();
        resetGuidedRuntimeState();
    }

    public String applyGuidedPreset(BridgeLabConfig.GuidedPreset preset) {
        if (preset == null) {
            return "";
        }

        SpeedBridgePatterns.Direction preservedDirection = mapGuidedDirectionForPreset(preset);
        config.applyGuidedPreset(preset);
        if (preservedDirection != null) {
            guidedLockedDirection = preservedDirection;
            guidedDirectionLockTime = System.currentTimeMillis();
            resetGuidedSequenceProgress(getGuidedStartAnchor(System.currentTimeMillis()), false);
            logGuidedState("preset switch kept direction: {}", preservedDirection.getId());
            return "Guided preset: " + preset.getDisplayName() + " (" + preservedDirection.getDisplayName() + ")";
        }
        return "Guided preset: " + preset.getDisplayName();
    }

    public void reset() {
        placementTimestamps.clear();
        intervalHistory.clear();
        placementTraces.clear();
        patternWindow.clear();
        lastPlacementTime = 0L;
        lastInterval = 0L;
        placementsPerSecond = 0;
        placementDetected = false;
        currentState = BridgingState.IDLE;
        previousState = BridgingState.IDLE;
        pendingMode = PlacementMode.IDLE;
        pendingModeCount = 0;
        stateChangeTime = System.currentTimeMillis();
        lastPlacementYaw = 0.0F;
        lastPlacedPos = null;
        candidatePos = null;
        candidateWasAir = false;
        candidateValid = false;
        candidateRayTrace = null;
        lastPlacementEvent = null;
        lastFeatures = null;
        lastPatternSnapshot = new Snapshot();
        lastDebugSnapshot = new DebugSnapshot();
        lastPlacementMode = PlacementMode.IDLE;
        lastPlacementClassification = PlacementClassification.IDLE;
        lastHint = "Waiting for confirmed placements.";
        lastSpeedBridgeMatch = null;
        lastClassifierCoachPlan = CoachPlan.none("Place a few blocks to start the coach.");
        speedBridgeMatcher.reset();
        coachPlanner.reset();
        lastCoachPlan = CoachPlan.none("Place a few blocks to start the coach.");
        smoothedSpeedBridgeScore = 0.0D;
        smoothedOneStackScore = 0.0D;
        smoothedConfidence = 0.0D;
        forwardRunBlockUntilMs = 0L;
        lastCoachingMode = config.getCoachingMode();
        attackPressedEdgeThisTick = false;
        previousAttackKeyDown = false;
        clearTrackedGuidedPracticeBlocks();
        resetGuidedRuntimeState();
    }

    private void refreshDebugSnapshot(long now) {
        PlacementFeatures features = lastFeatures;
        Snapshot snapshot = lastPatternSnapshot == null ? new Snapshot() : lastPatternSnapshot;
        boolean crouchActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindSneak);
        boolean jumpActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindJump);
        boolean useItemActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindUseItem);
        boolean forwardActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindForward);
        boolean backActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindBack);
        boolean leftActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindLeft);
        boolean rightActive = isKeyDown(mc.gameSettings == null ? null : mc.gameSettings.keyBindRight);

        if (features == null) {
            lastDebugSnapshot = new DebugSnapshot(
                PlacementMode.IDLE,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0L,
                crouchActive,
                jumpActive,
                useItemActive,
                forwardActive,
                backActive,
                leftActive,
                rightActive,
                lastHint == null || lastHint.isEmpty() ? "Waiting for confirmed placements." : lastHint
            );
            return;
        }

        PlacementMode debugMode = lastPlacementMode;
        if (debugMode == null) {
            debugMode = toMode(currentState);
        }
        double confidence = smoothedConfidence;
        lastDebugSnapshot = new DebugSnapshot(
            debugMode,
            confidence,
            snapshot.horizontalTrend,
            snapshot.verticalTrend,
            snapshot.crouchRatio,
            snapshot.crouchRhythmConsistency,
            snapshot.useRhythmConsistency,
            snapshot.jumpRatio,
            snapshot.outwardExtensionRatio,
            snapshot.staircaseRatio,
            snapshot.sameColumnRatio,
            lastInterval,
            crouchActive,
            jumpActive,
            useItemActive,
            forwardActive,
            backActive,
            leftActive,
            rightActive,
            lastHint == null || lastHint.isEmpty()
                ? buildRhythmReason(debugMode, snapshot,
                    new ModeScores(smoothedSpeedBridgeScore, smoothedOneStackScore),
                    computeRhythmIdleEntryScores(snapshot,
                        new ModeScores(smoothedSpeedBridgeScore, smoothedOneStackScore),
                        new ModeScores(smoothedSpeedBridgeScore, smoothedOneStackScore)),
                    features,
                    isRhythmForwardRunPlacement(snapshot, features, now),
                    lastSpeedBridgeMatch)
                : lastHint
        );
    }

    private String buildRhythmReason(PlacementMode mode, Snapshot snapshot, ModeScores stableScores,
                                     ModeScores idleEntryScores, PlacementFeatures features,
                                     boolean forwardRunPlacement,
                                     SpeedBridgePatternMatcher.SpeedBridgeMatch speedBridgeMatch) {
        String context = buildContextSuffix(features);
        if (speedBridgeMatch != null) {
            return "Speed Bridge exact: " + speedBridgeMatch.describe() + context + ".";
        }
        if (forwardRunPlacement) {
            return "Idle: true forward-running placement under or ahead of the player is intentionally kept out of bridge modes"
                + context + ".";
        }
        if (!isRhythmIdleEntryEligible(snapshot)) {
            return String.format(Locale.US,
                "Idle: collecting rhythm data (%d/%d placements, %d movement events)%s.",
                Integer.valueOf(snapshot.sampleCount),
                Integer.valueOf(EARLY_ENTRY_MIN_SAMPLES),
                Integer.valueOf(snapshot.movementCount),
                context);
        }

        if (mode == PlacementMode.ONE_STACK) {
            return String.format(Locale.US,
                "One Stack: %.2f moves/jump, jump std %.0f ms, placement std %.0f ms, vertical gain %.0f%%%s.",
                Double.valueOf(snapshot.movesPerJump),
                Double.valueOf(snapshot.jumpIntervalStdDev),
                Double.valueOf(snapshot.placementIntervalStdDev),
                Double.valueOf(snapshot.verticalGainRatio * 100.0D),
                context);
        }

        if (mode == PlacementMode.SPEED_BRIDGE) {
            return String.format(Locale.US,
                "Speed Bridge: %.2f moves/jump, horizontal dominance %.2fx, placement std %.0f ms, vertical gain %.0f%%%s.",
                Double.valueOf(snapshot.movesPerJump),
                Double.valueOf(snapshot.horizontalDominance),
                Double.valueOf(snapshot.placementIntervalStdDev),
                Double.valueOf(snapshot.verticalGainRatio * 100.0D),
                context);
        }

        boolean earlyWindow = isRhythmEarlyEntryWindow(snapshot);
        double requiredScore = earlyWindow ? IDLE_EARLY_ENTRY_SCORE : IDLE_ENTRY_SCORE;
        if (idleEntryScores.oneStackScore >= idleEntryScores.speedBridgeScore) {
            if (snapshot.jumpCount < 2 && earlyWindow) {
                return String.format(Locale.US,
                    "Idle: one-stack startup is forming, but it still needs one more clear jump/stair step to leave idle%s.",
                    context);
            }
            if (idleEntryScores.oneStackScore >= requiredScore) {
                return String.format(Locale.US,
                    "Idle: one-stack startup is already above the %.0f%% floor, but the competing speed score is still too close to commit%s.",
                    Double.valueOf(requiredScore * 100.0D),
                    context);
            }
            return String.format(Locale.US,
                "Idle: one-stack startup is visible, but entry score %.0f%% is still below the %d%% commit gate%s.",
                Double.valueOf(idleEntryScores.oneStackScore * 100.0D),
                Integer.valueOf((int) Math.round(requiredScore * 100.0D)),
                context);
        }

        if (earlyWindow) {
            if (idleEntryScores.speedBridgeScore >= requiredScore) {
                return String.format(Locale.US,
                    "Idle: speed-bridge startup is above the %.0f%% floor, but the staircase score is still too close to separate cleanly%s.",
                    Double.valueOf(requiredScore * 100.0D),
                    context);
            }
            return String.format(Locale.US,
                "Idle: speed-bridge startup is visible, but entry score %.0f%% is still below the %d%% commit gate%s.",
                Double.valueOf(idleEntryScores.speedBridgeScore * 100.0D),
                Integer.valueOf((int) Math.round(requiredScore * 100.0D)),
                context);
        }

        if (stableScores.oneStackScore >= stableScores.speedBridgeScore) {
            return String.format(Locale.US,
                "Idle: one-stack rhythm is close, but jump std %.0f ms and vertical gain %.0f%% are not stable enough yet%s.",
                Double.valueOf(snapshot.jumpIntervalStdDev),
                Double.valueOf(snapshot.verticalGainRatio * 100.0D),
                context);
        }

        return String.format(Locale.US,
            "Idle: movement is active, but %.2f moves/jump and placement std %.0f ms do not form a stable speed-bridge window yet%s.",
            Double.valueOf(snapshot.movesPerJump),
            Double.valueOf(snapshot.placementIntervalStdDev),
            context);
    }

    private String buildGuidedPlacementReason() {
        String drillName = config.getGuidedTrainingDisplayName();
        BlockPos startAnchor = getGuidedStartAnchor(System.currentTimeMillis());
        if (startAnchor == null) {
            return isGuidedMultiplayerLiveStartEnabled()
                ? "Guided " + drillName + ": waiting for the first clean bridge placement."
                : "Guided " + drillName + ": waiting for a marked practice start.";
        }
        if (guidedLockedDirection == null) {
            return isGuidedLiveStartActive(startAnchor)
                ? "Guided " + drillName + ": waiting for live lane direction lock."
                : "Guided " + drillName + ": waiting for direction lock.";
        }
        if (guidedRemainingTargets.isEmpty()) {
            return "Guided " + drillName + ": locked "
                + guidedLockedDirection.getDisplayName().toLowerCase(Locale.US)
                + ", extending the next drill targets.";
        }
        return "Guided " + drillName + ": locked "
            + guidedLockedDirection.getDisplayName().toLowerCase(Locale.US)
            + ", next " + guidedRemainingTargets.size() + " target(s) visible.";
    }

    private double smoothScore(double previousScore, double nextScore) {
        return previousScore <= 0.0D ? nextScore : previousScore * (1.0D - SCORE_SMOOTHING) + nextScore * SCORE_SMOOTHING;
    }

    private double blendScore(double rawScore, double smoothedScore) {
        return clamp01(rawScore * 0.72D + smoothedScore * 0.28D);
    }

    private String buildReason(PlacementMode mode, Snapshot snapshot, PlacementFeatures features,
                               double speedBridgeScore, double oneStackScore, boolean forwardRunPlacement) {
        String context = buildContextSuffix(features);
        double rhythmStability = getRhythmStability(snapshot);
        if (mode == PlacementMode.ONE_STACK) {
            return "One Stack: repeated upward staircase gain is staying competitive with horizontal movement and the recent rhythm is stable enough to commit" + context + ".";
        }
        if (mode == PlacementMode.SPEED_BRIDGE) {
            return "Speed Bridge: horizontal extension is still dominating the recent window, so one upward placement is not enough to break the bridge pattern" + context + ".";
        }
        if (forwardRunPlacement) {
            return "Idle: forward placing under or ahead of the player is intentionally kept out of Speed Bridge" + context + ".";
        }
        if (snapshot.sampleCount < MIN_PATTERN_SAMPLES) {
            return "Idle: waiting for 2-3 confirmed placements so the pattern can stabilize" + context + ".";
        }
        if (oneStackScore > speedBridgeScore) {
            return rhythmStability < 0.42D
                ? "Idle: upward gain is present, but the staircase rhythm is still too inconsistent to commit" + context + "."
                : "Idle: upward gain is present, but the staircase evidence is still too mixed to commit" + context + ".";
        }
        if (speedBridgeScore > oneStackScore) {
            return "Idle: horizontal extension is present, but the bridge pattern is not stable enough yet" + context + ".";
        }
        return "Idle: the recent placement window is too mixed to commit" + context + ".";
    }

    private String buildContextSuffix(PlacementFeatures features) {
        if (features == null) {
            return "";
        }
        if (features.isDiagonal && features.staircasePlacement) {
            return " in a diagonal staircase context";
        }
        if (features.isDiagonal) {
            return " in a diagonal context";
        }
        if (features.isMovingBackward) {
            return " while moving backward";
        }
        if (features.isStrafing) {
            return " while strafing";
        }
        if (features.forwardKeyDown) {
            return " while moving forward";
        }
        return "";
    }

    private boolean shouldRenderCoachPlan() {
        if (!hasPlayerAndWorld() || lastCoachPlan == null || !lastCoachPlan.isActive()) {
            return false;
        }

        BridgeLabConfig.CoachingMode coachingMode = config.getCoachingMode();
        if (coachingMode == BridgeLabConfig.CoachingMode.OFF) {
            return false;
        }
        if (coachingMode == BridgeLabConfig.CoachingMode.GUIDED) {
            return getGuidedStartAnchor(System.currentTimeMillis()) != null;
        }
        return currentState != BridgingState.IDLE;
    }

    private boolean isCoachReady(long now) {
        BridgeLabConfig.CoachingMode coachingMode = config.getCoachingMode();
        if (coachingMode == BridgeLabConfig.CoachingMode.OFF || lastCoachPlan == null || !lastCoachPlan.isActive()) {
            return false;
        }
        if (coachingMode == BridgeLabConfig.CoachingMode.GUIDED && lastPlacementTime <= 0L) {
            BlockPos startAnchor = getGuidedStartAnchor(now);
            return guidedLockedDirection != null
                && startAnchor != null
                && isHoldingPlaceableBlock()
                && isPlayerNearGuidedStart(startAnchor);
        }
        if (lastPlacementTime <= 0L) {
            return false;
        }
        if (coachingMode == BridgeLabConfig.CoachingMode.AUTO_DETECT
            && (currentState == BridgingState.IDLE || smoothedConfidence < 0.42D)) {
            return false;
        }
        long elapsed = Math.max(0L, now - lastPlacementTime);
        long leadWindow = Math.max(55L, Math.round(config.getTargetIntervalMs() * (1.0D - config.getTolerancePercent())));
        return elapsed >= leadWindow;
    }

    private void renderCoachPlan(long now) {
        if (lastCoachPlan == null || !lastCoachPlan.isActive() || mc.thePlayer == null) {
            return;
        }

        // Render all ghost blocks
        for (int i = 0; i < lastCoachPlan.getGhostCount(); i++) {
            BlockPos ghostPos = lastCoachPlan.ghostPositions.get(i);
            
            if (mc.thePlayer.getDistanceSq(ghostPos.getX() + 0.5D, ghostPos.getY() + 0.5D,
                ghostPos.getZ() + 0.5D) > 64.0D) {
                continue;
            }

            AxisAlignedBB boundingBox = mc.theWorld.isAirBlock(ghostPos)
                ? new AxisAlignedBB(ghostPos.getX(), ghostPos.getY(), ghostPos.getZ(),
                    ghostPos.getX() + 1.0D, ghostPos.getY() + 1.0D, ghostPos.getZ() + 1.0D)
                : getBoundingBox(ghostPos);
            if (boundingBox == null) {
                continue;
            }

            boolean blocked = !mc.theWorld.isAirBlock(ghostPos);
            boolean ready = !blocked && isCoachReady(now);
            boolean futureGuidedGhost = config.getCoachingMode() == BridgeLabConfig.CoachingMode.GUIDED && i > 0;
            
            // Primary ghost (first one) gets different colors
            int color;
            int fillAlpha;
            int lineAlpha;
            if (i == 0 || !futureGuidedGhost) {
                color = blocked ? 0xD85C5C : ready ? 0x71E58A : 0xE0A24B;
                fillAlpha = blocked ? 46 : ready ? 60 : 34;
                lineAlpha = blocked ? 170 : ready ? 210 : 180;
            } else {
                color = blocked ? 0xD85C5C : ready ? 0x67C8FF : 0x7AA1C2;
                fillAlpha = blocked ? 22 : ready ? 20 : 14;
                lineAlpha = blocked ? 85 : ready ? 130 : 105;
            }
            
            AxisAlignedBB expanded = boundingBox.expand(0.002D, 0.002D, 0.002D);
            drawFilledBox(expanded, color, fillAlpha);
            RenderGlobal.drawOutlinedBoundingBox(expanded, color >> 16 & 255, color >> 8 & 255, color & 255, lineAlpha);
        }
    }

    private void drawFilledBox(AxisAlignedBB box, int color, int alpha) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        float red = (color >> 16 & 255) / 255.0F;
        float green = (color >> 8 & 255) / 255.0F;
        float blue = (color & 255) / 255.0F;
        float alphaValue = alpha / 255.0F;

        worldRenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        worldRenderer.pos(box.minX, box.minY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.minZ).color(red, green, blue, alphaValue).endVertex();

        worldRenderer.pos(box.minX, box.minY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.maxZ).color(red, green, blue, alphaValue).endVertex();

        worldRenderer.pos(box.minX, box.minY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.maxZ).color(red, green, blue, alphaValue).endVertex();

        worldRenderer.pos(box.maxX, box.minY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.minZ).color(red, green, blue, alphaValue).endVertex();

        worldRenderer.pos(box.minX, box.maxY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.maxZ).color(red, green, blue, alphaValue).endVertex();

        worldRenderer.pos(box.minX, box.minY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.maxZ).color(red, green, blue, alphaValue).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.minZ).color(red, green, blue, alphaValue).endVertex();
        tessellator.draw();
    }
}
