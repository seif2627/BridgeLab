package cxwb.bridgelab.features.detection;

import cxwb.bridgelab.features.detection.PlacementFeatureExtractor.PlacementFeatures;
import net.minecraft.util.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Exact speed-bridge matcher backed by the dataset-derived pattern library.
 */
public final class SpeedBridgePatternMatcher {

    private static final int MAX_HISTORY_SIZE = 10;
    private static final int MIN_MATCHED_PLACEMENTS = 2;
    private static final long MATCH_PERSISTENCE_MS = 250L;
    private static final long WEAK_JUMP_INTERVAL_MS = 170L;
    private static final double JUMP_Y_MOTION_THRESHOLD = 0.08D;

    public static final class SpeedBridgeMatch {
        public final SpeedBridgePatterns.Pattern pattern;
        public final int matchedPlacements;
        public final boolean jumpObserved;
        public final double score;
        public final long timestamp;

        private SpeedBridgeMatch(SpeedBridgePatterns.Pattern pattern, int matchedPlacements,
                                 boolean jumpObserved, double score, long timestamp) {
            this.pattern = pattern;
            this.matchedPlacements = matchedPlacements;
            this.jumpObserved = jumpObserved;
            this.score = score;
            this.timestamp = timestamp;
        }

        public double getConfidence() {
            double base = pattern.isJump ? 0.86D : 0.82D;
            double historyBonus = Math.min(0.10D, Math.max(0, matchedPlacements - 2) * 0.025D);
            return Math.min(0.97D, base + historyBonus);
        }

        public String describe() {
            return pattern.name
                + " direction=" + pattern.direction.getId()
                + " jump=" + pattern.isJump
                + " matched=" + matchedPlacements
                + " component=" + pattern.sourceComponent;
        }
    }

    private static final class JumpObservation {
        private final boolean strong;
        private final boolean weak;

        private JumpObservation(boolean strong, boolean weak) {
            this.strong = strong;
            this.weak = weak;
        }
    }

    private static final class MatchCandidate {
        private final SpeedBridgePatterns.Pattern pattern;
        private final int matchedPlacements;
        private final boolean jumpObserved;
        private final double score;

        private MatchCandidate(SpeedBridgePatterns.Pattern pattern, int matchedPlacements,
                               boolean jumpObserved, double score) {
            this.pattern = pattern;
            this.matchedPlacements = matchedPlacements;
            this.jumpObserved = jumpObserved;
            this.score = score;
        }

        private SpeedBridgeMatch toMatch(long timestamp) {
            return new SpeedBridgeMatch(pattern, matchedPlacements, jumpObserved, score, timestamp);
        }
    }

    private final Deque<BlockPos> placementHistory = new ArrayDeque<BlockPos>();
    private SpeedBridgeMatch activeMatch;
    private long lastMatchTime;

    public SpeedBridgeMatch recordPlacement(PlacementFeatures features) {
        if (features == null || features.placementPos == null) {
            return activeMatch;
        }

        BlockPos placementPos = new BlockPos(features.placementPos);
        if (placementHistory.isEmpty() || !placementHistory.peekLast().equals(placementPos)) {
            placementHistory.addLast(placementPos);
        }
        while (placementHistory.size() > MAX_HISTORY_SIZE) {
            placementHistory.removeFirst();
        }

        long timestamp = features.timestamp > 0L ? features.timestamp : System.currentTimeMillis();
        SpeedBridgePatterns.Direction direction = resolveDirection(features);
        JumpObservation jumpObservation = observeJump(features);
        MatchCandidate bestCandidate = findBestCandidate(direction, jumpObservation);
        MatchCandidate activeCandidate = activeMatch == null
            ? null : scorePattern(activeMatch.pattern, direction, jumpObservation);

        if (bestCandidate != null && activeCandidate != null && activeMatch.pattern.sameFamily(bestCandidate.pattern)) {
            activeMatch = bestCandidate.toMatch(timestamp);
            lastMatchTime = timestamp;
            return activeMatch;
        }

        if (activeCandidate != null && (bestCandidate == null || activeCandidate.score >= bestCandidate.score)) {
            activeMatch = activeCandidate.toMatch(timestamp);
            lastMatchTime = timestamp;
            return activeMatch;
        }

        if (bestCandidate != null) {
            activeMatch = bestCandidate.toMatch(timestamp);
            lastMatchTime = timestamp;
            return activeMatch;
        }

        if (activeMatch != null && timestamp - lastMatchTime <= MATCH_PERSISTENCE_MS) {
            return activeMatch;
        }

        activeMatch = null;
        return null;
    }

