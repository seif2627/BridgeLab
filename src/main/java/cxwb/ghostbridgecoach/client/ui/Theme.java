package cxwb.ghostbridgecoach.client.ui;

/**
 * Visual themes for the panel and HUD.
 */
public enum Theme {
    MINECRAFT("Classic"),
    GLASS("BridgeLab");

    private final String displayName;

    Theme(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Theme next() {
        return this == GLASS ? MINECRAFT : GLASS;
    }

    public static Theme fromString(String value, Theme fallback) {
        if (value == null) {
            return fallback;
        }

        for (Theme theme : values()) {
            if (theme.name().equalsIgnoreCase(value)) {
                return theme;
            }
        }
        return fallback;
    }
}
