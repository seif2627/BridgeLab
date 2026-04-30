package cxwb.bridgelab.client.ui.pages;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cxwb.bridgelab.client.ui.BridgeLabMouseState;
import cxwb.bridgelab.client.ui.BridgeLabUiSettingsBridge;
import cxwb.bridgelab.client.ui.BridgeLabVisuals;
import cxwb.bridgelab.client.ui.theme.BridgeLabColors;

import java.util.Locale;

/**
 * Static modern section-card page for BridgeLab UI.
 */
public final class BridgeLabPlaceholderPage extends BridgeLabPage {

    public static final String CONTROL_DROPDOWN = "dropdown";
    public static final String CONTROL_SWITCH = "switch";
    public static final String CONTROL_SLIDER = "slider";
    public static final String CONTROL_BUTTON = "button";
    public static final String CONTROL_COLOR = "color";
    public static final String CONTROL_LABEL = "label";

    private static final int PAGE_WIDTH = 936;
    private static final int CARD_GAP = 16;
    private static final int ROW_HEIGHT = 44;
    private static final int SECTION_HEADER_HEIGHT = 56;
    private static final int CARD_BOTTOM_PADDING = 12;
    private static final int CARD_RADIUS = 12;
    private static final int LABEL_X = 24;
    private static final int CONTROL_X = 488;
    private static final int DROPDOWN_WIDTH = 400;
    private static final int CONTROL_HEIGHT = 32;
    private static final int SLIDER_X = 464;
    private static final int SLIDER_WIDTH = 320;
    private static final int VALUE_PILL_X = 834;
    private static final int BUTTON_X = 792;
    private static final int BUTTON_WIDTH = 120;
    private static final int SWITCH_X = 866;
    private static final int COLOR_X = 748;
    private static final int TOOLTIP_DELAY_MS = 420;

    private static Row openedDropdown;
    private static String tooltipKey;
    private static String tooltipText;
    private static long tooltipStartedAt;
    private static boolean tooltipQueued;
    private static float tooltipAnchorX;
    private static float tooltipAnchorY;
    private static float tooltipAnchorWidth;
    private static float tooltipAnchorHeight;

    private final Section[] sections;
    private final String heading;
    private String searchQuery = "";

    public BridgeLabPlaceholderPage(String title, String heading, Section... sections) {
        super(title);
        this.heading = heading == null ? "" : heading;
        this.sections = sections == null ? new Section[0] : sections;
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        tooltipQueued = false;

        renderer.drawText(vg, heading, x, y + 25.0F, BridgeLabColors.TEXT, 22.0F, Fonts.SEMIBOLD);

        int cardY = y + 48;
        int visibleSections = 0;
        for (Section section : sections) {
            int visibleRows = visibleRowCount(section);
            if (visibleRows <= 0) {
                continue;
            }
            int cardHeight = SECTION_HEADER_HEIGHT + visibleRows * ROW_HEIGHT + CARD_BOTTOM_PADDING;
            drawSection(vg, x, cardY, cardHeight, section, mouseState, searchQuery);
            cardY += cardHeight + CARD_GAP;
            visibleSections++;
        }
        if (visibleSections == 0 && searchQuery.length() > 0) {
            drawEmptySearchState(vg, x, cardY);
        }
        drawOpenDropdown(vg, mouseState);
        drawTooltip(vg, x, y, mouseState);
    }

    @Override
    public void finishUpAndClose() {
        closeOpenDropdown();
    }

    @Override
    public boolean isBase() {
        return true;
    }

    @Override
    public void setSearchQuery(String query) {
        searchQuery = query == null ? "" : query.trim().toLowerCase(Locale.US);
        if (openedDropdown != null && openedDropdown.dropdownOpen && searchQuery.length() > 0) {
            closeOpenDropdown();
        }
    }

    public static Section section(String title, Row... rows) {
        return new Section(title, rows);
    }

    public static Row row(String label, String value, String controlType) {
        return new Row(label, value, controlType, null);
    }

