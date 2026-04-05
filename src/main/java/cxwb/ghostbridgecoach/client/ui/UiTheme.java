package cxwb.ghostbridgecoach.client.ui;

/**
 * Shared theme palette for the panel and HUD.
 */
public final class UiTheme {

    public static final int DEFAULT_PANEL_WIDTH = 720;
    public static final int DEFAULT_PANEL_HEIGHT = 520;
    public static final int MIN_PANEL_WIDTH = 620;
    public static final int MIN_PANEL_HEIGHT = 400;
    public static final int SECTION_GAP = 12;
    public static final int PADDING = 14;
    public static final int PANEL_RADIUS = 14;
    public static final int CARD_RADIUS = 11;

    private static final UiTheme GLASS = new UiTheme(
        Theme.GLASS,
        true,
        0x8A0C1118,
        0xC4141B24,
        0x300E141D,
        0x3AFFFFFF,
        0x2EFFFFFF,
        0x00FFFFFF,
        0xB81B2430,
        0x34FFFFFF,
        0x25FFFFFF,
        0x00FFFFFF,
        0x5A1B2431,
        0x6F2B3647,
        0x6A61C7FF,
        0x9E61C7FF,
        0xFFF3F8FF,
        0xFFC8D3DF,
        0xFF9EAFBF,
        0xFF62D78F,
        0xFFFF756A,
        0xFFFFC066,
        0xFF73BBFF,
        0x40131A23,
        0x8861C7FF,
        0x25303B4D,
        0x45323B49,
        0x5661C7FF,
        0x33FFFFFF,
        0x18000000,
        0x28000000,
        0x12FFFFFF,
        0x24FFFFFF,
        0x74FFFFFF,
        0x4B121820,
        0x70FFFFFF,
        0x1E0C1117
    );

    private static final UiTheme MINECRAFT = new UiTheme(
        Theme.MINECRAFT,
        false,
        0xAA060709,
        0xE4262626,
        0xFF050505,
        0xFF555555,
        0x44101010,
        0x00101010,
        0xEE1A1A1A,
        0xFF4A4A4A,
        0x442A2A2A,
        0x00101010,
        0xFF101010,
        0xFF1E1E1E,
        0xFF57A9FF,
        0xFF78BEFF,
        0xFFF2F2F2,
        0xFFD0D0D0,
        0xFF9A9A9A,
        0xFF6FD15F,
        0xFFFF6558,
        0xFFFFB03D,
        0xFF5FA8FF,
        0xFF151515,
        0xFF5A95D0,
        0xFF262626,
        0xFF303030,
        0xFF447BB0,
        0xFF6A6A6A,
        0x34000000,
        0x52000000,
        0x00000000,
        0x00000000,
        0x99555555,
        0xEE111111,
        0xFF4F4F4F,
        0xFF202020
    );

    public final Theme theme;
    public final boolean glass;
    public final int overlay;
    public final int panelFill;
    public final int panelShadow;
    public final int panelBorder;
    public final int panelHighlightStart;
    public final int panelHighlightEnd;
    public final int cardFill;
    public final int cardBorder;
    public final int cardHighlightStart;
    public final int cardHighlightEnd;
    public final int pill;
    public final int pillHover;
    public final int accentFill;
    public final int accentStrong;
    public final int text;
    public final int subtle;
    public final int muted;
    public final int success;
    public final int error;
    public final int warning;
    public final int hold;
    public final int toggleOff;
    public final int toggleOn;
    public final int tabIdle;
    public final int tabHover;
    public final int tabActive;
    public final int scrollTrack;
    public final int scrollThumb;
    public final int shadowSoft;
    public final int shadowHard;
    public final int noiseColor;
    public final int hintFill;
    public final int hintBorder;
    public final int graphBackdrop;
    public final int graphInset;

    private UiTheme(Theme theme, boolean glass, int overlay, int panelFill, int panelShadow,
                    int panelBorder, int panelHighlightStart, int panelHighlightEnd, int cardFill,
                    int cardBorder, int cardHighlightStart, int cardHighlightEnd, int pill,
                    int pillHover, int accentFill, int accentStrong, int text, int subtle,
                    int muted, int success, int error, int warning, int hold, int toggleOff,
                    int toggleOn, int tabIdle, int tabHover, int tabActive, int scrollTrack,
                    int scrollThumb, int shadowSoft, int shadowHard, int noiseColor,
                    int hintFill, int hintBorder, int graphBackdrop, int graphInset) {
        this.theme = theme;
        this.glass = glass;
        this.overlay = overlay;
        this.panelFill = panelFill;
        this.panelShadow = panelShadow;
        this.panelBorder = panelBorder;
        this.panelHighlightStart = panelHighlightStart;
        this.panelHighlightEnd = panelHighlightEnd;
        this.cardFill = cardFill;
        this.cardBorder = cardBorder;
        this.cardHighlightStart = cardHighlightStart;
        this.cardHighlightEnd = cardHighlightEnd;
        this.pill = pill;
        this.pillHover = pillHover;
        this.accentFill = accentFill;
        this.accentStrong = accentStrong;
        this.text = text;
        this.subtle = subtle;
        this.muted = muted;
        this.success = success;
        this.error = error;
        this.warning = warning;
        this.hold = hold;
        this.toggleOff = toggleOff;
        this.toggleOn = toggleOn;
        this.tabIdle = tabIdle;
        this.tabHover = tabHover;
        this.tabActive = tabActive;
        this.scrollTrack = scrollTrack;
        this.scrollThumb = scrollThumb;
        this.shadowSoft = shadowSoft;
        this.shadowHard = shadowHard;
        this.noiseColor = noiseColor;
        this.hintFill = hintFill;
        this.hintBorder = hintBorder;
        this.graphBackdrop = graphBackdrop;
        this.graphInset = graphInset;
    }

    public static UiTheme resolve(Theme theme) {
        return theme == Theme.MINECRAFT ? MINECRAFT : GLASS;
    }
}
