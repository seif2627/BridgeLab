package cxwb.bridgelab.client.input;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.lwjgl.input.Keyboard;

import cxwb.bridgelab.core.config.BridgeLabConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;

/**
 * Forge keybind registration and in-mod synchronization for BridgeLab.
 */
public final class BridgeLabKeybinds {

    private static final String PANEL_CATEGORY = "BridgeLab";
    private static final String ADVANCED_CATEGORY = "BridgeLab Advanced";
    private static final String PRESET_CATEGORY = "BridgeLab Presets";
    private static final String ACTION_CATEGORY = "BridgeLab Actions";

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
    private final BridgeLabConfig config;
    private final KeyBinding openPanelBinding;
    private final KeyBinding openBridgeLabUiAlternateBinding;
    private final Map<BridgeLabConfig.GuidedPreset, KeyBinding> presetBindings;
    private final Map<BridgeLabConfig.CoreActionKeybind, KeyBinding> actionBindings;
    private boolean registered;

    public BridgeLabKeybinds(BridgeLabConfig config) {
        this.mc = Minecraft.getMinecraft();
        this.config = config;
        this.openPanelBinding = new KeyBinding("Open BridgeLab",
            config.getOpenPanelKeyCode(), PANEL_CATEGORY);
        this.openBridgeLabUiAlternateBinding = new KeyBinding("Open BridgeLab UI (Alternate)",
            Keyboard.KEY_NONE, ADVANCED_CATEGORY);
        this.presetBindings = new EnumMap<BridgeLabConfig.GuidedPreset, KeyBinding>(BridgeLabConfig.GuidedPreset.class);
        this.actionBindings = new EnumMap<BridgeLabConfig.CoreActionKeybind, KeyBinding>(BridgeLabConfig.CoreActionKeybind.class);
        for (BridgeLabConfig.GuidedPreset preset : BridgeLabConfig.GuidedPreset.values()) {
            presetBindings.put(preset, new KeyBinding(
                "BridgeLab: " + preset.getDisplayName(),
                config.getGuidedPresetKeyCode(preset),
                PRESET_CATEGORY));
        }
        for (BridgeLabConfig.CoreActionKeybind action : BridgeLabConfig.CoreActionKeybind.values()) {
            actionBindings.put(action, new KeyBinding(
                "BridgeLab: " + action.getDisplayName(),
                config.getCoreActionKeyCode(action),
                ACTION_CATEGORY));
        }
    }

    public void registerAll() {
        if (registered) {
            return;
        }

        ClientRegistry.registerKeyBinding(openPanelBinding);
        ClientRegistry.registerKeyBinding(openBridgeLabUiAlternateBinding);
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
        for (BridgeLabConfig.GuidedPreset preset : BridgeLabConfig.GuidedPreset.values()) {
            int keyCode = config.getGuidedPresetKeyCode(preset);
            if (keyCode != Keyboard.KEY_NONE && !claimedGameplayKeys.add(Integer.valueOf(keyCode))) {
                keyCode = Keyboard.KEY_NONE;
                config.setGuidedPresetKeyCode(preset, Keyboard.KEY_NONE);
            }
            presetBindings.get(preset).setKeyCode(keyCode);
        }
        for (BridgeLabConfig.CoreActionKeybind action : BridgeLabConfig.CoreActionKeybind.values()) {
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

    public boolean consumeBridgeLabUiAlternatePress() {
        return openBridgeLabUiAlternateBinding.isPressed();
    }

    public BridgeLabConfig.GuidedPreset consumeTriggeredPreset() {
        for (BridgeLabConfig.GuidedPreset preset : BridgeLabConfig.GuidedPreset.values()) {
            if (presetBindings.get(preset).isPressed()) {
                return preset;
            }
        }
        return null;
    }

    public BridgeLabConfig.CoreActionKeybind consumeTriggeredAction() {
        for (BridgeLabConfig.CoreActionKeybind action : BridgeLabConfig.CoreActionKeybind.values()) {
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

    public String getPresetKeyName(BridgeLabConfig.GuidedPreset preset) {
        KeyBinding binding = preset == null ? null : presetBindings.get(preset);
        return describeKeyCode(binding == null ? Keyboard.KEY_NONE : binding.getKeyCode());
    }

    public String getActionKeyName(BridgeLabConfig.CoreActionKeybind action) {
        KeyBinding binding = action == null ? null : actionBindings.get(action);
        return describeKeyCode(binding == null ? Keyboard.KEY_NONE : binding.getKeyCode());
    }

    public void setOpenPanelKeyBinding(int keyCode, boolean customized) {
        openPanelBinding.setKeyCode(keyCode);
        config.setOpenPanelKeyBinding(keyCode, customized);
        syncAfterChange();
    }

    public ReboundBinding setPresetKeyBinding(BridgeLabConfig.GuidedPreset preset, int keyCode) {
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

    public ReboundBinding setActionKeyBinding(BridgeLabConfig.CoreActionKeybind action, int keyCode) {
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

    private ReboundBinding clearDuplicateGameplayBinding(BridgeLabConfig.GuidedPreset targetPreset,
                                                         BridgeLabConfig.CoreActionKeybind targetAction,
                                                         int keyCode) {
        if (keyCode == Keyboard.KEY_NONE) {
            return null;
        }

        for (BridgeLabConfig.GuidedPreset preset : BridgeLabConfig.GuidedPreset.values()) {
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
        for (BridgeLabConfig.CoreActionKeybind action : BridgeLabConfig.CoreActionKeybind.values()) {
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
