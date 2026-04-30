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

    public void finishUpAndClose() {
    }

    public boolean isBase() {
        return false;
    }

    public void setSearchQuery(String query) {
    }
}
