package cxwb.bridgelab.features.detection;

/**
 * Developer-set ground truth labels for tuning detection.
 */
public enum GroundTruthLabel {
    SPEED_BRIDGE("Speed Bridge"),
    ONE_STACK("One Stack");

    private final String displayName;

    GroundTruthLabel(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static GroundTruthLabel fromString(String value, GroundTruthLabel fallback) {
        if (value == null) {
            return fallback;
        }

        if ("NINJA".equalsIgnoreCase(value)) {
            return SPEED_BRIDGE;
        }
        if ("TOWER".equalsIgnoreCase(value)) {
            return ONE_STACK;
        }
        if ("HOLD".equalsIgnoreCase(value) || "OTHER".equalsIgnoreCase(value)) {
            return fallback;
        }

        for (GroundTruthLabel label : values()) {
            if (label.name().equalsIgnoreCase(value)) {
                return label;
            }
        }
        return fallback;
    }
}
