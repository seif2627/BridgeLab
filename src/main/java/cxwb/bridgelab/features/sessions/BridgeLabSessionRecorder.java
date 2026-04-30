package cxwb.bridgelab.features.sessions;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;

import cxwb.bridgelab.core.config.BridgeLabConfig;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.BridgingState;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.PlacementClassification;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.PlacementEvent;
import cxwb.bridgelab.features.detection.BridgeLabDetectionEngine.PlacementMode;

/**
 * Session recorder for bridging practice.
 */
public class BridgeLabSessionRecorder {

    private static final Gson GSON = new GsonBuilder()
        .registerTypeAdapter(PlacementMode.class, new JsonDeserializer<PlacementMode>() {
            @Override
            public PlacementMode deserialize(JsonElement json, java.lang.reflect.Type typeOfT,
                                             JsonDeserializationContext context) throws JsonParseException {
                return parsePlacementMode(json);
            }
        })
        .registerTypeAdapter(PlacementMode.class, new JsonSerializer<PlacementMode>() {
            @Override
            public JsonElement serialize(PlacementMode src, java.lang.reflect.Type typeOfSrc,
                                         JsonSerializationContext context) {
                return new JsonPrimitive(src == null ? PlacementMode.IDLE.name() : src.name());
            }
        })
        .registerTypeAdapter(PlacementClassification.class, new JsonDeserializer<PlacementClassification>() {
            @Override
            public PlacementClassification deserialize(JsonElement json, java.lang.reflect.Type typeOfT,
                                                       JsonDeserializationContext context) throws JsonParseException {
                return parsePlacementClassification(json);
            }
        })
        .registerTypeAdapter(PlacementClassification.class, new JsonSerializer<PlacementClassification>() {
            @Override
            public JsonElement serialize(PlacementClassification src, java.lang.reflect.Type typeOfSrc,
                                         JsonSerializationContext context) {
                return new JsonPrimitive(src == null ? PlacementClassification.IDLE.name() : src.name());
            }
        })
        .setPrettyPrinting()
        .create();

    private static final long MIN_GRAPH_BUCKET_MS = 250L;

    private final File sessionsDirectory;
    private final List<Long> intervals;
    private final List<SessionPlacement> placements;
    private final List<SavedSession> savedSessions;

    private boolean recording;
    private long sessionStartMs;
    private long sessionEndMs;
    private String currentSessionId;
    private String currentSessionName;
    private String currentSessionNote;
    private ReviewStats cachedStats;
    private String archiveStatusText;
    private String lastSavedSessionId;
    private int[] cachedCurrentSeries;
    private int[] cachedCurrentModeSeries;
    private int[] cachedCurrentConfidenceSeries;
    private int cachedCurrentSeriesPlacementCount;
    private long cachedCurrentSeriesBucket;
    private int cachedCurrentSeriesSegmentSeconds;

    public BridgeLabSessionRecorder(File dataDirectory) {
        this.sessionsDirectory = new File(dataDirectory, "sessions");
        this.intervals = new ArrayList<Long>();
        this.placements = new ArrayList<SessionPlacement>();
        this.savedSessions = new ArrayList<SavedSession>();
        this.archiveStatusText = "No saved sessions yet.";
        this.currentSessionId = "";
        this.currentSessionName = "";
        this.currentSessionNote = "";
        this.lastSavedSessionId = "";
        this.cachedCurrentSeries = new int[0];
        this.cachedCurrentModeSeries = new int[0];
        this.cachedCurrentConfidenceSeries = new int[0];
        this.cachedCurrentSeriesPlacementCount = -1;
        this.cachedCurrentSeriesBucket = Long.MIN_VALUE;
        this.cachedCurrentSeriesSegmentSeconds = -1;
        reloadSavedSessions();
    }

    public void startSession() {
        startSession(buildFallbackSessionName(), "");
    }

    public void startSession(String sessionName) {
        startSession(sessionName, "");
    }

    public void startSession(String sessionName, String note) {
        clearSession();
        recording = true;
        sessionStartMs = System.currentTimeMillis();
        currentSessionId = UUID.randomUUID().toString();
        currentSessionName = normalizeSessionName(sessionName);
        currentSessionNote = normalizeNote(note);
        cachedStats = null;
        invalidateLiveCaches();
        archiveStatusText = "Recording " + currentSessionName + ".";
    }

    public SavedSession stopSession() {
        return stopSession(null);
    }

    public SavedSession stopSession(BridgeLabConfig config) {
        if (!recording) {
            return null;
        }

        recording = false;
        sessionEndMs = System.currentTimeMillis();
        cachedStats = computeReviewStats(placements, getDuration());
        invalidateLiveCaches();
        if (!hasData()) {
            archiveStatusText = "Stopped " + getDisplaySessionName() + " with no confirmed placements.";
            return null;
        }

        SavedSession savedSession = buildCurrentSession(config, sessionEndMs);
        if (saveSessionFile(savedSession)) {
            lastSavedSessionId = savedSession.id;
            reloadSavedSessions();
            archiveStatusText = "Saved " + savedSession.displayName + ".";
            return findSavedSession(savedSession.id);
        }

        archiveStatusText = "Could not save " + savedSession.displayName + ".";
        return null;
    }

    public void clearSession() {
        recording = false;
        sessionStartMs = 0L;
        sessionEndMs = 0L;
        currentSessionId = "";
        currentSessionName = "";
        currentSessionNote = "";
        intervals.clear();
        placements.clear();
        cachedStats = null;
        invalidateLiveCaches();
        archiveStatusText = savedSessions.isEmpty()
            ? "No saved sessions yet."
            : "Current live session cleared. Saved sessions are unchanged.";
    }

    public void resetWorldRuntimeState(String reason) {
        boolean hadTransientState = recording
            || !placements.isEmpty()
            || (currentSessionId != null && !currentSessionId.isEmpty())
            || (currentSessionName != null && !currentSessionName.isEmpty())
            || (currentSessionNote != null && !currentSessionNote.isEmpty());
        if (!hadTransientState) {
            return;
        }

        recording = false;
        sessionStartMs = 0L;
        sessionEndMs = 0L;
        currentSessionId = "";
        currentSessionName = "";
        currentSessionNote = "";
        intervals.clear();
        placements.clear();
        cachedStats = null;
        invalidateLiveCaches();
        archiveStatusText = reason == null || reason.trim().isEmpty()
            ? "Live session cleared after world change. Saved sessions are unchanged."
            : reason.trim();
    }

    public void setCurrentSessionNote(String note) {
        currentSessionNote = normalizeNote(note);
    }

