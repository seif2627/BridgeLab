# Global Avoid Heavy Tick Work

Minimize work done every tick to preserve performance.

## Core rule
- Keep tick-based logic as light as possible.

## Guidelines
- Only run logic when necessary
- Use conditions to skip unnecessary execution
- Avoid repeated expensive calculations

## Optimization
- Cache values outside tick loops when possible
- Reduce frequency of updates if full precision is not needed

## Consistency
- Apply this rule across all mods

## Restrictions
- Do not perform heavy loops every tick
- Do not allocate objects repeatedly inside tick methods
- Do not run logic that can be event-driven instead