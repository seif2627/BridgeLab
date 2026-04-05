package cxwb.ghostbridgecoach.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;

/**
 * Manages the optional full-screen blur shader for the panel.
 */
public class BlurController {

    private static final ResourceLocation BLUR_SHADER = new ResourceLocation("shaders/post/blur.json");

    private final Minecraft mc;
    private boolean blurApplied;

    public BlurController() {
        this.mc = Minecraft.getMinecraft();
    }

    public void sync(boolean enabled) {
        if (!enabled) {
            disable();
            return;
        }

        if (blurApplied || mc.entityRenderer == null || !OpenGlHelper.shadersSupported) {
            return;
        }

        if (mc.entityRenderer.isShaderActive()) {
            return;
        }

        try {
            mc.entityRenderer.loadShader(BLUR_SHADER);
            blurApplied = true;
        } catch (Exception ignored) {
        }
    }

    public void disable() {
        if (!blurApplied || mc.entityRenderer == null) {
            blurApplied = false;
            return;
        }

        try {
            mc.entityRenderer.stopUseShader();
        } catch (Exception ignored) {
        } finally {
            blurApplied = false;
        }
    }

    public boolean isBlurApplied() {
        return blurApplied;
    }

    public boolean isSupported() {
        return OpenGlHelper.shadersSupported;
    }
}