    public SpeedBridgeMatch getActiveMatch() {
        return activeMatch;
    }

    public SpeedBridgePatterns.Pattern selectGuidedPattern(SpeedBridgePatterns.Direction direction, boolean jump,
                                                           PlacementFeatures features) {
        if (direction == null) {
            return null;
        }

        JumpObservation jumpObservation = observeJump(features);
        MatchCandidate bestCandidate = null;
        SpeedBridgePatterns.Pattern fallbackPattern = null;
        for (SpeedBridgePatterns.Pattern pattern : SpeedBridgePatterns.all()) {
            if (pattern.direction != direction || pattern.isJump != jump) {
                continue;
            }

            MatchCandidate candidate = scoreGuidedPattern(pattern, jumpObservation);
            if (candidate != null && (bestCandidate == null
                || candidate.score > bestCandidate.score
                || (candidate.score == bestCandidate.score
                    && candidate.matchedPlacements > bestCandidate.matchedPlacements))) {
                bestCandidate = candidate;
            }

            if (fallbackPattern == null || isBetterGuidedFallback(pattern, fallbackPattern, jumpObservation)) {
                fallbackPattern = pattern;
            }
        }

        return bestCandidate == null ? fallbackPattern : bestCandidate.pattern;
    }

    public void reset() {
        placementHistory.clear();
        activeMatch = null;
        lastMatchTime = 0L;
    }

    private MatchCandidate findBestCandidate(SpeedBridgePatterns.Direction direction, JumpObservation jumpObservation) {
        MatchCandidate bestCandidate = null;
        for (SpeedBridgePatterns.Pattern pattern : SpeedBridgePatterns.all()) {
            MatchCandidate candidate = scorePattern(pattern, direction, jumpObservation);
            if (candidate == null) {
                continue;
            }
            if (bestCandidate == null
                || candidate.score > bestCandidate.score
                || (candidate.score == bestCandidate.score
                    && candidate.matchedPlacements > bestCandidate.matchedPlacements)) {
                bestCandidate = candidate;
            }
        }
        return bestCandidate;
    }

    private MatchCandidate scorePattern(SpeedBridgePatterns.Pattern pattern,
                                        SpeedBridgePatterns.Direction direction,
                                        JumpObservation jumpObservation) {
        if (pattern == null) {
            return null;
        }
        if (direction != null && pattern.direction != direction) {
            return null;
        }

        int matchedPlacements = countMatchedPlacements(pattern);
        if (matchedPlacements < MIN_MATCHED_PLACEMENTS) {
            return null;
        }

        double score = matchedPlacements * 100.0D + pattern.realPath.size();
        if (jumpObservation.strong) {
            score += pattern.isJump ? 35.0D : -15.0D;
        } else if (jumpObservation.weak) {
            score += pattern.isJump ? 10.0D : 2.0D;
        } else {
            score += pattern.isJump ? 0.0D : 12.0D;
        }

        if (activeMatch != null) {
            if (activeMatch.pattern.sameFamily(pattern)) {
                score += 18.0D;
            }
            if (activeMatch.pattern.name.equals(pattern.name)) {
                score += 6.0D;
            }
        }

        return new MatchCandidate(pattern, matchedPlacements, jumpObservation.strong || jumpObservation.weak, score);
    }

