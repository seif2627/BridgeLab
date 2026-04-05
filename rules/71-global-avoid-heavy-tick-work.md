# Global Avoid Heavy Tick Work

Reduce workload executed every tick.

## Core rule
- Tick methods must remain lightweight.

## Guidelines
- Run logic conditionally
- Skip work when no state has changed
- Use timers or intervals when appropriate

## Optimization
- Move heavy work outside tick loops
- Precompute values when possible

## Consistency
- Apply across all projects

## Restrictions
- Do not run heavy loops each tick
- Do not allocate objects repeatedly in tick
- Do not duplicate work unnecessarily