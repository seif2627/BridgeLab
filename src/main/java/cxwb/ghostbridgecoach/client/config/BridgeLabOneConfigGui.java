package cxwb.ghostbridgecoach.client.config;

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.SideBar;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.utils.InputHandler;

import java.lang.reflect.Field;

final class BridgeLabOneConfigGui extends OneConfigGui {

    private final OptionPage defaultPage;
    private final int selectedPageIndex;

    BridgeLabOneConfigGui(Page currentPage, OptionPage defaultPage, int selectedPageIndex) {
        super(currentPage);
        this.defaultPage = defaultPage;
        this.selectedPageIndex = selectedPageIndex;
        patchShell();
    }

    @Override
    public void initScreen(int width, int height) {
        patchShell();
        super.initScreen(width, height);
        patchShell();
    }

    @Override
    public void draw(long vg, float partialTicks, InputHandler inputHandler) {
        BridgeLabOneConfig.logRenderFrame();
        super.draw(vg, partialTicks, inputHandler);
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
}
