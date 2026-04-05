# Global Consistent Feature Toggle Pattern

Handle feature enable/disable behavior consistently.

## Core rule
- Each feature should have a clear toggle (enabled/disabled)

## Structure
- Store toggle in config
- Check toggle before executing feature logic

## Behavior
- Disabled features should have zero impact
- Avoid partial activation states

## Consistency
- Use the same toggle pattern across all mods

## Restrictions
- Do not hardcode features as always on/off
- Do not skip toggle checks
- Do not create inconsistent toggle logic