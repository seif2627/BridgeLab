package cxwb.bridgelab.client.ui.legacy.oneconfig;

import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;

final class BridgeLabCreditsPage extends Page {

    private static final String BANNER = "/assets/bridgelab/textures/gui/bridgelab_banner.png";
    private static final String LOGO = "/assets/bridgelab/textures/gui/bridgelab_logo.png";

    BridgeLabCreditsPage() {
        super("Credits");
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper renderer = NanoVGHelper.INSTANCE;

        renderer.drawImage(vg, BANNER, x + 16.0F, y + 20.0F, 260.0F, 56.0F);
        renderer.drawImage(vg, LOGO, x + 20.0F, y + 112.0F, 48.0F, 48.0F);
        renderer.drawText(vg, "BridgeLab - Created by cxwb", x + 82.0F, y + 142.0F, -1, 24.0F, Fonts.SEMIBOLD);
    }

    @Override
    public boolean isBase() {
        return true;
    }
}
