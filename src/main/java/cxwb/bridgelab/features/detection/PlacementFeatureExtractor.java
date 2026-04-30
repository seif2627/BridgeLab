package cxwb.bridgelab.features.detection;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovementInput;

/**
 * Extracts stable per-placement features from confirmed placements only.
 */
public final class PlacementFeatureExtractor {

    private static final double DIRECTION_AHEAD_DOT = 0.45D;
    private static final double DIRECTION_BEHIND_DOT = -0.18D;
    private static final double PLAYER_COLUMN_RADIUS = 0.58D;
    private static final int RHYTHM_WINDOW_SIZE = 6;
    private static final double FORWARD_MOTION_MIN = 0.035D;
    private static final double FORWARD_RUN_SPEED_MIN = 0.050D;
    private static final double STRAFE_DRIFT_LIMIT = 0.028D;

    public enum BlockPlacementDirection {
        UNDER,
        BEHIND,
        SIDE,
        AHEAD,
        UNKNOWN
    }

    public PlacementFeatures extract(long timestamp, EntityPlayerSP player, BlockPos placedPos, BlockPos previousPlacementPos,
                                     BridgeLabDetectionEngine.RayTraceSnapshot lookedAt, long intervalMs, float previousYaw,
                                     Deque<Long> recentIntervals, PlacementFeatures previousFeatures,
                                     boolean rightClickHeld, boolean clickEdgeDetected, boolean crouchActive,
                                     boolean jumpKeyDown, boolean useItemActive, boolean forwardKeyDown,
                                     boolean backKeyDown, boolean leftKeyDown, boolean rightKeyDown) {
        MovementInput input = player == null ? null : player.movementInput;
        float moveForward = input == null ? 0.0F : input.moveForward;
        float moveStrafe = input == null ? 0.0F : input.moveStrafe;
        double playerPosX = player == null ? 0.0D : player.posX;
        double playerPosY = player == null ? 0.0D : player.posY;
        double playerPosZ = player == null ? 0.0D : player.posZ;
        double playerLastPosX = player == null ? 0.0D : player.lastTickPosX;
        double playerLastPosY = player == null ? 0.0D : player.lastTickPosY;
        double playerLastPosZ = player == null ? 0.0D : player.lastTickPosZ;
        double playerSpeedX = playerPosX - playerLastPosX;
        double playerSpeedZ = playerPosZ - playerLastPosZ;
        double playerHorizontalSpeed = Math.sqrt(playerSpeedX * playerSpeedX + playerSpeedZ * playerSpeedZ);

        int deltaBlockX = previousPlacementPos == null ? 0 : placedPos.getX() - previousPlacementPos.getX();
        int deltaBlockY = previousPlacementPos == null ? 0 : placedPos.getY() - previousPlacementPos.getY();
        int deltaBlockZ = previousPlacementPos == null ? 0 : placedPos.getZ() - previousPlacementPos.getZ();
        double horizontalDistance = previousPlacementPos == null ? 0.0D
            : Math.sqrt(deltaBlockX * deltaBlockX + deltaBlockZ * deltaBlockZ);
        double verticalDelta = deltaBlockY;

        boolean sameColumnXZ = previousPlacementPos != null
            && previousPlacementPos.getX() == placedPos.getX()
            && previousPlacementPos.getZ() == placedPos.getZ();
        boolean sameAsPlayerColumn = isNearPlayerColumn(player, placedPos);
        boolean sameColumnPlacement = sameColumnXZ || sameAsPlayerColumn;
        float yaw = player == null ? 0.0F : player.rotationYaw;
        double yawRad = Math.toRadians(yaw);
        double facingX = -Math.sin(yawRad);
        double facingZ = Math.cos(yawRad);
        double rightX = facingZ;
        double rightZ = -facingX;
        double playerForwardMotion = playerSpeedX * facingX + playerSpeedZ * facingZ;
        double playerStrafeMotion = playerSpeedX * rightX + playerSpeedZ * rightZ;

        Deque<Long> rhythmWindow = new ArrayDeque<Long>();
        if (recentIntervals != null) {
            for (Long interval : recentIntervals) {
                if (interval != null && interval.longValue() > 0L) {
                    rhythmWindow.addLast(interval);
                }
            }
        }
        if (intervalMs > 0L) {
            rhythmWindow.addLast(intervalMs);
        }
        while (rhythmWindow.size() > RHYTHM_WINDOW_SIZE) {
            rhythmWindow.removeFirst();
        }

        BlockPlacementDirection placementDirection = resolvePlacementDirection(player, placedPos, lookedAt, sameAsPlayerColumn);
        boolean outwardExtensionPlacement = placementDirection == BlockPlacementDirection.BEHIND
            || placementDirection == BlockPlacementDirection.SIDE;
        boolean isJumping = jumpKeyDown || (player != null && (!player.onGround || player.motionY > 0.08D));
        boolean isMovingBackward = backKeyDown || moveForward < -0.10F;
        boolean isStrafing = leftKeyDown || rightKeyDown || Math.abs(moveStrafe) > 0.15F;
        boolean isDiagonal = (Math.abs(moveForward) > 0.10F || forwardKeyDown || backKeyDown) && isStrafing;
        boolean sprintingActive = player != null && player.isSprinting();
        boolean forwardUnderAheadPlacement = (forwardKeyDown || moveForward > 0.35F)
            && !backKeyDown
            && (placementDirection == BlockPlacementDirection.UNDER
                || placementDirection == BlockPlacementDirection.AHEAD);
        boolean forwardRunPlacement = forwardUnderAheadPlacement
            && !isDiagonal
            && !isMovingBackward
            && !outwardExtensionPlacement
            && (playerForwardMotion >= FORWARD_MOTION_MIN
                || playerHorizontalSpeed >= FORWARD_RUN_SPEED_MIN
                || sprintingActive)
            && Math.abs(playerStrafeMotion) <= Math.max(STRAFE_DRIFT_LIMIT, playerForwardMotion * 0.50D);
        boolean staircasePlacement = verticalDelta >= 0.90D
            && !forwardUnderAheadPlacement
            && (sameColumnPlacement || horizontalDistance <= (isDiagonal ? 2.20D : 1.85D));
        boolean lowVerticalPlacement = Math.abs(verticalDelta) <= 0.10D;
        boolean movementEvent = previousPlacementPos != null
            && (horizontalDistance > 0.0D || verticalDelta > 0.0D);
        boolean jumpStateStarted = previousFeatures != null && !previousFeatures.isJumping && isJumping;
        boolean jumpKeyPressed = previousFeatures != null && !previousFeatures.jumpKeyDown && jumpKeyDown;
        boolean jumpEvent = verticalDelta > 0.0D
            || jumpStateStarted
            || jumpKeyPressed
            || (previousFeatures == null && jumpKeyDown && isJumping);
        long jumpTimestamp = jumpEvent ? timestamp : 0L;

        float pitch = player == null ? 0.0F : player.rotationPitch;
        double rhythmStdDev = computeStdDev(rhythmWindow);
        double rollingAverageInterval = computeAverage(rhythmWindow);
        double useRhythmConsistency = computeRhythmConsistency(rhythmStdDev, rollingAverageInterval, rhythmWindow.size());
        double crouchRhythmConsistency = computeCrouchRhythmConsistency(previousFeatures, crouchActive);

        return new PlacementFeatures(
            timestamp,
            placedPos,
            previousPlacementPos,
            deltaBlockX,
            deltaBlockY,
            deltaBlockZ,
            horizontalDistance,
            verticalDelta,
            playerPosX,
            playerPosY,
            playerPosZ,
            playerLastPosX,
            playerLastPosY,
            playerLastPosZ,
            playerHorizontalSpeed,
            playerForwardMotion,
            playerStrafeMotion,
            pitch,
            yaw,
            wrapDegrees(yaw - previousYaw),
            moveForward,
            moveStrafe,
            crouchActive,
            isJumping,
            jumpKeyDown,
            player != null && player.onGround,
            rightClickHeld,
            clickEdgeDetected,
            useItemActive,
            forwardKeyDown,
            backKeyDown,
            leftKeyDown,
            rightKeyDown,
            sprintingActive,
            lookedAt,
            lookedAt == null ? -1 : lookedAt.sideHit,
            lookedAt == null ? 0.0D : lookedAt.hitX,
            lookedAt == null ? 0.0D : lookedAt.hitY,
            lookedAt == null ? 0.0D : lookedAt.hitZ,
            sameColumnXZ,
            sameAsPlayerColumn,
            sameColumnPlacement,
            outwardExtensionPlacement,
            staircasePlacement,
            lowVerticalPlacement,
            forwardUnderAheadPlacement,
            forwardRunPlacement,
            placementDirection,
            intervalMs,
            movementEvent,
            jumpEvent,
            jumpTimestamp,
            isMovingBackward,
            isStrafing,
            isDiagonal,
            crouchRhythmConsistency,
            useRhythmConsistency,
            rhythmStdDev,
            rollingAverageInterval,
            rhythmWindow.size()
        );
    }

