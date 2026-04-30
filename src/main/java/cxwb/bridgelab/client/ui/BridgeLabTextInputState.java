package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Small focused text input model for BridgeLab UI fields.
 */
public final class BridgeLabTextInputState {

    public interface Sanitizer {
        String sanitize(String value);
    }

    private final int maxLength;
    private final Sanitizer sanitizer;
    private String text = "";
    private int caret;
    private int selectionAnchor;
    private boolean focused;

    private BridgeLabTextInputState(int maxLength, Sanitizer sanitizer) {
        this.maxLength = Math.max(1, maxLength);
        this.sanitizer = sanitizer;
        this.selectionAnchor = 0;
    }

    public static BridgeLabTextInputState plain(final int maxLength) {
        return new BridgeLabTextInputState(maxLength, new Sanitizer() {
            @Override
            public String sanitize(String value) {
                String safe = value == null ? "" : value;
                StringBuilder builder = new StringBuilder(safe.length());
                for (int i = 0; i < safe.length() && builder.length() < maxLength; i++) {
                    char ch = safe.charAt(i);
                    if (ch >= 32 && ch != 127) {
                        builder.append(ch);
                    }
                }
                return builder.toString();
            }
        });
    }

    public static BridgeLabTextInputState hexColor() {
        return new BridgeLabTextInputState(7, new Sanitizer() {
            @Override
            public String sanitize(String value) {
                String safe = value == null ? "" : value;
                StringBuilder builder = new StringBuilder(7);
                builder.append('#');
                for (int i = 0; i < safe.length() && builder.length() < 7; i++) {
                    char ch = safe.charAt(i);
                    if (ch == '#') {
                        continue;
                    }
                    if ((ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F')) {
                        builder.append(Character.toUpperCase(ch));
                    }
                }
                return builder.toString();
            }
        });
    }

    public boolean handleKey(int keyCode, char typedChar) {
        if (!focused) {
            return false;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            focused = false;
            clearSelection();
            return false;
        }
        boolean ctrl = GuiScreen.isCtrlKeyDown();
        boolean shift = GuiScreen.isShiftKeyDown();
        if (ctrl) {
            if (keyCode == Keyboard.KEY_A) {
                selectAll();
                return false;
            }
            if (keyCode == Keyboard.KEY_C) {
                copySelection();
                return false;
            }
            if (keyCode == Keyboard.KEY_X) {
                copySelection();
                return deleteSelection();
            }
            if (keyCode == Keyboard.KEY_V) {
                return insertText(readClipboard());
            }
        }
        if (keyCode == Keyboard.KEY_BACK) {
            return backspace();
        }
        if (keyCode == Keyboard.KEY_DELETE) {
            return deleteForward();
        }
        if (keyCode == Keyboard.KEY_LEFT) {
            moveCaret(-1, shift);
            return false;
        }
        if (keyCode == Keyboard.KEY_RIGHT) {
            moveCaret(1, shift);
            return false;
        }
        if (typedChar >= 32 && typedChar != 127) {
            return insertText(Character.toString(typedChar));
        }
        return false;
    }

    public void setText(String value) {
        text = limit(sanitize(value));
        caret = Math.min(caret, text.length());
        selectionAnchor = caret;
    }

    public String getText() {
        return text;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
        if (focused) {
            caret = text.length();
            selectionAnchor = caret;
        } else {
            clearSelection();
        }
    }

    public boolean isFocused() {
        return focused;
    }

    public boolean hasSelection() {
        return getSelectionStart() != getSelectionEnd();
    }

    public int getSelectionStart() {
        return Math.min(caret, selectionAnchor);
    }

    public int getSelectionEnd() {
        return Math.max(caret, selectionAnchor);
    }

    public void drawSelection(long vg, float textX, float y, float height, float fontSize, Font font, int color) {
        if (!focused || !hasSelection()) {
            return;
        }
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;
        int start = getSelectionStart();
        int end = getSelectionEnd();
        float startX = textX + renderer.getTextWidth(vg, text.substring(0, start), fontSize, font);
        float endX = textX + renderer.getTextWidth(vg, text.substring(0, end), fontSize, font);
        renderer.drawRoundedRect(vg, startX, y + 8.0F, Math.max(2.0F, endX - startX), height - 16.0F, color, 3.0F);
    }

    public float caretX(long vg, float textX, float fontSize, Font font) {
        return textX + NanoVGHelper.INSTANCE.getTextWidth(vg, text.substring(0, caret), fontSize, font);
    }

    private boolean insertText(String insert) {
        if (insert == null || insert.length() == 0) {
            return false;
        }
        int start = getSelectionStart();
        int end = getSelectionEnd();
        String before = text.substring(0, start);
        String after = text.substring(end);
        String next = limit(sanitize(before + insert + after));
        String caretProbe = limit(sanitize(before + insert));
        return replaceText(next, Math.min(caretProbe.length(), next.length()));
    }

    private boolean backspace() {
        if (hasSelection()) {
            return deleteSelection();
        }
        if (caret <= 0) {
            return false;
        }
        String next = text.substring(0, caret - 1) + text.substring(caret);
        return replaceText(limit(sanitize(next)), caret - 1);
    }

    private boolean deleteForward() {
        if (hasSelection()) {
            return deleteSelection();
        }
        if (caret >= text.length()) {
            return false;
        }
        String next = text.substring(0, caret) + text.substring(caret + 1);
        return replaceText(limit(sanitize(next)), caret);
    }

    private boolean deleteSelection() {
        if (!hasSelection()) {
            return false;
        }
        int start = getSelectionStart();
        int end = getSelectionEnd();
        String next = text.substring(0, start) + text.substring(end);
        return replaceText(limit(sanitize(next)), start);
    }

    private void moveCaret(int delta, boolean selecting) {
        if (!selecting && hasSelection()) {
            caret = delta < 0 ? getSelectionStart() : getSelectionEnd();
            selectionAnchor = caret;
            return;
        }
        if (!selecting) {
            selectionAnchor = caret;
        }
        caret = Math.max(0, Math.min(text.length(), caret + delta));
        if (!selecting) {
            selectionAnchor = caret;
        }
    }

    private void selectAll() {
        selectionAnchor = 0;
        caret = text.length();
    }

    private void copySelection() {
        if (!hasSelection()) {
            return;
        }
        try {
            GuiScreen.setClipboardString(text.substring(getSelectionStart(), getSelectionEnd()));
        } catch (Throwable ignored) {
        }
    }

    private static String readClipboard() {
        try {
            String value = GuiScreen.getClipboardString();
            return value == null ? "" : value;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private boolean replaceText(String next, int nextCaret) {
        String safeNext = next == null ? "" : next;
        boolean changed = !safeNext.equals(text);
        text = safeNext;
        caret = Math.max(0, Math.min(text.length(), nextCaret));
        selectionAnchor = caret;
        return changed;
    }

    private void clearSelection() {
        selectionAnchor = caret;
    }

    private String sanitize(String value) {
        return sanitizer == null ? value : sanitizer.sanitize(value);
    }

    private String limit(String value) {
        String safe = value == null ? "" : value;
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}
