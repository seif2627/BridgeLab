package cxwb.bridgelab.client.ui;

import java.io.IOException;

import cxwb.bridgelab.client.ui.BridgeLabGui;
import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Forge Mods-menu bridge into BridgeLab's dedicated config UI.
 */
@SideOnly(Side.CLIENT)
public class BridgeLabConfigScreen extends GuiScreen {

    private static final Logger LOGGER = LogManager.getLogger("BridgeLab");

    private final GuiScreen parentScreen;
    private boolean attemptedOpen;

    public BridgeLabConfigScreen(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        if (attemptedOpen) {
            return;
        }
        attemptedOpen = true;
        if (mc != null && BridgeLabGui.prepareRenderer(LOGGER)) {
            mc.displayGuiScreen(new BridgeLabGui());
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "BridgeLab", width / 2, height / 2 - 12, 0xFFFFFF);
        drawCenteredString(fontRendererObj, "Opening BridgeLab UI...", width / 2, height / 2 + 4, 0x9FA7B3);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == org.lwjgl.input.Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}
