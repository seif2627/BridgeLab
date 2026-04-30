package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cxwb.bridgelab.client.ui.pages.BridgeLabPage;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;

import java.util.ArrayList;
import java.util.List;

/**
 * Modern BridgeLab-owned sidebar.
 */
public class BridgeLabSideBarOwned {

    static final int WIDTH = 224;
    private static final int OUTER_PADDING = 16;
    private static final int BUTTON_HEIGHT = 36;
    private static final int BUTTON_GAP = 8;
    private static final int BUTTON_WIDTH = 192;
    private static final int FIRST_BUTTON_Y = 116;
    private static final float BUTTON_FONT_SIZE = 14.0F;
    private static final String BRAND_LOGO_PATH = "/assets/bridgelab/textures/gui/bridgelab_logo.png";
    private static boolean brandLogoFailed;

    private final List<Entry> entries = new ArrayList<Entry>();
    private int selected;

    public BridgeLabSideBarOwned(BridgeLabPage bridgeLab, BridgeLabPage hud,
                                 BridgeLabPage presets, BridgeLabPage appearance) {
        addEntry("BridgeLab", bridgeLab);
        addEntry("HUD", hud);
        addEntry("Presets", presets);
        addEntry("Appearance", appearance);
    }

    public void addEntry(String label, BridgeLabPage page) {
        entries.add(new Entry(label, page));
    }

    public void draw(long vg, int x, int y, int height, InputHandler inputHandler, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawRoundedRect(vg, x, y, WIDTH, height, BridgeLabColors.SIDEBAR, 20.0F);
        renderer.drawRoundedRect(vg, x + WIDTH - 20, y, 20, height, BridgeLabColors.SIDEBAR, 0.0F);
        drawBrandMark(vg, x + OUTER_PADDING, y + 22);
        renderer.drawText(vg, "BridgeLab", x + OUTER_PADDING + 48.0F, y + 39.0F,
            BridgeLabColors.TEXT, 22.0F, Fonts.SEMIBOLD);
        renderer.drawText(vg, "Train. Analyze. Improve.", x + OUTER_PADDING + 49.0F, y + 62.0F,
            BridgeLabColors.TEXT_MUTED, 12.0F, Fonts.MEDIUM);
        renderer.drawLine(vg, x + OUTER_PADDING, y + 88, x + WIDTH - OUTER_PADDING, y + 88,
            1, BridgeLabColors.BORDER_SOFT);

        int entryY = y + FIRST_BUTTON_Y;
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            boolean active = i == selected;
            boolean hovered = mouseState != null
                && mouseState.isHovered(x + OUTER_PADDING, entryY, BUTTON_WIDTH, BUTTON_HEIGHT);
            boolean pressed = hovered && mouseState != null && mouseState.isMouseDown();
            float hoverProgress = BridgeLabVisuals.motion("sidebar-hover-" + entry.label, hovered ? 1.0F : 0.0F);
            float pressProgress = BridgeLabVisuals.motion("sidebar-press-" + entry.label, pressed ? 1.0F : 0.0F);
            int idleColor = BridgeLabVisuals.mix(BridgeLabColors.TRANSPARENT, BridgeLabColors.ROW_HOVER, hoverProgress);
            int color = active ? BridgeLabColors.ACCENT
                : BridgeLabVisuals.mix(idleColor, BridgeLabColors.FIELD_PRESSED, pressProgress);
            int text = active ? BridgeLabColors.WHITE : BridgeLabColors.TEXT_MUTED;
            renderer.drawRoundedRect(vg, x + OUTER_PADDING, entryY, BUTTON_WIDTH, BUTTON_HEIGHT, color, 10.0F);
            if (active) {
                renderer.drawRoundedRect(vg, x + OUTER_PADDING + 8, entryY + 10, 4, 16,
                    BridgeLabColors.WHITE, 2.0F);
            }
            renderer.drawText(vg, entry.label, x + OUTER_PADDING + 28.0F,
                BridgeLabVisuals.textBaseline(entryY, BUTTON_HEIGHT, BUTTON_FONT_SIZE), text, BUTTON_FONT_SIZE, Fonts.MEDIUM);
            if (mouseState != null
                && mouseState.consumeClick(entry.label, x + OUTER_PADDING, entryY, BUTTON_WIDTH, BUTTON_HEIGHT)) {
                selected = i;
                if (entry.page != null && BridgeLabGui.INSTANCE != null) {
                    BridgeLabGui.INSTANCE.openPage(entry.page);
                }
            }
            entryY += BUTTON_HEIGHT + BUTTON_GAP;
        }

