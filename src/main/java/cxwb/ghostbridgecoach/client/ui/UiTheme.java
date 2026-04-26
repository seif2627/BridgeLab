package cxwb.ghostbridgecoach.client.ui;

/**
 * Shared theme palette for the panel and HUD.
 */
public final class UiTheme {

    public static final int DEFAULT_PANEL_WIDTH = 1044;
    public static final int DEFAULT_PANEL_HEIGHT = 525;
    public static final int MIN_PANEL_WIDTH = 900;
    public static final int MIN_PANEL_HEIGHT = 452;
    public static final int SECTION_GAP = 19;
    public static final int PADDING = 16;
    public static final int PANEL_RADIUS = 16;
    public static final int CARD_RADIUS = 12;
    public static final int NAV_RADIUS = 7;
    public static final int CONTROL_RADIUS = 6;

    private static final UiTheme DARK = new UiTheme(
        Theme.DARK,
        true,
        0xAE06090F,
        0xF411171C,
        0x54000000,
        0x26FFFFFF,
        0x18FFFFFF,
        0x00000000,
        0xE6151C22,
        0x1EFFFFFF,
        0xF411171C,
        0x1AFFFFFF,
        0xF01A2229,
        0x22FFFFFF,
        0xEF1A2229,
        0x22FFFFFF,
        0x59232D32,
        0x1AFFFFFF,
        0x14FFFFFF,
        0x00000000,
        0x77232D32,
        0x26FFFFFF,
        0x10FFFFFF,
        0x001E293B,
        0xB2232D32,
        0xCC2A353D,
        0x2C22C55E,
        0x16FFFFFF,
        0xD822C55E,
        0xFF22C55E,
        0xFFFFFFFF,
        0xFFF8FAFC,
        0xFF94A3B8,
        0xFF22C55E,
        0xFFEF4444,
        0xFFF59E0B,
        0xFF86EFAC,
        0x66334155,
        0xFF22C55E,
        0x14232D32,
        0x901A2229,
        0xB022C55E,
        0x1B0F172A,
        0xFF64748B,
        0x1E000000,
        0x38000000,
        0x00000000,
        0xED1A2229,
        0x22FFFFFF,
        0xFF11171C,
        0xFF182128
    );

    public final Theme theme;
    public final boolean glass;
    public final int overlay;
    public final int panelFill;
    public final int panelShadow;
    public final int panelBorder;
    public final int panelHighlightStart;
    public final int panelHighlightEnd;
    public final int sidebarFill;
    public final int sidebarBorder;
    public final int pageFill;
    public final int pageBorder;
    public final int controlFill;
    public final int controlBorder;
    public final int fieldFill;
    public final int fieldBorder;
    public final int paneFill;
    public final int paneBorder;
    public final int paneHighlightStart;
    public final int paneHighlightEnd;
    public final int cardFill;
    public final int cardBorder;
    public final int cardHighlightStart;
    public final int cardHighlightEnd;
    public final int pill;
    public final int pillHover;
    public final int accentSoft;
    public final int separator;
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
                    int panelBorder, int panelHighlightStart, int panelHighlightEnd,
                    int sidebarFill, int sidebarBorder, int pageFill, int pageBorder,
                    int controlFill, int controlBorder, int fieldFill, int fieldBorder, int cardFill,
                    int cardBorder, int cardHighlightStart, int cardHighlightEnd, int paneFill,
                    int paneBorder, int paneHighlightStart, int paneHighlightEnd, int pill,
                    int pillHover, int accentSoft, int separator, int accentFill, int accentStrong, int text, int subtle,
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
        this.sidebarFill = sidebarFill;
        this.sidebarBorder = sidebarBorder;
        this.pageFill = pageFill;
        this.pageBorder = pageBorder;
        this.controlFill = controlFill;
        this.controlBorder = controlBorder;
        this.fieldFill = fieldFill;
        this.fieldBorder = fieldBorder;
        this.paneFill = paneFill;
        this.paneBorder = paneBorder;
        this.paneHighlightStart = paneHighlightStart;
        this.paneHighlightEnd = paneHighlightEnd;
        this.cardFill = cardFill;
        this.cardBorder = cardBorder;
        this.cardHighlightStart = cardHighlightStart;
        this.cardHighlightEnd = cardHighlightEnd;
        this.pill = pill;
        this.pillHover = pillHover;
        this.accentSoft = accentSoft;
        this.separator = separator;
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
        return DARK;
    }
}
