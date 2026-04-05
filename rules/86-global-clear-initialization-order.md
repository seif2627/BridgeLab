# Global Clear Initialization Order

Ensure predictable initialization of systems.

## Core rule
- Initialization order must be clear and consistent.

## Guidelines
- Initialize core systems first
- Then config
- Then features and handlers

## Stability
- Avoid dependency issues during startup
- Prevent race conditions

## Consistency
- Use the same initialization flow across all mods

## Restrictions
- Do not initialize systems randomly
- Do not rely on implicit ordering
- Do not create hidden dependencies during startup