        int closeY = y + height - 52;
        boolean closeHovered = mouseState != null
            && mouseState.isHovered(x + OUTER_PADDING, closeY, BUTTON_WIDTH, BUTTON_HEIGHT);
        boolean closePressed = closeHovered && mouseState != null && mouseState.isMouseDown();
        float closeHoverProgress = BridgeLabVisuals.motion("sidebar-hover-close", closeHovered ? 1.0F : 0.0F);
        float closePressProgress = BridgeLabVisuals.motion("sidebar-press-close", closePressed ? 1.0F : 0.0F);
        int closeColor = BridgeLabVisuals.mix(
            BridgeLabVisuals.mix(BridgeLabColors.TRANSPARENT, BridgeLabColors.ROW_HOVER, closeHoverProgress),
            BridgeLabColors.FIELD_PRESSED, closePressProgress);
        renderer.drawRoundedRect(vg, x + OUTER_PADDING, closeY, BUTTON_WIDTH, BUTTON_HEIGHT, closeColor, 10.0F);
        renderer.drawText(vg, "x", x + OUTER_PADDING + 18.0F,
            BridgeLabVisuals.textBaseline(closeY, BUTTON_HEIGHT, 15.0F),
            closeHovered ? BridgeLabColors.TEXT : BridgeLabColors.TEXT_MUTED, 15.0F, Fonts.MEDIUM);
        renderer.drawText(vg, "Close", x + OUTER_PADDING + 42.0F,
            BridgeLabVisuals.textBaseline(closeY, BUTTON_HEIGHT, BUTTON_FONT_SIZE),
            closeHovered ? BridgeLabColors.TEXT : BridgeLabColors.TEXT_MUTED, BUTTON_FONT_SIZE, Fonts.MEDIUM);
        if (mouseState != null && mouseState.consumeClick("Close", x + OUTER_PADDING, closeY, BUTTON_WIDTH, BUTTON_HEIGHT)
            && BridgeLabGui.INSTANCE != null) {
            BridgeLabGui.INSTANCE.closeBridgeLabUi();
        }
    }

    public void pageOpened(String title) {
        if (title == null) {
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (title.equalsIgnoreCase(entries.get(i).label)) {
                selected = i;
                return;
            }
        }
    }

    private static final class Entry {
        private final String label;
        private final BridgeLabPage page;

        private Entry(String label, BridgeLabPage page) {
            this.label = label == null ? "" : label;
            this.page = page;
        }
    }

    private static void drawBrandMark(long vg, float x, float y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawRoundedRect(vg, x, y, 36.0F, 36.0F, BridgeLabColors.FIELD_PRESSED, 10.0F);
        renderer.drawHollowRoundRect(vg, x, y, 36.0F, 36.0F, BridgeLabColors.BORDER_SOFT, 10.0F, 1.0F);
        if (!brandLogoFailed) {
            try {
                renderer.drawRoundImage(vg, BRAND_LOGO_PATH, x + 4.0F, y + 4.0F, 28.0F, 28.0F,
                    8.0F, BridgeLabSideBarOwned.class);
                return;
            } catch (Throwable ignored) {
                brandLogoFailed = true;
            }
        }
        renderer.drawRoundedRect(vg, x + 7.0F, y + 7.0F, 22.0F, 22.0F, BridgeLabColors.ACCENT_SOFT, 7.0F);
        float textWidth = renderer.getTextWidth(vg, "BL", 11.0F, Fonts.SEMIBOLD);
        renderer.drawText(vg, "BL", x + (36.0F - textWidth) / 2.0F,
            BridgeLabVisuals.textBaseline(y, 36.0F, 11.0F), BridgeLabColors.ACCENT, 11.0F, Fonts.SEMIBOLD);
    }
}
