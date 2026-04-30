package cxwb.bridgelab.features.detection;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

import cxwb.bridgelab.features.detection.PlacementFeatureExtractor.PlacementFeatures;

/**
 * Rolling placement window used for tolerant pattern classification.
 */
public final class PatternWindow {

    private final int capacity;
    private final Deque<PlacementFeatures> placements = new ArrayDeque<PlacementFeatures>();

    public PatternWindow(int capacity) {
        this.capacity = Math.max(6, capacity);
    }

    public void add(PlacementFeatures features) {
        if (features == null) {
            return;
        }

        placements.addLast(features);
        while (placements.size() > capacity) {
            placements.removeFirst();
        }
    }

    public void clear() {
        placements.clear();
    }

    public Snapshot snapshot() {
        if (placements.isEmpty()) {
            return new Snapshot();
        }

        List<PlacementFeatures> samples = new ArrayList<PlacementFeatures>(placements);
        List<Long> placementTimestamps = new ArrayList<Long>();
        List<Long> jumpTimestamps = new ArrayList<Long>();
        double horizontalSum = 0.0D;
        double verticalSum = 0.0D;
        double positiveVerticalGainSum = 0.0D;
        double playerSpeedSum = 0.0D;
        double pitchSum = 0.0D;
        int upwardCount = 0;
        int lowVerticalCount = 0;
        int sameColumnCount = 0;
        int outwardCount = 0;
        int staircaseCount = 0;
        int crouchCount = 0;
        int jumpActiveCount = 0;
        int useCount = 0;
        int forwardCount = 0;
        int backwardCount = 0;
        int sidewaysCount = 0;
        int diagonalCount = 0;
        int underAheadCount = 0;
        int forwardUnderAheadCount = 0;
        int forwardRunCount = 0;
        int bridgeContextCount = 0;
        int movementCount = 0;
        int jumpCount = 0;
        int upwardJumpCount = 0;

        for (PlacementFeatures features : samples) {
            placementTimestamps.add(Long.valueOf(features.timestamp));
            horizontalSum += features.horizontalDistance;
            verticalSum += features.verticalDelta;
            playerSpeedSum += features.playerHorizontalSpeed;
            pitchSum += features.pitch;

            if (features.verticalDelta > 0.0D) {
                upwardCount++;
                positiveVerticalGainSum += features.verticalDelta;
            }
            if (features.lowVerticalPlacement) {
                lowVerticalCount++;
            }
            if (features.sameColumnPlacement) {
                sameColumnCount++;
            }
            if (features.outwardExtensionPlacement) {
                outwardCount++;
            }
            if (features.staircasePlacement) {
                staircaseCount++;
            }
            if (features.crouchActive) {
                crouchCount++;
            }
            if (features.isJumping || features.jumpKeyDown) {
                jumpActiveCount++;
            }
            if (features.useItemActive) {
                useCount++;
            }
            if (features.forwardKeyDown || features.moveForward > 0.25F) {
                forwardCount++;
            }
            if (features.isMovingBackward) {
                backwardCount++;
            }
            if (features.isStrafing) {
                sidewaysCount++;
            }
            if (features.isDiagonal) {
                diagonalCount++;
            }
            if (features.blockPlacementDirection == PlacementFeatureExtractor.BlockPlacementDirection.UNDER
                || features.blockPlacementDirection == PlacementFeatureExtractor.BlockPlacementDirection.AHEAD) {
                underAheadCount++;
            }
            if (features.forwardUnderAheadPlacement) {
                forwardUnderAheadCount++;
            }
            if (features.forwardRunPlacement) {
                forwardRunCount++;
            }
            if (isBridgeContext(features)) {
                bridgeContextCount++;
            }
            if (features.movementEvent) {
                movementCount++;
            }
            if (features.jumpEvent) {
                jumpCount++;
                jumpTimestamps.add(Long.valueOf(features.jumpTimestamp > 0L ? features.jumpTimestamp : features.timestamp));
                if (features.verticalDelta > 0.0D) {
                    upwardJumpCount++;
                }
            }
        }

        List<Long> placementIntervals = computeIntervals(placementTimestamps);
        List<Long> jumpIntervals = computeIntervals(jumpTimestamps);
        double meanPlacementInterval = computeAverage(placementIntervals);
        double placementIntervalStdDev = computeStdDev(placementIntervals);
        double meanJumpInterval = computeAverage(jumpIntervals);
        double jumpIntervalStdDev = computeStdDev(jumpIntervals);
        double movesPerJump = jumpCount <= 0 ? movementCount : movementCount / (double) jumpCount;
        double verticalGainRatio = positiveVerticalGainSum <= 0.0D && horizontalSum <= 0.0D
            ? 0.0D : positiveVerticalGainSum / Math.max(0.25D, positiveVerticalGainSum + horizontalSum);
        double horizontalDominance = horizontalSum / Math.max(0.35D, positiveVerticalGainSum);

        return new Snapshot(
            samples.size(),
            horizontalSum / samples.size(),
            verticalSum / samples.size(),
            playerSpeedSum / samples.size(),
            meanPlacementInterval,
            computeMedian(placementIntervals),
            placementIntervalStdDev,
            ratio(upwardCount, samples.size()),
            ratio(lowVerticalCount, samples.size()),
            ratio(sameColumnCount, samples.size()),
            ratio(outwardCount, samples.size()),
            ratio(staircaseCount, samples.size()),
            ratio(crouchCount, samples.size()),
            ratio(jumpActiveCount, samples.size()),
            ratio(useCount, samples.size()),
            ratio(forwardCount, samples.size()),
            ratio(backwardCount, samples.size()),
            ratio(sidewaysCount, samples.size()),
            ratio(diagonalCount, samples.size()),
            ratio(underAheadCount, samples.size()),
            ratio(forwardUnderAheadCount, samples.size()),
            ratio(forwardRunCount, samples.size()),
            ratio(bridgeContextCount, samples.size()),
            computeCrouchRhythmConsistency(samples),
            computeUseRhythmConsistency(placementIntervals),
            pitchSum / samples.size(),
            movementCount,
            jumpCount,
            meanJumpInterval,
            placementIntervalStdDev,
            jumpIntervalStdDev,
            movesPerJump,
            verticalGainRatio,
            horizontalDominance,
            jumpCount <= 0 ? 0.0D : upwardJumpCount / (double) jumpCount,
            computeRhythmConsistency(meanPlacementInterval, placementIntervalStdDev, placementIntervals.size()),
            computeRhythmConsistency(meanJumpInterval, jumpIntervalStdDev, jumpIntervals.size())
        );
    }

