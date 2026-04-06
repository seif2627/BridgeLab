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
    private static final String ACTION_CATEGORY = "Ghost Bridge Coach Actions";

    public static final class ReboundBinding {
        private final String displayName;

        private ReboundBinding(String displayName) {
            this.displayName = displayName == null ? "" : displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final Minecraft mc;
    private final ModConfig config;
    private final KeyBinding openPanelBinding;
    private final Map<ModConfig.GuidedPreset, KeyBinding> presetBindings;
    private final Map<ModConfig.CoreActionKeybind, KeyBinding> actionBindings;
    private boolean registered;

    public GhostCoachKeybinds(ModConfig config) {
        this.mc = Minecraft.getMinecraft();
        this.config = config;
        this.openPanelBinding = new KeyBinding("Open Ghost Bridge Coach",
            config.getOpenPanelKeyCode(), PANEL_CATEGORY);
        this.presetBindings = new EnumMap<ModConfig.GuidedPreset, KeyBinding>(ModConfig.GuidedPreset.class);
        this.actionBindings = new EnumMap<ModConfig.CoreActionKeybind, KeyBinding>(ModConfig.CoreActionKeybind.class);
        for (ModConfig.GuidedPreset preset : ModConfig.GuidedPreset.values()) {
            presetBindings.put(preset, new KeyBinding(
                "Ghost Bridge Coach: " + preset.getDisplayName(),
                config.getGuidedPresetKeyCode(preset),
                PRESET_CATEGORY));
        }
        for (ModConfig.CoreActionKeybind action : ModConfig.CoreActionKeybind.values()) {
            actionBindings.put(action, new KeyBinding(
                "Ghost Bridge Coach: " + action.getDisplayName(),
                config.getCoreActionKeyCode(action),
                ACTION_CATEGORY));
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
        for (KeyBinding binding : actionBindings.values()) {
            ClientRegistry.registerKeyBinding(binding);
        }
        registered = true;
        syncFromConfig();
    }

    public void syncFromConfig() {
        openPanelBinding.setKeyCode(config.getOpenPanelKeyCode());
        Set<Integer> claimedGameplayKeys = new HashSet<Integer>();
        for (ModConfig.GuidedPreset preset : ModConfig.GuidedPreset.values()) {
            int keyCode = config.getGuidedPresetKeyCode(preset);
            if (keyCode != Keyboard.KEY_NONE && !claimedGameplayKeys.add(Integer.valueOf(keyCode))) {
                keyCode = Keyboard.KEY_NONE;
                config.setGuidedPresetKeyCode(preset, Keyboard.KEY_NONE);
            }
            presetBindings.get(preset).setKeyCode(keyCode);
        }
        for (ModConfig.CoreActionKeybind action : ModConfig.CoreActionKeybind.values()) {
            int keyCode = config.getCoreActionKeyCode(action);
            if (keyCode != Keyboard.KEY_NONE && !claimedGameplayKeys.add(Integer.valueOf(keyCode))) {
                keyCode = Keyboard.KEY_NONE;
                config.setCoreActionKeyCode(action, Keyboard.KEY_NONE);
            }
            actionBindings.get(action).setKeyCode(keyCode);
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

    public ModConfig.CoreActionKeybind consumeTriggeredAction() {
        for (ModConfig.CoreActionKeybind action : ModConfig.CoreActionKeybind.values()) {
            if (actionBindings.get(action).isPressed()) {
                return action;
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

    public String getActionKeyName(ModConfig.CoreActionKeybind action) {
        KeyBinding binding = action == null ? null : actionBindings.get(action);
        return describeKeyCode(binding == null ? Keyboard.KEY_NONE : binding.getKeyCode());
    }

    public void setOpenPanelKeyBinding(int keyCode, boolean customized) {
        openPanelBinding.setKeyCode(keyCode);
        config.setOpenPanelKeyBinding(keyCode, customized);
        syncAfterChange();
    }

    public ReboundBinding setPresetKeyBinding(ModConfig.GuidedPreset preset, int keyCode) {
        if (preset == null) {
            return null;
        }
        int normalizedKeyCode = keyCode <= Keyboard.KEY_NONE ? Keyboard.KEY_NONE : keyCode;
        ReboundBinding replacedPreset = clearDuplicateGameplayBinding(preset, null, normalizedKeyCode);
        presetBindings.get(preset).setKeyCode(normalizedKeyCode);
        config.setGuidedPresetKeyCode(preset, normalizedKeyCode);
        syncAfterChange();
        return replacedPreset;
    }

    public ReboundBinding setActionKeyBinding(ModConfig.CoreActionKeybind action, int keyCode) {
        if (action == null) {
            return null;
        }
        int normalizedKeyCode = keyCode <= Keyboard.KEY_NONE ? Keyboard.KEY_NONE : keyCode;
        ReboundBinding replacedBinding = clearDuplicateGameplayBinding(null, action, normalizedKeyCode);
        actionBindings.get(action).setKeyCode(normalizedKeyCode);
        config.setCoreActionKeyCode(action, normalizedKeyCode);
        syncAfterChange();
        return replacedBinding;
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

    private ReboundBinding clearDuplicateGameplayBinding(ModConfig.GuidedPreset targetPreset,
                                                         ModConfig.CoreActionKeybind targetAction,
                                                         int keyCode) {
        if (keyCode == Keyboard.KEY_NONE) {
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
                return new ReboundBinding(preset.getDisplayName());
            }
        }
        for (ModConfig.CoreActionKeybind action : ModConfig.CoreActionKeybind.values()) {
            if (action == targetAction) {
                continue;
            }
            KeyBinding binding = actionBindings.get(action);
            if (binding != null && binding.getKeyCode() == keyCode) {
                binding.setKeyCode(Keyboard.KEY_NONE);
                config.setCoreActionKeyCode(action, Keyboard.KEY_NONE);
                return new ReboundBinding(action.getDisplayName());
            }
        }
        return null;
    }
}
