package cxwb.bridgelab.features.detection;

import net.minecraft.util.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Explicit speed-bridge pattern library generated from
 * development/blockbench/speedbridging/project/speed-bridging-final.bbmodel.
 */
public final class SpeedBridgePatterns {

    public enum Direction {
        FORWARD("forward", "Forward", 0, 0, 1),
        BACKWARD("backward", "Backward", 0, 0, -1),
        LEFT("left", "Left", -1, 0, 0),
        RIGHT("right", "Right", 1, 0, 0),
        DIAGONAL_FORWARD_LEFT("diagonal_forward_left", "Diagonal Forward Left", -1, 0, 1),
        DIAGONAL_FORWARD_RIGHT("diagonal_forward_right", "Diagonal Forward Right", 1, 0, 1),
        DIAGONAL_BACK_LEFT("diagonal_back_left", "Diagonal Back Left", -1, 0, -1),
        DIAGONAL_BACK_RIGHT("diagonal_back_right", "Diagonal Back Right", 1, 0, -1);

        private final String id;
        private final String displayName;
        private final int stepDx;
        private final int stepDy;
        private final int stepDz;

        Direction(String id, String displayName, int stepDx, int stepDy, int stepDz) {
            this.id = id;
            this.displayName = displayName;
            this.stepDx = stepDx;
            this.stepDy = stepDy;
            this.stepDz = stepDz;
        }

        public String getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public int getStepDx() {
            return stepDx;
        }

        public int getStepDy() {
            return stepDy;
        }

        public int getStepDz() {
            return stepDz;
        }

        public boolean isDiagonal() {
            return stepDx != 0 && stepDz != 0;
        }

        public static Direction fromStep(int dx, int dz) {
            if (dx == 0 && dz > 0) {
                return FORWARD;
            }
            if (dx == 0 && dz < 0) {
                return BACKWARD;
            }
            if (dx > 0 && dz == 0) {
                return RIGHT;
            }
            if (dx < 0 && dz == 0) {
                return LEFT;
            }
            if (dx > 0 && dz > 0) {
                return DIAGONAL_FORWARD_RIGHT;
            }
            if (dx < 0 && dz > 0) {
                return DIAGONAL_FORWARD_LEFT;
            }
            if (dx > 0 && dz < 0) {
                return DIAGONAL_BACK_RIGHT;
            }
            if (dx < 0 && dz < 0) {
                return DIAGONAL_BACK_LEFT;
            }
            return null;
        }
    }

    public static final class BlockOffset {
        public final int x;
        public final int y;
        public final int z;

        private BlockOffset(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public BlockPos applyTo(BlockPos anchor) {
            return new BlockPos(anchor.getX() + x, anchor.getY() + y, anchor.getZ() + z);
        }

        public boolean matches(BlockPos anchor, BlockPos actual) {
            return actual != null
                && actual.getX() == anchor.getX() + x
                && actual.getY() == anchor.getY() + y
                && actual.getZ() == anchor.getZ() + z;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof BlockOffset)) {
                return false;
            }
            BlockOffset other = (BlockOffset) obj;
            return x == other.x && y == other.y && z == other.z;
        }