    public void recordPlacement(PlacementEvent event) {
        if (!recording || event == null) {
            return;
        }

        SessionPlacement placement = SessionPlacement.fromEvent(event);
        placements.add(placement);
        if (placement.interval > 0L) {
            intervals.add(Long.valueOf(placement.interval));
        }
        cachedStats = null;
        invalidateLiveCaches();
    }

    public SavedSession saveCurrentSession(BridgeLabConfig config) {
        if (!hasData()) {
            archiveStatusText = "No confirmed placements to save yet.";
            return null;
        }

        long savedAt = recording ? System.currentTimeMillis() : getEffectiveEndMs();
        SavedSession savedSession = buildCurrentSession(config, savedAt);
        if (!saveSessionFile(savedSession)) {
            archiveStatusText = "Could not save " + savedSession.displayName + ".";
            return null;
        }

        lastSavedSessionId = savedSession.id;
        reloadSavedSessions();
        archiveStatusText = "Saved " + savedSession.displayName + ".";
        return findSavedSession(savedSession.id);
    }

    public boolean renameSavedSession(String sessionId, String newName) {
        SavedSession session = findSavedSession(sessionId);
        if (session == null) {
            archiveStatusText = "That saved session no longer exists.";
            return false;
        }

        session.displayName = normalizeSessionName(newName);
        session.label = session.displayName;
        boolean saved = saveSessionFile(session);
        if (saved) {
            reloadSavedSessions();
            archiveStatusText = "Renamed session to " + session.displayName + ".";
        } else {
            archiveStatusText = "Could not rename " + session.displayName + ".";
        }
        return saved;
    }

    public boolean deleteSavedSession(String sessionId) {
        SavedSession session = findSavedSession(sessionId);
        if (session == null) {
            archiveStatusText = "That saved session no longer exists.";
            return false;
        }

        File primaryFile = new File(sessionsDirectory,
            session.fileName == null || session.fileName.isEmpty() ? getSessionFileName(session.id) : session.fileName);
        File canonicalFile = new File(sessionsDirectory, getSessionFileName(session.id));
        File tempFile = new File(sessionsDirectory, getSessionFileName(session.id) + ".tmp");
        boolean deletedPrimary = !primaryFile.exists() || primaryFile.delete();
        boolean deletedCanonical = primaryFile.equals(canonicalFile) || !canonicalFile.exists() || canonicalFile.delete();
        boolean deletedTemp = !tempFile.exists() || tempFile.delete();
        if (!deletedPrimary || !deletedCanonical || !deletedTemp) {
            archiveStatusText = "Could not delete " + session.displayName + ".";
            return false;
        }

        for (int index = savedSessions.size() - 1; index >= 0; index--) {
            SavedSession candidate = savedSessions.get(index);
            if (candidate != null && session.id.equals(candidate.id)) {
                savedSessions.remove(index);
            }
        }
        reloadSavedSessions();
        archiveStatusText = "Deleted " + session.displayName + ".";
        if (sessionId.equals(lastSavedSessionId)) {
            lastSavedSessionId = "";
        }
        return true;
    }

