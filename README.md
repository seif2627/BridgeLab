# Ghost Bridge Coach

Forge 1.8.9 practice overlay for ghost/ninja bridging.

## Controls

- `Right Shift`: open or close the main panel
- `P`: toggle the live HUD
- Bottom-right grip: scale the whole panel
- `Ctrl` + bottom-right grip drag: change the logical panel width/height

## What Changed

- Added theme selection: `Glass` and `Minecrafty`
- Added panel scale and HUD scale sliders
- Added optional full-screen blur for the Glass theme
- Tightened ninja detection so hold-right, standing still, jumping, and towering do not become graded ninja timing
- Added blocky review graphs and saved-session compare cards
- Added singleplayer practice helpers for world setup and block refills
- Kept the fading outline system and expanded it across `good`, `bad`, `hold`, and `tower`

## Config And Session Files

Ghost Bridge Coach now stores files under:

- `config/ghostbridgecoach/settings.properties`
- `config/ghostbridgecoach/sessions/*.json`

In the dev run directory that is usually:

- `run/config/ghostbridgecoach/settings.properties`
- `run/config/ghostbridgecoach/sessions/*.json`

## Resetting First-Run State

For a clean first-run test:

1. Close Minecraft.
2. Delete `config/ghostbridgecoach/settings.properties`.
3. Optionally delete `config/ghostbridgecoach/sessions/` if you want to clear saved compares too.

## Blur Note

The blur option uses Minecraft's built-in full-screen post shader. Leave it off if readability drops or another shader is already active.
