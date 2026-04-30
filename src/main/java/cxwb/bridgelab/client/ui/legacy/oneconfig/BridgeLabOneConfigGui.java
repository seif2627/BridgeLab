package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.SideBar;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Mouse;

import java.lang.reflect.Field;

/**
 * Legacy/reference OneConfig shell retained as fallback support.
 */
final class BridgeLabOneConfigGui extends OneConfigGui {

    private static Field oneConfigWasMouseDownField;

    private final OptionPage defaultPage;
    private final int selectedPageIndex;
    private boolean syntheticClickPending;

    BridgeLabOneConfigGui(Page currentPage, OptionPage defaultPage, int selectedPageIndex) {
        super(currentPage);
        this.defaultPage = defaultPage;
        this.selectedPageIndex = selectedPageIndex;
        this.allowUserInput = true;
        patchShell();
    }

    @Override
    public void initScreen(int width, int height) {
        this.allowUserInput = true;
        patchShell();
        super.initScreen(width, height);
        patchShell();
        BridgeLabOneConfig.logInput("initScreen focus currentScreen=" + currentScreenName());
    }

    @Override
    public void draw(long vg, float partialTicks, InputHandler inputHandler) {
        BridgeLabOneConfig.logRenderFrame(inputHandler != null, currentScreenName());
        super.draw(vg, partialTicks, inputHandler);
        if (syntheticClickPending && !safeRawLeftMouseDown()) {
            syntheticClickPending = false;
            forceOneConfigMouseDownState(false);
        }
    }

    @Override
    public void onMouseClicked(double mouseX, double mouseY, int button) {
        BridgeLabOneConfig.logInput("mouseClicked x=" + (int) mouseX
            + " y=" + (int) mouseY
            + " button=" + button
            + " page=" + currentPageTitle()
            + " screen=" + currentScreenName()
            + " oneConfigWasDown=" + safeWasMouseDown()
            + " rawDown=" + safeRawLeftMouseDown());
        super.onMouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onMouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            forceOneConfigMouseDownState(true);
            syntheticClickPending = true;
        }
        BridgeLabOneConfig.logInput("mouseReleased x=" + (int) mouseX
            + " y=" + (int) mouseY
            + " button=" + button
            + " page=" + currentPageTitle()
            + " screen=" + currentScreenName()
            + " oneConfigWasDown=" + safeWasMouseDown()
            + " rawDown=" + safeRawLeftMouseDown());
        super.onMouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onMouseDragged(double mouseX, double mouseY, int button, long timeSinceLastClick) {
        BridgeLabOneConfig.logInput("mouseDragged x=" + (int) mouseX
            + " y=" + (int) mouseY
            + " button=" + button
            + " page=" + currentPageTitle());
        super.onMouseDragged(mouseX, mouseY, button, timeSinceLastClick);
    }

    @Override
    public void onMouseScrolled(double delta) {
        BridgeLabOneConfig.logInput("mouseScrolled delta=" + (int) delta
            + " page=" + currentPageTitle()
            + " screen=" + currentScreenName());
        super.onMouseScrolled(delta);
    }

    @Override
    public void onKeyPressed(int keyCode, char typedChar, UKeyboard.Modifiers modifiers) {
        BridgeLabOneConfig.logInput("keyPressed keyCode=" + keyCode
            + " char=" + (int) typedChar
            + " page=" + currentPageTitle()
            + " screen=" + currentScreenName());
        super.onKeyPressed(keyCode, typedChar, modifiers);
    }

    private void patchShell() {
        if (defaultPage == null) {
            return;
        }
        try {
            Field sideBarField = OneConfigGui.class.getDeclaredField("sideBar");
            sideBarField.setAccessible(true);
            SideBar sideBar = (SideBar) sideBarField.get(this);
            if (!(sideBar instanceof BridgeLabSideBar)) {
                sideBarField.set(this, new BridgeLabSideBar(defaultPage, selectedPageIndex));
            }
        } catch (Throwable ignored) {
        }
    }

    private String currentPageTitle() {
        try {
            return currentPage == null ? "none" : currentPage.getTitle();
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    private static String currentScreenName() {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            return minecraft.currentScreen == null ? "null" : minecraft.currentScreen.getClass().getSimpleName();
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    private static void forceOneConfigMouseDownState(boolean value) {
        try {
            Field field = oneConfigWasMouseDownField;
            if (field == null) {
                field = GuiUtils.class.getDeclaredField("wasMouseDown");
                field.setAccessible(true);
                oneConfigWasMouseDownField = field;
            }
            field.setBoolean(null, value);
        } catch (Throwable throwable) {
            BridgeLabOneConfig.logInput("Unable to update OneConfig mouse state: "
                + throwable.getClass().getSimpleName());
        }
    }

    private static boolean safeWasMouseDown() {
        try {
            return GuiUtils.wasMouseDown();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean safeRawLeftMouseDown() {
        try {
            return Mouse.isButtonDown(0);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
