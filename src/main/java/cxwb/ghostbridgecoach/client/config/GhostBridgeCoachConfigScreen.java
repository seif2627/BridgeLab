package cxwb.ghostbridgecoach.client.config;

import java.io.IOException;

import cxwb.ghostbridgecoach.GhostBridgeCoach;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Forge Mods-menu bridge into BridgeLab's dedicated config UI.
 */
@SideOnly(Side.CLIENT)
public class GhostBridgeCoachConfigScreen extends GuiScreen {

    private final GuiScreen parentScreen;
    private boolean attemptedOpen;

    public GhostBridgeCoachConfigScreen(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        if (attemptedOpen) {
            return;
        }
        attemptedOpen = true;
        GhostBridgeCoach mod = GhostBridgeCoach.getInstance();
        if (mod != null && mc != null) {
            mod.openOneConfigMainGui();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "BridgeLab", width / 2, height / 2 - 12, 0xFFFFFF);
        drawCenteredString(fontRendererObj, "Opening BridgeLab settings...", width / 2, height / 2 + 4, 0x9FA7B3);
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
