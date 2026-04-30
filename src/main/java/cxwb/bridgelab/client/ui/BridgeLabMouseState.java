package cxwb.bridgelab.client.ui;

import cc.polyfrost.oneconfig.utils.InputHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Mouse state for BridgeLab UI.
 */
public final class BridgeLabMouseState {

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");

    private static boolean previousMouseDown;
    private static boolean clickLoggedForGesture;
    private static String activeDragComponent;
    private static float pressStartX;
    private static float pressStartY;

    private final float mouseX;
    private final float mouseY;
    private final boolean mouseDown;
    private final boolean pressedThisFrame;
    private final boolean releasedThisFrame;

    private BridgeLabMouseState(float mouseX, float mouseY, boolean mouseDown,
                                boolean pressedThisFrame, boolean releasedThisFrame) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.mouseDown = mouseDown;
        this.pressedThisFrame = pressedThisFrame;
        this.releasedThisFrame = releasedThisFrame;
    }

    public static BridgeLabMouseState capture(InputHandler inputHandler) {
        float x = 0.0F;
        float y = 0.0F;
        boolean down = false;
        if (inputHandler != null) {
            x = inputHandler.mouseX();
            y = inputHandler.mouseY();
            down = inputHandler.isMouseDown();
        }

        boolean pressed = down && !previousMouseDown;
        boolean released = !down && previousMouseDown;
        if (pressed) {
            clickLoggedForGesture = false;
            pressStartX = x;
            pressStartY = y;
        }
        if (released) {
            activeDragComponent = null;
        }
        previousMouseDown = down;
        return new BridgeLabMouseState(x, y, down, pressed, released);
    }

    public boolean isHovered(float x, float y, float width, float height) {
        return mouseX >= x && mouseY >= y && mouseX <= x + width && mouseY <= y + height;
    }

    public boolean consumeClick(String component, float x, float y, float width, float height) {
        if (!releasedThisFrame || clickLoggedForGesture || !isHovered(x, y, width, height)
            || !isPointInArea(pressStartX, pressStartY, x, y, width, height)) {
            return false;
        }
        clickLoggedForGesture = true;
        logClick(component);
        return true;
    }

    public boolean beginDrag(String component, float x, float y, float width, float height) {
        if (!pressedThisFrame || clickLoggedForGesture || !isHovered(x, y, width, height)) {
            return false;
        }
        clickLoggedForGesture = true;
        logClick(component);
        activeDragComponent = component;
        return true;
    }

    public boolean isDragging(String component) {
        return mouseDown && component != null && component.equals(activeDragComponent);
    }

    public float mouseX() {
        return mouseX;
    }

    public float mouseY() {
        return mouseY;
    }

    public boolean isMouseDown() {
        return mouseDown;
    }

    public boolean isPressedThisFrame() {
        return pressedThisFrame;
    }

    public boolean isReleasedThisFrame() {
        return releasedThisFrame;
    }

    public boolean hasAvailableClick() {
        return releasedThisFrame && !clickLoggedForGesture;
    }

    public boolean wasPressStartedIn(float x, float y, float width, float height) {
        return isPointInArea(pressStartX, pressStartY, x, y, width, height);
    }

    private void logClick(String component) {
        LOGGER.info("[BRIDGELAB_UI] Click -> component={} x={} y={}",
            component == null ? "" : component, Math.round(mouseX), Math.round(mouseY));
    }

    private static boolean isPointInArea(float pointX, float pointY, float x, float y, float width, float height) {
        return pointX >= x && pointY >= y && pointX <= x + width && pointY <= y + height;
    }
}
