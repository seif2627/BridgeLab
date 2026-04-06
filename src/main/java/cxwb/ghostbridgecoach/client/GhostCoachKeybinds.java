package cxwb.ghostbridgecoach.client;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.lwjgl.input.Keyboard;

import cxwb.ghostbridgecoach.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;

/**
 * Forge keybind registration and in-mod synchronization for Ghost Bridge Coach.
 */
public final class GhostCoachKeybinds {

    private static final String PANEL_CATEGORY = "Ghost Bridge Coach";
    private static final String PRESET_CATEGORY = "Ghost Bridge Coach Presets";

    private final Minecraft mc;
    private final ModConfig config;
    private final KeyBinding openPanelBinding;
    private final Map<ModConfig.GuidedPreset, KeyBinding> presetBindings;
    private boolean registered;

    public GhostCoachKeybinds(ModConfig config) {
        this.mc = Minecraft.getMinecraft();
        this.config = config;
        this.openPanelBinding = new KeyBinding("Open Ghost Bridge Coach",
            config.getOpenPanelKeyCode(), PANEL_CATEGORY);
        this.presetBindings = new EnumMap<ModConfig.GuidedPreset, KeyBinding>(ModConfig.GuidedPreset.class);
        for (ModConfig.GuidedPreset preset : ModConfig.GuidedPreset.values()) {
            presetBindings.put(preset, new KeyBinding(
                "Ghost Bridge Coach: " + preset.getDisplayName(),
                config.getGuidedPresetKeyCode(preset),
                PRESET_CATEGORY));
        }
    }

    public void registerAll() {
        if (registered) {
            return;
        }

        ClientRegistry.registerKeyBinding(openPanelBinding);
        for (KeyBinding binding : presetBindings.values()) {
            ClientRegistry.registerKeyBinding(binding);
        }
        registered = true;
        syncFromConfig();
    }

    public void syncFromConfig() {
        openPanelBinding.setKeyCode(config.getOpenPanelKeyCode());
        Set<Integer> claimedPresetKeys = new HashSet<Integer>();
        for (ModConfig.GuidedPreset preset : ModConfig.GuidedPreset.values()) {
            int keyCode = config.getGuidedPresetKeyCode(preset);
            if (keyCode != Keyboard.KEY_NONE && !claimedPresetKeys.add(Integer.valueOf(keyCode))) {
                keyCode = Keyboard.KEY_NONE;
                config.setGuidedPresetKeyCode(preset, Keyboard.KEY_NONE);
            }
            presetBindings.get(preset).setKeyCode(keyCode);
        }
        KeyBinding.resetKeyBindingArrayAndHash();
    }

    public boolean consumeOpenPanelPress() {
        return openPanelBinding.isPressed();
    }

    public ModConfig.GuidedPreset consumeTriggeredPreset() {
        for (ModConfig.GuidedPreset preset : ModConfig.GuidedPreset.values()) {
            if (presetBindings.get(preset).isPressed()) {
                return preset;
            }
        }
        return null;
    }

    public int getOpenPanelKeyCode() {
        return openPanelBinding.getKeyCode();
    }

    public String getOpenPanelKeyName() {
        return describeKeyCode(openPanelBinding.getKeyCode());
    }

    public String getPresetKeyName(ModConfig.GuidedPreset preset) {
        KeyBinding binding = preset == null ? null : presetBindings.get(preset);
        return describeKeyCode(binding == null ? Keyboard.KEY_NONE : binding.getKeyCode());
    }

    public void setOpenPanelKeyBinding(int keyCode, boolean customized) {
        openPanelBinding.setKeyCode(keyCode);
        config.setOpenPanelKeyBinding(keyCode, customized);
        syncAfterChange();
    }

    public ModConfig.GuidedPreset setPresetKeyBinding(ModConfig.GuidedPreset preset, int keyCode) {
        if (preset == null) {
            return null;
        }
        int normalizedKeyCode = keyCode <= Keyboard.KEY_NONE ? Keyboard.KEY_NONE : keyCode;
        ModConfig.GuidedPreset replacedPreset = clearDuplicatePresetBinding(preset, normalizedKeyCode);
        presetBindings.get(preset).setKeyCode(normalizedKeyCode);
        config.setGuidedPresetKeyCode(preset, normalizedKeyCode);
        syncAfterChange();
        return replacedPreset;
    }

    public String describeKeyCode(int keyCode) {
        if (keyCode == Keyboard.KEY_NONE) {
            return "Unbound";
        }
        String keyName = Keyboard.getKeyName(keyCode);
        if (keyName == null || keyName.trim().isEmpty()) {
            return "Key " + keyCode;
        }
        if ("EQUALS".equalsIgnoreCase(keyName)) {
            return "=";
        }
        if ("ESCAPE".equalsIgnoreCase(keyName)) {
            return "Esc";
        }
        if ("BACK".equalsIgnoreCase(keyName)) {
            return "Backspace";
        }
        if ("DELETE".equalsIgnoreCase(keyName)) {
            return "Delete";
        }
        return keyName;
    }

    private void syncAfterChange() {
        KeyBinding.resetKeyBindingArrayAndHash();
        if (mc.gameSettings != null) {
            mc.gameSettings.saveOptions();
        }
    }

    private ModConfig.GuidedPreset clearDuplicatePresetBinding(ModConfig.GuidedPreset targetPreset, int keyCode) {
        if (targetPreset == null || keyCode == Keyboard.KEY_NONE) {
            return null;
        }

        for (ModConfig.GuidedPreset preset : ModConfig.GuidedPreset.values()) {
            if (preset == targetPreset) {
                continue;
            }
            KeyBinding binding = presetBindings.get(preset);
            if (binding != null && binding.getKeyCode() == keyCode) {
                binding.setKeyCode(Keyboard.KEY_NONE);
                config.setGuidedPresetKeyCode(preset, Keyboard.KEY_NONE);
                return preset;
            }
        }
        return null;
    }
}
