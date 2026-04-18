package cxwb.ghostbridgecoach.client.ui;

/**
 * Shared theme palette for the panel and HUD.
 */
public final class UiTheme {

    public static final int DEFAULT_PANEL_WIDTH = 720;
    public static final int DEFAULT_PANEL_HEIGHT = 520;
    public static final int MIN_PANEL_WIDTH = 620;
    public static final int MIN_PANEL_HEIGHT = 400;
    public static final int SECTION_GAP = 10;
    public static final int PADDING = 16;
    public static final int PANEL_RADIUS = 12;
    public static final int CARD_RADIUS = 8;

    private static final UiTheme GLASS = new UiTheme(
        Theme.GLASS,
        true,
        0xB00F172A,
        0xF20F172A,
        0x33000000,
        0x33FFFFFF,
        0x14FFFFFF,
        0x00FFFFFF,
        0xF01E293B,
        0x22FFFFFF,
        0x10FFFFFF,
        0x00FFFFFF,
        0x661E293B,
        0xAA334155,
        0xC022C55E,
        0xFF22C55E,
        0xFFFFFFFF,
        0xFFCBD5E1,
        0xFF94A3B8,
        0xFF22C55E,
        0xFFFF756A,
        0xFFFFC066,
        0xFF86EFAC,
        0x451E293B,
        0xFF22C55E,
        0x331E293B,
        0x4A334155,
        0x3322C55E,
        0x26FFFFFF,
        0x18000000,
        0x28000000,
        0x08FFFFFF,
        0x1CFFFFFF,
        0x3322C55E,
        0xE00F172A,
        0x6634D399,
        0x321E293B
    );

    private static final UiTheme MINECRAFT = new UiTheme(
        Theme.MINECRAFT,
        false,
        0xAA0F172A,
        0xE40F172A,
        0xFF050505,
        0xFF555555,
        0x44101010,
        0x00101010,
        0xEE1E293B,
        0xFF334155,
        0x442A2A2A,
        0x00101010,
        0xFF0F172A,
        0xFF1E293B,
        0xFF22C55E,
        0xFF22C55E,
        0xFFFFFFFF,
        0xFFCBD5E1,
        0xFF94A3B8,
        0xFF22C55E,
        0xFFFF6558,
        0xFFFFB03D,
        0xFF86EFAC,
        0xFF111827,
        0xFF22C55E,
        0xFF1E293B,
        0xFF334155,
        0xFF22C55E,
        0xFF64748B,
        0x34000000,
        0x52000000,
        0x00000000,
        0x00000000,
        0x99334155,
        0xEE0F172A,
        0xFF334155,
        0xFF1E293B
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
