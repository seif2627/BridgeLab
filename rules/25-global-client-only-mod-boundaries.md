# Global Client-Only Mod Boundaries

Clearly separate client-only logic from shared or server logic.

## Core rule
- Keep client-only features strictly on the client side.

## Client-side logic includes
- rendering
- HUD overlays
- keybind handling
- visual effects

## Separation
- Use dedicated client packages (e.g., client, render, hud)
- Do not mix client code into common or shared logic

## Safety
- Prevent crashes on servers by avoiding client-only classes in shared code
- Respect environment boundaries

## Consistency
- Apply the same separation across all mods
- Keep structure predictable

## Restrictions
- Do not call client-only code from shared classes
- Do not mix rendering with logic handling
- Do not ignore environment checks