    private MatchCandidate scoreGuidedPattern(SpeedBridgePatterns.Pattern pattern, JumpObservation jumpObservation) {
        if (pattern == null) {
            return null;
        }

        int matchedPlacements = countMatchedPlacements(pattern);
        if (matchedPlacements <= 0) {
            return null;
        }

        double score = matchedPlacements * 100.0D + pattern.realPath.size();
        if (jumpObservation.strong) {
            score += pattern.isJump ? 35.0D : -15.0D;
        } else if (jumpObservation.weak) {
            score += pattern.isJump ? 10.0D : 2.0D;
        } else {
            score += pattern.isJump ? 0.0D : 12.0D;
        }

        if (activeMatch != null) {
            if (activeMatch.pattern.sameFamily(pattern)) {
                score += 18.0D;
            }
            if (activeMatch.pattern.name.equals(pattern.name)) {
                score += 6.0D;
            }
        }

        return new MatchCandidate(pattern, matchedPlacements, jumpObservation.strong || jumpObservation.weak, score);
    }

    private int countMatchedPlacements(SpeedBridgePatterns.Pattern pattern) {
        if (pattern == null || placementHistory.isEmpty()) {
            return 0;
        }

        List<BlockPos> history = new ArrayList<BlockPos>(placementHistory);
        int available = Math.min(history.size(), pattern.realPath.size());
        int patternStart = pattern.realPath.size() - available;
        int historyStart = history.size() - available;
        BlockPos anchor = history.get(history.size() - 1);

        for (int index = 0; index < available; index++) {
            SpeedBridgePatterns.BlockOffset expected = pattern.realPath.get(patternStart + index);
            BlockPos actual = history.get(historyStart + index);
            if (!expected.matches(anchor, actual)) {
                return 0;
            }
        }

        return available;
    }

    private SpeedBridgePatterns.Direction resolveDirection(PlacementFeatures features) {
        if (features != null) {
            SpeedBridgePatterns.Direction featureDirection =
                SpeedBridgePatterns.Direction.fromStep(Integer.signum(features.dx), Integer.signum(features.dz));
            if (featureDirection != null) {
                return featureDirection;
            }
        }

        List<BlockPos> history = new ArrayList<BlockPos>(placementHistory);
        for (int index = history.size() - 1; index > 0; index--) {
            BlockPos current = history.get(index);
            BlockPos previous = history.get(index - 1);
            SpeedBridgePatterns.Direction historyDirection = SpeedBridgePatterns.Direction.fromStep(
                Integer.signum(current.getX() - previous.getX()),
                Integer.signum(current.getZ() - previous.getZ()));
            if (historyDirection != null) {
                return historyDirection;
            }
        }

        return activeMatch == null ? null : activeMatch.pattern.direction;
    }

    private JumpObservation observeJump(PlacementFeatures features) {
        if (features == null) {
            return new JumpObservation(false, false);
        }

        boolean strongJump = features.jumpKeyDown
            || features.isJumping
            || features.jumpEvent
            || Math.abs(features.playerPosY - features.playerLastPosY) > JUMP_Y_MOTION_THRESHOLD;
        boolean weakJump = !strongJump
            && features.intervalMs >= WEAK_JUMP_INTERVAL_MS
            && activeMatch != null
            && activeMatch.pattern.direction == resolveDirection(features);
        return new JumpObservation(strongJump, weakJump);
    }

    private boolean isBetterGuidedFallback(SpeedBridgePatterns.Pattern candidate,
                                           SpeedBridgePatterns.Pattern current,
                                           JumpObservation jumpObservation) {
        if (candidate == null) {
            return false;
        }
        if (current == null) {
            return true;
        }

        int targetGhostY = jumpObservation != null && jumpObservation.strong ? 1 : 0;
        int candidateGhostY = candidate.ghostOffsets.isEmpty() ? 0 : candidate.ghostOffsets.get(0).y;
        int currentGhostY = current.ghostOffsets.isEmpty() ? 0 : current.ghostOffsets.get(0).y;
        int candidateDistance = Math.abs(candidateGhostY - targetGhostY);
        int currentDistance = Math.abs(currentGhostY - targetGhostY);
        if (candidateDistance != currentDistance) {
            return candidateDistance < currentDistance;
        }
        if (candidate.realPath.size() != current.realPath.size()) {
            return candidate.realPath.size() > current.realPath.size();
        }
        return candidate.sourceComponent < current.sourceComponent;
    }
}
