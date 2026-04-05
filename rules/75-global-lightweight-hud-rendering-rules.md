# Global Lightweight HUD Rendering Rules

Ensure HUD elements stay efficient and clean.

## Core rule
- HUD must not impact performance noticeably.

## Guidelines
- Render only essential elements
- Keep visuals simple and readable
- Avoid frequent recalculations

## Optimization
- Cache values when possible
- Update only when data changes

## Consistency
- Apply same HUD standards across all mods

## Restrictions
- Do not overload screen with elements
- Do not run heavy logic in render loop
- Do not sacrifice performance for visuals