    private static boolean isNearPlayerColumn(EntityPlayerSP player, BlockPos placedPos) {
        if (player == null || placedPos == null) {
            return false;
        }

        double centerX = placedPos.getX() + 0.5D;
        double centerZ = placedPos.getZ() + 0.5D;
        return Math.abs(centerX - player.posX) <= PLAYER_COLUMN_RADIUS
            && Math.abs(centerZ - player.posZ) <= PLAYER_COLUMN_RADIUS;
    }

    private static BlockPlacementDirection resolvePlacementDirection(EntityPlayerSP player, BlockPos placedPos,
                                                                    BridgeLabDetectionEngine.RayTraceSnapshot lookedAt,
                                                                    boolean sameAsPlayerColumn) {
        if (player == null || placedPos == null) {
            return BlockPlacementDirection.UNKNOWN;
        }
        if (sameAsPlayerColumn) {
            return BlockPlacementDirection.UNDER;
        }

        double sampleX = lookedAt == null ? placedPos.getX() + 0.5D : lookedAt.hitX;
        double sampleZ = lookedAt == null ? placedPos.getZ() + 0.5D : lookedAt.hitZ;
        double offsetX = sampleX - player.posX;
        double offsetZ = sampleZ - player.posZ;
        double length = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
        if (length < 1.0E-4D) {
            return BlockPlacementDirection.UNKNOWN;
        }

        double yawRad = Math.toRadians(player.rotationYaw);
        double facingX = -Math.sin(yawRad);
        double facingZ = Math.cos(yawRad);
        double dot = (offsetX / length) * facingX + (offsetZ / length) * facingZ;

        if (dot >= DIRECTION_AHEAD_DOT) {
            return BlockPlacementDirection.AHEAD;
        }
        if (dot <= DIRECTION_BEHIND_DOT) {
            return BlockPlacementDirection.BEHIND;
        }
        return BlockPlacementDirection.SIDE;
    }