    private static boolean isBridgeContext(PlacementFeatures features) {
        return features.outwardExtensionPlacement
            || features.crouchActive
            || features.isMovingBackward
            || features.isStrafing
            || features.isDiagonal;
    }

    private static double computeCrouchRhythmConsistency(List<PlacementFeatures> samples) {
        if (samples.size() < 2) {
            return 0.0D;
        }

        double activePairWeight = 0.0D;
        double toggleWeight = 0.0D;
        double balanceWeight = 0.0D;
        double totalPairWeight = 0.0D;

        for (int index = 1; index < samples.size(); index++) {
            PlacementFeatures previous = samples.get(index - 1);
            PlacementFeatures current = samples.get(index);
            double weight = index + 1.0D;
            totalPairWeight += weight;
            if (previous.crouchActive || current.crouchActive) {
                activePairWeight += weight;
            }
            if (previous.crouchActive != current.crouchActive) {
                toggleWeight += weight;
            }
            balanceWeight += current.crouchRhythmConsistency * weight;
        }

        if (totalPairWeight <= 0.0D) {
            return 0.0D;
        }

        double toggleRatio = activePairWeight <= 0.0D ? 0.0D : toggleWeight / activePairWeight;
        double balanceRatio = balanceWeight / totalPairWeight;
        return clamp01(toggleRatio * 0.65D + balanceRatio * 0.35D);
    }

    private static double computeUseRhythmConsistency(List<Long> intervals) {
        if (intervals.size() < 2) {
            return intervals.isEmpty() ? 0.0D : 0.35D;
        }

        double average = computeAverage(intervals);
        if (average <= 0.0D) {
            return 0.0D;
        }
        return clamp01(1.0D - computeStdDev(intervals) / average);
    }

    private static List<Long> computeIntervals(List<Long> timestamps) {
        List<Long> intervals = new ArrayList<Long>();
        if (timestamps == null || timestamps.size() < 2) {
            return intervals;
        }

        long previousTimestamp = timestamps.get(0).longValue();
        for (int index = 1; index < timestamps.size(); index++) {
            long currentTimestamp = timestamps.get(index).longValue();
            long delta = currentTimestamp - previousTimestamp;
            if (delta > 0L) {
                intervals.add(Long.valueOf(delta));
            }
            previousTimestamp = currentTimestamp;
        }
        return intervals;
    }

    private static double computeRhythmConsistency(double average, double stdDev, int intervalCount) {
        if (intervalCount < 1 || average <= 0.0D) {
            return 0.0D;
        }
        if (intervalCount < 2) {
            return 0.35D;
        }
        return clamp01(1.0D - stdDev / Math.max(36.0D, average * 0.70D));
    }

