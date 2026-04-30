package cxwb.bridgelab.client.ui.pages;

import cc.polyfrost.oneconfig.utils.InputHandler;
import cxwb.bridgelab.client.ui.BridgeLabMouseState;

import java.util.ArrayList;
import java.util.List;

/**
 * BridgeLab UI page base.
 */
public abstract class BridgeLabPage {

    public final List<BridgeLabPage> parents = new ArrayList<BridgeLabPage>();
    protected String title;
    protected int scrollTarget;

    protected BridgeLabPage(String title) {
        this.title = title == null ? "" : title;
    }

    public String getTitle() {
        return title;
    }

    public void draw(long vg, int x, int y, InputHandler inputHandler) {
    }

    public void draw(long vg, int x, int y, InputHandler inputHandler, BridgeLabMouseState mouseState) {
        draw(vg, x, y, inputHandler);
    }

    public int drawStatic(long vg, int x, int y, InputHandler inputHandler) {
        return 0;
    }

    public int drawStatic(long vg, int x, int y, InputHandler inputHandler, BridgeLabMouseState mouseState) {
        return drawStatic(vg, x, y, inputHandler);
    }

    public void scrollWithDraw(long vg, int x, int y, InputHandler inputHandler) {
        int staticHeight = drawStatic(vg, x, y, inputHandler);
        draw(vg, x, y + staticHeight - scrollTarget, inputHandler);
    }

    public void scrollWithDraw(long vg, int x, int y, InputHandler inputHandler, BridgeLabMouseState mouseState) {
        int staticHeight = drawStatic(vg, x, y, inputHandler, mouseState);
        draw(vg, x, y + staticHeight - scrollTarget, inputHandler, mouseState);
    }

    public boolean handleMouseWheel(int wheelDelta, int viewportHeight) {
        if (wheelDelta == 0) {
            return false;
        }
        int before = scrollTarget;
        int maxScroll = Math.max(0, getScrollContentHeight() - Math.max(0, viewportHeight));
        if (maxScroll <= 0) {
            scrollTarget = 0;
            return before != scrollTarget;
        }
        int steps = wheelDelta / 120;
        if (steps == 0) {
            steps = wheelDelta > 0 ? 1 : -1;
        }
        scrollTarget = clampScroll(scrollTarget - steps * 56, maxScroll);
        return before != scrollTarget;
    }

    public boolean clampScrollToViewport(int viewportHeight) {
        int before = scrollTarget;
        scrollTarget = clampScroll(scrollTarget, Math.max(0, getScrollContentHeight() - Math.max(0, viewportHeight)));
        return before != scrollTarget;
    }

    public int getScrollTarget() {
        return scrollTarget;
    }

    public void setScrollTarget(int scrollTarget, int viewportHeight) {
        this.scrollTarget = Math.max(0, scrollTarget);
        clampScrollToViewport(viewportHeight);
    }

    protected int getScrollContentHeight() {
        return 0;
    }

    public void finishUpAndClose() {
    }

    public boolean isBase() {
        return false;
    }

    public void setSearchQuery(String query) {
    }

    public boolean handleKeyPressed(int keyCode, char typedChar) {
        return false;
    }

    public boolean closeOpenDropdown() {
        return false;
    }

    public void focusNextControl(boolean backwards) {
    }

    private static int clampScroll(int value, int maxScroll) {
        if (value < 0) {
            return 0;
        }
        return Math.min(value, maxScroll);
    }
}