    private static double computeAverage(Deque<Long> values) {
        if (values == null || values.isEmpty()) {
            return 0.0D;
        }

        long total = 0L;
        for (Long value : values) {
            total += value.longValue();
        }
        return (double) total / (double) values.size();
    }

    private static double computeStdDev(Deque<Long> values) {
        if (values == null || values.size() < 2) {
            return 0.0D;
        }

        double average = computeAverage(values);
        double sumSquares = 0.0D;
        for (Long value : values) {
            double diff = value.longValue() - average;
            sumSquares += diff * diff;
        }
        return Math.sqrt(sumSquares / values.size());
    }

    private static double computeRhythmConsistency(double stdDev, double average, int sampleCount) {
        if (sampleCount < 2 || average <= 0.0D) {
            return sampleCount > 0 ? 0.35D : 0.0D;
        }
        return clamp01(1.0D - stdDev / Math.max(average, 1.0D));
    }

    private static double computeCrouchRhythmConsistency(PlacementFeatures previousFeatures, boolean crouchActive) {
        if (previousFeatures == null) {
            return crouchActive ? 0.55D : 0.20D;
        }
        if (previousFeatures.crouchActive != crouchActive) {
            return 1.0D;
        }
        return crouchActive ? 0.60D : 0.15D;
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static float wrapDegrees(float degrees) {
        while (degrees <= -180.0F) {
            degrees += 360.0F;
        }
        while (degrees > 180.0F) {
            degrees -= 360.0F;
        }
        return degrees;
    }

    public static final class PlacementFeatures {
        public final long timestamp;
        public final BlockPos placementPos;
        public final BlockPos previousPlacementPos;
        public final int dx;
        public final int dy;
        public final int dz;
        public final double horizontalDistance;
        public final double verticalDelta;
        public final double playerPosX;
        public final double playerPosY;
        public final double playerPosZ;
        public final double playerLastPosX;
        public final double playerLastPosY;
        public final double playerLastPosZ;
        public final double playerHorizontalSpeed;
        public final double playerForwardMotion;
        public final double playerStrafeMotion;
        public final float pitch;
        public final float yaw;
        public final float yawDelta;
        public final float moveForward;
        public final float moveStrafe;
        public final boolean crouchActive;
        public final boolean isJumping;
        public final boolean jumpKeyDown;
        public final boolean onGround;
        public final boolean rightClickHeld;
        public final boolean clickEdgeDetected;
        public final boolean useItemActive;
        public final boolean forwardKeyDown;
        public final boolean backKeyDown;
        public final boolean leftKeyDown;
        public final boolean rightKeyDown;
        public final boolean sprintingActive;
        public final BridgeLabDetectionEngine.RayTraceSnapshot lookedAt;
        public final int lookedFace;
        public final double hitX;
        public final double hitY;
        public final double hitZ;
        public final boolean sameColumnXZ;
        public final boolean sameAsPlayerColumn;
        public final boolean sameColumnPlacement;
        public final boolean outwardExtensionPlacement;
        public final boolean staircasePlacement;
        public final boolean lowVerticalPlacement;
        public final boolean forwardUnderAheadPlacement;
        public final boolean forwardRunPlacement;
        public final BlockPlacementDirection blockPlacementDirection;
        public final long intervalMs;
        public final boolean movementEvent;
        public final boolean jumpEvent;
        public final long jumpTimestamp;
        public final boolean isMovingBackward;
        public final boolean isStrafing;
        public final boolean isDiagonal;
        public final double crouchRhythmConsistency;
        public final double useRhythmConsistency;
        public final double rhythmStdDev;
        public final double rollingAverageInterval;
        public final int rhythmSampleCount;

        private PlacementFeatures(long timestamp, BlockPos placementPos, BlockPos previousPlacementPos,
                                  int dx, int dy, int dz, double horizontalDistance, double verticalDelta,
                                  double playerPosX, double playerPosY, double playerPosZ,
                                  double playerLastPosX, double playerLastPosY, double playerLastPosZ,
                                  double playerHorizontalSpeed, double playerForwardMotion, double playerStrafeMotion,
                                  float pitch, float yaw, float yawDelta,
                                  float moveForward, float moveStrafe, boolean crouchActive, boolean isJumping,
                                  boolean jumpKeyDown, boolean onGround, boolean rightClickHeld,
                                  boolean clickEdgeDetected, boolean useItemActive, boolean forwardKeyDown,
                                  boolean backKeyDown, boolean leftKeyDown, boolean rightKeyDown,
                                  boolean sprintingActive,
                                  BridgeLabDetectionEngine.RayTraceSnapshot lookedAt,
                                  int lookedFace, double hitX, double hitY, double hitZ, boolean sameColumnXZ,
                                  boolean sameAsPlayerColumn, boolean sameColumnPlacement,
                                  boolean outwardExtensionPlacement, boolean staircasePlacement,
                                  boolean lowVerticalPlacement, boolean forwardUnderAheadPlacement,
                                  boolean forwardRunPlacement,
                                  BlockPlacementDirection blockPlacementDirection, long intervalMs,
                                  boolean movementEvent, boolean jumpEvent, long jumpTimestamp,
                                  boolean isMovingBackward, boolean isStrafing, boolean isDiagonal,
                                  double crouchRhythmConsistency, double useRhythmConsistency, double rhythmStdDev,
                                  double rollingAverageInterval, int rhythmSampleCount) {
            this.timestamp = timestamp;
            this.placementPos = placementPos;
            this.previousPlacementPos = previousPlacementPos;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.horizontalDistance = horizontalDistance;
            this.verticalDelta = verticalDelta;
            this.playerPosX = playerPosX;
            this.playerPosY = playerPosY;
            this.playerPosZ = playerPosZ;
            this.playerLastPosX = playerLastPosX;
            this.playerLastPosY = playerLastPosY;
            this.playerLastPosZ = playerLastPosZ;
            this.playerHorizontalSpeed = playerHorizontalSpeed;
            this.playerForwardMotion = playerForwardMotion;
            this.playerStrafeMotion = playerStrafeMotion;
            this.pitch = pitch;
            this.yaw = yaw;
            this.yawDelta = yawDelta;
            this.moveForward = moveForward;
            this.moveStrafe = moveStrafe;
            this.crouchActive = crouchActive;
            this.isJumping = isJumping;
            this.jumpKeyDown = jumpKeyDown;
            this.onGround = onGround;
            this.rightClickHeld = rightClickHeld;
            this.clickEdgeDetected = clickEdgeDetected;
            this.useItemActive = useItemActive;
            this.forwardKeyDown = forwardKeyDown;
            this.backKeyDown = backKeyDown;
            this.leftKeyDown = leftKeyDown;
            this.rightKeyDown = rightKeyDown;
            this.sprintingActive = sprintingActive;
            this.lookedAt = lookedAt;
            this.lookedFace = lookedFace;
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
            this.sameColumnXZ = sameColumnXZ;
            this.sameAsPlayerColumn = sameAsPlayerColumn;
            this.sameColumnPlacement = sameColumnPlacement;
            this.outwardExtensionPlacement = outwardExtensionPlacement;
            this.staircasePlacement = staircasePlacement;
            this.lowVerticalPlacement = lowVerticalPlacement;
            this.forwardUnderAheadPlacement = forwardUnderAheadPlacement;
            this.forwardRunPlacement = forwardRunPlacement;
            this.blockPlacementDirection = blockPlacementDirection;
            this.intervalMs = intervalMs;
            this.movementEvent = movementEvent;
            this.jumpEvent = jumpEvent;
            this.jumpTimestamp = jumpTimestamp;
            this.isMovingBackward = isMovingBackward;
            this.isStrafing = isStrafing;
            this.isDiagonal = isDiagonal;
            this.crouchRhythmConsistency = crouchRhythmConsistency;
            this.useRhythmConsistency = useRhythmConsistency;
            this.rhythmStdDev = rhythmStdDev;
            this.rollingAverageInterval = rollingAverageInterval;
            this.rhythmSampleCount = rhythmSampleCount;
        }
    }
}