        @Override
        public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + z;
            return result;
        }

        @Override
        public String toString() {
            return "(" + x + "," + y + "," + z + ")";
        }
    }

    public static final class Pattern {
        public final int sourceComponent;
        public final String name;
        public final String family;
        public final Direction direction;
        public final boolean isDiagonal;
        public final boolean isJump;
        public final int stepDx;
        public final int stepDy;
        public final int stepDz;
        public final List<BlockOffset> realPath;
        public final List<BlockOffset> ghostOffsets;
        public final Set<BlockOffset> realOffsetSet;

        private Pattern(int sourceComponent, String name, Direction direction, boolean isJump,
                        List<BlockOffset> realPath, List<BlockOffset> ghostOffsets) {
            this.sourceComponent = sourceComponent;
            this.name = name;
            this.family = "speed";
            this.direction = direction;
            this.isDiagonal = direction.isDiagonal();
            this.isJump = isJump;
            this.stepDx = direction.getStepDx();
            this.stepDy = direction.getStepDy();
            this.stepDz = direction.getStepDz();
            this.realPath = Collections.unmodifiableList(new ArrayList<BlockOffset>(realPath));
            this.ghostOffsets = Collections.unmodifiableList(new ArrayList<BlockOffset>(ghostOffsets));
            this.realOffsetSet = Collections.unmodifiableSet(new HashSet<BlockOffset>(realPath));
        }

        public String getFamilyKey() {
            return direction.getId() + ":" + isJump;
        }

        public String getDisplayName() {
            return direction.getDisplayName() + (isJump ? " Jump" : "");
        }

        public boolean sameFamily(Pattern other) {
            return other != null
                && direction == other.direction
                && isJump == other.isJump;
        }
    }

    private static final List<Pattern> PATTERNS = Collections.unmodifiableList(Arrays.asList(
        pattern(1, "speed_diagonal_back_left_jump_v01", Direction.DIAGONAL_BACK_LEFT, true,
            offsets(offset(2, -1, 2), offset(1, -1, 2), offset(1, -1, 1), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-1, 0, -1), offset(-2, 0, -1))),
        pattern(2, "speed_diagonal_back_right_jump_v01", Direction.DIAGONAL_BACK_RIGHT, true,
            offsets(offset(-2, -1, 2), offset(-1, -1, 2), offset(-1, -1, 1), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(1, 0, -1), offset(2, 0, -1))),
        pattern(3, "speed_diagonal_back_left_jump_v02", Direction.DIAGONAL_BACK_LEFT, true,
            offsets(offset(2, -1, 2), offset(1, -1, 2), offset(1, -1, 1), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-1, 0, -1), offset(-2, 0, -1))),
        pattern(4, "speed_diagonal_back_right_jump_v02", Direction.DIAGONAL_BACK_RIGHT, true,
            offsets(offset(-2, -1, 2), offset(-1, -1, 2), offset(-1, -1, 1), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(1, 0, -1), offset(2, 0, -1))),
        pattern(5, "speed_diagonal_back_left_flat_v01", Direction.DIAGONAL_BACK_LEFT, false,
            offsets(offset(2, 0, 2), offset(1, 0, 2), offset(1, 0, 1), offset(0, 0, 1), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-1, 0, -1), offset(-2, 0, -1))),
        pattern(6, "speed_diagonal_back_right_flat_v01", Direction.DIAGONAL_BACK_RIGHT, false,
            offsets(offset(-2, 0, 2), offset(-1, 0, 2), offset(-1, 0, 1), offset(0, 0, 1), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(1, 0, -1), offset(2, 0, -1))),
        pattern(7, "speed_backward_jump_v01", Direction.BACKWARD, true,
            offsets(offset(0, -1, 4), offset(0, -1, 3), offset(0, -1, 2), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(0, 0, -1), offset(0, 0, -2), offset(0, 0, -3))),
        pattern(8, "speed_backward_jump_v02", Direction.BACKWARD, true,
            offsets(offset(0, 0, 4), offset(0, 0, 3), offset(0, 0, 2), offset(0, 0, 1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, -1), offset(0, 1, -2))),
        pattern(9, "speed_backward_jump_v03", Direction.BACKWARD, true,
            offsets(offset(0, -1, 3), offset(0, -1, 2), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(0, 0, -1), offset(0, 0, -2), offset(0, 0, -3))),
        pattern(10, "speed_left_flat_v01", Direction.LEFT, false,
            offsets(offset(2, 0, 0), offset(1, 0, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-2, 0, 0), offset(-3, 0, 0))),
        pattern(11, "speed_backward_jump_v04", Direction.BACKWARD, true,
            offsets(offset(0, 0, 3), offset(0, 0, 2), offset(0, 0, 1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, -1), offset(0, 1, -2))),
        pattern(12, "speed_backward_jump_v05", Direction.BACKWARD, true,
            offsets(offset(0, -1, 2), offset(0, -1, 1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(0, 0, -1), offset(0, 0, -2), offset(0, 0, -3))),
        pattern(13, "speed_backward_flat_v01", Direction.BACKWARD, false,
            offsets(offset(0, 0, 2), offset(0, 0, 1), offset(0, 0, 0)),
            offsets(offset(0, 0, -1), offset(0, 0, -2), offset(0, 0, -3))),
        pattern(14, "speed_right_flat_v01", Direction.RIGHT, false,
            offsets(offset(-2, 0, 0), offset(-1, 0, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(2, 0, 0), offset(3, 0, 0))),
        pattern(15, "speed_backward_jump_v06", Direction.BACKWARD, true,
            offsets(offset(0, 0, 2), offset(0, 0, 1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, -1), offset(0, 1, -2))),
        pattern(16, "speed_left_jump_v01", Direction.LEFT, true,
            offsets(offset(2, 0, 0), offset(1, 0, 0), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(-1, 1, 0), offset(-2, 1, 0))),
        pattern(17, "speed_right_jump_v01", Direction.RIGHT, true,
            offsets(offset(-2, 0, 0), offset(-1, 0, 0), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(1, 1, 0), offset(2, 1, 0))),
        pattern(18, "speed_left_jump_v02", Direction.LEFT, true,
            offsets(offset(2, -1, 0), offset(1, -1, 0), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-2, 0, 0), offset(-3, 0, 0))),
        pattern(19, "speed_right_jump_v02", Direction.RIGHT, true,
            offsets(offset(-2, -1, 0), offset(-1, -1, 0), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(2, 0, 0), offset(3, 0, 0))),
        pattern(20, "speed_left_jump_v03", Direction.LEFT, true,
            offsets(offset(3, 0, 0), offset(2, 0, 0), offset(1, 0, 0), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(-1, 1, 0), offset(-2, 1, 0))),
        pattern(21, "speed_right_jump_v03", Direction.RIGHT, true,
            offsets(offset(-3, 0, 0), offset(-2, 0, 0), offset(-1, 0, 0), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(1, 1, 0), offset(2, 1, 0))),
        pattern(22, "speed_forward_jump_v01", Direction.FORWARD, true,
            offsets(offset(0, -1, -4), offset(0, -1, -3), offset(0, -1, -2), offset(0, -1, -1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(0, 0, 1), offset(0, 0, 2), offset(0, 0, 3))),
        pattern(23, "speed_forward_jump_v02", Direction.FORWARD, true,
            offsets(offset(0, 0, -4), offset(0, 0, -3), offset(0, 0, -2), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, 1), offset(0, 1, 2))),
        pattern(24, "speed_forward_jump_v03", Direction.FORWARD, true,
            offsets(offset(0, -1, -3), offset(0, -1, -2), offset(0, -1, -1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(0, 0, 1), offset(0, 0, 2), offset(0, 0, 3))),
        pattern(25, "speed_forward_jump_v04", Direction.FORWARD, true,
            offsets(offset(0, 0, -3), offset(0, 0, -2), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, 1), offset(0, 1, 2))),
        pattern(26, "speed_forward_jump_v05", Direction.FORWARD, true,
            offsets(offset(0, -1, -2), offset(0, -1, -1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(0, 0, 1), offset(0, 0, 2), offset(0, 0, 3))),
        pattern(27, "speed_forward_jump_v06", Direction.FORWARD, true,
            offsets(offset(0, 0, -2), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, 1), offset(0, 1, 2))),
        pattern(28, "speed_forward_flat_v01", Direction.FORWARD, false,
            offsets(offset(0, 0, -2), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(0, 0, 1), offset(0, 0, 2), offset(0, 0, 3))),
        pattern(29, "speed_left_jump_v04", Direction.LEFT, true,
            offsets(offset(3, -1, 0), offset(2, -1, 0), offset(1, -1, 0), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-2, 0, 0), offset(-3, 0, 0))),
        pattern(30, "speed_right_jump_v04", Direction.RIGHT, true,
            offsets(offset(-3, -1, 0), offset(-2, -1, 0), offset(-1, -1, 0), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(2, 0, 0), offset(3, 0, 0))),
        pattern(31, "speed_left_jump_v05", Direction.LEFT, true,
            offsets(offset(4, 0, 0), offset(3, 0, 0), offset(2, 0, 0), offset(1, 0, 0), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(-1, 1, 0), offset(-2, 1, 0))),
        pattern(32, "speed_right_jump_v05", Direction.RIGHT, true,
            offsets(offset(-4, 0, 0), offset(-3, 0, 0), offset(-2, 0, 0), offset(-1, 0, 0), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(1, 1, 0), offset(2, 1, 0))),
        pattern(33, "speed_left_jump_v06", Direction.LEFT, true,
            offsets(offset(4, -1, 0), offset(3, -1, 0), offset(2, -1, 0), offset(1, -1, 0), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-2, 0, 0), offset(-3, 0, 0))),
        pattern(34, "speed_right_jump_v06", Direction.RIGHT, true,
            offsets(offset(-4, -1, 0), offset(-3, -1, 0), offset(-2, -1, 0), offset(-1, -1, 0), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(2, 0, 0), offset(3, 0, 0))),
        pattern(35, "speed_diagonal_forward_left_flat_v01", Direction.DIAGONAL_FORWARD_LEFT, false,
            offsets(offset(2, 0, -2), offset(1, 0, -2), offset(1, 0, -1), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-1, 0, 1), offset(-2, 0, 1))),
        pattern(36, "speed_diagonal_forward_right_flat_v01", Direction.DIAGONAL_FORWARD_RIGHT, false,
            offsets(offset(-2, 0, -2), offset(-1, 0, -2), offset(-1, 0, -1), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(1, 0, 1), offset(2, 0, 1))),
        pattern(37, "speed_diagonal_forward_left_jump_v01", Direction.DIAGONAL_FORWARD_LEFT, true,
            offsets(offset(2, -1, -2), offset(1, -1, -2), offset(1, -1, -1), offset(0, -1, -1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(-1, 0, 0), offset(-1, 0, 1), offset(-2, 0, 1))),
        pattern(38, "speed_diagonal_forward_right_jump_v01", Direction.DIAGONAL_FORWARD_RIGHT, true,
            offsets(offset(-2, -1, -2), offset(-1, -1, -2), offset(-1, -1, -1), offset(0, -1, -1), offset(0, -1, 0), offset(0, 0, 0)),
            offsets(offset(1, 0, 0), offset(1, 0, 1), offset(2, 0, 1))),
        pattern(39, "speed_diagonal_forward_left_jump_v02", Direction.DIAGONAL_FORWARD_LEFT, true,
            offsets(offset(3, 0, -3), offset(2, 0, -3), offset(2, 0, -2), offset(1, 0, -2), offset(1, 0, -1), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, 1), offset(-1, 1, 1))),
        pattern(40, "speed_diagonal_forward_right_jump_v02", Direction.DIAGONAL_FORWARD_RIGHT, true,
            offsets(offset(-3, 0, -3), offset(-2, 0, -3), offset(-2, 0, -2), offset(-1, 0, -2), offset(-1, 0, -1), offset(0, 0, -1), offset(0, 0, 0)),
            offsets(offset(0, 1, 0), offset(0, 1, 1), offset(1, 1, 1)))
    ));

    private SpeedBridgePatterns() {
    }

    public static List<Pattern> all() {
        return PATTERNS;
    }

    private static Pattern pattern(int sourceComponent, String name, Direction direction, boolean isJump,
                                   List<BlockOffset> realPath, List<BlockOffset> ghostOffsets) {
        return new Pattern(sourceComponent, name, direction, isJump, realPath, ghostOffsets);
    }

    private static List<BlockOffset> offsets(BlockOffset... offsets) {
        return Arrays.asList(offsets);
    }

    private static BlockOffset offset(int x, int y, int z) {
        return new BlockOffset(x, y, z);
    }
}
