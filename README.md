# BridgeLab

![BridgeLab banner](src/main/resources/assets/bridgelab/textures/gui/bridgelab_banner.png)

Advanced bridging training + ghost visualization mod for Minecraft 1.8.9.

## Requirements

- Minecraft 1.8.9
- Forge 1.8.9 development environment
- Java 8

## Build

```powershell
.\gradlew.bat clean build --stacktrace
```

The built jar is generated under `build/libs/`.

## Run In Development

```powershell
.\gradlew.bat runClient --rerun-tasks --stacktrace
```

## Main UI

- `Right Shift` opens the BridgeLab UI by default.
- The Forge Mods menu config screen also opens the BridgeLab UI.
- Preset hotkeys and core action hotkeys can be changed inside the mod UI.

## What BridgeLab Does

- Provides guided bridge practice for Minecraft 1.8.9.
- Shows live HUD feedback while practicing.
- Supports straight, diagonal, and jump drill presets.
- Includes session review and saved run comparison tools.
- Provides ghost visualization and conservative Server Safe Mode controls.

## Current Status

BridgeLab is being migrated onto its dedicated BridgeLab UI. The old OneConfig UI code remains in the repository as legacy/reference support while runtime sync and cleanup continue.

## Development Notes

- Do not remove the OneConfig dependency yet; some runtime bridge code still references it.
- The active Java package, modid, resources, and config directory now use `bridgelab`.
- On first run after the rebrand, BridgeLab copies legacy `ghostbridgecoach` config data into the new `bridgelab` config folder if the new folder does not already exist.
- User config and session data are stored under the normal Minecraft config folder:
  - `config/bridgelab/settings.properties`
  - `config/bridgelab/sessions/*.json`
  - `config/bridgelab/dev/*.json.gz` when developer logging is enabled

## Warning

BridgeLab is a practice tool. It is not intended for competitive servers.