    private static double ratio(int count, int totalCount) {
        return totalCount <= 0 ? 0.0D : count / (double) totalCount;
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static double computeAverage(List<Long> values) {
        if (values.isEmpty()) {
            return 0.0D;
        }

        long total = 0L;
        for (Long value : values) {
            total += value.longValue();
        }
        return (double) total / (double) values.size();
    }

    private static double computeMedian(List<Long> values) {
        if (values.isEmpty()) {
            return 0.0D;
        }

        Collections.sort(values);
        int middle = values.size() / 2;
        if ((values.size() & 1) == 1) {
            return values.get(middle).doubleValue();
        }
        return (values.get(middle - 1).doubleValue() + values.get(middle).doubleValue()) * 0.5D;
    }

    private static double computeStdDev(List<Long> values) {
        if (values.size() < 2) {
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

    public static final class Snapshot {
        public final int sampleCount;
        public final double horizontalTrend;
        public final double verticalTrend;
        public final double playerSpeedTrend;
        public final double meanInterval;
        public final double medianInterval;
        public final double intervalStdDev;
        public final double upwardRatio;
        public final double lowVerticalRatio;
        public final double sameColumnRatio;
        public final double outwardExtensionRatio;
        public final double staircaseRatio;
        public final double crouchRatio;
        public final double jumpRatio;
        public final double useRatio;
        public final double forwardRatio;
        public final double backwardRatio;
        public final double sidewaysRatio;
        public final double diagonalRatio;
        public final double underAheadRatio;
        public final double forwardUnderAheadRatio;
        public final double forwardRunRatio;
        public final double bridgeContextRatio;
        public final double crouchRhythmConsistency;
        public final double useRhythmConsistency;
        public final double meanPitch;
        public final int movementCount;
        public final int jumpCount;
        public final double meanJumpInterval;
        public final double placementIntervalStdDev;
        public final double jumpIntervalStdDev;
        public final double movesPerJump;
        public final double verticalGainRatio;
        public final double horizontalDominance;
        public final double jumpAlignmentRatio;
        public final double placementRhythmConsistency;
        public final double jumpRhythmConsistency;

        public Snapshot() {
            this(
                0,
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
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0,
                0,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D
            );
        }

        public Snapshot(int sampleCount, double horizontalTrend, double verticalTrend, double playerSpeedTrend,
                        double meanInterval, double medianInterval, double intervalStdDev, double upwardRatio,
                        double lowVerticalRatio, double sameColumnRatio, double outwardExtensionRatio,
                        double staircaseRatio, double crouchRatio, double jumpRatio, double useRatio,
                        double forwardRatio, double backwardRatio, double sidewaysRatio, double diagonalRatio,
                        double underAheadRatio, double forwardUnderAheadRatio, double forwardRunRatio,
                        double bridgeContextRatio,
                        double crouchRhythmConsistency, double useRhythmConsistency, double meanPitch,
                        int movementCount, int jumpCount, double meanJumpInterval, double placementIntervalStdDev,
                        double jumpIntervalStdDev, double movesPerJump, double verticalGainRatio,
                        double horizontalDominance, double jumpAlignmentRatio, double placementRhythmConsistency,
                        double jumpRhythmConsistency) {
            this.sampleCount = sampleCount;
            this.horizontalTrend = horizontalTrend;
            this.verticalTrend = verticalTrend;
            this.playerSpeedTrend = playerSpeedTrend;
            this.meanInterval = meanInterval;
            this.medianInterval = medianInterval;
            this.intervalStdDev = intervalStdDev;
            this.upwardRatio = upwardRatio;
            this.lowVerticalRatio = lowVerticalRatio;
            this.sameColumnRatio = sameColumnRatio;
            this.outwardExtensionRatio = outwardExtensionRatio;
            this.staircaseRatio = staircaseRatio;
            this.crouchRatio = crouchRatio;
            this.jumpRatio = jumpRatio;
            this.useRatio = useRatio;
            this.forwardRatio = forwardRatio;
            this.backwardRatio = backwardRatio;
            this.sidewaysRatio = sidewaysRatio;
            this.diagonalRatio = diagonalRatio;
            this.underAheadRatio = underAheadRatio;
            this.forwardUnderAheadRatio = forwardUnderAheadRatio;
            this.forwardRunRatio = forwardRunRatio;
            this.bridgeContextRatio = bridgeContextRatio;
            this.crouchRhythmConsistency = crouchRhythmConsistency;
            this.useRhythmConsistency = useRhythmConsistency;
            this.meanPitch = meanPitch;
            this.movementCount = movementCount;
            this.jumpCount = jumpCount;
            this.meanJumpInterval = meanJumpInterval;
            this.placementIntervalStdDev = placementIntervalStdDev;
            this.jumpIntervalStdDev = jumpIntervalStdDev;
            this.movesPerJump = movesPerJump;
            this.verticalGainRatio = verticalGainRatio;
            this.horizontalDominance = horizontalDominance;
            this.jumpAlignmentRatio = jumpAlignmentRatio;
            this.placementRhythmConsistency = placementRhythmConsistency;
            this.jumpRhythmConsistency = jumpRhythmConsistency;
        }
    }
}
