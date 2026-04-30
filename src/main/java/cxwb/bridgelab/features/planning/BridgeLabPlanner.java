package cxwb.bridgelab.features.planning;

import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.BridgingState;
import cxwb.bridgelab.features.detection.PatternWindow.Snapshot;
import cxwb.bridgelab.features.detection.PlacementFeatureExtractor.PlacementFeatures;
import cxwb.bridgelab.features.detection.SpeedBridgePatternMatcher;
import cxwb.bridgelab.features.detection.SpeedBridgePatterns;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builds lightweight next-placement coaching plans from real movement context.
 * Fixed: Stable ghost blocks with proper placement logic for all cases.
 */
public final class BridgeLabPlanner {

    public enum CoachPattern {
        NONE("No guide"),
        SPEED_FORWARD("Speed Forward"),
        SPEED_BACKWARD("Speed Backward"),
        SPEED_LEFT("Speed Left"),
        SPEED_RIGHT("Speed Right"),
        SPEED_FORWARD_JUMP("Speed Forward Jump"),
        SPEED_BACKWARD_JUMP("Speed Backward Jump"),
        SPEED_LEFT_JUMP("Speed Left Jump"),
        SPEED_RIGHT_JUMP("Speed Right Jump"),
        SPEED_DIAGONAL_FORWARD_LEFT("Diagonal Forward Left"),
        SPEED_DIAGONAL_FORWARD_RIGHT("Diagonal Forward Right"),
        SPEED_DIAGONAL_BACK_LEFT("Diagonal Back Left"),
        SPEED_DIAGONAL_BACK_RIGHT("Diagonal Back Right"),
        SPEED_DIAGONAL_FORWARD_LEFT_JUMP("Diagonal Forward Left Jump"),
        SPEED_DIAGONAL_FORWARD_RIGHT_JUMP("Diagonal Forward Right Jump"),
        SPEED_DIAGONAL_BACK_LEFT_JUMP("Diagonal Back Left Jump"),
        SPEED_DIAGONAL_BACK_RIGHT_JUMP("Diagonal Back Right Jump"),
        SPEED_CONTINUE("Outward Continue"),
        ONE_STACK_STAIRCASE("One-Stack Staircase"),
        TWO_HORIZONTAL_ONE_UP("2 Flat, 1 Up"),
        THREE_HORIZONTAL_ONE_UP("3 Flat, 1 Up"),
        STACK_UP("Stack Up"),
        ONE_STACK_UP_STRAIGHT("One-Stack Up Straight"),
        DIAGONAL_ONE_STACK_A("Diagonal One-Stack A"),
        DIAGONAL_ONE_STACK_B("Diagonal One-Stack B"),
        SPEED_BRIDGE_JUMP("Speed Bridge with Jump"),
        DIAGONAL_SPEED_BRIDGE_A("Diagonal Speed Bridge A"),
        DIAGONAL_SPEED_BRIDGE_B("Diagonal Speed Bridge B");

        private final String displayName;

