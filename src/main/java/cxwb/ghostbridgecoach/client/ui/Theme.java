package cxwb.ghostbridgecoach.client.ui;

/**
 * Visual themes for the panel and HUD.
 */
public enum Theme {
    DARK("Dark", "Dark"),
    LIGHT("Light", "Light");

    private final String displayName;
    private final String chipLabel;

    Theme(String displayName, String chipLabel) {
        this.displayName = displayName;
        this.chipLabel = chipLabel;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getChipLabel() {
        return chipLabel;
    }

    public Theme next() {
        int next = ordinal() + 1;
        return values()[next >= values().length ? 0 : next];
    }

    public static Theme fromString(String value, Theme fallback) {
        if (value == null) {
            return fallback;
        }
        if ("GLASS".equalsIgnoreCase(value) || "MINECRAFT".equalsIgnoreCase(value) || "GREEN".equalsIgnoreCase(value)) {
            return DARK;
        }

        for (Theme theme : values()) {
            if (theme.name().equalsIgnoreCase(value)) {
                return theme;
            }
        }
        return fallback;
    }
}
