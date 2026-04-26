# LabBridge

![LabBridge banner](src/main/resources/assets/ghostbridgecoach/textures/gui/bl_banner.png)

Advanced bridging training + ghost visualization mod for Minecraft 1.8.9.

## Default Keybind

- `=` opens the BridgeLab UI on first launch by default.
- Open UI, preset hotkeys, and core action hotkeys can all be changed inside the mod UI.

## Features

- Guided practice for stable bridge coaching
- Preset system for straight, diagonal, and jump drills
- Face A / Face B selection for diagonal drills
- UI editor with move + resize controls for the HUD and dev overlay
- Server Safe Mode for conservative multiplayer use
- Session review and saved run comparison tools

## Quick Start

1. Mark Start
2. Choose mode
3. Start bridging

If Server Safe Mode is on, world-helper actions such as Mark Start, Return to Start, and Reset Drill stay disabled until you turn Safe Mode off.

## Files

LabBridge stores user data under the normal Minecraft config folder.

The technical config namespace remains `ghostbridgecoach` for compatibility with existing installs:

- `config/ghostbridgecoach/settings.properties`
- `config/ghostbridgecoach/sessions/*.json`
- `config/ghostbridgecoach/dev/*.json.gz` when developer logging is enabled

In a Forge dev environment that is typically under `run/config/ghostbridgecoach/`.

## Known Issue Fixes

- Fixed OneConfig Appearance theme switching by forcing a full BridgeLab UI rebuild after theme or accent changes, preventing cached cards, backgrounds, and controls from keeping stale colors.

## Release Notes

- Auto Detect is currently disabled for release builds and is shown as coming soon.
- Guided mode is the supported live coaching mode.

## Warning

LabBridge is a practice tool. It is not intended for competitive servers.