        CoachPattern(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public static final class CoachPlan {
        public final CoachPattern pattern;
        public final List<BlockPos> ghostPositions; // List of all ghost blocks
        public final int stepX;
        public final int stepY;
        public final int stepZ;
        public final boolean exactTarget;
        public final String summary;
        private final long planTime; // For stability tracking

        private CoachPlan(CoachPattern pattern, List<BlockPos> ghostPositions,
                          int stepX, int stepY, int stepZ,
                          boolean exactTarget, String summary, long planTime) {
            this.pattern = pattern;
            this.ghostPositions = ghostPositions != null ? ghostPositions : Collections.<BlockPos>emptyList();
            this.stepX = stepX;
            this.stepY = stepY;
            this.stepZ = stepZ;
            this.exactTarget = exactTarget;
            this.summary = summary == null ? "" : summary;
            this.planTime = planTime;
        }

        public static CoachPlan none(String summary) {
            return new CoachPlan(CoachPattern.NONE, null, 0, 0, 0, false, summary, System.currentTimeMillis());
        }

        public boolean isActive() {
            return !ghostPositions.isEmpty() && pattern != CoachPattern.NONE;
        }

        /**
         * Get the number of ghost blocks in this plan.
         */
        public int getGhostCount() {
            return ghostPositions.size();
        }

        /**
         * Get the first ghost block (primary target).
         */
        public BlockPos getPrimaryGhost() {
            return ghostPositions.isEmpty() ? null : ghostPositions.get(0);
        }
    }

    // FIXED: Hard pattern locking - only one pattern active at any time
    private CoachPattern activePattern; // The single active pattern
    private long activePatternTime; // When pattern was committed

    private int lastStepX;
    private int lastStepZ;
    private CoachPlan lastValidPlan;
    private long lastPlanTime;
    private static final long PERSISTENCE_WINDOW_MS = 250L; // 250ms minimum persistence

    // FIXED: State machine and direction locking fields
    private CoachPattern lastCommittedPattern;
    private long lastPatternCommitTime;
    private int lockedForwardX;
    private int lockedForwardZ;
    private int lockedSideX;
    private int lockedSideZ;
    private long directionLockTime;
    private int variantChangeCount;
    private static final long COMMIT_THRESHOLD_MS = 300L; // 300ms commit window
    private static final int VARIANT_CHANGE_CONFIRMATIONS = 3; // 3 confirmations for variant change

    public CoachPlan buildPlan(BridgingState state, PlacementFeatures features, Snapshot snapshot,
                               BlockPos lastPlacedPos, EntityPlayerSP player, int faceHit,
                               SpeedBridgePatternMatcher.SpeedBridgeMatch speedBridgeMatch) {
        long currentTime = System.currentTimeMillis();

        if (player == null) {
            return createOrPersistNone("Player not available.", currentTime);
        }

        if (lastPlacedPos == null || features == null) {
            return createOrPersistNone("Place a few blocks to start the coach.", currentTime);
        }

        if (speedBridgeMatch != null) {
            return buildExactSpeedBridgePlan(lastPlacedPos, speedBridgeMatch, currentTime);
        }

        // Use lastPlacedPos as the anchor for ghost positions (the most recently placed real block)
        BlockPos playerPos = lastPlacedPos;

        // Detect pattern based on state and features
        CoachPattern detectedPattern = detectPattern(state, features, snapshot);

        // State machine: commit or persist pattern
        CoachPlan resultPlan = handlePatternState(detectedPattern, state, features, snapshot, playerPos, currentTime, faceHit);

        // Store valid plan for persistence
        if (resultPlan != null && resultPlan.isActive()) {
            lastValidPlan = resultPlan;
            lastPlanTime = currentTime;

            // FIXED: Update legacy step tracking
            lastStepX = resultPlan.stepX;
            lastStepZ = resultPlan.stepZ;
        }

        return resultPlan;
    }

    /**
     * Detect the pattern based on state and features.
     * FIXED: Patterns can now be detected based on features even when state is IDLE.
     */
    private CoachPattern detectPattern(BridgingState state, PlacementFeatures features, Snapshot snapshot) {
        // FIXED: Removed IDLE state check that was blocking pattern detection
        // Patterns can now be detected based on features even when state is IDLE

        // PATTERN 1: STACK UP - pure vertical stacking
        if (features.horizontalDistance < 0.2D && features.verticalDelta >= 0.9D) {
            return CoachPattern.STACK_UP;
        }

        boolean isDiagonal = isDiagonalPattern(features);

        // STACK UP pattern
        if (state == BridgingState.STACK_UP) {
            // PATTERN 2: STACK UP
            return CoachPattern.STACK_UP;
        }

        // ONE STACK patterns
        if (state == BridgingState.ONE_STACK) {
            if (isDiagonal) {
                // PATTERN 4 or 5: DIAGONAL ONE STACK
                int variant = detectDiagonalVariant(features, null);
                return (variant > 0) ? CoachPattern.DIAGONAL_ONE_STACK_A : CoachPattern.DIAGONAL_ONE_STACK_B;
            } else {
                // PATTERN 3: ONE STACK UP STRAIGHT
                return CoachPattern.ONE_STACK_UP_STRAIGHT;
            }
        }

        return CoachPattern.NONE;
    }

    /**
     * Handle pattern state machine (commitment and persistence).
     * FIXED: Hard pattern locking - only one pattern active at any time.
     */
    private CoachPlan handlePatternState(CoachPattern detectedPattern, BridgingState state,
                                         PlacementFeatures features, Snapshot snapshot,
                                         BlockPos playerPos, long currentTime, int faceHit) {
        // FIXED: Hard pattern locking - check if pattern changed
        boolean patternChanged = (activePattern != null && detectedPattern != activePattern);

        // No pattern detected
        if (detectedPattern == CoachPattern.NONE) {
            // Check if we should persist last valid plan
            if (lastValidPlan != null
                && lastValidPlan.isActive()
                && (currentTime - lastPlanTime) < PERSISTENCE_WINDOW_MS) {
                // Ambiguous frame - persist last valid pattern
                return lastValidPlan;
            }
            // Clear pattern if persistence window expired
            if ((currentTime - lastPlanTime) >= PERSISTENCE_WINDOW_MS) {
                activePattern = null;
                lastCommittedPattern = null;
                lastValidPlan = null;
            }
            return createOrPersistNone("Wait for rhythm to lock in.", currentTime);
        }

        // New pattern detected
        if (activePattern == null) {
            // First pattern - commit immediately
            activePattern = detectedPattern;
            activePatternTime = currentTime;
            lockDirection(features, faceHit);
            return buildGhostSet(detectedPattern, playerPos, lockedForwardX, lockedForwardZ,
                                lockedSideX, lockedSideZ, currentTime);
        }

        // Check if pattern changed
        if (patternChanged) {
            // Check if patterns are in same family (compatible for quick transition)
            boolean isCompatible = isPatternCompatible(detectedPattern, activePattern);

            if (isCompatible) {
                // Compatible pattern family - quick transition allowed
                // Check if we're still in commit window
                if ((currentTime - activePatternTime) < COMMIT_THRESHOLD_MS) {
                    // Still in commit window - don't switch yet
                    return buildGhostSet(activePattern, playerPos, lockedForwardX, lockedForwardZ,
                                        lockedSideX, lockedSideZ, currentTime);
                }

                // Commit window passed - check for diagonal variant change
                if (isDiagonalPattern(features)) {
                    int newSideX = (features.dx > 0.3D && features.dz > 0.3D) ? -1 :
                                   (features.dx > 0.3D && features.dz < -0.3D) ? 1 :
                                   (features.dx < -0.3D && features.dz > 0.3D) ? 1 : -1;
                    int newSideZ = (features.dx > 0.3D && features.dz > 0.3D) ? 1 :
                                   (features.dx > 0.3D && features.dz < -0.3D) ? -1 :
                                   (features.dx < -0.3D && features.dz > 0.3D) ? -1 : 1;

                    if (shouldUpdateVariant(newSideX, newSideZ)) {
                        // Variant confirmed - switch
                        activePattern = detectedPattern;
                        activePatternTime = currentTime;
                        lockDirection(features, faceHit);
                    }
                } else {
                    // Different pattern family - switch
                    activePattern = detectedPattern;
                    activePatternTime = currentTime;
                    lockDirection(features, faceHit);
                }
            } else {
                // Incompatible pattern - switch immediately
                activePattern = detectedPattern;
                activePatternTime = currentTime;
                lockDirection(features, faceHit);
            }
        }

        // Build ghost set for committed pattern
        return buildGhostSet(activePattern, playerPos, lockedForwardX, lockedForwardZ,
                            lockedSideX, lockedSideZ, currentTime);
    }

    private CoachPlan buildExactSpeedBridgePlan(BlockPos anchor,
                                                SpeedBridgePatternMatcher.SpeedBridgeMatch speedBridgeMatch,
                                                long currentTime) {
        return buildGuidedSpeedPlan(anchor, speedBridgeMatch == null ? null : speedBridgeMatch.pattern,
            currentTime, speedBridgeMatch == null ? "Speed bridge preview unavailable."
                : speedBridgeMatch.pattern.getDisplayName() + ": exact dataset preview.");
    }

    public CoachPlan buildGuidedSpeedPlan(BlockPos anchor, SpeedBridgePatterns.Pattern pattern,
                                          long currentTime, String summary) {
        if (anchor == null || pattern == null) {
            return CoachPlan.none(summary == null ? "Guided speed preview unavailable." : summary);
        }

        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        for (SpeedBridgePatterns.BlockOffset offset : pattern.ghostOffsets) {
            ghosts.add(offset.applyTo(anchor));
        }

        return new CoachPlan(
            mapExactSpeedPattern(pattern),
            ghosts,
            pattern.stepDx,
            pattern.stepDy,
            pattern.stepDz,
            true,
            summary == null ? pattern.getDisplayName() + ": dataset preview." : summary,
            currentTime
        );
    }

    public CoachPlan buildGuidedPreviewPlan(List<BlockPos> ghosts,
                                            SpeedBridgePatterns.Direction direction,
                                            boolean jumpSelected,
                                            long currentTime,
                                            String summary) {
        if (ghosts == null || ghosts.isEmpty() || direction == null) {
            return CoachPlan.none(summary == null ? "Guided speed preview unavailable." : summary);
        }

        return new CoachPlan(
            mapGuidedDirectionPattern(direction, jumpSelected),
            new ArrayList<BlockPos>(ghosts),
            direction.getStepDx(),
            direction.getStepDy(),
            direction.getStepDz(),
            true,
            summary == null ? "Guided speed preview locked." : summary,
            currentTime
        );
    }

    private CoachPattern mapGuidedDirectionPattern(SpeedBridgePatterns.Direction direction, boolean jumpSelected) {
        if (direction == null) {
            return CoachPattern.NONE;
        }

        switch (direction) {
            case FORWARD:
                return jumpSelected ? CoachPattern.SPEED_FORWARD_JUMP : CoachPattern.SPEED_FORWARD;
            case BACKWARD:
                return jumpSelected ? CoachPattern.SPEED_BACKWARD_JUMP : CoachPattern.SPEED_BACKWARD;
            case LEFT:
                return jumpSelected ? CoachPattern.SPEED_LEFT_JUMP : CoachPattern.SPEED_LEFT;
            case RIGHT:
                return jumpSelected ? CoachPattern.SPEED_RIGHT_JUMP : CoachPattern.SPEED_RIGHT;
            case DIAGONAL_FORWARD_LEFT:
                return jumpSelected ? CoachPattern.SPEED_DIAGONAL_FORWARD_LEFT_JUMP : CoachPattern.SPEED_DIAGONAL_FORWARD_LEFT;
            case DIAGONAL_FORWARD_RIGHT:
                return jumpSelected ? CoachPattern.SPEED_DIAGONAL_FORWARD_RIGHT_JUMP : CoachPattern.SPEED_DIAGONAL_FORWARD_RIGHT;
            case DIAGONAL_BACK_LEFT:
                return jumpSelected ? CoachPattern.SPEED_DIAGONAL_BACK_LEFT_JUMP : CoachPattern.SPEED_DIAGONAL_BACK_LEFT;
            case DIAGONAL_BACK_RIGHT:
                return jumpSelected ? CoachPattern.SPEED_DIAGONAL_BACK_RIGHT_JUMP : CoachPattern.SPEED_DIAGONAL_BACK_RIGHT;
            default:
                return CoachPattern.NONE;
        }
    }

    private CoachPattern mapExactSpeedPattern(SpeedBridgePatterns.Pattern pattern) {
        if (pattern == null) {
            return CoachPattern.NONE;
        }

        switch (pattern.direction) {
            case FORWARD:
                return pattern.isJump ? CoachPattern.SPEED_FORWARD_JUMP : CoachPattern.SPEED_FORWARD;
            case BACKWARD:
                return pattern.isJump ? CoachPattern.SPEED_BACKWARD_JUMP : CoachPattern.SPEED_BACKWARD;
            case LEFT:
                return pattern.isJump ? CoachPattern.SPEED_LEFT_JUMP : CoachPattern.SPEED_LEFT;
            case RIGHT:
                return pattern.isJump ? CoachPattern.SPEED_RIGHT_JUMP : CoachPattern.SPEED_RIGHT;
            case DIAGONAL_FORWARD_LEFT:
                return pattern.isJump ? CoachPattern.SPEED_DIAGONAL_FORWARD_LEFT_JUMP : CoachPattern.SPEED_DIAGONAL_FORWARD_LEFT;
            case DIAGONAL_FORWARD_RIGHT:
                return pattern.isJump ? CoachPattern.SPEED_DIAGONAL_FORWARD_RIGHT_JUMP : CoachPattern.SPEED_DIAGONAL_FORWARD_RIGHT;
            case DIAGONAL_BACK_LEFT:
                return pattern.isJump ? CoachPattern.SPEED_DIAGONAL_BACK_LEFT_JUMP : CoachPattern.SPEED_DIAGONAL_BACK_LEFT;
            case DIAGONAL_BACK_RIGHT:
                return pattern.isJump ? CoachPattern.SPEED_DIAGONAL_BACK_RIGHT_JUMP : CoachPattern.SPEED_DIAGONAL_BACK_RIGHT;
            default:
                return CoachPattern.NONE;
        }
    }

    /**
     * Build the appropriate ghost set based on pattern type.
     * FIXED: Exact ghost generation - no variation between patterns.
     */
    private CoachPlan buildGhostSet(CoachPattern pattern, BlockPos playerPos,
                                     int forwardX, int forwardZ, int sideX, int sideZ,
                                     long currentTime) {
        switch (pattern) {
            case STACK_UP:
                return buildStackUpGhosts(playerPos, currentTime);

            case ONE_STACK_UP_STRAIGHT:
                return buildOneStackUpStraightGhosts(playerPos, forwardX, forwardZ, currentTime);

            case DIAGONAL_ONE_STACK_A:
            case DIAGONAL_ONE_STACK_B:
                return buildDiagonalOneStackGhosts(playerPos, forwardX, forwardZ, sideX, sideZ,
                                                  pattern, currentTime);

            case SPEED_CONTINUE:
                return buildSpeedBridgeGhosts(playerPos, forwardX, forwardZ, currentTime);

            case SPEED_BRIDGE_JUMP:
                return buildSpeedBridgeWithJumpGhosts(playerPos, forwardX, forwardZ, currentTime);

            case DIAGONAL_SPEED_BRIDGE_A:
            case DIAGONAL_SPEED_BRIDGE_B:
                return buildDiagonalSpeedBridgeGhosts(playerPos, forwardX, forwardZ, sideX, sideZ,
                                                    pattern, currentTime);

            default:
                return CoachPlan.none("No pattern detected.");
        }
    }

    /**
     * Create a NONE plan or persist the last valid plan within the persistence window.
     * This prevents ghost blocks from disappearing too quickly.
     */
    private CoachPlan createOrPersistNone(String reason, long currentTime) {
        if (lastValidPlan != null
                && lastValidPlan.isActive()
                && (currentTime - lastPlanTime) < PERSISTENCE_WINDOW_MS) {
            // Return the last valid plan to prevent flickering
            return lastValidPlan;
        }
        // Clear the last valid plan if persistence window expired
        if ((currentTime - lastPlanTime) >= PERSISTENCE_WINDOW_MS) {
            lastValidPlan = null;
        }
        lastPlanTime = currentTime;
        return CoachPlan.none(reason);
    }

    /**
     * Derive direction from raycast face hit.
     * FIXED: SIDE faces (2-5) provide horizontal direction, TOP/BOTTOM (0-1) are ignored.
     * 
     * @param faceHit Face index: 0=BOTTOM, 1=TOP, 2=NORTH, 3=SOUTH, 4=WEST, 5=EAST
     * @return [dx, dz] array for SIDE faces, null for TOP/BOTTOM or invalid
     */
    private int[] deriveDirectionFromFace(int faceHit) {
        // Ignore TOP and BOTTOM faces
        if (faceHit == 0 || faceHit == 1) {
            return null;
        }

        // SIDE faces: derive dx/dz
        switch (faceHit) {
            case 2: // NORTH -> dz = -1
                return new int[] {0, -1};
            case 3: // SOUTH -> dz = +1
                return new int[] {0, 1};
            case 4: // WEST -> dx = -1
                return new int[] {-1, 0};
            case 5: // EAST -> dx = +1
                return new int[] {1, 0};
            default:
                return null;
        }
    }

    /**
     * Detect pattern family (straight vs diagonal).
     */
    private boolean isDiagonalPattern(PlacementFeatures features) {
        if (features == null) {
            return false;
        }
        return features.isDiagonal;
    }

    /**
     * Detect diagonal variant (A vs B) based on strafe direction.
     * FIXED: Exact diagonal detection - no fallback to dx/dz.
     * Variant A: right strafing (positive side)
     * Variant B: left strafing (negative side)
     */
    private int detectDiagonalVariant(PlacementFeatures features, PlacementFeatures lastFeatures) {
        if (features == null) {
            return 0; // No variant
        }

        // FIXED: Use strafe motion to determine side direction (exact diagonal detection)
        // Right strafe (positive strafe) = Variant A
        // Left strafe (negative strafe) = Variant B
        if (features.moveStrafe > 0.15F) {
            return 1; // Variant A (right strafe)
        } else if (features.moveStrafe < -0.15F) {
            return -1; // Variant B (left strafe)
        }

        // FIXED: Removed fallback to dx/dz when strafe is weak
        // Diagonal is determined by isDiagonalPattern() only
        return 0;
    }

    /**
     * Detect if jump mutation is active for speed bridge.
     */
    private boolean detectJumpMutation(BridgingState state, PlacementFeatures features, Snapshot snapshot) {
        if (state != BridgingState.SPEED_BRIDGE || features == null) {
            return false;
        }

        // Jump is detected if:
        // 1. Player is jumping (jump key active or vertical movement)
        // 2. Pattern has been active for enough samples
        return (features.jumpKeyDown || features.verticalDelta > 0.1D)
            && (snapshot != null && snapshot.sampleCount >= 3);
    }

    /**
     * Transform local coordinates to world coordinates.
     * FIXED: Origin consistency - always use playerPos as anchor.
     * World = P + (lx * S + lz * F) + (ly * U)
     */
    private BlockPos transformLocalToWorld(int lx, int ly, int lz,
                                          BlockPos playerPos,
                                          int forwardX, int forwardZ,
                                          int sideX, int sideZ) {
        int worldX = playerPos.getX() + (lx * sideX + lz * forwardX);
        int worldY = playerPos.getY() + ly;
        int worldZ = playerPos.getZ() + (lx * sideZ + lz * forwardZ);
        return new BlockPos(worldX, worldY, worldZ);
    }

    /**
     * Check if two patterns are in the same family (compatible for persistence).
     */
    private boolean isPatternCompatible(CoachPattern pattern1, CoachPattern pattern2) {
        if (pattern1 == null || pattern2 == null) {
            return false;
        }

        // IDLE is not compatible with anything
        if (pattern1 == CoachPattern.NONE || pattern2 == CoachPattern.NONE) {
            return false;
        }

        // Same pattern is always compatible
        if (pattern1 == pattern2) {
            return true;
        }

        // Diagonal variants are compatible with each other
        if ((pattern1 == CoachPattern.DIAGONAL_ONE_STACK_A && pattern2 == CoachPattern.DIAGONAL_ONE_STACK_B) ||
            (pattern1 == CoachPattern.DIAGONAL_ONE_STACK_B && pattern2 == CoachPattern.DIAGONAL_ONE_STACK_A)) {
            return true;
        }

        if ((pattern1 == CoachPattern.DIAGONAL_SPEED_BRIDGE_A && pattern2 == CoachPattern.DIAGONAL_SPEED_BRIDGE_B) ||
            (pattern1 == CoachPattern.DIAGONAL_SPEED_BRIDGE_B && pattern2 == CoachPattern.DIAGONAL_SPEED_BRIDGE_B)) {
            return true;
        }

        // Speed bridge and speed bridge with jump are compatible
        if ((pattern1 == CoachPattern.SPEED_CONTINUE && pattern2 == CoachPattern.SPEED_BRIDGE_JUMP) ||
            (pattern1 == CoachPattern.SPEED_BRIDGE_JUMP && pattern2 == CoachPattern.SPEED_CONTINUE)) {
            return true;
        }

        return false;
    }

    /**
     * Lock forward and side directions based on current features.
     * FIXED: Direction vector normalization - snap to grid.
     */
    private void lockDirection(PlacementFeatures features, int faceHit) {
        if (features == null) {
            return;
        }

        // FIXED: Normalize direction vectors to grid-aligned values
        // Determine forward direction F: snap to {-1, 0, 1}
        lockedForwardX = (features.dx > 0.2D) ? 1 : (features.dx < -0.2D) ? -1 : 0;
        lockedForwardZ = (features.dz > 0.2D) ? 1 : (features.dz < -0.2D) ? -1 : 0;

        // FIXED: Fallback to faceHit only if horizontal motion is too low
        if (lockedForwardX == 0 && lockedForwardZ == 0) {
            int[] direction = deriveDirectionFromFace(faceHit);
            if (direction != null) {
                lockedForwardX = direction[0];
                lockedForwardZ = direction[1];
            }
        }

        // Determine side direction S (perpendicular to F)
        if (lockedForwardX != 0 && lockedForwardZ != 0) {
            // Diagonal pattern - S is perpendicular to F
            // For F = (dx, 0, dz), S = (-dz, 0, dx) or (dz, 0, -dx)
            // We use the perpendicular: S = (-lockedForwardZ, 0, lockedForwardX)
            lockedSideX = -lockedForwardZ;
            lockedSideZ = lockedForwardX;
        } else if (lockedForwardX != 0) {
            // Moving in X direction, S is in Z direction
            lockedSideX = 0;
            lockedSideZ = 1;
        } else {
            // Moving in Z direction, S is in X direction
            lockedSideX = 1;
            lockedSideZ = 0;
        }

        directionLockTime = System.currentTimeMillis();
        variantChangeCount = 0;
    }

    /**
     * Check if variant change should be allowed (hysteresis).
     */
    private boolean shouldUpdateVariant(int newSideX, int newSideZ) {
        if (newSideX == lockedSideX && newSideZ == lockedSideZ) {
            // Same variant - reset change counter
            variantChangeCount = 0;
            return false;
        }

        // Different variant - accumulate evidence
        variantChangeCount++;
        return variantChangeCount >= VARIANT_CHANGE_CONFIRMATIONS;
    }

    /**
     * Build ghost set for STACK UP pattern (Pattern 2).
     * FIXED: Exact ghost generation - always 1 ghost.
     * Local coordinates: (0, +1, 0)
     * Ghosts: 1
     */
    private CoachPlan buildStackUpGhosts(BlockPos playerPos, long currentTime) {
        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        ghosts.add(new BlockPos(playerPos.getX(), playerPos.getY() + 1, playerPos.getZ()));
        return new CoachPlan(CoachPattern.STACK_UP, ghosts,
                           0, 1, 0, true,
                           "Stack up: place block above current column.", currentTime);
    }

    /**
     * Build ghost set for ONE STACK UP STRAIGHT pattern (Pattern 3).
     * FIXED: Exact ghost generation - always 2 ghosts.
     * Local coordinates: (0, 0, +1), (0, 0, +1)
     * Ghosts: 2
     */
    private CoachPlan buildOneStackUpStraightGhosts(BlockPos playerPos,
                                                    int forwardX, int forwardZ,
                                                    long currentTime) {
        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        ghosts.add(transformLocalToWorld(0, 0, 1, playerPos, forwardX, forwardZ, 0, 0));
        ghosts.add(transformLocalToWorld(0, 1, 1, playerPos, forwardX, forwardZ, 0, 0));
        return new CoachPlan(CoachPattern.ONE_STACK_UP_STRAIGHT, ghosts,
                           forwardX, 1, forwardZ, true,
                           "One stack up straight: two-block staircase.", currentTime);
    }

    /**
     * Build ghost set for DIAGONAL ONE STACK patterns (Patterns 4 & 5).
     * FIXED: Exact ghost generation - always 3 ghosts.
     * Local coordinates: F+S, F+S+U, F
     * Ghosts: 3
     */
    private CoachPlan buildDiagonalOneStackGhosts(BlockPos playerPos,
                                                   int forwardX, int forwardZ,
                                                   int sideX, int sideZ,
                                                   CoachPattern pattern,
                                                   long currentTime) {
        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        ghosts.add(transformLocalToWorld(1, 0, 1, playerPos, forwardX, forwardZ, sideX, sideZ));
        ghosts.add(transformLocalToWorld(1, 1, 1, playerPos, forwardX, forwardZ, sideX, sideZ));
        ghosts.add(transformLocalToWorld(0, 0, 1, playerPos, forwardX, forwardZ, sideX, sideZ));
        return new CoachPlan(pattern, ghosts,
                           forwardX, 1, forwardZ, true,
                           pattern == CoachPattern.DIAGONAL_ONE_STACK_A
                               ? "Diagonal one-stack A: three-block L-shape."
                               : "Diagonal one-stack B: three-block L-shape.", currentTime);
    }

    /**
     * Build ghost set for SPEED BRIDGE pattern (Pattern 6).
     * FIXED: Exact ghost generation - always 1 ghost.
     * Local coordinates: F
     * Ghosts: 1
     */
    private CoachPlan buildSpeedBridgeGhosts(BlockPos playerPos,
                                             int forwardX, int forwardZ,
                                             long currentTime) {
        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        ghosts.add(transformLocalToWorld(0, 0, 1, playerPos, forwardX, forwardZ, 0, 0));
        return new CoachPlan(CoachPattern.SPEED_CONTINUE, ghosts,
                           forwardX, 0, forwardZ, true,
                           "Speed bridge: one block forward.", currentTime);
    }

    /**
     * Build ghost set for SPEED BRIDGE WITH JUMP pattern (Pattern 7).
     * FIXED: Exact ghost generation - always 3 ghosts.
     * Local coordinates: F, 2F, 3F
     * Ghosts: 3
     */
    private CoachPlan buildSpeedBridgeWithJumpGhosts(BlockPos playerPos,
                                                    int forwardX, int forwardZ,
                                                    long currentTime) {
        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        ghosts.add(transformLocalToWorld(0, 0, 1, playerPos, forwardX, forwardZ, 0, 0));
        ghosts.add(transformLocalToWorld(0, 0, 2, playerPos, forwardX, forwardZ, 0, 0));
        ghosts.add(transformLocalToWorld(0, 0, 3, playerPos, forwardX, forwardZ, 0, 0));
        return new CoachPlan(CoachPattern.SPEED_BRIDGE_JUMP, ghosts,
                           forwardX, 0, forwardZ, true,
                           "Speed bridge with jump: three-block preview.", currentTime);
    }

    /**
     * Build ghost set for DIAGONAL SPEED BRIDGE patterns (Patterns 8 & 9).
     * FIXED: Exact ghost generation - always 3 ghosts.
     * Local coordinates: F+S, 2F+2S, 3F+3S
     * Ghosts: 3
     */
    private CoachPlan buildDiagonalSpeedBridgeGhosts(BlockPos playerPos,
                                                   int forwardX, int forwardZ,
                                                   int sideX, int sideZ,
                                                   CoachPattern pattern,
                                                   long currentTime) {
        List<BlockPos> ghosts = new ArrayList<BlockPos>();
        ghosts.add(transformLocalToWorld(1, 0, 1, playerPos, forwardX, forwardZ, sideX, sideZ));
        ghosts.add(transformLocalToWorld(2, 0, 2, playerPos, forwardX, forwardZ, sideX, sideZ));
        ghosts.add(transformLocalToWorld(3, 0, 3, playerPos, forwardX, forwardZ, sideX, sideZ));
        return new CoachPlan(pattern, ghosts,
                           forwardX, 0, forwardZ, true,
                           pattern == CoachPattern.DIAGONAL_SPEED_BRIDGE_A
                               ? "Diagonal speed bridge A: three-block diagonal."
                               : "Diagonal speed bridge B: three-block diagonal.", currentTime);
    }

    /**
     * Reset all planner state.
     * FIXED: Clear active pattern on reset.
     */
    public void reset() {
        lastStepX = 0;
        lastStepZ = 0;
        lastValidPlan = null;
        lastPlanTime = 0;

        // FIXED: Clear active pattern and timing
        activePattern = null;
        activePatternTime = 0;

        lastCommittedPattern = null;
        lastPatternCommitTime = 0;
        lockedForwardX = 0;
        lockedForwardZ = 0;
        lockedSideX = 0;
        lockedSideZ = 0;
        directionLockTime = 0;
        variantChangeCount = 0;
    }
}