    public static Row row(String label, String value, String controlType, String settingKey) {
        return new Row(label, value, controlType, settingKey);
    }

    private static void drawSection(long vg, int x, int y, int height, Section section, BridgeLabMouseState mouseState,
                                    String query) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawDropShadow(vg, x, y, PAGE_WIDTH, height, 18, 0, 5);
        renderer.drawRoundedRect(vg, x, y, PAGE_WIDTH, height, BridgeLabColors.CARD, CARD_RADIUS);
        renderer.drawRoundedRect(vg, x, y, 4, height, BridgeLabColors.ACCENT_SOFT, 3.0F);
        renderer.drawRoundedRect(vg, x, y, 4, SECTION_HEADER_HEIGHT, BridgeLabColors.ACCENT, 3.0F);
        renderer.drawText(vg, section.title, x + LABEL_X, BridgeLabVisuals.textBaseline(y, SECTION_HEADER_HEIGHT, 16.0F),
            BridgeLabColors.TEXT, 16.0F, Fonts.SEMIBOLD);
        renderer.drawLine(vg, x + 24, y + 52, x + PAGE_WIDTH - 24, y + 52, 1, BridgeLabColors.BORDER_SOFT);

        int rowY = y + SECTION_HEADER_HEIGHT;
        for (Row row : section.rows) {
            if (!matchesRow(section, row, query)) {
                continue;
            }
            drawRow(vg, x, rowY, row, mouseState);
            rowY += ROW_HEIGHT;
        }
    }

    private static void drawRow(long vg, int x, int y, Row row, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        if (row != openedDropdown && !row.sliderWasDragging) {
            refreshBoundRow(row);
        }
        boolean rowHovered = mouseState != null && mouseState.isHovered(x + 16, y + 4, PAGE_WIDTH - 32, ROW_HEIGHT - 8);
        float rowHoverProgress = BridgeLabVisuals.motion("row-hover-" + row.label, rowHovered ? 1.0F : 0.0F);
        if (rowHoverProgress > 0.01F) {
            renderer.drawRoundedRect(vg, x + 16, y + 6, PAGE_WIDTH - 32, ROW_HEIGHT - 12,
                BridgeLabVisuals.mix(BridgeLabColors.TRANSPARENT, BridgeLabColors.ROW_HOVER, rowHoverProgress), 9.0F);
        }
        queueTooltip(row.label, tooltipFor(row), x + 16, y + 5, PAGE_WIDTH - 32, ROW_HEIGHT - 10, rowHovered);

        renderer.drawText(vg, row.label, x + LABEL_X, BridgeLabVisuals.textBaseline(y, ROW_HEIGHT, 14.0F),
            BridgeLabColors.TEXT_MUTED, 14.0F, Fonts.MEDIUM);
        if (CONTROL_DROPDOWN.equals(row.controlType)) {
            drawDropdown(vg, x + CONTROL_X, y + 6, DROPDOWN_WIDTH, row, mouseState);
        } else if (CONTROL_SWITCH.equals(row.controlType)) {
            drawSwitch(vg, x + SWITCH_X, y + 6, row, mouseState);
        } else if (CONTROL_SLIDER.equals(row.controlType)) {
            drawSlider(vg, x + SLIDER_X, y + 6, row, mouseState);
        } else if (CONTROL_BUTTON.equals(row.controlType)) {
            drawButton(vg, x + BUTTON_X, y + 6, row, mouseState);
        } else if (CONTROL_COLOR.equals(row.controlType)) {
            drawColor(vg, x + COLOR_X, y + 7, row, mouseState);
        } else {
            renderer.drawText(vg, row.displayValue, x + CONTROL_X, BridgeLabVisuals.textBaseline(y, ROW_HEIGHT, 13.0F),
                BridgeLabColors.WHITE_60, 13.0F, Fonts.MEDIUM);
        }
    }

    private static void drawDropdown(long vg, int x, int y, int width, Row row, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        row.dropdownX = x;
        row.dropdownY = y;
        row.dropdownWidth = width;
        row.dropdownHeight = CONTROL_HEIGHT;

        boolean hovered = mouseState != null && mouseState.isHovered(x, y, width, CONTROL_HEIGHT);
        boolean pressed = hovered && mouseState != null && mouseState.isMouseDown();
        boolean open = row == openedDropdown && row.dropdownOpen;
        float hoverProgress = BridgeLabVisuals.motion("dropdown-hover-" + row.label, hovered || open ? 1.0F : 0.0F);
        float pressProgress = BridgeLabVisuals.motion("dropdown-press-" + row.label, pressed ? 1.0F : 0.0F);
        int color = BridgeLabVisuals.mix(
            BridgeLabVisuals.mix(BridgeLabColors.FIELD, BridgeLabColors.FIELD_HOVER, hoverProgress),
            BridgeLabColors.FIELD_PRESSED, pressProgress);

        renderer.drawRoundedRect(vg, x, y, width, CONTROL_HEIGHT, color, 10.0F);
        renderer.drawText(vg, row.displayValue, x + 14.0F, BridgeLabVisuals.textBaseline(y, CONTROL_HEIGHT, 13.0F),
            BridgeLabColors.TEXT, 13.0F, Fonts.MEDIUM);

        float atomX = x + width - 28.0F;
        float atomY = y + 4.0F;
        int atomColor = BridgeLabVisuals.mix(BridgeLabColors.FIELD_HOVER, BridgeLabColors.ACCENT_SOFT, hoverProgress);
        renderer.drawRoundedRect(vg, atomX, atomY, 24.0F, 24.0F, atomColor, 8.0F);
        BridgeLabVisuals.drawChevron(vg, atomX, atomY, 24.0F, open, hovered || open ? BridgeLabColors.TEXT : BridgeLabColors.TEXT_MUTED);

        if (mouseState != null && mouseState.consumeClick(row.label, x, y, width, CONTROL_HEIGHT)) {
            if (open) {
                closeOpenDropdown();
            } else {
                closeOpenDropdown();
                row.dropdownOpen = true;
                openedDropdown = row;
            }
        }
    }

    private static void drawOpenDropdown(long vg, BridgeLabMouseState mouseState) {
        Row row = openedDropdown;
        if (row == null || !row.dropdownOpen) {
            return;
        }
        String[] options = dropdownOptions(row);
        if (options.length == 0) {
            closeOpenDropdown();
            return;
        }

        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        int menuX = row.dropdownX;
        int menuY = row.dropdownY + row.dropdownHeight + 6;
        int menuHeight = options.length * CONTROL_HEIGHT + 8;
        renderer.drawDropShadow(vg, menuX, menuY, row.dropdownWidth, menuHeight, 14, 0, 4);
        renderer.drawRoundedRect(vg, menuX, menuY, row.dropdownWidth, menuHeight, BridgeLabColors.FIELD_PRESSED, 10.0F);
        renderer.drawHollowRoundRect(vg, menuX, menuY, row.dropdownWidth, menuHeight,
            BridgeLabColors.BORDER_SOFT, 10.0F, 1.0F);

        boolean optionClicked = false;
        for (int i = 0; i < options.length; i++) {
            int optionY = menuY + 4 + i * CONTROL_HEIGHT;
            boolean hovered = mouseState != null && mouseState.isHovered(menuX + 4, optionY, row.dropdownWidth - 8, CONTROL_HEIGHT);
            boolean selected = options[i].equals(row.displayValue);
            float optionHover = BridgeLabVisuals.motion("dropdown-row-" + row.label + "-" + options[i], hovered ? 1.0F : 0.0F);
            if (optionHover > 0.01F || selected) {
                renderer.drawRoundedRect(vg, menuX + 4, optionY + 2, row.dropdownWidth - 8, CONTROL_HEIGHT - 4,
                    selected ? BridgeLabColors.ROW_HOVER
                        : BridgeLabVisuals.mix(BridgeLabColors.TRANSPARENT, BridgeLabColors.ACCENT_SOFT, optionHover), 8.0F);
            }
            renderer.drawText(vg, options[i], menuX + 14.0F, BridgeLabVisuals.textBaseline(optionY, CONTROL_HEIGHT, 13.0F),
                hovered || selected ? BridgeLabColors.TEXT : BridgeLabColors.TEXT_MUTED, 13.0F, Fonts.MEDIUM);
            if (mouseState != null
                && mouseState.consumeClick(row.label + " -> " + options[i], menuX + 4, optionY, row.dropdownWidth - 8, CONTROL_HEIGHT)) {
                row.displayValue = options[i];
                BridgeLabUiSettingsBridge.setDropdown(row.settingKey, options[i]);
                refreshBoundRow(row);
                closeOpenDropdown();
                optionClicked = true;
            }
        }

        if (!optionClicked && mouseState != null && mouseState.hasAvailableClick()
            && !mouseState.isHovered(row.dropdownX, row.dropdownY, row.dropdownWidth, row.dropdownHeight)
            && !mouseState.isHovered(menuX, menuY, row.dropdownWidth, menuHeight)) {
            closeOpenDropdown();
        }
    }

    private static void drawSwitch(long vg, int x, int y, Row row, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouseState != null && mouseState.isHovered(x, y, 42, 32);
        if (mouseState != null && mouseState.consumeClick(row.label, x, y, 42, 32)) {
            row.switchOn = !row.switchOn;
            row.displayValue = row.switchOn ? "On" : "Off";
            BridgeLabUiSettingsBridge.setSwitch(row.settingKey, row.switchOn);
            refreshBoundRow(row);
        }

        row.switchProgress += ((row.switchOn ? 1.0F : 0.0F) - row.switchProgress) * 0.28F;
        int offColor = hovered ? BridgeLabColors.FIELD : BridgeLabColors.FIELD_HOVER;
        int onColor = hovered ? BridgeLabColors.ACCENT_HOVER : BridgeLabColors.ACCENT;
        int color = BridgeLabVisuals.mix(offColor, onColor, row.switchProgress);
        float knobX = x + 3.0F + row.switchProgress * 18.0F;
        renderer.drawRoundedRect(vg, x, y + 4, 42, 24, color, 12.0F);
        renderer.drawRoundedRect(vg, knobX, y + 7, 18, 18, BridgeLabColors.WHITE, 9.0F);
    }

    private static void drawSlider(long vg, int x, int y, Row row, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float trackHeight = 4.0F;
        float trackCenterY = y + CONTROL_HEIGHT / 2.0F;
        float trackY = trackCenterY - trackHeight / 2.0F;
        int hitY = y;
        if (mouseState != null) {
            if (mouseState.beginDrag(row.label, x, hitY, SLIDER_WIDTH, CONTROL_HEIGHT)
                || mouseState.isDragging(row.label)) {
                float rawTarget = clamp((mouseState.mouseX() - x) / (float) SLIDER_WIDTH, 0.0F, 1.0F);
                row.sliderTargetPosition += (rawTarget - row.sliderTargetPosition) * 0.42F;
            }
        }

        boolean hovered = mouseState != null && mouseState.isHovered(x, hitY, SLIDER_WIDTH, CONTROL_HEIGHT);
        boolean dragging = mouseState != null && mouseState.isDragging(row.label);
        if (row.sliderWasDragging && !dragging) {
            BridgeLabUiSettingsBridge.setSlider(row.settingKey, row.sliderTargetPosition);
            refreshBoundRow(row);
        }
        row.sliderWasDragging = dragging;
        row.sliderPosition += (row.sliderTargetPosition - row.sliderPosition) * (dragging ? 0.34F : 0.22F);
        if (Math.abs(row.sliderTargetPosition - row.sliderPosition) < 0.0015F) {
            row.sliderPosition = row.sliderTargetPosition;
        }

        float filledWidth = SLIDER_WIDTH * row.sliderPosition;
        float knobX = x + filledWidth;
        float hoverProgress = BridgeLabVisuals.motion("slider-hover-" + row.label, hovered || dragging ? 1.0F : 0.0F);
        renderer.drawRoundedRect(vg, x, trackY, SLIDER_WIDTH, trackHeight, BridgeLabColors.CONTROL_TRACK, 2.0F);
        if (filledWidth > 0.5F) {
            renderer.drawRoundedRect(vg, x, trackY, filledWidth, trackHeight,
                BridgeLabColors.CONTROL_TRACK_FILL, 2.0F);
        }
        if (hoverProgress > 0.01F) {
            renderer.drawCircle(vg, knobX, trackCenterY, 12.0F + hoverProgress * 3.0F,
                BridgeLabVisuals.withAlpha(BridgeLabColors.ACCENT, Math.round(44.0F * hoverProgress)));
        }
        renderer.drawCircle(vg, knobX, trackCenterY, 10.5F, BridgeLabColors.WHITE);
        renderer.drawCircle(vg, knobX, trackCenterY, 5.5F + hoverProgress * 1.5F,
            BridgeLabVisuals.mix(BridgeLabColors.ACCENT, BridgeLabColors.ACCENT_HOVER, hoverProgress));
        drawValuePill(vg, VALUE_PILL_X + x - SLIDER_X, y + 1, displaySliderValue(row));
    }

    private static void drawButton(long vg, int x, int y, Row row, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouseState != null && mouseState.isHovered(x, y, BUTTON_WIDTH, CONTROL_HEIGHT);
        boolean pressed = hovered && mouseState != null && mouseState.isMouseDown();
        float hoverProgress = BridgeLabVisuals.motion("button-hover-" + row.label, hovered ? 1.0F : 0.0F);
        float pressProgress = BridgeLabVisuals.motion("button-press-" + row.label, pressed ? 1.0F : 0.0F);
        int color = BridgeLabVisuals.mix(
            BridgeLabVisuals.mix(BridgeLabColors.ACCENT, BridgeLabColors.ACCENT_HOVER, hoverProgress),
            BridgeLabColors.ACCENT_ACTIVE, pressProgress);
        float visualY = y + pressProgress;
        renderer.drawRoundedRect(vg, x, visualY, BUTTON_WIDTH, CONTROL_HEIGHT, color, 10.0F);
        float fontSize = 13.0F;
        float textWidth = renderer.getTextWidth(vg, row.displayValue, fontSize, Fonts.MEDIUM);
        renderer.drawText(vg, row.displayValue, x + (BUTTON_WIDTH - textWidth) / 2.0F,
            BridgeLabVisuals.textBaseline(visualY, CONTROL_HEIGHT, fontSize), BridgeLabColors.WHITE, fontSize, Fonts.MEDIUM);
        if (mouseState != null) {
            if (mouseState.consumeClick(row.label, x, y, BUTTON_WIDTH, CONTROL_HEIGHT)) {
                BridgeLabUiSettingsBridge.clickButton(row.settingKey, row.label);
                refreshBoundRow(row);
            }
        }
    }

    private static void drawColor(long vg, int x, int y, Row row, BridgeLabMouseState mouseState) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        boolean hovered = mouseState != null && mouseState.isHovered(x - 8, y - 2, 172, 32);
        if (hovered) {
            renderer.drawRoundedRect(vg, x - 8, y - 2, 172, 32, BridgeLabColors.ROW_HOVER, 9.0F);
        }
        renderer.drawRoundedRect(vg, x, y + 2, 36, 24, BridgeLabColors.ACCENT, 8.0F);
        renderer.drawText(vg, row.displayValue, x + 48.0F, BridgeLabVisuals.textBaseline(y, 28.0F, 13.0F),
            BridgeLabColors.TEXT, 13.0F, Fonts.MEDIUM);
        if (mouseState != null) {
            if (mouseState.consumeClick(row.label, x - 8, y - 2, 172, 32)) {
                BridgeLabUiSettingsBridge.clickButton(row.settingKey, row.label);
                refreshBoundRow(row);
            }
        }
    }

    private static void drawValuePill(long vg, int x, int y, String value) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        renderer.drawRoundedRect(vg, x, y, 78, 30, BridgeLabColors.FIELD, 8.0F);
        float fontSize = 12.0F;
        float textWidth = renderer.getTextWidth(vg, value, fontSize, Fonts.MEDIUM);
        renderer.drawText(vg, value, x + (78.0F - textWidth) / 2.0F,
            BridgeLabVisuals.textBaseline(y, 30.0F, fontSize), BridgeLabColors.TEXT_MUTED, fontSize, Fonts.MEDIUM);
    }

    private static String displaySliderValue(Row row) {
        String original = row.originalValue.toLowerCase(Locale.US);
        if (row.settingKey != null && row.settingKey.length() > 0) {
            return BridgeLabUiSettingsBridge.sliderDisplay(row.settingKey, row.sliderPosition, row.displayValue);
        }
        if (original.contains("ms")) {
            int value = Math.round(100.0F + row.sliderPosition * 400.0F);
            return value + " ms";
        }
        if (original.indexOf('%') >= 0) {
            int value = Math.round(row.sliderPosition * 100.0F);
            return value + "%";
        }
        if (original.contains("x")) {
            float value = 0.60F + row.sliderPosition * 0.65F;
            return String.format(Locale.US, "%.2fx", value);
        }
        return row.displayValue;
    }

    private static float defaultSliderPosition(String value) {
        String normalized = value == null ? "" : value.toLowerCase(Locale.US);
        try {
            float number = Float.parseFloat(normalized.replace("ms", "").replace("%", "").replace("x", "").trim());
            if (normalized.contains("ms")) {
                return clamp((number - 100.0F) / 400.0F, 0.0F, 1.0F);
            }
            if (normalized.contains("%")) {
                return clamp(number / 100.0F, 0.0F, 1.0F);
            }
            if (normalized.contains("x")) {
                return clamp((number - 0.60F) / 0.65F, 0.0F, 1.0F);
            }
        } catch (NumberFormatException ignored) {
        }
        return 0.55F;
    }

    private static String[] dropdownOptions(Row row) {
        return BridgeLabUiSettingsBridge.options(row.settingKey, row.label);
    }

    private static void refreshBoundRow(Row row) {
        if (row == null || row.settingKey == null || row.settingKey.length() == 0) {
            return;
        }
        row.displayValue = BridgeLabUiSettingsBridge.displayValue(row.settingKey, row.displayValue);
        row.switchOn = BridgeLabUiSettingsBridge.switchValue(row.settingKey, row.switchOn);
        float slider = BridgeLabUiSettingsBridge.sliderPosition(row.settingKey, row.sliderTargetPosition);
        row.sliderTargetPosition = slider;
        if (!row.sliderWasDragging) {
            row.sliderPosition = slider;
        }
        row.switchProgress = row.switchOn ? 1.0F : 0.0F;
    }

    private static String tooltipFor(Row row) {
        if (CONTROL_SLIDER.equals(row.controlType)) {
            return row.label + ": " + displaySliderValue(row);
        }
        if (row.displayValue == null || row.displayValue.length() == 0 || row.label.equals(row.displayValue)) {
            return row.label;
        }
        return row.label + ": " + row.displayValue;
    }

    private static void queueTooltip(String key, String text, float x, float y, float width, float height, boolean hovered) {
        if (!hovered || text == null || text.length() == 0) {
            return;
        }
        tooltipQueued = true;
        if (!key.equals(tooltipKey)) {
            tooltipKey = key;
            tooltipStartedAt = System.currentTimeMillis();
        }
        tooltipText = text;
        tooltipAnchorX = x;
        tooltipAnchorY = y;
        tooltipAnchorWidth = width;
        tooltipAnchorHeight = height;
    }

    private static void drawTooltip(long vg, int pageX, int pageY, BridgeLabMouseState mouseState) {
        if (!tooltipQueued || mouseState == null) {
            tooltipKey = null;
            tooltipText = null;
            return;
        }
        if (System.currentTimeMillis() - tooltipStartedAt < TOOLTIP_DELAY_MS) {
            return;
        }

        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        float fontSize = 12.0F;
        float paddingX = 10.0F;
        float width = Math.max(64.0F, renderer.getTextWidth(vg, tooltipText, fontSize, Fonts.MEDIUM) + paddingX * 2.0F);
        float height = 28.0F;
        float x = tooltipAnchorX + tooltipAnchorWidth + 10.0F;
        if (x + width > pageX + PAGE_WIDTH) {
            x = tooltipAnchorX + tooltipAnchorWidth - width - 10.0F;
        }
        float y = tooltipAnchorY - height - 6.0F;
        if (y < pageY + 2.0F) {
            y = tooltipAnchorY + tooltipAnchorHeight + 6.0F;
        }

        renderer.drawDropShadow(vg, x, y, width, height, 10.0F, 0.0F, 8.0F);
        renderer.drawRoundedRect(vg, x, y, width, height, BridgeLabColors.TOOLTIP, 8.0F);
        renderer.drawHollowRoundRect(vg, x, y, width, height, BridgeLabColors.TOOLTIP_BORDER, 8.0F, 1.0F);
        renderer.drawText(vg, tooltipText, x + paddingX, BridgeLabVisuals.textBaseline(y, height, fontSize),
            BridgeLabColors.TOOLTIP_TEXT, fontSize, Fonts.MEDIUM);
    }

    private int visibleRowCount(Section section) {
        int count = 0;
        for (Row row : section.rows) {
            if (matchesRow(section, row, searchQuery)) {
                count++;
            }
        }
        return count;
    }

    private static boolean matchesRow(Section section, Row row, String query) {
        if (query == null || query.length() == 0) {
            return true;
        }
        String sectionTitle = section == null ? "" : section.title;
        return contains(sectionTitle, query)
            || contains(row.label, query)
            || contains(row.displayValue, query)
            || contains(row.originalValue, query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.US).contains(query);
    }

    private static void drawEmptySearchState(long vg, int x, int y) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        int height = 72;
        renderer.drawDropShadow(vg, x, y, PAGE_WIDTH, height, 16, 0, 4);
        renderer.drawRoundedRect(vg, x, y, PAGE_WIDTH, height, BridgeLabColors.CARD, CARD_RADIUS);
        renderer.drawText(vg, "No matching controls", x + LABEL_X,
            BridgeLabVisuals.textBaseline(y, height, 14.0F), BridgeLabColors.TEXT_MUTED, 14.0F, Fonts.MEDIUM);
    }

    private static void closeOpenDropdown() {
        if (openedDropdown != null) {
            openedDropdown.dropdownOpen = false;
        }
        openedDropdown = null;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static final class Section {
        private final String title;
        private final Row[] rows;

        private Section(String title, Row[] rows) {
            this.title = title == null ? "" : title;
            this.rows = rows == null ? new Row[0] : rows;
        }
    }

    public static final class Row {
        private final String label;
        private final String originalValue;
        private final String controlType;
        private final String settingKey;
        private String displayValue;
        private boolean switchOn;
        private boolean dropdownOpen;
        private float sliderPosition;
        private float sliderTargetPosition;
        private boolean sliderWasDragging;
        private float switchProgress;
        private int dropdownX;
        private int dropdownY;
        private int dropdownWidth;
        private int dropdownHeight;

        private Row(String label, String value, String controlType, String settingKey) {
            this.label = label == null ? "" : label;
            this.originalValue = value == null ? "" : value;
            this.controlType = controlType == null ? CONTROL_LABEL : controlType;
            this.settingKey = settingKey;
            this.displayValue = BridgeLabUiSettingsBridge.displayValue(this.settingKey, this.originalValue);
            this.switchOn = BridgeLabUiSettingsBridge.switchValue(this.settingKey, "On".equalsIgnoreCase(this.displayValue));
            this.switchProgress = this.switchOn ? 1.0F : 0.0F;
            this.sliderPosition = BridgeLabUiSettingsBridge.sliderPosition(this.settingKey, defaultSliderPosition(this.displayValue));
            this.sliderTargetPosition = this.sliderPosition;
        }
    }
}
