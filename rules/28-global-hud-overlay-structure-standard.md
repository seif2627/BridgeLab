# Global HUD Overlay Structure Standard

Standardize how HUD elements are implemented.

## Core rule
- Keep HUD rendering separate from logic.

## Structure
- Dedicated HUD classes (e.g., HudRenderer, OverlayManager)
- Keep rendering methods clean and focused

## Rendering rules
- Render only what is needed
- Keep drawing efficient and minimal

## Organization
- Group HUD elements logically
- Use reusable rendering helpers if needed

## Consistency
- Use the same HUD structure across all mods

## Restrictions
- Do not mix HUD code with gameplay logic
- Do not overload rendering methods
- Do not perform heavy calculations in render loop