    public boolean resetAllData() {
        boolean deletedAll = true;
        clearSession();
        lastSavedSessionId = "";

        if (sessionsDirectory.isDirectory()) {
            File[] files = sessionsDirectory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file != null && file.isFile() && !file.delete()) {
                        deletedAll = false;
                    }
                }
            }
        }

        savedSessions.clear();
        archiveStatusText = deletedAll
            ? "BridgeLab sessions reset."
            : "Some saved sessions could not be deleted.";
        return deletedAll;
    }

    public long getCurrentSessionStartMs() {
        return sessionStartMs > 0L
            ? sessionStartMs
            : placements.isEmpty() ? 0L : placements.get(0).timestamp;
    }

    public long getCurrentSessionEndMs() {
        return getEffectiveEndMs();
    }

    public boolean deleteCurrentSessionRange(long startMs, long endMs) {
        return editCurrentSessionRange(startMs, endMs, false);
    }

    public boolean trimCurrentSessionRange(long startMs, long endMs) {
        return editCurrentSessionRange(startMs, endMs, true);
    }

    public SavedSession deleteSavedSessionRange(String sessionId, long startMs, long endMs) {
        return editSavedSessionRange(sessionId, startMs, endMs, false);
    }

    public SavedSession trimSavedSessionRange(String sessionId, long startMs, long endMs) {
        return editSavedSessionRange(sessionId, startMs, endMs, true);
    }

    public void reloadSavedSessions() {
        savedSessions.clear();

        if (!sessionsDirectory.isDirectory() && !sessionsDirectory.mkdirs()) {
            archiveStatusText = "Could not access the sessions folder.";
            return;
        }

        File[] files = sessionsDirectory.listFiles();
        if (files == null) {
            archiveStatusText = "No saved sessions yet.";
            return;
        }

        for (File file : files) {
            if (file == null || !file.isFile() || !file.getName().endsWith(".json")) {
                continue;
            }

            SavedSession session = readSession(file);
            if (session != null) {
                savedSessions.add(session);
            }
        }

        Collections.sort(savedSessions, new Comparator<SavedSession>() {
            @Override
            public int compare(SavedSession left, SavedSession right) {
                return Long.compare(right.createdAtMs, left.createdAtMs);
            }
        });

        archiveStatusText = savedSessions.isEmpty()
            ? "No saved sessions yet."
            : "Saved sessions: " + savedSessions.size();
    }

    public boolean isRecording() {
        return recording;
    }

    public boolean hasData() {
        return !placements.isEmpty();
    }

    public double getDuration() {
        if (sessionStartMs == 0L) {
            return 0.0D;
        }

        long endMs = recording ? System.currentTimeMillis() : getEffectiveEndMs();
        return Math.max(0.0D, (endMs - sessionStartMs) / 1000.0D);
    }

    public int getPlacementCount() {
        return placements.size();
    }

    public String getCurrentSessionId() {
        return currentSessionId == null ? "" : currentSessionId;
    }

    public String getCurrentSessionName() {
        return currentSessionName == null ? "" : currentSessionName;
    }

    public String getCurrentSessionNote() {
        return currentSessionNote == null ? "" : currentSessionNote;
    }

    public String getDisplaySessionName() {
        return currentSessionName == null || currentSessionName.isEmpty()
            ? buildFallbackSessionName()
            : currentSessionName;
    }

    public String getLastSavedSessionId() {
        return lastSavedSessionId == null ? "" : lastSavedSessionId;
    }

    public List<Long> getIntervals() {
        return new ArrayList<Long>(intervals);
    }

    public ReviewStats getReviewStats() {
        if (recording) {
            return computeReviewStats(placements, getDuration());
        }
        if (cachedStats == null) {
            cachedStats = computeReviewStats(placements, getDuration());
        }
        return cachedStats;
    }

    public ReviewStats getReviewStats(SavedSession session) {
        if (session == null) {
            return new ReviewStats();
        }

        if (session.cachedStats == null || !session.cachedStats.hasData()) {
            session.cachedStats = computeReviewStats(session.placements, session.duration);
        }
        if (session.summaryTag == null || session.summaryTag.isEmpty()) {
            session.summaryTag = session.cachedStats.summaryTag;
        }
        return session.cachedStats;
    }

    public int[] getCurrentPlacementsPerSecondSeries(int segmentSeconds) {
        int safeSegmentSeconds = Math.max(1, segmentSeconds);
        long segmentDurationMs = getSegmentDurationMs(safeSegmentSeconds);
        long endBucket = getEffectiveEndMs() / segmentDurationMs;
        if (cachedCurrentSeriesPlacementCount != placements.size()
            || cachedCurrentSeriesBucket != endBucket
            || cachedCurrentSeriesSegmentSeconds != safeSegmentSeconds) {
            cachedCurrentSeries = buildPlacementsPerSecondSeries(placements, sessionStartMs, getEffectiveEndMs(), safeSegmentSeconds);
            cachedCurrentModeSeries = buildDominantModeSeries(placements, sessionStartMs, getEffectiveEndMs(), safeSegmentSeconds);
            cachedCurrentConfidenceSeries = buildAverageConfidenceSeries(placements, sessionStartMs, getEffectiveEndMs(), safeSegmentSeconds);
            cachedCurrentSeriesPlacementCount = placements.size();
            cachedCurrentSeriesBucket = endBucket;
            cachedCurrentSeriesSegmentSeconds = safeSegmentSeconds;
        }
        return cachedCurrentSeries;
    }

    public int[] getCurrentDominantModeSeries(int segmentSeconds) {
        getCurrentPlacementsPerSecondSeries(segmentSeconds);
        return cachedCurrentModeSeries;
    }

    public int[] getCurrentAverageConfidenceSeries(int segmentSeconds) {
        getCurrentPlacementsPerSecondSeries(segmentSeconds);
        return cachedCurrentConfidenceSeries;
    }

    public int[] getSavedPlacementsPerSecondSeries(SavedSession session, int segmentSeconds) {
        if (session == null) {
            return new int[0];
        }
        int safeSegmentSeconds = Math.max(1, segmentSeconds);
        if (session.cachedPlacementsPerSecondSeries == null
            || session.cachedSeriesPlacementCount != session.placements.size()
            || session.cachedSeriesEndMs != session.sessionEndMs
            || session.cachedSeriesSegmentSeconds != safeSegmentSeconds) {
            session.cachedPlacementsPerSecondSeries = buildPlacementsPerSecondSeries(
                session.placements, session.sessionStartMs, session.sessionEndMs, safeSegmentSeconds);
            session.cachedDominantModeSeries = buildDominantModeSeries(
                session.placements, session.sessionStartMs, session.sessionEndMs, safeSegmentSeconds);
            session.cachedConfidenceSeries = buildAverageConfidenceSeries(
                session.placements, session.sessionStartMs, session.sessionEndMs, safeSegmentSeconds);
            session.cachedSegments = buildSegments(session.placements, session.sessionStartMs, session.sessionEndMs, safeSegmentSeconds);
            session.cachedSeriesPlacementCount = session.placements.size();
            session.cachedSeriesEndMs = session.sessionEndMs;
            session.cachedSeriesSegmentSeconds = safeSegmentSeconds;
        }
        return session.cachedPlacementsPerSecondSeries;
    }

    public int[] getSavedDominantModeSeries(SavedSession session, int segmentSeconds) {
        getSavedPlacementsPerSecondSeries(session, segmentSeconds);
        return session == null ? new int[0] : session.cachedDominantModeSeries;
    }

    public int[] getSavedAverageConfidenceSeries(SavedSession session, int segmentSeconds) {
        getSavedPlacementsPerSecondSeries(session, segmentSeconds);
        return session == null ? new int[0] : session.cachedConfidenceSeries;
    }

    public List<SessionSegment> getCurrentSegments(int segmentSeconds) {
        return buildSegments(placements, sessionStartMs, getEffectiveEndMs(), Math.max(1, segmentSeconds));
    }

    public List<SessionSegment> getSavedSegments(SavedSession session, int segmentSeconds) {
        if (session == null) {
            return new ArrayList<SessionSegment>();
        }
        getSavedPlacementsPerSecondSeries(session, segmentSeconds);
        return session.cachedSegments == null
            ? new ArrayList<SessionSegment>()
            : new ArrayList<SessionSegment>(session.cachedSegments);
    }

    public List<SavedSession> getSavedSessions() {
        return new ArrayList<SavedSession>(savedSessions);
    }

    public SavedSession getSavedSession(int index) {
        if (savedSessions.isEmpty()) {
            return null;
        }

        int safeIndex = ((index % savedSessions.size()) + savedSessions.size()) % savedSessions.size();
        return savedSessions.get(safeIndex);
    }

    public SavedSession findSavedSession(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }

        for (SavedSession session : savedSessions) {
            if (session != null && id.equals(session.id)) {
                return session;
            }
        }
        return null;
    }

    public String getArchiveStatusText() {
        return archiveStatusText;
    }

    private boolean editCurrentSessionRange(long startMs, long endMs, boolean keepSelection) {
        if (recording) {
            archiveStatusText = "Stop recording before editing the live session.";
            return false;
        }
        List<SessionPlacement> edited = buildEditedPlacements(placements, startMs, endMs, keepSelection);
        if (edited == null) {
            return false;
        }

        placements.clear();
        placements.addAll(edited);
        recalculateLiveSessionAfterEdit();
        archiveStatusText = keepSelection
            ? "Trimmed the live session to the selected range."
            : "Deleted the selected range from the live session.";
        return true;
    }

    private SavedSession editSavedSessionRange(String sessionId, long startMs, long endMs, boolean keepSelection) {
        SavedSession session = findSavedSession(sessionId);
        if (session == null) {
            archiveStatusText = "That saved session no longer exists.";
            return null;
        }

        List<SessionPlacement> edited = buildEditedPlacements(session.placements, startMs, endMs, keepSelection);
        if (edited == null) {
            return null;
        }

        session.placements = edited;
        refreshSavedSession(session);
        if (!saveSessionFile(session)) {
            archiveStatusText = "Could not update " + session.displayName + ".";
            return null;
        }

        reloadSavedSessions();
        archiveStatusText = keepSelection
            ? "Trimmed " + session.displayName + " to the selected range."
            : "Deleted the selected range from " + session.displayName + ".";
        return findSavedSession(session.id);
    }

    public String suggestSessionName(BridgingState state) {
        if (state == BridgingState.SPEED_BRIDGE) {
            return buildIndexedName("Speed Bridge Practice");
        }
        if (state == BridgingState.ONE_STACK) {
            return buildIndexedName("One Stack Practice");
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.US);
        format.setTimeZone(TimeZone.getDefault());
        return "Session " + format.format(new Date());
    }

    public DrillPlan generateDrillPlan(BridgeLabConfig config) {
        ReviewStats stats = getReviewStats();
        if (!stats.hasData()) {
            return new DrillPlan(
                "Not enough data",
                "Record a short run to unlock coaching.",
                "Open Session and start a named recording before you practice.",
                "Aim for 20+ confirmed placements so the review has enough signal.",
                "Compare stays empty until you select two saved sessions.",
                config.getTargetIntervalMs(),
                config.getTolerancePercent(),
                false,
                false
            );
        }

        if (stats.oneStackCount > stats.speedBridgeCount) {
            return new DrillPlan(
                "This session reads as One Stack.",
                String.format(Locale.US, "%.0f%% of confirmed placements gained height in a staircase pattern.", stats.getOneStackPercent()),
                "If you want Speed Bridge, flatten the window so horizontal extension wins over upward gain.",
                "One Stack now needs repeated staircase gain, not just one isolated upward bump.",
                "Use Compare to see which session reaches a stable horizontal pattern earlier.",
                config.getTargetIntervalMs(),
                config.getTolerancePercent(),
                false,
                false
            );
        }

        if (stats.speedBridgeCount > stats.oneStackCount) {
            return new DrillPlan(
                "This session reads as Speed Bridge.",
                String.format(Locale.US, "%.0f%% of confirmed placements stayed mostly horizontal and outward.", stats.getSpeedBridgePercent()),
                "Keep the path flat so the recent placement window stays low-vertical.",
                "Speed Bridge now accepts straight, diagonal, and sideways-safe variants without hardcoding one crouch key.",
                stats.idleCount > 0
                    ? "Mixed placements still fall back to Idle when the pattern is noisy or turns into forward placing."
                    : "The detector stayed stable because the recent window kept a clear bridge-like pattern.",
                config.getTargetIntervalMs(),
                config.getTolerancePercent(),
                false,
                false
            );
        }

        return new DrillPlan(
            "The detector stayed in Idle too often.",
            String.format(Locale.US, "%.0f%% of confirmed placements were still mixed or forward-run biased.", stats.getIdlePercent()),
            "Keep either a clear horizontal bridge pattern or a repeated staircase pattern for several confirmed placements.",
            "Forward placing under or ahead of the player intentionally stays in Idle.",
            "Use Reviews and Compare to check when a saved run locks in faster.",
            config.getTargetIntervalMs(),
            config.getTolerancePercent(),
            false,
            false
        );
    }

    private SavedSession buildCurrentSession(BridgeLabConfig config, long savedAt) {
        SavedSession savedSession = new SavedSession();
        savedSession.id = currentSessionId == null || currentSessionId.isEmpty() ? UUID.randomUUID().toString() : currentSessionId;
        savedSession.fileName = getSessionFileName(savedSession.id);
        savedSession.displayName = getDisplaySessionName();
        savedSession.label = savedSession.displayName;
        savedSession.notes = currentSessionNote;
        savedSession.createdAtMs = savedAt > 0L ? savedAt : System.currentTimeMillis();
        savedSession.sessionStartMs = sessionStartMs > 0L ? sessionStartMs : savedSession.createdAtMs;
        savedSession.sessionEndMs = getEffectiveEndMs();
        savedSession.duration = getDuration();
        savedSession.targetIntervalMs = config == null ? 0L : config.getTargetIntervalMs();
        savedSession.tolerancePercent = config == null ? 0.0D : config.getTolerancePercent();
        savedSession.theme = config == null || config.getTheme() == null ? "" : config.getTheme().name();
        savedSession.placements = new ArrayList<SessionPlacement>(placements);
        savedSession.placementCount = savedSession.placements.size();
        savedSession.cachedStats = computeReviewStats(savedSession.placements, savedSession.duration);
        savedSession.summaryTag = savedSession.cachedStats.summaryTag;
        return savedSession;
    }

    private ReviewStats computeReviewStats(List<SessionPlacement> sourcePlacements, double duration) {
        ReviewStats stats = new ReviewStats();
        if (sourcePlacements == null || sourcePlacements.isEmpty()) {
            stats.summaryTag = "Idle-heavy";
            return stats;
        }

        long averageInterval = getAverageInterval(sourcePlacements);
        stats.duration = duration;
        stats.placements = sourcePlacements.size();
        stats.avgInterval = averageInterval;
        stats.stdDev = computeStdDev(sourcePlacements, averageInterval);
        stats.averagePlacementsPerSecond = duration > 0.0D ? stats.placements / duration : 0.0D;

        int placementRateTotal = 0;
        double horizontalTotal = 0.0D;
        double verticalTotal = 0.0D;
        double confidenceTotal = 0.0D;

        for (int index = 0; index < sourcePlacements.size(); index++) {
            SessionPlacement placement = sourcePlacements.get(index);
            if (placement.classification == PlacementClassification.ONE_STACK) {
                stats.oneStackCount++;
            } else if (placement.classification == PlacementClassification.SPEED_BRIDGE) {
                stats.speedBridgeCount++;
            } else {
                stats.idleCount++;
            }

            double weight = computeSummaryWeight(sourcePlacements, index);
            stats.weightedPlacements += weight;
            if (placement.classification == PlacementClassification.ONE_STACK) {
                stats.weightedOneStackCount += weight;
            } else if (placement.classification == PlacementClassification.SPEED_BRIDGE) {
                stats.weightedSpeedBridgeCount += weight;
            } else {
                stats.weightedIdleCount += weight;
            }
            placementRateTotal += placement.placementsPerSecond;
            horizontalTotal += placement.horizontalDistance;
            verticalTotal += placement.verticalDelta;
            confidenceTotal += placement.confidence;
        }

        stats.averageWindowPlacementsPerSecond = stats.placements > 0
            ? (double) placementRateTotal / stats.placements : 0.0D;
        stats.averageHorizontalDistance = stats.placements > 0
            ? horizontalTotal / stats.placements : 0.0D;
        stats.averageVerticalDelta = stats.placements > 0
            ? verticalTotal / stats.placements : 0.0D;
        stats.averageConfidence = stats.placements > 0
            ? confidenceTotal / stats.placements : 0.0D;
        stats.summaryTag = buildSummaryTag(stats);
        return stats;
    }

    private static PlacementMode parsePlacementMode(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return PlacementMode.IDLE;
        }

        String raw = json.getAsString();
        if ("NINJA".equalsIgnoreCase(raw)) {
            return PlacementMode.SPEED_BRIDGE;
        }
        if ("TOWER".equalsIgnoreCase(raw)) {
            return PlacementMode.ONE_STACK;
        }
        if ("HOLD".equalsIgnoreCase(raw) || "OTHER".equalsIgnoreCase(raw)) {
            return PlacementMode.IDLE;
        }

        try {
            return PlacementMode.valueOf(raw.toUpperCase(Locale.US));
        } catch (IllegalArgumentException ignored) {
            return PlacementMode.IDLE;
        }
    }

    private static PlacementClassification parsePlacementClassification(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return PlacementClassification.IDLE;
        }

        String raw = json.getAsString();
        if ("NINJA".equalsIgnoreCase(raw)) {
            return PlacementClassification.SPEED_BRIDGE;
        }
        if ("TOWER".equalsIgnoreCase(raw)) {
            return PlacementClassification.ONE_STACK;
        }
        if ("HOLD".equalsIgnoreCase(raw) || "OTHER".equalsIgnoreCase(raw) || "BAD".equalsIgnoreCase(raw)) {
            return PlacementClassification.IDLE;
        }

        try {
            return PlacementClassification.valueOf(raw.toUpperCase(Locale.US));
        } catch (IllegalArgumentException ignored) {
            return PlacementClassification.IDLE;
        }
    }

    private long getAverageInterval(List<SessionPlacement> sourcePlacements) {
        long sum = 0L;
        int count = 0;

        for (SessionPlacement placement : sourcePlacements) {
            if (placement.interval > 0L) {
                sum += placement.interval;
                count++;
            }
        }

        return count == 0 ? 0L : sum / count;
    }

    private double computeStdDev(List<SessionPlacement> sourcePlacements, long averageInterval) {
        if (averageInterval == 0L) {
            return 0.0D;
        }

        double sumSquaredDiff = 0.0D;
        int count = 0;

        for (SessionPlacement placement : sourcePlacements) {
            if (placement.interval > 0L) {
                double diff = placement.interval - averageInterval;
                sumSquaredDiff += diff * diff;
                count++;
            }
        }

        return count < 2 ? 0.0D : Math.sqrt(sumSquaredDiff / count);
    }

    private int[] buildPlacementsPerSecondSeries(List<SessionPlacement> sourcePlacements, long sourceStartMs,
                                                 long sourceEndMs, int segmentSeconds) {
        List<SessionSegment> segments = buildSegments(sourcePlacements, sourceStartMs, sourceEndMs, segmentSeconds);
        int[] series = new int[segments.size()];
        for (int index = 0; index < segments.size(); index++) {
            series[index] = segments.get(index).placementsPerSecond;
        }
        return series;
    }

    private int[] buildDominantModeSeries(List<SessionPlacement> sourcePlacements, long sourceStartMs,
                                          long sourceEndMs, int segmentSeconds) {
        List<SessionSegment> segments = buildSegments(sourcePlacements, sourceStartMs, sourceEndMs, segmentSeconds);
        int[] series = new int[segments.size()];
        for (int index = 0; index < segments.size(); index++) {
            SessionSegment segment = segments.get(index);
            if (segment.dominantClassification == PlacementClassification.SPEED_BRIDGE) {
                series[index] = 1;
            } else if (segment.dominantClassification == PlacementClassification.ONE_STACK) {
                series[index] = 2;
            } else {
                series[index] = 0;
            }
        }
        return series;
    }

    private int[] buildAverageConfidenceSeries(List<SessionPlacement> sourcePlacements, long sourceStartMs,
                                               long sourceEndMs, int segmentSeconds) {
        List<SessionSegment> segments = buildSegments(sourcePlacements, sourceStartMs, sourceEndMs, segmentSeconds);
        int[] series = new int[segments.size()];
        for (int index = 0; index < segments.size(); index++) {
            series[index] = (int) Math.round(segments.get(index).averageConfidence * 100.0D);
        }
        return series;
    }

    private List<SessionSegment> buildSegments(List<SessionPlacement> sourcePlacements, long sourceStartMs,
                                               long sourceEndMs, int segmentSeconds) {
        List<SessionSegment> segments = new ArrayList<SessionSegment>();
        if (sourcePlacements == null || sourcePlacements.isEmpty()) {
            return segments;
        }

        long effectiveStart = sourceStartMs > 0L ? sourceStartMs : sourcePlacements.get(0).timestamp;
        long effectiveEnd = Math.max(sourceEndMs, sourcePlacements.get(sourcePlacements.size() - 1).timestamp);
        long segmentDurationMs = getSegmentDurationMs(segmentSeconds);
        int segmentCount = Math.max(1, (int) Math.ceil(Math.max(segmentDurationMs, effectiveEnd - effectiveStart + 1L)
            / (double) segmentDurationMs));

        for (int index = 0; index < segmentCount; index++) {
            long startMs = effectiveStart + segmentDurationMs * index;
            long endMs = Math.min(effectiveEnd, startMs + segmentDurationMs - 1L);
            segments.add(new SessionSegment(index, startMs, endMs));
        }

        for (SessionPlacement placement : sourcePlacements) {
            long timestamp = placement.timestamp;
            if (timestamp < effectiveStart || timestamp > effectiveEnd) {
                continue;
            }
            int index = (int) ((timestamp - effectiveStart) / segmentDurationMs);
            if (index < 0) {
                continue;
            }
            if (index >= segments.size()) {
                index = segments.size() - 1;
            }
            segments.get(index).addPlacement(placement, segmentDurationMs);
        }

        for (SessionSegment segment : segments) {
            segment.finish(segmentDurationMs);
        }
        return segments;
    }

    private long getSegmentDurationMs(int segmentSeconds) {
        return Math.max(MIN_GRAPH_BUCKET_MS, Math.max(1, segmentSeconds) * 1000L);
    }

    private SavedSession readSession(File file) {
        Reader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(file), "UTF-8");
            SavedSession session = GSON.fromJson(reader, SavedSession.class);
            if (session == null) {
                return null;
            }

            normalizeSession(session, file);
            return session;
        } catch (IOException ignored) {
            return null;
        } catch (JsonParseException ignored) {
            return null;
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private List<SessionPlacement> buildEditedPlacements(List<SessionPlacement> sourcePlacements, long startMs, long endMs,
                                                         boolean keepSelection) {
        if (sourcePlacements == null || sourcePlacements.isEmpty()) {
            archiveStatusText = "There is no session data to edit.";
            return null;
        }

        long minimumTime = sourcePlacements.get(0).timestamp;
        long maximumTime = sourcePlacements.get(sourcePlacements.size() - 1).timestamp;
        long selectionStart = Math.max(minimumTime, Math.min(startMs, endMs));
        long selectionEnd = Math.min(maximumTime, Math.max(startMs, endMs));
        long removedDuration = Math.max(0L, selectionEnd - selectionStart + 1L);
        List<SessionPlacement> edited = new ArrayList<SessionPlacement>(sourcePlacements.size());
        boolean touchedAnyPlacement = false;
        boolean shiftedAnyPlacement = false;

        for (SessionPlacement placement : sourcePlacements) {
            boolean inSelection = placement.timestamp >= selectionStart && placement.timestamp <= selectionEnd;
            if (inSelection) {
                touchedAnyPlacement = true;
            }
            if (keepSelection ? inSelection : !inSelection) {
                SessionPlacement copy = placement.copy();
                if (!keepSelection
                    && removedDuration > 0L
                    && placement.timestamp > selectionEnd) {
                    copy.timestamp = Math.max(selectionStart, placement.timestamp - removedDuration);
                    shiftedAnyPlacement = true;
                }
                edited.add(copy);
            }
        }

        if (!touchedAnyPlacement && (keepSelection || !shiftedAnyPlacement)) {
            archiveStatusText = "The selected graph range does not contain any placements.";
            return null;
        }
        if (edited.isEmpty()) {
            archiveStatusText = "That edit would remove the whole session, so it was canceled.";
            return null;
        }

        reflowEditedPlacements(edited);
        return edited;
    }

    private void recalculateLiveSessionAfterEdit() {
        if (placements.isEmpty()) {
            clearSession();
            return;
        }
        sessionStartMs = placements.get(0).timestamp;
        sessionEndMs = placements.get(placements.size() - 1).timestamp;
        cachedStats = null;
        invalidateLiveCaches();
    }

    private void refreshSavedSession(SavedSession session) {
        if (session == null) {
            return;
        }
        if (session.placements == null) {
            session.placements = new ArrayList<SessionPlacement>();
        }
        session.placementCount = session.placements.size();
        if (session.placements.isEmpty()) {
            session.duration = 0.0D;
            session.sessionStartMs = session.createdAtMs;
            session.sessionEndMs = session.createdAtMs;
            session.cachedStats = new ReviewStats();
            session.cachedStats.summaryTag = "Idle-heavy";
            session.summaryTag = session.cachedStats.summaryTag;
        } else {
            session.sessionStartMs = session.placements.get(0).timestamp;
            session.sessionEndMs = session.placements.get(session.placements.size() - 1).timestamp;
            session.duration = Math.max(0.0D, (session.sessionEndMs - session.sessionStartMs) / 1000.0D);
            session.cachedStats = computeReviewStats(session.placements, session.duration);
            session.summaryTag = session.cachedStats.summaryTag;
        }
        session.cachedPlacementsPerSecondSeries = null;
        session.cachedDominantModeSeries = null;
        session.cachedConfidenceSeries = null;
        session.cachedSegments = null;
        session.cachedSeriesPlacementCount = -1;
        session.cachedSeriesEndMs = Long.MIN_VALUE;
        session.cachedSeriesSegmentSeconds = -1;
    }

    private void reflowEditedPlacements(List<SessionPlacement> editedPlacements) {
        if (editedPlacements == null || editedPlacements.isEmpty()) {
            return;
        }

        long fallbackInterval = Math.max(1L, getAverageInterval(editedPlacements));
        long timestamp = editedPlacements.get(0).timestamp;
        SessionPlacement previous = null;

        for (int index = 0; index < editedPlacements.size(); index++) {
            SessionPlacement placement = editedPlacements.get(index);
            if (index == 0) {
                placement.interval = 0L;
                placement.dx = 0;
                placement.dy = 0;
                placement.dz = 0;
                placement.horizontalDistance = 0.0D;
                placement.verticalDelta = 0.0D;
                placement.placementsPerSecond = placement.placementsPerSecond > 0 ? placement.placementsPerSecond : 0;
                previous = placement;
                continue;
            }

            long timestampDelta = Math.max(1L, placement.timestamp - previous.timestamp);
            long nextInterval = timestampDelta > 0L
                ? timestampDelta
                : placement.interval > 0L ? placement.interval : fallbackInterval;
            timestamp += Math.max(1L, nextInterval);
            placement.timestamp = timestamp;
            placement.interval = nextInterval;
            placement.dx = placement.x - previous.x;
            placement.dy = placement.y - previous.y;
            placement.dz = placement.z - previous.z;
            placement.horizontalDistance = Math.sqrt(placement.dx * placement.dx + placement.dz * placement.dz);
            placement.verticalDelta = placement.dy;
            placement.placementsPerSecond = placement.interval > 0L
                ? (int) Math.round(1000.0D / Math.max(1L, placement.interval))
                : previous.placementsPerSecond;
            previous = placement;
        }
    }

    private void normalizeSession(SavedSession session, File file) {
        session.fileName = file.getName();
        if (session.id == null || session.id.isEmpty()) {
            session.id = stripJsonExtension(file.getName());
        }
        if (session.displayName == null || session.displayName.isEmpty()) {
            session.displayName = (session.label == null || session.label.isEmpty()) ? session.id : session.label;
        }
        session.label = session.displayName;
        if (session.notes == null) {
            session.notes = "";
        }
        if (session.placements == null) {
            session.placements = new ArrayList<SessionPlacement>();
        }
        if (session.createdAtMs <= 0L) {
            session.createdAtMs = file.lastModified();
        }
        if (session.sessionStartMs <= 0L && !session.placements.isEmpty()) {
            session.sessionStartMs = session.placements.get(0).timestamp;
        }
        if (session.sessionEndMs <= 0L && !session.placements.isEmpty()) {
            session.sessionEndMs = session.placements.get(session.placements.size() - 1).timestamp;
        }
        if (session.duration <= 0.0D && session.sessionStartMs > 0L && session.sessionEndMs >= session.sessionStartMs) {
            session.duration = (session.sessionEndMs - session.sessionStartMs) / 1000.0D;
        }
        refreshSavedSession(session);
    }

    private boolean saveSessionFile(SavedSession session) {
        if (session == null) {
            return false;
        }
        if (!sessionsDirectory.isDirectory() && !sessionsDirectory.mkdirs()) {
            return false;
        }

        File finalFile = new File(sessionsDirectory, getSessionFileName(session.id));
        File tempFile = new File(sessionsDirectory, getSessionFileName(session.id) + ".tmp");
        Writer writer = null;

        try {
            writer = new OutputStreamWriter(new FileOutputStream(tempFile), "UTF-8");
            GSON.toJson(session, writer);
            writer.flush();
        } catch (IOException ignored) {
            return false;
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }

        if (finalFile.exists() && !finalFile.delete()) {
            tempFile.delete();
            return false;
        }
        if (!tempFile.renameTo(finalFile)) {
            tempFile.delete();
            return false;
        }
        return true;
    }

    private long getEffectiveEndMs() {
        if (recording) {
            return System.currentTimeMillis();
        }
        if (sessionEndMs > 0L) {
            return sessionEndMs;
        }
        if (!placements.isEmpty()) {
            return placements.get(placements.size() - 1).timestamp;
        }
        return sessionStartMs;
    }

    private String buildIndexedName(String prefix) {
        int highest = 0;
        for (SavedSession session : savedSessions) {
            if (session == null || session.displayName == null) {
                continue;
            }
            String name = session.displayName.trim();
            if (!name.startsWith(prefix + " ")) {
                continue;
            }
            String suffix = name.substring(prefix.length()).trim();
            try {
                highest = Math.max(highest, Integer.parseInt(suffix));
            } catch (NumberFormatException ignored) {
            }
        }
        return prefix + " " + (highest + 1);
    }

    private String buildFallbackSessionName() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.US);
        format.setTimeZone(TimeZone.getDefault());
        return "Session " + format.format(new Date());
    }

    private String normalizeSessionName(String sessionName) {
        String trimmed = sessionName == null ? "" : sessionName.trim();
        return trimmed.isEmpty() ? buildFallbackSessionName() : trimmed;
    }

    private String normalizeNote(String note) {
        return note == null ? "" : note.trim();
    }

    private String stripJsonExtension(String fileName) {
        return fileName != null && fileName.endsWith(".json")
            ? fileName.substring(0, fileName.length() - 5)
            : fileName;
    }

    private String getSessionFileName(String sessionId) {
        return sessionId + ".json";
    }

    private String buildSummaryTag(ReviewStats stats) {
        if (stats == null || !stats.hasData()) {
            return "Idle-heavy";
        }
        double weightedTotal = stats.weightedPlacements;
        if (weightedTotal <= 0.0D) {
            return "Idle-heavy";
        }
        double speedBridgeWeight = stats.weightedSpeedBridgeCount / weightedTotal;
        double oneStackWeight = stats.weightedOneStackCount / weightedTotal;
        
        // Use weighted dominance for clearer classification
        if (oneStackWeight > speedBridgeWeight) {
            return "One Stack";
        }
        
        if (speedBridgeWeight > oneStackWeight) {
            return "Speed Bridge";
        }
        
        return "Mixed";
    }

    private double computeSummaryWeight(List<SessionPlacement> placements, int index) {
        SessionPlacement placement = placements.get(index);
        double weight = 1.0D;
        if (index < 2) {
            weight *= 0.35D;
        } else if (index == 2) {
            weight *= 0.70D;
        }

        double confidence = clamp01(placement.confidence);
        weight *= 0.55D + confidence * 0.45D;

        int streak = getClassificationStreak(placements, index);
        if (streak >= 3) {
            weight *= 1.20D;
        } else if (streak == 2) {
            weight *= 1.08D;
        } else {
            weight *= 0.78D;
        }

        PlacementClassification previous = index > 0 ? placements.get(index - 1).classification : null;
        PlacementClassification next = index + 1 < placements.size() ? placements.get(index + 1).classification : null;
        if (placement.classification == PlacementClassification.IDLE
            && previous != null
            && previous == next
            && previous != PlacementClassification.IDLE) {
            weight *= 0.28D;
        }

        if (placement.classification == PlacementClassification.SPEED_BRIDGE) {
            if (placement.horizontalDistance >= Math.max(0.80D, Math.abs(placement.verticalDelta) * 1.55D)) {
                weight *= 1.12D;
            }
        } else if (placement.classification == PlacementClassification.ONE_STACK) {
            if (placement.verticalDelta >= Math.max(0.90D, placement.horizontalDistance * 0.55D)) {
                weight *= 1.15D;
            } else if (placement.verticalDelta <= 0.0D) {
                weight *= 0.40D;
            }
        }

        return Math.max(0.10D, weight);
    }

    private int getClassificationStreak(List<SessionPlacement> placements, int index) {
        PlacementClassification classification = placements.get(index).classification;
        int streak = 1;
        for (int left = index - 1; left >= 0; left--) {
            if (placements.get(left).classification != classification) {
                break;
            }
            streak++;
        }
        for (int right = index + 1; right < placements.size(); right++) {
            if (placements.get(right).classification != classification) {
                break;
            }
            streak++;
        }
        return streak;
    }

    private void invalidateLiveCaches() {
        cachedCurrentSeries = new int[0];
        cachedCurrentModeSeries = new int[0];
        cachedCurrentConfidenceSeries = new int[0];
        cachedCurrentSeriesPlacementCount = -1;
        cachedCurrentSeriesBucket = Long.MIN_VALUE;
        cachedCurrentSeriesSegmentSeconds = -1;
    }

    private double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    public static class DrillPlan {
        public final String mainIssue;
        public final String summary;
        public final String actionOne;
        public final String actionTwo;
        public final String actionThree;
        public final long recommendedTarget;
        public final double recommendedTolerance;
        public final boolean enableCueSound;
        public final boolean enableGuidedMode;

        public DrillPlan(String mainIssue, String summary, String actionOne, String actionTwo,
                         String actionThree, long recommendedTarget, double recommendedTolerance,
                         boolean enableCueSound, boolean enableGuidedMode) {
            this.mainIssue = mainIssue;
            this.summary = summary;
            this.actionOne = actionOne;
            this.actionTwo = actionTwo;
            this.actionThree = actionThree;
            this.recommendedTarget = recommendedTarget;
            this.recommendedTolerance = recommendedTolerance;
            this.enableCueSound = enableCueSound;
            this.enableGuidedMode = enableGuidedMode;
        }
    }

    public static class ReviewStats {
        public double duration;
        public int placements;
        public long avgInterval;
        public double stdDev;
        public double averagePlacementsPerSecond;
        public double averageWindowPlacementsPerSecond;
        public int oneStackCount;
        public int speedBridgeCount;
        public int idleCount;
        public double weightedPlacements;
        public double weightedOneStackCount;
        public double weightedSpeedBridgeCount;
        public double weightedIdleCount;
        public double averageHorizontalDistance;
        public double averageVerticalDelta;
        public double averageConfidence;
        public String summaryTag;

        public boolean hasData() {
            return placements > 0;
        }

        public double getOneStackPercent() {
            return weightedPlacements > 0.0D ? weightedOneStackCount * 100.0D / weightedPlacements
                : placements > 0 ? oneStackCount * 100.0D / placements : 0.0D;
        }

        public double getSpeedBridgePercent() {
            return weightedPlacements > 0.0D ? weightedSpeedBridgeCount * 100.0D / weightedPlacements
                : placements > 0 ? speedBridgeCount * 100.0D / placements : 0.0D;
        }

        public double getIdlePercent() {
            return weightedPlacements > 0.0D ? weightedIdleCount * 100.0D / weightedPlacements
                : placements > 0 ? idleCount * 100.0D / placements : 0.0D;
        }
    }

    public static class SavedSession {
        public String id;
        public String fileName;
        public String displayName;
        public String label;
        public String notes;
        public long createdAtMs;
        public long sessionStartMs;
        public long sessionEndMs;
        public double duration;
        public int placementCount;
        public String summaryTag;
        public long targetIntervalMs;
        public double tolerancePercent;
        public String theme;
        public ReviewStats cachedStats;
        public List<SessionPlacement> placements = new ArrayList<SessionPlacement>();
        public transient int[] cachedPlacementsPerSecondSeries;
        public transient int[] cachedDominantModeSeries;
        public transient int[] cachedConfidenceSeries;
        public transient List<SessionSegment> cachedSegments;
        public transient int cachedSeriesPlacementCount = -1;
        public transient long cachedSeriesEndMs = Long.MIN_VALUE;
        public transient int cachedSeriesSegmentSeconds = -1;
    }

    public static class SessionSegment {
        public final int index;
        public final long startMs;
        public final long endMs;
        public int placementCount;
        public int placementsPerSecond;
        public double averageConfidence;
        public double averageHorizontalDistance;
        public double averageVerticalDelta;
        public double speedBridgePercent;
        public double oneStackPercent;
        public double idlePercent;
        public PlacementClassification dominantClassification = PlacementClassification.IDLE;

        private int speedBridgeCount;
        private int oneStackCount;
        private int idleCount;
        private double confidenceSum;
        private double horizontalSum;
        private double verticalSum;

        public SessionSegment(int index, long startMs, long endMs) {
            this.index = index;
            this.startMs = startMs;
            this.endMs = endMs;
        }

        private void addPlacement(SessionPlacement placement, long segmentDurationMs) {
            placementCount++;
            confidenceSum += placement.confidence;
            horizontalSum += placement.horizontalDistance;
            verticalSum += placement.verticalDelta;
            if (placement.classification == PlacementClassification.SPEED_BRIDGE) {
                speedBridgeCount++;
            } else if (placement.classification == PlacementClassification.ONE_STACK) {
                oneStackCount++;
            } else {
                idleCount++;
            }
            placementsPerSecond = (int) Math.round(placementCount * 1000.0D / Math.max(1L, segmentDurationMs));
        }

        private void finish(long segmentDurationMs) {
            placementsPerSecond = (int) Math.round(placementCount * 1000.0D / Math.max(1L, segmentDurationMs));
            if (placementCount <= 0) {
                dominantClassification = PlacementClassification.IDLE;
                return;
            }
            averageConfidence = confidenceSum / placementCount;
            averageHorizontalDistance = horizontalSum / placementCount;
            averageVerticalDelta = verticalSum / placementCount;
            speedBridgePercent = speedBridgeCount * 100.0D / placementCount;
            oneStackPercent = oneStackCount * 100.0D / placementCount;
            idlePercent = idleCount * 100.0D / placementCount;
            dominantClassification = idleCount >= Math.max(speedBridgeCount, oneStackCount)
                ? PlacementClassification.IDLE
                : speedBridgeCount >= oneStackCount ? PlacementClassification.SPEED_BRIDGE : PlacementClassification.ONE_STACK;
        }
    }

    public static class SessionPlacement {
        public long timestamp;
        public long interval;
        public int x;
        public int y;
        public int z;
        public int dx;
        public int dy;
        public int dz;
        public double horizontalDistance;
        public double verticalDelta;
        public double playerHorizontalSpeed;
        public double confidence;
        public PlacementMode mode;
        public PlacementClassification classification;
        public int placementsPerSecond;
        public String hint;

        public static SessionPlacement fromEvent(PlacementEvent event) {
            SessionPlacement placement = new SessionPlacement();
            placement.timestamp = event.timestamp;
            placement.interval = event.interval;
            placement.x = event.pos.getX();
            placement.y = event.pos.getY();
            placement.z = event.pos.getZ();
            placement.dx = (int) Math.round(event.dx);
            placement.dy = (int) Math.round(event.dy);
            placement.dz = (int) Math.round(event.dz);
            placement.horizontalDistance = event.horizontalDistance;
            placement.verticalDelta = event.verticalDelta;
            placement.playerHorizontalSpeed = event.playerHorizontalSpeed;
            placement.confidence = event.confidence;
            placement.mode = event.mode;
            placement.classification = event.classification;
            placement.placementsPerSecond = event.placementsPerSecond;
            placement.hint = event.hint;
            return placement;
        }

        public SessionPlacement copy() {
            SessionPlacement copy = new SessionPlacement();
            copy.timestamp = timestamp;
            copy.interval = interval;
            copy.x = x;
            copy.y = y;
            copy.z = z;
            copy.dx = dx;
            copy.dy = dy;
            copy.dz = dz;
            copy.horizontalDistance = horizontalDistance;
            copy.verticalDelta = verticalDelta;
            copy.playerHorizontalSpeed = playerHorizontalSpeed;
            copy.confidence = confidence;
            copy.mode = mode;
            copy.classification = classification;
            copy.placementsPerSecond = placementsPerSecond;
            copy.hint = hint;
            return copy;
        }
    }
}
